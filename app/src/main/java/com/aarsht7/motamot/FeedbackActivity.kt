package com.aarsht7.motamot

import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.aarsht7.motamot.feedback.feedbackFormUri
import com.aarsht7.motamot.feedback.openFeedbackForm
import com.aarsht7.motamot.model.ThemeMode
import com.aarsht7.motamot.ui.FeedbackScreen
import com.aarsht7.motamot.ui.MotTheme

class FeedbackActivity : ComponentActivity() {
    companion object {
        const val EXTRA_DECK_VERSION = "com.aarsht7.motamot.DECK_VERSION"
    }

    private lateinit var formUri: Uri

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val background = getColor(R.color.mot_dark_background)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(background),
            navigationBarStyle = SystemBarStyle.dark(background))
        formUri = feedbackFormUri(BuildConfig.VERSION_NAME,
            intent.getIntExtra(EXTRA_DECK_VERSION, 0), "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        if (openForm()) return
        setContent {
            MotTheme(ThemeMode.DARK) {
                FeedbackScreen(onBack = ::finish, onRetry = { openForm() })
            }
        }
    }

    private fun openForm(): Boolean {
        val opened = openFeedbackForm(this, formUri)
        // Closing the tab returns straight to Settings, without an empty activity or relaunch.
        if (opened) finish()
        return opened
    }
}
