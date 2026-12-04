package app.homemanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.tabular

/** Fixed qualitative palette (web CHART_COLORS) so categories keep their color. */
val ChartColors = listOf(
    0xFFE8505B, 0xFF2F7CEB, 0xFF2C9A5A, 0xFFF2A33A, 0xFF8A55D6, 0xFF13A89E,
    0xFFD9488F, 0xFF7A8794, 0xFFB9851C, 0xFF4C5BD4, 0xFF5FA83C, 0xFFA0522D,
).map { Color(it) }

data class DonutSlice(val value: Double, val color: Color)

/** Donut chart with a total in the middle (web `Donut`). */
@Composable
fun Donut(slices: List<DonutSlice>, centerTop: String?, centerBottom: String?, size: Dp = 170.dp, description: String = "") {
    val track = HomeTheme.colors.soft
    val total = slices.sumOf { it.value }
    Box(Modifier.size(size).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = 18.dp.toPx()
            val inset = 12.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            if (total > 0) {
                var start = -90f
                val shown = slices.filter { it.value > 0 }
                for (s in shown) {
                    val sweep = (s.value / total * 360).toFloat()
                    val gap = if (shown.size > 1) 1.7f else 0f
                    drawArc(s.color, start, (sweep - gap).coerceAtLeast(0.5f), false, topLeft, arcSize, style = Stroke(stroke))
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (centerTop != null) Text(centerTop, style = MaterialTheme.typography.titleMedium.tabular(), textAlign = TextAlign.Center)
            if (centerBottom != null) Text(centerBottom, style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.muted)
        }
    }
}

data class BarValue(val label: String, val value: Double)

/**
 * Bar chart (web `Bars`): the [highlight] bar in the accent, [flagged] bars in the danger color,
 * time running toward the reading direction's end.
 */
@Composable
fun Bars(data: List<BarValue>, modifier: Modifier = Modifier, highlight: Int = data.size - 1, flagged: Set<Int> = emptySet(), height: Dp = 150.dp, valueLabel: (Double) -> String = { "" }) {
    val c = HomeTheme.colors
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val max = (data.maxOfOrNull { it.value } ?: 0.0).coerceAtLeast(1.0)
    val n = data.size.coerceAtLeast(1)
    Column(modifier.fillMaxWidth().semantics { contentDescription = data.joinToString(", ") { "${it.label} ${valueLabel(it.value)}" } }) {
        Canvas(Modifier.fillMaxWidth().height(height - 22.dp)) {
            val slot = size.width / n
            val barW = minOf(28.dp.toPx(), slot * 0.6f)
            data.forEachIndexed { i, d ->
                val idx = if (rtl) n - 1 - i else i
                val x = idx * slot + (slot - barW) / 2
                val h = maxOf((d.value / max).toFloat() * size.height, if (d.value > 0) 3.dp.toPx() else 0f)
                val color = when {
                    i in flagged -> c.danger
                    i == highlight -> c.accent
                    else -> c.lineStrong
                }
                drawRoundRect(color, Offset(x, size.height - h), Size(barW, h), CornerRadius(6.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            for (d in data) {
                Text(
                    d.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.muted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Thin share bar under a legend row. */
@Composable
fun ShareBar(fraction: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(HomeTheme.colors.soft)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(color))
    }
}

/** Legend dot. */
@Composable
fun Dot(color: Color, size: Dp = 10.dp) {
    Box(Modifier.width(size).height(size).clip(CircleShape).background(color))
}
