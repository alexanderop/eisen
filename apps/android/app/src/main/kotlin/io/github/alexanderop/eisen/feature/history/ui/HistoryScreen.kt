package io.github.alexanderop.eisen.feature.history.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.core.ui.PeriodNavigation
import io.github.alexanderop.eisen.core.ui.ActionIcon
import io.github.alexanderop.eisen.feature.workout.withSetWeight
import io.github.alexanderop.eisen.feature.workout.weightAt
import io.github.alexanderop.eisen.core.ui.ScreenInset
import io.github.alexanderop.eisen.core.ui.SectionTabs
import io.github.alexanderop.eisen.core.ui.ScreenTitle
import io.github.alexanderop.eisen.feature.workout.MAX_LOGGED_REPS
import io.github.alexanderop.eisen.core.MAX_WEIGHT
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.feature.workout.ExerciseLog
import io.github.alexanderop.eisen.feature.workout.Workout
import io.github.alexanderop.eisen.feature.timer.ACTIVITIES
import io.github.alexanderop.eisen.app.elm.HistoryView
import io.github.alexanderop.eisen.feature.progress.ui.ProgressScreen
import io.github.alexanderop.eisen.feature.progress.ui.WeightScreen
import io.github.alexanderop.eisen.feature.progress.ui.WeeklyProgress
import io.github.alexanderop.eisen.app.elm.progressWeek
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.FlowRow
import io.github.alexanderop.eisen.core.ui.largeText
import io.github.alexanderop.eisen.feature.share.ui.ShareRecapSheet
import io.github.alexanderop.eisen.app.elm.RecapPeriod
import io.github.alexanderop.eisen.app.elm.recap
import io.github.alexanderop.eisen.app.elm.today
import io.github.alexanderop.eisen.core.ui.ChoiceGroup
import io.github.alexanderop.eisen.feature.awards.ui.MedalsView
import androidx.compose.foundation.layout.size
import io.github.alexanderop.eisen.app.elm.CalorieSession
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.feature.workout.HOLD_STEP_SECONDS
import io.github.alexanderop.eisen.feature.workout.MAX_HELD_SECONDS
import io.github.alexanderop.eisen.core.holdText
import io.github.alexanderop.eisen.feature.workout.nextReps
import io.github.alexanderop.eisen.feature.workout.rirOf
import io.github.alexanderop.eisen.feature.workout.rirText
import io.github.alexanderop.eisen.feature.workout.withReps
import io.github.alexanderop.eisen.core.stepFor
import io.github.alexanderop.eisen.core.typedWeightSnap
import io.github.alexanderop.eisen.core.ui.AddedWeightStepper
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Haptic
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.IntStepper
import io.github.alexanderop.eisen.core.ui.SetButton
import io.github.alexanderop.eisen.core.ui.SetState
import io.github.alexanderop.eisen.core.ui.Stepper
import io.github.alexanderop.eisen.core.ui.fmt
import io.github.alexanderop.eisen.core.ui.fmtLoad
import io.github.alexanderop.eisen.core.ui.formatDate
import io.github.alexanderop.eisen.core.ui.pathIcon
import io.github.alexanderop.eisen.core.ui.rememberHaptics
import io.github.alexanderop.eisen.feature.workout.ui.setDescription
import kotlinx.coroutines.launch
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState

internal val ShareIcon = pathIcon(
    "Share",
    "M15 5a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
    "M3 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
    "M15 19a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
    "M8.59 13.51 15.42 17.49",
    "M15.41 6.51 8.59 10.49",
)
private val MedalIcon = pathIcon("Medal", "M4 3h6l4 7M20 3h-6l-4 7", "M6 15a6 6 0 1 0 12 0a6 6 0 1 0-12 0", "m10 15 1.5 1.5L14 14")

