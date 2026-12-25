package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.app.elm.upcoming
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.PlannedVisit
import io.github.alexanderop.eisen.app.elm.Tab
import io.github.alexanderop.eisen.app.elm.TrainDay
import io.github.alexanderop.eisen.app.elm.TrainPage
import io.github.alexanderop.eisen.app.elm.describeWeek
import io.github.alexanderop.eisen.app.elm.findExercise
import io.github.alexanderop.eisen.app.elm.firstTraining
import io.github.alexanderop.eisen.app.elm.lifting
import io.github.alexanderop.eisen.app.elm.nextRoutine
import io.github.alexanderop.eisen.app.elm.pending
import io.github.alexanderop.eisen.app.elm.previewLift
import io.github.alexanderop.eisen.app.elm.routineFacts
import io.github.alexanderop.eisen.app.elm.settings
import io.github.alexanderop.eisen.app.elm.todayView
import io.github.alexanderop.eisen.app.elm.trainWeek
import io.github.alexanderop.eisen.app.elm.weekProgress
import io.github.alexanderop.eisen.app.elm.workoutRunning
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.ButtonHeight
import io.github.alexanderop.eisen.core.ui.EisenCard
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.ExerciseTile
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.core.ui.HeroCard
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.LeadingIcon
import io.github.alexanderop.eisen.core.ui.ReorderableColumnItem
import io.github.alexanderop.eisen.core.ui.ScreenBottom
import io.github.alexanderop.eisen.core.ui.ScreenInset
import io.github.alexanderop.eisen.core.ui.ScreenTitle
import io.github.alexanderop.eisen.core.ui.fmtLoad
import io.github.alexanderop.eisen.core.ui.largeText
import io.github.alexanderop.eisen.core.ui.longPressToReorder
import io.github.alexanderop.eisen.core.ui.moveActions
import io.github.alexanderop.eisen.core.ui.rememberColumnReorderState
import io.github.alexanderop.eisen.core.ui.reorderContainer
import io.github.alexanderop.eisen.feature.workout.Routine
import io.github.alexanderop.eisen.feature.workout.defaultRoutines
import io.github.alexanderop.eisen.feature.workout.goalText
import kotlinx.coroutines.launch

/** The exercises a card shows before "+ 2 more". */
private const val SHOWN_EXERCISES = 3

/**
 * The landing page of Train answers "what do I train now?": the week, then one workout with its loads and its Start,
 * then the other routines. Choosing one of those only changes what this page shows; the rotation moves once it is trained.
 */
