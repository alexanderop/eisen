package io.github.alexanderop.eisen.feature.home.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.app.elm.upcoming
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

@Composable
internal fun VisitTime(minute: Int?, update: (Int?) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { picking = true }) { Text(minute?.let { clockLabel(it) } ?: stringResource(R.string.shared_set_a_time)) }
    if (picking) VisitTimeDialog(minute, { picking = false }) {
        picking = false
        update(it)
    }
}

@Composable
private fun BlockList(blocks: List<ActivityBlock>) {
    blocks.forEach { part ->
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (sessionPicture(part.sport) != null) SessionArt(listOf(part.sport), Modifier.size(56.dp))
            else Icon(sportIcon(part.sport), null, Modifier.size(48.dp), tint = EisenColors.MutedForeground)
            Column(Modifier.weight(1f)) {
                Text(part.sport, fontWeight = FontWeight.Bold)
                Text(part.tabata?.summary() ?: resolvedMode(part).label,
                    color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            }
            Text(activityDuration(part.durationSeconds), fontWeight = FontWeight.Medium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VisitFocus(model: Model, visit: PlannedVisit, ready: Boolean, dispatch: (Msg) -> Unit) {
    val option = visit.option ?: return
    val occurrence = visit.occurrence
    val time = occurrence.entry.minute
    val target = option.target
    val routine = target.activities(model)
    val strength = target.lifting(model)?.let(model.state::upcoming)
    val start = { dispatch(Msg.Planning.Start(occurrence, directly = ready && target.cardio == null)) }
    var change by rememberSaveable(visit.occurrence.planId, visit.occurrence.originalDay) { mutableStateOf(false) }
    if (change) VisitTimeDialog(time, { change = false }) {
        change = false
        dispatch(Msg.Planning.Change(occurrence, occurrence.entry.copy(minute = it)))
    }
    var expanded by rememberSaveable(occurrence.planId) { mutableStateOf(false) }
    if (strength != null && !expanded && !largeText()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable { expanded = true }.heightIn(min = 48.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(option.title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold)
                    Icon(Icons.ChevronDown, stringResource(R.string.shared_view_exercises))
                }
                Text("${counted(strength.slots.size, "exercise")} · ${counted(strength.slots.sumOf { it.sets }, "set")}",
                    color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            }
            Button(onClick = start, modifier = Modifier.heightIn(min = 48.dp), shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                LeadingIcon(Icons.Play)
                Text(stringResource(R.string.shared_start_planned_workout))
            }
        }
        return
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (expanded) TextButton(onClick = { expanded = false }) { Text(stringResource(R.string.shared_hide_exercises)) }
        if (ready && routine != null) SessionArt(routine.blocks.map { it.sport }, Modifier.fillMaxWidth().height(192.dp))
        if (ready && strength != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                strength.slots.take(3).forEach { slot ->
                    findExercise(model, slot.exerciseId)?.let { ExerciseTile(it.image, it.name, size = 80.dp) }
                }
            }
        }
        if (ready) {
            Eyebrow(option.detail, Modifier.align(Alignment.CenterHorizontally), color = EisenColors.Primary)
            Text(option.title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        } else Row(verticalAlignment = Alignment.CenterVertically) {
            Text(option.title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(option.detail, color = EisenColors.MutedForeground)
        }
        if (routine != null) {
            if (ready) Text(routine.blocks.joinToString(" · ") { it.sport }, Modifier.fillMaxWidth(),
                color = EisenColors.MutedForeground, textAlign = TextAlign.Center, maxLines = 2)
            else BlockList(routine.blocks.take(3))
            if (!ready && routine.blocks.size > 3) Text("+ ${routine.blocks.size - 3} more", color = EisenColors.MutedForeground)
        }
        if (!ready && strength != null) {
            strength.slots.take(3).forEach { slot ->
                val exercise = findExercise(model, slot.exerciseId) ?: return@forEach
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ExerciseTile(exercise.image, exercise.name, size = 44.dp)
                    Text(exercise.name, Modifier.weight(1f))
                    Text(counted(slot.sets, "set"), color = EisenColors.MutedForeground)
                }
            }
            if (strength.slots.size > 3) Text("+ ${strength.slots.size - 3} more", color = EisenColors.MutedForeground)
        }
        if (target.cardio != null) {
            CardioChoice(occurrence, dispatch)
            if (target.cardio.chosen == null) return@Column
        }
        Button(onClick = start, modifier = Modifier.fillMaxWidth().heightIn(min = 55.dp), shape = MaterialTheme.shapes.medium) {
            if (target.strength || ready) LeadingIcon(Icons.Play)
            Text(when {
                target.strength -> stringResource(R.string.shared_start_planned_workout)
                target.cardio != null -> stringResource(R.string.shared_open_planned_session)
                ready -> stringResource(R.string.shared_start_session)
                time == null -> stringResource(R.string.shared_open_planned_session)
                else -> stringResource(R.string.ui_view_plan)
            }, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            if (ready && routine != null && target.cardio == null) TextButton(onClick = { dispatch(Msg.Planning.Start(occurrence)) }) { Text(stringResource(R.string.ui_view_plan)) }
            TextButton(onClick = { change = true }) {
                Text(when {
                    time == null -> stringResource(R.string.shared_set_a_time)
                    ready -> "Today · ${clockLabel(time)}"
                    else -> stringResource(R.string.shared_change_time)
                })
            }
        }
    }
}

@Composable
internal fun MorningWeight(model: Model, dispatch: (Msg) -> Unit) {
    val last = morningReading(model)
    val logged = last?.logged == true
    HorizontalDivider(color = EisenColors.Border)
    Row(Modifier.fillMaxWidth().clickable { dispatch(Msg.Weight.Open()) }.heightIn(min = 64.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (logged) Icons.Check else Icons.Scale, null, tint = if (logged) EisenColors.Primary else EisenColors.MutedForeground)
        Column(Modifier.weight(1f)) {
            Text(if (logged) stringResource(R.string.ui_weighed_in_today) else stringResource(R.string.ui_weigh_in), fontWeight = FontWeight.Bold)
            Text(if (last == null) stringResource(R.string.ui_optional) else (if (logged) "" else "Last time · ") + last.value,
                color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
        }
        Icon(if (logged) Icons.ChevronRight else Icons.Plus, if (logged) stringResource(R.string.ui_change_today_s_weight) else stringResource(R.string.shared_log_weight))
    }
}

@Composable
internal fun RestFocus(model: Model, next: PlannedVisit?, dispatch: (Msg) -> Unit, showPlan: () -> Unit) {
    val protein = todayProtein(model)
    Eyebrow(stringResource(R.string.shared_recovery), color = EisenColors.Rest)
    Text(stringResource(R.string.ui_take_today_off_or_go_for_an_easy_walk))
    HorizontalDivider(color = EisenColors.Border)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.ui_protein_today), Modifier.weight(1f), fontWeight = FontWeight.Bold)
        Text(protein.label, color = EisenColors.MutedForeground)
    }
    protein.progress?.let { ProgressTrack(it, EisenColors.Rest) }
    FilledTonalButton(onClick = { dispatch(Msg.Food.OpenAdd) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(stringResource(R.string.shared_log_food))
    }
    TextButton(onClick = showPlan) { Text(stringResource(R.string.ui_change_rest_day)) }
    val entry = next?.occurrence?.entry ?: return
    Row(Modifier.fillMaxWidth().clickable(onClick = showPlan).heightIn(min = 72.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Workouts, null)
        Column(Modifier.weight(1f)) {
            Text(next.option?.title.orEmpty(), fontWeight = FontWeight.Bold)
            val date = if (entry.day == planningToday(model) + 1) stringResource(R.string.ui_tomorrow) else planDayLabel(entry.day)
            Text(listOfNotNull(date, entry.minute?.let { clockLabel(it) }, next.option?.detail).joinToString(" · "), color = EisenColors.MutedForeground)
        }
        Icon(Icons.ChevronRight, stringResource(R.string.ui_next_planned_visit))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecapFocus(recap: VisitRecap, dispatch: (Msg) -> Unit) {
    Text(activityDuration(recap.seconds), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
    recap.previousSeconds?.let { previous ->
        val diff = recap.seconds - previous
        Text(if (diff == 0) stringResource(R.string.ui_same_duration_as_last_time) else
            "${activityDuration(kotlin.math.abs(diff))} ${if (diff > 0) "longer" else "shorter"} than last time",
            color = EisenColors.Primary)
    }
    recap.workout?.let { workout ->
        val sets = workout.exercises.flatMap { it.sets }
        Text("${sets.count { it != null }} of ${counted(sets.size, "set")}")
    }
    Button(onClick = {
        dispatch(if (recap.workout != null || recap.blocks.isNotEmpty()) Msg.Home.OpenSummary else Msg.Nav.OpenTrainingLog)
    }, modifier = Modifier.fillMaxWidth().heightIn(min = 55.dp), shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.ui_view_session_recap)) }
}
