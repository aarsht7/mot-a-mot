package com.aarsht7.motamot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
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
@Config(sdk = [35], qualifiers = "w412dp-h892dp-mdpi-notnight")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetViewsTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val time = WidgetTime(1_800_000_000_000, 10_000, 4)
    private val card = WidgetCard("apprendre", "apprendre", "to learn", "Nous apprenons ensemble.", "We learn together.", "verb")
    private val session = WidgetSession("test-session", List(15) { card.copy(wordId = "apprendre-$it") })
    private fun render(session: WidgetSession = this.session, theme: ThemeMode = ThemeMode.LIGHT): View {
        val data = LearningData(preferences = Preferences(theme = theme), widgetSessions = mapOf(7 to session))
        return WidgetViews.build(context, 7, data, session, time).apply(context, FrameLayout(context))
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
        capture(question, "widget-light")
        capture(answer, "widget-answer")
    }

    @Test fun `manual dark theme overrides a light launcher and completion offers immediate refresh`() {
        val dark = render(theme = ThemeMode.DARK)
        assertEquals(context.getColor(R.color.mot_dark_text), dark.findViewById<TextView>(R.id.widget_prompt).currentTextColor)
        capture(dark, "widget-dark")
        val done = render(session.copy(position = 15, finishedAt = time))
        assertEquals("New deck now", done.findViewById<TextView>(R.id.widget_reveal).text.toString())
        assertEquals(View.GONE, done.findViewById<View>(R.id.widget_ratings).visibility)
        assertTrue(done.findViewById<TextView>(R.id.widget_type).text.startsWith("Next deck after "))
        capture(done, "widget-complete")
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

    private fun capture(view: View, name: String) {
        val width = 340
        val height = 340
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File("build/screenshots/$name.png").apply { parentFile?.mkdirs() }.outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }
}
