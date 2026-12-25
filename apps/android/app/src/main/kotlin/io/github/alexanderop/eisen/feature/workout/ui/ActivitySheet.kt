package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.core.PaceTarget
import io.github.alexanderop.eisen.app.elm.benchmark
import io.github.alexanderop.eisen.app.elm.benchmarkHistory
import io.github.alexanderop.eisen.app.elm.canUndoBenchmark
import io.github.alexanderop.eisen.app.elm.reference
import io.github.alexanderop.eisen.core.ui.formatClock
import io.github.alexanderop.eisen.core.ui.SessionArt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import io.github.alexanderop.eisen.core.ui.ReorderRow
import io.github.alexanderop.eisen.core.ui.ReorderActivities
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.ActivityChoices
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.activityChoices
import io.github.alexanderop.eisen.core.ui.ConfirmButton
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.IntStepper
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState
import io.github.alexanderop.eisen.core.ui.sportIcon
import io.github.alexanderop.eisen.feature.workout.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivitySheet(model: Model, dispatch: (Msg) -> Unit, calories: @Composable () -> Unit) {
    val draft = model.activityDraft ?: return
    val blocks = draft.blocks
    var target by rememberSaveable { mutableStateOf(PaceTarget.LAST) }
    val live = model.state.liveTraining
    val history = remember(model.state.timerSessions, model.state.activitySessions) { benchmarkHistory(model.state) }
    val total = blocks.sumOf { it.durationSeconds }
    val remaining = (MAX_ACTIVITY_MINUTES * 60 - total) / 60
    val reviewing = model.state.liveTraining?.reviewing == true
    var discard by rememberSaveable { mutableStateOf(false) }
    var timing by rememberSaveable { mutableStateOf<Int?>(null) }
    var details by rememberSaveable { mutableStateOf<Int?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var cardio by rememberSaveable { mutableStateOf<Int?>(null) }
    var removed by remember { mutableStateOf<Pair<Int, ActivityBlock>?>(null) }
    val cardioIndex = cardio
    if (cardioIndex != null) {
        val existing = blocks.getOrNull(cardioIndex)
        CardioIntervals(model, MAX_ACTIVITY_MINUTES * 60 - total + (existing?.durationSeconds ?: 0), existing, { cardio = null }) {
            dispatch(Msg.Activities.Put(cardioIndex, it))
            editing = null
            cardio = null
        }
        return
    }
    var stepPicker by rememberSaveable { mutableStateOf(false) }
    if (stepPicker) {
        StepPicker(model, MAX_ACTIVITY_MINUTES * 60 - total, { stepPicker = false }) { steps ->
            dispatch(Msg.Activities.Insert(blocks.size, steps))
            stepPicker = false
            choosing = false
        }
        return
    }
    val picking = choosing || blocks.isEmpty()
    var reordering by rememberSaveable { mutableStateOf(false) }
    fun back() {
        when {
            details != null -> details = null
            editing != null -> editing = null
            choosing -> choosing = false
            reordering -> reordering = false
            reviewing -> discard = true
            else -> dispatch(Msg.Activities.Close)
        }
    }

    val timerIndex = timing
    if (timerIndex != null && timerIndex in blocks.indices) {
        val part = blocks[timerIndex]
        SessionTimerSheet(part, model, dispatch, MAX_ACTIVITY_MINUTES * 60 - total + part.durationSeconds,
            stringResource(R.string.shared_save_changes), onClose = { timing = null }) {
            dispatch(Msg.Activities.Put(timerIndex, it))
            timing = null
        }
        return
    }
    if (discard) {
        AlertDialog(
            onDismissRequest = { discard = false },
            title = { Text(stringResource(R.string.ui_discard_training)) },
            text = { Text(stringResource(R.string.ui_this_session_has_not_been_saved_to_history)) },
            confirmButton = { TextButton(onClick = { dispatch(Msg.Activities.Close) }) { Text(stringResource(R.string.shared_discard_session)) } },
            dismissButton = { TextButton(onClick = { discard = false }) { Text(stringResource(R.string.ui_keep_reviewing)) } },
        )
        return
    }
    // A dismissed child sheet returns to review, including when Android Back hides it.
    val sheet = key(editing, choosing, details) { rememberFullSheetState() }
    ModalBottomSheet(onDismissRequest = ::back, sheetState = sheet, containerColor = EisenColors.Card) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(key(editing, choosing, details) { rememberScrollState() }).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            removed?.let { (at, step) ->
                if (editing == null && !choosing && !reordering && validBlocks(blocks + step)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${step.sport} removed", Modifier.weight(1f))
                        TextButton(onClick = {
                            dispatch(Msg.Activities.Insert(at.coerceAtMost(blocks.size), listOf(step)))
                            removed = null
                        }) { Text(stringResource(R.string.shared_undo)) }
                    }
                }
            }
            val index = editing
            val block = index?.let { blocks.getOrNull(it) }
            val detail = details
            val selected = detail?.let { blocks.getOrNull(it) }
            if (detail != null && selected != null) {
                SportDetails(
                    selected, model.state.settings.unit, reviewing,
                    onSets = { dispatch(Msg.Activities.Put(detail, selected.copy(metrics = selected.metrics.copy(sets = it)))) },
                    done = {
                        dispatch(Msg.Activities.Put(detail, it))
                        details = null
                    },
                )
            } else if (index != null && block != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(sportIcon(block.sport), contentDescription = null, Modifier.size(28.dp), tint = EisenColors.Primary)
                    Text(sportLabel(block.sport), style = MaterialTheme.typography.headlineSmall)
                }
                if (block.tabata != null && !reviewing) {
                    Text(stringResource(R.string.ui_changing_the_minutes_replaces_tabata_with_a_countdown))
                    TextButton(onClick = { editing = null; timing = index }) { Text(stringResource(R.string.shared_edit_timer)) }
                }
                if (block.guide != null && !reviewing) {
                    Text(block.guide.summary(), color = EisenColors.Rest)
                    if (block.guide.format == "Tabata" && block.guide.lines.isEmpty() && block.guide.seconds % 60 == 0) {
                        OutlinedButton(onClick = { cardio = index }) { Text(stringResource(R.string.ui_edit_intervals)) }
                    }
                    GuidedStepEditor(block, MAX_ACTIVITY_MINUTES * 60 - total + block.durationSeconds) {
                        dispatch(Msg.Activities.Put(index, it))
                        editing = null
                    }
                    if (block.durationSeconds <= MAX_ACTIVITY_MINUTES * 60 - total) {
                        OutlinedButton(onClick = {
                            dispatch(Msg.Activities.Insert(index + 1, listOf(block.forRepeat())))
                            editing = null
                        }) { Text(stringResource(R.string.ui_duplicate_step)) }
                    }
                } else DurationPicker(block.minutes, remaining + block.minutes) {
                    val changed = when {
                        it == block.minutes -> block
                        !reviewing && block.tabata != null -> block.countdown(it)
                        else -> block.copy(minutes = it, seconds = null)
                    }
                    dispatch(Msg.Activities.Put(index, changed))
                    editing = null
                }
                if (!reviewing || blocks.size > 1) TextButton(onClick = {
                    if (!reviewing && draft.planning) removed = index to block
                    dispatch(Msg.Activities.Remove(index))
                    editing = null
                }) { Text(stringResource(R.string.ui_remove_activity), color = EisenColors.Destructive) }
            } else if (picking) {
                Text(if (!blocks.isEmpty()) stringResource(R.string.shared_add_activity) else if (draft.planning) stringResource(R.string.shared_plan_a_session) else stringResource(R.string.shared_log_activity), style = MaterialTheme.typography.headlineSmall)
                if (draft.planning && blocks.isEmpty()) {
                    Text(stringResource(R.string.ui_combine_cardio_strength_timers_and_workouts_in_one_session), color = EisenColors.MutedForeground)
                    Button(onClick = { stepPicker = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                        Text(stringResource(R.string.shared_add_step))
                    }
                    OutlinedButton(onClick = { cardio = blocks.size }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.ui_warm_up_intervals_cooldown))
                    }
                    model.state.activitySessions.firstOrNull()?.let { last ->
                        val repeat = last.routine.forRepeat().blocks
                        if (validBlocks(repeat)) OutlinedButton(onClick = { dispatch(Msg.Activities.Insert(0, repeat)) },
                            modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.ui_repeat_sports, repeat.map { sportLabel(it.sport) }.joinToString(" → ", limit = 4)))
                        }
                    }
                    FilledTonalButton(onClick = { dispatch(Msg.Activities.CardioBoxing) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.ui_cardio_boxing_60_min))
                    }
                    Text(stringResource(R.string.ui_mix_example), color = EisenColors.MutedForeground)
                }
                if (blocks.isEmpty() && model.state.activityRoutines.isNotEmpty()) {
                    Text(stringResource(R.string.ui_saved_routines), color = EisenColors.MutedForeground)
                    model.state.activityRoutines.forEach { routine ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalButton(onClick = { dispatch(Msg.Activities.Use(routine.name)) }, modifier = Modifier.weight(1f)) {
                                Text(if (routine.blocks.any { it.guide?.open == true || it.guide?.format == "For Time" })
                                    "${routine.name} · ${io.github.alexanderop.eisen.core.counted(routine.blocks.size, "step")}"
                                else "${routine.name} · ${routine.minutes} min")
                            }
                            ConfirmButton("Forget", "Confirm", { dispatch(Msg.Activities.Forget(routine.name)) }, ghost = true)
                        }
                    }
                }
                val choices = remember(model.state.activitySessions) { activityChoices(model.state) }
                ActivityPicker(choices, remaining) {
                    val activity = when {
                        !draft.planning || it.mode != TrainingMode.AUTO -> it
                        it.sport == "Boxing" && it.minutes == 30 -> it.withTabata(boxingTabata)
                        it.sport == "Jump rope" && it.minutes == 30 -> it.withTabata(SessionTabata())
                        else -> it
                    }
                    dispatch(Msg.Activities.Put(blocks.size, activity))
                    choosing = false
                }
            } else {
                if (draft.planning) SessionArt(blocks.map { if (it.mode == TrainingMode.STRENGTH) "Strength" else it.sport },
                    Modifier.fillMaxWidth().height(104.dp))
                Text(draft.title ?: stringResource(when { reviewing -> R.string.ui_plan_review; draft.planning -> R.string.shared_session_plan; else -> R.string.ui_plan_log }), style = MaterialTheme.typography.headlineSmall)
                val flexible = blocks.filter { it.guide?.open == true || it.guide?.format == "For Time" }
                if (!reviewing && flexible.isNotEmpty()) {
                    val fixed = total - flexible.sumOf { it.durationSeconds }
                    Text((if (fixed > 0) listOf(activityDuration(fixed)) else emptyList()).plus(flexible.map { it.sport }).joinToString(" + "),
                        style = MaterialTheme.typography.titleLarge)
                } else Text(activityDuration(total), style = MaterialTheme.typography.displaySmall)
                Text(if (reviewing) stringResource(R.string.ui_recorded_time_one_workout) else stringResource(R.string.ui_today_counts_as_one_workout), color = EisenColors.MutedForeground)

                if (reviewing || flexible.isEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    blocks.forEach { part ->
                        Box(Modifier.weight(part.durationSeconds.toFloat()).height(7.dp).background(stepTint(part), CircleShape))
                    }
                }
                val canMove = !reviewing && blocks.size > 1
                if (canMove) ReorderActivities(reordering) { reordering = !reordering }
                blocks.forEachIndexed { i, part ->
                    if (canMove && reordering) {
                        ReorderRow("${sportLabel(part.sport)} · ${part.planLabel()}", i, blocks.size) { from, to ->
                            dispatch(Msg.Activities.Move(from, to))
                        }
                    } else PlanRow(part, reviewing, details = { if (part.guide != null && !reviewing) editing = i else details = i }, duration = { editing = i },
                        timer = if (reviewing || part.guide != null || resolvedMode(part) == TrainingMode.STRENGTH) null else ({ timing = i }))
                }
                val plans = blocks.mapNotNull { benchmark(it) }
                if (reviewing && live != null) {
                    if (canUndoBenchmark(live)) TextButton(onClick = { dispatch(Msg.Live.Round(-1)) }) { Text(stringResource(R.string.shared_not_finished_undo)) }
                    blocks.forEach { block ->
                        val plan = benchmark(block)
                        if (plan != null && block.exerciseSplits.size == plan.steps) {
                            Text("${plan.name} · ${formatClock(block.durationSeconds)}")
                            SplitReview(plan, block.exerciseSplits, plan.reference(history, live.paceTarget), live.paceTarget, block.durationSeconds)
                        }
                    }
                } else if (!reviewing && plans.isNotEmpty()) {
                    val previous = plans.distinct().mapNotNull { plan ->
                        plan.reference(history, PaceTarget.LAST)?.let { "${plan.name} · Last finish ${formatClock(it.seconds)}" }
                    }
                    previous.forEach { Text(it) }
                    if (previous.isNotEmpty()) PacePicker(target) { target = it }
                }
                if (!reviewing && !draft.planning) calories()
                val canStart = !reviewing && draft.calories == null && blocks.all { it.metrics == SportMetrics() }
                if (canStart) {
                    SessionVoice(model, dispatch, preview = true)
                }
                if (remaining > 0 && !reviewing) {
                    if (draft.planning || blocks.any { it.guide != null }) {
                        OutlinedButton(onClick = { stepPicker = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.shared_add_step)) }
                    } else OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.shared_add_activity)) }
                }
                TextButton(onClick = { naming = !naming }) {
                    Text(if (naming) stringResource(R.string.ui_cancel_routine) else stringResource(R.string.shared_save_as_routine))
                }
                val duplicate = model.state.activityRoutines.any { it.name.equals(name.trim(), ignoreCase = true) }
                if (naming) {
                    OutlinedTextField(
                        name, { name = it.take(MAX_ACTIVITY_NAME) }, label = { Text(stringResource(R.string.ui_routine_name)) },
                        singleLine = true, isError = duplicate, modifier = Modifier.fillMaxWidth(),
                    )
                    if (duplicate) Text(stringResource(R.string.ui_this_name_is_taken_choose_a_new_name), color = EisenColors.Warn)
                }
                if (naming && canStart) {
                    OutlinedButton(
                        onClick = { dispatch(Msg.Activities.Save(name, routineOnly = true)) },
                        enabled = validActivityName(name.trim()) && !duplicate, modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.ui_save_routine_only)) }
                }
                if (!draft.planning || blocks.any { it.metrics != SportMetrics() }) Button(
                    onClick = { dispatch(Msg.Activities.Save(if (naming) name else null)) },
                    enabled = !naming || (validActivityName(name.trim()) && !duplicate),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(if (naming) stringResource(R.string.ui_save_session_and_routine) else stringResource(R.string.ui_save_session)) }
                if (!naming && canStart) {
                    if (model.state.active == null) {
                        Button(onClick = { dispatch(Msg.Live.Start(target)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                            Text(if (draft.planning) stringResource(R.string.shared_start_session) else stringResource(R.string.ui_start_training))
                        }
                    } else {
                        Text(stringResource(R.string.ui_finish_your_active_workout_to_start_live_training), color = EisenColors.MutedForeground)
                    }
                }
            }
            TextButton(onClick = ::back) {
                Text(if (editing != null || choosing || details != null || reordering) stringResource(R.string.shared_back) else if (reviewing) stringResource(R.string.shared_discard) else stringResource(R.string.shared_cancel))
            }
        }
    }
}

