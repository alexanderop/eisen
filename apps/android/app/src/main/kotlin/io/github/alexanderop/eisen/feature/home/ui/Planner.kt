package io.github.alexanderop.eisen.feature.home.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

private val intervals = listOf("Once", "Weekly", "Every 2 weeks")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlannerCard(model: Model, dispatch: (Msg) -> Unit) {
    var planner by rememberSaveable { mutableStateOf(false) }
    var goals by rememberSaveable { mutableStateOf(false) }
    val stats = remember(model.state, model.now, model.zone) { weekProgress(model) }
    EisenCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(ScreenInset), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Eyebrow("This week · Mon–Sun")
            for (stat in stats) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stat.label, style = MaterialTheme.typography.titleMedium)
                    Text("${stat.done} / ${stat.target}${stat.unit}", color = EisenColors.MutedForeground)
                }
                ProgressTrack(stat.done.toFloat() / stat.target, EisenColors.Primary)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { planner = true }) { Text("Week planner") }
                TextButton(onClick = { goals = true }) { Text("Weekly goals") }
            }
        }
    }
    if (planner || goals) {
        val close = { planner = false; goals = false }
        ModalBottomSheet(onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
            if (planner) Planner(model, dispatch, close)
            else GoalEditor(model, onSave = { dispatch(Msg.Planning.Goals(it)); close() }, onClose = close)
        }
    }
}

@Composable
internal fun Planner(model: Model, dispatch: (Msg) -> Unit, close: (() -> Unit)?) {
    val today = planningToday(model)
    val first = firstOfWeek(model)
    var week by rememberSaveable { mutableIntStateOf(0) }
    var selected by rememberSaveable(week, first) { mutableLongStateOf(today + week * 7L) }
    var adding by remember { mutableStateOf<PlanDay?>(null) }
    var editing by remember { mutableStateOf<PlannedVisit?>(null) }
    var session by remember { mutableStateOf<SessionEdit?>(null) }
    var building by remember { mutableStateOf(false) }
    val options = remember(model.state) { planOptions(model) }
    val days = remember(model.state, first, week, model.zone) { plannedWeek(model, first + week * 7L) }
    val day = adding
    val visit = editing
    val draft = session
    fun overview() {
        adding = null
        editing = null
        session = null
        building = false
    }
    androidx.activity.compose.BackHandler(enabled = day != null || visit != null || building || draft != null) { overview() }
    key(day, visit, week, building, draft) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                draft != null -> PlanSession(model, draft, dispatch, ::overview)
                building -> PlanBuilder(model, first + week.coerceAtLeast(if (today > first) 1 else 0) * 7L, ::overview) { msg, start ->
                    dispatch(msg)
                    week = ((start - first) / 7).toInt()
                    overview()
                }
                day != null -> Schedule(day, options.map { it.copy(target = it.target.snapshot(model)) }, dispatch, { session = SessionEdit(day.day, it) }, ::overview)
                visit != null -> EditVisit(model, visit, options, days, today,
                    model.state.active == null && model.state.liveTraining == null, { week += it }, dispatch,
                    { overview(); close?.invoke() }, { session = SessionEdit(visit.occurrence.entry.day, visit.occurrence.entry.target, visit) }, ::overview)
                else -> {
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                        Text("Week planner", style = MaterialTheme.typography.headlineSmall)
                        Button(onClick = { building = true }) { Icon(Icons.Plus, null); Text("New plan") }
                    }
                    WeekNavigation(week) { week += it }
                    WeekStripDates(days, selected) { selected = it }
                    val visits = days.flatMap { it.visits }
                    val done = trainingTimes(model.state).count { at ->
                        at <= model.now && model.epochDay(at) in days.first().day..days.last().day
                    }
                    val pending = visits.count { it.pending() && it.occurrence.entry.day >= today }
                    val goal = model.state.weeklyGoals.workouts
                    Text("$done done · $pending planned · Goal $goal", color = EisenColors.MutedForeground)
                    ProgressTrack((done.toFloat() / goal).coerceAtMost(1f), EisenColors.Primary)
                    if (week == 0) RecoveryCard(model, dispatch)
                    val active = days.firstOrNull { it.day == selected }
                    days.sortedByDescending { it == active }.forEach { date ->
                        val current = date.day == today
                        val status = when {
                            date.rest -> " · Rest day"
                            date.visits.isEmpty() && date.day >= today -> " · Open"
                            else -> ""
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { selected = date.day }, modifier = Modifier.weight(1f)) {
                                Text((if (current) "Today" else date.label) + status, Modifier.fillMaxWidth(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (date.day == selected) EisenColors.Primary else EisenColors.Foreground)
                            }
                            if (date.day >= today) {
                                TextButton(onClick = { selected = date.day; adding = date }) { Text(if (current) "Plan today" else "Add") }
                            }
                        }
                        date.visits.forEach { planned ->
                            val statusLabel = when {
                                planned.done -> "Done"
                                planned.occurrence.entry.skipped -> "Skipped"
                                planned.option == null -> "Unavailable"
                                date.day < today -> "Missed"
                                else -> intervals[planned.everyWeeks]
                            }
                            EisenCard(Modifier.fillMaxWidth(), onClick = { selected = date.day; editing = planned }) {
                                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (planned.option != null) PlanTile(model, planned.occurrence.entry.target)
                                    val time = planned.occurrence.entry.minute?.let { " · ${clockLabel(it)}" }.orEmpty()
                                    Text("${planned.option?.title ?: "Removed routine"} · $statusLabel$time", Modifier.weight(1f))
                                    Icon(Icons.ChevronRight, null)
                                }
                            }
                        }
                        if (date == active && date.day >= today) {
                            DayActions(model, date, days, dispatch,
                                { session = SessionEdit(date.day, it.occurrence.entry.target, it) },
                                { strength ->
                                    val target = if (strength) PlanTarget(DRAFT_KEY, true, lift = Routine(DRAFT_KEY, "", emptyList()))
                                        else PlanTarget(DRAFT_KEY, false, activity = ActivityRoutine("", emptyList()))
                                    session = SessionEdit(date.day, target)
                                }, { session = SessionEdit(date.day, it) })
                        }
                        HorizontalDivider(color = EisenColors.Border)
                    }
                    if (close != null) TextButton(onClick = close) { Text("Close planner") }
                }
            }
        }
    }
}

