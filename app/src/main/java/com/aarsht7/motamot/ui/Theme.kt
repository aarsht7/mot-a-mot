package com.aarsht7.motamot.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aarsht7.motamot.model.ThemeMode

private val Light = lightColorScheme(
    primary = Color(0xFF276650), onPrimary = Color.White,
    primaryContainer = Color(0xFFE0EDE3), onPrimaryContainer = Color(0xFF214D3D),
    secondary = Color(0xFF616F63), secondaryContainer = Color(0xFFE8ECE5),
    background = Color(0xFFF5F4F0), onBackground = Color(0xFF1B2922),
    surface = Color(0xFFFFFEFA), onSurface = Color(0xFF1B2922),
    surfaceVariant = Color(0xFFEDEEE7), onSurfaceVariant = Color(0xFF626A62),
    outline = Color(0xFF788078), outlineVariant = Color(0xFFDFE2D9),
    error = Color(0xFFA44833), errorContainer = Color(0xFFF8E7DF),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF9CD0AD), onPrimary = Color(0xFF163A2A),
    primaryContainer = Color(0xFF284738), onPrimaryContainer = Color(0xFFC7E9CE),
    secondary = Color(0xFFB3C0B1), secondaryContainer = Color(0xFF303C33),
    background = Color(0xFF121A16), onBackground = Color(0xFFF0F1E8),
    surface = Color(0xFF1C2821), onSurface = Color(0xFFF0F1E8),
    surfaceVariant = Color(0xFF28352B), onSurfaceVariant = Color(0xFFAFBAAE),
    outline = Color(0xFF8C998D), outlineVariant = Color(0xFF38473B),
    error = Color(0xFFFFB69B), errorContainer = Color(0xFF4E3026),
)

@Composable
fun MotTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when(mode) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.DARK -> true; else -> false }
    MaterialTheme(
        colorScheme = if(dark) Dark else Light,
        typography = Typography(
            displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-1).sp),
            headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 33.sp, letterSpacing = (-0.6).sp),
            titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
            titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 24.sp),
            bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
            bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
            bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
            labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
            labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 1.sp),
        ), content = content,
    )
}
