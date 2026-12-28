package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.core.roundTo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

private val Play = pathIcon("Replay", "M6 4v16l13-8z", filled = true)
private val Pause = pathIcon("Pause", "M8 5v14M16 5v14")

@Composable
internal fun TrendDetail(model: Model, card: ProgressCard, scroll: ScrollState, logFood: (() -> Unit)? = null) {
    val duration = card.insight as? WorkoutDuration
    val week = card.week
    if (week != null && week.current.value == null && !week.logged) {
        EmptyPanel(stringResource(R.string.shared_nothing_logged_yet), week.metric.empty)
        return
    }
    if (card.points.isEmpty()) {
        EmptyPanel(card.insight?.subject ?: stringResource(R.string.shared_no_entries_yet), when {
            duration != null -> "Finish a timed strength workout to see its duration."
            card.group == CardGroup.WEIGHT -> "Log your first weigh-in to see your progress."
            else -> "Log a set in a workout to see your progress."
        })
        return
    }

    var range by rememberSaveable { mutableStateOf(HistoryRange.MONTH) }
    val end = LocalDate.ofEpochDay(planningToday(model))
    val points = if (duration != null) card.points else card.history(range, end)
    if (points.isEmpty()) {
        HistoryRangePicker(range, { range = it })
        EmptyPanel(stringResource(R.string.shared_history_no_entries), stringResource(R.string.ui_history_try_longer))
        return
    }
    var cursor by rememberSaveable(range) { mutableIntStateOf(points.lastIndex) }
    val index = cursor.coerceIn(points.indices)
    val point = points[index]
    val sources = card.nutrient?.let { nutrient ->
        remember(point.date, nutrient, model.state.foodLog, model.state.foods, model.state.plainIcons, model.plainFoods) {
            SourceWindow(model, point.date, 1).sources(nutrient)
        }
    }
    val lift = card.group == CardGroup.LIFTS
    var playing by remember(range, points) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(playing) {
        while (playing && cursor < points.lastIndex) {
            delay(950)
            cursor++
        }
        playing = false
    }
    fun select(i: Int) {
        playing = false
        cursor = i
    }
    val change = if (index == 0 || card.weekly || card.bars) null else {
        card.change(points.first(), point)?.let { "$it since ${points.first().label}" }
    }
    if (lift) {
        LiftHeadline(model, card, point, change)
    } else if (sources != null) {
        NutritionReading(card, point, sources)
        if (point.food?.today == true && point.food.entries == 0 && logFood != null) {
            Button(onClick = logFood, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.shared_log_food)) }
        }
    } else if (card.group == CardGroup.WEIGHT) {
        WeightHeadline(card, points, point)
    } else if (week != null) {
        WeekHeadline(card, week.reading(point.date))
    } else {
        MetricReading(card, point, change, duration)
    }
    if (duration == null) HistoryRangePicker(range, { range = it })
    when {
        card.streakHistory != null -> StreakGrid(card, points, index, ::select)
        sources != null -> NutritionBars(card, points, index, ::select)
        card.group == CardGroup.WEIGHT -> WeightLines(card, points, index, ::select)
        card.bars -> ReadingBars(card, points, index, ::select)
        else -> ReadingLines(card, points, index, ::select)
    }
    if (lift) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically) {
            Text("${point.label} · Session ${index + 1} of ${points.size}", style = MaterialTheme.typography.titleMedium)
            if (points.size > 1) TextButton(onClick = {
                if (!playing && index == points.lastIndex) cursor = 0
                playing = !playing
            }) {
                Icon(if (playing) Pause else Play, null, Modifier.size(18.dp))
                Text(if (playing) stringResource(R.string.shared_pause) else stringResource(R.string.ui_replay), Modifier.padding(start = 4.dp))
            }
        }
        LiftSets(point)
    }
    duration?.let { DurationRanges(it) }
    if (sources != null) NutritionDetail(card, points, point, sources)
    card.streakHistory?.let { StreakRuns(it) }
    if (week != null) WeekBreakdown(card, week, week.reading(point.date))
    if (week != null) {
        val completedWeeks = week.fullWeekValues(points)
        if (completedWeeks.isNotEmpty()) {
            val average = formatNumber(roundTo(completedWeeks.average(), .1))
            Text("$average ${card.unit} on average over ${counted(completedWeeks.size, "full week")}",
                color = card.tint(), style = MaterialTheme.typography.labelLarge)
        }
    }
    if (duration == null && !lift) Text(card.description, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
    Text(stringResource(R.string.ui_recent_results), style = MaterialTheme.typography.titleMedium)
    if (card.weekly) Text(stringResource(R.string.ui_week_starting_monday), color = EisenColors.MutedForeground)
    // Keep a year of daily rows available without composing them all on the phone at once.
    var displayed by rememberSaveable(range) { mutableIntStateOf(30) }
    Column {
        for (i in points.indices.reversed().take(displayed)) {
            val p = points[i]
            val color = if (index == i) card.tint() else EisenColors.Foreground
            HorizontalDivider(color = EisenColors.Border)
            FlowRow(Modifier.fillMaxWidth().clickable {
                select(i)
                scope.launch { scroll.scrollTo(0) }
            }.semantics { selected = index == i }.heightIn(min = 52.dp).padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text(p.label, color = color)
                Text(card.amountOn(p), color = color, fontWeight = FontWeight.SemiBold)
            }
        }
        if (displayed < points.size) TextButton(onClick = { displayed += 30 }) {
            Text(stringResource(R.string.shared_history_show_older))
        }
    }
}

