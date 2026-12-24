package io.github.alexanderop.eisen.feature.home.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

internal data class SessionEdit(val day: Long, val target: PlanTarget, val visit: PlannedVisit? = null)

@Composable
internal fun PlanSession(model: Model, edit: SessionEdit, dispatch: (Msg) -> Unit, back: () -> Unit) {
    val source = edit.visit?.occurrence
    val moving = source != null && source.entry.day != edit.day
    var draft by remember(edit) { mutableStateOf(edit.target.snapshot(model)) }
    var name by remember(edit) { mutableStateOf(draft.lift?.name ?: draft.activity?.name.orEmpty()) }
    var minute by remember(edit) { mutableStateOf(source?.entry?.minute.takeUnless { moving }) }
    val lift = draft.lift
    val activity = draft.activity
    val title = name.trim().ifEmpty {
        if (lift != null) "Strength workout" else activity?.blocks?.singleOrNull()?.sport ?: "Mixed session"
    }
    val target = draft.copy(lift = lift?.copy(name = title), activity = activity?.copy(name = title))
    val valid = target.option(model) != null
    DetailHeader(planDayLabel(edit.day), back)
    Text(if (moving) "Move from ${planDayLabel(source?.entry?.day ?: edit.day)}"
        else "This session only", style = MaterialTheme.typography.titleLarge)
    Text("Your saved routines and other dates stay the same.", color = EisenColors.MutedForeground)
    OutlinedTextField(name, { name = it.take(MAX_ACTIVITY_NAME) }, label = { Text("Session name") },
        singleLine = true, modifier = Modifier.fillMaxWidth())
    if (lift != null) {
        LiftDraft(model, lift) { draft = draft.copy(lift = it) }
    }
    if (activity != null) {
        ActivityBlocks(model, activity, { draft = draft.copy(activity = it) }, { draft = draft.fitMinutes(model, it) })
    }
    VisitTime(minute) { minute = it }
    Button(onClick = {
        if (source == null) dispatch(Msg.Planning.Schedule(edit.day, target, 0, minute))
        else dispatch(Msg.Planning.Change(source, PlanChange(edit.day, target, minute = minute)))
        back()
    }, enabled = valid, modifier = Modifier.fillMaxWidth()) {
        Text(when { moving -> "Move to ${planDayLabel(edit.day)}"; source == null -> "Add to plan"; else -> "Save this session" })
    }
    if (moving) TextButton(onClick = {
        dispatch(Msg.Planning.Schedule(edit.day, target, 0, minute))
        back()
    }, enabled = valid) { Text("Copy instead · keep both dates") }
}

@Composable
private fun LiftDraft(model: Model, routine: Routine, update: (Routine) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    val slots = routine.slots
    slots.forEachIndexed { index, slot ->
        val exercise = findExercise(model, slot.exerciseId)
        fun change(next: Slot) = update(routine.copy(slots = slots.toMutableList().apply { set(index, next) }))
        key(slot.exerciseId) {
            EisenCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExerciseTile(exercise?.image, exercise?.name.orEmpty())
                        Text(exercise?.name ?: "Unavailable", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        TextButton(onClick = { update(routine.copy(slots = slots - slot)) }) { Text("Remove") }
                    }
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                        Text("Sets")
                        IntStepper(slot.sets, { change(slot.copy(sets = it)) }, "sets", min = 1, max = MAX_SETS)
                    }
                    val timed = exercise?.timed == true
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                        Text(if (timed) "Hold" else "Reps")
                        val reps = slot.reps
                        if (reps == null) TextButton(onClick = { change(slot.copy(reps = if (timed) DEFAULT_HOLD_SECONDS else 5)) }) {
                            Text("Max · set a target")
                        } else IntStepper(reps, { change(slot.copy(reps = it)) }, if (timed) "seconds" else "reps",
                            min = if (timed) MIN_HOLD_SECONDS else 1, max = if (timed) MAX_HOLD_SECONDS else MAX_REPS,
                            step = if (timed) HOLD_STEP_SECONDS else 1)
                    }
                }
            }
        }
    }
    OutlinedTextField(search, { search = it }, label = { Text("Find an exercise") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    val matches = exercises(model).filter { exercise ->
        exercise.name.contains(search.trim(), ignoreCase = true) && slots.none { it.exerciseId == exercise.id }
    }
    for (exercise in matches.take(if (search.isBlank()) 4 else matches.size)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClickLabel = "Add ${exercise.name}") {
            update(routine.copy(slots = slots + defaultSlot(exercise)))
            search = ""
        }, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            ExerciseTile(exercise.image, exercise.name)
            Text(exercise.name, Modifier.weight(1f))
            Icon(Icons.Plus, null)
        }
    }
}

@Composable
private fun ActivityBlocks(model: Model, session: ActivityRoutine, update: (ActivityRoutine) -> Unit, fit: (Int) -> Unit) {
    val blocks = session.blocks
    var removed by remember { mutableStateOf<Pair<Int, ActivityBlock>?>(null) }
    var reordering by remember { mutableStateOf(false) }
    removed?.let { (at, block) ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${block.sport} removed", Modifier.weight(1f))
            TextButton(onClick = {
                update(session.copy(blocks = blocks.toMutableList().apply { add(at.coerceAtMost(size), block) }))
                removed = null
            }) { Text("Undo") }
        }
    }
    if (blocks.isNotEmpty()) {
        Text("${session.minutes} min total", style = MaterialTheme.typography.titleLarge)
        if (blocks.none { it.tabata != null }) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(20, 30, 45).filter { it >= blocks.size }.forEach { time ->
                    FilterChip(session.minutes == time, onClick = { fit(time) }, label = { Text("$time min") })
                }
            }
        }
    }
    if (blocks.size > 1) ReorderActivities(reordering) { reordering = !reordering }
    blocks.forEachIndexed { index, block ->
        if (reordering && blocks.size > 1) {
            ReorderRow("${block.sport} · ${activityDuration(block.durationSeconds)}", index, blocks.size) { from, to ->
                update(session.copy(blocks = blocks.toMutableList().apply { add(to, removeAt(from)) }))
            }
            return@forEachIndexed
        }
        EisenCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(sportIcon(block.sport), null, tint = EisenColors.Primary)
                    Text(block.sport, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    ActionIcon(Icons.Trash, "Remove ${block.sport}", tint = EisenColors.Destructive, onClick = {
                        removed = index to block
                        update(session.copy(blocks = blocks.filterIndexed { i, _ -> i != index }))
                    })
                }
                val timer = block.tabata
                if (timer != null) Text(timer.summary())
                else IntStepper(block.minutes, { minutes ->
                    val next = blocks.toMutableList().apply { set(index, block.copy(minutes = minutes, seconds = null)) }
                    update(session.copy(blocks = next))
                }, "minutes of ${block.sport}", min = 1, max = MAX_ACTIVITY_MINUTES, format = { "$it min" })
            }
        }
    }
    if (session.minutes > MAX_ACTIVITY_MINUTES) Text("Shorten the session to 24 hours or less.", color = EisenColors.Warn)
    Eyebrow("Add activity")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        sportOptions(model).forEach { option ->
            val block = option.activity?.blocks?.firstOrNull() ?: return@forEach
            FilledTonalButton(onClick = { update(session.copy(blocks = blocks + block)) }) { Text("+ ${block.sport}") }
        }
    }
}
