package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.rirText
import kotlin.math.roundToInt

internal val Sky = Color(0xff81c7ff)
internal val Mint = Color(0xff72dfb7)
private val Lilac = Color(0xffc7a6ff)
internal val EffortColors = listOf(Color(0xffff8c83), Color(0xffffb780), Lilac, Sky, Mint)

@Composable
private fun Note(text: String) {
    Text(text, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Metric(text: String, color: Color = EisenColors.Foreground) {
    Text(text, fontWeight = FontWeight.Bold, color = color, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun Reading(name: String, value: String, color: Color = EisenColors.Foreground) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun Ring(fraction: Float?, label: String, color: Color, compact: Boolean, body: @Composable ColumnScope.() -> Unit) {
    val circle = @Composable {
        ProgressRing(fraction ?: 0f, color, if (compact) 72.dp else 92.dp, 8.dp, animate = false) {
            if (!largeText()) Text(label, fontWeight = FontWeight.Bold)
        }
    }
    if (compact || largeText()) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { circle() }
        if (largeText()) Metric(label)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), content = body)
    } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        circle()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp), content = body)
    }
}

@Composable
internal fun InsightCard(card: ProgressCard, insight: TrainingInsight, small: Boolean = false) {
    Column(Modifier.fillMaxWidth().padding(if (small) 14.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        CardTitle(card, small)
        insight.subject?.let { Text(it, color = EisenColors.MutedForeground, style = MaterialTheme.typography.labelLarge) }
        when (insight) {
            is TopFoods -> FoodRanking(insight, small, card.tint())
            is BigThree -> {
                Note("Heaviest sets · All time")
                for (lift in insight.lifts) {
                    RecordRow(lift.name, lift.heaviest?.set ?: "No set yet", small)
                }
            }
            is RepRecords -> {
                if (insight.records.isEmpty()) Text("Log a weighted set to see your rep records.")
                for (set in insight.records.take(4)) RecordRow(counted(set.reps, "rep"), set.weight, small)
                if (insight.records.size > 4) Note("View all ${insight.records.size} records")
            }
            is MaxHistory -> {
                val last = insight.sessions.lastOrNull()
                if (last == null) Text(insight.headline) else {
                    Metric(insight.headline)
                    Note("${card.points.last().label} · ${last.set}")
                    if (insight.sessions.size > 1) Sparkline(card, Modifier.fillMaxWidth().height(if (small) 42.dp else 68.dp), grid = !small)
                    insight.best?.let { Note("All-time best · ${it.estimatedWeight}") }
                }
            }
            is MuscleSets -> {
                val maximum = insight.groups.maxOfOrNull { it.sets }?.coerceAtLeast(1) ?: 1
                val colors = listOf(EisenColors.Primary, Sky, Lilac, Mint)
                for ((i, group) in insight.groups.withIndex()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(group.name, Modifier.weight(if (small) 1.8f else .85f), style = MaterialTheme.typography.bodySmall)
                        ProgressTrack(group.sets.toFloat() / maximum, colors[i % colors.size], Modifier.weight(1f), animate = false)
                        Text(group.sets.toString(), style = MaterialTheme.typography.labelLarge)
                    }
                }
                Note(insight.headline)
            }
            is LastTrained -> {
                val shown = if (small) insight.groups.take(4) else insight.groups
                for (group in shown) Reading(group.name, group.recency, if (group.daysAgo == null) EisenColors.MutedForeground else Mint)
                if (shown.size < insight.groups.size) Note(counted(insight.groups.size - shown.size, "more group"))
            }
            is SetEffort -> {
                if (insight.rated == 0) Text("Log an effort rating during rest to see it here.")
                else {
                    EffortBar(insight, Modifier.fillMaxWidth().height(14.dp))
                    for ((i, count) in insight.counts.withIndex()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Canvas(Modifier.size(8.dp)) { drawCircle(EffortColors[i]) }
                            Reading("${rirText(i)} RIR", counted(count, "set"))
                        }
                    }
                }
                Note("${insight.headline} · 28 days")
            }
            is SameLoad -> {
                val match = insight.match
                if (match == null) Text("Rate the final set in two workouts with the same weight, sets and reps.")
                else {
                    Text(match.work, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for ((index, lift) in listOf(match.previous, match.recent).withIndex()) {
                            if (index == 1) Icon(Icons.ChevronRight, null, Modifier.size(16.dp))
                            Column(Modifier.weight(1f)) {
                                Note(lift.day)
                                Metric("${rirText(lift.rir)} RIR", if (index == 1) Mint else EisenColors.Foreground)
                            }
                        }
                    }
                    Note(when {
                        match.recent.rir > match.previous.rir -> "More reps left on the final set"
                        match.recent.rir < match.previous.rir -> "Fewer reps left on the final set"
                        else -> "Same final-set rating"
                    })
                }
            }
            is LiftTarget -> {
                val goal = insight.target
                if (goal == null) Text("Tap this card on Today to set a target.")
                else Ring(goal.fraction, goal.percent.orEmpty(), EisenColors.Primary, small) {
                    Text(goal.title, fontWeight = FontWeight.Bold)
                    goal.way?.let { Note(it) }
                    goal.left?.let { Note(it) }
                }
            }
            is WorkoutDuration -> {
                val median = insight.median
                if (median != null) {
                    Metric("${formatNumber(median)} min")
                    Note("Median · ${insight.range}")
                    Sparkline(card, Modifier.fillMaxWidth().height(if (small) 42.dp else 68.dp), grid = !small)
                } else Text(insight.range)
            }
            is ActiveDays -> {
                Metric(counted(insight.active, "active day"))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    for (label in "MTWTFSS") Note(label.toString())
                }
                CalendarGrid(insight, Modifier.fillMaxWidth().height(if (small) 68.dp else 96.dp))
                Note(if (small) "4 weeks" else "4 weeks · brighter days have more sessions")
            }
            is FollowThrough -> {
                val percent = insight.fraction?.let { "${(it * 100).roundToInt()}%" } ?: "–"
                Ring(insight.fraction, percent, Sky, small) {
                    Text(insight.headline, fontWeight = FontWeight.Bold)
                    Note(counted(insight.extra, "extra session"))
                    Note("Last 28 days")
                }
            }
        }
    }
}

