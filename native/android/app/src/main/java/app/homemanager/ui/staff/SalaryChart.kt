package app.homemanager.ui.staff

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.homemanager.data.model.MonthKey
import app.homemanager.data.model.SalaryLevel
import app.homemanager.logic.Dates
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.theme.HomeTheme

/**
 * Step chart of the monthly salary from the start month to now: flat lines between raises,
 * a step up at each raise. Time runs left to right in both languages, like most charts.
 */
@Composable
fun SalaryChart(levels: List<SalaryLevel>, from: MonthKey, to: MonthKey) {
    val fmt = LocalFmt.current
    val c = HomeTheme.colors
    if (levels.isEmpty()) return
    val totalMonths = maxOf(Dates.monthsBetween(from, to), 1)
    // One point per level change inside the range.
    val points = ArrayList<Pair<Int, Double>>()
    var amount = levels.first().amount
    for (level in levels) if (level.effectiveMonth <= from) amount = level.amount
    points.add(0 to amount)
    for (level in levels) {
        if (level.effectiveMonth > from && level.effectiveMonth <= to) points.add(Dates.monthsBetween(from, level.effectiveMonth) to level.amount)
    }
    val minAmount = points.minOf { it.second }
    val maxAmount = points.maxOf { it.second }
    val low = minAmount * 0.85
    val high = if (maxAmount == low) low + 1 else maxAmount * 1.05
    val description = points.joinToString(", ") { fmt.money(it.second) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column {
            Row(Modifier.fillMaxWidth()) {
                Text(fmt.money(minAmount), style = MaterialTheme.typography.bodySmall, color = c.muted)
                Spacer(Modifier.weight(1f))
                Text(fmt.money(maxAmount), style = MaterialTheme.typography.bodySmall, color = c.accentText)
            }
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .padding(vertical = 8.dp)
                    .semantics { contentDescription = description },
            ) {
                fun x(month: Int) = size.width * month / totalMonths
                fun y(value: Double) = (size.height * (1 - (value - low) / (high - low))).toFloat()
                val line = Path()
                line.moveTo(0f, y(points.first().second))
                for (i in 1 until points.size) {
                    line.lineTo(x(points[i].first), y(points[i - 1].second))
                    line.lineTo(x(points[i].first), y(points[i].second))
                }
                line.lineTo(size.width, y(points.last().second))
                val fill = Path().apply {
                    addPath(line)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(fill, Brush.verticalGradient(listOf(c.accent.copy(alpha = 0.28f), c.accent.copy(alpha = 0f))))
                drawPath(line, c.accent, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                for (i in 1 until points.size) {
                    val center = Offset(x(points[i].first), y(points[i].second))
                    drawCircle(c.bg, radius = 5.dp.toPx(), center = center)
                    drawCircle(c.accent, radius = 3.5.dp.toPx(), center = center)
                }
                // Year ticks.
                val firstYear = Dates.yearOf(from)
                for (yr in firstYear + 1..Dates.yearOf(to)) {
                    val month = Dates.monthsBetween(from, "%04d-01".format(yr))
                    if (month in 1 until totalMonths) {
                        drawLine(c.line, Offset(x(month), 0f), Offset(x(month), size.height), strokeWidth = 1.dp.toPx())
                    }
                }
            }
            Row(Modifier.fillMaxWidth()) {
                Text(Dates.yearOf(from).toString(), style = MaterialTheme.typography.bodySmall, color = c.muted)
                Spacer(Modifier.weight(1f))
                Text(Dates.yearOf(to).toString(), style = MaterialTheme.typography.bodySmall, color = c.muted)
            }
        }
    }
}
