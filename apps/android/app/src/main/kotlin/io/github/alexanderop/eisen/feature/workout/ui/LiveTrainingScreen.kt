package io.github.alexanderop.eisen.feature.workout.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.LiveGuide
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.core.holdText
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.sportIcon
import io.github.alexanderop.eisen.core.ui.ProgressTrack
import io.github.alexanderop.eisen.feature.workout.LiveTraining
import io.github.alexanderop.eisen.feature.workout.TrainingMode

@Composable
internal fun TrainingModePicker(mode: TrainingMode, select: (TrainingMode) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TrainingMode.entries.forEach { choice ->
            FilterChip(selected = mode == choice, onClick = { select(choice) }, label = { Text(choice.label) })
        }
    }
}

@Composable
fun LiveTrainingScreen(model: Model, live: LiveTraining, dispatch: (Msg) -> Unit) {
    Surface(color = EisenColors.Background, contentColor = EisenColors.Foreground) {
        LiveTrainingContent(model, live, dispatch)
    }
}

@Composable
private fun LiveTrainingContent(model: Model, live: LiveTraining, dispatch: (Msg) -> Unit) {
    var discard by rememberSaveable { mutableStateOf(false) }
    BackHandler { discard = true }
    val elapsed = live.elapsed(model.now)
    val recorded = elapsed >= 1000 || live.sets.isNotEmpty()
    val over = live.over(model.now)
    val paused = live.pausedAt != null
    val last = live.last(model.now)
    val guide = remember(live.startedAt, live.index) { LiveGuide(model, live) }
    val phase = if (live.countsUp || over) null else guide.phase(elapsed)
    val tint = when {
        paused -> EisenColors.MutedForeground
        phase?.label?.startsWith("Rest") == true -> EisenColors.Rest
        else -> EisenColors.Primary
    }
    val seconds = if (live.countsUp) elapsed / 1000 else (live.limit - elapsed + 999) / 1000
    Column(
        Modifier.fillMaxSize().keepScreenOn()
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Activity ${live.index + 1} of ${live.plan.size}", Modifier.weight(1f), color = EisenColors.MutedForeground)
            TextButton(onClick = { discard = true }) { Text("End training") }
        }
        ProgressTrack((live.index + elapsed.toFloat() / live.limit) / live.plan.size, tint, Modifier.fillMaxWidth())
        key(live.index) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                Icon(sportIcon(live.current.sport), contentDescription = null, Modifier.size(56.dp), tint = tint)
                Text(live.current.sport, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                val label = when {
                    over -> "Activity complete"
                    paused -> "Paused"
                    else -> phase?.label ?: live.mode.label
                }
                Text(label, color = tint, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text(
                    holdText(phase?.left ?: seconds.toInt()), Modifier.fillMaxWidth(),
                    autoSize = TextAutoSize.StepBased(minFontSize = 26.sp, maxFontSize = 104.sp),
                    maxLines = 1, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, color = tint,
                )
                phase?.call?.let { Text(it, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center) }
                val time = when {
                    live.countsUp -> "Elapsed · ${live.current.minutes} min planned"
                    phase?.left != null -> "${holdText(seconds.toInt())} left in activity"
                    else -> "Remaining"
                }
                Text(time, color = EisenColors.MutedForeground)
                if (live.mode == TrainingMode.STRENGTH) {
                    StrengthSets(live.sets, model.state.settings.unit) { dispatch(Msg.Live.Sets(it)) }
                }
                if (!last) {
                    val next = live.plan[live.index + 1]
                    Text("Up next · ${next.sport} · ${next.minutes} min", textAlign = TextAlign.Center)
                }
            }
        }
        Button(
            onClick = { dispatch(Msg.Live.Next) },
            enabled = recorded,
            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
        ) { Text(if (last) "Review session" else "Next activity", style = MaterialTheme.typography.titleLarge) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!over) {
                FilledTonalButton(
                    onClick = { dispatch(if (paused) Msg.Live.Resume else Msg.Live.Pause) },
                    modifier = Modifier.weight(1f),
                ) { Text(if (paused) "Resume" else "Pause") }
            }
            if (!last && live.sets.isEmpty()) {
                OutlinedButton(onClick = { dispatch(Msg.Live.Skip) }, modifier = Modifier.weight(1f)) { Text("Skip activity") }
            }
        }
    }

    if (discard) {
        AlertDialog(
            onDismissRequest = { discard = false },
            title = { Text("End training?") },
            text = { Text("Review the time you trained, or discard the entire session.") },
            confirmButton = {
                TextButton(onClick = { dispatch(Msg.Live.Finish) }, enabled = recorded || live.done.isNotEmpty()) { Text("Review now") }
            },
            dismissButton = {
                TextButton(onClick = { dispatch(Msg.Live.Discard) }) { Text("Discard session", color = EisenColors.Destructive) }
            },
        )
    }
}
