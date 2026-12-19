package io.github.alexanderop.eisen.feature.home.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import io.github.alexanderop.eisen.feature.food.ui.TimeButton
import io.github.alexanderop.eisen.feature.workout.*

@Composable
internal fun VisitTime(minute: Int?, update: (Int?) -> Unit) {
    FlowRow(itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (minute == null) {
            Text("Start time", fontWeight = FontWeight.SemiBold)
            TextButton(onClick = { update(18 * 60) }) { Text("Set a time") }
        } else {
            TimeButton(minute) { update(it) }
            TextButton(onClick = { update(null) }) { Text("Any time") }
        }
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
    val strength = target.lifting(model)
    val start = { dispatch(Msg.Planning.Start(occurrence, directly = ready)) }
    var change by rememberSaveable(visit.occurrence.planId, visit.occurrence.originalDay) { mutableStateOf(false) }
    if (change) {
        var selection by rememberSaveable(time) { mutableIntStateOf(time ?: 18 * 60) }
        ModalBottomSheet(onDismissRequest = { change = false }, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Today’s start time", style = MaterialTheme.typography.headlineSmall)
                TimeButton(selection) { selection = it }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(8, 12, 16, 18, 19).forEach { hour ->
                        FilterChip(selected = selection == hour * 60, onClick = { selection = hour * 60 },
                            label = { Text(visitTime(hour * 60)) })
                    }
                }
                Button(onClick = {
                    change = false
                    dispatch(Msg.Planning.Change(occurrence, occurrence.entry.copy(minute = selection)))
                }, modifier = Modifier.fillMaxWidth()) { Text("Save time") }
            }
        }
    }
    var expanded by rememberSaveable(occurrence.planId) { mutableStateOf(false) }
    if (strength != null && !expanded && !largeText()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable { expanded = true }.heightIn(min = 48.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(option.title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold)
                    Icon(Icons.ChevronDown, "View exercises")
                }
                Text("${counted(strength.slots.size, "exercise")} · ${counted(strength.slots.sumOf { it.sets }, "set")}",
                    color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            }
            Button(onClick = start, modifier = Modifier.heightIn(min = 48.dp), shape = MaterialTheme.shapes.medium) {
                Text("Start planned workout")
            }
        }
        return
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (expanded) TextButton(onClick = { expanded = false }) { Text("Hide exercises") }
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
        Button(onClick = start, modifier = Modifier.fillMaxWidth().heightIn(min = 55.dp), shape = MaterialTheme.shapes.medium) {
            Text(when {
                target.strength -> "Start planned workout"
                ready -> "Start session"
                time == null -> "Open planned session"
                else -> "View plan"
            }, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            if (ready && routine != null) TextButton(onClick = { dispatch(Msg.Planning.Start(occurrence)) }) { Text("View plan") }
            TextButton(onClick = { change = true }) {
                Text(if (time == null) "Set a time" else if (ready) "Today · ${visitTime(time)}" else "Change time")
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
            Text(if (logged) "Weighed in today" else "Weigh in", fontWeight = FontWeight.Bold)
            Text(if (last == null) "Optional" else (if (logged) "" else "Last time · ") + last.value,
                color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
        }
        Icon(if (logged) Icons.ChevronRight else Icons.Plus, if (logged) "Change today's weight" else "Log weight")
    }
}

@Composable
internal fun RestFocus(model: Model, next: PlannedVisit?, dispatch: (Msg) -> Unit, showPlan: () -> Unit) {
    val protein = todayProtein(model)
    Eyebrow("Recovery", color = EisenColors.Rest)
    Text("Take today off or go for an easy walk.")
    HorizontalDivider(color = EisenColors.Border)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Protein today", Modifier.weight(1f), fontWeight = FontWeight.Bold)
        Text(protein.label, color = EisenColors.MutedForeground)
    }
    protein.progress?.let { ProgressTrack(it, EisenColors.Rest) }
    FilledTonalButton(onClick = { dispatch(Msg.Food.OpenAdd) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text("Log food")
    }
    TextButton(onClick = showPlan) { Text("Change rest day") }
    val entry = next?.occurrence?.entry ?: return
    Row(Modifier.fillMaxWidth().clickable(onClick = showPlan).heightIn(min = 72.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Workouts, null)
        Column(Modifier.weight(1f)) {
            Text(next.option?.title.orEmpty(), fontWeight = FontWeight.Bold)
            val date = if (entry.day == planningToday(model) + 1) "Tomorrow" else planDayLabel(entry.day)
            Text(listOfNotNull(date, entry.minute?.let(::visitTime), next.option?.detail).joinToString(" · "), color = EisenColors.MutedForeground)
        }
        Icon(Icons.ChevronRight, "Next planned visit")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecapFocus(model: Model, recap: VisitRecap, dispatch: (Msg) -> Unit) {
    Text(activityDuration(recap.seconds), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
    recap.previousSeconds?.let { previous ->
        val diff = recap.seconds - previous
        Text(if (diff == 0) "Same duration as last time" else
            "${activityDuration(kotlin.math.abs(diff))} ${if (diff > 0) "longer" else "shorter"} than last time",
            color = EisenColors.Primary)
    }
    recap.workout?.let { workout ->
        val sets = workout.exercises.flatMap { it.sets }
        Text("${sets.count { it != null }} of ${counted(sets.size, "set")}")
    }
    val goal = weekProgress(model).first()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Weekly workouts", Modifier.weight(1f), fontWeight = FontWeight.Bold)
        Text("${goal.done} / ${goal.target}")
    }
    ProgressTrack((goal.done.toFloat() / goal.target).coerceIn(0f, 1f), EisenColors.Primary)
    Button(onClick = {
        dispatch(if (recap.workout != null || recap.blocks.isNotEmpty()) Msg.Home.OpenSummary else Msg.Nav.OpenTrainingLog)
    }, modifier = Modifier.fillMaxWidth().heightIn(min = 55.dp), shape = MaterialTheme.shapes.medium) { Text("View session recap") }
}
