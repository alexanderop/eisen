package io.github.alexanderop.eisen.feature.workout.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

@Composable
internal fun TrainingHub(model: Model, dispatch: (Msg) -> Unit, strength: (String?) -> Unit) {
    val active = model.state.active
    val live = model.state.liveTraining
    val first = firstTraining(model) && active == null && live == null
    val visit = todayView(model).visit?.takeIf { it.pending() }
    val next = nextRoutine(model)
    val plan = { dispatch(Msg.Nav.ShowTrain(TrainPage.PLAN)) }
    val openLive = { dispatch(Msg.Live.Inspect) }
    val openWorkout = { dispatch(Msg.Nav.OpenWorkout) }
    fun browse(page: TimerPage) {
        dispatch(Msg.Nav.SelectTab(Tab.TIMER))
        dispatch(Msg.Nav.ShowTimerPage(page, root = true))
    }
    val picks = remember(model.state, first) {
        if (first) listOfNotNull(TrainingPick.Lift(next), circuitPick(model, "wod-venus")) else recentTraining(model)
    }
    Column(
        Modifier.fillMaxSize()
            .then(if (model.activityDraft != null) Modifier.clearAndSetSemantics {} else Modifier)
            .verticalScroll(rememberScrollState())
            .padding(start = ScreenInset, end = ScreenInset, top = ScreenInset, bottom = ScreenBottom),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            ScreenTitle(stringResource(R.string.shared_train))
            TextButton(onClick = plan) { LeadingIcon(Icons.Calendar); Text(stringResource(R.string.shared_plan_week)) }
        }
        when {
            live != null -> {
                val paused = live.pausedAt != null
                TrainFocus(stringResource(if (paused) R.string.shared_paused else R.string.shared_in_progress),
                    sportLabel(live.current.sport), stringResource(R.string.shared_hub_step, live.index + 1, live.plan.size),
                    stringResource(if (paused) R.string.shared_hub_paused else R.string.shared_hub_open), openLive, openLive)
            }
            active != null -> TrainFocus(stringResource(R.string.shared_in_progress), active.name,
                stringResource(R.string.shared_hub_sets, active.exercises.sumOf { log -> log.sets.count { it != null } }),
                stringResource(R.string.shared_resume_workout), openWorkout, openWorkout)
            first -> Unit
            visit?.option != null && !visit.option.target.strength -> VisitCard(model, visit, dispatch)
            else -> {
                val routine = visit?.option?.target?.lifting(model)?.let(model.state::upcoming) ?: next
                val preview = { strength(null) }
                val lead = routine.slots.firstNotNullOfOrNull { findExercise(model, it.exerciseId) }
                TrainFocus(stringResource(if (visit == null) R.string.shared_next_up else R.string.shared_planned_today),
                    visit?.option?.title ?: routine.name, counts(routine),
                    stringResource(if (lead == null) R.string.shared_add_exercise else R.string.shared_start_workout),
                    preview, {
                        when {
                            lead == null -> preview()
                            visit != null -> dispatch(Msg.Planning.Start(visit.occurrence))
                            else -> dispatch(Msg.App.LaunchWorkout(routine.id, false, false))
                        }
                    }, lead?.image)
            }
        }
        SectionLabel(stringResource(R.string.shared_hub_choose))
        val choices = listOf(
            Destination(Icons.Workouts, R.string.shared_strength_training, R.string.shared_hub_strength_note) { strength(null) },
            Destination(Icons.Streak, R.string.shared_hub_wods, R.string.shared_hub_wod_note) { browse(TimerPage.WODS) },
            Destination(Icons.Timer, R.string.shared_timer, R.string.shared_hub_timer_note) { browse(TimerPage.TIMERS) },
            Destination(SportIcons.Boxing, R.string.shared_hub_boxing, R.string.shared_hub_box_note) {
                browse(TimerPage.TIMERS)
                dispatch(boxingSetupFromTrain())
            },
            Destination(SportIcons.Bike, R.string.shared_hub_cardio, R.string.shared_hub_cardio_note) { dispatch(Msg.Nav.ShowTrain(TrainPage.CARDIO)) },
            Destination(Icons.Plan, R.string.shared_plan_a_session, R.string.shared_hub_mix_note) {
                when {
                    live != null -> openLive()
                    active != null -> openWorkout()
                    else -> dispatch(Msg.Activities.Plan)
                }
            },
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val single = largeText() || maxWidth < 312.dp
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (pair in choices.chunked(if (single) 1 else 2)) {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { option ->
                            EisenCard(Modifier.weight(1f).fillMaxHeight(), onClick = option.open) {
                                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Icon(option.icon, null, tint = EisenColors.Primary)
                                        Icon(Icons.ChevronRight, null, Modifier.size(18.dp), tint = EisenColors.MutedForeground)
                                    }
                                    Text(stringResource(option.title), style = MaterialTheme.typography.titleMedium)
                                    Text(stringResource(option.note), style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (picks.isNotEmpty() && active == null && live == null) {
            SectionLabel(stringResource(if (first) R.string.shared_hub_try else R.string.shared_hub_recent))
            EisenCard(Modifier.fillMaxWidth()) {
                picks.forEachIndexed { index, pick ->
                    if (index > 0) HorizontalDivider(color = EisenColors.Border)
                    when (pick) {
                        is TrainingPick.Lift -> {
                            val routine = pick.routine
                            val image = routine.slots.firstNotNullOfOrNull { findExercise(model, it.exerciseId) }?.image
                            TrainingRow(routine.name, counts(routine), { strength(routine.id) },
                                { dispatch(Msg.App.LaunchWorkout(routine.id, false, false)) }) { ExerciseTile(image, routine.name) }
                        }
                        is TrainingPick.Unsaved -> TrainingRow(pick.workout.name, stringResource(R.string.shared_hub_reuse),
                            { dispatch(Msg.Routines.Begin(pick.workout.id)) }) { Icon(Icons.Workouts, null) }
                        is TrainingPick.Circuit -> TrainingRow(pick.name, pick.format,
                            { browse(TimerPage.WODS); dispatch(Msg.Wods.Open(pick.id)) },
                            { browse(TimerPage.WODS); dispatch(Msg.Wods.Start(pick.id)) }) {
                            ExerciseMotion(pick.exerciseId?.let { findExercise(model, it) }, 48.dp)
                        }
                        is TrainingPick.Clock -> {
                            val preview = { browse(TimerPage.TIMERS); dispatch(pick.setup) }
                            TrainingRow(pick.name, pick.summary, preview, { preview(); dispatch(Msg.Timer.Start) }) { Icon(Icons.Timer, null) }
                        }
                        is TrainingPick.Mixed -> {
                            val routine = pick.session.routine.forRepeat()
                            val preview = { dispatch(Msg.Activities.Repeat(pick.session.id, planning = true)) }
                            val detail = if (routine.blocks.size == 1) activityDuration(routine.blocks.single().durationSeconds)
                                else routine.blocks.take(3).map { sportLabel(it.sport) }.joinToString(" · ")
                            TrainingRow(if (routine.name == routine.blocks.singleOrNull()?.sport) sportLabel(routine.name) else routine.name, detail, preview,
                                { preview(); dispatch(Msg.Live.Start()) }) { Icon(Icons.Activity, null) }
                        }
                    }
                }
            }
        }
        EisenCard(Modifier.fillMaxWidth()) {
            TrainingRow(stringResource(R.string.shared_exercises), stringResource(R.string.shared_hub_exercises),
                { dispatch(Msg.Nav.ShowTrain(TrainPage.EXERCISES)) }) { Icon(Icons.Search, null) }
        }
    }
}

private data class Destination(val icon: ImageVector, val title: Int, val note: Int, val open: () -> Unit)

@Composable
private fun SectionLabel(label: String) {
    Text(label, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun counts(routine: Routine) = stringResource(R.string.shared_hub_lift_counts, routine.slots.size, routine.slots.sumOf { it.sets })

@Composable
private fun TrainFocus(label: String, name: String, detail: String, action: String, open: () -> Unit, start: () -> Unit, image: String? = null) {
    HeroCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Eyebrow(label, color = EisenColors.Primary)
                Text(name, style = MaterialTheme.typography.titleLarge)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
            }
            if (image != null && !largeText()) ExerciseTile(image, name, size = 64.dp)
            Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
        }
        Button(onClick = start, Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp).fillMaxWidth().heightIn(min = ButtonHeight),
            shape = MaterialTheme.shapes.medium) {
            if (image != null) LeadingIcon(Icons.Play)
            Text(action)
        }
    }
}

@Composable
private fun TrainingRow(name: String, info: String, open: () -> Unit, start: (() -> Unit)? = null, art: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clickable(onClick = open).heightIn(min = 68.dp).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!largeText()) Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { art() }
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(info, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
            }
            if (start == null) Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
        }
        if (start != null) ActionIcon(Icons.Play, stringResource(R.string.shared_start_named_workout, name), start, tint = EisenColors.Primary)
    }
}

@Composable
internal fun CardioOverview(model: Model, dispatch: (Msg) -> Unit) {
    val active = model.state.active != null || model.state.liveTraining != null
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = ScreenInset, end = ScreenInset, bottom = ScreenBottom),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DetailHeader(stringResource(R.string.shared_hub_cardio)) { dispatch(Msg.Nav.ShowTrain()) }
        if (active) {
            Button(onClick = { dispatch(if (model.state.liveTraining != null) Msg.Live.Inspect else Msg.Nav.OpenWorkout) }) { Text(stringResource(R.string.shared_hub_open)) }
            return@Column
        }
        Text(stringResource(R.string.shared_hub_pick_cardio), color = EisenColors.MutedForeground)
        EisenCard(Modifier.fillMaxWidth()) {
            cardioSports.forEachIndexed { index, sport ->
                if (index > 0) HorizontalDivider(color = EisenColors.Border)
                TrainingRow(sportLabel(sport), "15 min", {
                    dispatch(Msg.Activities.Plan)
                    dispatch(Msg.Activities.Insert(0, listOf(ActivityBlock(sport, 15, mode = TrainingMode.COUNTDOWN))))
                }) { Icon(sportIcon(sport), null, tint = EisenColors.Primary) }
            }
        }
    }
}
