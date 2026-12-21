package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.ui.*

/** Each series keeps its mark on every size: dots for the scale, a solid average, a dashed trend. */
@Composable
private fun WeightSeries.color(card: ProgressCard): Color = when (this) {
    WeightSeries.SCALE -> EisenColors.MutedForeground
    WeightSeries.AVERAGE -> card.tint()
    WeightSeries.TREND -> EisenColors.Foreground
}

private fun DrawScope.drawWeights(series: WeightSeries, color: Color, points: List<Offset>) {
    if (series == WeightSeries.SCALE) {
        for (point in points) drawCircle(color, 2.5.dp.toPx(), point)
        return
    }
    val dash = if (series == WeightSeries.TREND) PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())) else null
    points.zipWithNext { a, b -> drawLine(color, a, b, 2.dp.toPx(), if (dash == null) StrokeCap.Round else StrokeCap.Butt, dash) }
}

/** The mark and name of a series with its value. Large text drops the mark and keeps the words. */
@Composable
private fun SeriesRow(card: ProgressCard, series: WeightSeries, reading: WeightReading) {
    val color = series.color(card)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!largeText()) Canvas(Modifier.size(18.dp, 8.dp)) {
            val y = size.height / 2
            drawWeights(series, color, if (series == WeightSeries.SCALE) listOf(Offset(size.width / 2, y)) else listOf(Offset(0f, y), Offset(size.width, y)))
        }
        Text("${series.label} · ${card.reading(series.of(reading))}", style = MaterialTheme.typography.bodyMedium)
    }
}

/** Placed by calendar day, so a week without a weigh-in looks like one. */
@Composable
private fun WeightPlot(card: ProgressCard, points: List<CardPoint>, modifier: Modifier) {
    val readings = points.mapNotNull { point -> point.weight?.let { point.date.toEpochDay() to it } }
    if (readings.size < 2) return
    val colors = WeightSeries.entries.map { it to it.color(card) }
    val values = readings.flatMap { (_, reading) -> WeightSeries.entries.map { it.of(reading) } }
    val low = values.min()
    val span = (values.max() - low).takeIf { it > 0 }
    val first = readings.first().first
    val days = (readings.last().first - first).coerceAtLeast(1)
    val said = "Scale readings, 7-day average and smoothed trend from ${points.first().label} to ${points.last().label}, " +
        "low ${card.reading(low)}, high ${card.reading(values.max())}"
    Canvas(modifier.semantics { contentDescription = said }) {
        val pad = 4.dp.toPx()
        for ((series, color) in colors) drawWeights(series, color, readings.map { (day, reading) ->
            val height = if (span == null) .5f else ((series.of(reading) - low) / span).toFloat()
            Offset(pad + (day - first).toFloat() / days * (size.width - 2 * pad), pad + (1 - height) * (size.height - 2 * pad))
        })
    }
}

/** One card per row: the card's own series large, the other two under it, and one change with its start. */
@Composable
internal fun WeightStat(card: ProgressCard, count: Int) {
    val recent = card.points.takeLast(count)
    val point = recent.lastOrNull()
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CardTitle(card)
        val reading = point?.weight
        if (point == null || reading == null) {
            Text("No entries yet", color = EisenColors.MutedForeground)
            Text("Log a weigh-in to see your progress.", color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            return@Column
        }
        CardValue(card)
        Text("${card.weightSeries.label} · ${point.label}", color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
        for (series in WeightSeries.entries) if (series != card.weightSeries) SeriesRow(card, series, reading)
        Text(card.weightChange(recent.first(), point) ?: "Weigh in on another day to see a change.",
            color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
        if (recent.size < 2) return@Column
        WeightPlot(card, recent, Modifier.fillMaxWidth().height(72.dp))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (label in listOf(recent.first().label, counted(recent.size, "reading"), point.label)) {
                Text(label, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
internal fun ColumnScope.WeightTile(card: ProgressCard, third: Boolean) {
    val recent = card.points.takeLast(8)
    val point = recent.lastOrNull()
    val reading = point?.weight
    if (point == null || reading == null) {
        TileNote("Log a weigh-in")
        return
    }
    TileValue(card.reading(point.value), third)
    TileNote("${card.weightSeries.short} · ${point.label}")
    if (third) {
        val other = if (card.weightSeries == WeightSeries.SCALE) WeightSeries.AVERAGE else WeightSeries.SCALE
        TileNote("${other.short} ${card.reading(other.of(reading))}")
        return
    }
    for (series in WeightSeries.entries) if (series != card.weightSeries) TileNote("${series.short} ${card.reading(series.of(reading))}")
    card.weightChange(recent.first(), point)?.let { TileNote(it) }
    WeightPlot(card, recent, Modifier.fillMaxWidth().height(34.dp))
}

/** The selected weigh-in day in the sheet, all three numbers named. */
@Composable
internal fun WeightHeadline(card: ProgressCard, points: List<CardPoint>, point: CardPoint) {
    val reading = point.weight ?: return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("${card.weightSeries.label} · ${point.label}", color = EisenColors.MutedForeground)
        FlowRow(itemVerticalAlignment = Alignment.Bottom) {
            Text(card.number(card.weightSeries.of(reading)), style = TabularNumbers, fontSize = 42.sp, fontWeight = FontWeight.Bold)
            Text(card.unit, Modifier.padding(start = 6.dp, bottom = 4.dp), color = EisenColors.MutedForeground, style = MaterialTheme.typography.titleMedium)
        }
        card.weightChange(points.first(), point)?.let { Text(it, color = EisenColors.MutedForeground, style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
internal fun WeightLines(card: ProgressCard, points: List<CardPoint>, index: Int, select: (Int) -> Unit) {
    val lines = WeightSeries.entries.map { series ->
        ChartSeries(series.name, series.label, series.color(card),
            points.mapNotNull { point -> point.weight?.let { ChartPoint(point.date.toEpochDay(), series.of(it)) } },
            dots = series == WeightSeries.SCALE, style = if (series == WeightSeries.TREND) LineStyle.DASHED else LineStyle.SOLID)
    }
    val byDay = points.associateBy { it.date.toEpochDay() }
    val point = points[index]
    TimeChart(lines, point.date.toEpochDay(), { day -> points.indexOfFirst { it.date.toEpochDay() == day }.takeIf { it >= 0 }?.let(select) },
        ::formatNumber, { byDay[it]?.label.orEmpty() }, "${card.title} history",
        activeDescription = "${point.label}, ${WeightSeries.entries.mapNotNull { s -> point.weight?.let { "${s.label} ${card.reading(s.of(it))}" } }.joinToString()}")
    point.weight?.let { reading -> for (series in WeightSeries.entries) SeriesRow(card, series, reading) }
    Caption("Scale is what you weighed that day. The 7-day average is the mean of your weigh-ins in the week ending then. " +
        "The smoothed trend moves a tenth of the way to each new weigh-in.")
}
