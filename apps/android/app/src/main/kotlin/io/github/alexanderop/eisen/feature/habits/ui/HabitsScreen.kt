package io.github.alexanderop.eisen.feature.habits.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.habits.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.DayOfWeek

private val HabitColor.tint: Color get() = when (this) {
    HabitColor.PURPLE -> Color(0xFFB4A3FF)
    HabitColor.BLUE -> Color(0xFF7CBDF8)
    HabitColor.GREEN -> Color(0xFFAADE73)
    HabitColor.ORANGE -> Color(0xFFFFAB65)
    HabitColor.RED -> Color(0xFFFF8995)
    HabitColor.TEAL -> Color(0xFF71DAC6)
    HabitColor.YELLOW -> Color(0xFFFCD460)
    HabitColor.PINK -> Color(0xFFF39DE0)
}
private val HabitIcon.vector: ImageVector get() = when (this) {
    HabitIcon.CHECK -> Icons.Check
    HabitIcon.TRAINING -> Icons.Workouts
    HabitIcon.WALK -> Icons.Activity
    HabitIcon.FOOD -> Icons.Food
    HabitIcon.BOOK -> Icons.History
    HabitIcon.CLOCK -> Icons.Timer
    HabitIcon.HOME -> Icons.Home
    HabitIcon.TARGET -> Icons.Goal
}
private val HabitSource.label: Int get() = when (this) {
    HabitSource.MANUAL -> R.string.habit_manual
    HabitSource.PROTEIN -> R.string.habit_protein
    HabitSource.CALORIES -> R.string.habit_calories
    HabitSource.STEPS -> R.string.habit_steps
    HabitSource.STRENGTH -> R.string.habit_strength
    HabitSource.WORKOUT -> R.string.habit_workout
}
private val HabitKind.label: Int get() = when (this) {
    HabitKind.CHECK -> R.string.habit_check
    HabitKind.COUNT -> R.string.habit_count
    HabitKind.MEASURE -> R.string.habit_measure
}
private val HabitDirection.label: Int get() = when (this) {
    HabitDirection.BUILD -> R.string.habit_build
    HabitDirection.AVOID -> R.string.habit_avoid
}
private val HabitIcon.label: Int get() = when (this) {
    HabitIcon.CHECK -> R.string.habit_check
    HabitIcon.TRAINING -> R.string.habit_strength
    HabitIcon.WALK -> R.string.habit_steps
    HabitIcon.FOOD -> R.string.habit_food
    HabitIcon.BOOK -> R.string.habit_reading
    HabitIcon.CLOCK -> R.string.habit_time
    HabitIcon.HOME -> R.string.habit_home
    HabitIcon.TARGET -> R.string.habit_target
}
private val HabitColor.label: Int get() = when (this) {
    HabitColor.PURPLE -> R.string.habit_purple
    HabitColor.BLUE -> R.string.habit_blue
    HabitColor.GREEN -> R.string.habit_green
    HabitColor.ORANGE -> R.string.habit_orange
    HabitColor.RED -> R.string.habit_red
    HabitColor.TEAL -> R.string.habit_teal
    HabitColor.YELLOW -> R.string.habit_yellow
    HabitColor.PINK -> R.string.habit_pink
}

private fun number(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
private fun todayDate(model: Model) = LocalDate.ofEpochDay(planningToday(model))
private fun HabitSource.defaultUnit(): String = when (this) {
    HabitSource.PROTEIN -> "g"
    HabitSource.CALORIES -> "kcal"
    HabitSource.STEPS, HabitSource.STRENGTH, HabitSource.WORKOUT, HabitSource.MANUAL -> ""
}

@Composable
private fun statusLabel(status: HabitStatus) = stringResource(when (status) {
    HabitStatus.NOT_DUE -> R.string.habit_not_due
    HabitStatus.OPEN -> R.string.habit_open
    HabitStatus.COMPLETE -> R.string.habit_done
    HabitStatus.MISSED -> R.string.habit_missed
    HabitStatus.IN_PROGRESS -> R.string.habit_pending
})

@Composable
private fun ruleLabel(rule: HabitRule): String {
    val locale = LocalConfiguration.current.locales[0]
    val schedule = rule.weeklyDays?.let { stringResource(R.string.habit_weekly_days, it) }
        ?: if (rule.weekdays.size == 7) stringResource(R.string.habit_every_day)
        else rule.weekdays.sorted().joinToString(" · ") { DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, locale) }
    val goal = if (rule.kind == HabitKind.CHECK) stringResource(rule.direction.label)
        else (if (rule.direction == HabitDirection.BUILD) "≥ " else "≤ ") + number(rule.target) + " " + rule.unit
    return "$goal · $schedule"
}

