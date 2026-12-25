package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.PaceTarget
import io.github.alexanderop.eisen.core.ui.ChoiceGroup
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.ExerciseMotion
import io.github.alexanderop.eisen.core.ui.formatClock
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PacePicker(target: PaceTarget, choose: (PaceTarget) -> Unit) {
    Text(stringResource(R.string.ui_compare_with), fontWeight = FontWeight.Bold)
    ChoiceGroup(PaceTarget.entries, target, { it.label }, choose)
}

@Composable
private fun Lane(plan: BenchmarkPlan, label: String, count: Int, today: Boolean) {
    val ink = if (today) EisenColors.Foreground else EisenColors.MutedForeground
    val position = if (count >= plan.steps) "Finished" else "Round ${plan.round(count)}, ${plan.exercise(count).name}"
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$label, $position" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, Modifier.fillMaxWidth(.23f), fontSize = 13.sp, color = ink)
        repeat(plan.steps) { i ->
            if (i > 0 && i % plan.moves.size == 0) Spacer(Modifier.width(2.dp))
            val bar = Modifier.weight(1f).height(7.dp)
            Spacer(when {
                i == count -> bar.border(1.dp, ink, CircleShape)
                i < count -> bar.background(if (today) EisenColors.Primary else ink, CircleShape)
                else -> bar.background(EisenColors.Muted, CircleShape)
            })
        }
    }
}

private fun differenceText(diff: Int) = when {
    diff == 0 -> "Same time"
    diff < 0 -> "${abs(diff)}s faster"
    else -> "${diff}s slower"
}

/** Keep the button still. Only an advance can show feedback, never Undo, Resume or restoration. */
@Composable
private fun SplitCue(plan: BenchmarkPlan, splits: List<Double>, previous: List<Double>, paused: Boolean, elapsed: Long) {
    var seen by remember { mutableIntStateOf(splits.size) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(splits.size, paused) {
        val advanced = splits.size > seen
        seen = splits.size
        visible = advanced && !paused && previous.size == plan.steps
        if (visible) {
            delay(2000)
            visible = false
        }
    }
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        if (visible && !paused && splits.isNotEmpty() && seen == splits.size && previous.size == plan.steps &&
            elapsed - splits.last() * 1000 < 2000) {
            val index = splits.lastIndex
            val diff = splitDifference(splits, previous, index)
            val name = plan.exercise(index).name
            val sign = if (diff < 0) "−" else "+"
            val text = if (diff == 0) "Same time" else "$sign${abs(diff)}s"
            Text("$name · $text", fontWeight = FontWeight.Bold, fontSize = 18.sp,
                color = if (diff < 0) EisenColors.Primary else EisenColors.Foreground,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = "$name, ${differenceText(diff)}"
                })
        }
    }
}

@Composable
fun BenchmarkRun(
    plan: BenchmarkPlan, splits: List<Double>, elapsed: Long, cap: Int, target: PaceTarget, reference: PaceRun?,
    paused: Boolean, onStep: () -> Unit, undo: () -> Unit, pause: () -> Unit,
    modifier: Modifier = Modifier, leading: @Composable () -> Unit = {}, trailing: @Composable () -> Unit = {},
) {
    val index = splits.size
    if (index >= plan.steps) return
    val last = index + 1 == plan.steps
    val previous = reference?.splits.orEmpty()
    val exercise = plan.exercise(index)
    BoxWithConstraints(modifier) {
        val compact = maxHeight < 600.dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                leading()
                Text(plan.name, Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Round ${plan.round(index)} of ${plan.rounds}", fontWeight = FontWeight.Bold)
                trailing()
            }
            // Measure the text first. Keep a minimum figure and allow scrolling on short displays.
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).height(IntrinsicSize.Min),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (previous.isNotEmpty()) Lane(plan, if (target == PaceTarget.BEST) "Best" else "Last time",
                    previous.count { it * 1000 <= elapsed }, false)
                Lane(plan, stringResource(R.string.shared_today), index, true)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(if (paused) stringResource(R.string.shared_paused) else stringResource(R.string.ui_elapsed), color = EisenColors.MutedForeground)
                        Text(formatClock((elapsed / 1000).toInt()), fontSize = 38.sp, fontWeight = FontWeight.Black)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text(when {
                            reference == null -> stringResource(R.string.shared_time_cap)
                            target == PaceTarget.BEST -> "Personal best"
                            else -> "Last finish"
                        }, color = EisenColors.MutedForeground)
                        Text(formatClock(reference?.seconds ?: cap), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box(Modifier.weight(1f).height(86.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ExerciseMotion(exercise, this@BoxWithConstraints.maxWidth, Modifier.aspectRatio(1f), playing = !paused)
                }
                Text(plan.line(index), Modifier.semantics { heading() }, fontSize = 28.sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                val nextRound = if (!last && plan.round(index + 1) != plan.round(index)) "Round ${plan.round(index + 1)} · " else ""
                Text(if (last) stringResource(R.string.ui_final_exercise) else "Next · $nextRound${plan.line(index + 1)}",
                    color = EisenColors.MutedForeground, textAlign = TextAlign.Center)
            }
            if (previous.size == plan.steps) SplitCue(plan, splits, previous, paused, elapsed)
            if (!paused) Button(onClick = onStep, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                Text(if (last) "Finish ${plan.name}" else "${exercise.name} done →", fontWeight = FontWeight.Bold, fontSize = 19.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!paused && index > 0) FilledTonalButton(onClick = undo, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(stringResource(R.string.shared_undo)) }
                FilledTonalButton(onClick = pause, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(if (paused) stringResource(R.string.shared_resume) else stringResource(R.string.shared_pause))
                }
            }
        }
    }
}

@Composable
fun SplitReview(plan: BenchmarkPlan, splits: List<Double>, reference: PaceRun?, target: PaceTarget, seconds: Int) {
    if (splits.size != plan.steps) return
    var round by rememberSaveable(plan.id) { mutableIntStateOf(plan.rounds) }
    val previous = reference?.splits.orEmpty()
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (reference != null) {
            val diff = seconds - reference.seconds
            val label = if (target == PaceTarget.BEST) "personal best" else "last time"
            Text(if (diff == 0) "Same time as $label" else "${differenceText(diff)} than $label", fontWeight = FontWeight.Bold)
        }
        Text(stringResource(R.string.ui_exercise_times_by_round), style = MaterialTheme.typography.titleMedium)
        ChoiceGroup((1..plan.rounds).toList(), round, { "R$it" }, { round = it })
        plan.moves.indices.forEach { i ->
            val index = (round - 1) * plan.moves.size + i
            val today = formatClock(splitDuration(splits, index).roundToInt())
            Text(plan.exercise(index).name, fontWeight = FontWeight.Bold)
            if (previous.isEmpty()) Text(today)
            else {
                val past = formatClock(splitDuration(previous, index).roundToInt())
                Text("$today vs $past · ${differenceText(splitDifference(splits, previous, index))}")
            }
        }
    }
}
