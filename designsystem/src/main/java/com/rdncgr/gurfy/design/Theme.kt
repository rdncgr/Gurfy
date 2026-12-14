package com.rdncgr.gurfy.design

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils

/** Tema türü. Açık tema ileride eklenecek. */
enum class ThemeVariant {
    /** Koyu gri (varsayılan). */
    Dark,
    /** Tam siyah: OLED ekranda pil tasarrufu. */
    Amoled,
}

/** Material renk şemasında olmayan, uygulamaya özel renkler. */
@Immutable
data class GurfyColors(
    val accent: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val genreTiles: List<Color>,
    /** Kapak / görsel üstündeki yazının okunması için koyu örtü. */
    val scrim: Color,
)

private val LocalGurfyColors = staticCompositionLocalOf<GurfyColors> { error("GurfyTheme dışında") }

/** Tasarım sistemine kısa erişim: Gurfy.colors, Gurfy.spacing… */
object Gurfy {
    val colors: GurfyColors
        @Composable get() = LocalGurfyColors.current
    val spacing = Spacing
    val radius = Radius
    val sizes = Sizes
    val motion = Motion
}

/**
 * Uygulamanın teması. [accent]: uygulamanın vurgu rengi (Sync sarı, Gurfy turkuaz).
 * Vurgu renginden ton ailesi üretilir: düğmeler, seçili sekmeler, seçim kutuları aynı renk ailesinden gelir.
 */
@Composable
fun GurfyTheme(
    accent: Color,
    variant: ThemeVariant = ThemeVariant.Dark,
    content: @Composable () -> Unit,
) {
    val scheme = remember(accent, variant) { colorScheme(accent, variant) }
    val extra = remember(accent) {
        GurfyColors(
            accent = accent,
            success = GurfyPalette.Success,
            warning = GurfyPalette.Warning,
            danger = GurfyPalette.Danger,
            genreTiles = GurfyPalette.GenreTiles,
            scrim = Color(0x99000000),
        )
    }
    CompositionLocalProvider(LocalGurfyColors provides extra) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = GurfyShapes,
            typography = GurfyTypography,
            content = content,
        )
    }
}

/** Rengin tonunu (açıklık) ve doygunluğunu değiştirir; öz renk (hue) aynı kalır. */
fun Color.tone(lightness: Float, saturation: Float? = null): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(toArgb(), hsl)
    hsl[2] = lightness.coerceIn(0f, 1f)
    if (saturation != null) hsl[1] = saturation.coerceIn(0f, 1f)
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun Color.saturation(): Float {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(toArgb(), hsl)
    return hsl[1]
}

/** Koyu renk şeması: nötrler sabit, vurgu ailesi [accent]'ten türetilir. */
fun colorScheme(accent: Color, variant: ThemeVariant = ThemeVariant.Dark): ColorScheme {
    val sat = accent.saturation()
    val p = GurfyPalette
    val amoled = variant == ThemeVariant.Amoled
    // Yüzeyler vurgu renginin (çalan şarkının kapak rengi) çok hafif bir tonunu alır: her şarkıda uygulama değişir
    fun Color.tint(f: Float) = if (amoled) this else lerp(this, accent.tone(0.30f), f)
    val bg = if (amoled) p.Ink0 else p.Ink2.tint(0.10f)
    return darkColorScheme(
        primary = accent,
        onPrimary = accent.tone(0.08f),
        primaryContainer = accent.tone(0.24f, sat * 0.55f),
        onPrimaryContainer = accent.tone(0.88f),
        inversePrimary = accent.tone(0.38f),

        secondary = p.Sage,
        onSecondary = p.Sage.tone(0.10f),
        // Seçili sekme / bölmeli düğme / çip: vurgu renginin soluk hali
        secondaryContainer = accent.tone(0.20f, sat * 0.35f),
        onSecondaryContainer = accent.tone(0.90f, sat * 0.6f),

        tertiary = p.Sage,
        onTertiary = p.Sage.tone(0.10f),
        tertiaryContainer = p.Sage.tone(0.22f),
        onTertiaryContainer = p.Sage.tone(0.88f),

        background = bg,
        onBackground = p.Text,
        surface = bg,
        onSurface = p.Text,
        surfaceVariant = p.Ink6.tint(0.10f),
        onSurfaceVariant = p.TextMuted,
        surfaceTint = accent,
        surfaceDim = bg,
        surfaceBright = p.Ink7.tint(0.10f),
        surfaceContainerLowest = if (amoled) p.Ink0 else p.Ink1.tint(0.08f),
        surfaceContainerLow = if (amoled) p.Ink1 else p.Ink3.tint(0.10f),
        surfaceContainer = if (amoled) p.Ink2 else p.Ink4.tint(0.12f),
        surfaceContainerHigh = if (amoled) p.Ink4 else p.Ink5.tint(0.12f),
        surfaceContainerHighest = p.Ink6.tint(0.12f),
        inverseSurface = p.Text,
        inverseOnSurface = p.Ink2,
        outline = p.LineStrong,
        outlineVariant = p.Line,
        error = p.Danger,
        onError = p.Danger.tone(0.10f),
        errorContainer = p.Danger.tone(0.22f),
        onErrorContainer = p.Danger.tone(0.88f),
        scrim = p.Ink0,
    )
}
