package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.MAX_DAILY_STEPS
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
internal fun StepsCard(card: ProgressCard, small: Boolean = false) {
    val days = 7
    val recent = card.points.takeLast(days)
    val values = recent.mapNotNull { it.value }
    val total = card.latest
    val goal = card.goal
    val fraction = if (goal != null && total != null) total.toFloat() / goal else null
    val color = if (fraction != null && fraction >= 1f) EisenColors.Primary else card.tint()
    val ring = !small && !largeText() && fraction != null
    Column(Modifier.fillMaxWidth().padding(if (small) 14.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CardTitle(card, small)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (total == null) Text("No entry today", color = EisenColors.MutedForeground)
                else Text(card.number(total), style = TabularNumbers, fontSize = if (small) 24.sp else 34.sp,
                    fontWeight = FontWeight.Bold)
                val note = when {
                    goal == null -> if (total == null) "Log your steps" else "Today"
                    total == null -> "Goal · ${card.number(goal.toDouble())}"
                    total >= goal -> "Goal reached"
                    else -> "${card.number(goal - total)} to go"
                }
                Text(note, style = MaterialTheme.typography.bodyMedium, color = color)
            }
            if (ring && fraction != null) ProgressRing(fraction, color, 64.dp, 6.dp, animate = false) {
                Text("${if (fraction >= 1f) 100 else (fraction * 100).roundToInt().coerceAtMost(99)}%", style = MaterialTheme.typography.labelLarge)
            }
        }
        if (!ring && fraction != null) ProgressTrack(fraction, color, animate = false)
        if (values.isNotEmpty()) {
            Sparkline(card, Modifier.fillMaxWidth().height(if (small) 30.dp else 68.dp), days, grid = !small)
            if (!small) {
                if (!largeText()) Row(Modifier.fillMaxWidth()) {
                    for (point in recent) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(point.date.dayOfWeek.name.take(1), style = MaterialTheme.typography.labelMedium,
                            color = if (point == recent.last()) card.tint() else EisenColors.MutedForeground)
                    }
                }
                if (largeText()) {
                    Text("${recent.first().label} – ${recent.last().label}", style = MaterialTheme.typography.bodySmall,
                        color = EisenColors.MutedForeground)
                }
                val average = card.number(values.average().roundToInt().toDouble())
                Text("$average avg · ${counted(values.size, "day")} logged", color = EisenColors.MutedForeground,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
internal fun StepHistory(
    model: Model, card: ProgressCard, dispatch: (Msg) -> Unit,
    log: (String) -> Unit, goal: () -> Unit,
) {
    var count by rememberSaveable { mutableIntStateOf(7) }
    val now = today(model)
    ChoiceGroup(listOf(7, 14, STEP_DAYS), count, { counted(it, "day") }, { count = it })
    val points = card.points.takeLast(count)
    var selected by rememberSaveable(count) { mutableIntStateOf(points.lastIndex) }
    val point = points[selected]
    val total = point.value
    val target = card.goal
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(if (selected == points.lastIndex) "Today" else point.label, color = EisenColors.MutedForeground)
        if (total == null) {
            Text(if (selected == points.lastIndex) "No entry today" else "No entry", style = MaterialTheme.typography.titleLarge)
        } else {
            Text(card.number(total), fontSize = 42.sp, fontWeight = FontWeight.Bold, style = TabularNumbers)
            if (target != null && target > 0) {
                Text(if (total >= target) "Goal reached" else "${card.number(target - total)} to go", color = card.tint())
                ProgressTrack((total / target).toFloat(), card.tint())
            }
        }
    }
    val values = points.mapNotNull { it.value }
    if (values.isNotEmpty()) {
        ReadingBars(card, points, selected) { selected = it }
        val average = card.number(values.average().roundToInt().toDouble())
        Text("$average avg · ${counted(values.size, "day")} logged", color = EisenColors.MutedForeground)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = goal) {
            Text(card.goal?.let { "Goal · ${card.number(it.toDouble())}" } ?: "Set daily goal")
        }
        if (selected != points.lastIndex) OutlinedButton(onClick = { log(point.date.toString()) }) {
            Text("Log ${point.label}")
        }
    }
    StepConnection(model, dispatch)
    Text("Daily totals", style = MaterialTheme.typography.titleMedium)
    Column {
        for (point in card.points.takeLast(count).asReversed()) {
            val day = point.date.toString()
            HorizontalDivider(color = EisenColors.Border)
            Row(Modifier.fillMaxWidth().clickable { log(day) }.heightIn(min = 56.dp).padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (day == now) "Today" else point.label)
                    if (point.value != null) Text(if (day in model.state.dailySteps) "Manual" else "Health Connect",
                        style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
                }
                Text(card.reading(point.value), fontWeight = FontWeight.SemiBold)
                Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
            }
        }
    }
}

