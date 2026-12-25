package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

@Composable
internal fun ExerciseList(
    workout: Workout, current: Int, model: Model, select: (String) -> Unit, close: () -> Unit,
    overview: () -> Unit, warmup: () -> Unit, add: () -> Unit, addSet: () -> Unit,
    defer: (() -> Unit)?, replace: () -> Unit, move: (Int, Int) -> Unit,
) {
    WorkoutSheet(workout.name, close) {
        Text("Exercise ${current + 1} of ${workout.exercises.size}", fontWeight = FontWeight.Bold)
        if (model.rest?.let { it.endsAt > model.now } == true) Text(stringResource(R.string.ui_switching_exercises_ends_this_rest), color = EisenColors.MutedForeground)
        val open = workout.exercises.filterNot { isDone(it) }
        var arranging by rememberSaveable { mutableStateOf(false) }
        if (open.size > 1) {
            SecondaryButton(if (arranging) "Done reordering" else "Reorder exercises") { arranging = !arranging }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            workout.exercises.forEachIndexed { index, log ->
                val active = current == index
                val position = open.indexOfFirst { it.id == log.id }
                Surface(
                    onClick = { select(log.id) },
                    modifier = Modifier.fillMaxWidth().semantics { selected = active },
                    shape = MaterialTheme.shapes.medium,
                    color = if (active) EisenColors.Muted else EisenColors.Card,
                    contentColor = EisenColors.Foreground,
                    border = if (active) BorderStroke(1.dp, EisenColors.Foreground) else null,
                ) {
                    Row(
                        Modifier.heightIn(min = 60.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${index + 1}", fontWeight = FontWeight.Bold)
                        if (!largeText()) ExerciseTile(findExercise(model, log.id)?.image, log.name, size = 38.dp)
                        Column(Modifier.weight(1f)) {
                            Text(log.name, fontWeight = FontWeight.Bold)
                            Text("${fmtLoad(log.equipment, log.weight, workout.unit)} · ${log.goalText()}",
                                color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                        }
                        Text("${log.sets.count { it != null }} / ${log.sets.size}", style = MaterialTheme.typography.bodyMedium)
                        Icon(if (null in log.sets) Icons.ChevronRight else Icons.Check, null, Modifier.size(18.dp))
                    }
                }
                if (arranging && position >= 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        TextButton(enabled = position > 0, onClick = { move(position, position - 1) },
                            modifier = Modifier.semantics { contentDescription = "Move ${log.name} up" }) { Text(stringResource(R.string.shared_move_up)) }
                        TextButton(enabled = position < open.lastIndex, onClick = { move(position, position + 1) },
                            modifier = Modifier.semantics { contentDescription = "Move ${log.name} down" }) { Text(stringResource(R.string.shared_move_down)) }
                    }
                }
            }
        }
        if (defer != null) SecondaryButton(stringResource(R.string.shared_do_later), onClick = defer)
        if (!isStarted(workout.exercises[current])) {
            SecondaryButton("Replace ${workout.exercises[current].name}", onClick = replace)
        }
        SecondaryButton(stringResource(R.string.shared_add_exercise), onClick = add)
        if (workout.exercises[current].sets.size < MAX_SETS) {
            SecondaryButton(stringResource(R.string.shared_add_set), onClick = addSet)
        }
        Text(stringResource(R.string.ui_changes_here_apply_to_this_workout_only), color = EisenColors.MutedForeground)
        SecondaryButton(stringResource(R.string.ui_workout_overview), onClick = overview)
        SecondaryButton(stringResource(R.string.shared_warmup), onClick = warmup)
    }
}

private fun setCount(workout: Workout): String {
    val total = workout.exercises.sumOf { it.sets.size }
    val logged = workout.exercises.sumOf { log -> log.sets.count { it != null } }
    return "$logged of ${counted(total, "set")} logged"
}

@Composable
internal fun WorkoutReview(workout: Workout, close: () -> Unit, finish: () -> Unit) {
    WorkoutSheet("Finish workout?", close) {
        Text(setCount(workout), color = EisenColors.MutedForeground)
        for (log in workout.exercises) {
            Column {
                Text(log.name, fontWeight = FontWeight.Bold)
                Text(if (log.sets.all { it == null }) stringResource(R.string.ui_skipped) else log.sets.mapIndexedNotNull { i, reps ->
                    reps?.let { "${fmtLoad(log.equipment, log.weightAt(i), workout.unit)} × ${setText(it, log.timed)}" }
                }.joinToString(" · "), color = EisenColors.MutedForeground)
            }
        }
        val nothing = workout.exercises.all { log -> log.sets.all { it == null } }
        if (nothing) Text(stringResource(R.string.ui_nothing_logged_this_workout_will_not_be_saved))
        else if (!isComplete(workout)) Text(stringResource(R.string.ui_unstarted_exercises_are_skipped_started_exercises_keep_their_weig))
        PrimaryButton(if (nothing) stringResource(R.string.shared_discard_workout) else stringResource(R.string.shared_finish_workout), onClick = finish)
        SecondaryButton(stringResource(R.string.shared_keep_training), onClick = close)
    }
}

@Composable
internal fun FocusEditor(
    log: ExerciseLog, index: Int, set: Int?, model: Model, lastRir: Int?,
    send: (WorkoutEvent) -> Unit, clear: () -> Unit, close: () -> Unit,
) {
    val unit = model.settings.unit
    val current = set?.let { log.sets.getOrNull(it) }
    val original = set?.let { log.weightAt(it) } ?: log.weight
    val initialRir = when {
        set == null || !model.settings.trackRir -> null
        current == null -> prefilledRir(log, set, lastRir)
        else -> rirOf(log, set)
    }
    var kg by rememberSaveable { mutableDoubleStateOf(original) }
    var reps by rememberSaveable { mutableIntStateOf(current ?: log.repFloor ?: log.targetReps ?:
        set?.let { lastReps(model.state.history, log.id, it) } ?: FIRST_MAX_REPS) }
    var rating by rememberSaveable { mutableStateOf(initialRir) }
    val title = when {
        set == null -> "Working weight"
        current == null -> "Log set ${set + 1}"
        else -> "Edit set ${set + 1}"
    }
    WorkoutSheet(title, close) {
        val first = current == null && log.sets.all { it == null }
        val hint = when {
            first && log.equipment != Equipment.BODYWEIGHT && lastTime(model.state.history, log.id) == null ->
                "Check your weight. Tap the number to enter what you lifted."
            set == null || first -> "Changes apply to remaining sets."
            else -> "Only this set changes."
        }
        Text("${log.name} · $hint", color = EisenColors.MutedForeground)
        if (set != null && !log.timed) {
            Text(stringResource(R.string.ui_reps_completed), fontWeight = FontWeight.Bold)
            IntStepper(reps, { reps = it }, "reps", max = maxOf(MAX_LOGGED_REPS, current ?: 0), large = true)
        }
        val added = log.equipment == Equipment.BODYWEIGHT
        Text((if (added) stringResource(R.string.shared_added_weight) else stringResource(R.string.shared_weight)) + " (${unit.label})", fontWeight = FontWeight.Bold)
        val step = stepFor(log.equipment, unit)
        Stepper(kg, { kg = it }, step, "weight", min = if (added) 0.0 else step, max = MAX_WEIGHT,
            snap = typedWeightSnap(log.equipment, unit), large = true)
        if (isPlateLoaded(log.equipment)) {
            PlateBreakdown(log, model, original, kg)
        }
        if (set != null && !log.timed && log.targetReps != null && model.settings.trackRir) {
            Text(stringResource(R.string.ui_reps_in_reserve_optional), fontWeight = FontWeight.Bold)
            EffortChoices(rating) { rating = it }
        }
        PrimaryButton(if (set == null) stringResource(R.string.shared_update_weight) else if (current == null) stringResource(R.string.shared_log_set) else stringResource(R.string.shared_save_changes)) {
            if (set == null) {
                send(WorkoutEvent.SetWeight(index, kg, keepLogged = true))
            } else {
                if (first && kg != original) send(WorkoutEvent.SetWeight(index, kg, keepLogged = true))
                if (!log.timed && reps != current) send(WorkoutEvent.LogReps(index, set, reps))
                if (!first && kg != original) send(WorkoutEvent.SetWeight(index, kg, set))
                if (rating != initialRir) send(WorkoutEvent.RateSet(index, set, rating))
            }
            close()
        }
        if (set != null && current != null) {
            SecondaryButton(stringResource(R.string.shared_cancel), onClick = close)
            SecondaryButton(stringResource(R.string.shared_clear_set), contentColor = EisenColors.Destructive) {
                clear()
                close()
            }
        }
    }
}

private val effortFaces = listOf(
    "M7 9l3 2-3 1m10-3-3 2 3 1 M8 17q4-5 8 0",
    "M7 9l3 1m4 0 3-1 M9 16q3-2 6 0",
    "M8 9v1m8-1v1 M9 15h6",
    "M8 9v1m8-1v1 M8 15q4 4 8 0",
    "M7 10q1.5-3 3 0m4 0q1.5-3 3 0 M7 14q5 7 10 0",
).mapIndexed { index, face -> pathIcon("Effort$index", "M12 1.5a10.5 10.5 0 1 1 0 21a10.5 10.5 0 1 1 0-21Z", face) }

@Composable
internal fun EffortPrompt(set: Int, rating: Int?, onRate: (Int?) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val answer = when (rating) {
            null -> "Optional"
            0 -> "None left"
            MAX_RIR -> "$MAX_RIR+ reps left"
            else -> "${counted(rating, "rep")} left"
        }
        Text("Set ${set + 1} · Reps in reserve · $answer", color = EisenColors.MutedForeground,
            style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.ui_how_many_reps_did_you_have_left), fontWeight = FontWeight.Bold)
        EffortChoices(rating, onRate)
    }
}

@Composable
internal fun EffortChoices(rating: Int?, onRate: (Int?) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (value in 0..MAX_RIR) {
            val chosen = value == rating
            Surface(
                Modifier.weight(1f).selectable(chosen, role = Role.RadioButton) { onRate(if (chosen) null else value) }
                    .semantics { contentDescription = rirDescription(value) },
                shape = MaterialTheme.shapes.medium,
                border = if (chosen) null else BorderStroke(1.dp, EisenColors.MutedForeground.copy(alpha = .35f)),
                color = if (chosen) EisenColors.Foreground else EisenColors.Muted,
                contentColor = if (chosen) EisenColors.Background else EisenColors.Foreground,
            ) {
                Column(Modifier.padding(vertical = 6.dp).heightIn(min = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(effortFaces[value], null, Modifier.size(24.dp))
                    Text(rirText(value), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
