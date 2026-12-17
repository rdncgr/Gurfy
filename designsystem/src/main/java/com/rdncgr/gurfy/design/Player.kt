package com.rdncgr.gurfy.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import com.composeunstyled.UnstyledButton
import com.composeunstyled.UnstyledSlider
import com.composeunstyled.rememberSliderState

// Oynatıcıya özel bileşenler. Material'in hazır görünümü yerine Compose Unstyled'ın stilsiz
// davranışları (sürükleme, erişilebilirlik, odak) üstüne kendi çizimimiz.

/** Buzlu cam yüzey: arkadaki kapak rengini gösteren yarı saydam zemin ve ince açık kenar. */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(Radius.l),
    tint: Color = Color.White,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .clip(shape)
            .background(tint.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape),
        content = content,
    )
}

/**
 * Şarkı ilerleme çubuğu. İnce bir çizgi; dokununca kalınlaşır ve tutamak belirir.
 * [fraction] dışarıdan gelen konum (0..1). Sürükleme bitince [onSeek] yeni konumla çağrılır.
 */
@Composable
fun SeekBar(
    fraction: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    onScrub: (Float?) -> Unit = {},
    spectrum: ((FloatArray) -> Unit)? = null,
    playing: Boolean = false,
) {
    val state = rememberSliderState(initialValue = fraction)
    val interaction = remember { MutableInteractionSource() }
    val dragged by interaction.collectIsDraggedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val active = dragged || pressed
    val seek by rememberUpdatedState(onSeek)
    val scrub by rememberUpdatedState(onScrub)

    // Kullanıcı tutmuyorken çubuk çalan konumu izler
    if (!active && kotlin.math.abs(state.value - fraction) > 0.0005f) state.value = fraction
    LaunchedEffect(state, interaction) {
        var wasActive = false
        snapshotFlow { (dragged || pressed) to state.value }.collect { (now, v) ->
            if (now) scrub(v)
            if (wasActive && !now) { seek(v); scrub(null) }
            wasActive = now
        }
    }

    val track by animateDpAsState(if (active) 8.dp else 4.dp, Motion.standard(), label = "track")
    val thumb by animateDpAsState(if (active) 20.dp else 0.dp, Motion.bouncy(), label = "thumb")
    UnstyledSlider(
        state = state,
        interactionSource = interaction,
        modifier = modifier.fillMaxWidth().height(if (spectrum != null) 64.dp else Sizes.touch),
        track = {
            if (spectrum != null) EqualizerTrack(state.value, spectrum, playing && !active, color)
            else Box(
                Modifier.fillMaxWidth().height(track).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(state.value).clip(CircleShape).background(color))
            }
        },
        thumb = {
            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(thumb).clip(CircleShape).background(Color.White))
            }
        },
    )
}

/**
 * Zaman çizgisi yerine ekolayzer: çalan sesin frekans bantlarına göre oynayan çubuklar. Çalınmış kısım vurgu
 * renginde, kalan kısım soluk. [spectrum] her karede 0..1 seviyeleri doldurur; duraklatınca çubuklar söner.
 */
@Composable
private fun EqualizerTrack(fraction: Float, spectrum: (FloatArray) -> Unit, playing: Boolean, color: Color) {
    val bars = 48
    val target = remember { FloatArray(bars) }
    val heights = remember { FloatArray(bars) }
    var frame by remember { mutableLongStateOf(0L) }
    val read by rememberUpdatedState(spectrum)
    LaunchedEffect(playing) {
        while (true) {
            withFrameNanos { frame = it }
            if (playing) read(target) else target.fill(0f)
            var moving = false
            for (i in 0 until bars) {
                val t = target[i]
                val h = heights[i]
                // Hızlı yükselir, yavaş düşer (gerçek ekolayzer hissi)
                heights[i] = if (t > h) h + (t - h) * 0.55f else maxOf(t, h - 0.035f)
                if (heights[i] > 0.001f) moving = true
            }
            if (!playing && !moving) break
        }
    }
    val rest = Color.White.copy(alpha = 0.22f)
    Canvas(Modifier.fillMaxWidth().height(56.dp)) {
        frame // her karede yeniden çiz
        val gap = 3.dp.toPx()
        val w = (size.width - gap * (bars - 1)) / bars
        val minH = 3.dp.toPx()
        val mid = size.height / 2
        val played = fraction * size.width
        for (i in 0 until bars) {
            val x = i * (w + gap)
            val h = minH + heights[i] * (size.height - minH)
            drawRoundRect(
                color = if (x + w / 2 <= played) color else rest,
                topLeft = Offset(x, mid - h / 2),
                size = Size(w, h),
                cornerRadius = CornerRadius(w / 2, w / 2),
            )
        }
    }
}

/** Basınca hafifçe küçülen, bırakınca yaylanarak geri gelen düğme. */
@Composable
fun BouncyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    background: Color = Color.Transparent,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.86f else 1f, Motion.bouncy(), label = "press")
    val color = if (enabled) contentColor else contentColor.copy(alpha = 0.38f)
    UnstyledButton(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        backgroundColor = background,
        contentColor = color,
        interactionSource = interaction,
        indication = null,
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        // Material'in Icon ve Text'i kendi LocalContentColor'ını okur (Unstyled'ınkini değil)
        CompositionLocalProvider(LocalContentColor provides color) { content() }
    }
}

/** Büyük çal / duraklat düğmesi: vurgu renginde daire, simge yumuşakça değişir. */
@Composable
fun PlayPauseButton(
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    iconColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    BouncyButton(onClick = onClick, background = color, contentColor = iconColor, modifier = modifier.size(size)) {
        AnimatedContent(
            targetState = playing,
            transitionSpec = {
                (scaleIn(Motion.bouncy(), 0.6f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.6f) + fadeOut())
            },
            label = "playPause",
        ) { p ->
            Icon(
                if (p) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = "Çal / duraklat",
                modifier = Modifier.size(size * 0.5f),
            )
        }
    }
}

/** Çalıyor göstergesi: zıplayan üç çubuk (Lottie). Duraklatınca donar. */
@Composable
fun PlayingBars(
    playing: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val comp by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.eq_bars))
    val progress by animateLottieCompositionAsState(
        comp, iterations = LottieConstants.IterateForever, isPlaying = playing, restartOnPlay = false,
    )
    val props = rememberLottieDynamicProperties(
        rememberLottieDynamicProperty(LottieProperty.COLOR, color.toArgb(), "**"),
    )
    LottieAnimation(comp, { progress }, modifier = modifier.size(Sizes.iconSmall), dynamicProperties = props)
}
