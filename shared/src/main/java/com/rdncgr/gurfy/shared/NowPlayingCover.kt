package com.rdncgr.gurfy.shared

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.rdncgr.gurfy.design.Motion
import com.rdncgr.gurfy.design.Radius
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Şimdi çalıyor ekranının büyük kapağı. Kapak rengiyle parlayan gölge; duraklatınca küçülür, çalınca
 * yaylanarak büyür. Sola kaydırınca sonraki, sağa kaydırınca önceki şarkı.
 */
@Composable
fun SwipeCover(song: Song, playing: Boolean, onNext: () -> Unit, onPrevious: () -> Unit) {
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    val next by rememberUpdatedState(onNext)
    val previous by rememberUpdatedState(onPrevious)
    val scale by animateFloatAsState(if (playing) 1f else 0.86f, Motion.bouncy(), label = "coverScale")
    val glow = MaterialTheme.colorScheme.primary
    val threshold = with(LocalDensity.current) { 96.dp.toPx() }
    val shape = RoundedCornerShape(Radius.xl)

    Box(
        Modifier
            .padding(horizontal = 28.dp, vertical = 20.dp)
            .fillMaxWidth()
            .wrapContentWidth(Alignment.CenterHorizontally)
            .fillMaxWidth(0.7f) // ekran genişliğinin %70'i: kontrollere ve ekolayzere yer kalsın
            .aspectRatio(1f),
    ) {
        AsyncImage(
            model = Graph.subsonic.coverUrl(song.coverArt, 800),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = offset.value
                    rotationZ = offset.value / 40f
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - (abs(offset.value) / (threshold * 4)).coerceIn(0f, 0.7f)
                }
                .shadow(elevation = 36.dp, shape = shape, ambientColor = glow, spotColor = glow)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                val v = offset.value
                                when {
                                    v < -threshold -> {
                                        offset.animateTo(-threshold * 4, tween(160)); next(); offset.snapTo(0f)
                                    }
                                    v > threshold -> {
                                        offset.animateTo(threshold * 4, tween(160)); previous(); offset.snapTo(0f)
                                    }
                                    else -> offset.animateTo(0f, Motion.bouncy())
                                }
                            }
                        },
                        onDragCancel = { scope.launch { offset.animateTo(0f, Motion.bouncy()) } },
                    ) { change, amount ->
                        change.consume()
                        scope.launch { offset.snapTo(offset.value + amount) }
                    }
                },
        )
    }
}
