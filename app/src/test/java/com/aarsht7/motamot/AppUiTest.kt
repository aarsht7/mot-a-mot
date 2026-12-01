package com.aarsht7.motamot

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.inspector.WindowInspector
import androidx.lifecycle.ViewModelProvider
import com.aarsht7.motamot.data.codec
import com.aarsht7.motamot.model.Destination
import com.aarsht7.motamot.model.LearningData
import com.aarsht7.motamot.model.Preferences
import com.aarsht7.motamot.model.ThemeMode
import kotlinx.serialization.encodeToString
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Before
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

    @Before fun freshProgress() {
        val model = ViewModelProvider(ui.activity)[StudyViewModel::class.java]
        ui.waitUntil(15000) { !model.state.value.loading }
        ui.runOnIdle {
            model.importBackup(codec.encodeToString(LearningData(welcomed = true,
                preferences = Preferences(theme = ThemeMode.LIGHT))))
            model.navigate(Destination.STUDY)
            model.clearNotice()
        }
        ui.waitForIdle()
    }

    private fun start() {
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
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithText("How to practise").performScrollTo().performClick()
        ui.onNodeWithText("A small daily ritual.").assertIsDisplayed()
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Let's learn"))
        ui.onNodeWithText("Let's learn").performClick()
    }

    private fun capture(name: String) {
        ui.waitForIdle()
        val file = File("build/screenshots/$name.png").apply { parentFile?.mkdirs() }
        ui.runOnIdle {
            val roots = WindowInspector.getGlobalWindowViews().filter { it.width > 0 && it.height > 0 }
                .ifEmpty { listOf(ui.activity.window.decorView) }
            val bitmap = Bitmap.createBitmap(roots.maxOf { it.width }, roots.maxOf { it.height }, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            roots.forEach { it.draw(canvas) }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }
}
