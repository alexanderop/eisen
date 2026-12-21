package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.rirText
import kotlin.math.roundToInt

/** A half tile has room for a comparison or short list. A third keeps one result and its context. */
@Composable
internal fun CompactStat(card: ProgressCard, third: Boolean) {
    val tint = card.tint()
    CompactTile(card.title, third, tint, card.insight?.subject) {
        when (val data = card.insight) {
            is TopFoods -> {
                val top = data.foods.firstOrNull()
                if (top == null) TileNote("Log a food")
                else if (third) {
                    TileValue(top.name, true)
                    TileNote("${top.days} of 28 days")
                } else {
                    for (food in data.foods.take(3)) PairRow(food.name, counted(food.days, "day"))
                    TileNote("Last 28 days")
                }
            }
            is StrengthProfile -> {
                val changes = data.topChanges(3)
                val lift = data.changing.firstOrNull() ?: data.lifts.firstOrNull()
                if (lift == null) TileNote(data.headline)
                else if (third) {
                    TileValue(if (lift.change == null) lift.estimate else lift.delta, true)
                    TileNote(lift.exercise.name)
                } else for (row in changes.ifEmpty { data.lifts.take(3) }) {
                    PairRow(row.exercise.name, if (row.change == null) row.estimate else row.delta)
                }
                if (lift != null) TileNote(if (changes.isEmpty()) "Est. max · 28 days" else "Est. max vs previous 28 days")
            }
            is BigThree -> {
                for (lift in data.lifts) {
                    val set = lift.heaviest
                    val label = if (lift.name == "Bench Press") "Bench" else lift.name
                    val value = when {
                        set == null -> "—"
                        third -> formatNumber(set.load)
                        else -> set.set
                    }
                    PairRow(label, value)
                }
                TileNote(if (third) "Best · ${card.unit}" else "Heaviest sets")
            }
            is RepRecords -> {
                val best = data.records.maxByOrNull { it.load }
                if (best == null) TileNote("Log a weighted set")
                else if (third) {
                    TileValue(best.weight, true)
                    TileNote(counted(best.reps, "rep"))
                } else {
                    for (set in data.records.sortedByDescending { it.load }.take(3)) PairRow(counted(set.reps, "rep"), set.weight)
                    TileNote(counted(data.records.size, "rep record"))
                }
            }
            is MaxHistory -> {
                val last = data.sessions.lastOrNull()
                if (last == null) TileNote(data.headline)
                else {
                    TileValue(data.headline, third)
                    if (!third) TileNote(last.set)
                    MiniTrend(card, third)
                    if (third) TileNote(card.points.last().label)
                    else data.best?.let { TileNote("Best · ${it.estimatedWeight}") }
                }
            }
            is MuscleSets -> {
                TileValue(counted(data.groups.sumOf { it.sets }, "set"), third)
                val top = data.groups.filter { it.sets > 0 }
                if (third) top.firstOrNull()?.let { TileNote("${it.name} · ${it.sets}") }
                else for (group in top.take(2)) PairRow(group.name, group.sets.toString())
                TileNote(data.report.period.title)
            }
            is LastTrained -> {
                val groups = data.groups.filter { it.daysAgo != null }
                if (groups.isEmpty()) TileNote("No sets logged")
                else if (third) {
                    TileValue(groups.first().name, true)
                    TileNote(groups.first().recency)
                    TileNote(listOfNotNull("Longest gap", data.report.date(groups.first().daysAgo)).joinToString(" · "))
                } else {
                    for (group in groups.take(3)) PairRow(group.name, group.recency)
                    TileNote(if (data.never.isEmpty()) "Longest gaps" else "Longest gaps · ${data.never.size} never trained")
                }
            }
            is SetEffort -> {
                if (data.rated == 0) TileNote("No rated sets")
                else {
                    val mode = data.counts.indices.maxBy { data.counts[it] }
                    TileValue("${rirText(mode)} RIR", third)
                    TileNote("Most common")
                    EffortBar(data, Modifier.fillMaxWidth().height(8.dp))
                    if (!third) TileNote(data.headline)
                }
                TileNote("Last 28 days")
            }
            is SameLoad -> {
                if (data.match == null) TileNote("No matching pair yet")
                else {
                    TileValue(data.headline, third)
                    if (!third) TileNote(data.match.work)
                    TileNote(data.match.recent.day)
                }
            }
            is LiftTarget -> {
                val goal = data.target
                if (goal == null) TileNote("Set a goal")
                else {
                    TileValue(goal.percent ?: goal.title, third)
                    goal.fraction?.let { ProgressTrack(it, tint, animate = false) }
                    if (goal.percent != null) TileNote(goal.title)
                    if (!third) goal.left?.let { TileNote(it) }
                }
            }
            is WorkoutDuration -> {
                val median = data.median
                if (median == null) TileNote(data.range)
                else {
                    TileValue("${formatNumber(median)} min", third)
                    if (!third && data.routineId == null && data.routines.size > 1) {
                        for (routine in data.routines.take(2)) {
                            PairRow(routine.name, "${formatNumber(routine.stats.median ?: 0.0)} min")
                        }
                    } else MiniTrend(card, third)
                    TileNote(listOfNotNull("Median", if (third) null else data.stats.spread, data.stats.sample).joinToString(" · "))
                }
            }
            is ActiveDays -> {
                TileValue(counted(data.active, "day"), third)
                CalendarGrid(data, Modifier.fillMaxWidth().height(if (third) 32.dp else 52.dp))
                if (!third) data.comparison?.let { TileNote(it) }
                TileNote(if (third) "Active · 4 weeks" else "Last 4 weeks")
            }
            is FollowThrough -> {
                val fraction = data.fraction
                if (fraction == null) TileNote(data.headline)
                else {
                    TileValue("${data.visits} / ${data.due}", third)
                    ProgressTrack(fraction, tint, animate = false)
                    if (!third) {
                        TileNote(counted(data.extra, "extra session"))
                        data.previous.fraction?.let { TileNote("Previous 28 days · ${data.previous.completedVisits} / ${data.previous.due}") }
                    }
                }
                TileNote("Last 28 days")
            }
            null -> when {
                card.mix != null -> CompactMix(card, card.mix, third)
                card.nutrient != null -> NutritionTile(card, third)
                card.group == CardGroup.WEIGHT -> WeightTile(card, third)
                else -> CompactReading(card, third)
            }
        }
    }
}