@Composable
private fun CalendarGrid(data: ActiveDays, modifier: Modifier) {
    val dates = data.days.filter { it.sessions > 0 }.joinToString { it.label }
    Canvas(modifier.semantics { contentDescription = dates.ifEmpty { "No active days" } }) {
        val width = size.width / 7
        val height = size.height / 4
        val gap = 2.dp.toPx()
        val corner = CornerRadius(3.dp.toPx())
        for ((i, day) in data.days.withIndex()) {
            val pos = Offset(width * (i % 7) + gap, height * (i / 7) + gap)
            val cell = Size((width - gap * 2).coerceAtLeast(1f), (height - gap * 2).coerceAtLeast(1f))
            val color = when (day.sessions) {
                0 -> EisenColors.Border
                1 -> Sky.copy(alpha = .65f)
                else -> Sky
            }
            drawRoundRect(color, pos, cell, corner)
            if (i == data.days.lastIndex) drawRoundRect(Color.White, pos, cell, corner, style = Stroke(1.5.dp.toPx()))
        }
    }
}

@Composable
private fun EffortBar(data: SetEffort, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for ((i, count) in data.counts.withIndex()) if (count > 0) {
            Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(EffortColors[i], MaterialTheme.shapes.extraSmall))
        }
    }
}

@Composable
internal fun InsightMiniature(insight: TrainingInsight) {
    val mini = Modifier.width(64.dp)
    when (insight) {
        is LiftTarget -> ProgressRing(insight.target?.fraction ?: 0f, EisenColors.Primary, 34.dp, 4.dp, animate = false)
        is FollowThrough -> ProgressRing(insight.fraction ?: 0f, Sky, 34.dp, 4.dp, animate = false)
        is ActiveDays -> CalendarGrid(insight, mini.height(34.dp))
        is SetEffort -> if (insight.rated > 0) EffortBar(insight, mini.height(10.dp))
        is MuscleSets -> {
            val max = insight.groups.firstOrNull()?.sets?.coerceAtLeast(1) ?: 1
            Column(mini, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (g in insight.groups.take(3)) ProgressTrack(g.sets.toFloat() / max, EisenColors.Primary, animate = false)
            }
        }
        is TopFoods -> Column(mini, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (food in insight.foods) ProgressTrack(food.days.toFloat() / insight.foods.first().days, Color(0xffffb780), animate = false)
        }
        is BigThree, is RepRecords, is MaxHistory, is WorkoutDuration, is SameLoad, is LastTrained -> Unit
    }
}

@Composable
private fun RecordRow(label: String, value: String, small: Boolean) {
    if (small || largeText()) Column {
        Note(label)
        Text(value, fontWeight = FontWeight.SemiBold)
    } else Reading(label, value, Mint)
}

@Composable
private fun FoodRanking(insight: TopFoods, small: Boolean, color: Color) {
    val first = insight.foods.firstOrNull()
    if (first == null) {
        Text("Log foods in your diary to see your favorites.")
        return
    }
    Note("Days logged · Last 28 days")
    for (food in insight.foods) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(food.name, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = if (small) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium)
                Text(food.days.toString(), color = color, fontWeight = FontWeight.Bold)
            }
            ProgressTrack(food.days.toFloat() / first.days, color, height = 4.dp, animate = false)
        }
    }
}
