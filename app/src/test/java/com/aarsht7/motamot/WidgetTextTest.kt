package com.aarsht7.motamot

import android.content.Context
import android.graphics.Typeface
import android.text.Layout
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.aarsht7.motamot.data.codec
import com.aarsht7.motamot.model.Deck
import com.aarsht7.motamot.widget.WidgetText
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetTextTest {
    @Test fun `trailing spaces at line wraps do not waste the rest of a page`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val text = codec.decodeFromString<Deck>(File("../content/deck.json").readText()).words.maxBy { it.french.length }.french
        val part = WidgetText.part(context, text, 0, 172, 76)
        assertTrue("Use several readable lines before asking for another part", part.text.length >= 40)
    }
    @Test @Config(sdk = [26]) fun `readable pagination also works on Android eight`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val words = codec.decodeFromString<Deck>(File("../content/deck.json").readText()).words
        val text = words.maxBy { it.french.length }.french
        val part = WidgetText.part(context, text, 0, 102, 38)
        assertTrue(part.more)
        assertTrue(part.text.isNotBlank())
        assertTrue(part.end in 1 until text.length)
    }
    @Test fun `every published face has readable complete parts at the minimum two by two size`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val words = codec.decodeFromString<Deck>(File("../content/deck.json").readText()).words
        val faces = words.flatMap { listOf(it.french, it.english, it.example, it.exampleEnglish) }.distinct()
        for (text in faces) {
            var offset = 0
            val all = StringBuilder()
            while (offset < text.length) {
                // 110 x 110: 4dp margins, 48dp controls and a short progress line.
                val part = WidgetText.part(context, text, offset, 102, 38)
                assertTrue(part.end > offset)
                val view = TextView(context).apply {
                    typeface = Typeface.SERIF
                    breakStrategy = Layout.BREAK_STRATEGY_SIMPLE
                    hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NONE
                    setAutoSizeTextTypeUniformWithConfiguration(14, 28, 1, TypedValue.COMPLEX_UNIT_SP)
                    this.text = part.text
                    measure(View.MeasureSpec.makeMeasureSpec(102, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(38, View.MeasureSpec.EXACTLY))
                    layout(0, 0, 102, 38)
                }
                assertTrue("Clipped page of: $text", view.layout.height <= 38)
                assertEquals(view.text.length, view.layout.getLineEnd(view.layout.lineCount - 1))
                assertTrue((0 until view.layout.lineCount).all { view.layout.getLineMax(it) <= 102.5f })
                assertTrue(view.textSize >= 14f)
                all.append(text.substring(offset, part.end))
                offset = part.end
            }
            assertEquals(text, all.toString())
        }
    }
}
