package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

private fun explanation(change: Change, log: ExerciseLog, plan: ExerciseProgress, unit: WeightUnit): String {
    val reps = if (log.timed) "time" else "reps"
    return when (change.reason) {
        PlanReason.OPEN -> "Open sets don’t count as a miss. Your previous progress stays."
        PlanReason.LIGHTER -> "One set was lighter. Repeat the working weight across all sets."
        PlanReason.MISSED -> "Below the target on a logged set. Try the same weight again."
        PlanReason.RESET -> "${counted(plan.fails, "miss", "misses")} in a row. A lighter weight keeps the same sets and restarts the count."
        PlanReason.MANUAL -> "Manual mode keeps the weight you selected."
        PlanReason.RANGE -> "Stay here until you reach ${log.targetReps} on every set."
        PlanReason.BUILD -> "Target met in ${plan.wins} of ${plan.rules.successes} sessions before increasing."
        PlanReason.UP -> if (log.repFloor != null) "Top of the range reached. Start again at ${counted(log.repFloor, "rep")}."
            else "All ${counted(log.sets.size, "set")} met the $reps target at ${fmt(change.from, unit)} or more."
        PlanReason.EXTRA -> "You marked 3+ reps left on the last set. The bigger step is optional."
        PlanReason.ASK -> "All targets met. This increase needs your approval."
        PlanReason.LIMIT -> "No higher load fits this step. Check your weight increase."
        PlanReason.RECOVERY -> "Lighter session complete. Your usual plan resumes."
        PlanReason.COMEBACK -> "Return session logged. Build back gradually from today’s load."
        PlanReason.EDITED -> "Your choice applies to the next workout. Today’s sets stay saved."
    }
}

@Composable
internal fun NextLoads(model: Model, dispatch: (Msg) -> Unit) {
    val workout = model.finish?.recap?.workout ?: return
    val changes = model.lastChanges?.takeIf { it.isNotEmpty() } ?: return
    val routine = model.state.routines.find { it.id == workout.routineId }
    val unit = workout.unit
    var editing by rememberSaveable(workout.id) { mutableStateOf<String?>(null) }
    var rules by rememberSaveable(workout.id) { mutableStateOf<String?>(null) }
    Text(stringResource(R.string.ui_next_weights), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleLarge)
    if (model.state.history.none { it.id != workout.id && it.routineId == workout.routineId }) {
        Text(stringResource(R.string.ui_eisen_plans_small_increases_when_you_meet_every_target_larger_jum),
            color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
    }
    for (change in changes.sortedBy { it.offer == null }) {
        val log = workout.exercises.firstOrNull { it.id == change.id } ?: continue
        val slot = routine?.slots?.find { it.exerciseId == change.id && it.reps != null }
        val plan = model.state.planFor(workout.routineId, change.id)
        fun select(value: Double?) = dispatch(Msg.Settings.NextLoad(workout.id, change.id, value))
        var why by rememberSaveable(change.id) { mutableStateOf(false) }
        EisenCard(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(log.name, fontWeight = FontWeight.Bold)
                Text("Next · ${fmt(change.to, unit)}", color = EisenColors.Primary, style = MaterialTheme.typography.titleLarge)
                Text(explanation(change, log, plan, unit), style = MaterialTheme.typography.bodyMedium)
                if (change.offer != null) {
                    PrimaryButton("Use ${fmt(change.offer, unit)} instead") { select(change.offer) }
                    SecondaryButton("Keep ${fmt(change.to, unit)}") { select(change.to) }
                }
                if (change.undo != null) SecondaryButton("Undo · ${fmt(change.undo.weight, unit)}") { select(null) }
                if (why) {
                    HorizontalDivider(color = EisenColors.Border)
                    Text(stringResource(R.string.ui_today_sets, log.sets.mapIndexed { i, reps ->
                        reps?.let { "${setText(it, log.timed)} × ${fmt(log.weightAt(i), unit)}" } ?: "–"
                    }.joinToString("  /  ")), style = MaterialTheme.typography.bodySmall)
                    Text("Target · ${log.sets.size} × ${log.goalText()} at ${fmt(log.weight, unit)}", color = EisenColors.MutedForeground)
                    if (isPlateLoaded(log.equipment)) {
                        BarbellPlates(loadFor(change.to, log.equipment, model.settings).plates, unit, Modifier.height(60.dp))
                        Text(platesText(change.to, log.equipment, model.settings))
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { why = !why }) { Text(if (why) stringResource(R.string.ui_hide_details) else stringResource(R.string.ui_why_this_weight)) }
                    TextButton(onClick = { editing = log.id }) { Text(stringResource(R.string.ui_adjust_once)) }
                    if (slot != null) TextButton(onClick = { rules = log.id }) { Text(stringResource(R.string.shared_progression)) }
                }
            }
        }
        if (rules == log.id && routine != null && slot != null) {
            LiftPlanSheet(routine, slot, model, dispatch) { rules = null }
        }
        if (editing == log.id) {
            var weight by rememberSaveable(change.id) { mutableDoubleStateOf(change.to) }
            val step = stepFor(log.equipment, unit)
            WorkoutSheet("Adjust next weight", { editing = null }) {
                Text("${log.name} · ${unit.label}", fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.ui_your_rules_and_today_s_sets_stay_the_same))
                Stepper(weight, { weight = it }, step, "next weight", min = maxOf(step, emptyWeightFor(log.equipment, model.settings)),
                    max = MAX_WEIGHT, large = true)
                if (isPlateLoaded(log.equipment)) Text(platesText(weight, log.equipment, model.settings))
                PrimaryButton("Use ${fmt(weight, unit)}") { editing = null; select(weight) }
                SecondaryButton(stringResource(R.string.shared_cancel)) { editing = null }
            }
        }
    }
}
