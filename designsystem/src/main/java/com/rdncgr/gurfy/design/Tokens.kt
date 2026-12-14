package com.rdncgr.gurfy.design

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Temel ölçüler (token): tasarımın tek kaynağı. Ekranlar renk, boşluk, köşe ve süre değerini
 * elle yazmaz, buradan ya da MaterialTheme üzerinden alır. Bir değer değişince bütün uygulama değişir.
 */

/** Ham renkler. Ekranlar bunları doğrudan değil, tema üzerinden (MaterialTheme.colorScheme, Gurfy.colors) kullanır. */
object GurfyPalette {
    // Uygulama vurgu renkleri
    val SyncYellow = Color(0xFFF2B84B)
    val GurfyTeal = Color(0xFF4BC3B4)

    // Koyu tema nötrleri (koyudan açığa)
    val Ink0 = Color(0xFF000000)
    val Ink1 = Color(0xFF0D0F11)
    val Ink2 = Color(0xFF121417) // arka plan
    val Ink3 = Color(0xFF16181C)
    val Ink4 = Color(0xFF1A1D22) // kartlar, alt çubuk
    val Ink5 = Color(0xFF202329)
    val Ink6 = Color(0xFF242830) // yükseltilmiş yüzey
    val Ink7 = Color(0xFF2A2E36)
    val Line = Color(0xFF33373F)
    val LineStrong = Color(0xFF5A5E66)
    val TextMuted = Color(0xFFA5A8AE)
    val Text = Color(0xFFECE9E2)

    val Sage = Color(0xFF8FB8A8) // ikincil vurgu

    // Durum renkleri
    val Success = Color(0xFF6BC18A)
    val Warning = Color(0xFFE9A23B)
    val Danger = Color(0xFFF2726B)

    /** Tür karoları: ada göre sabit bir renk seçilir. */
    val GenreTiles = listOf(
        Color(0xFF8C5A2B), Color(0xFF2F6B5E), Color(0xFF5B4B8A), Color(0xFF8A3B4F),
        Color(0xFF34618F), Color(0xFF6E7A2E), Color(0xFF7A4E7A), Color(0xFF3F6F3A),
    )

    /** Ekran üstü baloncuk (Android View) için yarı saydam beyaz. */
    val GlassWhite = Color(0x22FFFFFF)
}

/** Boşluk ölçeği (4'ün katları). */
object Spacing {
    val none = 0.dp
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp

    /** Ekran kenarı boşluğu. */
    val screen = 16.dp
}

/** Köşe yuvarlaklıkları. */
object Radius {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 28.dp
}

/** Öğe boyutları: kapaklar, simgeler, dokunma alanları. */
object Sizes {
    val icon = 24.dp
    val iconSmall = 18.dp
    val touch = 48.dp
    val coverSmall = 48.dp // şarkı satırı
    val coverMedium = 140.dp // albüm kartı
    val coverLarge = 320.dp // oynatıcı
    val miniPlayer = 64.dp
}

/** Hareket: süreler ve eğriler. */
object Motion {
    const val fast = 150
    const val medium = 250
    const val slow = 400

    fun <T> standard(duration: Int = medium) = tween<T>(duration, easing = FastOutSlowInEasing)
    fun <T> bouncy() = spring<T>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
    fun <T> smooth() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
}

/** Material şekilleri (köşe ölçeğinden). */
val GurfyShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.xs),
    small = RoundedCornerShape(Radius.s),
    medium = RoundedCornerShape(Radius.m),
    large = RoundedCornerShape(Radius.l),
    extraLarge = RoundedCornerShape(Radius.xl),
)

/**
 * Yazı ölçeği: başlıklar iri, çok kalın ve sıkı aralıklı (dergi kapağı etkisi); gövde yazısı sade.
 * Şimdilik sistem yazı tipi; kendi yazı tipi burada tanımlanacak.
 */
val GurfyTypography: Typography = Typography().let { t ->
    fun TextStyle.heavy(spacing: Float) = copy(fontWeight = FontWeight.Black, letterSpacing = spacing.sp)
    t.copy(
        displayLarge = t.displayLarge.heavy(-1.5f),
        displayMedium = t.displayMedium.heavy(-1.2f),
        displaySmall = t.displaySmall.heavy(-1f),
        headlineLarge = t.headlineLarge.heavy(-0.8f),
        headlineMedium = t.headlineMedium.heavy(-0.6f),
        headlineSmall = t.headlineSmall.heavy(-0.4f),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.2f).sp),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.Bold),
        labelSmall = t.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
    )
}
