package com.aarsht7.motamot

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.aarsht7.motamot.model.ThemeMode
import com.aarsht7.motamot.ui.FeedbackScreen
import com.aarsht7.motamot.ui.MotTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeedbackUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun missingBrowserOffersAccessibleRetryAndReturnToSettings() {
        var retries = 0
        var backs = 0
        ui.setContent {
            MotTheme(ThemeMode.DARK) {
                FeedbackScreen(onBack = { backs++ }, onRetry = { retries++ })
            }
        }
        ui.onNodeWithText("Couldn't open feedback").assertIsDisplayed()
        ui.onNodeWithTag("retry-feedback").performScrollTo().assertIsDisplayed().performClick()
        ui.runOnIdle { assertEquals(1, retries) }
        ui.onNodeWithText("Back to Settings").performScrollTo().assertIsDisplayed().performClick()
        ui.onNodeWithContentDescription("Back to Settings").assertIsDisplayed().performClick()
        ui.runOnIdle { assertEquals(2, backs) }
    }
}