@Composable
internal fun TrainOverview(model: Model, chosenId: String?, choose: (String?) -> Unit, dispatch: (Msg) -> Unit) {
    val routines = model.state.routines
    val next = nextRoutine(model)
    val active = model.state.active
    val free = active == null && !workoutRunning(model) && model.state.liveTraining == null
    val first = firstTraining(model)
    val visit = todayView(model).visit?.takeIf { free && it.pending() }
    // Today's planned routine is started from its visit, so choosing it again goes back to that.
    val usual = visit?.option?.target?.key ?: next.id
    val chosen = routines.find { it.id == chosenId && (it.id != usual || !free) }
    // While a workout runs, resuming it is what comes next.
    val shown = chosen?.let(model.state::upcoming) ?: if (!free) null else if (visit != null) null else next
    val covered = shown?.id ?: visit?.option?.target?.key
    val others = routines.filter { it.id != covered }

    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val move = { from: Int, to: Int ->
        // The list leaves out the routine in the card above: its places are not the rotation's.
        dispatch(Msg.Routines.Move(routines.indexOf(others[from]), routines.indexOf(others[to])))
    }
    val reorder = rememberColumnReorderState(keys = others.map { it.id }, onMove = move, scrollState = scroll)

    Column(
        Modifier.fillMaxSize().reorderContainer(reorder).verticalScroll(scroll)
            .padding(start = ScreenInset, end = ScreenInset, top = ScreenInset, bottom = ScreenBottom),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            ScreenTitle(stringResource(R.string.shared_train))
            FlowRow {
                if (free) TextButton(onClick = { dispatch(Msg.Activities.Plan) }) {
                    LeadingIcon(Icons.Activity)
                    Text(stringResource(R.string.ui_training_session))
                }
                TextButton(onClick = { dispatch(Msg.Nav.SelectTab(Tab.TIMER)) }) { LeadingIcon(Icons.Timer); Text(stringResource(R.string.shared_timer)) }
                TextButton(onClick = { dispatch(Msg.Nav.ShowTrain(TrainPage.EXERCISES)) }) { Text(stringResource(R.string.shared_exercises)) }
            }
        }
        if (first) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.ui_train_today_plan_later), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.ui_try_a_sample_or_pick_exercises_as_you_go), color = EisenColors.MutedForeground)
            }
        } else Week(model) { dispatch(Msg.Nav.ShowTrain(TrainPage.PLAN)) }

        if (active != null) {
            HeroCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Eyebrow(stringResource(R.string.shared_in_progress), color = EisenColors.Primary)
                    Text(active.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Button(onClick = { dispatch(Msg.Nav.OpenWorkout) }, Modifier.fillMaxWidth().heightIn(min = ButtonHeight), shape = MaterialTheme.shapes.medium) {
                        LeadingIcon(Icons.Resume)
                        Text(stringResource(R.string.shared_resume_workout))
                    }
                }
            }
        }
        if (!free) Text(stringResource(R.string.ui_finish_your_current_session_before_starting_another), color = EisenColors.MutedForeground)

        if (shown != null) {
            val label = when {
                !free -> stringResource(R.string.ui_routine)
                chosen != null -> "Instead of ${visit?.option?.title ?: next.name}"
                else -> stringResource(R.string.shared_next_up)
            }
            key(shown.id) {
                WorkoutCard(model, shown, label, shown.name, edit = { dispatch(Msg.Nav.OpenRoutine(shown.id)) }, start = if (!free) null else ({
                    choose(null)
                    dispatch(Msg.App.LaunchWorkout(shown.id, restored = false, fromHistory = false))
                }))
            }
        } else if (visit != null) {
            VisitCard(model, visit, dispatch)
        }

        val begin: @Composable () -> Unit = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (free) FilledTonalButton(onClick = { dispatch(Msg.Routines.PickFirst(true)) }, Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.shared_start_empty_workout))
                }
                if (first) {
                    FilledTonalButton(onClick = { dispatch(Msg.Routines.Begin()) }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.ui_new_routine)) }
                    TextButton(onClick = { dispatch(Msg.Nav.ShowTrain(TrainPage.PLAN)) }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.ui_plan_week)) }
                }
            }
        }
        if (first) begin()

        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text(
                if (!free) stringResource(R.string.ui_your_routines) else if (others.isEmpty()) stringResource(R.string.ui_add_another_routine) else stringResource(R.string.ui_or_train_something_else),
                Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
            )
            if (!first) TextButton(onClick = { dispatch(Msg.Routines.Begin()) }) { LeadingIcon(Icons.Plus); Text(stringResource(R.string.ui_new_routine)) }
        }
        val seen = (shown ?: visit?.option?.target?.lifting(model))?.slots.orEmpty().map { it.exerciseId }.toSet()
        others.forEachIndexed { index, routine ->
            key(routine.id) {
                ReorderableColumnItem(reorder, key = routine.id, shape = MaterialTheme.shapes.large) {
                    // A hold picks the card up, so a tap still chooses it and the page still scrolls.
                    EisenCard(
                        Modifier.fillMaxWidth()
                            .longPressToReorder(reorder, routine.id, enabled = others.size > 1)
                            .semantics { customActions = moveActions(index, others.size, move) },
                        onClick = {
                            choose(routine.id)
                            scope.launch { scroll.animateScrollTo(0) }
                        },
                    ) { RoutineRow(model, routine, seen, movable = others.size > 1) }
                }
            }
        }
        if (!first) begin()
    }
}

@Composable
private fun RoutineRow(model: Model, routine: Routine, seen: Set<String>, movable: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (movable) Icon(Grip, null, Modifier.size(20.dp), tint = EisenColors.MutedForeground)
        // Routines often open with the same lift. A picture the card above does not have tells them apart.
        val lifts = routine.slots.mapNotNull { findExercise(model, it.exerciseId) }
        val lead = lifts.firstOrNull { it.id !in seen } ?: lifts.firstOrNull()
        ExerciseTile(lead?.image, routine.name)
        Column(Modifier.weight(1f)) {
            Text(routine.name, style = MaterialTheme.typography.titleMedium)
            Text(routineFacts(model, routine, sets = false), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
        }
        if (!largeText()) Text(stringResource(R.string.ui_choose), color = EisenColors.Primary, style = MaterialTheme.typography.labelLarge)
    }
}

