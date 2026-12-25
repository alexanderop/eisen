package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/** Browsing the list leaves rest running. Only selecting another lift ends it. */
@Composable
internal fun ExerciseProgress(logs: List<ExerciseLog>, index: Int, following: ExerciseLog?, open: () -> Unit) {
    Surface(
        onClick = open, modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium, color = EisenColors.Card, border = BorderStroke(1.dp, EisenColors.Border),
        contentColor = EisenColors.Foreground,
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp).heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.History, null, Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.ui_all_exercises), fontWeight = FontWeight.Bold)
                    Text("${index + 1} of ${logs.size}", color = EisenColors.MutedForeground)
                }
                if (following != null && null in logs[index].sets) Text("Next · ${following.name}", style = MaterialTheme.typography.bodyMedium,
                    color = EisenColors.MutedForeground, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.ChevronDown, null, Modifier.size(20.dp))
        }
    }
}

@Composable
internal fun SetProgress(log: ExerciseLog, next: Int, resting: Boolean, open: () -> Unit) {
    val total = log.sets.size
    val logged = log.sets.count { it != null }
    val title = when {
        next < 0 -> "All sets logged"
        resting -> "$logged of $total logged"
        logged == total - 1 && total > 1 -> "Final set"
        else -> "Set ${next + 1} of $total"
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center) {
        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
            Eyebrow(title, color = EisenColors.Foreground)
        }
        TextButton(onClick = open, colors = ButtonDefaults.textButtonColors(contentColor = EisenColors.Foreground)) {
            LeadingIcon(Icons.Sets)
            Text(stringResource(R.string.ui_view_sets))
        }
    }
    if (resting) return
    Row(Modifier.fillMaxWidth().semantics { stateDescription = "$logged of ${counted(total, "set")} logged" },
        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (total > 8 || largeText()) {
            ProgressTrack(logged.toFloat() / total, EisenColors.MutedForeground)
        } else log.sets.forEachIndexed { at, reps ->
            Surface(
                modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.small,
                color = if (reps == null) EisenColors.Card else EisenColors.Muted,
                contentColor = if (at == next || reps != null) EisenColors.Foreground else EisenColors.MutedForeground,
                border = if (at == next) BorderStroke(2.dp, EisenColors.Foreground) else null,
            ) {
                Box(Modifier.heightIn(min = 32.dp), contentAlignment = Alignment.Center) {
                    if (reps != null) Icon(Icons.Check, null, Modifier.size(18.dp))
                    else Text("${at + 1}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
internal fun FocusSets(log: ExerciseLog, unit: WeightUnit, next: Int, ratings: Boolean, edit: (Int) -> Unit) {
    val showRir = ratings && !log.timed && log.targetReps != null
    val bodyweight = log.equipment == Equipment.BODYWEIGHT
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SetColumns(stringResource(R.string.ui_set_column), unit.label,
            stringResource(if (log.timed) R.string.shared_time else R.string.ui_reps_column), if (showRir) "RIR" else null,
            targetDescription = if (log.timed) null else stringResource(R.string.shared_reps),
            modifier = Modifier.heightIn(min = 26.dp), heading = true)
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
            val tint = if (!current && reps == null) EisenColors.MutedForeground else EisenColors.Foreground
            val highlighted = current || missed
            Surface(
                onClick = { edit(i) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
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

@Composable
private fun SetColumns(
    number: String, load: String, target: String, rir: String?, modifier: Modifier = Modifier,
    targetDescription: String? = null, heading: Boolean = false, current: Boolean = false, logged: Boolean = false, missed: Boolean = false,
) {
    val color = if (heading) EisenColors.MutedForeground else LocalContentColor.current
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun Cell(text: String, weight: Float, description: String? = null) {
            val label = if (description == null) Modifier else Modifier.semantics { contentDescription = description }
            Text(text, Modifier.weight(weight).then(label), textAlign = TextAlign.Center, color = color, maxLines = 1,
                fontWeight = if (heading) FontWeight.Medium else FontWeight.Bold, style = TabularNumbers,
                autoSize = TextAutoSize.StepBased(10.sp, if (heading) 14.sp else 19.sp))
        }
        Row(Modifier.weight(1.25f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(number, color = color, fontSize = if (heading) 14.sp else 17.sp, fontWeight = FontWeight.Bold)
            if (current && !largeText()) Text(stringResource(R.string.ui_next), color = color, maxLines = 1, autoSize = TextAutoSize.StepBased(9.sp, 13.sp))
            if (missed) Text("!", fontWeight = FontWeight.Bold)
            if (logged && !missed) Icon(Icons.Check, null, Modifier.size(16.dp), tint = color)
        }
        Cell(load, 1.2f)
        Cell(target, 1f, targetDescription)
        if (rir != null) Cell(rir, .8f)
        Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) {
            if (!heading) Icon(if (logged) Icons.Pencil else Icons.ChevronRight, null, Modifier.size(20.dp), tint = color)
        }
    }
}
