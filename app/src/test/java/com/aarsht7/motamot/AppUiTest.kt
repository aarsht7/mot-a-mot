package com.aarsht7.motamot

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h892dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun start() {
        try {
            ui.waitUntil(15000) { ui.onAllNodesWithText("A small daily ritual.").fetchSemanticsNodes().isNotEmpty() }
            ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Let's learn"))
            ui.onNodeWithText("Let's learn").performClick()
        } catch (error: Throwable) {
            runCatching { println(ui.onAllNodes(isRoot()).onLast().printToString()) }
            runCatching { capture("startup-failure") }
            throw error
        }
        ui.onNodeWithText("apprendre").assertIsDisplayed()
    }

    @Test fun revealSwipeAndUndo() {
        start()
        capture("study-light")
        ui.onNodeWithTag("reveal-area").performClick()
        ui.onNodeWithTag("translation", useUnmergedTree = true).assertTextEquals("to learn")
        ui.onNodeWithTag("study-card").performTouchInput { swipeLeft() }
        ui.onNodeWithText("être").assertIsDisplayed()
        ui.onNodeWithContentDescription("Undo last swipe").performClick()
        ui.onNodeWithText("apprendre").assertIsDisplayed()
        ui.onNodeWithTag("translation", useUnmergedTree = true).assertDoesNotExist()
        ui.onNodeWithText("0 / 15 today").assertIsDisplayed()
    }

    @Test fun conjugationAndDarkTheme() {
        start()
        ui.onNodeWithText("Conjugate").performClick()
        ui.onNodeWithText("apprenons").assertIsDisplayed()
        ui.onNodeWithText("Imparfait").performClick()
        ui.onNodeWithText("apprenions").assertIsDisplayed()
        capture("conjugation")
        ui.onNodeWithText("Back to the card").performScrollTo().performClick()
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithText("Dark").performScrollTo().performClick()
        ui.onNodeWithText("Study").performClick()
        capture("study-dark")
    }

    private fun capture(name: String) {
        ui.waitForIdle()
        val file = File("build/screenshots/$name.png").apply { parentFile?.mkdirs() }
        file.outputStream().use { ui.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
