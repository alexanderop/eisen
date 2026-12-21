package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.ui.*

/** Shortest to longest as a line, the middle half as a band and the median as a mark, on the scale of [all]. */
@Composable
private fun RangeStrip(stats: DurationStats, all: List<DurationStats>) {
    val median = stats.median ?: return
    val low = all.mapNotNull { it.shortest }.minOrNull()?.toFloat() ?: return
    val high = all.mapNotNull { it.longest }.maxOrNull()?.toFloat() ?: return
    Canvas(Modifier.fillMaxWidth().height(16.dp).clearAndSetSemantics {}) {
        val inset = 6.dp.toPx()
        val y = size.height / 2
        fun x(minutes: Number) = if (high == low) size.width / 2
            else inset + (size.width - 2 * inset) * (minutes.toFloat() - low) / (high - low)
        drawLine(EisenColors.Muted, Offset(inset, y), Offset(size.width - inset, y), 2.dp.toPx(), StrokeCap.Round)
        val shortest = stats.shortest ?: return@Canvas
        val longest = stats.longest ?: return@Canvas
        drawLine(Sky.copy(alpha = .55f), Offset(x(shortest), y), Offset(x(longest), y), 2.dp.toPx(), StrokeCap.Round)
        stats.typical?.let {
            drawLine(Sky.copy(alpha = .55f), Offset(x(it.first), y), Offset(x(it.last), y), 8.dp.toPx(), StrokeCap.Round)
        }
        drawLine(EisenColors.Foreground, Offset(x(median), 1.dp.toPx()), Offset(x(median), size.height - 1.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
    }
}

/** Every routine with its median, spread and sample size, longest first. */
@Composable
internal fun RoutineDurations(insight: WorkoutDuration, limit: Int = Int.MAX_VALUE) {
    val all = insight.routines.map { it.stats }
    for (routine in insight.routines.take(limit)) {
        val median = routine.stats.median ?: continue
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val color = if (routine.id == insight.routineId) Sky else EisenColors.Foreground
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(routine.name, color = color, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Text("${formatNumber(median)} min", color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            }
            RangeStrip(routine.stats, all)
            Caption(listOfNotNull(routine.stats.spread, routine.stats.sample).joinToString(" · "))
        }
    }
}

/** The part of the duration sheet that says what is normal, above the individual results. */
@Composable
internal fun DurationRanges(insight: WorkoutDuration) {
    if (insight.median == null) return
    InsightSection("Typical range")
    val typical = insight.stats.typicalText
    if (typical == null) Caption("Finish 4 timed workouts to see a typical range. ${insight.range} so far.")
    else {
        Text("$typical · ${insight.stats.sample}", style = MaterialTheme.typography.titleMedium)
        RangeStrip(insight.stats, listOf(insight.stats))
    }
    if (insight.routines.size > 1) {
        InsightSection("Compare routines")
        insight.comparison?.let { Badge(it, Sky) }
        RoutineDurations(insight)
    }
    Caption("Mark: median. Band: middle half. Line: shortest to longest.")
}