@Composable
private fun PairRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.labelMedium.merge(TabularNumbers), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ColumnScope.MiniTrend(card: ProgressCard, third: Boolean) {
    Spacer(Modifier.weight(1f))
    val count = if (third) 4 else 8
    if (card.points.takeLast(count).count { it.value != null } > 1) {
        Sparkline(card, Modifier.fillMaxWidth().height(if (third) 20.dp else 34.dp), count)
    }
}

@Composable
private fun ColumnScope.CompactMix(card: ProgressCard, mix: CardMix, third: Boolean) {
    val top = mix.parts.firstOrNull()
    if (top == null) TileNote(if (card.group == CardGroup.FOOD) "No protein logged" else "No training logged")
    else {
        TileValue(card.reading(mix.total), third)
        Spacer(Modifier.weight(1f))
        val colors = mixColors(mix)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for ((i, part) in mix.slices.withIndex()) {
                val share = (part.value / mix.total).toFloat().coerceAtLeast(.001f)
                ProgressTrack(1f, colors[i], Modifier.weight(share), animate = false)
            }
        }
        if (third) TileNote("${top.label} · ${mix.percentages.first()}%")
        else for ((i, part) in mix.slices.take(2).withIndex()) PairRow(part.label, "${mix.percentages[i]}%")
    }
    TileNote("Last ${mix.days} days")
}

@Composable
private fun ColumnScope.CompactReading(card: ProgressCard, third: Boolean) {
    if (card.week != null) {
        WeekTile(card, card.week, third)
        return
    }
    val value = card.latest
    val goal = card.goal?.takeIf { it > 0 }
    val steps = card.key == "steps"
    if (value == null) {
        TileNote(when {
            steps -> "Log your steps"
            card.group == CardGroup.LIFTS -> "Log your first set"
            else -> "Finish a workout"
        })
        if (goal != null) TileNote("Goal · ${card.reading(goal.toDouble())}")
        if (!third) {
            MiniTrend(card, false)
            card.points.lastOrNull { it.value != null }?.let { TileNote("${it.label} · ${card.reading(it.value)}") }
        }
        return
    }
    TileValue(if (steps) card.number(value) else card.reading(value), third)
    if (goal != null) {
        if (!third) TileNote("Goal · ${card.reading(goal.toDouble())}")
        Spacer(Modifier.weight(1f))
        ProgressTrack((value / goal).toFloat(), card.tint(), animate = false)
        TileNote(when {
            value >= goal && steps -> "Goal reached"
            steps -> "${card.number(goal - value)} to go"
            else -> "${(value / goal * 100).roundToInt()}% today"
        })
    } else {
        if (!third) {
            val best = card.streakHistory?.best
            if (best != null) TileNote("Best · ${counted(best, "week")}" + if (best > 0 && value.toInt() == best) " · matched now" else "")
            else card.change(8)?.let { TileNote("$it since ${card.points.takeLast(8).first().label}") }
        }
        MiniTrend(card, third)
        TileNote(when {
            card.streakHistory != null -> if (third) "Best · ${counted(card.streakHistory.best, "week")}" else "Consecutive weeks"
            steps -> "Today"
            else -> card.points.last().label
        })
    }
}
