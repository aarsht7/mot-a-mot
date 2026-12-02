package com.aarsht7.motamot.feedback

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import com.aarsht7.motamot.R

/** Use the browser's form controls; WebView's select popup can leave this form blocked. */
internal fun openFeedbackForm(context: Context, formUri: Uri): Boolean {
    val background = context.getColor(R.color.mot_dark_background)
    val colors = CustomTabColorSchemeParams.Builder()
        .setToolbarColor(background)
        .setNavigationBarColor(background)
        .setNavigationBarDividerColor(background)
        .build()
    val tab = CustomTabsIntent.Builder()
        .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
        .setDefaultColorSchemeParams(colors)
        .setShowTitle(true)
        .build()
    return try {
        // No pinned browser or service lookup: Android uses the user's browser, which
        // opens a regular browser window if it doesn't support Custom Tabs.
        tab.launchUrl(context, formUri)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
