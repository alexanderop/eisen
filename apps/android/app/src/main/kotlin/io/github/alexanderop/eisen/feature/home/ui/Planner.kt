package io.github.alexanderop.eisen.feature.home.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import java.time.LocalDate
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import io.github.alexanderop.eisen.app.state.StateJson
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

private val TargetSaver = Saver<PlanTarget?, String>(
    save = { target -> target?.let { StateJson.encodeToString(PlanTarget.serializer(), it) } },
    restore = { StateJson.decodeFromString(PlanTarget.serializer(), it) },
)

private val intervals = listOf("Once", "Weekly", "Every 2 weeks")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlannerCard(model: Model, dispatch: (Msg) -> Unit, includeWeek: Boolean = false) {
    var planner by rememberSaveable { mutableStateOf(false) }
    var goals by rememberSaveable { mutableStateOf(false) }
    val stats = remember(model.state, model.now, model.zone) { weekProgress(model) }
    EisenCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(ScreenInset), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (includeWeek) {
                WeekSummary(model, Modifier.fillMaxWidth().clickable { dispatch(Msg.Nav.OpenTrainingLog) })
                val workouts = stats.first()
                val remaining = workouts.target - workouts.done
                Text(if (remaining <= 0) stringResource(R.string.shared_weekly_goal_reached) else "${counted(remaining.toInt(), "workout")} left this week",
                    style = MaterialTheme.typography.titleMedium)
            } else Eyebrow(stringResource(R.string.ui_this_week_mon_sun))
            for (stat in if (includeWeek) stats.drop(1) else stats) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stat.label, style = MaterialTheme.typography.titleMedium)
                    Text("${stat.done} / ${stat.target}${stat.unit}", color = EisenColors.MutedForeground)
                }
                ProgressTrack(stat.done.toFloat() / stat.target)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { planner = true }) { Text(stringResource(R.string.shared_week_planner)) }
                TextButton(onClick = { goals = true }) { Text(stringResource(R.string.shared_weekly_goals)) }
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
internal fun Planner(model: Model, dispatch: (Msg) -> Unit, close: (() -> Unit)?, back: (() -> Unit)? = null) {
    val today = planningToday(model)
    val first = firstOfWeek(model)
    var week by rememberSaveable { mutableIntStateOf(0) }
    val initialEdit = remember { model.undo.plan }
    val lastEdit = model.undo.plan?.takeIf { it !== initialEdit && it.after == model.state.plan }
    var adding by rememberSaveable { mutableStateOf<Long?>(null) }
    var editing by remember { mutableStateOf<PlannedVisit?>(null) }
    var session by remember { mutableStateOf<SessionEdit?>(null) }
    var building by rememberSaveable { mutableStateOf(false) }
    var suggested by rememberSaveable(stateSaver = SwapsSaver) { mutableStateOf(emptyMap<Long, PlanTarget>()) }
    val options = remember(model.state) { planOptions(model) }
    val days = remember(model.state, first, week, model.zone) { plannedWeek(model, first + week * 7L) }
    val day = days.find { it.day == adding }
    val visit = editing
    val draft = session
    fun overview() {
        adding = null
        editing = null
        session = null
        building = false
        suggested = emptyMap()
    }
    androidx.activity.compose.BackHandler(enabled = day != null || visit != null || building || draft != null) { overview() }
    key(day?.day, visit, if (visit == null) week else 0, building, draft) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                draft != null -> PlanSession(model, draft, dispatch, ::overview)
                building -> PlanBuilder(model, first + week.coerceAtLeast(0) * 7L, suggested, ::overview) { msg, start ->
                    dispatch(msg)
                    week = ((start - first) / 7).toInt()
                    overview()
                }
                day != null -> Schedule(day, today, options.map { it.copy(target = it.target.snapshot(model)) }, dispatch,
                    { session = SessionEdit(day.day, it) }, ::overview) {
                    DayActions(model, day, days, { dispatch(it); overview() },
                        { session = SessionEdit(day.day, it.occurrence.entry.target, it) },
                        { strength ->
                            val target = if (strength) PlanTarget(DRAFT_KEY, true, lift = Routine(DRAFT_KEY, "", emptyList()))
                                else PlanTarget(DRAFT_KEY, false, activity = ActivityRoutine("", emptyList()))
                            session = SessionEdit(day.day, target)
                        }, { session = SessionEdit(day.day, it) })
                }
                visit != null -> EditVisit(model, visit, options, days, today,
                    model.state.active == null && model.state.liveTraining == null, { week += it }, dispatch,
                    { overview(); close?.invoke() }, { session = SessionEdit(visit.occurrence.entry.day, visit.occurrence.entry.target, visit) }, ::overview)
                else -> {
                    // A page of Train has a Back action of its own. The sheets over Today close at the end.
                    if (back != null) DetailHeader(stringResource(R.string.shared_week_planner), back)
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                        if (back == null) Text(stringResource(R.string.shared_week_planner), style = MaterialTheme.typography.headlineSmall)
                        if (close != null) ActionIcon(Icons.Close, stringResource(R.string.ui_close_planner), onClick = close)
                        if (week >= 0) TextButton(onClick = { building = true }) { Text(stringResource(R.string.shared_new_plan)) }
                    }
                    PeriodNavigation("week", weekLabel(LocalDate.ofEpochDay(days.first().day), week), true, { week += it })
                    if (week != 0) TextButton(onClick = { week = 0 }) { Text(stringResource(R.string.shared_this_week)) }
                    if (lastEdit != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(lastEdit.label, Modifier.weight(1f), color = EisenColors.Primary)
                            TextButton(onClick = { dispatch(Msg.Planning.Undo) }) { Text(stringResource(R.string.shared_undo)) }
                        }
                    }
                    val visits = days.flatMap { it.visits }
                    val done = trainingTimes(model.state).count { at ->
                        at <= model.now && model.epochDay(at) in days.first().day..days.last().day
                    }
                    val pending = visits.count { it.pending() && it.occurrence.entry.day >= today }
                    val goal = model.state.weeklyGoals.workouts
                    Text("$done done · $pending planned · Goal $goal", color = EisenColors.MutedForeground)
                    ProgressTrack((done.toFloat() / goal).coerceAtMost(1f))
                    if (week == 0) RecoveryCard(model, dispatch)
                    if (week >= 0 && visits.isEmpty()) SuggestedWeek(model, days, { entries ->
                        suggested = entries.associate { it.day to it.target }
                        building = true
                    }, dispatch)
                    days.forEach { date ->
                        val current = date.day == today
                        val status = when {
                            date.rest -> " · Rest day"
                            date.visits.isEmpty() && date.day >= today -> " · Open"
                            else -> ""
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text((if (current) stringResource(R.string.shared_today) else date.label) + status, Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (current) EisenColors.Primary else EisenColors.Foreground)
                            if (date.day >= today) {
                                TextButton(onClick = { adding = date.day }, modifier = Modifier.semantics {
                                    contentDescription = "Plan ${date.label}"
                                }) { Text(if (current) stringResource(R.string.ui_plan_today) else stringResource(R.string.shared_add)) }
                            }
                        }
                        date.visits.forEach { planned ->
                            val statusLabel = when {
                                planned.done -> stringResource(R.string.shared_done)
                                planned.occurrence.entry.skipped -> "Skipped"
                                planned.option == null -> "Unavailable"
                                date.day < today -> "Missed"
                                else -> intervals[planned.everyWeeks]
                            }
                            EisenCard(Modifier.fillMaxWidth(), onClick = { editing = planned }) {
                                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (planned.option != null) PlanTile(model, planned.occurrence.entry.target)
                                    val time = planned.occurrence.entry.minute?.let { " · ${clockLabel(it)}" }.orEmpty()
                                    Text("${planned.option?.title ?: "Removed routine"} · $statusLabel$time", Modifier.weight(1f))
                                    Icon(Icons.ChevronRight, null)
                                }
                            }
                        }
                        HorizontalDivider(color = EisenColors.Border)
                    }
                }
            }
        }
    }
}