@Composable
private fun HabitMark(habit: Habit, modifier: Modifier = Modifier) {
    Box(modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(habit.color.tint.copy(alpha = .14f)),
        contentAlignment = Alignment.Center) {
        Icon(habit.icon.vector, null, tint = habit.color.tint, modifier = Modifier.size(22.dp))
    }
}

/** Full-width Today card. Compact sizes use the shared Today section summary. */
@Composable
internal fun HabitTodayCard(model: Model, dispatch: (Msg) -> Unit) {
    val due = habitsToday(model)
    val day = todayDate(model)
    val completed = due.count { habitDoneToday(model, it) }
    EisenCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().clickable { dispatch(Msg.Habits.Open) }.heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.habit_title), style = MaterialTheme.typography.titleLarge)
                    Text(if (due.isEmpty()) stringResource(R.string.habit_empty_today) else
                        stringResource(R.string.habit_today_done, completed, due.size),
                        color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                }
                Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
            }
            if (due.isNotEmpty()) {
                ProgressTrack(completed.toFloat() / due.size)
                for (habit in due.take(5)) {
                    val rule = habit.ruleOn(day.toString()) ?: continue
                    val reading = habitReading(model, habit, day)
                    val week = habitWeek(model, habit, day)
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HabitMark(habit)
                        Column(Modifier.weight(1f)) {
                            Text(habit.name, fontWeight = FontWeight.SemiBold)
                            val info = week?.let { stringResource(R.string.habit_week_progress, it.done, it.target) }
                                ?: reading.value?.takeIf { rule.kind != HabitKind.CHECK }?.let { "${number(it)} / ${number(rule.target)} ${rule.unit}" }
                                ?: statusLabel(reading.status)
                            Text(info, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                        }
                        if (rule.source == HabitSource.MANUAL && rule.kind == HabitKind.CHECK) {
                            val checked = reading.status == HabitStatus.COMPLETE
                            ActionIcon(if (checked) Icons.Check else Icons.Plus,
                                stringResource(if (checked) R.string.habit_clear_named else R.string.habit_complete_named, habit.name),
                                onClick = {
                                    val value = if (checked) null else if (rule.direction == HabitDirection.BUILD) 1.0 else 0.0
                                    dispatch(Msg.Habits.Record(habit.id, day.toString(), value))
                                }, tint = if (checked) habit.color.tint else EisenColors.Foreground)
                        } else if (rule.source == HabitSource.MANUAL && rule.kind == HabitKind.COUNT) {
                            ActionIcon(Icons.Plus, stringResource(R.string.habit_increment_named, habit.name),
                                onClick = { dispatch(Msg.Habits.Record(habit.id, day.toString(), (reading.value ?: 0.0) + 1.0)) },
                                enabled = (reading.value ?: 0.0) < MAX_HABIT_VALUE)
                        } else {
                            ActionIcon(if (reading.status == HabitStatus.COMPLETE) Icons.Check else Icons.ChevronRight,
                                stringResource(R.string.habit_view_named, habit.name), onClick = { dispatch(Msg.Habits.Open) },
                                tint = if (reading.status == HabitStatus.COMPLETE) habit.color.tint else EisenColors.MutedForeground)
                        }
                    }
                }
            }
            if (due.isEmpty() || due.size > 5) TextButton(onClick = { dispatch(Msg.Habits.Open) }) {
                Text(stringResource(if (model.state.habits.isEmpty()) R.string.habit_add else R.string.habit_view_all))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HabitsScreen(model: Model, dispatch: (Msg) -> Unit) {
    val current = todayDate(model)
    var endDay by rememberSaveable { mutableStateOf(current.toString()) }
    val end = habitDate(endDay)?.coerceAtMost(current) ?: current
    var archived by rememberSaveable { mutableStateOf(false) }
    var edit by rememberSaveable { mutableStateOf<String?>(null) } // "" is a new habit
    var recordId by rememberSaveable { mutableStateOf<String?>(null) }
    var recordDay by rememberSaveable { mutableStateOf<String?>(null) }
    var chooseDate by rememberSaveable { mutableStateOf(false) }
    val active = model.state.habits.filter { it.ruleOn(current.toString())?.paused == false }
    val shown = if (archived) model.state.habits else active
    val due = habitsToday(model)
    val done = due.count { habitDoneToday(model, it) }
    val locale = LocalConfiguration.current.locales[0]
    val dateFormatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    val first = model.state.habits.flatMap { it.rules.take(1) }.mapNotNull { habitDate(it.from) }.minOrNull() ?: current

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            ActionIcon(Icons.Back, stringResource(R.string.shared_back), onClick = { dispatch(Msg.Habits.Close) })
            ScreenTitle(stringResource(R.string.habit_title), Modifier.weight(1f))
            ActionIcon(Icons.Plus, stringResource(R.string.habit_new), onClick = { edit = "" },
                enabled = model.state.habits.size < MAX_HABITS, tint = EisenColors.Primary)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                if (active.isEmpty()) EmptyPanel(
                    stringResource(R.string.habit_empty_title), stringResource(R.string.habit_empty_hint)) {
                    Button(onClick = { edit = "" }, enabled = model.state.habits.size < MAX_HABITS) { Text(stringResource(R.string.habit_add)) }
                } else EisenCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.habit_today_done, done, due.size), style = MaterialTheme.typography.headlineLarge)
                        Text(stringResource(R.string.habit_today_caption), color = EisenColors.MutedForeground)
                        if (due.isNotEmpty()) ProgressTrack(done.toFloat() / due.size)
                    }
                }
            }
            if (model.state.habits.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ActionIcon(Icons.ChevronLeft, stringResource(R.string.habit_previous_week),
                            onClick = { endDay = end.minusDays(7).toString() }, enabled = end.minusDays(6) > first)
                        TextButton(onClick = { chooseDate = true }, modifier = Modifier.weight(1f)) {
                            Text("${end.minusDays(6).format(dateFormatter)} – ${end.format(dateFormatter)}", textAlign = TextAlign.Center)
                        }
                        ActionIcon(Icons.ChevronRight, stringResource(R.string.habit_next_week),
                            onClick = { endDay = end.plusDays(7).coerceAtMost(current).toString() }, enabled = end < current)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = end == current, onClick = { endDay = current.toString() },
                            label = { Text(stringResource(R.string.shared_today)) })
                        FilterChip(selected = archived, onClick = { archived = !archived },
                            label = { Text(stringResource(R.string.habit_show_paused)) })
                    }
                }
                items(shown, key = { it.id }) { habit ->
                    val rule = habit.ruleOn(current.toString()) ?: habit.rules.last()
                    HabitCalendar(model, habit, rule, end, onEdit = { edit = habit.id },
                        onRecord = { day -> recordId = habit.id; recordDay = day.toString() })
                }
                item {
                    Text(stringResource(R.string.habit_legend), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    if (chooseDate) DayPickerDialog(end.toString(), first.toString(), current.toString(),
        onPick = { endDay = it }, onDismiss = { chooseDate = false })
    edit?.let { id ->
        val habit = model.state.habits.firstOrNull { it.id == id }
        if (id.isEmpty() || habit != null) HabitEditor(model, habit, dispatch) { edit = null }
    }
    val recording = model.state.habits.firstOrNull { it.id == recordId }
    val date = recordDay?.let { habitDate(it) }
    if (recording != null && date != null) {
        HabitRecordDialog(model, recording, date, dispatch) { recordId = null; recordDay = null }
    }
}

@Composable
private fun HabitCalendar(model: Model, habit: Habit, rule: HabitRule, end: LocalDate, onEdit: () -> Unit, onRecord: (LocalDate) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale) }
    val current = todayDate(model)
    val week = habitWeek(model, habit, end)
    val rate = habitRate(model, habit, end, 30)
    val weeklyRate = habitWeeklyRate(model, habit, end)
    EisenCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HabitMark(habit)
                Column(Modifier.weight(1f)) {
                    Text(habit.name, style = MaterialTheme.typography.titleMedium)
                    Text(if (rule.paused) stringResource(R.string.habit_paused) else ruleLabel(rule),
                        style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
                    if (rule.source != HabitSource.MANUAL) Text(stringResource(R.string.habit_from_source, stringResource(rule.source.label)),
                        style = MaterialTheme.typography.bodySmall, color = habit.color.tint)
                }
                ActionIcon(Icons.Pencil, stringResource(R.string.habit_edit_named, habit.name), onClick = onEdit)
            }
            if (habit.description.isNotBlank()) Text(habit.description, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            if (week != null) {
                Text(stringResource(R.string.habit_week_progress, week.done, week.target))
                ProgressTrack((week.done.toFloat() / week.target).coerceAtMost(1f))
            }
            val scroll = rememberScrollState()
            Row(Modifier.fillMaxWidth().horizontalScroll(scroll, reverseScrolling = true), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (daysAgo in 6L downTo 0L) {
                    val date = end.minusDays(daysAgo)
                    val reading = habitReading(model, habit, date)
                    val enabled = reading.status != HabitStatus.NOT_DUE
                    val status = statusLabel(reading.status)
                    val label = "${habit.name} · ${date.format(dateFormat)} · $status"
                    val value = reading.value?.let { if (habit.ruleOn(date.toString())?.kind != HabitKind.CHECK) number(it) else null }
                    val tint = habit.color.tint
                    Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale), style = MaterialTheme.typography.labelSmall,
                            color = EisenColors.MutedForeground, maxLines = 1)
                        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (date == current) FontWeight.Bold else FontWeight.Normal)
                        val shape = RoundedCornerShape(12.dp)
                        Box(Modifier.size(48.dp).clip(shape).background(
                            if (reading.status == HabitStatus.COMPLETE) tint else EisenColors.Muted)
                            .then(if (date == current) Modifier.border(1.dp, EisenColors.Foreground, shape) else Modifier)
                            .clickable(enabled = enabled, role = Role.Button) { onRecord(date) }
                            .semantics { contentDescription = label; stateDescription = status },
                            contentAlignment = Alignment.Center) {
                            when (reading.status) {
                                HabitStatus.COMPLETE -> Icon(Icons.Check, null, tint = Color(0xFF101218))
                                HabitStatus.MISSED -> Icon(Icons.Close, null, tint = EisenColors.MutedForeground)
                                HabitStatus.NOT_DUE -> Text("—", color = EisenColors.MutedForeground)
                                HabitStatus.IN_PROGRESS -> Text(value?.take(5) ?: "…", color = tint, style = MaterialTheme.typography.labelSmall)
                                HabitStatus.OPEN -> Text("·", color = EisenColors.MutedForeground)
                            }
                        }
                    }
                }
            }
            if (rule.weeklyDays == null) Text(stringResource(R.string.habit_rate, rate.done, rate.due, rate.unknown),
                style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
            else Text(stringResource(R.string.habit_weekly_rate, weeklyRate.done, weeklyRate.due, weeklyRate.unknown),
                style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
        }
    }
}


