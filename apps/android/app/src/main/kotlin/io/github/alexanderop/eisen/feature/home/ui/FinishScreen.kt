package io.github.alexanderop.eisen.feature.home.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.awards.ui.SavedAwardsReveal
import io.github.alexanderop.eisen.feature.food.ui.FinishFood
import io.github.alexanderop.eisen.feature.food.ui.WorkoutCaloriesAction
import io.github.alexanderop.eisen.feature.share.ui.FinishShare
import io.github.alexanderop.eisen.feature.workout.*
import java.time.LocalDate

private val shareIcon = pathIcon("Share",
    "M15 5a3 3 0 1 0 6 0a3 3 0 1 0-6 0", "M3 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
    "M15 19a3 3 0 1 0 6 0a3 3 0 1 0-6 0", "M8.59 13.51 15.42 17.49", "M15.41 6.51 8.59 10.49")

private enum class Panel { DETAILS, HEART, SHARE, VISIT, PLANNER }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinishScreen(model: Model, finish: FinishState, dispatch: (Msg) -> Unit, heart: @Composable (Workout, HeartReview) -> Unit, nextLoads: @Composable () -> Unit) {
    val recap = finish.recap
    val highlight = remember(recap, model.state.history) { finishHighlight(model, recap) }
    val next = remember(model.state, model.now, model.zone) { nextAfterFinish(model) }
    var panel by rememberSaveable(recap.endedAt) { mutableStateOf<Panel?>(null) }
    val close = { panel = null }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Box {
                FinishHero(highlight)
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Check, null, Modifier.size(19.dp).background(EisenColors.Primary, CircleShape).padding(3.dp), tint = EisenColors.OnPrimary)
                    Text(stringResource(R.string.ui_workout_saved), Modifier.weight(1f).padding(start = 8.dp).semantics { heading() }, fontWeight = FontWeight.Bold)
                    ActionIcon(shareIcon, stringResource(R.string.ui_preview_share_card), onClick = { panel = Panel.SHARE })
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 18.dp)) {
                val activity = recap.calorieSession as? CalorieSession.Activity
                val review = remember(recap.workout, model.settings.recoveredUnder) { recap.workout?.let { heartReview(it, model.settings.recoveredUnder) } }
                if (review?.hardest != null) HardestSet(recap.workout, review.hardest) { panel = Panel.HEART }
                else HeartChart(recap.workout?.heart ?: activity?.let { owner -> model.state.activitySessions.find { it.id == owner.id }?.heart })
                EisenCard(Modifier.fillMaxWidth(), onClick = { panel = Panel.DETAILS }) {
                    Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                                Text(recap.title, fontWeight = FontWeight.ExtraBold)
                                finishBadge(model)?.let { Text(it, color = EisenColors.MutedForeground, style = MaterialTheme.typography.labelMedium) }
                            }
                            val sets = recap.workout?.exercises?.flatMap { it.sets }
                            val count = if (sets == null) counted(recap.blocks.size, "activity", "activities")
                                else "${sets.count { it != null }} of ${counted(sets.size, "set")}"
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Caption(activityDuration(recap.seconds) + " ·")
                                Caption(count)
                            }
                        }
                        Text(stringResource(R.string.ui_details), color = EisenColors.Primary, style = MaterialTheme.typography.labelLarge)
                        Icon(Icons.ChevronRight, null, Modifier.size(16.dp), tint = EisenColors.Primary)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        dispatch(Msg.Home.DismissSummary)
                        dispatch(Msg.Nav.OpenTrainingLog)
                    }) { Text(stringResource(R.string.ui_view_history)) }
                    recap.workout?.let { workout ->
                        TextButton(onClick = { dispatch(Msg.Routines.Begin(workout.id)) }) { Text(stringResource(R.string.shared_save_as_routine)) }
                    }
                }
                if (recap.workout != null) {
                    Text("A new routine uses logged sets and each exercise’s first rep count or hold time. Review them before saving.",
                        color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                }
                recap.calorieSession?.let { WorkoutCaloriesAction(model, it, dispatch, recap = true) }
                nextLoads()
                FinishWeek(model, next)
                HorizontalDivider(color = EisenColors.Border)
                NextVisitRow(model, next) { panel = if (next == null) Panel.PLANNER else Panel.VISIT }
                HorizontalDivider(color = EisenColors.Border)
                FinishFood(model, finish, dispatch)
            }
        }
        Button(onClick = { dispatch(Msg.Nav.SelectTab(Tab.HOME)) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 56.dp),
            shape = RoundedCornerShape(16.dp)) { Text(stringResource(R.string.shared_done), fontWeight = FontWeight.Bold, fontSize = 17.sp) }
    }
    val open = panel ?: return
    if (open == Panel.VISIT && next != null) {
        val entry = next.occurrence.entry
        VisitTimeDialog(entry.minute, close) {
            dispatch(Msg.Planning.Change(next.occurrence, entry.copy(minute = it)))
            close()
        }
        return
    }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card, contentColor = EisenColors.Foreground) {
        if (open == Panel.PLANNER) {
            Planner(model, dispatch, close)
        } else Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val title = when (open) {
                    Panel.SHARE -> "Share preview"
                    Panel.VISIT -> "Next visit"
                    Panel.HEART -> stringResource(R.string.heart_review_open)
                    else -> recap.title
                }
                Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                ActionIcon(Icons.Close, stringResource(R.string.shared_close), onClick = close)
            }
            when (open) {
                Panel.DETAILS -> {
                    FinishDetails(model, recap)
                    Button(onClick = close, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.ui_back_to_recap)) }
                }
                Panel.HEART -> recap.workout?.let { workout ->
                    heartReview(workout, model.settings.recoveredUnder)?.let { heart(workout, it) }
                }
                Panel.SHARE -> {
                    FinishShare {
                        Box(Modifier.fillMaxWidth().background(EisenColors.Background)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                FinishHero(highlight, poster = true)
                                Text("${recap.title} · ${activityDuration(recap.seconds)} · ${finishDate(model, recap)}",
                                    Modifier.padding(16.dp), textAlign = TextAlign.Center, color = EisenColors.MutedForeground)
                            }
                            Text("E I S E N", Modifier.align(Alignment.TopCenter).padding(top = 12.dp), fontWeight = FontWeight.Black)
                        }
                    }
                    recap.workout?.let { ShareButton(it, model.state.history) }
                }
                Panel.VISIT -> Unit
                Panel.PLANNER -> Unit
            }
        }
    }
}

