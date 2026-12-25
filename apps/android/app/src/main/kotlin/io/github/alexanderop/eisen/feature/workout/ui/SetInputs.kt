package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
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
internal fun SetInputs(log: ExerciseLog, draft: SetDraft, model: Model, plates: () -> Unit) {
    val unit = model.settings.unit
    val step = stepFor(log.equipment, unit)
    val added = log.equipment == Equipment.BODYWEIGHT
    val target = log.targetReps?.let { if (log.repFloor == null) counted(it, "rep") else "${log.repFloor}–${counted(it, "rep")}" } ?: "max reps"
    val wide = !largeText()
    val weightLabel = (if (added) "Added" else stringResource(R.string.shared_weight)) + " (${unit.label})"
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(weightLabel, Modifier.weight(1f))
        if (isPlateLoaded(log.equipment)) {
            TextButton(onClick = plates, colors = ButtonDefaults.textButtonColors(contentColor = EisenColors.Foreground)) {
                LeadingIcon(Icons.Workouts)
                Text(stringResource(R.string.ui_plates))
            }
        }
    }
    Stepper(draft.weight, { draft.weight = it }, step, "weight", min = if (added) 0.0 else step,
        max = MAX_WEIGHT, snap = typedWeightSnap(log.equipment, unit), large = wide)
    Text(stringResource(R.string.shared_reps), Modifier.fillMaxWidth().padding(vertical = 8.dp))
    IntStepper(draft.reps, { draft.reps = it }, "reps", max = MAX_LOGGED_REPS, large = wide)
    if (draft.weight != log.weight && log.sets.count { it == null } > 1) {
        val load = if (draft.remaining) draft.weight else log.weight
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(draft.remaining, role = Role.Checkbox, onValueChange = { draft.remaining = it }),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Checkbox(draft.remaining, onCheckedChange = null, colors = CheckboxDefaults.colors(
                checkedColor = EisenColors.Foreground, checkmarkColor = EisenColors.Background))
            Column(Modifier.padding(start = 10.dp)) {
                Text(stringResource(R.string.ui_use_weight_for_remaining_sets), style = MaterialTheme.typography.bodyMedium)
                Text("Next set · ${fmtLoad(log.equipment, load, unit)} × $target",
                    style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
            }
        }
    }
}

@Composable
internal fun PlateGuide(log: ExerciseLog, draft: SetDraft, model: Model, close: () -> Unit) {
    val settings = model.settings
    val unit = settings.unit
    val step = stepFor(log.equipment, unit)
    var weight by rememberSaveable { mutableDoubleStateOf(draft.weight) }
    val last = log.sets.indexOfLast { it != null }
    val baseline = if (last < 0) log.weight else log.weightAt(last)
    WorkoutSheet("Check plates", close) {
        Text(if (log.equipment == Equipment.BARBELL) "${log.name} · ${fmt(settings.bar, unit)} bar" else log.name)
        Text(if (log.equipment == Equipment.BARBELL) "Total weight (${unit.label})" else "Plates only (${unit.label})")
        Stepper(weight, { weight = it }, step, "weight", min = step, max = MAX_WEIGHT,
            snap = typedWeightSnap(log.equipment, unit), large = true)
        PlateBreakdown(log, model, baseline, weight)
        PrimaryButton(if (weight == draft.weight) stringResource(R.string.shared_done) else "Use ${fmt(weight, unit)}") {
            draft.weight = weight
            close()
        }
        SecondaryButton(stringResource(R.string.shared_cancel), onClick = close)
    }
}

@Composable
internal fun PlateBreakdown(log: ExerciseLog, model: Model, original: Double, weight: Double) {
    val settings = model.settings
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        if (weight >= emptyWeightFor(log.equipment, settings)) {
            BarbellPlates(loadFor(weight, log.equipment, settings).plates, settings.unit)
        }
        Text(platesText(weight, log.equipment, settings), fontWeight = FontWeight.Bold)
        plateChange(original, weight, log.equipment, settings)?.let { Hint(it) }
    }
}
