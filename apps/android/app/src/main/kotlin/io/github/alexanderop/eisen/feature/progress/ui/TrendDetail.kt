package io.github.alexanderop.eisen.feature.progress.ui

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

private val Play = pathIcon("Replay", "M6 4v16l13-8z", filled = true)
private val Pause = pathIcon("Pause", "M8 5v14M16 5v14")

@Composable
internal fun TrendDetail(model: Model, card: ProgressCard, scroll: ScrollState) {
    val duration = card.insight as? WorkoutDuration
    if (card.points.isEmpty()) {
        EmptyPanel(card.insight?.subject ?: "No entries yet", when {
            duration != null -> "Finish a timed strength workout to see its duration."
            card.group == CardGroup.WEIGHT -> "Log your first weigh-in to see your progress."
            else -> "Log a set in a workout to see your progress."
        })
        return
    }

    var count by rememberSaveable { mutableIntStateOf(8) }
    val points = card.points.takeLast(count)
    var cursor by rememberSaveable(count) { mutableIntStateOf(points.lastIndex) }
    val index = cursor.coerceIn(points.indices)
    val point = points[index]
    val lift = card.group == CardGroup.LIFTS
    var playing by remember(count, points) { mutableStateOf(false) }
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
    } else {
        MetricReading(card, point, change, duration)
    }
    if (duration == null) {
        val compact = largeText()
        val period = card.group.period
        if (compact) Text(period.replaceFirstChar(Char::uppercase), color = EisenColors.MutedForeground)
        ChoiceGroup(listOf(4, 8, 12), count,
            { if (compact) it.toString() else "$it $period" }, { count = it },
            description = { "$it $period" })
    }
    when {
        card.streakHistory != null -> StreakGrid(card, points, index, ::select)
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
                Text(if (playing) "Pause" else "Replay", Modifier.padding(start = 4.dp))
            }
        }
        LiftSets(point)
    }
    if (card.key == "protein" && point.sources.isNotEmpty()) ProteinContributions(point)
    if (card.weekly && card.streakHistory == null) {
        val completedWeeks = points.dropLast(1).mapNotNull { it.value }
        if (completedWeeks.isNotEmpty()) {
            val average = formatNumber(roundTo(completedWeeks.average(), .1))
            Text("$average ${card.unit} on average over ${counted(completedWeeks.size, "full week")}",
                color = card.tint(), style = MaterialTheme.typography.labelLarge)
        }
    }
    if (duration == null && !lift) Text(card.description, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
    Text("Recent results", style = MaterialTheme.typography.titleMedium)
    if (card.weekly) Text("Week starting Monday", color = EisenColors.MutedForeground)
    Column {
        for (i in points.indices.reversed()) {
            val p = points[i]
            val color = if (index == i) card.tint() else EisenColors.Foreground
            HorizontalDivider(color = EisenColors.Border)
            FlowRow(Modifier.fillMaxWidth().clickable {
                select(i)
                scope.launch { scroll.scrollTo(0) }
            }.semantics { selected = index == i }.heightIn(min = 52.dp).padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text(p.label, color = color)
                Text(card.reading(p.value), color = color, fontWeight = FontWeight.SemiBold)
            }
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
            if (value == null) Text(if (latest) "No entry today" else "No entry", style = MaterialTheme.typography.titleLarge)
            else FlowRow(itemVerticalAlignment = Alignment.Bottom) {
                Text(card.number(value), style = TabularNumbers, fontSize = 42.sp, fontWeight = FontWeight.Bold)
                Text(card.reading(value).substringAfter(' '), Modifier.padding(start = 6.dp, bottom = 4.dp),
                    color = EisenColors.MutedForeground, style = MaterialTheme.typography.titleMedium)
            }
            if (comparison != null) Text(comparison, color = card.tint(), style = MaterialTheme.typography.labelLarge)
        }
        if (goal != null && value != null) {
            ProgressTrack((value / goal).toFloat(), card.tint(), height = 9.dp)
            if (card.key == "protein" || card.key == "sessions") {
                Text(if (value >= goal) "Goal reached" else "${card.reading(goal - value)} to go", color = card.tint())
            }
        }
        if (card.group == CardGroup.FOOD && card.points.all { it.value == null }) {
            Text("Log food in your diary to see daily totals.", color = EisenColors.MutedForeground)
        }
    }
}

@Composable
internal fun ReadingLines(card: ProgressCard, points: List<CardPoint>, index: Int, select: (Int) -> Unit) {
    val readings = points.mapIndexedNotNull { i, p -> p.value?.let { ChartPoint(i.toLong(), it) } }
    val averages = card.averages.takeLast(points.size)
    val series = buildList {
        add(ChartSeries(card.key, card.title, if (averages.isEmpty()) card.tint() else EisenColors.MutedForeground, readings, dots = averages.isNotEmpty()))
        if (averages.isNotEmpty()) add(ChartSeries("average", "7-day average", card.tint(),
            averages.mapIndexed { i, v -> ChartPoint(i.toLong(), v) }))
    }
    TimeChart(series, index.toLong(), { it?.let { t -> select(t.toInt()) } }, ::formatNumber,
        { points[it.toInt()].label }, "${card.title} history", events = true,
        activeDescription = "${points[index].label}, ${card.reading(points[index].value)}")
    if (averages.isNotEmpty()) Text("7-day average · ${card.reading(roundTo(averages[index], .1))}",
        color = card.tint(), style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun ProteinContributions(point: CardPoint) {
    val foods = remember(point) { CardMix(1, point.sources) }
    if (foods.total == 0.0) return
    Text("Protein sources · ${point.label}", style = MaterialTheme.typography.titleMedium)
    for ((i, food) in foods.slices.withIndex()) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row {
                Text(food.label, Modifier.weight(1f))
                Text("${formatNumber(roundTo(food.value, .1))} g · ${foods.percentages[i]}%")
            }
            ProgressTrack((food.value / foods.total).toFloat(), EisenColors.Primary)
        }
    }
}
