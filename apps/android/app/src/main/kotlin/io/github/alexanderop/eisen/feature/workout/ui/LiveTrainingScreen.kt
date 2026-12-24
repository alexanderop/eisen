package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.app.elm.liveBenchmark
import io.github.alexanderop.eisen.app.elm.benchmarkHistory
import io.github.alexanderop.eisen.app.elm.reference
import io.github.alexanderop.eisen.core.ui.ActionIcon
import io.github.alexanderop.eisen.core.ui.SessionArt
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.ProgressRing
import io.github.alexanderop.eisen.core.ui.formatClock
import io.github.alexanderop.eisen.feature.workout.activityDuration
import io.github.alexanderop.eisen.feature.workout.durationSeconds
import io.github.alexanderop.eisen.feature.workout.resolvedMode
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
    // Clock corrections can move startedAt without changing the current activity.
    key(live.seed, live.index) { LiveTrainingContent(model, live, dispatch) }
}

@Composable
private fun LiveTrainingContent(model: Model, live: LiveTraining, dispatch: (Msg) -> Unit) {
    var queue by rememberSaveable(live.index) { mutableStateOf<QueueSheet?>(null) }
    var discard by rememberSaveable { mutableStateOf(false) }
    BackHandler { discard = true }
    val elapsed = live.elapsed(model.now)
    val recorded = elapsed >= 1000 || live.sets.isNotEmpty()
    val over = live.over(model.now)
    val paused = live.pausedAt != null
    val last = live.last(model.now)
    val guide = remember(live.startedAt, live.index, live.voice, live.seed) { LiveGuide(model, live) }
    val phase = if (live.countsUp || over) null else guide.phase(elapsed)
    val tint = when {
        paused -> EisenColors.MutedForeground
        phase?.label?.startsWith("Rest") == true -> EisenColors.Rest
        else -> EisenColors.Primary
    }
    val seconds = if (live.countsUp) elapsed / 1000 else (live.limit - elapsed + 999) / 1000
    val next = live.plan.getOrNull(live.index + 1)?.takeUnless { last }
    val room = roomForActivity(live, model.now)
    val total = live.done.sumOf { it.durationSeconds } + (elapsed / 1000).toInt()
    val plan = remember(live.current, live.completedRounds, live.exerciseSplits.size) { liveBenchmark(live) }
    val frame = Modifier.fillMaxSize().keepScreenOn().windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 16.dp, vertical = 6.dp)
    if (plan != null && !over) {
        val reference = remember(plan) { plan.reference(benchmarkHistory(model.state), live.paceTarget) }
        if (live.exerciseSplits.size == plan.steps) {
            Column(frame.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${plan.name} · ${formatClock((elapsed / 1000).toInt())}", style = MaterialTheme.typography.headlineLarge)
                TextButton(onClick = { dispatch(Msg.Live.Round(-1)) }) { Text("Not finished? Undo") }
                Button(onClick = { dispatch(Msg.Live.Next) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (next == null) "Review session" else "Start ${next.sport}")
                }
                SplitReview(plan, live.exerciseSplits, reference, live.paceTarget, (elapsed / 1000).toInt())
            }
        } else {
            BenchmarkRun(plan, live.exerciseSplits, elapsed, (live.limit / 1000).toInt(), live.paceTarget, reference, paused,
                onStep = { dispatch(Msg.Live.Round(1)) }, undo = { dispatch(Msg.Live.Round(-1)) },
                pause = { dispatch(if (paused) Msg.Live.Resume else Msg.Live.Pause) }, modifier = frame,
                leading = { ActionIcon(Icons.ChevronDown, "Return to Today", onClick = { dispatch(Msg.Live.Minimise) }) },
                trailing = { ActionIcon(Icons.Settings, "Session options", onClick = { discard = true }) })
        }
    } else Column(
        Modifier.fillMaxSize().keepScreenOn().windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionIcon(Icons.ChevronDown, "Return to Today", onClick = { dispatch(Msg.Live.Minimise) })
            Text("Activity ${live.index + 1} of ${live.plan.size}", Modifier.weight(1f), color = EisenColors.MutedForeground)
            Text(formatClock(total), fontWeight = FontWeight.Bold)
            TextButton(onClick = { discard = true }) { Text("End training") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (live.plan.size <= 16) live.plan.indices.forEach { index ->
                ProgressTrack((live.index - index + elapsed.toFloat() / live.limit).coerceIn(0f, 1f),
                    if (index == live.index) tint else EisenColors.Primary, Modifier.weight(1f), 4.dp, animate = false)
            } else ProgressTrack((live.index + elapsed.toFloat() / live.limit) / live.plan.size, tint, Modifier.fillMaxWidth(), animate = false)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { queue = QueueSheet.PLAN }) {
                Icon(Icons.History, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Session plan")
            }
            Spacer(Modifier.weight(1f))
            if (!over && live.mode != TrainingMode.STRENGTH) SessionVoice(model, dispatch)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            ) {
                if (over) {
                    Text("${live.current.sport} finished · ${activityDuration((elapsed / 1000).toInt())}", color = EisenColors.Primary)
                    if (next != null) {
                        SessionArt(listOf(next.sport), Modifier.fillMaxWidth().height(126.dp))
                        Text("Up next · ${next.sport}", style = MaterialTheme.typography.headlineMedium)
                        Text(next.guide?.summary() ?: next.tabata?.summary() ?: activityDuration(next.durationSeconds), color = EisenColors.MutedForeground)
                        if (next.guide == null && resolvedMode(next) != TrainingMode.STRENGTH) Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { queue = QueueSheet.NEXT }) { Text("Edit timer") }
                            SessionVoice(model, dispatch)
                        }
                    } else {
                        Text("Plan complete", style = MaterialTheme.typography.headlineLarge)
                        if (room >= rope(model).durationSeconds) {
                            Text("Keep going", color = EisenColors.Primary)
                            ExtraRope(model, true, { queue = QueueSheet.ROPE }) { dispatch(Msg.Live.Add(it, start = true)) }
                        }
                    }
                } else {
                    Text(live.current.sport, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    phase?.detail?.let { Text(it, color = EisenColors.MutedForeground, textAlign = TextAlign.Center) }
                    val label = if (paused) "Paused" else phase?.label ?: live.mode.label
                    val remaining = phase?.progress?.let { 1f - it } ?: (1f - elapsed.toFloat() / live.limit)
                    ProgressRing(remaining, tint, if (live.countsUp) 180.dp else 218.dp, 7.dp, animate = false) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label, color = tint, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                            Text(
                                formatClock(phase?.left ?: seconds.toInt()), Modifier.fillMaxWidth(),
                                autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 60.sp),
                                maxLines = 1, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                            )
                        }
                    }
                    val tabata = live.current.tabata
                    if (tabata != null) {
                        Row(Modifier.fillMaxWidth(.85f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(tabata.intervals) { index ->
                                val fill = if (index < (phase?.interval ?: 0)) tint else EisenColors.Muted
                                Box(Modifier.weight(1f).height(8.dp).background(fill, MaterialTheme.shapes.extraSmall))
                            }
                        }
                        Text("${tabata.work}s work / ${tabata.rest}s rest", color = EisenColors.MutedForeground)
                    }
                    if (tabata?.coach == true || phase?.call != null) {
                        Text(phase?.call.orEmpty(), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    }
                    if (live.countsUp && live.current.guide == null) Text("Elapsed · ${live.current.minutes} min planned", color = EisenColors.MutedForeground)
                    else if (phase?.left != null) Text("${formatClock(seconds.toInt())} left in activity", color = EisenColors.MutedForeground)
                    live.current.guide?.let { plan ->
                        val round = live.completedRounds + 1
                        if (plan.countRounds) {
                            Text(if (plan.format == "AMRAP") "Round $round" else "Round $round of ${plan.rounds}",
                                style = MaterialTheme.typography.titleLarge)
                        }
                        plan.scheme.getOrNull(round - 1)?.let { Text("${io.github.alexanderop.eisen.core.counted(it, "rep")} per movement") }
                        if (live.mode != TrainingMode.STRENGTH) plan.lines.forEach { Text(it, style = MaterialTheme.typography.titleMedium) }
                        if (plan.countRounds) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (live.completedRounds > 0) ActionIcon(Icons.Undo, "Undo round", enabled = !paused,
                                    onClick = { dispatch(Msg.Live.Round(-1)) })
                                FilledTonalButton(enabled = recorded && !paused, onClick = { dispatch(Msg.Live.Round(1)) }) {
                                    Text(if (plan.format == "For Time" && round == plan.rounds) "Finish workout" else "Round done")
                                }
                            }
                        }
                    }
                    if (live.mode == TrainingMode.STRENGTH) {
                        StrengthSets(live.sets, model.state.settings.unit, live.current.guide?.lines.orEmpty()) { dispatch(Msg.Live.Sets(it)) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (!over && next != null) Text("Up next · ${next.sport} · ${next.planLabel()}", Modifier.weight(1f))
            else Spacer(Modifier.weight(1f))
            if (room >= 60) TextButton(onClick = { queue = QueueSheet.ADD }) {
                Icon(Icons.Plus, null, Modifier.size(18.dp))
                Text("Add activity")
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!over) FilledTonalButton(
                onClick = { dispatch(if (paused) Msg.Live.Resume else Msg.Live.Pause) },
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) { Text(if (paused) "Resume" else "Pause") }
            Button(
                onClick = { dispatch(Msg.Live.Next) },
                enabled = recorded, modifier = Modifier.weight(if (over) 1f else 1.4f).heightIn(min = 56.dp),
            ) {
                Text(when {
                    next == null -> "Review session"
                    over -> "Start ${next.sport}"
                    else -> "Next activity"
                }, textAlign = TextAlign.Center)
            }
        }
        if (!over && !last && live.sets.isEmpty() && live.completedRounds == 0) TextButton(onClick = { dispatch(Msg.Live.Skip) }) { Text("Skip activity") }
        if (over && next != null) TextButton(onClick = { dispatch(Msg.Live.Finish) }) { Text("Finish here") }
    }
    queue?.let { mode -> key(mode) { SessionQueue(mode, live, model, dispatch) { queue = it } } }

    if (discard) {
        AlertDialog(
            onDismissRequest = { discard = false },
            title = { Text("End training?") },
            text = {
                Column {
                    if (plan != null && !over) {
                        TextButton(onClick = { discard = false; queue = QueueSheet.PLAN }) { Text("Session plan") }
                        if (room >= 60) TextButton(onClick = { discard = false; queue = QueueSheet.ADD }) { Text("Add activity") }
                        SessionVoice(model, dispatch)
                        if (next != null) TextButton(onClick = { discard = false; dispatch(if (recorded) Msg.Live.Next else Msg.Live.Skip) }) {
                            Text(if (recorded) "Next activity" else "Skip activity")
                        }
                    }
                    Text("Review the time you trained, or discard the entire session.")
                }
            },
            confirmButton = {
                TextButton(onClick = { dispatch(Msg.Live.Finish) }, enabled = recorded || live.done.isNotEmpty()) { Text("Review now") }
            },
            dismissButton = {
                TextButton(onClick = { discard = false }) { Text("Keep training") }
                TextButton(onClick = { dispatch(Msg.Live.Discard) }) { Text("Discard session", color = EisenColors.Destructive) }
            },
        )
    }
}
