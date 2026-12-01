package com.aarsht7.motamot

import android.content.Context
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
        assertEquals("No C2 words yet.", empty.findViewById<TextView>(R.id.widget_prompt).text.toString())
        assertEquals(View.GONE, empty.findViewById<View>(R.id.widget_ratings).visibility)
        assertEquals("Open Mot à Mot", empty.findViewById<View>(R.id.widget_reveal).contentDescription.toString())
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
            }
            if (view.id in setOf(R.id.widget_reveal, R.id.widget_again, R.id.widget_known, R.id.widget_undo, R.id.widget_brand)) {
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
