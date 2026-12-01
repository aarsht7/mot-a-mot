package com.aarsht7.motamot.widget

import android.content.Context
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import java.text.BreakIterator
import java.util.Locale
import kotlin.math.roundToInt

/** Paginate at the readable font floor. TextView can then grow each part to fit its actual host. */
internal object WidgetText {
    const val MIN_SP = 14f
    data class Part(val text: String, val end: Int, val more: Boolean)

    fun part(context: Context, text: String, offset: Int, widthDp: Int, heightDp: Int): Part {
        require(text.isNotEmpty() && offset in text.indices)
        val metrics = context.resources.displayMetrics
        val width = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, widthDp.toFloat(), metrics).roundToInt().coerceAtLeast(1)
        val height = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, heightDp.toFloat(), metrics).roundToInt().coerceAtLeast(1)
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.SERIF
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, MIN_SP, metrics)
            textLocale = Locale.FRANCE
        }
        fun fits(end: Int): Boolean {
            val value = text.substring(offset, end).trim()
            val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, width)
                .setIncludePad(true).setBreakStrategy(LineBreaker.BREAK_STRATEGY_SIMPLE)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE).build()
            return layout.height <= height && (0 until layout.lineCount).all { layout.getLineMax(it) <= width + 0.5f }
        }
        if (fits(text.length)) return Part(text.substring(offset).trim(), text.length, false)
        val characters = BreakIterator.getCharacterInstance(Locale.FRANCE).apply { setText(text) }
        val boundaries = buildList {
            var next = characters.following(offset)
            while (next != BreakIterator.DONE) { add(next); next = characters.next() }
        }
        var low = 0
        var high = boundaries.lastIndex
        var end = boundaries.first()
        while (low <= high) {
            val middle = (low + high) / 2
            if (fits(boundaries[middle])) { end = boundaries[middle]; low = middle + 1 }
            else high = middle - 1
        }
        // Prefer a complete word; only break a word when even one word cannot fit.
        val wordEnd = (end - 1 downTo offset + 1).firstOrNull { text[it].isWhitespace() }
        if (wordEnd != null) end = wordEnd + 1
        while (end < text.length && text[end].isWhitespace()) end++
        return Part(text.substring(offset, end).trim(), end, end < text.length)
    }
}