@Composable
private fun WeekNavigation(week: Int, move: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { move(-1) }) { Text("Previous week") }
        TextButton(onClick = { move(1) }) { Text("Next week") }
        if (week != 0) TextButton(onClick = { move(-week) }) { Text("This week") }
    }
}

@Composable
private fun Schedule(day: PlanDay, options: List<PlanOption>, dispatch: (Msg) -> Unit, adjust: (PlanTarget) -> Unit, back: () -> Unit) {
    var interval by rememberSaveable { mutableIntStateOf(0) }
    var minute by rememberSaveable { mutableStateOf<Int?>(null) }
    var selected by remember { mutableStateOf<PlanTarget?>(null) }
    DetailHeader(day.label, back)
    Text("Choose a routine", style = MaterialTheme.typography.titleMedium)
    options.forEach { option ->
        FilterChip(
            selected = selected == option.target, onClick = { selected = option.target },
            label = { Text("${option.title} · ${option.detail}") }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        )
    }
    selected?.let { target ->
        TextButton(onClick = { adjust(target) }) { Text("Adjust as a one-off") }
    }
    VisitTime(minute) { minute = it }
    ChoiceGroup(intervals.indices.toList(), interval, { intervals[it] }, { interval = it })
    Button(
        onClick = {
            selected?.let { dispatch(Msg.Planning.Schedule(day.day, it, interval, minute)) }
            back()
        },
        enabled = selected != null, modifier = Modifier.fillMaxWidth(),
    ) { Text("Add to plan") }
}

@Composable
private fun EditVisit(
    model: Model,
    visit: PlannedVisit,
    options: List<PlanOption>,
    days: List<PlanDay>,
    today: Long,
    canLift: Boolean,
    moveWeek: (Int) -> Unit,
    dispatch: (Msg) -> Unit,
    close: () -> Unit,
    adjust: () -> Unit,
    back: () -> Unit,
) {
    val occurrence = visit.occurrence
    val entry = occurrence.entry
    fun change(updated: PlanChange) {
        dispatch(Msg.Planning.Change(occurrence, updated))
        back()
    }
    DetailHeader(visit.option?.title ?: "Removed routine", back)
    Text("${planDayLabel(entry.day)} · ${intervals[visit.everyWeeks]}", color = EisenColors.MutedForeground)
    val series = model.state.plan.find { it.id == occurrence.planId }
    if (visit.everyWeeks > 0) {
        Text(series?.lastDay?.let { "Through ${planDayLabel(it)}" } ?: "Ongoing", color = EisenColors.MutedForeground)
    }
    if (visit.done) {
        Text("Completed", color = EisenColors.Primary)
    } else {
        if (entry.day == today && !entry.skipped && visit.option != null && canLift) {
            Button(onClick = { close(); dispatch(Msg.Planning.Start(occurrence)) }) {
                Text(if (entry.target.strength) "Start planned workout" else "Open planned session")
            }
        }
        if (visit.option != null && !entry.skipped && entry.day >= today) {
            FilledTonalButton(onClick = adjust) { Text("Adjust this session") }
        }
        var minute by rememberSaveable(occurrence.originalDay, occurrence.planId) { mutableStateOf(entry.minute) }
        VisitTime(minute) { minute = it }
        if (minute != entry.minute) Button(onClick = { change(entry.copy(minute = minute)) }) {
            Text("Save time")
        }
        FilledTonalButton(onClick = { change(entry.copy(skipped = !entry.skipped)) }) {
            Text(if (entry.skipped) "Restore visit" else "Skip this visit")
        }
        Text("Move this visit", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { moveWeek(-1) }, enabled = days.first().day > today) { Text("Earlier week") }
            TextButton(onClick = { moveWeek(1) }) { Text("Later week") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            days.filter { it.day >= today && it.day != entry.day }.forEach { day ->
                FilledTonalButton(onClick = { change(entry.copy(day = day.day, skipped = false)) }) {
                    Text("Move to ${day.label}")
                }
            }
        }
        Text("Replace this visit", style = MaterialTheme.typography.titleMedium)
        options.filter { it.target.key != entry.target.key || it.target.strength != entry.target.strength }.forEach { option ->
            FilledTonalButton(onClick = { change(entry.copy(target = option.target.snapshot(model), skipped = false)) }) {
                Text("Use ${option.title} · ${option.detail}")
            }
        }
    }
    ConfirmButton(
        if (visit.everyWeeks == 0) "Remove visit" else "Remove entire series", "Confirm removal",
        { dispatch(Msg.Planning.Remove(occurrence.planId)); back() }, ghost = true,
    )
    series?.group?.let { group ->
        ConfirmButton("Remove whole plan", "Remove all days in this plan", {
            dispatch(Msg.Planning.RemoveGroup(group)); back()
        }, ghost = true)
    }
}
