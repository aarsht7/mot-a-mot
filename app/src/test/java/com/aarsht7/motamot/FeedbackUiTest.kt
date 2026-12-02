package com.aarsht7.motamot

import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.aarsht7.motamot.feedback.FEEDBACK_FORM_URL
import com.aarsht7.motamot.feedback.FeedbackWebView
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeedbackUiTest {
    @get:Rule val ui = createAndroidComposeRule<FeedbackActivity>()

    @Test fun connectionFailureOffersRetryWithANewGetAndBrowserFallback() {
        ui.onNodeWithText("Opening feedback…").assertIsDisplayed()
        lateinit var original: FeedbackWebView
        ui.runOnIdle {
            original = requireNotNull(findWebView(ui.activity.window.decorView))
            original.webViewClient.onReceivedError(original, request(), object : WebResourceError() {
                override fun getErrorCode() = -2
                override fun getDescription(): CharSequence = "No connection"
            })
        }
        ui.onNodeWithText("Couldn't open the form").assertIsDisplayed()
        ui.onNodeWithText("Open in browser").performClick()
        ui.runOnIdle {
            val intent = shadowOf(ui.activity).nextStartedActivity
            assertEquals("https", intent.data?.scheme)
            assertEquals("tally.so", intent.data?.host)
            assertEquals("/r/X5WeyL", intent.data?.path)
        }
        ui.onNodeWithTag("retry-feedback").performClick()
        ui.onNodeWithText("Opening feedback…").assertIsDisplayed()
        ui.runOnIdle {
            val replacement = requireNotNull(findWebView(ui.activity.window.decorView))
            assertNotSame(original, replacement)
            assertTrue(shadowOf(replacement).lastLoadedUrl.startsWith(FEEDBACK_FORM_URL))
            replacement.webViewClient.onPageFinished(replacement, FEEDBACK_FORM_URL)
        }
        ui.onNodeWithText("Opening feedback…").assertDoesNotExist()
    }

    @Test fun accessibleBrowserControlIsAvailableWhileLoading() {
        ui.onNodeWithContentDescription("Open feedback in browser").assertIsDisplayed().performClick()
        ui.runOnIdle {
            assertEquals("/r/X5WeyL", shadowOf(ui.activity).nextStartedActivity.data?.path)
        }
        ui.onNodeWithContentDescription("Back to Settings").assertIsDisplayed()
    }

    private fun findWebView(view: View): FeedbackWebView? {
        if (view is FeedbackWebView) return view
        if (view is ViewGroup) for (index in 0 until view.childCount) {
            findWebView(view.getChildAt(index))?.let { return it }
        }
        return null
    }

    private fun request() = object : WebResourceRequest {
        override fun getUrl() = Uri.parse(FEEDBACK_FORM_URL)
        override fun isForMainFrame() = true
        override fun isRedirect() = false
        override fun hasGesture() = false
        override fun getMethod() = "GET"
        override fun getRequestHeaders() = emptyMap<String, String>()
    }
}
