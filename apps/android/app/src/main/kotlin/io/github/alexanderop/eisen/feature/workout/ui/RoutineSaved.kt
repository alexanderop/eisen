package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*
import java.time.LocalDate

@Composable
internal fun RoutineSaved(model: Model, routine: Routine, dispatch: (Msg) -> Unit, dismiss: () -> Unit) {
    var scheduling by rememberSaveable { mutableStateOf(false) }
    var scheduled by rememberSaveable { mutableStateOf<Long?>(null) }
    val action = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    val back: () -> Unit = { if (scheduling) scheduling = false else dismiss() }
    BackHandler(onBack = back)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenInset),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DetailHeader(if (scheduling) "Schedule workout" else "Routine saved", back)
        Text(routine.name, style = MaterialTheme.typography.titleLarge)
        if (scheduling) {
            ScheduleRoutine(model, routine, dispatch, cancel = { scheduling = false }) {
                scheduled = it
                scheduling = false
            }
            return@Column
        }
        Text("${counted(routine.slots.size, "exercise")} · ${counted(routine.slots.sumOf { it.sets }, "set")} · Saved in Train")
        routine.slots.forEach { slot ->
            val exercise = findExercise(model, slot.exerciseId) ?: return@forEach
            val log = model.state.previewLift(routine, slot, exercise)
            Text("${exercise.name} · ${log.sets.size} × ${log.goalText()} · ${fmtLoad(exercise.equipment, log.weight, model.settings.unit)}")
        }
        if (!workoutRunning(model) && model.state.liveTraining == null) {
            Button(onClick = {
                dismiss()
                dispatch(Msg.App.LaunchWorkout(routine.id, restored = false, fromHistory = false))
            }, modifier = action) { LeadingIcon(Icons.Play); Text(stringResource(R.string.shared_start_workout)) }
            val next = nextRoutine(model)
            Text("Next in rotation · ${next.name}", color = EisenColors.MutedForeground)
            if (next.id != routine.id) {
                FilledTonalButton(onClick = { dispatch(Msg.Routines.Select(routine.id)) }, modifier = action) {
                    Text(stringResource(R.string.ui_make_this_my_next_workout))
                }
            }
        }
        val day = scheduled
        if (day == null) {
            OutlinedButton(onClick = { scheduling = true }, modifier = action) { Text(stringResource(R.string.ui_schedule_for_another_day)) }
        } else {
            Text("Scheduled · ${planDayLabel(day)}", color = EisenColors.Primary)
        }
        TextButton(onClick = dismiss, modifier = action) { Text(stringResource(R.string.shared_view_routines)) }
    }
}

@Composable
private fun ScheduleRoutine(
    model: Model, routine: Routine, dispatch: (Msg) -> Unit, cancel: () -> Unit, saved: (Long) -> Unit,
) {
    val tomorrow = LocalDate.ofEpochDay(planningToday(model) + 1)
    var date by rememberSaveable { mutableStateOf(tomorrow.toString()) }
    var minute by rememberSaveable { mutableStateOf<Int?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var timing by rememberSaveable { mutableStateOf(false) }
    val day = LocalDate.parse(date).toEpochDay()
    val destination = plannedWeek(model, day).first()
    val target = PlanTarget(routine.id, strength = true)
    val duplicate = destination.visits.any { it.occurrence.entry.target == target }
    Text(if (date == tomorrow.toString()) "Tomorrow · ${destination.label}" else destination.label)
    OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.shared_pick_date)) }
    if (picking) DayPickerDialog(date, tomorrow.toString(), tomorrow.plusYears(10).toString(), { date = it }, { picking = false })
    TextButton(onClick = { timing = true }) { Text(minute?.let { clockLabel(it) } ?: stringResource(R.string.shared_set_a_time)) }
    if (timing) VisitTimeDialog(minute, { timing = false }) { minute = it; timing = false }
    when {
        duplicate -> Text(stringResource(R.string.ui_already_planned_for_this_day))
        destination.rest -> Text(stringResource(R.string.ui_this_will_replace_your_rest_day), color = EisenColors.Warn)
        destination.visits.isNotEmpty() -> Text(stringResource(R.string.ui_this_will_add_another_workout_to_this_day))
    }
    Button(onClick = {
        dispatch(Msg.Planning.Schedule(day, target, everyWeeks = 0, minute = minute))
        saved(day)
    }, enabled = !duplicate && day > planningToday(model), modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.shared_add_to_plan)) }
    TextButton(onClick = cancel, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.shared_cancel)) }
}
