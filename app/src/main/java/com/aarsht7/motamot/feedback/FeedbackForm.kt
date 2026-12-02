package com.aarsht7.motamot.feedback

import android.net.Uri

const val FEEDBACK_FORM_URL = "https://tally.so/r/X5WeyL"

/** Public context only. No account, progress, contact details or device identifiers. */
fun feedbackFormUri(appVersion: String, deckVersion: Int, androidVersion: String): Uri =
    Uri.parse(FEEDBACK_FORM_URL).buildUpon()
        .appendQueryParameter("app_version", appVersion)
        .apply { if (deckVersion > 0) appendQueryParameter("deck_version", deckVersion.toString()) }
        .appendQueryParameter("android_version", androidVersion)
        .build()

internal enum class FeedbackNavigation { FORM, BROWSER, BLOCK }

internal fun feedbackNavigation(uri: Uri, userGesture: Boolean): FeedbackNavigation {
    if (uri.scheme != "https" || uri.host.isNullOrBlank() || uri.userInfo != null ||
        uri.port !in listOf(-1, 443)) return FeedbackNavigation.BLOCK
    return when {
        uri.host.equals("tally.so", ignoreCase = true) &&
            (uri.path == "/r/X5WeyL" || uri.path?.startsWith("/r/X5WeyL/") == true) -> FeedbackNavigation.FORM
        userGesture -> FeedbackNavigation.BROWSER
        else -> FeedbackNavigation.BLOCK
    }
}
