package io.github.alexanderop.eisen.feature.habits.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.habits.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

/** One habit over time. A day is chosen in the month and corrected below it. */
@Composable
internal fun HabitDetail(model: Model, habit: Habit, start: LocalDate, dispatch: (Msg) -> Unit, back: () -> Unit, edit: () -> Unit) {
    val today = todayDate(model)
    var chosen by rememberSaveable { mutableStateOf(start.toString()) }
    var months by rememberSaveable { mutableIntStateOf(0) }
    val day = habitDate(chosen) ?: today
    val rule = habit.ruleOn(today.toString()) ?: habit.rules.last()
    val logs = remember(model.state, model.health.steps, model.zone) { HabitLogs(model) }
    BackHandler(onBack = back)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 8.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            ActionIcon(Icons.Back, stringResource(R.string.shared_back), onClick = back)
            Spacer(Modifier.weight(1f))
            ActionIcon(Icons.Pencil, stringResource(R.string.habit_edit_named, habit.name), onClick = edit)
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenInset).padding(bottom = ScreenBottom),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                HabitMark(habit.icon, habit.color, size = 72.dp, done = true)
                Column(Modifier.weight(1f)) {
                    Text(habit.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    Text(if (rule.paused) stringResource(R.string.habit_paused) else ruleLabel(rule), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (habit.description.isNotEmpty()) Text(habit.description, color = EisenColors.MutedForeground)
            Stats(model, habit, rule, today, logs)
            Surface(color = EisenColors.Card, contentColor = EisenColors.Foreground, shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(horizontal = 6.dp, vertical = 10.dp)) {
                    Month(model, habit, YearMonth.from(start).plusMonths(months.toLong()), day, today, logs, { months += it }) { chosen = it.toString() }
                    HorizontalDivider(Modifier.padding(8.dp), color = EisenColors.Border)
                    DayEntry(model, habit, day, today, logs, dispatch)
                }
            }
            rule.source.explained?.let { Text(stringResource(it), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun Stats(model: Model, habit: Habit, rule: HabitRule, today: LocalDate, logs: HabitLogs) {
    val stats = remember(logs, habit, today) {
        // Today is not a miss while it can still be done.
        val end = if (habitReading(model, habit, today, logs).status == HabitStatus.COMPLETE) today else today.minusDays(1)
        val rate = habitRate(model, habit, end, 30, logs)
        val week = habitWeek(model, habit, today, logs)
        val streak = habitStreak(model, habit, logs)
        Triple(rate, week, streak)
    }
    val (rate, week, streak) = stats
    val shown = if (rule.weeklyDays != null && week != null) listOf("${week.done}/${week.target}" to R.string.habit_stat_week, "${rate.done}" to R.string.habit_stat_days)
        else listOf("${streak.now}" to R.string.habit_stat_streak, "${streak.best}" to R.string.habit_stat_best,
            (if (rate.due == 0) "–" else "${rate.done * 100 / rate.due}%") to R.string.habit_stat_rate)
    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((value, label) in shown) Surface(Modifier.weight(1f).fillMaxHeight(), color = EisenColors.Card, contentColor = EisenColors.Foreground, shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.semantics(mergeDescendants = true) {}.padding(12.dp)) {
                Text(value, style = MaterialTheme.typography.titleLarge.merge(TabularNumbers), fontWeight = FontWeight.ExtraBold)
                Text(stringResource(label), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Month(model: Model, habit: Habit, month: YearMonth, day: LocalDate, today: LocalDate, logs: HabitLogs, shift: (Int) -> Unit, pick: (LocalDate) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val title = remember(locale) { DateTimeFormatter.ofPattern("LLLL yyyy", locale) }
    val full = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale) }
    val first = habit.rules.first().from.let(::habitDate) ?: today
    Row(Modifier.fillMaxWidth().padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(month.format(title), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        ActionIcon(Icons.ChevronLeft, stringResource(R.string.habit_previous_month), onClick = { shift(-1) }, enabled = month > YearMonth.from(first))
        ActionIcon(Icons.ChevronRight, stringResource(R.string.habit_next_month), onClick = { shift(1) }, enabled = month < YearMonth.from(today))
    }
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        for (name in DayOfWeek.entries) Text(name.getDisplayName(TextStyle.NARROW, locale), Modifier.weight(1f), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall, color = EisenColors.MutedForeground)
    }
    val lead = month.atDay(1).dayOfWeek.value - 1
    val states = remember(logs, habit, month, today) { (1..month.lengthOfMonth()).map { habitReading(model, habit, month.atDay(it), logs).status } }
    for (week in (0 until lead + states.size).chunked(7)) Row(Modifier.fillMaxWidth()) {
        for (cell in week) {
            val number = cell - lead + 1
            if (number < 1) { Spacer(Modifier.weight(1f)); continue }
            val date = month.atDay(number)
            val status = states[number - 1]
            val label = "${date.format(full)}, ${statusLabel(status)}"
            val tint = habit.color.tint
            val ground = when (status) {
                HabitStatus.COMPLETE -> tint
                HabitStatus.IN_PROGRESS -> tint.copy(alpha = .35f).compositeOver(EisenColors.Muted)
                HabitStatus.NOT_DUE -> Color.Transparent
                HabitStatus.OPEN, HabitStatus.MISSED -> EisenColors.Muted
            }
            Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
                .selectable(date == day, enabled = date <= today, role = Role.RadioButton) { pick(date) }
                .then(if (date == day) Modifier.border(2.dp, EisenColors.Foreground, RoundedCornerShape(14.dp)) else Modifier)
                .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                Box(Modifier.padding(4.dp).size(36.dp).clip(RoundedCornerShape(11.dp)).background(ground)
                    .then(if (status == HabitStatus.MISSED) Modifier.border(1.5.dp, EisenColors.MutedForeground, RoundedCornerShape(11.dp)) else Modifier), contentAlignment = Alignment.Center) {
                    Text(number.toString(), Modifier.clearAndSetSemantics {}, maxLines = 1, style = MaterialTheme.typography.labelMedium.merge(TabularNumbers),
                        fontWeight = FontWeight.Bold, color = when (status) {
                            HabitStatus.COMPLETE -> HabitInk
                            HabitStatus.NOT_DUE -> EisenColors.MutedForeground.copy(alpha = .6f)
                            else -> EisenColors.Foreground
                        })
                }
            }
        }
        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun DayEntry(model: Model, habit: Habit, day: LocalDate, today: LocalDate, logs: HabitLogs, dispatch: (Msg) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val named = remember(locale) { DateTimeFormatter.ofPattern("EEEE, d MMM", locale) }
    val rule = habit.ruleOn(day.toString())
    val reading = habitReading(model, habit, day, logs)
    val record = { value: Double? -> dispatch(Msg.Habits.Record(habit.id, day.toString(), value)) }
    val title = if (day == today) stringResource(R.string.shared_today) else day.format(named)
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(when {
                rule == null || reading.status == HabitStatus.NOT_DUE || rule.kind == HabitKind.CHECK -> statusLabel(reading.status)
                rule.source == HabitSource.MANUAL -> stringResource(if (rule.direction == HabitDirection.AVOID) R.string.habit_of_most else R.string.habit_of,
                    amount(reading.value ?: 0.0), amount(rule.target), rule.unit).trim()
                reading.value == null -> stringResource(R.string.habit_no_data)
                rule.source == HabitSource.STRENGTH || rule.source == HabitSource.WORKOUT -> statusLabel(reading.status)
                else -> "${amount(reading.value)} ${rule.unit}".trim()
            }, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
        }
        if (rule == null || rule.source != HabitSource.MANUAL || reading.status == HabitStatus.NOT_DUE) return@Column
        if (rule.kind == HabitKind.CHECK) {
            val avoid = rule.direction == HabitDirection.AVOID
            val good = if (avoid) 0.0 else 1.0
            val yes = stringResource(if (avoid) R.string.habit_clean else R.string.habit_done)
            val no = stringResource(if (avoid) R.string.habit_slipped else R.string.habit_missed)
            ChoiceGroup(listOf<Double?>(good, 1.0 - good), reading.value, { if (it == good) yes else no }, record, neutral = true)
        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Stepper(reading.value ?: 0.0, { record(it) }, step = if (rule.kind == HabitKind.COUNT) 1.0 else .5, label = habit.name, max = MAX_HABIT_VALUE,
                snap = if (rule.kind == HabitKind.COUNT) 1.0 else .1)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // None of what has a limit is a result of its own: it is not the same as nothing logged.
            if (rule.kind != HabitKind.CHECK && rule.direction == HabitDirection.AVOID && reading.value == null)
                TextButton(onClick = { record(0.0) }) { Text(stringResource(R.string.habit_none_today)) }
            if (reading.value != null) TextButton(onClick = { record(null) }) { Text(stringResource(R.string.habit_clear)) }
        }
    }
}
