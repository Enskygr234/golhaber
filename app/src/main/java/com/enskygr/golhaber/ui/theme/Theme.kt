package com.enskygr.golhaber.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.enskygr.golhaber.R

data class Palette(
    val green: Color,
    val onGreen: Color,
    val live: Color,
    val gold: Color,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
)

private val Light = Palette(
    green = Color(0xFF0B6B3F), onGreen = Color.White,
    live = Color(0xFFCF1F2B), gold = Color(0xFF8A5C00),
    bg = Color(0xFFF1F3EE), surface = Color.White, surface2 = Color(0xFFE5EAE1), line = Color(0xFFDCE2D8),
    text = Color(0xFF15211A), muted = Color(0xFF5A675F),
)

private val Dark = Palette(
    green = Color(0xFF4CC38A), onGreen = Color(0xFF06170E),
    live = Color(0xFFFF6A6E), gold = Color(0xFFF2C14E),
    bg = Color(0xFF0E1512), surface = Color(0xFF17211C), surface2 = Color(0xFF233029), line = Color(0xFF2A3931),
    text = Color(0xFFEEF3EF), muted = Color(0xFF9AA9A0),
)

private val LocalPalette = staticCompositionLocalOf { Dark }

/** Uygulamanın renkleri: açık ve koyu temaya göre değişir. */
object GH {
    val Green: Color @Composable get() = LocalPalette.current.green
    val OnGreen: Color @Composable get() = LocalPalette.current.onGreen
    val Live: Color @Composable get() = LocalPalette.current.live
    val Gold: Color @Composable get() = LocalPalette.current.gold
    val Bg: Color @Composable get() = LocalPalette.current.bg
    val Surface: Color @Composable get() = LocalPalette.current.surface
    val Surface2: Color @Composable get() = LocalPalette.current.surface2
    val Line: Color @Composable get() = LocalPalette.current.line
    val Text: Color @Composable get() = LocalPalette.current.text
    val Muted: Color @Composable get() = LocalPalette.current.muted

    // Çim: iki temada da aynı
    val Pitch = Color(0xFF0B5D38)
    val PitchStripe = Color(0xFF0E6841)
    val Chalk = Color(0xFFF4F8F2)
    val ChalkDim = Color(0xFFC5DACD)

    // Kartlar ve form kutuları
    val CardYellow = Color(0xFFF2C230)
    val CardRed = Color(0xFFD3222C)
    val Win = Color(0xFF15803D)
    val Draw = Color(0xFF66756C)
    val Loss = Color(0xFFC42530)

    /** Başlıklar ve skorlar için dar yazı tipi. */
    val Display = FontFamily(
        Font(R.font.barlow_condensed_600, FontWeight.SemiBold),
        Font(R.font.barlow_condensed_700, FontWeight.Bold),
    )
}

private val Body = FontFamily(
    Font(R.font.barlow_400, FontWeight.Normal),
    Font(R.font.barlow_500, FontWeight.Medium),
    Font(R.font.barlow_600, FontWeight.SemiBold),
    Font(R.font.barlow_700, FontWeight.Bold),
)

private fun TextStyle.body() = copy(fontFamily = Body)

private val typography = Typography().run {
    copy(
        bodyLarge = bodyLarge.body(), bodyMedium = bodyMedium.body(), bodySmall = bodySmall.body(),
        labelLarge = labelLarge.body(), labelMedium = labelMedium.body(), labelSmall = labelSmall.body(),
        titleLarge = titleLarge.body(), titleMedium = titleMedium.body(), titleSmall = titleSmall.body(),
    )
}

object ThemeMode {
    const val SYSTEM = 0
    const val LIGHT = 1
    const val DARK = 2
}

@Composable
fun isDark(mode: Int): Boolean = when (mode) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun GolHaberTheme(dark: Boolean, content: @Composable () -> Unit) {
    val p = if (dark) Dark else Light
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = p.green, onPrimary = p.onGreen, primaryContainer = p.green, onPrimaryContainer = p.onGreen,
        secondary = p.gold, background = p.bg, onBackground = p.text, surface = p.surface, onSurface = p.text,
        surfaceVariant = p.surface2, onSurfaceVariant = p.muted, surfaceContainer = p.surface,
        surfaceContainerHigh = p.surface2, surfaceContainerHighest = p.surface2,
        outline = p.line, outlineVariant = p.line, error = p.live,
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