@Composable
private fun StepConnection(model: Model, dispatch: (Msg) -> Unit) {
    val sync = model.health.steps
    if (!sync.enabled && model.health.availability != HealthAvailability.AVAILABLE) return
    HorizontalDivider(color = EisenColors.Border)
    Column {
        Text("Health Connect", style = MaterialTheme.typography.titleMedium)
        Text("Read the last $STEP_DAYS days of step totals when Eisen opens. Manual entries take priority.",
            style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { dispatch(if (sync.enabled) Msg.Steps.Refresh else Msg.Steps.Connect) },
                enabled = sync.request == null) {
                Text(if (sync.request != null) "Checking steps…" else if (sync.enabled) "Refresh steps" else "Connect steps")
            }
            if (sync.enabled) TextButton(onClick = { dispatch(Msg.Steps.Disconnect) }) { Text("Disconnect") }
        }
        sync.notice?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
internal fun StepEntry(model: Model, initial: String, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val now = today(model)
    val yesterday = LocalDate.parse(now).minusDays(1).toString()
    var day by rememberSaveable { mutableStateOf(initial) }
    var pick by rememberSaveable { mutableStateOf(false) }
    val manual = model.state.dailySteps[day]
    val imported = model.health.steps.totals[day]
    var input by rememberSaveable(day) { mutableStateOf(manual?.toString().orEmpty()) }
    val total = input.toIntOrNull()?.takeIf { it in 0..MAX_DAILY_STEPS }
    CardSheet("Log steps", "Save steps", { dispatch(Msg.Steps.Log(day, total)); close() }, close, enabled = total != null) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(day == now, { day = now }, { Text("Today") })
            FilterChip(day == yesterday, { day = yesterday }, { Text("Yesterday") })
            val other = day != now && day != yesterday
            FilterChip(other, { pick = true }, { Text(if (other) shortDay(day, now) else "Pick date") })
        }
        StepField("Daily steps", input, { input = it })
        Text(if (imported == null) "Enter your total for the day from your phone or watch."
            else "Health Connect recorded $imported. Saving a manual total replaces it for this day.",
            color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
        if (manual != null) TextButton(onClick = { dispatch(Msg.Steps.Log(day, null)); close() }) {
            Text(if (imported == null) "Remove entry" else "Use Health Connect total")
        }
        StepConnection(model, dispatch)
    }
    if (pick) DayPickerDialog(day, "1900-01-01", now, { day = it }, { pick = false })
}

@Composable
internal fun StepGoalSheet(model: Model, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val goal = model.state.stepGoal
    var input by rememberSaveable { mutableStateOf(goal?.toString().orEmpty()) }
    val total = input.toIntOrNull()?.takeIf { it in 1..MAX_DAILY_STEPS }
    CardSheet("Daily step goal", "Save goal", { dispatch(Msg.Steps.Goal(total)); close() }, close, enabled = total != null) {
        StepField("Steps per day", input, { input = it })
        if (goal != null) TextButton(onClick = { dispatch(Msg.Steps.Goal(null)); close() }) { Text("Remove goal") }
    }
}

@Composable
private fun StepField(label: String, input: String, change: (String) -> Unit) {
    OutlinedTextField(value = input, onValueChange = { value ->
        if (value.length <= MAX_DAILY_STEPS.toString().length && value.all { it in '0'..'9' }) change(value)
    }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}
