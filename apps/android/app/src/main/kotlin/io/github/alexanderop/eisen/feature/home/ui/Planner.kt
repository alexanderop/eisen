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

@Composable
internal fun DueToday(model: Model, dispatch: (Msg) -> Unit) {
    if (model.state.plan.isEmpty() || model.state.active != null) return
    val day = planningToday(model)
    val today = remember(model.state, day) { plannedWeek(model, day).first() }
    val visit = today.visits.firstOrNull { !it.done && !it.occurrence.entry.skipped && it.option != null } ?: return
    val option = visit.option ?: return
    EisenCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(ScreenInset), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Eyebrow("Planned today", color = EisenColors.Primary)
            Text("${option.title} · ${option.detail}", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { dispatch(Msg.Planning.Start(visit.occurrence)) }, modifier = Modifier.fillMaxWidth()) {
                Text(if (option.target.strength) "Start planned workout" else "Open planned session")
            }
        }
    }
}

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
private fun Planner(model: Model, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val today = planningToday(model)
    val first = firstOfWeek(model)
    var week by rememberSaveable { mutableIntStateOf(0) }
    var adding by remember { mutableStateOf<PlanDay?>(null) }
    var editing by remember { mutableStateOf<PlannedVisit?>(null) }
    val options = remember(model.state) { planOptions(model) }
    val days = remember(model.state, first, week, model.zone) { plannedWeek(model, first + week * 7L) }
    val day = adding
    val visit = editing
    key(day, visit, week) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                day != null -> Schedule(day, options, dispatch) { adding = null }
                visit != null -> EditVisit(visit, options, days, today, model.state.active == null, { week += it }, dispatch, close) { editing = null }
                else -> {
                    Text("Week planner", style = MaterialTheme.typography.headlineSmall)
                    WeekNavigation(week) { week += it }
                    days.forEach { date ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val current = date.day == today
                            Text(
                                if (current) "Today · ${date.label}" else date.label,
                                Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                                color = if (current) EisenColors.Primary else EisenColors.Foreground,
                            )
                            if (date.day >= today) {
                                TextButton(onClick = { adding = date }) { Text(if (current) "Plan today" else "Add") }
                            }
                        }
                        date.visits.forEach { planned ->
                            val status = when {
                                planned.done -> "Done"
                                planned.occurrence.entry.skipped -> "Skipped"
                                planned.option == null -> "Unavailable"
                                date.day < today -> "Missed"
                                else -> intervals[planned.everyWeeks]
                            }
                            FilledTonalButton(onClick = { editing = planned }, modifier = Modifier.fillMaxWidth()) {
                                Text("${planned.option?.title ?: "Removed routine"} · $status")
                            }
                        }
                        HorizontalDivider(color = EisenColors.Border)
                    }
                    TextButton(onClick = close) { Text("Close planner") }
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
private fun Schedule(day: PlanDay, options: List<PlanOption>, dispatch: (Msg) -> Unit, back: () -> Unit) {
    var interval by rememberSaveable { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<PlanTarget?>(null) }
    DetailHeader(day.label, back)
    Text("Choose a routine", style = MaterialTheme.typography.titleMedium)
    options.forEach { option ->
        FilterChip(
            selected = selected == option.target, onClick = { selected = option.target },
            label = { Text("${option.title} · ${option.detail}") }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        )
    }
    if (options.none { !it.target.strength }) {
        Text("For other sports, open Quick actions → Log activity, choose your sports and tap Save as routine.", color = EisenColors.MutedForeground)
    }
    ChoiceGroup(intervals.indices.toList(), interval, { intervals[it] }, { interval = it })
    Button(
        onClick = {
            selected?.let { dispatch(Msg.Planning.Schedule(day.day, it, interval)) }
            back()
        },
        enabled = selected != null, modifier = Modifier.fillMaxWidth(),
    ) { Text("Add to plan") }
}

@Composable
private fun EditVisit(
    visit: PlannedVisit,
    options: List<PlanOption>,
    days: List<PlanDay>,
    today: Long,
    canLift: Boolean,
    moveWeek: (Int) -> Unit,
    dispatch: (Msg) -> Unit,
    close: () -> Unit,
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
    if (visit.done) {
        Text("Completed", color = EisenColors.Primary)
    } else {
        if (entry.day == today && !entry.skipped && visit.option != null && (!entry.target.strength || canLift)) {
            Button(onClick = { close(); dispatch(Msg.Planning.Start(occurrence)) }) {
                Text(if (entry.target.strength) "Start planned workout" else "Open planned session")
            }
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
        options.filter { it.target != entry.target }.forEach { option ->
            FilledTonalButton(onClick = { change(entry.copy(target = option.target, skipped = false)) }) {
                Text("Use ${option.title} · ${option.detail}")
            }
        }
    }
    ConfirmButton(
        if (visit.everyWeeks == 0) "Remove visit" else "Remove entire series", "Confirm removal",
        { dispatch(Msg.Planning.Remove(occurrence.planId)); back() }, ghost = true,
    )
}
