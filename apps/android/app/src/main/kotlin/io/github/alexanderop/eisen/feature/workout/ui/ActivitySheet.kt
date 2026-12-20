package io.github.alexanderop.eisen.feature.workout.ui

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
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import io.github.alexanderop.eisen.core.ui.moveActions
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
            "Save changes", onClose = { timing = null }) {
            dispatch(Msg.Activities.Put(timerIndex, it))
            timing = null
        }
        return
    }
    if (discard) {
        AlertDialog(
            onDismissRequest = { discard = false },
            title = { Text("Discard training?") },
            text = { Text("This session has not been saved to history.") },
            confirmButton = { TextButton(onClick = { dispatch(Msg.Activities.Close) }) { Text("Discard session") } },
            dismissButton = { TextButton(onClick = { discard = false }) { Text("Keep reviewing") } },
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
                    Text(block.sport, style = MaterialTheme.typography.headlineSmall)
                }
                if (block.tabata != null && !reviewing) {
                    Text("Changing the minutes replaces Tabata with a countdown.")
                    TextButton(onClick = { editing = null; timing = index }) { Text("Edit timer") }
                }
                DurationPicker(block.minutes, remaining + block.minutes) {
                    val changed = when {
                        it == block.minutes -> block
                        !reviewing && block.tabata != null -> block.countdown(it)
                        else -> block.copy(minutes = it, seconds = null)
                    }
                    dispatch(Msg.Activities.Put(index, changed))
                    editing = null
                }
                if (!reviewing || blocks.size > 1) TextButton(onClick = {
                    dispatch(Msg.Activities.Remove(index))
                    editing = null
                }) { Text("Remove activity", color = EisenColors.Destructive) }
            } else if (picking) {
                Text(if (!blocks.isEmpty()) "Add activity" else if (draft.planning) "Plan a session" else "Log activity", style = MaterialTheme.typography.headlineSmall)
                if (draft.planning && blocks.isEmpty()) {
                    FilledTonalButton(onClick = { dispatch(Msg.Activities.CardioBoxing) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Cardio + boxing · 60 min")
                    }
                    Text("30 min on the cross trainer, then 3 rounds of boxing with Tabata.", color = EisenColors.MutedForeground)
                }
                if (blocks.isEmpty() && model.state.activityRoutines.isNotEmpty()) {
                    Text("Saved routines", color = EisenColors.MutedForeground)
                    model.state.activityRoutines.forEach { routine ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalButton(onClick = { dispatch(Msg.Activities.Use(routine.name)) }, modifier = Modifier.weight(1f)) {
                                Text("${routine.name} · ${routine.minutes} min")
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
                if (draft.planning) SessionArt(blocks.map { it.sport }, Modifier.fillMaxWidth().height(150.dp))
                Text(draft.title ?: if (reviewing) "Review training" else if (draft.planning) "Session plan" else "Log training", style = MaterialTheme.typography.headlineSmall)
                Text(activityDuration(total), style = MaterialTheme.typography.displaySmall)
                Text(if (reviewing) "Recorded time · One workout" else "Today · Counts as one workout", color = EisenColors.MutedForeground)
                val colors = listOf(EisenColors.Primary, EisenColors.Rest, EisenColors.Warn)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    blocks.forEachIndexed { i, part ->
                        Box(Modifier.weight(part.durationSeconds.toFloat()).height(10.dp).background(colors[i % colors.size], CircleShape))
                    }
                }
                val canMove = !reviewing && blocks.size > 1
                if (canMove) TextButton(onClick = { reordering = !reordering }) {
                    Text(if (reordering) "Done reordering" else "Reorder activities")
                }
                blocks.forEachIndexed { i, part ->
                    if (canMove && reordering) {
                        val move = { from: Int, to: Int -> dispatch(Msg.Activities.Move(from, to)) }
                        Column {
                            Text("${i + 1}. ${part.sport} · ${activityDuration(part.durationSeconds)}",
                                Modifier.semantics { customActions = moveActions(i, blocks.size, move) })
                            FlowRow {
                                TextButton(enabled = i > 0, onClick = { move(i, i - 1) }) { Text("Move up") }
                                TextButton(enabled = i < blocks.lastIndex, onClick = { move(i, i + 1) }) { Text("Move down") }
                            }
                        }
                    } else PlanRow(part, details = { details = i }, duration = { editing = i },
                        timer = if (reviewing || resolvedMode(part) == TrainingMode.STRENGTH) null else ({ timing = i }))
                }
                if (!reviewing && !draft.planning) calories()
                val canStart = !reviewing && draft.calories == null && blocks.all { it.metrics == SportMetrics() }
                if (canStart) {
                    SessionVoice(model, dispatch, preview = true)
                }
                if (remaining > 0 && !reviewing) {
                    OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) { Text("Add activity") }
                }
                TextButton(onClick = { naming = !naming }) {
                    Text(if (naming) "Cancel routine" else "Save as routine")
                }
                val duplicate = model.state.activityRoutines.any { it.name.equals(name.trim(), ignoreCase = true) }
                if (naming) {
                    OutlinedTextField(
                        name, { name = it.take(MAX_ACTIVITY_NAME) }, label = { Text("Routine name") },
                        singleLine = true, isError = duplicate, modifier = Modifier.fillMaxWidth(),
                    )
                    if (duplicate) Text("This name is taken. Choose a new name.", color = EisenColors.Warn)
                }
                if (naming && canStart) {
                    OutlinedButton(
                        onClick = { dispatch(Msg.Activities.Save(name, routineOnly = true)) },
                        enabled = validActivityName(name.trim()) && !duplicate, modifier = Modifier.fillMaxWidth(),
                    ) { Text("Save routine only") }
                }
                if (!draft.planning || blocks.any { it.metrics != SportMetrics() }) Button(
                    onClick = { dispatch(Msg.Activities.Save(if (naming) name else null)) },
                    enabled = !naming || (validActivityName(name.trim()) && !duplicate),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(if (naming) "Save session and routine" else "Save session") }
                if (!naming && canStart) {
                    if (model.state.active == null) {
                        Button(onClick = { dispatch(Msg.Live.Start) }, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                            Text(if (draft.planning) "Start session" else "Start training")
                        }
                    } else {
                        Text("Finish your active workout to start live training.", color = EisenColors.MutedForeground)
                    }
                }
            }
            TextButton(onClick = ::back) {
                Text(if (editing != null || choosing || details != null || reordering) "Back" else if (reviewing) "Discard" else "Cancel")
            }
        }
    }
}

