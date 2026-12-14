package com.rdncgr.gurfy.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rdncgr.gurfy.design.ActionBar
import com.rdncgr.gurfy.design.ArtworkBox
import com.rdncgr.gurfy.design.ConfirmDialog
import com.rdncgr.gurfy.design.EmptyState
import com.rdncgr.gurfy.design.Gurfy
import com.rdncgr.gurfy.design.GurfyCard
import com.rdncgr.gurfy.design.GurfyLoading
import com.rdncgr.gurfy.design.HorizontalStrip
import com.rdncgr.gurfy.design.MediaCard
import com.rdncgr.gurfy.design.MediaRow
import com.rdncgr.gurfy.design.SectionHeader
import com.rdncgr.gurfy.design.Sizes
import com.rdncgr.gurfy.design.Spacing

/**
 * Gizli tasarım kataloğu: tasarım sistemindeki renkleri ve bileşenleri tek sayfada gösterir.
 * Ayarlar > Sürüm yazısına 5 kez dokununca açılır. Yeni bileşen eklenince buraya da örneği konur.
 */
@Composable
fun DesignCatalogScreen(nav: Nav) {
    var dialog by remember { mutableStateOf(false) }
    if (dialog) ConfirmDialog(
        title = "Şarkı silinsin mi?", text = "Bu işlem geri alınamaz.", confirmLabel = "Sil",
        destructive = true, onConfirm = { Graph.info("Örnek: silindi") }, onDismiss = { dialog = false },
    )
    val samples = listOf("Gece Yolculuğu" to "Örnek Sanatçı", "Mavi" to "Başka Sanatçı", "Yaz Sonu" to "Üçüncü Sanatçı")

    Column(Modifier.fillMaxSize()) {
        Header("Tasarım kataloğu", nav)
        LazyColumn(Modifier.fillMaxSize()) {
            item { SectionHeader("Renkler") }
            item { ColorSwatches() }

            item { SectionHeader("Yazı ölçeği") }
            item {
                Column(Modifier.padding(horizontal = Spacing.screen), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text("Başlık büyük", style = MaterialTheme.typography.headlineSmall)
                    Text("Başlık orta", style = MaterialTheme.typography.titleMedium)
                    Text("Gövde metni", style = MaterialTheme.typography.bodyMedium)
                    Text("Küçük açıklama", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            item { SectionHeader("Eylem çubuğu") }
            item {
                ActionBar(
                    primaryLabel = "Çal", primaryIcon = Icons.Filled.PlayArrow, onPrimary = {},
                    secondaryLabel = "Karışık", secondaryIcon = Icons.Filled.Shuffle,
                ) {
                    IconButton(onClick = {}) { Icon(Icons.Filled.MoreVert, contentDescription = "Diğer") }
                }
            }

            item { SectionHeader("Liste satırı", actionLabel = "Tümü") }
            items(samples.withIndex().toList()) { (i, s) ->
                MediaRow(
                    title = s.first, subtitle = s.second, highlighted = i == 0,
                    artwork = { SampleArt(Sizes.coverSmall, i) }, onClick = {},
                ) {
                    IconButton(onClick = {}) { Icon(Icons.Filled.MoreVert, contentDescription = "Diğer") }
                }
            }

            item { SectionHeader("Şerit kartları") }
            item {
                HorizontalStrip {
                    items(samples.withIndex().toList()) { (i, s) ->
                        MediaCard(title = s.first, subtitle = s.second, artwork = { SampleArt(it, i) }, onClick = {})
                    }
                }
            }

            item { SectionHeader("Kart") }
            item {
                GurfyCard {
                    SectionHeader("Ayar grubu")
                    Text(
                        "Ayarlar ve bilgi kutuları bu kartın içinde durur.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.screen),
                    )
                }
            }

            item { SectionHeader("Boş durum") }
            item { EmptyState("Burada henüz şarkı yok.", icon = Icons.Outlined.LibraryMusic, actionLabel = "Kütüphaneye git") }

            item { SectionHeader("Yükleniyor") }
            item { GurfyLoading() }

            item { SectionHeader("Onay penceresi") }
            item {
                OutlinedButton(onClick = { dialog = true }, modifier = Modifier.padding(horizontal = Spacing.screen)) {
                    Text("Silme onayını göster")
                }
            }
            item { Box(Modifier.height(Spacing.xxxl)) }
        }
    }
}

@Composable
private fun SampleArt(size: androidx.compose.ui.unit.Dp, i: Int) {
    val tiles = Gurfy.colors.genreTiles
    ArtworkBox(size, Modifier.background(tiles[i % tiles.size])) {
        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
    }
}

@Composable
private fun ColorSwatches() {
    val c = MaterialTheme.colorScheme
    val x = Gurfy.colors
    val swatches = listOf(
        "Vurgu" to c.primary, "Vurgu kabı" to c.primaryContainer, "Seçili" to c.secondaryContainer,
        "İkincil" to c.secondary, "Yüzey" to c.surfaceContainer, "Yükseltilmiş" to c.surfaceContainerHighest,
        "Başarı" to x.success, "Uyarı" to x.warning, "Tehlike" to x.danger,
    )
    Column(Modifier.padding(horizontal = Spacing.screen), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        swatches.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                row.forEach { (name, color) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(Gurfy.radius.m))
                                .background(color),
                        )
                        Text(name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = Spacing.xs))
                    }
                }
            }
        }
    }
}
