package io.github.alexanderop.eisen.feature.workout.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

internal class SetDraft(reps: Int, weight: Double, remaining: Boolean) {
    var reps by mutableIntStateOf(reps)
    var weight by mutableDoubleStateOf(weight)
    var remaining by mutableStateOf(remaining)

    companion object {
        val Saver = listSaver<SetDraft, Any>(
            save = { listOf(it.reps, it.weight, it.remaining) },
            restore = { SetDraft(it[0] as Int, it[1] as Double, it[2] as Boolean) },
        )
    }
}

@Composable
internal fun SetInputs(log: ExerciseLog, next: Int, draft: SetDraft, model: Model, compact: Boolean) {
    val unit = model.settings.unit
    val step = stepFor(log.equipment, unit)
    val added = log.equipment == Equipment.BODYWEIGHT
    val target = log.targetReps?.let { if (log.repFloor == null) counted(it, "rep") else "${log.repFloor}–${counted(it, "rep")}" } ?: "max reps"
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Eyebrow("Set ${next + 1} of ${log.sets.size}", color = EisenColors.Primary)
        Text("Target · ${fmtLoad(log.equipment, log.weight, unit)} × $target",
            color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
    }
    InputRow("Reps") {
        IntStepper(draft.reps, { draft.reps = it }, "reps", max = MAX_LOGGED_REPS)
    }
    Spacer(Modifier.height(4.dp))
    InputRow((if (added) "Added" else "Weight") + " (${unit.label})") {
        Stepper(draft.weight, { draft.weight = it }, step, "weight", min = if (added) 0.0 else step,
            max = MAX_WEIGHT, snap = typedWeightSnap(log.equipment, unit))
    }
    if (isPlateLoaded(log.equipment)) {
        if (!compact && log.equipment == Equipment.BARBELL && draft.weight >= model.settings.bar) {
            BarbellPlates(loadFor(draft.weight, log.equipment, model.settings).plates, unit, Modifier.height(48.dp))
        }
        Text(platesText(draft.weight, log.equipment, model.settings), style = MaterialTheme.typography.bodySmall)
        plateChange(log.weight, draft.weight, log.equipment, model.settings)?.let { Hint(it) }
    }
    if (log.sets.count { it == null } > 1) {
        val load = if (draft.remaining) draft.weight else log.weight
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(draft.remaining, role = Role.Checkbox, onValueChange = { draft.remaining = it }),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Checkbox(draft.remaining, onCheckedChange = null)
            Column(Modifier.padding(start = 10.dp)) {
                Text("Use weight for remaining sets", style = MaterialTheme.typography.bodyMedium)
                Text("Next set · ${fmtLoad(log.equipment, load, unit)} × $target",
                    style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
            }
        }
    }
}

@Composable
private fun InputRow(label: String, input: @Composable () -> Unit) {
    if (largeText()) {
        Text(label)
        input()
    } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        input()
    }
}
