package io.github.alexanderop.eisen.feature.shell.ui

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
import io.github.alexanderop.eisen.core.ui.ActionIcon
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Icons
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
            "Quick actions",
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
            Text("Quick actions", Modifier.padding(horizontal = 20.dp, vertical = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            if (model.liveMinimised) {
                Action(Icons.Resume, "Resume session") {
                    open = false
                    dispatch(Msg.Live.Return)
                }
            } else {
                val active = model.state.active != null
                val today = todayView(model)
                val visit = today.visit
                val option = visit?.option
                val routine = nextRoutine(model)
                when {
                    active -> Action(Icons.Resume, "Resume workout") {
                        open = false
                        dispatch(Msg.Nav.OpenWorkout)
                    }
                    visit != null && option?.target?.cardio != null && option.target.cardio.chosen == null -> {
                        Column(Modifier.padding(horizontal = 20.dp)) {
                            CardioChoice(visit.occurrence, dispatch) { open = false }
                        }
                    }
                    visit != null && option != null -> {
                        val ready = today.moment == TodayMoment.READY && option.target.cardio == null
                        val verb = if (option.target.strength || ready) "Start" else "Open"
                        Action(Icons.Workouts, "$verb ${option.title}") {
                            open = false
                            dispatch(Msg.Planning.Start(visit.occurrence, directly = ready))
                        }
                    }
                    routine.slots.any { findExercise(model, it.exerciseId) != null } ->
                        Action(Icons.Workouts, "Start ${routine.name}") {
                            open = false
                            dispatch(Msg.Workout(WorkoutEvent.Start))
                        }
                }
                if (!active) Action(Icons.Workouts, "Start empty workout") {
                    open = false
                    dispatch(Msg.Routines.PickFirst(true))
                }
                if (!active) Action(Icons.Plan, "Plan a session") {
                    open = false
                    dispatch(Msg.Activities.Plan)
                }
                Action(Icons.Activity, "Log activity") {
                    open = false
                    dispatch(Msg.Activities.Open)
                }
                Action(Icons.Timer, "Choose timer") {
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
