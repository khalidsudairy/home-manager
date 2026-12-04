package app.homemanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Radius
import app.homemanager.ui.theme.Space
import app.homemanager.ui.theme.Tokens
import app.homemanager.ui.theme.tabular

enum class Tone { neutral, accent, success, warning, danger }

data class ToneColors(val content: Color, val container: Color)

@Composable
fun toneColors(tone: Tone): ToneColors {
    val c = HomeTheme.colors
    return when (tone) {
        Tone.neutral -> ToneColors(c.ink, c.soft)
        Tone.accent -> ToneColors(c.accentText, MaterialTheme.colorScheme.primaryContainer)
        Tone.success -> ToneColors(c.success, c.successSoft)
        Tone.warning -> ToneColors(c.warning, c.warningSoft)
        Tone.danger -> ToneColors(c.danger, c.dangerSoft)
    }
}

/** Pill badge with a soft background ("Unpaid", "Expires in 21 days"). */
@Composable
fun StatusBadge(text: String, tone: Tone = Tone.neutral, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    val colors = toneColors(tone)
    Row(
        modifier = modifier.clip(CircleShape).background(colors.container).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = colors.content, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = colors.content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 46×46 icon tile on `soft` (list rows). */
@Composable
fun IconTile(icon: ImageVector, tone: Tone = Tone.neutral, size: Dp = 46.dp) {
    val colors = toneColors(tone)
    Box(
        modifier = Modifier.size(size).clip(RoundedCornerShape(Radius.tile)).background(colors.container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = colors.content, modifier = Modifier.size(size * 0.48f))
    }
}

/** Round avatar with the person's initials on their photo gradient. */
@Composable
fun Avatar(name: String, hue: Int, size: Dp = 46.dp, modifier: Modifier = Modifier) {
    val (top, bottom) = Tokens.gradient(hue)
    val initials = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1).uppercase() }
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(top, bottom))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials.ifEmpty { "•" },
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.36f).sp,
        )
    }
}

/** List row: leading tile, title + gray subtitle (+ optional content below), value on the trailing side. */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    below: (@Composable ColumnScope.() -> Unit)? = null,
    divider: Boolean = false,
    chevron: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Column(modifier) {
        if (divider) HorizontalDivider(color = HomeTheme.colors.line)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .heightIn(min = 56.dp)
                .padding(vertical = Space.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            leading?.invoke()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrEmpty()) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = HomeTheme.colors.muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                below?.invoke(this)
            }
            trailing?.invoke()
            if (chevron) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = HomeTheme.colors.muted)
        }
    }
}

/** Bold amount on the trailing side of a row, with an optional caption under it. */
@Composable
fun AmountColumn(amount: String, caption: String? = null, color: Color = Color.Unspecified) {
    Column(horizontalAlignment = Alignment.End) {
        Text(amount, style = MaterialTheme.typography.titleMedium.tabular(), color = color)
        if (caption != null) Text(caption, style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.muted)
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = Space.xxl, bottom = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) TextButton(onClick = onAction) { Text(action) }
    }
}

data class Stat(val label: String, val value: String, val tone: Tone? = null)

/** 3-column stat box (DESIGN.md "Detail screen"). */
@Composable
fun StatStrip(items: List<Stat>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .border(1.dp, HomeTheme.colors.lineStrong, RoundedCornerShape(Radius.card))
            .padding(vertical = Space.md),
    ) {
        items.forEachIndexed { i, stat ->
            if (i > 0) VerticalDivider(color = HomeTheme.colors.line, modifier = Modifier.fillMaxHeight())
            Column(
                modifier = Modifier.weight(1f).padding(horizontal = Space.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    stat.value,
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = stat.tone?.let { toneColors(it).content } ?: Color.Unspecified,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stat.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = HomeTheme.colors.muted,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}

/** Primary button: accent → accent-end gradient, 10 radius, bold 15 (DESIGN.md). */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = HomeTheme.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(Radius.button),
        color = Color.Transparent,
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Box(
            modifier = Modifier
                .background(Brush.horizontalGradient(listOf(c.accent, c.accentEnd)), alpha = if (enabled) 1f else 0.4f)
                .padding(horizontal = 20.dp, vertical = 13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (icon != null) Icon(icon, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(18.dp))
                Text(text, color = c.onAccent, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, danger: Boolean = false) {
    val color = if (danger) HomeTheme.colors.danger else MaterialTheme.colorScheme.onSurface
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(Radius.button),
        border = BorderStroke(1.dp, if (danger) HomeTheme.colors.danger else HomeTheme.colors.lineStrong),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier, tone: Tone = Tone.accent) {
    LinearProgressIndicator(
        progress = { fraction.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
        color = if (tone == Tone.accent) HomeTheme.colors.accent else toneColors(tone).content,
        trackColor = HomeTheme.colors.soft,
        drawStopIndicator = {},
    )
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String? = null, action: (@Composable () -> Unit)? = null) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = Space.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        IconTile(icon, size = 64.dp)
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (!body.isNullOrEmpty()) Text(body, style = MaterialTheme.typography.bodyMedium, color = HomeTheme.colors.muted, textAlign = TextAlign.Center)
        action?.invoke()
    }
}

/** Bordered card used for summaries and loan cards. */
@Composable
fun OutlineCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, HomeTheme.colors.lineStrong, RoundedCornerShape(Radius.card))
            .padding(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
        content = content,
    )
}

/** Gray info note. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, tone: Tone = Tone.neutral) {
    val colors = if (tone == Tone.neutral) null else toneColors(tone)
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = colors?.content ?: HomeTheme.colors.muted,
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.tile)).background(colors?.container ?: HomeTheme.colors.soft).padding(Space.md),
    )
}

@Composable
fun PillChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = HomeTheme.colors.ink,
            selectedLabelColor = HomeTheme.colors.bg,
        ),
    )
}
