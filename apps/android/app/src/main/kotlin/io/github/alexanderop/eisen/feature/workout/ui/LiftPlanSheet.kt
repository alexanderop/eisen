package io.github.alexanderop.eisen.feature.workout.ui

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
    WorkoutSheet("Progression", close) {
        Text("${exercise.name} · ${routine.name}", fontWeight = FontWeight.Bold)
        Text("These rules apply only here, starting next workout. Your saved sets stay the same.", color = EisenColors.MutedForeground)
        ChoiceGroup(LiftMode.entries.filter { !exercise.timed || it != LiftMode.RANGE }, rules.mode,
            { when (it) {
                LiftMode.LINEAR -> "Strength"
                LiftMode.RANGE -> "Rep range"
                LiftMode.MANUAL -> "Manual"
            } }, { update(rules.copy(mode = it)) })
        when (rules.mode) {
            LiftMode.LINEAR -> Text("Meet every target at the working weight to increase it. Open sets alone never count as a miss.")
            LiftMode.MANUAL -> Text("Keep the working weight until you change it. No increases or resets.")
            LiftMode.RANGE -> {
                Text("Aim for ${rules.low}–${rules.high} per set. Reach ${rules.high} on every set to add weight, then start at ${rules.low} again.")
                Text("Minimum reps")
                IntStepper(rules.low, { update(rules.copy(low = it)) }, "minimum reps", min = 1, max = rules.high - 1)
                Text("Upper target")
                IntStepper(rules.high, { update(rules.copy(high = it)) }, "upper target", min = rules.low + 1, max = MAX_REPS)
            }
        }
        if (rules.mode != LiftMode.MANUAL) {
            val step = if (isPlateLoaded(exercise.equipment)) stepFor(exercise.equipment, unit) else incrementStep(unit)
            Text("Weight increase (${unit.label})", fontWeight = FontWeight.Bold)
            Stepper(draft.increment, { draft = draft.copy(increment = it) }, step, "weight increase", min = step, max = MAX_INCREMENT)
            Text("Steps over 10% always need your approval. Plate loads are rounded to available pairs.", color = EisenColors.MutedForeground)
            TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) "Hide advanced rules" else "Advanced rules") }
            if (advanced) {
                Text("Successful sessions before increasing")
                ChoiceGroup(listOf(1, 2, 3), rules.successes, { it.toString() }, { update(rules.copy(successes = it)) })
                Text("Normal increases")
                ChoiceGroup(listOf(false, true), rules.confirm, { if (it) "Ask me" else "Automatic" }, { update(rules.copy(confirm = it)) })
                if (!exercise.timed && rules.mode == LiftMode.LINEAR && !rules.confirm && model.settings.trackRir) {
                    Text("Offer a bigger step with 3+ reps left on the final set")
                    ChoiceGroup(listOf(true, false), rules.extra, { if (it) "Offer" else "Off" }, { update(rules.copy(extra = it)) })
                }
                Text("Offer a reset after consecutive misses")
                ChoiceGroup(listOf(0, 3, 4, 5), rules.resetAfter, { if (it == 0) "Off" else it.toString() }, { update(rules.copy(resetAfter = it)) })
                Text("Reduction for resets and lighter sessions")
                ChoiceGroup(listOf(5, 10, 15), rules.reduction, { "$it%" }, { update(rules.copy(reduction = it)) })
            }
        }
        Text("Next session only", fontWeight = FontWeight.Bold)
        ChoiceGroup(listOf(false, true), draft.lightNext, { if (it) "Lighter" else "Normal" }, { draft = draft.copy(lightNext = it) })
        if (draft.lightNext) Text("Do ${counted((slot.sets + 1) / 2, "set")} at ${fmt(deloadWeight(draft.weight, exercise.equipment, unit, model.settings.bar, rules.reduction), unit)}. Your usual weight and progress resume afterwards.")
        PrimaryButton("Save rules") {
            close()
            dispatch(Msg.Settings.LiftPlan(routine.id, slot.exerciseId, draft))
        }
        SecondaryButton("Cancel", onClick = close)
    }
}