/** The set that moved the pulse most, and the way to the pulse of every exercise. */
@Composable
private fun HardestSet(workout: Workout?, set: SetPulse, open: () -> Unit) {
    val name = workout?.exercises?.firstOrNull { it.id == set.exercise }?.name.orEmpty()
    EisenCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), onClick = open) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.heart_review_highest), Modifier.weight(1f), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                Icon(Icons.ChevronRight, null, Modifier.size(16.dp), tint = EisenColors.MutedForeground)
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.heart_review_name_set, name, set.set + 1), fontWeight = FontWeight.ExtraBold)
                Text("${set.peak} bpm", fontWeight = FontWeight.Black, fontSize = 22.sp)
            }
        }
    }
}

@Composable
private fun Caption(label: String) {
    Text(label, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun FinishWeek(model: Model, next: PlannedVisit?) {
    val goal = weekProgress(model).first()
    val days = finishTrainingDays(model)
    val today = planningToday(model)
    val reached = goal.done >= goal.target
    FlowRow(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (reached) LeadingIcon(Icons.Goal, EisenColors.Primary)
            Text(if (reached) stringResource(R.string.shared_weekly_goal_reached) else stringResource(R.string.shared_this_week), fontWeight = FontWeight.Bold)
        }
        Text("${goal.done} of ${counted(goal.target, "workout")}", color = if (reached) EisenColors.Primary else EisenColors.MutedForeground)
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        repeat(7) { index ->
            val day = firstOfWeek(model) + index
            val date = LocalDate.ofEpochDay(day)
            val color = when {
                day == today -> EisenColors.Primary
                day in days -> EisenColors.Primary.copy(.15f)
                else -> EisenColors.Muted
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(32.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
                    if (day in days) Icon(Icons.Check, "${date.dayOfWeek} trained", Modifier.size(17.dp),
                        tint = if (day == today) EisenColors.OnPrimary else EisenColors.Primary)
                    else Text(date.dayOfMonth.toString(), fontSize = if (largeText()) 9.sp else 13.sp, lineHeight = if (largeText()) 12.sp else 16.sp,
                        color = if (day == today) EisenColors.OnPrimary else EisenColors.Foreground)
                }
                Text(date.dayOfWeek.name.take(1), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    color = if (day == today || day == next?.occurrence?.entry?.day) EisenColors.Primary else EisenColors.MutedForeground)
            }
        }
    }
}

@Composable
private fun NextVisitRow(model: Model, next: PlannedVisit?, open: () -> Unit) {
    val option = next?.option
    val entry = next?.occurrence?.entry
    val target = option?.target
    Row(Modifier.fillMaxWidth().clickable(onClick = open).heightIn(min = 66.dp).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (target != null && !target.strength) {
            val sports = target.activities(model)?.blocks.orEmpty().map { it.sport }
            if (sports.any { sessionPicture(it) != null }) SessionArt(sports, Modifier.size(44.dp))
            else Icon(sportIcon(sports.firstOrNull().orEmpty()), null, Modifier.size(36.dp))
        } else Icon(if (next == null) Icons.Plus else Icons.Workouts, null, Modifier.size(36.dp), tint = EisenColors.MutedForeground)
        Column(Modifier.weight(1f)) {
            if (entry == null || option == null) {
                Text(stringResource(R.string.ui_plan_next_visit), fontWeight = FontWeight.Bold)
                Caption("Open week planner")
            } else {
                Text("Next · ${option.title}", fontWeight = FontWeight.Bold)
                Caption(listOfNotNull(planDayLabel(entry.day), entry.minute?.let { clockLabel(it) }, option.detail).joinToString(" · "))
            }
        }
        Icon(Icons.ChevronRight, null, Modifier.size(18.dp))
    }
}

@Composable
private fun FinishDetails(model: Model, recap: VisitRecap) {
    Caption("${activityDuration(recap.seconds)} · One workout")
    val workout = recap.workout
    if (workout != null) {
        SavedAwardsReveal(model)
        workout.exercises.forEach { log ->
            val change = model.lastChanges?.find { it.id == log.id }
            HorizontalDivider(color = EisenColors.Border)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                ExerciseTile(findExercise(model, log.id)?.image, log.name)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(log.name, fontWeight = FontWeight.Bold)
                    val sets = log.sets.mapIndexedNotNull { i, reps ->
                        reps?.let {
                            val weight = loadText(log.equipment == Equipment.BODYWEIGHT, log.weightAt(i), workout.unit)
                            "${setText(it, log.timed)} × $weight"
                        }
                    }
                    Caption(sets.joinToString(" · ").ifEmpty { "Skipped" })
                    if (change != null) {
                        val action = when (change.kind) {
                            ChangeKind.UP -> "Up"
                            ChangeKind.REPEAT -> "Repeat"
                            ChangeKind.DELOAD -> "Deload"
                        }
                        Text("Next · $action · ${fmt(change.to, workout.unit)}", color = EisenColors.Primary)
                    } else if (model.lastChanges == null && sets.isNotEmpty() && log.id in model.state.progress) {
                        Caption("Current working weight · ${fmt(progressOf(model, log.id).weight, model.settings.unit)}")
                    }
                }
            }
        }
    }
    recap.blocks.forEach { block ->
        HorizontalDivider(color = EisenColors.Border)
        Text(block.sport, fontWeight = FontWeight.Bold)
        Text(activityDuration(block.durationSeconds))
        block.tabata?.let { Caption("Tabata · ${it.work} s work · ${it.rest} s rest") }
        block.metricSummary().takeIf { it.isNotBlank() }?.let { Caption(it) }
        block.metrics.sets.forEach { Caption(it.summary(model.settings.unit)) }
        if (block.metrics.notes.isNotBlank()) Caption(block.metrics.notes)
    }
}
