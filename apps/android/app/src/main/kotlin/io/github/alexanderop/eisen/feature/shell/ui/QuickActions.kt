package io.github.alexanderop.eisen.feature.shell.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Tab
import io.github.alexanderop.eisen.app.elm.TimerPage
import io.github.alexanderop.eisen.app.elm.WorkoutEvent
import io.github.alexanderop.eisen.app.elm.findExercise
import io.github.alexanderop.eisen.app.elm.nextRoutine
import io.github.alexanderop.eisen.app.elm.today
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState
import io.github.alexanderop.eisen.core.ui.sportIcon
import io.github.alexanderop.eisen.app.elm.weighedToday
import io.github.alexanderop.eisen.feature.progress.ui.StepEntry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RowScope.QuickActions(model: Model, dispatch: (Msg) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        if (model.nav.tab == Tab.FOOD) {
            FilledIconButton(onClick = { open = true }, modifier = Modifier.size(48.dp), shape = RoundedCornerShape(16.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = EisenColors.Muted, contentColor = EisenColors.Foreground)) {
                Icon(Icons.Plus, contentDescription = "Quick actions")
            }
        } else FilledIconButton(onClick = { open = true }, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Plus, contentDescription = "Quick actions", modifier = Modifier.size(32.dp))
        }
    }
    var logSteps by rememberSaveable { mutableStateOf(false) }
    if (logSteps) StepEntry(model, today(model), dispatch) { logSteps = false }
    if (!open) return

    ModalBottomSheet(onDismissRequest = { open = false }, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Text("Quick actions", Modifier.padding(horizontal = 20.dp, vertical = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            if (model.liveMinimised) {
                Action(Icons.Timer, "Resume session") {
                    open = false
                    dispatch(Msg.Live.Return)
                }
            } else {
                val active = model.state.active != null
                val ready = active || nextRoutine(model).slots.any { findExercise(model, it.exerciseId) != null }
                Action(Icons.Workouts, if (active) "Resume workout" else "Start workout", enabled = ready) {
                    open = false
                    dispatch(if (active) Msg.Nav.OpenWorkout else Msg.Workout(WorkoutEvent.Start))
                }
                if (!active) Action(Icons.Plus, "Start empty workout") {
                    open = false
                    dispatch(Msg.Routines.PickFirst(true))
                }
                if (!active) Action(Icons.Timer, "Plan a session") {
                    open = false
                    dispatch(Msg.Activities.Plan)
                }
                Action(Icons.Plus, "Log activity") {
                    open = false
                    dispatch(Msg.Activities.Open)
                }
                Action(Icons.Timer, "Start timer") {
                    open = false
                    if (model.nav.tab != Tab.TIMER) dispatch(Msg.Nav.SelectTab(Tab.TIMER))
                    dispatch(Msg.Nav.ShowTimerPage(TimerPage.TIMERS))
                }
            }
            val logged = weighedToday(model)
            Action(Icons.Scale, if (logged) "Update weight" else "Log weight") {
                open = false
                dispatch(Msg.Weight.Open())
            }
            Action(sportIcon("Walking"), "Log steps") {
                open = false
                logSteps = true
            }
            Action(Icons.Food, "Log food") {
                open = false
                dispatch(Msg.Food.OpenAdd)
            }
        }
    }
}

@Composable
private fun Action(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (enabled) EisenColors.Primary else EisenColors.MutedForeground)
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = if (enabled) EisenColors.Foreground else EisenColors.MutedForeground)
        Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
    }
}
