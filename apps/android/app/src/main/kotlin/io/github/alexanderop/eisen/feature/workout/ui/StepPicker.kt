package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

internal fun ActivityBlock.planLabel(): String = when {
    guide?.open == true -> "Open"
    guide?.format == "For Time" -> "${activityDuration(durationSeconds)} cap"
    else -> activityDuration(durationSeconds)
}

internal fun stepTint(block: ActivityBlock) = when {
    resolvedMode(block) == TrainingMode.STRENGTH -> EisenColors.Achievement
    block.tabata != null || block.guide != null -> EisenColors.Rest
    block.sport in listOf("Rest", "Cooldown") -> EisenColors.MutedForeground
    else -> EisenColors.Foreground
}

@Composable
internal fun StepBadge(block: ActivityBlock) {
    val strength = resolvedMode(block) == TrainingMode.STRENGTH
    val isTimed = block.tabata != null || block.guide != null && !strength
    val tint = stepTint(block)
    val icon = when {
        strength -> sportIcon("Strength")
        isTimed -> Icons.Timer
        else -> sportIcon(block.sport)
    }
    Box(Modifier.size(42.dp).background(tint.copy(alpha = .11f), CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(24.dp), tint = tint)
    }
}

/** A selection is committed in one message, including during an active session. */
@Composable
internal fun StepPicker(
    model: Model, room: Int, close: () -> Unit, add: (List<ActivityBlock>) -> Unit,
) {
    val state = model.state
    val choices = remember(state.activitySessions, state.activityRoutines, state.routines, state.timerPresets,
        state.wods, state.customExercises, state.settings.unit) { sessionChoices(model) }
    var selected by rememberSaveable { mutableStateOf(listOf<Int>()) }
    var category by rememberSaveable { mutableStateOf("All") }
    var query by rememberSaveable { mutableStateOf("") }
    var creating by rememberSaveable { mutableStateOf(false) }
    val steps = selected.flatMap { choices.getOrNull(it)?.steps.orEmpty() }
    val left = room - steps.sumOf { it.durationSeconds }
    if (creating) {
        CircuitEditor(left, { creating = false }) { add(steps + it) }
        return
    }
    val custom = query.trim().takeIf { validActivityName(it) && left >= 60 && category in listOf("All", "Cardio", "Recovery") }
    val sports = (cardioSports + "Boxing").associateWith { sportLabel(it) }
    val categories = mapOf(
        "All" to stringResource(R.string.shared_all), "Recent" to stringResource(R.string.shared_recent),
        "Saved" to stringResource(R.string.shared_saved), "Strength" to stringResource(R.string.shared_strength),
        "Cardio" to stringResource(R.string.shared_hub_cardio), "WODs" to stringResource(R.string.shared_hub_wods),
        "Timers" to stringResource(R.string.ui_step_timers), "Recovery" to stringResource(R.string.shared_recovery),
    )
    val results = remember(choices, category, query, sports) {
        choices.withIndex().filter { (_, item) ->
            (category == "All" || category == item.category) &&
                (item.title.contains(query.trim(), true) || sports[item.title]?.contains(query.trim(), true) == true || item.steps.any { block ->
                    block.sport.contains(query.trim(), true) || block.guide?.lines?.any { it.contains(query.trim(), true) } == true
                })
        }
    }
    WorkoutSheet(stringResource(if (state.liveTraining == null) R.string.ui_add_steps else R.string.ui_add_next), close) {
        OutlinedTextField(query, { query = it.take(80) }, Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.ui_search_workouts_and_activities)) }, singleLine = true)
        val keys = categories.keys.toList()
        ChipRow(contentPadding = PaddingValues(0.dp), selected = keys.indexOf(category)) {
            items(categories.size) { i ->
                val label = keys[i]
                FilterChip(category == label, onClick = { category = label }, label = { Text(categories.getValue(label)) })
            }
        }
        if (steps.isNotEmpty()) {
            Text(stringResource(R.string.ui_selected_steps, steps.joinToString(" → ", limit = 5) { sports[it.sport] ?: it.sport }), style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { add(steps) }, enabled = left >= 0 && validBlocks(steps), modifier = Modifier.weight(1f)) {
                    Text(if (steps.size == 1) stringResource(R.string.ui_step_one) else stringResource(R.string.ui_step_many, steps.size))
                }
                ActionIcon(Icons.Undo, stringResource(R.string.ui_undo_last_selection), onClick = { selected = selected.dropLast(1) })
            }
            if (left < 0) Text(stringResource(R.string.ui_this_exceeds_the_24_hour_session_limit), color = EisenColors.Warn)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = { creating = true }, enabled = left >= 60) { Text(stringResource(R.string.ui_create_workout)) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = close) { Text(stringResource(R.string.shared_cancel)) }
        }
        if (results.isEmpty() && custom != null) {
            OutlinedButton(onClick = { add(steps + ActivityBlock(custom, minOf(15, left / 60), mode = TrainingMode.COUNTDOWN)) }) {
                Text("Add activity · $custom")
            }
        } else if (results.isEmpty()) Text(stringResource(R.string.ui_no_matches_try_another_name_or_create_a_workout), color = EisenColors.MutedForeground)
        key(category, query) {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 350.dp)) {
                itemsIndexed(results) { _, (index, item) ->
                    val block = item.steps.first()
                    val picked = selected.count { it == index }
                    val details = if (item.steps.size > 1) item.steps.joinToString(" → ", limit = 4) { it.sport }
                        else listOfNotNull(block.guide?.summary() ?: block.tabata?.summary(), block.planLabel()).joinToString(" · ")
                    val fits = item.steps.sumOf { it.durationSeconds } <= left
                    Row(Modifier.fillMaxWidth().clickable(enabled = fits, role = Role.Button) { selected = selected + index }
                        .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StepBadge(block)
                        Column(Modifier.weight(1f)) {
                            Text(if (item.category == "Cardio" || item.category == "Timers") sports[item.title] ?: item.title else item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(if (fits) "${categories.getValue(item.category)} · $details" else stringResource(R.string.ui_time_left), color = EisenColors.MutedForeground,
                                style = MaterialTheme.typography.bodySmall)
                        }
                        if (picked > 0) Text("×$picked", color = EisenColors.Rest)
                        Icon(Icons.Plus, null, tint = if (fits) EisenColors.Foreground else EisenColors.MutedForeground)
                    }
                    HorizontalDivider(color = EisenColors.Border)
                }
            }
        }
    }
}

