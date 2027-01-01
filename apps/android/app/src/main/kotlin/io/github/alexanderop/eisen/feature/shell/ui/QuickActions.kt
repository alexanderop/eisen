package io.github.alexanderop.eisen.feature.shell.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import io.github.alexanderop.eisen.app.elm.todayView
import io.github.alexanderop.eisen.app.elm.TodayMoment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.WorkoutEvent
import io.github.alexanderop.eisen.app.elm.findExercise
import io.github.alexanderop.eisen.app.elm.habitDoneToday
import io.github.alexanderop.eisen.app.elm.habitsToday
import io.github.alexanderop.eisen.app.elm.nextRoutine
import io.github.alexanderop.eisen.app.elm.today
import io.github.alexanderop.eisen.core.ui.ActionIcon
import io.github.alexanderop.eisen.core.ui.EisenCard
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.largeText
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState
import io.github.alexanderop.eisen.core.ui.sportIcon
import io.github.alexanderop.eisen.app.elm.weighedToday
import io.github.alexanderop.eisen.feature.progress.ui.StepEntry
import io.github.alexanderop.eisen.feature.home.ui.CardioChoice

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickActions(model: Model, dispatch: (Msg) -> Unit, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.Center) {
        ActionIcon(
            Icons.Plus,
            stringResource(R.string.ui_quick_actions),
            onClick = { open = true },
            button = Modifier.size(56.dp),
            glyph = Modifier.size(32.dp),
            tint = EisenColors.OnPrimary,
            container = EisenColors.Primary,
        )
    }
    var logSteps by rememberSaveable { mutableStateOf(false) }
    if (logSteps) StepEntry(model, today(model), dispatch) { logSteps = false }
    if (!open) return

    ModalBottomSheet(onDismissRequest = { open = false }, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            val close = { open = false }
            val live = model.liveMinimised
            val active = model.state.active != null
            // A running session leads: getting back to it is why the sheet is open.
            if (live) Action(Icons.Resume, stringResource(R.string.shared_resume_session)) {
                close()
                dispatch(Msg.Live.Return)
            } else if (active) Action(Icons.Resume, stringResource(R.string.shared_resume_workout)) {
                close()
                dispatch(Msg.Nav.OpenWorkout)
            }
            GroupLabel(stringResource(R.string.shared_log))
            LogTiles(logTargets(model, dispatch) { logSteps = true }, close)
            // A row, because its name is too long for a tile in German. Not on the Habits page, which it opens.
            if (!model.habitsOpen) {
                val due = habitsToday(model)
                val progress = when {
                    model.state.habits.isEmpty() -> stringResource(R.string.habit_add_first)
                    due.isEmpty() -> stringResource(R.string.habit_nothing_planned)
                    else -> stringResource(R.string.habit_progress, due.count { habitDoneToday(model, it) }, due.size)
                }
                Action(Icons.Habits, stringResource(R.string.habit_title), progress) {
                    close()
                    dispatch(Msg.Habits.Open)
                }
            }
            if (!live) {
                GroupLabel(stringResource(R.string.shared_train))
                if (!active) {
                    StartNext(model, dispatch, close)
                    Action(Icons.Workouts, stringResource(R.string.shared_start_empty_workout)) {
                        close()
                        dispatch(Msg.Routines.PickFirst(true))
                    }
                }
                Action(Icons.Activity, stringResource(R.string.shared_log_activity)) {
                    close()
                    dispatch(Msg.Activities.Open)
                }
            }
        }
    }
}

/** Today's planned visit, or the next routine when the plan has none. */
@Composable
private fun StartNext(model: Model, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val today = todayView(model)
    val visit = today.visit
    val option = visit?.option
    val routine = nextRoutine(model)
    when {
        visit != null && option?.target?.cardio != null && option.target.cardio.chosen == null -> {
            Column(Modifier.padding(horizontal = 20.dp)) {
                CardioChoice(visit.occurrence, dispatch, close)
            }
        }
        visit != null && option != null -> {
            val ready = today.moment == TodayMoment.READY && option.target.cardio == null
            val verb = if (option.target.strength || ready) stringResource(R.string.shared_start) else stringResource(R.string.ui_open)
            Action(Icons.Workouts, "$verb ${option.title}") {
                close()
                dispatch(Msg.Planning.Start(visit.occurrence, directly = ready))
            }
        }
        routine.slots.any { findExercise(model, it.exerciseId) != null } ->
            Action(Icons.Workouts, stringResource(R.string.shared_start_named_workout, routine.name)) {
                close()
                dispatch(Msg.Workout(WorkoutEvent.Start))
            }
    }
}

/** Something to log. The tile shows the short [label]. [action] is its full name, for a screen reader and for a row. */
private class LogTarget(val icon: ImageVector, val label: Int, val action: Int, val open: () -> Unit)

private fun logTargets(model: Model, dispatch: (Msg) -> Unit, steps: () -> Unit) = listOf(
    LogTarget(Icons.Food, R.string.shared_food, R.string.shared_log_food) { dispatch(Msg.Food.OpenAdd) },
    LogTarget(Icons.Scale, R.string.shared_weight, if (weighedToday(model)) R.string.shared_update_weight else R.string.shared_log_weight) {
        dispatch(Msg.Weight.Open())
    },
    LogTarget(sportIcon("Walking"), R.string.ui_steps, R.string.ui_log_steps, steps),
)

/** One tile each, side by side. Large text gets full rows, where the words fit. */
@Composable
private fun LogTiles(targets: List<LogTarget>, close: () -> Unit) {
    if (largeText()) {
        for (target in targets) Action(target.icon, stringResource(target.action)) {
            close()
            target.open()
        }
        return
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (target in targets) {
            val action = stringResource(target.action)
            EisenCard(
                Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = action },
                onClick = {
                    close()
                    target.open()
                },
            ) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 80.dp).padding(horizontal = 4.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(target.icon, null, tint = EisenColors.Primary)
                    Text(stringResource(target.label), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(text, Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium, color = EisenColors.MutedForeground)
}

@Composable
private fun Action(icon: ImageVector, label: String, detail: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = EisenColors.Primary)
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = EisenColors.Foreground)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
        }
        Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
    }
}
