package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*

/** A slot per calendar interval, including missing diary days. Vertical gestures scroll the sheet. */
@Composable
private fun Modifier.selectablePlot(card: ProgressCard, points: List<CardPoint>, index: Int, select: (Int) -> Unit): Modifier {
    val haptics = rememberHaptics()
    val move by rememberUpdatedState { next: Int ->
        if (next != index && next in points.indices) {
            select(next)
            haptics.perform(Haptic.STEP)
        }
    }
    fun pick(x: Float, width: Int) = move((x / width.coerceAtLeast(1) * points.size).toInt().coerceIn(points.indices))
    val point = points[index]
    return fillMaxWidth().semantics {
        contentDescription = "${card.title} history"
        stateDescription = "${point.label}, ${card.amountOn(point)}"
        customActions = listOfNotNull(
            if (index > 0) CustomAccessibilityAction("Previous result") { move(index - 1); true } else null,
            if (index < points.lastIndex) CustomAccessibilityAction("Next result") { move(index + 1); true } else null,
        )
    }.pointerInput(points.size) {
        detectTapGestures { pick(it.x, size.width) }
    }.pointerInput(points.size) {
        detectHorizontalDragGestures(onDragStart = { pick(it.x, size.width) }) { change, _ ->
            change.consume()
            pick(change.position.x, size.width)
        }
    }
}

@Composable
private fun PlotDates(points: List<CardPoint>) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (day in listOf(points.first(), points.last()).distinct()) {
            Text(day.label, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun ReadingBars(card: ProgressCard, points: List<CardPoint>, index: Int, select: (Int) -> Unit) {
    val tint = card.tint()
    val goal = card.goal?.takeIf { it > 0 }
    val max = maxOf(points.maxOf { it.value ?: 0.0 }, goal?.toDouble() ?: 0.0, 1.0)
    val progress = key(points.size) { grownFraction(1f) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.selectablePlot(card, points, index, select).height(132.dp)) {
            val width = size.width / points.size
            val h = size.height - 12.dp.toPx()
            val bottom = size.height - 4.dp.toPx()
            val radius = CornerRadius(minOf(width * .18f, 5.dp.toPx()))
            for (i in 0..3) {
                val y = bottom - h * i / 3
                drawLine(EisenColors.Border, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            points.forEachIndexed { i, p ->
                val x = i * width
                val value = p.value
                if (i == index) drawRoundRect(tint.copy(alpha = .09f), Offset(x, 0f), Size(width, size.height), radius)
                if (value == null) {
                    drawLine(EisenColors.MutedForeground, Offset(x + width * .35f, bottom - 4.dp.toPx()),
                        Offset(x + width * .65f, bottom - 4.dp.toPx()), 2.dp.toPx())
                } else {
                    val height = maxOf(2.dp.toPx(), (value / max).toFloat() * h * progress)
                    drawRoundRect(tint.copy(alpha = if (index == i) 1f else .52f), Offset(x + width * .18f, bottom - height),
                        Size(width * .64f, height), radius)
                }
            }
            if (goal != null) {
                val y = bottom - h * (goal / max).toFloat()
                drawLine(EisenColors.Foreground, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())))
            }
        }
        PlotDates(points)
    }
}

@Composable
internal fun StreakGrid(card: ProgressCard, points: List<CardPoint>, index: Int, select: (Int) -> Unit) {
    val weeks = card.streakHistory?.sessions?.takeLast(points.size) ?: return
    val tint = card.tint()
    val shown = grownFraction(1f)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.selectablePlot(card, points, index, select).height(154.dp)) {
            val w = size.width / weeks.size
            val h = size.height / 7
            val gap = minOf(2.dp.toPx(), w / 6)
            val corner = CornerRadius(4.dp.toPx())
            weeks.forEachIndexed { i, week ->
                week.forEachIndexed { day, count ->
                    val color = when (count) {
                        0 -> EisenColors.Border
                        1 -> tint.copy(alpha = .60f * shown)
                        else -> tint.copy(alpha = shown)
                    }
                    drawRoundRect(color, Offset(i * w + gap, day * h + gap), Size(w - gap * 2, h - gap * 2), corner)
                }
            }
            drawRoundRect(EisenColors.Foreground, Offset(w * index, 0f), Size(w, size.height), corner,
                style = Stroke(1.5.dp.toPx()))
        }
        PlotDates(points)
        val week = weeks[index]
        Text("${counted(week.count { it > 0 }, "active day")} · ${counted(week.sum(), "session")}", style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.ui_monday_to_sunday_top_to_bottom_brighter_days_have_more_sessions), color = EisenColors.MutedForeground,
            style = MaterialTheme.typography.bodyMedium)
    }
}
