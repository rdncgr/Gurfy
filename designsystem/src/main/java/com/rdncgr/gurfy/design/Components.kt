package com.rdncgr.gurfy.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp

/*
 * Bileşen kütüphanesi: ekranlar bunları dizer. Bileşenler uygulamanın veri modelini (Song, Album) bilmez;
 * yazı, görsel ve tıklama alır. Görseller (kapak, logo) [artwork] yuvasıyla dışarıdan verilir.
 */

/** Kapak / logo için yer tutucu kutu: görsel yüklenene kadar ya da görsel yoksa görünür. */
@Composable
fun ArtworkBox(size: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    Box(
        modifier.size(size).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * Liste satırı: solda görsel, ortada başlık + alt yazı, sağda düğmeler.
 * [highlighted]: çalan şarkı gibi öne çıkan satır (başlık vurgu renginde).
 */
@Composable
fun MediaRow(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    artwork: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val titleColor by animateColorAsState(
        if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        Motion.standard(), label = "rowTitle",
    )
    Row(
        modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = Spacing.screen, end = Spacing.xs, top = Spacing.s - Spacing.xxs, bottom = Spacing.s - Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (artwork != null) artwork()
        Column(Modifier.weight(1f).padding(horizontal = Spacing.m)) {
            Text(
                title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = titleColor,
                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
            )
            if (!subtitle.isNullOrBlank()) Text(
                subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        trailing()
    }
}

/** Şerit kartı: üstte kare görsel, altta başlık ve alt yazı (albüm, şarkı, liste). */
@Composable
fun MediaCard(
    title: String,
    subtitle: String?,
    width: Dp = Sizes.coverMedium,
    artwork: @Composable (Dp) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.width(width).clip(MaterialTheme.shapes.small).clickable(onClick = onClick)) {
        artwork(width)
        Text(
            title, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = Spacing.s - Spacing.xxs),
        )
        if (!subtitle.isNullOrBlank()) Text(
            subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Yatay şerit: standart kenar boşluğu ve aralıkla. */
@Composable
fun HorizontalStrip(modifier: Modifier = Modifier, content: LazyListScope.() -> Unit) {
    LazyRow(
        modifier,
        contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        content = content,
    )
}

/** Bölüm başlığı; isteğe bağlı sağda "Tümü" gibi bir bağlantı. */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(start = Spacing.screen, end = Spacing.s, top = Spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (actionLabel != null) TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

/** Boş durum: simge, açıklama ve isteğe bağlı bir düğme. */
@Composable
fun EmptyState(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(Sizes.touch))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null) OutlinedButton(onClick = onAction) { Text(actionLabel) }
    }
}

/** Yükleniyor göstergesi. Material 3 Expressive gelince LoadingIndicator olacak. */
@Composable
fun GurfyLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(Spacing.xl), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

/** Ana ve ikincil eylem düğmesi çifti (ör. "Çal" + "Karışık"); sağda ek düğmeler için yer. */
@Composable
fun ActionBar(
    primaryLabel: String,
    primaryIcon: ImageVector?,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    secondaryIcon: ImageVector? = null,
    onSecondary: () -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = Spacing.screen, vertical = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(onClick = onPrimary, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
            if (primaryIcon != null) {
                Icon(primaryIcon, contentDescription = null, modifier = Modifier.size(Sizes.iconSmall))
                Spacer(Modifier.width(Spacing.s - Spacing.xxs))
            }
            Text(primaryLabel)
        }
        if (secondaryLabel != null) OutlinedButton(onClick = onSecondary, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
            if (secondaryIcon != null) {
                Icon(secondaryIcon, contentDescription = null, modifier = Modifier.size(Sizes.iconSmall))
                Spacer(Modifier.width(Spacing.s - Spacing.xxs))
            }
            Text(secondaryLabel)
        }
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

/** Ayar grubu ya da bilgi kutusu için yüzey kartı. */
@Composable
fun GurfyCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = Spacing.s - Spacing.xxs),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(bottom = Spacing.s + Spacing.xxs), content = content)
    }
}

/** Onay penceresi. [destructive]: silme gibi geri alınamayan işlemlerde onay düğmesi kırmızı. */
@Composable
fun ConfirmDialog(
    title: String,
    text: String?,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Vazgeç",
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = text?.let { { Text(it) } },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(); onDismiss() },
                colors = if (destructive) ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                else ButtonDefaults.textButtonColors(),
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } },
    )
}