@Composable
private fun HabitRecordDialog(model: Model, habit: Habit, day: LocalDate, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val rule = habit.ruleOn(day.toString()) ?: return
    val reading = habitReading(model, habit, day)
    val manual = rule.source == HabitSource.MANUAL
    var input by rememberSaveable(habit.id, day.toString()) { mutableStateOf(reading.value?.let(::number).orEmpty()) }
    val locale = LocalConfiguration.current.locales[0]
    val value = input.replace(',', '.').toDoubleOrNull()
    val set: (Double?) -> Unit = { dispatch(Msg.Habits.Record(habit.id, day.toString(), it)); close() }
    AlertDialog(onDismissRequest = close, title = { Text(habit.name) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)))
            Text(statusLabel(reading.status))
            if (!manual) {
                Text(stringResource(R.string.habit_from_source, stringResource(rule.source.label)))
                Text(reading.value?.let { number(it) + " " + rule.unit } ?: stringResource(R.string.habit_no_data))
                Text(stringResource(R.string.habit_auto_explain), color = EisenColors.MutedForeground)
            } else if (rule.kind == HabitKind.CHECK) {
                Button(onClick = { set(1.0) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.habit_did_it)) }
                OutlinedButton(onClick = { set(0.0) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.habit_did_not)) }
            } else {
                OutlinedTextField(input, { input = it.take(18) }, singleLine = true,
                    label = { Text(stringResource(R.string.habit_value)) },
                    suffix = { Text(rule.unit) },
                    keyboardOptions = KeyboardOptions(keyboardType = if (rule.kind == HabitKind.COUNT) KeyboardType.Number else KeyboardType.Decimal))
                if (rule.kind == HabitKind.COUNT) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { input = number(((value ?: 0.0) - 1).coerceAtLeast(0.0)) }) { Text("−1") }
                    TextButton(onClick = { input = number(((value ?: 0.0) + 1).coerceAtMost(MAX_HABIT_VALUE)) }) { Text("+1") }
                }
            }
        }
    }, confirmButton = {
        if (manual && rule.kind != HabitKind.CHECK) TextButton(onClick = { if (value != null) set(value) },
            enabled = value != null && rule.validValue(value)) { Text(stringResource(R.string.habit_save_entry)) }
        else TextButton(onClick = close) { Text(stringResource(R.string.shared_close)) }
    }, dismissButton = {
        if (manual && reading.value != null) TextButton(onClick = { set(null) }) { Text(stringResource(R.string.habit_clear)) }
        else if (manual && rule.kind != HabitKind.CHECK) TextButton(onClick = close) { Text(stringResource(R.string.shared_cancel)) }
    })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HabitEditor(model: Model, habit: Habit?, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val today = todayDate(model).toString()
    val initial = habit?.ruleOn(today) ?: HabitRule(today)
    var name by rememberSaveable(habit?.id) { mutableStateOf(habit?.name.orEmpty()) }
    var description by rememberSaveable(habit?.id) { mutableStateOf(habit?.description.orEmpty()) }
    var source by rememberSaveable(habit?.id) { mutableStateOf(initial.source) }
    var kind by rememberSaveable(habit?.id) { mutableStateOf(initial.kind) }
    var direction by rememberSaveable(habit?.id) { mutableStateOf(initial.direction) }
    var target by rememberSaveable(habit?.id) { mutableStateOf(number(initial.target)) }
    var unit by rememberSaveable(habit?.id) { mutableStateOf(initial.unit) }
    var color by rememberSaveable(habit?.id) { mutableStateOf(habit?.color ?: HabitColor.PURPLE) }
    var icon by rememberSaveable(habit?.id) { mutableStateOf(habit?.icon ?: HabitIcon.CHECK) }
    var weekMask by rememberSaveable(habit?.id) { mutableIntStateOf(initial.weekdays.fold(0) { bits, day -> bits or (1 shl (day - 1)) }) }
    var weekly by rememberSaveable(habit?.id) { mutableStateOf(initial.weeklyDays != null) }
    var weeklyDays by rememberSaveable(habit?.id) { mutableIntStateOf(initial.weeklyDays ?: 3) }
    var reminder by rememberSaveable(habit?.id) { mutableStateOf(habit?.reminderMinute) }
    var askDiscard by rememberSaveable { mutableStateOf(false) }
    val weekdaySet = (1..7).filter { weekMask and (1 shl (it - 1)) != 0 }.toSet()
    val rule = HabitRule(today, source, kind, direction, if (kind == HabitKind.CHECK) 1.0
        else target.replace(',', '.').toDoubleOrNull() ?: -1.0, unit, weekdaySet, weeklyDays.takeIf { weekly }, initial.paused)
    val dirty = name != habit?.name.orEmpty() || description != habit?.description.orEmpty() ||
        rule.copy(from = initial.from) != initial || color != (habit?.color ?: HabitColor.PURPLE) ||
        icon != (habit?.icon ?: HabitIcon.CHECK) || reminder != habit?.reminderMinute
    val leave = { if (dirty) askDiscard = true else close() }
    val sourceNames = HabitSource.entries.associateWith { stringResource(it.label) }
    val kindNames = HabitKind.entries.associateWith { stringResource(it.label) }
    val directionNames = HabitDirection.entries.associateWith { stringResource(it.label) }
    val colorNames = HabitColor.entries.associateWith { stringResource(it.label) }
    val iconNames = HabitIcon.entries.associateWith { stringResource(it.label) }
    val locale = LocalConfiguration.current.locales[0]

    ModalBottomSheet(onDismissRequest = leave, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            DetailHeader(stringResource(if (habit == null) R.string.habit_new else R.string.habit_edit), leave)
            OutlinedTextField(name, { name = it.take(80) }, label = { Text(stringResource(R.string.habit_name)) },
                modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(description, { description = it.take(240) }, label = { Text(stringResource(R.string.habit_description)) },
                modifier = Modifier.fillMaxWidth(), maxLines = 3)
            if (habit == null) ChipChoice(stringResource(R.string.habit_source), HabitSource.entries, source,
                label = { sourceNames.getValue(it) }, onSelect = { chosen ->
                    if (chosen != null && chosen != source) {
                        source = chosen
                        kind = if (chosen == HabitSource.MANUAL) HabitKind.CHECK else HabitKind.MEASURE
                        direction = if (chosen == HabitSource.CALORIES) HabitDirection.AVOID else HabitDirection.BUILD
                        target = when (chosen) {
                            HabitSource.PROTEIN -> (model.state.foodGoal.protein ?: 180).toString()
                            HabitSource.CALORIES -> (model.state.foodGoal.kcal ?: 2500).toString()
                            HabitSource.STEPS -> (model.state.stepGoal ?: 7000).toString()
                            else -> "1"
                        }
                        unit = chosen.defaultUnit()
                        if (name.isBlank() && chosen != HabitSource.MANUAL) name = sourceNames.getValue(chosen)
                        icon = when (chosen) {
                            HabitSource.STRENGTH, HabitSource.WORKOUT -> HabitIcon.TRAINING
                            HabitSource.STEPS -> HabitIcon.WALK
                            HabitSource.PROTEIN, HabitSource.CALORIES -> HabitIcon.FOOD
                            HabitSource.MANUAL -> HabitIcon.CHECK
                        }
                    }
                })
            else Text(stringResource(R.string.habit_from_source, sourceNames.getValue(source)), color = EisenColors.MutedForeground)
            if (source != HabitSource.MANUAL) Text(stringResource(R.string.habit_auto_explain), color = EisenColors.MutedForeground)
            if (source == HabitSource.MANUAL) {
                Text(stringResource(R.string.habit_direction), style = MaterialTheme.typography.titleMedium)
                ChoiceGroup(HabitDirection.entries, direction, { directionNames.getValue(it) }, { direction = it })
                if (habit == null) {
                    Text(stringResource(R.string.habit_kind), style = MaterialTheme.typography.titleMedium)
                    ChoiceGroup(HabitKind.entries, kind, { kindNames.getValue(it) }, {
                        kind = it
                        if (it == HabitKind.CHECK) { target = "1"; unit = "" }
                    })
                }
            }
            if (kind != HabitKind.CHECK) {
                OutlinedTextField(target, { target = it.take(18) }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = if (kind == HabitKind.COUNT) KeyboardType.Number else KeyboardType.Decimal),
                    label = { Text(stringResource(if (direction == HabitDirection.BUILD) R.string.habit_at_least else R.string.habit_at_most)) },
                    suffix = { if (source != HabitSource.MANUAL) Text(unit) })
                if (source == HabitSource.MANUAL) OutlinedTextField(unit, { unit = it.take(24) }, modifier = Modifier.fillMaxWidth(),
                    singleLine = true, label = { Text(stringResource(R.string.habit_unit)) })
            }
            Text(stringResource(R.string.habit_repeat), style = MaterialTheme.typography.titleMedium)
            val repeatNames = listOf(stringResource(R.string.habit_weekdays), stringResource(R.string.habit_per_week))
            ChoiceGroup(listOf(false, true), weekly, { repeatNames[if (it) 1 else 0] }, { weekly = it })
            if (weekly) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (n in 1..7) FilterChip(selected = weeklyDays == n, onClick = { weeklyDays = n }, label = { Text(n.toString()) })
                }
                Text(stringResource(R.string.habit_weekly_days, weeklyDays), color = EisenColors.MutedForeground)
            } else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (day in 1..7) {
                    val bit = 1 shl (day - 1)
                    FilterChip(selected = weekMask and bit != 0, onClick = { weekMask = weekMask xor bit },
                        label = { Text(DayOfWeek.of(day).getDisplayName(TextStyle.SHORT, locale)) })
                }
                TextButton(onClick = { weekMask = 127 }) { Text(stringResource(R.string.habit_every_day)) }
            }
            Text(stringResource(R.string.habit_color), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (choice in HabitColor.entries) ActionIcon(if (choice == color) Icons.Check else Icons.Goal,
                    colorNames.getValue(choice), onClick = { color = choice }, tint = Color(0xFF101218), container = choice.tint)
            }
            ChipChoice(stringResource(R.string.habit_icon), HabitIcon.entries, icon, label = { iconNames.getValue(it) },
                icon = { it.vector }, onSelect = { if (it != null) icon = it })
            Text(stringResource(R.string.habit_reminders), style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TimeButton(reminder, suggestion = 20 * 60) { reminder = it }
                if (reminder != null) ActionIcon(Icons.Close, stringResource(R.string.habit_remove_reminder),
                    onClick = { reminder = null })
            }
            if (reminder != null && !model.notifications.granted)
                Text(stringResource(R.string.habit_permission_hint), color = EisenColors.MutedForeground)
            if (habit != null) {
                Text(stringResource(R.string.habit_edits_today), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { dispatch(Msg.Habits.Pause(habit.id, !initial.paused)); close() }, enabled = !dirty) {
                    Text(stringResource(if (initial.paused) R.string.habit_resume else R.string.habit_pause))
                }
            }
            Button(onClick = {
                dispatch(Msg.Habits.Save(habit?.id, name, description, rule, color, icon, reminder)); close()
            }, enabled = name.isNotBlank() && rule.validated() != null, modifier = Modifier.fillMaxWidth().heightIn(min = ButtonHeight)) {
                Text(stringResource(R.string.habit_save))
            }
            Spacer(Modifier.height(16.dp))
        }
    }
    if (askDiscard) AlertDialog(onDismissRequest = { askDiscard = false }, title = { Text(stringResource(R.string.habit_discard_question)) },
        confirmButton = { TextButton(onClick = close) { Text(stringResource(R.string.habit_discard)) } },
        dismissButton = { TextButton(onClick = { askDiscard = false }) { Text(stringResource(R.string.habit_keep_editing)) } })
}
