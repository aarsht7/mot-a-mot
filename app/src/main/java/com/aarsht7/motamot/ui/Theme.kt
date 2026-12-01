package com.aarsht7.motamot.ui

import android.content.res.Resources
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aarsht7.motamot.R
import com.aarsht7.motamot.model.Knowledge
import com.aarsht7.motamot.model.ThemeMode

@Immutable
data class SemanticColors(val container: Color, val content: Color)

@Immutable
data class MotThemeColors(
    val scheme: ColorScheme,
    val navigation: Color,
    val accent: Color,
    val cappuccino: Color,
    val transparent: Color,
    val known: SemanticColors,
    val learning: SemanticColors,
    val unknown: SemanticColors,
) {
    fun knowledge(knowledge: Knowledge): SemanticColors = when (knowledge) {
        Knowledge.KNOWN -> known
        Knowledge.LEARNING -> learning
        Knowledge.AGAIN -> unknown
        Knowledge.NEW -> SemanticColors(scheme.primaryContainer, scheme.onPrimaryContainer)
    }
}

private val LocalMotColors = staticCompositionLocalOf<MotThemeColors> { error("MotTheme is required") }

val MaterialTheme.motColors: MotThemeColors
    @Composable get() = LocalMotColors.current

/** All hex values live in colors.xml. Explicit IDs keep manual appearance independent of system mode. */
private fun loadColors(resources: Resources, dark: Boolean): MotThemeColors {
    fun color(light: Int, night: Int = light): Color = Color(resources.getColor(if (dark) night else light, null))
    val primary = color(R.color.mot_light_primary, R.color.mot_dark_primary)
    val onPrimary = color(R.color.mot_light_on_primary, R.color.mot_dark_on_primary)
    val primaryContainer = color(R.color.mot_light_primary_container, R.color.mot_dark_primary_container)
    val onPrimaryContainer = color(R.color.mot_light_on_primary_container, R.color.mot_dark_on_primary_container)
    val secondary = color(R.color.mot_light_secondary, R.color.mot_dark_secondary)
    val onSecondary = color(R.color.mot_light_on_secondary, R.color.mot_dark_on_secondary)
    val secondaryContainer = color(R.color.mot_light_secondary_container, R.color.mot_dark_secondary_container)
    val onSecondaryContainer = color(R.color.mot_light_on_secondary_container, R.color.mot_dark_on_secondary_container)
    val background = color(R.color.mot_light_background, R.color.mot_dark_background)
    val text = color(R.color.mot_light_text, R.color.mot_dark_text)
    val surface = color(R.color.mot_light_surface, R.color.mot_dark_surface)
    val raised = color(R.color.mot_light_surface_raised, R.color.mot_dark_surface_raised)
    val muted = color(R.color.mot_light_text_secondary, R.color.mot_dark_text_secondary)
    val outline = color(R.color.mot_light_control_outline, R.color.mot_dark_control_outline)
    val border = color(R.color.mot_light_border, R.color.mot_dark_border)
    val navigation = color(R.color.mot_light_navigation, R.color.mot_dark_navigation)
    val known = SemanticColors(color(R.color.mot_light_known_container, R.color.mot_dark_known_container),
        color(R.color.mot_light_known, R.color.mot_dark_known))
    val unknown = SemanticColors(color(R.color.mot_light_unknown_container, R.color.mot_dark_unknown_container),
        color(R.color.mot_light_unknown, R.color.mot_dark_unknown))
    val inverseSurface = color(R.color.mot_light_inverse_surface, R.color.mot_dark_inverse_surface)
    val inverseText = color(R.color.mot_light_inverse_text, R.color.mot_dark_inverse_text)
    val inversePrimary = color(R.color.mot_light_inverse_primary, R.color.mot_dark_inverse_primary)
    val transparent = color(R.color.mot_transparent)

    // Map every Material role used by controls, fields, switches, dialogs, sheets and snackbars.
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
        inversePrimary = inversePrimary,
        secondary = secondary, onSecondary = onSecondary,
        secondaryContainer = secondaryContainer, onSecondaryContainer = onSecondaryContainer,
        tertiary = secondary, onTertiary = onSecondary,
        tertiaryContainer = secondaryContainer, onTertiaryContainer = onSecondaryContainer,
        background = background, onBackground = text,
        surface = surface, onSurface = text,
        surfaceVariant = raised, onSurfaceVariant = muted,
        surfaceTint = primary,
        inverseSurface = inverseSurface, inverseOnSurface = inverseText,
        error = unknown.content, onError = onPrimary,
        errorContainer = unknown.container, onErrorContainer = text,
        outline = outline, outlineVariant = border, scrim = color(R.color.mot_scrim),
        surfaceBright = surface, surfaceDim = background,
        surfaceContainerLowest = background, surfaceContainerLow = surface,
        surfaceContainer = surface, surfaceContainerHigh = surface, surfaceContainerHighest = raised,
        primaryFixed = color(R.color.mot_light_primary_container),
        primaryFixedDim = color(R.color.mot_dark_primary),
        onPrimaryFixed = color(R.color.mot_light_primary), onPrimaryFixedVariant = color(R.color.mot_light_primary),
        secondaryFixed = color(R.color.mot_light_secondary_container), secondaryFixedDim = color(R.color.mot_cappuccino),
        onSecondaryFixed = color(R.color.mot_light_text), onSecondaryFixedVariant = color(R.color.mot_light_text),
        tertiaryFixed = color(R.color.mot_light_secondary_container), tertiaryFixedDim = color(R.color.mot_cappuccino),
        onTertiaryFixed = color(R.color.mot_light_text), onTertiaryFixedVariant = color(R.color.mot_light_text),
    )
    return MotThemeColors(scheme, navigation,
        color(R.color.mot_light_accent, R.color.mot_dark_accent), color(R.color.mot_cappuccino), transparent,
        known, SemanticColors(secondaryContainer, onSecondaryContainer), unknown)
}

private val MotTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-1).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 33.sp, letterSpacing = (-0.6).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 1.sp),
)

@Composable
fun MotTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when(mode) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.DARK -> true; else -> false }
    val resources = LocalContext.current.resources
    val colors = remember(resources, dark) { loadColors(resources, dark) }
    CompositionLocalProvider(LocalMotColors provides colors, LocalTonalElevationEnabled provides false) {
        MaterialTheme(colorScheme = colors.scheme, typography = MotTypography, content = content)
    }
}
