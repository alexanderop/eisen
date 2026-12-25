package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

@Composable
internal fun LiftPlanSheet(
    routine: Routine, slot: Slot, model: Model, dispatch: (Msg) -> Unit, close: () -> Unit,
) {
    val exercise = findExercise(model, slot.exerciseId) ?: return
    val current = slot.plan ?: progressOf(model, slot.exerciseId)
    var draft by remember(current) { mutableStateOf(current) }
    var advanced by remember { mutableStateOf(false) }
    val unit = model.settings.unit
    val rules = draft.rules
    fun update(next: LiftRules) { draft = draft.copy(rules = next) }
    WorkoutSheet(stringResource(R.string.shared_progression), close) {
        Text("${exercise.name} · ${routine.name}", fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.ui_these_rules_apply_only_here_starting_next_workout_your_saved_sets), color = EisenColors.MutedForeground)
        ChoiceGroup(LiftMode.entries.filter { !exercise.timed || it != LiftMode.RANGE }, rules.mode,
            { when (it) {
                LiftMode.LINEAR -> "Strength"
                LiftMode.RANGE -> "Rep range"
                LiftMode.MANUAL -> "Manual"
            } }, { update(rules.copy(mode = it)) })
        when (rules.mode) {
            LiftMode.LINEAR -> Text(stringResource(R.string.ui_meet_every_target_at_the_working_weight_to_increase_it_open_sets))
            LiftMode.MANUAL -> Text(stringResource(R.string.ui_keep_the_working_weight_until_you_change_it_no_increases_or_reset))
            LiftMode.RANGE -> {
                Text("Aim for ${rules.low}–${rules.high} per set. Reach ${rules.high} on every set to add weight, then start at ${rules.low} again.")
                Text(stringResource(R.string.ui_minimum_reps))
                IntStepper(rules.low, { update(rules.copy(low = it)) }, "minimum reps", min = 1, max = rules.high - 1)
                Text(stringResource(R.string.ui_upper_target))
                IntStepper(rules.high, { update(rules.copy(high = it)) }, "upper target", min = rules.low + 1, max = MAX_REPS)
            }
        }
        if (rules.mode != LiftMode.MANUAL) {
            val step = if (isPlateLoaded(exercise.equipment)) stepFor(exercise.equipment, unit) else incrementStep(unit)
            Text("Weight increase (${unit.label})", fontWeight = FontWeight.Bold)
            Stepper(draft.increment, { draft = draft.copy(increment = it) }, step, "weight increase", min = step, max = MAX_INCREMENT)
            Text(stringResource(R.string.ui_steps_over_10_always_need_your_approval_plate_loads_are_rounded_t), color = EisenColors.MutedForeground)
            TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) stringResource(R.string.ui_hide_advanced_rules) else stringResource(R.string.ui_advanced_rules)) }
            if (advanced) {
                Text(stringResource(R.string.ui_successful_sessions_before_increasing))
                ChoiceGroup(listOf(1, 2, 3), rules.successes, { it.toString() }, { update(rules.copy(successes = it)) })
                Text(stringResource(R.string.ui_normal_increases))
                ChoiceGroup(listOf(false, true), rules.confirm, { if (it) "Ask me" else "Automatic" }, { update(rules.copy(confirm = it)) })
                if (!exercise.timed && rules.mode == LiftMode.LINEAR && !rules.confirm && model.settings.trackRir) {
                    Text(stringResource(R.string.ui_offer_a_bigger_step_with_3_reps_left_on_the_final_set))
                    ChoiceGroup(listOf(true, false), rules.extra, { if (it) "Offer" else "Off" }, { update(rules.copy(extra = it)) })
                }
                Text(stringResource(R.string.ui_offer_a_reset_after_consecutive_misses))
                ChoiceGroup(listOf(0, 3, 4, 5), rules.resetAfter, { if (it == 0) "Off" else it.toString() }, { update(rules.copy(resetAfter = it)) })
                Text(stringResource(R.string.ui_reduction_for_resets_and_lighter_sessions))
                ChoiceGroup(listOf(5, 10, 15), rules.reduction, { "$it%" }, { update(rules.copy(reduction = it)) })
            }
        }
        Text(stringResource(R.string.ui_next_session_only), fontWeight = FontWeight.Bold)
        ChoiceGroup(listOf(false, true), draft.lightNext, { if (it) "Lighter" else "Normal" }, { draft = draft.copy(lightNext = it) })
        if (draft.lightNext) Text("Do ${counted((slot.sets + 1) / 2, "set")} at ${fmt(deloadWeight(draft.weight, exercise.equipment, unit, model.settings.bar, rules.reduction), unit)}. Your usual weight and progress resume afterwards.")
        PrimaryButton(stringResource(R.string.ui_save_rules)) {
            close()
            dispatch(Msg.Settings.LiftPlan(routine.id, slot.exerciseId, draft))
        }
        SecondaryButton(stringResource(R.string.shared_cancel), onClick = close)
    }
}
