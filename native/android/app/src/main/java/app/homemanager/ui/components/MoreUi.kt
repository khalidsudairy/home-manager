package app.homemanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.platform.MediaPicker
import app.homemanager.ui.platform.PickedBytes
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Radius
import app.homemanager.ui.theme.Space
import app.homemanager.ui.theme.tabular

/** Label on the start side, value on the end side (web `KeyValue`). */
@Composable
fun KeyValue(label: String, value: String, strong: Boolean = false, tone: Tone? = null, divider: Boolean = false) {
    Column {
        if (divider) androidx.compose.material3.HorizontalDivider(color = HomeTheme.colors.line)
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            Text(label, color = HomeTheme.colors.muted, modifier = Modifier.weight(0.45f), style = MaterialTheme.typography.bodyMedium)
            Text(
                value,
                modifier = Modifier.weight(0.55f),
                textAlign = TextAlign.End,
                style = if (strong) MaterialTheme.typography.titleMedium.tabular() else MaterialTheme.typography.bodyMedium.tabular(),
                color = tone?.let { toneColors(it).content } ?: Color.Unspecified,
            )
        }
    }
}

/** − value + for counts (web `Stepper`). */
@Composable
fun Stepper(value: Double, onChange: (Double) -> Unit) {
    val fmt = LocalFmt.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedIconButton(onClick = { onChange(maxOf(0.0, value - 1)) }) { Icon(Icons.Outlined.Remove, contentDescription = "−") }
        Text(fmt.number(value), style = MaterialTheme.typography.titleMedium.tabular(), modifier = Modifier.widthIn(min = 32.dp), textAlign = TextAlign.Center)
        OutlinedIconButton(onClick = { onChange(value + 1) }) { Icon(Icons.Outlined.Add, contentDescription = "+") }
    }
}

/** 1–5 stars; tap to rate when [onChange] is set. */
@Composable
fun Stars(value: Int, onChange: ((Int) -> Unit)? = null, size: Dp = 22.dp) {
    Row {
        for (n in 1..5) {
            val on = n <= value
            val icon = if (on) Icons.Filled.Star else Icons.Outlined.StarOutline
            if (onChange != null) {
                IconButton(onClick = { onChange(if (n == value) 0 else n) }) { Icon(icon, contentDescription = "$n", tint = if (on) HomeTheme.colors.ink else HomeTheme.colors.lineStrong) }
            } else {
                Icon(icon, contentDescription = null, tint = if (on) HomeTheme.colors.ink else HomeTheme.colors.lineStrong, modifier = Modifier.size(size))
            }
        }
    }
}

/** Underline tabs (web `UnderlineTabs`), scrolling when they don't fit. */
@Composable
fun <T> SegmentTabs(items: List<Triple<T, String, ImageVector>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    PrimaryScrollableTabRow(
        selectedTabIndex = items.indexOfFirst { it.first == selected }.coerceAtLeast(0),
        edgePadding = 0.dp,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier,
    ) {
        for ((value, label, icon) in items) {
            Tab(
                selected = value == selected,
                onClick = { onSelect(value) },
                text = { Text(label, maxLines = 1) },
                icon = { Icon(icon, contentDescription = null) },
                selectedContentColor = HomeTheme.colors.ink,
                unselectedContentColor = HomeTheme.colors.muted,
            )
        }
    }
}

/** "Corrected from: …" under auto-corrected text. */
@Composable
fun CorrectedFrom(original: String?) {
    if (original.isNullOrBlank()) return
    Text(stringResource(R.string.corrected, original), style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.muted)
}

/** Store or category tile with a solid color (web `ColorTile`). */
@Composable
fun ColorTile(icon: ImageVector, color: Color, size: Dp = 46.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(Radius.tile)).background(color), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.48f))
    }
}

/** Parses "#RRGGBB" without Android APIs. */
fun hexColor(hex: String?): Color? {
    val h = hex?.removePrefix("#") ?: return null
    if (h.length != 6) return null
    val v = h.toLongOrNull(16) ?: return null
    return Color(0xFF000000 or v)
}

/** Delete with a confirmation (web `DeleteButton`). */
@Composable
fun DeleteButton(onDelete: () -> Unit, modifier: Modifier = Modifier) {
    var confirm by remember { mutableStateOf(false) }
    SecondaryButton(stringResource(R.string.delete), onClick = { confirm = true }, icon = Icons.Outlined.Delete, danger = true, modifier = modifier.fillMaxWidth())
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.confirmDelete)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    onDelete()
                }) { Text(stringResource(R.string.deleteConfirm), color = HomeTheme.colors.danger) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** One photo or PDF for a form: what is attached and a way to remove it (web `AttachFile`). */
@Composable
fun AttachFile(value: PickedBytes?, picker: MediaPicker, onClear: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text(stringResource(R.string.file), style = MaterialTheme.typography.labelLarge, color = HomeTheme.colors.muted)
        if (value != null) {
            Row(
                Modifier.fillMaxWidth().border(1.dp, HomeTheme.colors.lineStrong, RoundedCornerShape(Radius.card)).padding(Space.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Icon(if (value.isImage) Icons.Outlined.Image else Icons.Outlined.Description, contentDescription = null)
                Column(Modifier.weight(1f)) {
                    Text(value.name, maxLines = 1, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.fileSize, LocalFmt.current.number(maxOf(1, value.size / 1024))), style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.muted)
                }
                TextButton(onClick = onClear) { Text(stringResource(R.string.delete)) }
            }
        } else {
            SecondaryButton(stringResource(R.string.attachFile), onClick = { picker.pickFile() }, icon = Icons.Outlined.UploadFile, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                SecondaryButton(stringResource(R.string.takePhoto), onClick = { picker.takePhoto() }, icon = Icons.Outlined.PhotoCamera, modifier = Modifier.weight(1f))
                if (picker.canScan) SecondaryButton(stringResource(R.string.scanDocument), onClick = { picker.scanDocument() }, icon = Icons.Outlined.DocumentScanner, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** A tappable card with a soft background (web `Card soft`). */
@Composable
fun SoftCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(HomeTheme.colors.soft)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) { content() }
}