@Composable
fun HistoryScreen(model: Model, dispatch: (Msg) -> Unit, calories: @Composable (CalorieSession) -> Unit) {
    var sharing by rememberSaveable { mutableStateOf(false) }
    var period by rememberSaveable { mutableStateOf(RecapPeriod.WEEK) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var weekOffset by rememberSaveable { mutableIntStateOf(0) }
    val weekly = model.nav.history in listOf(HistoryView.OVERVIEW, HistoryView.ACTIVITIES, HistoryView.STRENGTH)
    val selectedPeriod = if (weekly && !sharing) RecapPeriod.WEEK else period
    val selectedOffset = if (selectedPeriod == RecapPeriod.WEEK) weekOffset else offset
    val report = remember(model.state, today(model), model.zone, selectedPeriod, selectedOffset) {
        recap(model, selectedPeriod, selectedOffset)
    }
    fun shift(delta: Int) {
        if (period == RecapPeriod.WEEK) weekOffset += delta else offset += delta
    }
    val picker: @Composable () -> Unit = {
        ChoiceGroup(RecapPeriod.entries, period, { it.label }, {
            period = it
            offset = 0
        })
        PeriodNavigation(period.label.lowercase(), report.range.title, selectedOffset < 0, ::shift)
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = ScreenInset, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScreenTitle(stringResource(R.string.shared_progress), Modifier.weight(1f))
            ActionIcon(
                MedalIcon,
                stringResource(R.string.ui_medals),
                onClick = { dispatch(Msg.Nav.OpenMedals) },
                tint = if (model.nav.history == HistoryView.MEDALS) EisenColors.Primary else EisenColors.Foreground,
            )
            ActionIcon(
                ShareIcon,
                stringResource(R.string.shared_share_recap),
                onClick = {
                    if (weekly) period = RecapPeriod.WEEK
                    sharing = true
                },
            )
        }
        ViewSwitch(model.nav.history) { dispatch(Msg.Nav.ShowHistory(it)) }
        when (model.nav.history) {
            HistoryView.LOG -> HistoryLog(model, dispatch, weekOffset, calories)
            HistoryView.PROGRESS -> ProgressScreen(model, dispatch, report, picker)
            HistoryView.STRENGTH, HistoryView.ACTIVITIES, HistoryView.OVERVIEW -> {
                val week = remember(model.state, today(model), model.zone, weekOffset) {
                    progressWeek(model, if (selectedPeriod == RecapPeriod.WEEK) report else recap(model, RecapPeriod.WEEK, weekOffset))
                }
                WeeklyProgress(model, dispatch, week, weekOffset) { weekOffset = it }
            }
            HistoryView.WEIGHT -> WeightScreen(model, dispatch, report, picker)
            HistoryView.MEDALS -> MedalsView(model)
        }
    }
    if (sharing) ShareRecapSheet(report, picker) { sharing = false }
}

@Composable
private fun ViewSwitch(view: HistoryView, onChange: (HistoryView) -> Unit) {
    val views = listOf(
        HistoryView.OVERVIEW to stringResource(R.string.ui_overview),
        HistoryView.STRENGTH to stringResource(R.string.shared_strength),
        HistoryView.ACTIVITIES to stringResource(R.string.ui_activities),
        HistoryView.WEIGHT to stringResource(R.string.ui_body),
        HistoryView.LOG to stringResource(R.string.ui_history),
    )
    val tab = if (view == HistoryView.PROGRESS) HistoryView.LOG else view
    if (tab == HistoryView.MEDALS) {
        TextButton(onClick = { onChange(HistoryView.OVERVIEW) }) {
            Icon(Icons.ChevronLeft, null)
            Text(stringResource(R.string.ui_overview))
        }
    } else if (largeText()) {
        FlowRow(Modifier.padding(horizontal = ScreenInset), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((value, label) in views) {
                FilterChip(selected = value == tab, onClick = { onChange(value) }, label = { Text(label) })
            }
        }
    } else SectionTabs(views, tab, onChange)
    // The log scrolls its switch away with the list. The summary keeps it above its own scrolling page.
    if (view == HistoryView.PROGRESS) LogSwitch(view, onChange, Modifier.padding(horizontal = ScreenInset).padding(bottom = 8.dp))
}

@Composable
internal fun LogSwitch(view: HistoryView, onChange: (HistoryView) -> Unit, modifier: Modifier = Modifier) {
    ChoiceGroup(
        listOf(HistoryView.LOG, HistoryView.PROGRESS), view,
        { if (it == HistoryView.LOG) "Training log" else "Summary" }, onChange, modifier,
    )
}

private fun setState(log: ExerciseLog, reps: Int?): SetState = when {
    reps == null -> SetState.EMPTY
    log.targetReps != null && reps < log.targetReps -> SetState.MISSED
    else -> SetState.DONE
}