@Composable
private fun CircuitEditor(room: Int, close: () -> Unit, add: (ActivityBlock) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("My circuit") }
    var minutes by rememberSaveable { mutableIntStateOf(20) }
    var reviewed by rememberSaveable { mutableStateOf(false) }
    val parsed = remember(text) { describeCircuit(text) }
    WorkoutSheet("Create workout", close) {
        Text(stringResource(R.string.ui_describe_a_circuit), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(text, { text = it.take(600); reviewed = false }, Modifier.fillMaxWidth(),
            minLines = 2, label = { Text(stringResource(R.string.ui_rounds_or_amrap)) })
        if (text.isBlank() || parsed == null) {
            if (text.isNotBlank()) Text(stringResource(R.string.ui_include_a_count_for_each_exercise_or_try_an_example), color = EisenColors.Warn)
            listOf("3 rounds of 10 push-ups, 15 squats", "Like Venus, 3 rounds, replace sit-ups with lunges",
                "12 min AMRAP: 5 pull-ups, 10 squats").forEach { example ->
                OutlinedButton(onClick = { text = example; reviewed = false }) { Text(example) }
            }
        }
        if (parsed != null && !reviewed) {
            Button(onClick = { minutes = parsed.seconds / 60; reviewed = true }) { Text(stringResource(R.string.ui_generate_draft)) }
        }
        if (parsed != null && reviewed) {
            OutlinedTextField(name, { name = it.take(MAX_ACTIVITY_NAME) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.ui_workout_name)) }, singleLine = true)
            Text(parsed.summary(), style = MaterialTheme.typography.titleMedium)
            parsed.lines.forEach { Text(it) }
            if (parsed.format == "For Time") {
                Text(stringResource(R.string.shared_time_cap))
                IntStepper(minutes, { minutes = it }, "Time cap in minutes", min = 1, max = 60, format = { "$it min" })
            }
            val result = guidedBlock(name, parsed.copy(seconds = minutes * 60, work = minutes * 60))
            if (result.durationSeconds > room) Text(stringResource(R.string.ui_this_exceeds_the_time_left_in_your_session), color = EisenColors.Warn)
            Button(onClick = { add(result) }, enabled = result.durationSeconds <= room && validActivityName(name.trim()),
                modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_add_to_session)) }
        }
        TextButton(onClick = close) { Text(stringResource(R.string.shared_cancel)) }
    }
}

