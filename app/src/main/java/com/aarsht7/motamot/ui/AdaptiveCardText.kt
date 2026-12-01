package com.aarsht7.motamot.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp

/** Prefer a few lines, then let the card grow at a readable size instead of clipping the text. */
@Composable
internal fun AdaptiveCardText(text: String, style: TextStyle, minSp: Int, maxSp: Int,
                              preferredLines: Int, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = constraints.maxWidth
        fun sized(size: Int): TextStyle {
            val display = ((size - 20f) / 24f).coerceIn(0f, 1f)
            return style.copy(fontSize = size.sp, lineHeight = (size * (1.3f - 0.18f * display)).sp,
                letterSpacing = if (style.letterSpacing.value < 0) (style.letterSpacing.value * display).sp else style.letterSpacing)
        }
        val size = remember(text, style, width, density, minSp, maxSp, preferredLines) {
            var low = minSp
            var high = maxSp
            var best = minSp
            while (low <= high) {
                val candidate = (low + high) / 2
                val layout = measurer.measure(text, sized(candidate),
                    constraints = Constraints(maxWidth = width))
                if (!layout.hasVisualOverflow && layout.lineCount <= preferredLines) {
                    best = candidate
                    low = candidate + 1
                } else high = candidate - 1
            }
            best
        }
        Text(text, modifier.fillMaxWidth(), style = sized(size))
    }
}
