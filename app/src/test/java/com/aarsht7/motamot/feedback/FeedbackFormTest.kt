package com.aarsht7.motamot.feedback

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FeedbackFormTest {
    @Test fun urlContainsOnlyPublicVersionContext() {
        val uri = feedbackFormUri("1.0.0-dev", 5, "15 (API 35)")
        assertEquals("https", uri.scheme)
        assertEquals("tally.so", uri.host)
        assertEquals("/r/X5WeyL", uri.path)
        assertEquals(setOf("app_version", "deck_version", "android_version"), uri.queryParameterNames)
        assertEquals("1.0.0-dev", uri.getQueryParameter("app_version"))
        assertEquals("5", uri.getQueryParameter("deck_version"))
        assertEquals("15 (API 35)", uri.getQueryParameter("android_version"))
    }

    @Test fun unknownDeckVersionIsNotSent() {
        assertNull(feedbackFormUri("1.0.0-dev", 0, "8").getQueryParameter("deck_version"))
    }
}
