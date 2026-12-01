package com.aarsht7.motamot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.aarsht7.motamot.data.codec
import com.aarsht7.motamot.model.Deck
import com.aarsht7.motamot.model.ThemeMode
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
class AdaptiveCardTest {
    @get:Rule val ui = createComposeRule()

    @Test fun `narrow card respects double font scale and grows to show every detail`() {
        val word = codec.decodeFromString<Deck>(File("../content/deck.json").readText()).words.maxBy { it.french.length }
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                MotTheme(ThemeMode.DARK) {
                    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                        .verticalScroll(rememberScrollState()).padding(24.dp)) {
                        SwipeCard(word, revealed = true, reverse = false, reducedMotion = true,
                            onReveal = {}, onRate = { _, _ -> }, onRecallTime = { 0L }, onConjugate = {},
                            modifier = Modifier.fillMaxWidth().heightIn(min = 320.dp))
                    }
                }
            }
        }
        for (tag in listOf("card-prompt", "translation", "card-example", "card-example-english", "card-note")) {
            val layouts = mutableListOf<TextLayoutResult>()
            ui.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo()
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertTrue(layouts.isNotEmpty())
            layouts.forEach { result ->
                assertFalse("Clipped $tag at double font scale", result.hasVisualOverflow)
                assertEquals(2f, result.layoutInput.density.fontScale, 0f)
                assertEquals(result.layoutInput.text.length, result.getLineEnd(result.lineCount - 1))
            }
            if (tag == "card-prompt") assertTrue(layouts.single().layoutInput.style.fontSize.value >= 20f)
        }
    }
}
