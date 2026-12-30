package io.github.alexanderop.eisen.core.ui

import androidx.compose.ui.graphics.PathEffect
import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.core.*
import kotlin.math.roundToInt

@Composable
fun HeartChart(trace: HeartTrace?, previous: HeartTrace? = null, goals: List<Int> = emptyList()) {
    if (trace == null || trace.points.isEmpty()) return
    val points = trace.points
    var expanded by remember(trace) { mutableStateOf(false) }
    var cursor by remember(trace) { mutableIntStateOf(points.last().second) }
    val summary = remember(trace) { "${trace.average} avg · ${trace.peak} peak bpm" }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) stringResource(R.string.ui_hide_heart_rate) else "Heart rate · $summary")
        }
        if (expanded) {
            Text(summary, fontWeight = FontWeight.Bold)
            if (previous != null) Text("Previous session · ${previous.average} avg · ${previous.peak} peak bpm")
            val color = EisenColors.Primary
            val rest = EisenColors.MutedForeground
            val goalColor = EisenColors.Foreground
            val peak = remember(trace, goals) { maxOf(trace.peak, goals.maxOrNull() ?: 0) }
            val floor = remember(trace, goals) { minOf(points.minOf { it.bpm }, goals.minOrNull() ?: Int.MAX_VALUE) }
            val end = points.last().second.coerceAtLeast(1)
            Canvas(Modifier.fillMaxWidth().height(100.dp).padding(5.dp)) {
                fun x(second: Int) = size.width * second / end
                fun position(point: Int) = Offset(x(point.second),
                    size.height * (peak + 5 - point.bpm) / (peak - floor + 10))
                for (goal in goals) {
                    val y = size.height * (peak + 5 - goal) / (peak - floor + 10)
                    drawLine(goalColor, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())))
                }
                var previous: Int? = null
                for (point in points) {
                    val tint = if (point.resting) rest else color
                    val last = previous
                    if (last == null || point.second != last.second + 1) drawCircle(tint, 2.dp.toPx(), position(point))
                    else drawLine(tint, position(last), position(point), 2.dp.toPx())
                    previous = point
                }
                drawLine(rest, Offset(x(cursor), 0f), Offset(x(cursor), size.height), 1.dp.toPx())
            }
            val at = points.getOrNull(points.binarySearchBy(cursor) { it.second })
            val detail = if (at == null) "No reading" else "${at.bpm} bpm · " + if (at.resting) "Rest" else "Work"
            Text("${holdText(cursor)} · $detail")
            if (points.last().second > 0) Slider(cursor.toFloat(), { cursor = it.roundToInt() }, valueRange = 0f..end.toFloat())
            val zones = remember(trace) { trace.zoneSeconds() }
            if (zones.isNotEmpty()) Text((1..5).joinToString(" · ") { "Z$it ${holdText(zones[it] ?: 0)}" })
            remember(trace) { trace.recovery() }?.let {
                Text("Last 60s rest · ${if (it >= 0) "down $it" else "up ${-it}"} bpm")
            }
        }
    }
}

/** Recent readings occupy a fixed minute so pauses in the signal leave visible gaps. */
@Composable
fun HeartTrend(trace: HeartTrace, modifier: Modifier = Modifier.width(72.dp).height(24.dp)) {
    val end = trace.points.lastOrNull()?.second ?: return
    val recent = trace.points.takeLast(60).filter { end - it.second < 60 }
    val floor = recent.minOf { it.bpm } - 5
    val range = recent.maxOf { it.bpm } + 5 - floor
    val color = EisenColors.Primary
    Canvas(modifier) {
        fun at(point: Int) = Offset(size.width * (59 - end + point.second) / 59f, size.height * (1f - (point.bpm - floor).toFloat() / range))
        recent.forEachIndexed { index, point ->
            val last = recent.getOrNull(index - 1)
            if (last == null || last.second + 1 != point.second) drawCircle(color, 1.5.dp.toPx(), at(point))
            else drawLine(color, at(last), at(point), 1.5.dp.toPx())
        }
    }
}
