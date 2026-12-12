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
import com.aarsht7.motamot.model.Review
import com.aarsht7.motamot.model.Knowledge
import com.aarsht7.motamot.model.StudyMode
import com.aarsht7.motamot.model.CefrLevel
import com.aarsht7.motamot.model.matchesLevel
import kotlinx.serialization.encodeToString
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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
        ui.waitUntil(15000) {
            // Deck parsing finishes on IO; drain its main-thread continuation in Robolectric.
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            !model.state.value.loading
        }
        org.junit.Assert.assertNull(model.state.value.error)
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

    @Test fun privacyPolicyIsAvailableFromSettings() {
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithTag("privacy-policy").performScrollTo().performClick()
        ui.runOnIdle {
            val intent = org.robolectric.Shadows.shadowOf(ui.activity).nextStartedActivity
            org.junit.Assert.assertEquals(android.content.Intent.ACTION_VIEW, intent.action)
            org.junit.Assert.assertEquals("https://github.com/aarsht7/mot-a-mot/blob/main/docs/privacy.md", intent.dataString)
        }
    }

    @Test fun feedbackOpensFromSettingsWithTheDeckVersion() {
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithTag("open-feedback").performScrollTo().performClick()
        ui.runOnIdle {
            val intent = org.robolectric.Shadows.shadowOf(ui.activity).nextStartedActivity
            org.junit.Assert.assertEquals(FeedbackActivity::class.java.name, intent.component?.className)
            val model = ViewModelProvider(ui.activity)[StudyViewModel::class.java]
            org.junit.Assert.assertEquals(requireNotNull(model.state.value.deck).version,
                intent.getIntExtra(FeedbackActivity.EXTRA_DECK_VERSION, 0))
        }
    }

    @Test fun informalCheckboxFiltersCardsPersistsAndKeepsHiddenReviews() {
        val model = ViewModelProvider(ui.activity)[StudyViewModel::class.java]
        val review = Review(Knowledge.KNOWN, successes = 2, dueAt = Long.MAX_VALUE, reviews = 6)
        ui.runOnIdle {
            model.importBackup(codec.encodeToString(LearningData(welcomed = true,
                preferences = Preferences(theme = ThemeMode.LIGHT, practiceLevel = CefrLevel.A1),
                reviews = mapOf("salut" to review))))
        }
        ui.onNodeWithText("Words").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("salut !")
        ui.onNodeWithText("Salut !").assertIsDisplayed()
        ui.onNodeWithTag("informal-tag", useUnmergedTree = true).assertIsDisplayed()
        ui.onNodeWithText("Formal").assertDoesNotExist()
        ui.onNodeWithTag("include-informal").assertIsOn().performClick()
        ui.onNodeWithTag("include-informal").assertIsOff()
        ui.onNodeWithText("No words here yet.").assertIsDisplayed()
        ui.onNodeWithTag("informal-tag", useUnmergedTree = true).assertDoesNotExist()
        ui.runOnIdle {
            val data = codec.decodeFromString<LearningData>(model.export())
            org.junit.Assert.assertFalse(data.preferences.includeInformal)
            org.junit.Assert.assertEquals(CefrLevel.A1, data.preferences.practiceLevel)
            org.junit.Assert.assertEquals(review, data.reviews["salut"])
            val informalIds = model.state.value.deck!!.words.filter { it.informal }.map { it.id }.toSet()
            org.junit.Assert.assertTrue(model.state.value.queue.none { it in informalIds })
        }
        // Match the context that owns the ViewModel's repository.
        val saved = File(model.getApplication<android.app.Application>().filesDir, "learning-v1.json")
        try {
            ui.waitUntil(15000) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                runCatching { codec.decodeFromString<LearningData>(saved.readText()) }
                    .getOrNull()?.preferences?.includeInformal == false
            }
        } catch (error: ComposeTimeoutException) {
            throw AssertionError("Saved preferences missing at ${saved.path}; saved=${saved.takeIf { it.exists() }?.readText()}; notice=${model.state.value.notice}", error)
        }
        ui.activityRule.scenario.recreate()
        val recreated = ViewModelProvider(ui.activity)[StudyViewModel::class.java]
        ui.waitUntil(15000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            !recreated.state.value.loading
        }
        ui.onNodeWithTag("include-informal").assertIsOff()
        ui.runOnIdle { org.junit.Assert.assertEquals(review, recreated.state.value.data.reviews["salut"]) }
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithTag("include-informal").performScrollTo().assertIsOff().performClick()
        ui.onNodeWithTag("include-informal").assertIsOn()
        ui.onNodeWithText("Study").performClick()
        ui.onNodeWithTag("include-informal").assertIsOn()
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

    @Test fun shuffleKeepsTheFilteredRemainderAndLastReviewUndoable() {
        val model = ViewModelProvider(ui.activity)[StudyViewModel::class.java]
        val reviewed = ui.runOnIdle {
            model.preferences { it.copy(practiceLevel = CefrLevel.A1, includeInformal = false) }
            model.setMode(StudyMode.ALL)
            val id = model.state.value.queue.first()
            model.rate(false)
            model.markAssisted()
            id
        }
        ui.onNodeWithTag("translation", useUnmergedTree = true).assertExists()
        val before = model.state.value
        ui.onNodeWithContentDescription("Shuffle deck").assertIsDisplayed().assertIsEnabled()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        ui.onNodeWithTag("translation", useUnmergedTree = true).assertDoesNotExist()
        val after = model.state.value
        assertNotEquals(before.queue.first(), after.queue.first())
        assertEquals(before.queue.sorted(), after.queue.sorted())
        assertEquals(StudyMode.ALL, after.mode)
        assertEquals(before.data.preferences, after.data.preferences)
        assertEquals(before.data.reviews, after.data.reviews)
        assertEquals(before.data.dailyCounts, after.data.dailyCounts)
        assertEquals(1, after.sessionCount)
        assertFalse(after.assisted)
        assertTrue(after.canUndo)
        ui.onNodeWithTag("card-prompt", useUnmergedTree = true).assertTextEquals(requireNotNull(after.current).french)
        ui.onNodeWithContentDescription("Undo last swipe").performScrollTo().performClick()
        ui.runOnIdle {
            assertEquals(listOf(reviewed) + after.queue, model.state.value.queue)
            assertEquals(0, model.state.value.sessionCount)
        }
    }

    @Test fun shuffleSwapsTwoLearningCardsAndIsUnavailableWithFewerThanTwo() {
        val model = ViewModelProvider(ui.activity)[StudyViewModel::class.java]
        val shuffle = ui.onNodeWithContentDescription("Shuffle deck")
        shuffle.assertIsDisplayed()
        val pair = ui.runOnIdle {
            val ids = model.state.value.queue.take(2)
            model.rate(false)
            model.rate(false)
            model.setMode(StudyMode.LEARNING)
            assertEquals(ids, model.state.value.queue)
            ids
        }
        shuffle.performClick()
        ui.runOnIdle { assertEquals(pair.reversed(), model.state.value.queue) }
        shuffle.performClick()
        ui.runOnIdle {
            assertEquals(pair, model.state.value.queue)
            model.rate(true)
            model.reveal()
            model.shuffle()
            assertTrue(model.state.value.revealed)
            assertEquals(pair.drop(1), model.state.value.queue)
        }
        shuffle.assertDoesNotExist()
        ui.runOnIdle { model.rate(true) }
        shuffle.assertDoesNotExist()
        ui.runOnIdle {
            model.shuffle()
            assertTrue(model.state.value.queue.isEmpty())
        }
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

    @Test fun allWordsIncludesFutureReviewsAndSwitchesBetweenTheHomeFilters() {
        val model = ViewModelProvider(ui.activity)[StudyViewModel::class.java]
        val words = requireNotNull(model.state.value.deck).words
        val future = System.currentTimeMillis() + 86_400_000
        ui.runOnIdle {
            model.importBackup(codec.encodeToString(LearningData(welcomed = true,
                reviews = words.associate { it.id to Review(Knowledge.KNOWN, successes = 1, dueAt = future, reviews = 1) } +
                    (words.first().id to Review(Knowledge.LEARNING, dueAt = future, reviews = 1)),
                preferences = Preferences(theme = ThemeMode.LIGHT))))
            model.clearNotice()
        }
        ui.onNodeWithText("You're all caught up.").assertIsDisplayed()
        ui.onNodeWithTag("study-mode-all").performClick().assertIsSelected()
        ui.runOnIdle {
            org.junit.Assert.assertEquals(StudyMode.ALL, model.state.value.mode)
            org.junit.Assert.assertEquals(words.map { it.id }.toSet(), model.state.value.queue.toSet())
        }
        ui.onNodeWithText("apprendre").assertIsDisplayed()
        ui.onNodeWithText("Every word, including reviews scheduled for later.").assertIsDisplayed()
        capture("study-all-words")
        ui.onNodeWithTag("study-mode-learning").performClick().assertIsSelected()
        ui.runOnIdle { org.junit.Assert.assertEquals(1, model.state.value.queue.size) }
        ui.onNodeWithTag("study-mode-daily").performClick().assertIsSelected()
        ui.onNodeWithText("You're all caught up.").assertIsDisplayed()
        ui.onNodeWithTag("study-mode-all").performClick()
        ui.onNodeWithTag("reveal-area").performClick()
        ui.onNodeWithTag("translation", useUnmergedTree = true).assertTextEquals("to learn")
        // Selecting an already-active filter must not reset a revealed card or its recall session.
        ui.onNodeWithTag("study-mode-all").performClick()
        ui.onNodeWithTag("translation", useUnmergedTree = true).assertTextEquals("to learn")
        // A word opened from the library is a separate scope, even when its queue uses ALL scheduling.
        ui.runOnIdle { model.practice(words.first()) }
        ui.onNodeWithTag("study-mode-all").assertIsNotSelected()
        ui.runOnIdle { org.junit.Assert.assertEquals(1, model.state.value.queue.size) }
        ui.onNodeWithTag("study-mode-all").performClick().assertIsSelected()
        ui.runOnIdle {
            org.junit.Assert.assertFalse(model.state.value.singleWordPractice)
            org.junit.Assert.assertEquals(words.size, model.state.value.queue.size)
        }
    }

    @Test fun iconPracticeButtonsRevealRateAndUndo() {
        val model = ViewModelProvider(ui.activity)[StudyViewModel::class.java]
        ui.runOnIdle { model.preferences { it.copy(showRatingButtons = true) } }
        ui.onNodeWithTag("brand-logo").assertContentDescriptionEquals("Mot à Mot")
        ui.onNodeWithTag("reveal-button").assertContentDescriptionEquals("Reveal meaning").performClick()
        ui.onNodeWithTag("translation", useUnmergedTree = true).assertTextEquals("to learn")
        ui.onNodeWithTag("rate-again").assertContentDescriptionEquals("Review again").performClick()
        ui.onNodeWithText("être").assertIsDisplayed()
        ui.onNodeWithContentDescription("Undo last swipe").performClick()
        ui.onNodeWithText("apprendre").assertIsDisplayed()
        ui.onNodeWithTag("rate-known").assertContentDescriptionEquals("I know it")
    }

    @Test fun levelSelectionFiltersPracticeAndLibraryAndKeepsProgress() {
        val model = ViewModelProvider(ui.activity)[StudyViewModel::class.java]
        val words = requireNotNull(model.state.value.deck).words
        val saved = Review(Knowledge.KNOWN, successes = 2, reviews = 2, dueAt = Long.MAX_VALUE)
        ui.runOnIdle {
            model.importBackup(codec.encodeToString(LearningData(welcomed = true,
                reviews = mapOf(words.first().id to saved), preferences = Preferences(theme = ThemeMode.LIGHT))))
            model.clearNotice()
        }
        ui.onNodeWithTag("study-mode-all").performClick()
        ui.onNodeWithTag("practice-level-picker").performClick()
        capture("practice-levels")
        ui.onNodeWithTag("practice-level-A2").performScrollTo().performClick()
        ui.runOnIdle {
            org.junit.Assert.assertEquals(CefrLevel.A2, model.state.value.data.preferences.practiceLevel)
            org.junit.Assert.assertEquals(words.filter { it.matchesLevel(CefrLevel.A2) }.map { it.id }.toSet(),
                model.state.value.queue.toSet())
            org.junit.Assert.assertEquals(saved, model.state.value.data.reviews[words.first().id])
            val backup = codec.decodeFromString<LearningData>(model.export())
            org.junit.Assert.assertEquals(CefrLevel.A2, backup.preferences.practiceLevel)
        }
        capture("study-a2")
        ui.onNodeWithText("Words", useUnmergedTree = true).performClick()
        val count = words.count { it.matchesLevel(CefrLevel.A2) }
        ui.onNodeWithText("$count words", ignoreCase = true).assertIsDisplayed()
        ui.onNodeWithTag("practice-level-picker").assertTextContains("A2")
        ui.onNodeWithTag("practice-level-picker").performClick()
        ui.onNodeWithTag("practice-level-C2").performScrollTo().performClick()
        ui.onNodeWithText("Study", useUnmergedTree = true).performClick()
        if (words.none { it.matchesLevel(CefrLevel.C2) }) {
            ui.onNodeWithText("No C2 words yet.").assertIsDisplayed()
            ui.onNodeWithText("Show all levels").performScrollTo().performClick()
        } else {
            ui.onNodeWithTag("practice-level-picker").performClick()
            ui.onNodeWithTag("practice-level-all").performScrollTo().performClick()
        }
        ui.runOnIdle {
            org.junit.Assert.assertNull(model.state.value.data.preferences.practiceLevel)
            org.junit.Assert.assertEquals(words.map { it.id }.toSet(), model.state.value.queue.toSet())
            org.junit.Assert.assertEquals(saved, model.state.value.data.reviews[words.first().id])
        }
    }

    @Test fun longestSentenceGrowsTheCardWithoutClippingItsTranslationOrNotes() {
        val model = ViewModelProvider(ui.activity)[StudyViewModel::class.java]
        val word = requireNotNull(model.state.value.deck).words.maxBy { it.french.length }
        ui.runOnIdle { model.practice(word); model.reveal() }
        for (tag in listOf("card-prompt", "translation", "card-example", "card-example-english", "card-note")) {
            val layouts = mutableListOf<TextLayoutResult>()
            ui.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo()
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            org.junit.Assert.assertTrue(layouts.isNotEmpty())
            org.junit.Assert.assertTrue("$tag must not overflow", layouts.none { it.hasVisualOverflow })
            if (tag == "card-prompt") {
                org.junit.Assert.assertTrue(layouts.single().layoutInput.style.fontSize.value in 20f..43f)
                capture("study-longest-sentence")
            }
        }
        ui.runOnIdle { model.preferences { it.copy(reverse = true) } }
        val reverse = mutableListOf<TextLayoutResult>()
        ui.onNodeWithTag("card-prompt", useUnmergedTree = true).performScrollTo()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(reverse) }
        org.junit.Assert.assertEquals(word.english, reverse.single().layoutInput.text.text)
        org.junit.Assert.assertFalse(reverse.single().hasVisualOverflow)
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