@Composable
internal fun CardioIntervals(model: Model, room: Int, existing: ActivityBlock?, close: () -> Unit, add: (ActivityBlock) -> Unit) {
    val initial = existing?.guide
    var sport by rememberSaveable { mutableStateOf(existing?.sport ?: "Bike") }
    var total by rememberSaveable { mutableIntStateOf(existing?.minutes ?: 60) }
    var warm by rememberSaveable { mutableIntStateOf((initial?.warmup ?: 900) / 60) }
    var work by rememberSaveable { mutableIntStateOf(initial?.work ?: 240) }
    var rest by rememberSaveable { mutableIntStateOf(initial?.rest ?: 180) }
    var efforts by rememberSaveable { mutableIntStateOf(initial?.rounds ?: 4) }
    val middle = efforts * work + (efforts - 1) * rest
    val left = (total - warm) * 60 - middle
    val guide = SessionGuide("Tabata", total * 60, rounds = efforts, work = work, rest = rest,
        warmup = warm * 60, cooldown = left)
    WorkoutSheet("Cardio intervals", close) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Bike", "Cross trainer", "Running", "Rowing", "Jump rope").forEach { label ->
                FilterChip(sport == label, onClick = { sport = label }, label = { Text(label) })
            }
        }
        Text(stringResource(R.string.ui_session_length), style = MaterialTheme.typography.titleMedium)
        IntStepper(total, { total = it }, "Session minutes", min = 1, max = 1440, format = { "$it min" })
        Text(stringResource(R.string.ui_warm_up), style = MaterialTheme.typography.titleMedium)
        IntStepper(warm, { warm = it }, "Warm-up minutes", min = 0, max = 1440, format = { "$it min" })
        HorizontalDivider()
        Text("Intervals · ${activityDuration(middle)}", style = MaterialTheme.typography.titleMedium)
        sessionPresets(model).forEach { preset ->
            OutlinedButton(onClick = {
                work = preset.timer.work
                rest = preset.timer.rest
                efforts = preset.timer.intervals
            }) { Text(preset.name) }
        }
        DurationRow(Modifier.fillMaxWidth()) { editing ->
            SecondsWheel("Work", work, timerWheelSeconds(5, 3600, work), 48.dp, Modifier.weight(1f), editing) { work = it }
            SecondsWheel("Rest", rest, timerWheelSeconds(5, 600, rest), 48.dp, Modifier.weight(1f), editing) { rest = it }
        }
        TimeField("Efforts", efforts, 1, 60, step = 1) { efforts = it }
        if (left < 0) Text("Allow at least ${activityDuration(warm * 60 + middle)} or shorten a step.", color = EisenColors.Warn)
        else {
            Text("Cooldown · ${activityDuration(left)}", style = MaterialTheme.typography.titleLarge, color = EisenColors.Rest)
            Text(stringResource(R.string.ui_switches_automatically_no_rest_after_the_final_effort), color = EisenColors.MutedForeground)
        }
        if (total * 60 > room) Text(stringResource(R.string.ui_this_exceeds_the_24_hour_session_limit), color = EisenColors.Warn)
        Button(onClick = { add(guidedBlock(sport, guide)) }, enabled = guide.valid() && total * 60 <= room,
            modifier = Modifier.fillMaxWidth()) { Text(if (existing == null) stringResource(R.string.ui_add_intervals) else stringResource(R.string.ui_apply_intervals)) }
        TextButton(onClick = close) { Text(stringResource(R.string.shared_cancel)) }
    }
}

/** Change the copy in the current draft. No writes to the exercise, WOD or timer libraries. */
@Composable
internal fun GuidedStepEditor(block: ActivityBlock, room: Int, apply: (ActivityBlock) -> Unit) {
    val guide = block.guide ?: return
    var lines by rememberSaveable { mutableStateOf(guide.lines.joinToString("\n")) }
    var rounds by rememberSaveable { mutableIntStateOf(guide.rounds) }
    var seconds by rememberSaveable { mutableIntStateOf(guide.work) }
    if (guide.lines.isNotEmpty()) {
        OutlinedTextField(lines, { lines = it.take(10000) }, Modifier.fillMaxWidth(),
            label = { Text(if (guide.format == "Strength") stringResource(R.string.ui_exercises_and_targets) else stringResource(R.string.ui_movements)) },
            supportingText = { Text(stringResource(R.string.ui_one_per_line_changes_apply_only_to_this_session)) })
    }
    if (guide.countRounds && guide.work > 0) {
        if (guide.format == "For Time" && guide.scheme.isEmpty() && guide.lines.isNotEmpty()) {
            TimeField("Rounds", rounds, 1, 100) { rounds = it }
        }
        DurationRow(Modifier.fillMaxWidth()) { editing ->
            SecondsWheel(if (guide.format == "For Time") stringResource(R.string.shared_time_cap) else stringResource(R.string.shared_time), seconds,
                timerWheelSeconds(5, 3600, seconds), 48.dp, Modifier.weight(1f), editing) { seconds = it }
        }
    }
    val edited = guide.copy(lines = lines.lines().map { it.trim() }.filter { it.isNotEmpty() }, rounds = rounds,
        work = seconds, seconds = if (guide.countRounds && seconds > 0) seconds else guide.seconds)
    if (edited != guide) {
        val valid = edited.valid() && edited.seconds <= room && (guide.lines.isEmpty() || edited.lines.isNotEmpty())
        if (!valid) Text(stringResource(R.string.ui_check_the_session_length_and_movement_list), color = EisenColors.Warn)
        Button(onClick = { apply(guidedBlock(block.sport, edited)) }, enabled = valid, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.ui_apply_changes))
        }
    }
}