@Composable
private fun MetricReading(card: ProgressCard, point: CardPoint, change: String?, duration: WorkoutDuration?) {
    val value = point.value
    val goal = card.goal?.takeIf { it > 0 }
    val latest = point == card.points.last()
    val label = when {
        duration != null -> "${duration.subject} · ${point.label}"
        card.weekly -> if (latest) "This week so far" else "Week of ${point.label}"
        else -> point.label
    }
    val comparison = when {
        duration != null -> duration.headline
        goal != null -> "Goal · ${card.reading(goal.toDouble())}"
        card.streakHistory != null -> "Personal best · ${counted(card.streakHistory.best, "week")}"
        else -> change
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = EisenColors.MutedForeground)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            if (value == null) Text(if (latest) stringResource(R.string.shared_no_entry_today) else stringResource(R.string.shared_no_entry), style = MaterialTheme.typography.titleLarge)
            else FlowRow(itemVerticalAlignment = Alignment.Bottom) {
                Text(card.number(value), style = TabularNumbers, fontSize = 42.sp, fontWeight = FontWeight.Bold)
                Text(card.reading(value).substringAfter(' '), Modifier.padding(start = 6.dp, bottom = 4.dp),
                    color = EisenColors.MutedForeground, style = MaterialTheme.typography.titleMedium)
            }
            if (comparison != null) Text(comparison, color = card.tint(), style = MaterialTheme.typography.labelLarge)
        }
        if (goal != null && value != null) {
            ProgressTrack((value / goal).toFloat(), card.tint(), height = 9.dp)
        }
    }
}

@Composable
internal fun ReadingLines(card: ProgressCard, points: List<CardPoint>, index: Int, select: (Int) -> Unit) {
    val readings = points.mapIndexedNotNull { i, p -> p.value?.let { ChartPoint(i.toLong(), it) } }
    val series = listOf(ChartSeries(card.key, card.title, card.tint(), readings))
    TimeChart(series, index.toLong(), { it?.let { t -> select(t.toInt()) } }, ::formatNumber,
        { points[it.toInt()].label }, "${card.title} history", events = true,
        activeDescription = "${points[index].label}, ${card.reading(points[index].value)}")
}