/** What today's plan asks for. A lift starts here; an activity opens its session, a cardio visit left open its choice. */
@Composable
private fun VisitCard(model: Model, visit: PlannedVisit, dispatch: (Msg) -> Unit) {
    val option = visit.option ?: return
    val start = { dispatch(Msg.Planning.Start(visit.occurrence)) }
    val lift = option.target.lifting(model)?.let(model.state::upcoming)
    if (lift != null) {
        // A one-off session belongs to its date and is changed in the planner, not in the routine it came from.
        val saved = option.target.lift == null
        WorkoutCard(model, lift, "Planned today", option.title, start = start, editLabel = if (saved) stringResource(R.string.ui_edit_routine) else stringResource(R.string.ui_open_week_planner), edit = {
            dispatch(if (saved) Msg.Nav.OpenRoutine(lift.id) else Msg.Nav.ShowTrain(TrainPage.PLAN))
        })
        return
    }
    val open = option.target.cardio?.let { it.chosen == null } == true
    HeroCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Eyebrow(stringResource(R.string.ui_planned_today), color = EisenColors.Primary)
            Text(option.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            Text(option.detail, color = EisenColors.MutedForeground)
            Button(
                onClick = { if (open) dispatch(Msg.Nav.ShowTrain(TrainPage.PLAN)) else start() },
                Modifier.fillMaxWidth().heightIn(min = ButtonHeight), shape = MaterialTheme.shapes.medium,
            ) { Text(if (open) stringResource(R.string.ui_choose_in_week_planner) else stringResource(R.string.shared_open_planned_session)) }
        }
    }
}

@Composable
private fun WorkoutCard(model: Model, routine: Routine, label: String, title: String, edit: () -> Unit, start: (() -> Unit)?, editLabel: String = stringResource(R.string.ui_edit_routine)) {
    var all by rememberSaveable { mutableStateOf(false) }
    val lifts = routine.slots.mapNotNull { slot -> findExercise(model, slot.exerciseId)?.let { slot to it } }
    HeroCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                Eyebrow(label, color = EisenColors.Primary)
                TextButton(onClick = edit) { Text(editLabel) }
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            Text(routineFacts(model, routine), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            if (routine in defaultRoutines()) Text(stringResource(R.string.ui_sample_routine), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            lifts.take(if (all) lifts.size else SHOWN_EXERCISES).forEach { (slot, exercise) ->
                val log = model.state.previewLift(routine, slot, exercise)
                val load = "${log.sets.size} × ${log.goalText()} · ${fmtLoad(exercise.equipment, log.weight, model.settings.unit)}"
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    ExerciseTile(exercise.image, exercise.name)
                    if (largeText()) Column(Modifier.weight(1f)) {
                        Text(exercise.name)
                        Text(load, color = EisenColors.MutedForeground)
                    } else {
                        Text(exercise.name, Modifier.weight(1f))
                        Text(load, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (lifts.size > SHOWN_EXERCISES) {
                TextButton(onClick = { all = !all }) { Text(if (all) stringResource(R.string.ui_show_less) else "+ ${lifts.size - SHOWN_EXERCISES} more") }
            }
            val action = Modifier.fillMaxWidth().heightIn(min = ButtonHeight)
            if (lifts.isEmpty()) {
                Text(stringResource(R.string.shared_no_exercises_yet), color = EisenColors.MutedForeground)
                Button(onClick = edit, action, shape = MaterialTheme.shapes.medium) { LeadingIcon(Icons.AddExercise); Text(stringResource(R.string.shared_add_exercise)) }
            } else if (start != null) {
                Button(onClick = start, action, shape = MaterialTheme.shapes.medium) {
                    LeadingIcon(Icons.Play)
                    Text(stringResource(R.string.shared_start_workout), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun Week(model: Model, plan: () -> Unit) {
    val days = remember(model.state, model.now, model.zone) { trainWeek(model) }
    val goal = weekProgress(model).first()
    Column {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text("${goal.done} of ${counted(goal.target, "workout")} this week", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = plan) { Text(stringResource(R.string.ui_plan_week)) }
        }
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClickLabel = "Plan week", onClick = plan)
                .semantics(mergeDescendants = true) { contentDescription = describeWeek(days) },
        ) { days.forEach { Day(it, Modifier.weight(1f)) } }
    }
}

/** A filled check for a trained day, a ring for a planned one. Today stands on a plate of its own. */
@Composable
private fun Day(day: TrainDay, modifier: Modifier) {
    val large = largeText()
    Column(
        modifier.clip(MaterialTheme.shapes.medium).background(if (day.today) EisenColors.Muted else EisenColors.Background)
            .padding(vertical = 6.dp).clearAndSetSemantics {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            if (large) day.name.take(1) else day.name,
            color = if (day.today) EisenColors.Foreground else EisenColors.MutedForeground,
            fontSize = 12.sp,
            fontWeight = if (day.today) FontWeight.Bold else FontWeight.Normal,
        )
        val dot = Modifier.size(if (large) 38.dp else 30.dp).clip(CircleShape)
        Box(
            when {
                day.trained -> dot.background(EisenColors.Primary)
                day.planned -> dot.border(2.dp, EisenColors.Primary, CircleShape)
                else -> dot
            },
            contentAlignment = Alignment.Center,
        ) {
            if (day.trained) Icon(Icons.Check, null, Modifier.size(18.dp), tint = EisenColors.OnPrimary)
            else Text("${day.date}", fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
