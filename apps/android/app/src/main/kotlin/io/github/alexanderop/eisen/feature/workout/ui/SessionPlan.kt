package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.holdText
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

@Composable
internal fun SessionVoice(model: Model, dispatch: (Msg) -> Unit, preview: Boolean = false) {
    val enabled = sessionVoice(model)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = enabled, onClick = { dispatch(Msg.Live.Voice(!enabled)) },
            label = { Text(if (enabled) stringResource(R.string.ui_voice_on) else stringResource(R.string.ui_voice_off)) })
        if (preview) TextButton(onClick = { dispatch(Msg.Timer.PlaySample) }) { Text(stringResource(R.string.ui_preview_cue)) }
    }
}

@Composable
internal fun SessionTimerSheet(
    block: ActivityBlock, model: Model, dispatch: (Msg) -> Unit, available: Int,
    action: String, onClose: () -> Unit, apply: (ActivityBlock) -> Unit,
) {
    val boxing = block.sport.equals("Boxing", true)
    val initial = block.tabata ?: SessionTabata(coach = boxing)
    var countdown by rememberSaveable { mutableStateOf(block.tabata == null && resolvedMode(block) == TrainingMode.COUNTDOWN) }
    var minutes by rememberSaveable { mutableIntStateOf(block.minutes) }
    var rounds by rememberSaveable { mutableIntStateOf(initial.rounds) }
    var intervals by rememberSaveable { mutableIntStateOf(initial.intervals) }
    var work by rememberSaveable { mutableIntStateOf(initial.work) }
    var rest by rememberSaveable { mutableIntStateOf(initial.rest) }
    var coach by rememberSaveable { mutableStateOf(initial.coach) }
    var adjusting by rememberSaveable { mutableStateOf(false) }
    val timer = SessionTabata(work, rest, intervals, rounds, coach)
    val result = if (countdown) block.countdown(minutes) else block.withTabata(timer)
    val presets = remember(model.state.timerPresets, boxing) {
        buildList {
            addAll(sessionPresets(model))
            if (boxing) add(SessionPreset("Boxing Tabata", boxingTabata))
            add(SessionPreset("Short Tabata", SessionTabata(intervals = 3)))
            add(SessionPreset("Classic Tabata", SessionTabata()))
            add(SessionPreset("Rope intervals", SessionTabata(30, 15, 4)))
        }
    }
    WorkoutSheet("${block.sport} timer", onClose) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(activityDuration(result.durationSeconds), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            SessionVoice(model, dispatch)
        }
        if (!adjusting) Column(Modifier.selectableGroup()) {
            val chosen = presets.indexOfFirst { it.timer.copy(coach = coach) == timer }
            presets.forEachIndexed { index, item ->
                val t = item.timer
                val summary = "${t.intervals} × ${holdText(t.work)} / ${holdText(t.rest)}"
                TimerOption(item.name, if (t.rounds > 1) "${counted(t.rounds, "round")} · $summary" else summary,
                    t.seconds, !countdown && chosen == index) {
                    countdown = false
                    rounds = t.rounds
                    intervals = t.intervals
                    work = t.work
                    rest = t.rest
                }
            }
            TimerOption("Countdown", "Steady pace", minutes * 60, countdown) { countdown = true }
        }
        if (countdown) {
            TimeField("Minutes", minutes, 1, MAX_ACTIVITY_MINUTES) { minutes = it }
        } else {
            if (boxing) FilterChip(selected = coach, onClick = { coach = !coach },
                label = { Text(if (coach) stringResource(R.string.ui_boxing_calls_on) else stringResource(R.string.ui_boxing_calls_off)) })
            Text("$rounds × ${holdText(timer.roundSeconds)} including 10s to get ready each round. No rest after the final interval.",
                style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
            TextButton(onClick = { adjusting = !adjusting }) { Text(if (adjusting) stringResource(R.string.ui_show_presets) else stringResource(R.string.ui_adjust_intervals)) }
            if (adjusting) {
                TimeField("Rounds", rounds, 1, 6) { rounds = it }
                TimeField("Intervals per round", intervals, 1, 60) { intervals = it }
                DurationRow(Modifier.fillMaxWidth()) { editing ->
                    SecondsWheel("Work", work, timerWheelSeconds(5, 3600, work), 48.dp, Modifier.weight(1f), editing) { work = it }
                    SecondsWheel("Rest", rest, timerWheelSeconds(5, 600, rest), 48.dp, Modifier.weight(1f), editing) { rest = it }
                }
            }
        }
        val fits = result.durationSeconds <= available
        if (!fits) Text("Only ${activityDuration(available)} left in this session.", color = EisenColors.Warn)
        Button(onClick = { apply(result) }, enabled = fits, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text(action) }
    }
}

@Composable
private fun TimerOption(name: String, details: String, seconds: Int, selected: Boolean, choose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(if (selected) EisenColors.Primary.copy(alpha = .09f) else Color.Transparent, MaterialTheme.shapes.medium)
            .selectable(selected, role = Role.RadioButton, onClick = choose).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null)
        Column(Modifier.weight(1f)) {
            Text(name, fontWeight = FontWeight.Bold, color = if (selected) EisenColors.Primary else EisenColors.Foreground)
            Text(details, style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
        }
        Text(holdText(seconds))
    }
}

@Composable
internal fun TimeField(title: String, value: Int, min: Int, max: Int, step: Int = 1, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        IntStepper(value, onChange, title, min = min, max = max, step = step, snap = 1)
    }
}

@Composable
internal fun PlanRow(block: ActivityBlock, reviewing: Boolean, details: () -> Unit, duration: () -> Unit, timer: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().background(EisenColors.Muted.copy(alpha = .65f), MaterialTheme.shapes.large)
        .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StepBadge(block)
        Column(Modifier.weight(1f).heightIn(min = 56.dp).clickable(role = Role.Button, onClick = details), verticalArrangement = Arrangement.Center) {
            Text(sportLabel(block.sport), style = MaterialTheme.typography.titleMedium, color = EisenColors.Foreground)
            Text(block.metricSummary().ifEmpty { block.guide?.summary() ?: block.tabata?.summary() ?: "Details · ${resolvedMode(block).label}" },
                style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
        }
        if (timer != null) ActionIcon(Icons.Timer, stringResource(R.string.ui_timer_sport, sportLabel(block.sport)), onClick = timer, tint = EisenColors.Primary)
        FilledTonalButton(onClick = duration) { Text(if (reviewing) activityDuration(block.durationSeconds) else block.planLabel()) }
    }
}
