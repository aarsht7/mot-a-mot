package com.aarsht7.motamot

import android.content.Context
import android.content.res.Configuration
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.graphics.Rect
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import android.os.Bundle
import android.view.ViewGroup
import androidx.test.core.app.ApplicationProvider
import com.aarsht7.motamot.model.*
import com.aarsht7.motamot.widget.PracticeWidgetProvider
import com.aarsht7.motamot.widget.WidgetUpdates
import com.aarsht7.motamot.widget.WidgetViews
import com.aarsht7.motamot.widget.WidgetText
import com.aarsht7.motamot.data.codec
import android.util.TypedValue
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h892dp-notnight-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetViewsTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val time = WidgetTime(1_800_000_000_000, 10_000, 4)
    private val card = WidgetCard("apprendre", "apprendre", "to learn", "Nous apprenons ensemble.", "We learn together.", "verb")
    private val session = WidgetSession("test-session", List(15) { card.copy(wordId = "apprendre-$it") })
    private fun render(session: WidgetSession = this.session, theme: ThemeMode = ThemeMode.LIGHT, compact: Boolean = false): View {
        val reviews = session.undo?.let { mapOf(it.wordId to Review(lastEventId = it.eventId)) }.orEmpty()
        val data = LearningData(preferences = Preferences(theme = theme), reviews = reviews, widgetSessions = mapOf(7 to session))
        return WidgetViews.build(context, 7, data, session, time, compact).apply(context, FrameLayout(context))
    }

    @Test fun `question and answer show one face with accessible practice buttons`() {
        val question = render()
        assertEquals("apprendre", question.findViewById<TextView>(R.id.widget_prompt).text.toString())
        assertEquals("1 / 15", question.findViewById<TextView>(R.id.widget_progress).text.toString())
        assertEquals(View.VISIBLE, question.findViewById<View>(R.id.widget_reveal).visibility)
        assertEquals(View.GONE, question.findViewById<View>(R.id.widget_ratings).visibility)
        assertEquals("French · Verb", question.findViewById<TextView>(R.id.widget_type).text.toString())
        val answer = render(session.copy(revealed = true))
        assertEquals("to learn", answer.findViewById<TextView>(R.id.widget_prompt).text.toString())
        assertEquals(View.GONE, answer.findViewById<View>(R.id.widget_reveal).visibility)
        assertEquals(View.VISIBLE, answer.findViewById<View>(R.id.widget_ratings).visibility)
        assertNotNull(answer.findViewById<View>(R.id.widget_known).contentDescription)
        assertEquals("Reveal answer", question.findViewById<View>(R.id.widget_reveal).contentDescription.toString())
        assertEquals("I know this answer", answer.findViewById<View>(R.id.widget_known).contentDescription.toString())
        capture(question, "widget-expanded-light")
    }

    @Test fun `manual dark theme overrides a light launcher and completion offers immediate refresh`() {
        val dark = render(theme = ThemeMode.DARK)
        assertEquals(context.getColor(R.color.mot_dark_text), dark.findViewById<TextView>(R.id.widget_prompt).currentTextColor)
        capture(dark, "widget-expanded-dark")
        val done = render(session.copy(position = 15, finishedAt = time))
        assertEquals("New deck now", done.findViewById<View>(R.id.widget_reveal).contentDescription.toString())
        assertEquals(View.GONE, done.findViewById<View>(R.id.widget_ratings).visibility)
        assertTrue(done.findViewById<TextView>(R.id.widget_type).text.startsWith("Next deck after "))
    }

    @Test fun `sentence and noun metadata remain clear`() {
        val noun = session.copy(cards = listOf(card.copy(wordId = "maison", french = "la maison", kind = "noun", gender = "f")))
        assertEquals("French · Noun · feminine", render(noun).findViewById<TextView>(R.id.widget_type).text.toString())
        val sentence = session.copy(cards = listOf(card.copy(sentence = true)))
        val view = render(sentence)
        assertEquals(card.example, view.findViewById<TextView>(R.id.widget_prompt).text.toString())
        assertEquals("French · Sentence", view.findViewById<TextView>(R.id.widget_type).text.toString())
    }

    @Test fun `practice intents are immutable broadcasts and capture the card face`() {
        val intent = WidgetViews.action(context, 7, WidgetAction.KNOWN, session.copy(revealed = true))
        assertTrue(intent.isBroadcast)
        assertTrue(intent.isImmutable)
        val saved = shadowOf(intent).savedIntent
        assertEquals(PracticeWidgetProvider::class.java.name, saved.component!!.className)
        assertEquals(WidgetUpdates.ACTION, saved.action)
        assertEquals("KNOWN", saved.getStringExtra(WidgetUpdates.OP))
        assertTrue(saved.getBooleanExtra(WidgetUpdates.REVEALED, false))
        assertEquals(session.id, saved.getStringExtra(WidgetUpdates.SESSION))
        assertNotEquals(intent, WidgetViews.action(context, 7, WidgetAction.KNOWN, session))
    }

    @Test fun `informal cards show their level and register on both faces without formal tags`() {
        val informal = session.copy(cards = listOf(card.copy(level = CefrLevel.B1, informal = true)))
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) for (revealed in listOf(false, true)) {
            val view = render(informal.copy(revealed = revealed), theme)
            val metadata = view.findViewById<TextView>(R.id.widget_type)
            assertTrue(metadata.text.contains("B1"))
            assertTrue(metadata.text.contains("Informal"))
            assertTrue(metadata.contentDescription.toString().contains("Informal"))
        }
        assertFalse(render().findViewById<TextView>(R.id.widget_type).text.contains("Formal"))
    }

    @Test fun `level metadata and empty levels fit the compact widget`() {
        val noun = session.copy(cards = listOf(card.copy(kind = "noun", gender = "f", level = CefrLevel.A1)))
        val view = render(noun, compact = true)
        measure(view, 220, 160)
        assertFits(view)
        assertEquals("n. f · A1", view.findViewById<TextView>(R.id.widget_type).text.toString())
        assertEquals("French · Noun · feminine · A1", view.findViewById<View>(R.id.widget_type).contentDescription.toString())
        val empty = render(session.copy(cards = emptyList(), level = CefrLevel.C2), compact = true)
        measure(empty, 220, 160)
        assertFits(empty)
        assertEquals("No words match these filters.", empty.findViewById<TextView>(R.id.widget_prompt).text.toString())
        assertEquals(View.GONE, empty.findViewById<View>(R.id.widget_ratings).visibility)
        assertEquals(context.getString(R.string.widget_open_app), empty.findViewById<View>(R.id.widget_reveal).contentDescription.toString())
    }

    @Test fun `half-height cards fit questions answers sentences undo and completion in both themes`() {
        val undo = WidgetUndo(session.cards[0].wordId, "widget-event", null, "2026-12-01")
        val active = session.copy(position = 1, undo = undo)
        val sentence = active.copy(cards = active.cards.map { it.copy(sentence = true,
            example = "Un billet pour Paris, s’il vous plaît.", exampleEnglish = "The school is at the end of the street.") })
        val finished = active.copy(position = 15, undo = undo.copy(wordId = active.cards.last().wordId), finishedAt = time)
        val cases = listOf(session, active, active.copy(revealed = true), sentence,
            sentence.copy(revealed = true), finished)
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) for (state in cases) {
            for ((width, height) in listOf(340 to 170, 220 to 160)) {
                val view = render(state, theme, compact = true)
                measure(view, width, height)
                assertFits(view)
                assertEquals(View.GONE, view.findViewById<View>(R.id.widget_hint).visibility)
                val prompt = view.findViewById<TextView>(R.id.widget_prompt)
                assertTrue(prompt.textSize >= 14f)
            }
        }
        capture(render(session, compact = true), "widget-light", 340, 170)
        capture(render(session.copy(revealed = true), compact = true), "widget-answer", 340, 170)
        capture(render(session, ThemeMode.DARK, compact = true), "widget-dark", 340, 170)
        capture(render(finished, compact = true), "widget-complete", 340, 170)
    }

    @Test @Config(sdk = [26]) fun `older Android switches layouts with launcher resize options`() {
        val manager = AppWidgetManager.getInstance(context)
        shadowOf(manager).addBoundWidget(7, AppWidgetProviderInfo().apply {
            provider = ComponentName(context, PracticeWidgetProvider::class.java)
            initialLayout = R.layout.widget_practice_compact
        })
        assertTrue(WidgetViews.compactSize(context, 7))
        manager.updateAppWidgetOptions(7, Bundle().apply { putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 320) })
        assertFalse(WidgetViews.compactSize(context, 7))
        manager.updateAppWidgetOptions(7, Bundle().apply { putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160) })
        assertTrue(WidgetViews.compactSize(context, 7))
    }

    @Test fun `longest published questions and answers fit two by two in both themes and large text`() {
        val words = codec.decodeFromString<Deck>(File("../content/deck.json").readText()).words
        val informal = words.filter { it.informal }
        val worst = listOf(words.maxBy { it.french.length }, words.maxBy { it.english.length },
            words.maxBy { it.example.length }, words.maxBy { it.exampleEnglish.length },
            informal.maxBy { it.french.length }, informal.maxBy { it.english.length },
            informal.maxBy { it.example.length }, informal.maxBy { it.exampleEnglish.length }).distinctBy { it.id }
        for (scale in listOf(1f, 2f)) {
            val host = context.createConfigurationContext(Configuration(context.resources.configuration).apply { fontScale = scale })
            for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK))
                for ((width, height) in listOf(110 to 110, 150 to 160, 180 to 180, 220 to 160, 340 to 340))
                    for (word in worst) for (sentence in listOf(false, true))
                        for (reverse in listOf(false, true)) for (revealed in listOf(false, true)) {
                            val snapshot = WidgetCard(word.id, word.french, word.english, word.example, word.exampleEnglish,
                                word.kind, word.gender, sentence, word.level, word.informal)
                            var state = WidgetSession("longest", List(15) { snapshot.copy(wordId = "${word.id}-$it") }, position = 14,
                                reverse = reverse, revealed = revealed, level = word.level)
                            val whole = if (revealed) snapshot.answer(reverse) else snapshot.prompt(reverse)
                            val pieces = mutableListOf<String>()
                            var parts = 0
                            while (true) {
                                val data = LearningData(preferences = Preferences(theme = theme), widgetSessions = mapOf(7 to state))
                                val view = WidgetViews.build(host, 7, data, state, time, compact = height < 280,
                                    widthDp = width, heightDp = height).apply(host, FrameLayout(host))
                                measure(view, width, height)
                                assertFits(view)
                                val prompt = view.findViewById<TextView>(R.id.widget_prompt)
                                val floor = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f, host.resources.displayMetrics)
                                assertTrue("Unreadable text: $width x $height, $scale", prompt.textSize + 0.1f >= floor)
                                val narrow = width < 220 || height < 160 || (height < 280 && scale > 1.3f)
                                val budget = when {
                                    height < 160 -> height - 56 - if (scale <= 1.3f) (16 * scale).toInt() else 0
                                    narrow -> height - 104
                                    height < 280 -> height - 112
                                    else -> height - 154 - (48 * scale).toInt()
                                }
                                val part = WidgetText.part(host, whole, state.textOffset,
                                    width - if (narrow) 8 else if (height < 280) 16 else 32, budget.coerceAtLeast(24))
                                assertEquals("Displayed part must match the preserved reading offset", part.text, prompt.text.toString())
                                pieces += whole.substring(state.textOffset, part.end)
                                if (width == 180 && height == 180 && scale == 1f && word.id == "encore-faudrait-il" &&
                                    !sentence && !reverse && !revealed && parts == 0)
                                    capture(view, "widget-2x2-longest-${theme.name.lowercase()}", width, height)
                                if (!part.more) {
                                    assertEquals(if (revealed) View.VISIBLE else View.GONE, view.findViewById<View>(R.id.widget_ratings).visibility)
                                    break
                                }
                                assertEquals(View.GONE, view.findViewById<View>(R.id.widget_ratings).visibility)
                                assertEquals(if (revealed) "Continue the answer" else "Continue the question",
                                    view.findViewById<View>(R.id.widget_reveal).contentDescription.toString())
                                state = state.copy(textOffset = part.end).validated()
                                assertTrue("Pagination must terminate", ++parts < whole.length)
                            }
                            assertEquals(whole, pieces.joinToString(""))
                        }
        }
    }

    @Test fun `square widget header provides one full size undo target`() {
        val old = session.cards.first()
        val undo = WidgetUndo(old.wordId, "event", null, "2026-12-01")
        val active = session.copy(position = 1, undo = undo)
        val data = LearningData(reviews = mapOf(old.wordId to Review(lastEventId = "event")))
        val view = WidgetViews.build(context, 7, data, active, time, widthDp = 150, heightDp = 160)
            .apply(context, FrameLayout(context))
        measure(view, 150, 160)
        assertFits(view)
        assertTrue(view.findViewById<View>(R.id.widget_header).contentDescription.toString().startsWith("Undo the last widget review"))
        assertEquals(View.GONE, view.findViewById<View>(R.id.widget_undo).visibility)
    }

    private fun measure(view: View, width: Int, height: Int) {
        repeat(2) {
            view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, width, height)
        }
    }

    private fun assertFits(root: View) {
        fun check(view: View) {
            if (view.visibility != View.VISIBLE) return
            if (view !== root) {
                val bounds = Rect()
                view.getDrawingRect(bounds)
                (root as ViewGroup).offsetDescendantRectToMyCoords(view, bounds)
                assertTrue("View ${view.id} leaves the card: $bounds", bounds.left >= 0 && bounds.top >= 0 && bounds.right <= root.width && bounds.bottom <= root.height)
            }
            if (view is TextView && view.text.isNotEmpty()) {
                val layout = requireNotNull(view.layout)
                assertTrue("Text clipped: ${view.text}", (0 until layout.lineCount).all { layout.getEllipsisCount(it) == 0 })
                assertTrue("Text exceeds its height: ${view.text}", layout.height <= view.height - view.compoundPaddingTop - view.compoundPaddingBottom)
                assertEquals("Text is missing its ending: ${view.text}", view.text.length, layout.getLineEnd(layout.lineCount - 1))
            }
            val decorativeBrand = view.id == R.id.widget_brand && root.findViewById<View>(R.id.widget_header) != null
            if (!decorativeBrand && view.id in setOf(R.id.widget_reveal, R.id.widget_again, R.id.widget_known, R.id.widget_undo, R.id.widget_brand, R.id.widget_header)) {
                assertTrue("Touch target is too small", view.height >= 48 && view.width >= 48)
            }
            if (view is ViewGroup) for (index in 0 until view.childCount) check(view.getChildAt(index))
        }
        check(root)
    }

    private fun capture(view: View, name: String, width: Int = 340, height: Int = 340) {
        measure(view, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File("build/screenshots/$name.png").apply { parentFile?.mkdirs() }.outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }
}
