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