@Composable
private fun Schedule(day: PlanDay, today: Long, options: List<PlanOption>, dispatch: (Msg) -> Unit,
                     adjust: (PlanTarget) -> Unit, back: () -> Unit, more: @Composable () -> Unit) {
    var interval by rememberSaveable { mutableIntStateOf(0) }
    var minute by rememberSaveable { mutableStateOf<Int?>(null) }
    var selected by rememberSaveable(stateSaver = TargetSaver) { mutableStateOf<PlanTarget?>(null) }
    DetailHeader(day.label, back)
    if (day.day < today) {
        Text(stringResource(R.string.ui_this_date_has_passed_go_back_and_choose_a_new_day), color = EisenColors.Warn)
        return
    }
    val cardio = selected?.cardio
    if (day.rest) Text(stringResource(R.string.ui_adding_a_workout_replaces_this_rest_day), color = EisenColors.Warn)
    FilterChip(cardio != null, {
        selected = if (cardio == null) PlanTarget(DRAFT_KEY, false, cardio = CardioPlan()) else null
    }, label = { Text(stringResource(R.string.ui_cardio_choose_on_the_day)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp))
    if (cardio != null) CardioSettings(cardio) {
        selected = selected?.copy(cardio = it.copy(chosen = it.choices.singleOrNull()))
    }
    else options.forEach { option ->
        FilterChip(
            selected = selected == option.target, onClick = { selected = option.target },
            label = { Text("${option.title} · ${option.detail}") }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        )
    }
    selected?.takeIf { it.cardio == null }?.let { target ->
        TextButton(onClick = { adjust(target) }) { Text(stringResource(R.string.ui_adjust_as_a_one_off)) }
    }
    if (selected == null) {
        more()
        return
    }
    VisitTime(minute) { minute = it }
    ChoiceGroup(intervals.indices.toList(), interval, { intervals[it] }, { interval = it })
    Button(
        onClick = {
            selected?.let { dispatch(Msg.Planning.Schedule(day.day, it, interval, minute)) }
            back()
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(R.string.shared_add_to_plan)) }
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
    var action by rememberSaveable(occurrence.planId, occurrence.originalDay) { mutableStateOf("") }
    var configuring by rememberSaveable(occurrence.planId, occurrence.originalDay) { mutableStateOf(false) }
    if (configuring && entry.target.cardio != null) {
        var draft by rememberSaveable(stateSaver = TargetSaver) { mutableStateOf<PlanTarget?>(entry.target) }
        val target = draft ?: return
        CardioSettings(target.cardio ?: return) { settings ->
            draft = target.copy(cardio = settings.copy(chosen = settings.choices.singleOrNull() ?: settings.chosen?.takeIf { it in settings.options }))
        }
        Button(onClick = { change(entry.copy(target = target)) }) { Text(stringResource(R.string.ui_save_this_session)) }
        TextButton(onClick = { configuring = false }) { Text(stringResource(R.string.shared_cancel)) }
        return
    }
    if (visit.done) {
        Text(stringResource(R.string.ui_completed), color = EisenColors.Primary)
    } else {
        if (entry.target.cardio != null && !entry.skipped && entry.day >= today) {
            CardioChoice(occurrence, dispatch, back)
            TextButton(onClick = { configuring = true }) { Text(stringResource(R.string.ui_edit_cardio_options)) }
        }
        if (entry.day == today && !entry.skipped && visit.option != null && canLift &&
            (entry.target.cardio == null || entry.target.cardio.chosen != null)) {
            Button(onClick = { close(); dispatch(Msg.Planning.Start(occurrence)) }) {
                if (entry.target.strength) LeadingIcon(Icons.Play)
                Text(if (entry.target.strength) stringResource(R.string.shared_start_planned_workout) else stringResource(R.string.shared_open_planned_session))
            }
        }
        if (visit.option != null && entry.target.cardio == null && !entry.skipped && entry.day >= today) {
            FilledTonalButton(onClick = adjust) { Text(stringResource(R.string.ui_adjust_this_session)) }
        }
        VisitTime(entry.minute) { change(entry.copy(minute = it)) }
        FilledTonalButton(onClick = { change(entry.copy(skipped = !entry.skipped)) }) {
            Text(if (entry.skipped) stringResource(R.string.ui_restore_visit) else stringResource(R.string.shared_skip_this_visit))
        }
        Text(stringResource(R.string.ui_changes_affect_this_date_only), color = EisenColors.MutedForeground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Move workout", "Change workout").forEach { label ->
                FilterChip(action == label, { action = if (action == label) "" else label }, label = { Text(label) })
            }
        }
        if (action == "Move workout") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { moveWeek(-1) }, enabled = days.first().day > today) { Text(stringResource(R.string.shared_earlier_week)) }
                TextButton(onClick = { moveWeek(1) }) { Text(stringResource(R.string.shared_later_week)) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                days.filter { it.day >= today && it.day != entry.day }.forEach { day ->
                    FilledTonalButton(onClick = { change(entry.copy(day = day.day, skipped = false)) }) {
                        Text("Move to ${day.label}" + when {
                            day.rest -> " · replaces rest"
                            day.visits.any { it.pending() } -> " · already planned"
                            else -> ""
                        })
                    }
                }
            }
        } else if (action == "Change workout") {
            FilledTonalButton(onClick = {
                change(entry.copy(target = PlanTarget(DRAFT_KEY, false, cardio = CardioPlan()), skipped = false))
            }) { Text(stringResource(R.string.shared_any_cardio)) }
            options.filter { it.target.key != entry.target.key || it.target.strength != entry.target.strength }.forEach { option ->
                FilledTonalButton(onClick = { change(entry.copy(target = option.target.snapshot(model), skipped = false)) }) {
                    Text("Use ${option.title} · ${option.detail}")
                }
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