@Composable
internal fun ActivityPicker(choices: ActivityChoices, remaining: Int, live: Boolean = false, add: (ActivityBlock) -> Unit) {
    var custom by rememberSaveable { mutableStateOf("") }
    if (!live) Text("Choose a sport, then tap its minutes to adjust.", color = EisenColors.MutedForeground)
    else Text("More activities", style = MaterialTheme.typography.titleMedium)
    if (choices.recent.isNotEmpty()) {
        Text("Recent", style = MaterialTheme.typography.titleMedium)
        SportChips(choices.recent, remaining, add)
        Text("More sports", style = MaterialTheme.typography.titleMedium)
    }
    SportChips(choices.other, remaining, add)
    OutlinedTextField(
        custom, { custom = it.take(MAX_ACTIVITY_NAME) }, label = { Text("Custom sport") },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
    )
    if (custom.isNotBlank()) {
        Button(
            onClick = { add(ActivityBlock(custom.trim(), minOf(30, remaining))) },
            enabled = validActivityName(custom.trim()),
        ) { Text("Add sport") }
    }
}

@Composable
private fun SportChips(choices: List<ActivityBlock>, remaining: Int, add: (ActivityBlock) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        choices.forEach { choice ->
            FilledTonalButton(onClick = {
                add(if (choice.minutes > remaining) choice.countdown(remaining) else choice)
            }) {
                Icon(sportIcon(choice.sport), contentDescription = null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(choice.sport)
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
    Button(onClick = { done(minutes) }, modifier = Modifier.fillMaxWidth()) { Text("Done") }
}
