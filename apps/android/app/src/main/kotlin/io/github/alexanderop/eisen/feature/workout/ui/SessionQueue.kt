package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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

internal enum class QueueSheet { PLAN, ADD, NEXT, ROPE }

internal fun roomForActivity(live: LiveTraining, now: Long): Int = minOf(
    MAX_ACTIVITY_MINUTES * 60 - live.plan.sumOf { it.durationSeconds },
    live.budget - (live.elapsed(now) / 1000).toInt(),
)

internal fun rope(model: Model): ActivityBlock {
    val recent = activityChoices(model.state).recent.firstOrNull { it.sport == "Jump rope" }
    return recent?.takeIf { it.tabata != null } ?: ActivityBlock("Jump rope", 4).withTabata(SessionTabata())
}

@Composable
internal fun ExtraRope(model: Model, startNow: Boolean, edit: () -> Unit, add: (ActivityBlock) -> Unit) {
    val block = rope(model)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.weight(1f).clickable(role = Role.Button, onClick = edit).heightIn(min = 60.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SessionArt(listOf(block.sport), Modifier.size(52.dp))
            Column(Modifier.weight(1f)) {
                Text(sportLabel(block.sport), fontWeight = FontWeight.Bold)
                Text(block.tabata?.summary().orEmpty(), style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
            }
        }
        FilledTonalButton(onClick = { add(block) }) { Text(if (startNow) stringResource(R.string.shared_start) else stringResource(R.string.ui_queue_next)) }
    }
}

@Composable
internal fun SessionQueue(
    sheet: QueueSheet, live: LiveTraining, model: Model, dispatch: (Msg) -> Unit,
    open: (QueueSheet?) -> Unit,
) {
    val next = live.plan.getOrNull(live.index + 1)
    val room = roomForActivity(live, model.now)
    val start = next == null && live.over(model.now)
    val choices = remember(model.state.activitySessions) { activityChoices(model.state) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    fun close() { open(null) }
    fun add(block: ActivityBlock) {
        dispatch(Msg.Live.Add(block, start))
        close()
    }
    var building by rememberSaveable { mutableStateOf(false) }
    if (building) {
        StepPicker(model, room, { building = false }) { steps ->
            dispatch(Msg.Live.Add(steps.first(), start, steps.drop(1)))
            close()
        }
        return
    }
    val sport = selected
    val editing = when {
        sheet == QueueSheet.NEXT -> next
        sheet == QueueSheet.ROPE || sport == "Jump rope" -> rope(model)
        sport != null -> {
            val choice = (choices.recent + choices.other).find { it.sport == sport } ?: ActivityBlock(sport, 30)
            if (choice.sport == "Boxing" && choice.mode == TrainingMode.AUTO) choice.withTabata(boxingTabata) else choice
        }
        else -> null
    }
    if (editing != null) {
        val changing = sheet == QueueSheet.NEXT
        val action = when {
            changing -> stringResource(R.string.shared_save_changes)
            start -> "Start ${editing.sport}"
            else -> "Queue next"
        }
        SessionTimerSheet(editing, model, dispatch, room + if (changing) editing.durationSeconds else 0, action, ::close) {
            if (changing) {
                dispatch(Msg.Live.ChangeNext(it))
                close()
            } else add(it)
        }
    } else if (sheet == QueueSheet.PLAN) {
        WorkoutSheet(live.title ?: "Session plan", ::close) {
            live.plan.forEachIndexed { index, block ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(sportIcon(block.sport), null, tint = if (index == live.index) EisenColors.Primary else EisenColors.MutedForeground)
                    Column(Modifier.weight(1f)) {
                        Text(sportLabel(block.sport), fontWeight = FontWeight.Bold)
                        Text(block.guide?.summary() ?: block.tabata?.summary() ?: activityDuration(block.durationSeconds), color = EisenColors.MutedForeground)
                    }
                    if (index == live.index) Text(stringResource(R.string.ui_current), color = EisenColors.Primary)
                    if (index == live.index + 1 && block.guide == null && resolvedMode(block) != TrainingMode.STRENGTH) {
                        TextButton(onClick = { open(QueueSheet.NEXT) }) { Text(stringResource(R.string.shared_edit_timer)) }
                    }
                }
            }
            if (room >= 60) Button(onClick = { open(QueueSheet.ADD) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.shared_add_activity)) }
        }
    } else {
        WorkoutSheet(if (start) stringResource(R.string.shared_keep_going) else "Add next", ::close) {
            val status = when {
                live.over(model.now) -> "Finished"
                live.pausedAt != null -> "Paused"
                else -> "Still running"
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$status · ${live.current.sport}", Modifier.weight(1f), color = EisenColors.MutedForeground)
                Text(formatClock((live.elapsed(model.now) / 1000).toInt()))
            }
            if (room >= 60) OutlinedButton(onClick = { building = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.shared_add_step)) }
            val quick = room >= rope(model).durationSeconds
            if (quick) ExtraRope(model, start, { open(QueueSheet.ROPE) }, ::add)
            HorizontalDivider()
            val more = if (!quick) choices else ActivityChoices(
                choices.recent.filterNot { it.sport == "Jump rope" }, choices.other.filterNot { it.sport == "Jump rope" },
            )
            if (room >= 60) ActivityPicker(more, room / 60, live = true) {
                if (it.guide != null || resolvedMode(it) in listOf(TrainingMode.STRENGTH, TrainingMode.STOPWATCH)) add(it)
                else selected = it.sport
            } else Text(stringResource(R.string.ui_no_more_time_available_for_this_session))
        }
    }
}
