package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.convert
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.feature.workout.*
import kotlin.math.roundToInt

/** Exercise and load stay in the form so another identical set takes one tap. */
@Composable
fun StrengthSets(sets: List<StrengthSet>, unit: WeightUnit, targets: List<String> = emptyList(), onChange: (List<StrengthSet>) -> Unit) {
    var exercise by rememberSaveable { mutableStateOf("") }
    var reps by rememberSaveable { mutableStateOf("") }
    var weight by rememberSaveable(unit) { mutableStateOf("") }
    val load = weight.ifBlank { "0" }.replace(',', '.').toDoubleOrNull()
    val grams = load?.let { convert(it, unit, WeightUnit.KG) }?.takeIf { it in 0.0..2000.0 }?.let { (it * 1000).roundToInt() }
    val entry = StrengthSet(exercise.trim(), reps.toIntOrNull() ?: 0, grams ?: -1)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        targets.forEach { target ->
            val name = target.substringBefore(" · ").take(MAX_ACTIVITY_NAME)
            FilterChip(selected = exercise == name, onClick = {
                exercise = name
                reps = target.substringAfterLast(" × ", "").toIntOrNull()?.toString().orEmpty()
            }, label = { Text(target) })
        }
        sets.forEachIndexed { index, set ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(set.summary(unit), Modifier.weight(1f))
                TextButton(onClick = { onChange(sets.filterIndexed { i, _ -> i != index }) }) { Text(stringResource(R.string.shared_remove)) }
            }
        }
        OutlinedTextField(
            exercise, { exercise = it.take(MAX_ACTIVITY_NAME) }, Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.ui_exercise)) }, singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                reps, { if (it.all(Char::isDigit)) reps = it.take(4) }, Modifier.weight(1f),
                label = { Text(stringResource(R.string.shared_reps)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            OutlinedTextField(
                weight, { if (it.length <= 8 && it.all { c -> c.isDigit() || c == '.' || c == ',' }) weight = it },
                Modifier.weight(1f), label = { Text("Load (${unit.label})") }, isError = grams == null,
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        }
        Text(stringResource(R.string.ui_leave_load_empty_for_bodyweight), color = EisenColors.MutedForeground)
        FilledTonalButton(onClick = { onChange(sets + entry) }, enabled = entry.valid() && sets.size < MAX_SPORT_SETS) {
            Text(stringResource(R.string.shared_log_set))
        }
    }
}

@Composable
internal fun SportDetails(
    block: ActivityBlock,
    unit: WeightUnit,
    reviewing: Boolean,
    onSets: (List<StrengthSet>) -> Unit,
    done: (ActivityBlock) -> Unit,
) {
    val metrics = block.metrics
    var mode by rememberSaveable { mutableStateOf(block.mode) }
    var selected by rememberSaveable { mutableStateOf(block.sportFields().map { it.name }) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var notes by rememberSaveable { mutableStateOf(metrics.notes) }
    var inputs by rememberSaveable {
        mutableStateOf(SportField.entries.map { it.read(metrics)?.toString().orEmpty() })
    }
    fun value(field: SportField) = if (field.name in selected) inputs[field.ordinal].toIntOrNull() else null
    fun invalid(field: SportField) = inputs[field.ordinal].isNotEmpty() && value(field) !in field.range
    val edited = SportMetrics(
        distanceMeters = value(SportField.DISTANCE), elevationMeters = value(SportField.ELEVATION),
        laps = value(SportField.LAPS), jumps = value(SportField.JUMPS), intervals = value(SportField.INTERVALS),
        rounds = value(SportField.ROUNDS), punches = value(SportField.PUNCHES), combinations = value(SportField.COMBINATIONS),
        effort = value(SportField.EFFORT), heartRate = value(SportField.HEART_RATE), notes = notes.trim(), sets = metrics.sets,
    )
    val fields = SportField.entries.filter { it.name in selected }
    val result = block.copy(mode = mode, metrics = edited, fields = fields.toSet(), tabata = block.tabata.takeIf { mode == TrainingMode.INTERVALS })

    Text(block.sport, style = MaterialTheme.typography.headlineSmall)
    if (!reviewing) {
        Text("Live tracking · ${resolvedMode(result).label}", style = MaterialTheme.typography.titleMedium)
        TrainingModePicker(mode) { mode = it }
    }
    if (resolvedMode(result) == TrainingMode.STRENGTH || metrics.sets.isNotEmpty()) {
        StrengthSets(metrics.sets, unit, onChange = onSets)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.ui_optional_results), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = { choosing = !choosing }) { Text(if (choosing) stringResource(R.string.ui_close_fields) else stringResource(R.string.ui_choose_fields)) }
    }
    if (choosing) {
        Text(stringResource(R.string.ui_clear_a_result_before_hiding_its_field), color = EisenColors.MutedForeground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SportField.entries.forEach { field ->
                FilterChip(
                    selected = field in fields,
                    enabled = inputs[field.ordinal].isEmpty(),
                    onClick = { selected = if (field in fields) selected - field.name else selected + field.name },
                    label = { Text(field.label) },
                )
            }
        }
    }
    fields.forEach { field ->
        OutlinedTextField(
            inputs[field.ordinal], { text ->
                if (text.all(Char::isDigit) && text.length <= 8) {
                    inputs = inputs.toMutableList().apply { set(field.ordinal, text) }
                }
            },
            Modifier.fillMaxWidth(), label = { Text(field.label) }, singleLine = true,
            isError = invalid(field), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        if (invalid(field)) Text("Enter ${field.range.first}–${field.range.last}.", color = EisenColors.Warn)
        if (field == SportField.DISTANCE && !invalid(field)) result.rateText()?.let { Text(it, color = EisenColors.Primary) }
    }
    OutlinedTextField(notes, { notes = it.take(MAX_SPORT_NOTES) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.ui_notes)) }, maxLines = 4)
    Button(
        onClick = { done(result) }, enabled = fields.none(::invalid) && edited.valid(),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) { Text(stringResource(R.string.ui_apply_details)) }
}