/** A copy of the workout being corrected. Nothing changes until it is saved. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditSheet(draft: Workout, onChange: (Workout) -> Unit, onSave: () -> Unit, onClose: () -> Unit) {
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    fun closeThen(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { action() }
    }
    fun editLog(index: Int, change: (ExerciseLog) -> ExerciseLog) =
        onChange(draft.copy(exercises = draft.exercises.mapIndexed { at, log -> if (at == index) change(log) else log }))
    fun setReps(index: Int, setIndex: Int, reps: Int?) = editLog(index) { withReps(it, setIndex, reps) }

    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Edit ${draft.name}",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            ActionIcon(Icons.Close, stringResource(R.string.shared_close), onClick = { closeThen(onClose) })
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "${formatDate(draft.startedAt)}. This corrects the log. Your next weights stay as they are.",
                fontSize = 13.sp,
                color = EisenColors.MutedForeground,
            )
            draft.exercises.forEachIndexed { index, log ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(color = EisenColors.Border)
                    if (remember(draft.id, log.id) { log.setWeights.isNotEmpty() }) {
                        Text(log.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        log.sets.forEachIndexed { at, count ->
                            if (count != null) Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Set ${at + 1}", Modifier.weight(1f))
                                Stepper(
                                    value = log.weightAt(at),
                                    onValueChange = { weight -> editLog(index) { it.withSetWeight(at, weight) } },
                                    step = stepFor(log.equipment, draft.unit),
                                    label = "${log.name} set ${at + 1} weight",
                                    max = MAX_WEIGHT,
                                    format = { fmtLoad(log.equipment, it, draft.unit) },
                                    snap = typedWeightSnap(log.equipment, draft.unit),
                                )
                            }
                        }
                    } else Row(verticalAlignment = Alignment.CenterVertically) {
                        if (log.equipment == Equipment.BODYWEIGHT) {
                            Column(Modifier.weight(1f)) {
                                Text(log.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(stringResource(R.string.shared_added_weight), fontSize = 13.sp, color = EisenColors.MutedForeground)
                            }
                            AddedWeightStepper(
                                value = log.weight,
                                onValueChange = { weight -> editLog(index) { it.copy(weight = weight) } },
                                unit = draft.unit,
                                label = "${log.name} added weight",
                            )
                        } else {
                            Text(log.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            val step = stepFor(log.equipment, draft.unit)
                            Stepper(
                                value = log.weight,
                                onValueChange = { weight -> editLog(index) { it.copy(weight = weight) } },
                                step = step,
                                min = step,
                                max = MAX_WEIGHT,
                                label = "${log.name} weight",
                                format = { fmt(it, draft.unit) },
                                snap = typedWeightSnap(log.equipment, draft.unit),
                            )
                        }
                    }
                    val target = log.targetReps
                    if (log.timed) {
                        // A hold is corrected in seconds, five at a time. 0 is a set that was not done.
                        log.sets.forEachIndexed { setIndex, seconds ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Set ${setIndex + 1}", color = EisenColors.MutedForeground, modifier = Modifier.weight(1f))
                                IntStepper(
                                    value = seconds ?: 0,
                                    onValueChange = { setReps(index, setIndex, if (it == 0) null else it) },
                                    label = "${log.name} set ${setIndex + 1} seconds held",
                                    step = HOLD_STEP_SECONDS,
                                    max = MAX_HELD_SECONDS,
                                    format = { if (it == 0) "–" else holdText(it) },
                                    snap = 1,
                                    typedSuffix = "s",
                                )
                            }
                        }
                    } else if (target != null) {
                        for (row in log.sets.indices.chunked(5)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                for (setIndex in row) {
                                    val reps = log.sets[setIndex]
                                    SetButton(
                                        text = (reps ?: target).toString(),
                                        state = setState(log, reps),
                                        onClick = {
                                            setReps(index, setIndex, nextReps(reps, target))
                                            haptics.perform(Haptic.TAP)
                                        },
                                        description = "${log.name} set ${setIndex + 1}: ${setDescription(log, reps, rirOf(log, setIndex))}",
                                        modifier = Modifier.weight(1f),
                                        badge = rirOf(log, setIndex)?.let(::rirText),
                                    )
                                }
                                // Keeps a short last row on the same grid as the full rows above it.
                                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    } else {
                        log.sets.forEachIndexed { setIndex, reps ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Set ${setIndex + 1}", color = EisenColors.MutedForeground, modifier = Modifier.weight(1f))
                                IntStepper(
                                    value = reps ?: 0,
                                    onValueChange = { setReps(index, setIndex, if (it == 0) null else it) },
                                    label = "${log.name} set ${setIndex + 1} reps",
                                    max = MAX_LOGGED_REPS,
                                    format = { if (it == 0) "–" else it.toString() },
                                )
                            }
                        }
                    }
                }
            }
            Button(onClick = { closeThen(onSave) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.shared_save_changes), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            FilledTonalButton(
                onClick = { closeThen(onClose) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = EisenColors.Muted, contentColor = EisenColors.Foreground),
            ) {
                Text(stringResource(R.string.shared_cancel), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}
