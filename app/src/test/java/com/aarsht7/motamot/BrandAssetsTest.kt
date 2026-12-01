package com.aarsht7.motamot

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BrandAssetsTest {
    private fun themed(dark: Boolean): Context {
        val app = ApplicationProvider.getApplicationContext<Context>()
        return app.createConfigurationContext(Configuration(app.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        })
    }

    private fun pixels(drawable: Drawable, size: Int = 108): Bitmap =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
            drawable.setBounds(0, 0, size, size)
            drawable.draw(Canvas(it))
        }

    @Test fun launcherFollowsThePhoneThemeAndSupportsThemedIcons() {
        for (dark in listOf(false, true)) {
            val context = themed(dark)
            val expected = context.getColor(if (dark) R.color.mot_dark_background else R.color.mot_light_background)
            val icon = context.getDrawable(R.mipmap.ic_launcher) as AdaptiveIconDrawable
            assertEquals(expected, (icon.background as ColorDrawable).color)
            assertNotNull(icon.monochrome)
            val legacy = pixels(requireNotNull(context.getDrawable(R.drawable.ic_launcher)))
            assertEquals(expected, legacy.getPixel(1, 1))
            legacy.recycle()
            val foreground = pixels(icon.foreground)
            for (y in 0 until 108) for (x in 0 until 108) if (Color.alpha(foreground.getPixel(x, y)) > 0) {
                assertTrue("Logo must stay inside the adaptive icon safe zone", x in 21..87 && y in 21..87)
            }
            foreground.recycle()
            capture(context, dark)
        }
    }

    @Test fun headerWordmarksHaveTransparentBackgroundsAndExplicitPalettes() {
        val lightContext = themed(false)
        for ((resource, ink) in listOf(R.drawable.brand_wordmark_light to R.color.mot_light_brand_ink,
            R.drawable.brand_wordmark_dark to R.color.mot_dark_brand_ink)) {
            // Explicit variants must also work when the app theme differs from the phone's theme.
            val bitmap = pixels(requireNotNull(lightContext.getDrawable(resource)), 200)
            assertEquals(0, Color.alpha(bitmap.getPixel(0, 0)))
            val expected = lightContext.getColor(ink)
            assertTrue((0 until bitmap.width).any { x -> (0 until bitmap.height).any { y -> bitmap.getPixel(x, y) == expected } })
            bitmap.recycle()
        }
    }

    private fun capture(context: Context, dark: Boolean) {
        val bitmap = Bitmap.createBitmap(620, 250, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(context.getColor(if (dark) R.color.mot_dark_background else R.color.mot_light_background))
        requireNotNull(context.getDrawable(R.mipmap.ic_launcher)).apply { setBounds(24, 24, 226, 226); draw(canvas) }
        requireNotNull(context.getDrawable(if (dark) R.drawable.brand_wordmark_dark else R.drawable.brand_wordmark_light))
            .apply { setBounds(350, 28, 570, 218); draw(canvas) }
        File("build/screenshots/brand-${if (dark) "dark" else "light"}.png").apply { parentFile?.mkdirs() }
            .outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
}
