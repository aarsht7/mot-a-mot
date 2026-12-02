package com.aarsht7.motamot

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.inspector.WindowInspector
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.aarsht7.motamot.data.codec
import com.aarsht7.motamot.model.*
import com.aarsht7.motamot.ui.LevelSelector
import com.aarsht7.motamot.ui.MotTheme
import com.aarsht7.motamot.ui.SwipeCard
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InformalLayoutTest {
    @get:Rule val ui = createComposeRule()
    private fun words() = codec.decodeFromString<Deck>(File("../content/deck.json").readText()).words

    @Test fun checkboxAndLevelPickerWrapWithoutOverlapAtDoubleTextScale() {
        val words = words()
        val selected = mutableStateOf<CefrLevel?>(null)
        val include = mutableStateOf(true)
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                MotTheme(ThemeMode.DARK) {
                    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                        .verticalScroll(rememberScrollState()).padding(24.dp)) {
                        LevelSelector(words, selected.value, { selected.value = it }, include.value, { include.value = it })
                    }
                }
            }
        }
        val picker = ui.onNodeWithTag("practice-level-picker").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        val checkbox = ui.onNodeWithTag("include-informal").assertIsDisplayed().assertIsOn().assertHeightIsAtLeast(48.dp)
        val pickerBounds = picker.fetchSemanticsNode().boundsInRoot
        val checkboxBounds = checkbox.fetchSemanticsNode().boundsInRoot
        assertTrue("Filters must wrap instead of overlapping", checkboxBounds.top >= pickerBounds.bottom ||
            checkboxBounds.left >= pickerBounds.right)
        capture("informal-filters-large")
        assertReadable(ui.onNodeWithText("Include informal", useUnmergedTree = true))
        checkbox.performClick().assertIsOff()
        picker.performClick()
        val expected = words.count { it.level == CefrLevel.A1 && !it.informal }
        ui.onNodeWithText("$expected words").assertIsDisplayed()
        ui.onNodeWithTag("practice-level-A1").performClick()
        ui.runOnIdle { assertEquals(CefrLevel.A1, selected.value) }
    }

    @Test fun informalTagAndLongCardStayReadableInBothThemesAndHaveNoFormalTag() {
        val word = words().filter { it.informal }.maxBy { it.french.length }
        val informal = mutableStateOf(true)
        val theme = mutableStateOf(ThemeMode.LIGHT)
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                MotTheme(theme.value) {
                    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                        .verticalScroll(rememberScrollState()).padding(24.dp)) {
                        SwipeCard(word.copy(informal = informal.value), revealed = true, reverse = false, reducedMotion = true,
                            onReveal = {}, onRate = { _, _ -> }, onRecallTime = { 0L }, onConjugate = {},
                            modifier = Modifier.fillMaxWidth().heightIn(min = 320.dp))
                    }
                }
            }
        }
        for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            ui.runOnIdle { theme.value = mode }
            capture("informal-card-${mode.name.lowercase()}")
            for (tag in listOf("informal-tag", "card-prompt", "translation", "card-note")) {
                val node = ui.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
                assertReadable(node)
            }
            ui.onNodeWithTag("informal-tag", useUnmergedTree = true).performScrollTo()
            capture("informal-card-${mode.name.lowercase()}")
        }
        ui.runOnIdle { informal.value = false }
        ui.onNodeWithTag("informal-tag", useUnmergedTree = true).assertDoesNotExist()
        ui.onNodeWithText("Formal").assertDoesNotExist()
    }

    private fun assertReadable(node: SemanticsNodeInteraction) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertTrue(layouts.isNotEmpty())
        layouts.forEach {
            assertFalse("Clipped '${it.layoutInput.text.text}': size=${it.size}, widthOverflow=${it.didOverflowWidth}, heightOverflow=${it.didOverflowHeight}, " +
                "paragraph=${it.multiParagraph.width}x${it.multiParagraph.height}, constraints=${it.layoutInput.constraints}, font=${it.layoutInput.style.fontSize}",
                it.hasVisualOverflow)
        }
    }

    private fun capture(name: String) {
        ui.runOnIdle {
            val root = WindowInspector.getGlobalWindowViews().last { it.width > 0 && it.height > 0 }
            val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            File("build/screenshots/$name.png").apply { parentFile?.mkdirs() }
                .outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }
}
