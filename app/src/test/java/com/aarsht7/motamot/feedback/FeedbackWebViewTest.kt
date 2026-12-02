package com.aarsht7.motamot.feedback

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.android.controller.ActivityController
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FeedbackWebViewTest {
    private lateinit var activity: ActivityController<Activity>
    private lateinit var view: FeedbackWebView
    private val states = mutableListOf<FeedbackLoadState>()
    private val external = mutableListOf<Uri>()
    private val pickerIntents = mutableListOf<Intent>()
    private var pickerAvailable = true
    private var pickerErrors = 0

    @Before fun setup() {
        activity = Robolectric.buildActivity(Activity::class.java).setup()
        view = FeedbackWebView(activity.get(), feedbackFormUri("0.6.0-dev", 3, "15 (API 35)"),
            states::add, external::add,
            { pickerIntents += it; pickerAvailable }, { pickerErrors++ })
    }

    @After fun cleanup() { view.release(); activity.pause().stop().destroy() }

    @Test fun urlContainsOnlyPublicVersionContext() {
        view.start()
        val uri = Uri.parse(shadowOf(view).lastLoadedUrl)
        assertEquals("https", uri.scheme)
        assertEquals("tally.so", uri.host)
        assertEquals("/r/X5WeyL", uri.path)
        assertEquals(setOf("app_version", "deck_version", "android_version"), uri.queryParameterNames)
        assertEquals("0.6.0-dev", uri.getQueryParameter("app_version"))
        assertEquals("3", uri.getQueryParameter("deck_version"))
        assertEquals("15 (API 35)", uri.getQueryParameter("android_version"))
        assertNull(feedbackFormUri("test", 0, "8").getQueryParameter("deck_version"))
        assertFalse(view.settings.allowFileAccess)
        assertFalse(view.settings.allowContentAccess)
        assertEquals(WebSettings.MIXED_CONTENT_NEVER_ALLOW, view.settings.mixedContentMode)
        assertTrue(view.settings.javaScriptEnabled)
        assertTrue(view.settings.domStorageEnabled)
    }

    @Test fun navigationKeepsTheFormAndSendsOnlyTappedHttpsLinksToBrowser() {
        val client = view.webViewClient
        assertFalse(client.shouldOverrideUrlLoading(view, request("https://tally.so/r/X5WeyL?page=2")))
        assertTrue(client.shouldOverrideUrlLoading(view, request("https://example.com/help", gesture = true)))
        assertEquals(listOf(Uri.parse("https://example.com/help")), external)
        assertTrue(client.shouldOverrideUrlLoading(view, request("https://example.com/redirect")))
        assertTrue(client.shouldOverrideUrlLoading(view, request("https://tally.so/", gesture = true)))
        assertEquals(2, external.size)
        listOf("http://tally.so/r/X5WeyL", "file:///data/data/private", "content://private/file",
            "javascript:alert(1)", "intent://example", "https://tally.so.evil/r/X5WeyL",
            "https://user@tally.so/r/X5WeyL", "https://tally.so:8443/r/X5WeyL").forEach { url ->
            assertEquals(url, FeedbackNavigation.BLOCK, feedbackNavigation(Uri.parse(url), false))
        }
        // CAPTCHA frames can load without turning third-party pages into native navigation.
        assertFalse(client.shouldOverrideUrlLoading(view, request("https://www.google.com/recaptcha/", main = false)))
    }

    @Test fun resourceErrorsDoNotHideAWorkingFormButMainPageErrorsPersist() {
        view.start()
        val client = view.webViewClient
        client.onReceivedError(view, request("https://example.com/icon", main = false), networkError())
        client.onPageFinished(view, FEEDBACK_FORM_URL)
        assertEquals(FeedbackLoadState.READY, states.last())
        client.onReceivedError(view, request(FEEDBACK_FORM_URL), networkError())
        client.onPageFinished(view, FEEDBACK_FORM_URL)
        assertEquals(FeedbackLoadState.FAILED, states.last())
    }

    @Test fun httpFailureIsReportedOnlyForTheMainPage() {
        view.start()
        val response = WebResourceResponse("text/html", "UTF-8", 503, "Unavailable", emptyMap(), ByteArrayInputStream(byteArrayOf()))
        view.webViewClient.onReceivedHttpError(view, request("https://example.com/image", main = false), response)
        assertEquals(FeedbackLoadState.LOADING, states.last())
        view.webViewClient.onReceivedHttpError(view, request(FEEDBACK_FORM_URL), response)
        assertEquals(FeedbackLoadState.FAILED, states.last())
    }

    @Test fun screenshotResultIsDeliveredOnceAndRejectsLocalFileUris() {
        val results = mutableListOf<Array<Uri>?>()
        view.webChromeClient!!.onShowFileChooser(view, ValueCallback { results += it }, chooser())
        assertEquals("image/*", pickerIntents.single().type)
        val uri = Uri.parse("content://documents/screenshot.png")
        view.finishFileSelection(Activity.RESULT_OK, Intent().setData(uri))
        view.finishFileSelection(Activity.RESULT_OK, Intent().setData(uri))
        assertEquals(1, results.size)
        assertArrayEquals(arrayOf(uri), results.single())
        view.webChromeClient!!.onShowFileChooser(view, ValueCallback { results += it }, chooser())
        view.finishFileSelection(Activity.RESULT_OK, Intent().setData(Uri.parse("file:///data/data/private")))
        assertNull(results.last())
    }

    @Test fun multipleUploadsRespectModeAndPickerCancellation() {
        val results = mutableListOf<Array<Uri>?>()
        val first = Uri.parse("content://documents/one.png")
        val second = Uri.parse("content://documents/two.png")
        val data = Intent().apply { clipData = ClipData.newRawUri("Screenshots", first).apply { addItem(ClipData.Item(second)) } }
        view.webChromeClient!!.onShowFileChooser(view, ValueCallback { results += it }, chooser(multiple = true))
        view.finishFileSelection(Activity.RESULT_OK, data)
        assertArrayEquals(arrayOf(first, second), results.single())
        view.webChromeClient!!.onShowFileChooser(view, ValueCallback { results += it }, chooser())
        view.finishFileSelection(Activity.RESULT_CANCELED, data)
        assertNull(results.last())
    }

    @Test fun replacingClosingOrMissingAPickerCompletesCallbacksWithCancellation() {
        val results = mutableListOf<Array<Uri>?>()
        val callback = ValueCallback<Array<Uri>> { results += it }
        view.webChromeClient!!.onShowFileChooser(view, callback, chooser())
        view.webChromeClient!!.onShowFileChooser(view, callback, chooser())
        assertEquals(1, results.size)
        assertNull(results.single())
        view.release()
        assertEquals(2, results.size)
        assertNull(results.last())
        view.release()
        assertEquals(2, results.size)
    }

    @Test fun missingPickerOffersBrowserFallbackAndCancelsUpload() {
        pickerAvailable = false
        val results = mutableListOf<Array<Uri>?>()
        assertTrue(view.webChromeClient!!.onShowFileChooser(view, ValueCallback { results += it }, chooser()))
        assertEquals(1, pickerErrors)
        assertEquals(1, results.size)
        assertNull(results.single())
    }

    private fun chooser(multiple: Boolean = false) = object : WebChromeClient.FileChooserParams() {
        override fun getMode() = if (multiple) MODE_OPEN_MULTIPLE else MODE_OPEN
        override fun getAcceptTypes() = arrayOf("image/*")
        override fun isCaptureEnabled() = false
        override fun getTitle(): CharSequence? = null
        override fun getFilenameHint(): String? = null
        override fun createIntent() = Intent(Intent.ACTION_GET_CONTENT).setType("image/*")
    }

    private fun request(url: String, main: Boolean = true, gesture: Boolean = false) = object : WebResourceRequest {
        override fun getUrl() = Uri.parse(url)
        override fun isForMainFrame() = main
        override fun isRedirect() = false
        override fun hasGesture() = gesture
        override fun getMethod() = "GET"
        override fun getRequestHeaders() = emptyMap<String, String>()
    }

    private fun networkError() = object : WebResourceError() {
        override fun getErrorCode() = -2
        override fun getDescription(): CharSequence = "No connection"
    }
}
