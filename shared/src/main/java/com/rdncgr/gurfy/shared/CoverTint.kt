package com.rdncgr.gurfy.shared

import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * Kapak odaklı tasarım: çalan şarkının kapağı uygulamanın rengini ve arka planını belirler.
 * Kapaktan çıkan renk koyu zeminde okunacak açıklığa getirilir; kapak yoksa uygulamanın kendi rengi kalır.
 */

/** Şarkının kapak (radyoda logo) adresi; küçük boyut renk ve bulanık zemin için yeter. */
fun artUrl(song: Song?, size: Int): String? = when {
    song == null -> null
    song.isRadio -> song.logo
    else -> Graph.subsonic.coverUrl(song.coverArt, size)
}

/** Kapak adresinden çıkan renkler bir kez hesaplanır (aynı albüm tekrar çalınca beklemez). */
private val tintCache = mutableStateMapOf<String, Color>()

/** Çalan şarkının kapağından vurgu rengi. Hesaplanana kadar önceki renk, kapak yoksa [fallback]. */
@Composable
fun rememberCoverAccent(song: Song?, fallback: Color): Color {
    val url = artUrl(song, 96)
    val context = LocalContext.current
    var last by remember { mutableStateOf(fallback) }
    LaunchedEffect(url) {
        if (url == null) { last = fallback; return@LaunchedEffect }
        tintCache[url]?.let { last = it; return@LaunchedEffect }
        val color = try {
            val result = context.imageLoader.execute(
                ImageRequest.Builder(context).data(url).size(96).allowHardware(false).build(),
            )
            val bmp = (result.drawable as? BitmapDrawable)?.bitmap
            bmp?.let { withContext(Dispatchers.Default) { pickAccent(Palette.from(it).maximumColorCount(16).generate()) } }
        } catch (e: Exception) {
            null
        }
        last = color ?: fallback
        if (color != null) tintCache[url] = color
    }
    return if (url == null) fallback else last
}

/** Paletten canlı bir renk seçer ve koyu zeminde okunacak hale getirir. Gri kapakta null (uygulama rengi kalsın). */
private fun pickAccent(p: Palette): Color? {
    val swatch = p.vibrantSwatch ?: p.lightVibrantSwatch ?: p.mutedSwatch ?: p.dominantSwatch ?: return null
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(swatch.rgb, hsl)
    if (hsl[1] < 0.12f) return null
    hsl[1] = hsl[1].coerceIn(0.40f, 0.85f)
    hsl[2] = hsl[2].coerceIn(0.62f, 0.74f)
    return Color(ColorUtils.HSLToColor(hsl))
}

/**
 * Arka planda çalan şarkının bulanık kapağı. [strength] 0..1: ana ekranlarda üstte hafif bir parıltı,
 * şimdi çalıyor ekranında bütün ekran. Android 12 öncesinde bulanıklık yok; küçük resim büyütülerek yumuşar.
 */
@Composable
fun AmbientBackdrop(song: Song?, strength: Float, modifier: Modifier = Modifier) {
    val bg = MaterialTheme.colorScheme.background
    Box(modifier.fillMaxSize().background(bg)) {
        Crossfade(artUrl(song, 64), animationSpec = tween(900), label = "backdrop") { url ->
            if (url != null) AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.30f + 0.40f * strength,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.45f + 0.55f * strength)
                    .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(60.dp) else Modifier),
            )
        }
        // Resmin alt kenarı zemine erir; yazılar her kapakta okunur kalır
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to bg.copy(alpha = 0.35f - 0.15f * strength),
                    (0.35f + 0.45f * strength) to bg.copy(alpha = 0.55f),
                    (0.45f + 0.55f * strength).coerceAtMost(1f) to bg,
                ),
            ),
        )
    }
}

