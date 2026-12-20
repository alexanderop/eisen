package io.github.alexanderop.eisen.feature.workout.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

/** One target for the entire strip. Only choosing a different exercise in the sheet ends rest. */
@Composable
internal fun ExerciseProgress(logs: List<ExerciseLog>, index: Int, following: ExerciseLog?, compact: Boolean, open: () -> Unit) {
    val position = "Exercise ${index + 1} of ${logs.size}"
    Surface(
        onClick = open,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics {
            stateDescription = "$position, ${logs[index].name}"
        },
        shape = MaterialTheme.shapes.medium, color = EisenColors.Card, border = BorderStroke(1.dp, EisenColors.Border),
    ) {
        BoxWithConstraints(Modifier.padding(horizontal = 12.dp, vertical = if (compact) 4.dp else 7.dp)) {
            // When the markers would collide, show the position below a single workout track.
            val numbered = !compact && !largeText() && logs.size * 28 <= maxWidth.value
            Column(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalArrangement = Arrangement.Center) {
                if (numbered) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        logs.forEachIndexed { i, log ->
                            val current = index == i
                            val done = null !in log.sets
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(20.dp).background(if (current) EisenColors.Primary else Color.Transparent, CircleShape),
                                    contentAlignment = Alignment.Center) {
                                    val tint = when {
                                        current -> EisenColors.OnPrimary
                                        done -> EisenColors.Primary
                                        else -> EisenColors.MutedForeground
                                    }
                                    if (done) Icon(Icons.Check, null, Modifier.size(16.dp), tint = tint)
                                    else Text("${i + 1}", fontSize = 12.sp, lineHeight = 14.sp, color = tint, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(4.dp))
                                ProgressTrack(log.sets.count { it != null }.toFloat() / log.sets.size.coerceAtLeast(1),
                                    EisenColors.Primary, height = 4.dp)
                            }
                        }
                    }
                } else {
                    val total = logs.sumOf { it.sets.size }.coerceAtLeast(1)
                    ProgressTrack(logs.sumOf { it.sets.count { reps -> reps != null } }.toFloat() / total, EisenColors.Primary, height = 4.dp)
                }
                Spacer(Modifier.height(if (compact) 2.dp else 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("All exercises",
                        color = EisenColors.Primary, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp)
                    if (!compact && this@BoxWithConstraints.maxWidth >= 260.dp) Text(when {
                        following == null -> if (null in logs[index].sets) "Last exercise" else "All complete"
                        null !in logs[index].sets -> "Up next · ${following.name}"
                        else -> "Next · ${following.name}"
                    },
                        Modifier.weight(1f), textAlign = TextAlign.End, color = EisenColors.Foreground,
                        fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.ChevronRight, null, Modifier.size(16.dp), tint = EisenColors.Primary)
                }
            }
        }
    }
}

@Composable
internal fun FocusSets(log: ExerciseLog, unit: WeightUnit, next: Int, ratings: Boolean, modifier: Modifier, follow: Boolean, edit: (Int) -> Unit) {
    val showRir = ratings && !log.timed && log.targetReps != null
    val bodyweight = log.equipment == Equipment.BODYWEIGHT
    Column(modifier) {
        SetColumns("Set", unit.label, if (log.timed) "Time" else "Reps", if (showRir) "RIR" else null,
            modifier = Modifier.heightIn(min = 26.dp), heading = true)
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val gap = if (maxHeight >= 320.dp) 8.dp else 4.dp
            // Up to five rows share the space. Longer exercises keep the same touch targets.
            val visibleRows = log.sets.size.coerceIn(1, 5)
            val rowHeight = ((maxHeight + gap) / visibleRows - gap).coerceIn(48.dp, 96.dp)
            val scroll = rememberScrollState()
            val active = remember { BringIntoViewRequester() }
            // Follow only a change of set or available room. Clock ticks must not fight manual scrolling.
            val viewport = scroll.viewportSize
            val density = LocalDensity.current
            LaunchedEffect(next, viewport, follow) {
                if (next >= 0 && viewport > 0) {
                    // In a scrolling page keep the editor in place. Only scroll the table itself.
                    if (follow) active.bringIntoView()
                    else scroll.scrollTo(next * with(density) { (rowHeight + gap).roundToPx() })
                }
            }
            Column(Modifier.verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(gap)) {
                log.sets.forEachIndexed { i, reps ->
                    val rir = rirOf(log, i)?.takeIf { showRir }
                    val weight = log.weightAt(i)
                    val load = when {
                        !bodyweight -> formatNumber(weight)
                        weight == 0.0 -> "BW"
                        else -> "+${formatNumber(weight)}"
                    }
                    val current = i == next
                    val missed = reps != null && log.targetReps != null && reps < log.minimumReps
                    val tint = when {
                        missed -> EisenColors.Warn
                        current -> EisenColors.Primary
                        reps == null -> EisenColors.MutedForeground
                        else -> EisenColors.Foreground
                    }
                    val highlighted = current || missed
                    Surface(
                        onClick = { edit(i) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = rowHeight)
                            .then(if (current) Modifier.bringIntoViewRequester(active) else Modifier)
                            .semantics {
                                contentDescription = "${log.name} set ${i + 1}, ${setDescription(log, reps, rir)}, ${fmtLoad(log.equipment, weight, unit)}"
                            },
                        shape = MaterialTheme.shapes.medium,
                        color = if (highlighted) tint.copy(alpha = .11f) else if (reps == null) EisenColors.Card else EisenColors.Muted,
                        border = BorderStroke(1.dp, if (highlighted) tint else EisenColors.Border),
                        contentColor = tint,
                    ) {
                        SetColumns("${i + 1}", load, if (reps == null) log.goalText() else setText(reps, log.timed),
                            if (showRir) rir?.let(::rirText) ?: "–" else null,
                            current = current, logged = reps != null, missed = missed)
                    }
                }
            }
        }
    }
}

@Composable
private fun SetColumns(
    number: String, load: String, target: String, rir: String?, modifier: Modifier = Modifier,
    heading: Boolean = false, current: Boolean = false, logged: Boolean = false, missed: Boolean = false,
) {
    val color = if (heading) EisenColors.MutedForeground else LocalContentColor.current
    val iconColor = if (logged && !missed) EisenColors.Rest else color
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun Cell(text: String, weight: Float) {
            Text(text, Modifier.weight(weight), textAlign = TextAlign.Center, color = color, maxLines = 1,
                fontWeight = if (heading) FontWeight.Medium else FontWeight.Bold, style = TabularNumbers,
                autoSize = TextAutoSize.StepBased(10.sp, if (heading) 14.sp else 19.sp))
        }
        Row(Modifier.weight(1.25f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(number, color = color, fontSize = if (heading) 14.sp else 17.sp, fontWeight = FontWeight.Bold)
            if (current) Text("Next", color = color, maxLines = 1, autoSize = TextAutoSize.StepBased(9.sp, 13.sp))
            if (logged && !missed) Icon(Icons.Check, null, Modifier.size(16.dp), tint = iconColor)
        }
        Cell(load, 1.2f)
        Cell(target, 1f)
        if (rir != null) Cell(rir, .8f)
        if (logged) Text("Edit", color = EisenColors.Primary, style = MaterialTheme.typography.labelLarge)
        else Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) {
            if (!heading) Icon(Icons.ChevronRight, null, Modifier.size(20.dp), tint = iconColor)
        }
    }
}
