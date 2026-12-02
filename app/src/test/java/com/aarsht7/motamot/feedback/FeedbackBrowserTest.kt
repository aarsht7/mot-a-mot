package com.aarsht7.motamot.feedback

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import androidx.browser.customtabs.CustomTabsIntent
import com.aarsht7.motamot.BuildConfig
import com.aarsht7.motamot.FeedbackActivity
import com.aarsht7.motamot.R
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35])
class FeedbackBrowserTest {
    private lateinit var activity: ActivityController<Activity>

    @Before fun setup() {
        activity = Robolectric.buildActivity(Activity::class.java).setup()
    }

    @After fun cleanup() { activity.pause().stop().destroy() }

    @Test fun launchesDarkBrowserTabWithTheExactFormUrlAndRegularBrowserFallback() {
        val uri = feedbackFormUri("1.0.0-dev", 5, "15 (API 35)")
        assertTrue(openFeedbackForm(activity.get(), uri))
        val intent = shadowOf(activity.get()).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(uri, intent.data)
        assertTrue(intent.hasExtra(CustomTabsIntent.EXTRA_SESSION))
        assertEquals(CustomTabsIntent.COLOR_SCHEME_DARK,
            intent.getIntExtra(CustomTabsIntent.EXTRA_COLOR_SCHEME, -1))
        val colors = CustomTabsIntent.getColorSchemeParams(intent, CustomTabsIntent.COLOR_SCHEME_DARK)
        assertEquals(activity.get().getColor(R.color.mot_dark_background), colors.toolbarColor)
        assertEquals(activity.get().getColor(R.color.mot_dark_background), colors.navigationBarColor)
        // No Chrome requirement or Custom Tabs service dependency; a regular browser
        // can handle the same ACTION_VIEW if it doesn't support the tab extras.
        assertNull(intent.component)
        assertNull(intent.getPackage())
        assertNull(shadowOf(activity.get()).nextStartedActivity)
    }

    @Test fun missingOrBlockedBrowserReturnsFailureInsteadOfLeavingABlankPage() {
        for (error in listOf(ActivityNotFoundException("No browser"), SecurityException("Browser blocked"))) {
            val context = object : ContextWrapper(activity.get()) {
                override fun startActivity(intent: Intent, options: Bundle?) { throw error }
            }
            assertFalse(openFeedbackForm(context, feedbackFormUri("1.0.0-dev", 5, "15")))
        }
    }

    @Test fun feedbackActivityLaunchesOnceWithCurrentContextAndFinishesForDirectReturn() {
        val intent = Intent(activity.get(), FeedbackActivity::class.java)
            .putExtra(FeedbackActivity.EXTRA_DECK_VERSION, 5)
        val feedback = Robolectric.buildActivity(FeedbackActivity::class.java, intent).create()
        try {
            val opened = shadowOf(feedback.get()).nextStartedActivity
            assertEquals("/r/X5WeyL", opened.data?.path)
            assertEquals(BuildConfig.VERSION_NAME, opened.data?.getQueryParameter("app_version"))
            assertEquals("5", opened.data?.getQueryParameter("deck_version"))
            assertTrue(feedback.get().isFinishing)
            assertNull(shadowOf(feedback.get()).nextStartedActivity)
        } finally { feedback.destroy() }
    }
}