@Composable
internal fun ActivityPicker(choices: ActivityChoices, remaining: Int, live: Boolean = false, add: (ActivityBlock) -> Unit) {
    var custom by rememberSaveable { mutableStateOf("") }
    if (!live) Text(stringResource(R.string.ui_choose_a_sport_then_tap_its_minutes_to_adjust), color = EisenColors.MutedForeground)
    else Text(stringResource(R.string.ui_more_activities), style = MaterialTheme.typography.titleMedium)
    if (choices.recent.isNotEmpty()) {
        Text(stringResource(R.string.shared_recent), style = MaterialTheme.typography.titleMedium)
        SportChips(choices.recent, remaining, add)
        Text(stringResource(R.string.ui_more_sports), style = MaterialTheme.typography.titleMedium)
    }
    SportChips(choices.other, remaining, add)
    OutlinedTextField(
        custom, { custom = it.take(MAX_ACTIVITY_NAME) }, label = { Text(stringResource(R.string.ui_custom_sport)) },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
    )
    if (custom.isNotBlank()) {
        Button(
            onClick = { add(ActivityBlock(custom.trim(), minOf(30, remaining))) },
            enabled = validActivityName(custom.trim()),
        ) { Text(stringResource(R.string.ui_add_sport)) }
    }
}

@Composable
private fun SportChips(choices: List<ActivityBlock>, remaining: Int, add: (ActivityBlock) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        choices.forEach { choice ->
            FilledTonalButton(enabled = choice.guide == null || choice.minutes <= remaining, onClick = {
                add(if (choice.minutes > remaining && choice.guide == null) choice.countdown(remaining) else choice)
            }) {
                Icon(sportIcon(choice.sport), contentDescription = null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(sportLabel(choice.sport))
            }
        }
    }
}

@Composable
private fun DurationPicker(initial: Int, limit: Int, done: (Int) -> Unit) {
    var minutes by rememberSaveable { mutableIntStateOf(initial) }
    IntStepper(minutes, { minutes = it }, "Minutes", min = 1, max = limit, format = { "$it min" })
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(10, 15, 20, 30, 45, 60).filter { it <= limit }.forEach { value ->
            FilledTonalButton(onClick = { done(value) }) { Text("$value min") }
        }
    }
    Button(onClick = { done(minutes) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.shared_done)) }
}
