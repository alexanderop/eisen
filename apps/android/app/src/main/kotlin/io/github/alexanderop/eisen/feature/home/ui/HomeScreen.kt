package io.github.alexanderop.eisen.feature.home.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState
import io.github.alexanderop.eisen.app.elm.*
import androidx.compose.ui.text.style.TextOverflow
import io.github.alexanderop.eisen.core.ui.ChipLabelMax
import io.github.alexanderop.eisen.core.ui.ChipRow
import io.github.alexanderop.eisen.feature.workout.minutes
import io.github.alexanderop.eisen.core.ui.largeText
import io.github.alexanderop.eisen.core.ui.ScreenBottom
import io.github.alexanderop.eisen.core.counted
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.feature.workout.Workout
import io.github.alexanderop.eisen.app.elm.WorkoutEvent
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.findExercise
import io.github.alexanderop.eisen.app.elm.nextRoutine
import io.github.alexanderop.eisen.app.elm.progressOf
import io.github.alexanderop.eisen.app.elm.settings
import io.github.alexanderop.eisen.feature.workout.targetText
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.sportIcon
import io.github.alexanderop.eisen.core.ui.pressShapes
import io.github.alexanderop.eisen.core.ui.ExerciseTile
import io.github.alexanderop.eisen.core.ui.fmtLoad
import io.github.alexanderop.eisen.core.ui.ButtonHeight
import io.github.alexanderop.eisen.core.ui.EisenCard
import io.github.alexanderop.eisen.core.ui.TabularNumbers
import androidx.compose.material3.LocalTextStyle
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.feature.share.ui.ShareWorkoutSheet
import io.github.alexanderop.eisen.feature.food.ui.FoodTodayCard
import io.github.alexanderop.eisen.feature.food.ui.WeightCardRow
import io.github.alexanderop.eisen.app.elm.weightCard
import io.github.alexanderop.eisen.core.ui.Icons
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size

/** One exercise of the workout on the card. [load] is "80kg", "BW" or "BW + 10kg". */
private class ExerciseRow(val id: String, val name: String, val image: String?, val sets: Int, val reps: Int?, val timed: Boolean, val load: String)

/** The running workout as it was started, or the next one as it is set up right now. */
private fun rows(model: Model): List<ExerciseRow> {
    val unit = model.settings.unit
    val active = model.state.active
    if (active != null) {
        return active.exercises.map { log ->
            ExerciseRow(
                log.id,
                log.name,
                findExercise(model, log.id)?.image,
                log.sets.size,
                log.targetReps,
                log.timed,
                fmtLoad(log.equipment, log.weight, unit),
            )
        }
    }
    return nextRoutine(model).slots.mapNotNull { slot ->
        val exercise = findExercise(model, slot.exerciseId) ?: return@mapNotNull null
        ExerciseRow(
            exercise.id,
            exercise.name,
            exercise.image,
            slot.sets,
            slot.reps,
            exercise.timed,
            fmtLoad(exercise.equipment, progressOf(model, exercise.id).weight, unit),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(model: Model, dispatch: (Msg) -> Unit, selectedExercise: String?, progress: LazyListScope.() -> Unit) {
    val view = remember(model.state, model.now, model.zone) { todayView(model) }
    val moment = view.moment
    val morning = localMinute(model) < 720
    val weigh = model.state.morningWeighIn && morning && moment == TodayMoment.PLAN
    var planner by rememberSaveable { mutableStateOf(false) }
    if (planner) {
        val close = { planner = false }
        ModalBottomSheet(onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
            Planner(model, dispatch, close)
        }
    }
    val scroll = key(moment, view.visit?.occurrence?.planId) { rememberLazyListState() }
    LazyColumn(Modifier.fillMaxSize(), state = scroll, contentPadding = PaddingValues(bottom = ScreenBottom)) {
        item("focus") {
            TodayHeader(model, view, dispatch)
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val recap = view.recap
                when {
                    moment == TodayMoment.ACTIVE -> NextCard(model, dispatch, selectedExercise)
                    recap != null -> RecapFocus(model, recap, dispatch)
                    moment == TodayMoment.REST -> RestFocus(model, view.next, dispatch) { planner = true }
                    view.visit != null -> VisitFocus(model, view.visit, moment == TodayMoment.READY, dispatch)
                    else -> NextCard(model, dispatch)
                }
            }
            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = EisenColors.Border)
        }
        progress()
        item("planner") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (weigh) MorningWeight(model, dispatch)
                if (moment == TodayMoment.FINISHED) {
                    val protein = todayProtein(model)
                    HorizontalDivider(color = EisenColors.Border)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Food, null)
                        Text("Protein · ${protein.label}",
                            Modifier.weight(1f), color = EisenColors.MutedForeground)
                        TextButton(onClick = { dispatch(Msg.Food.OpenAdd) }) { Text("Log food") }
                    }
                    if (view.visit != null) VisitFocus(model, view.visit, false, dispatch)
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (moment == TodayMoment.PLAN && view.visit == null) OpenDayFocus(model, view.next, dispatch) { planner = true }
                PlannerCard(model, dispatch)
                WeekStrip(model, dispatch)
                FoodTodayCard(model, dispatch)
                if (!weigh && model.state.morningWeighIn) WeightCardRow(weightCard(model)) { dispatch(Msg.Weight.Open()) }
                if (moment != TodayMoment.ACTIVE) LastActivity(model, dispatch)
            }
        }
    }
}

@Composable
private fun LastActivity(model: Model, dispatch: (Msg) -> Unit) {
    model.state.activitySessions.firstOrNull()?.let { last ->
        EisenCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Eyebrow("Last activity session")
                Text(last.routine.name, style = MaterialTheme.typography.titleLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    last.routine.blocks.map { it.sport }.distinctBy { it.lowercase() }.forEach { sport ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(sportIcon(sport), contentDescription = null, Modifier.size(20.dp), tint = EisenColors.Primary)
                            Text(sport, color = EisenColors.MutedForeground)
                        }
                    }
                }
                FilledTonalButton(onClick = { dispatch(Msg.Activities.Repeat(last.id)) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Repeat · ${last.routine.minutes} min")
                }
            }
        }
    }
}

@Composable
internal fun ShareButton(workout: Workout, history: List<Workout>) {
    var sharing by rememberSaveable { mutableStateOf(false) }
    FilledTonalButton(
        onClick = { sharing = true },
        modifier = Modifier.fillMaxWidth().height(ButtonHeight),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = EisenColors.Muted, contentColor = EisenColors.Foreground),
    ) {
        Text("Share workout", fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
    if (sharing) ShareWorkoutSheet(workout, history, onDismiss = { sharing = false })
}

@Composable
private fun NextCard(model: Model, dispatch: (Msg) -> Unit, selected: String? = null) {
    val active = model.state.active
    val routines = model.state.routines
    val next = nextRoutine(model)
    val rows = rows(model)
    var expanded by rememberSaveable(active?.id) { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        // Children pad themselves, so the chip row can scroll to the card's edges.
        Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val inset = Modifier
            val onTint = EisenColors.MutedForeground
            if (active == null) Eyebrow("Next up", inset, color = onTint)
            else {
                val sets = active.exercises.flatMap { it.sets }
                val done = sets.count { it != null }
                Text("$done of ${counted(sets.size, "set")} logged", color = EisenColors.Primary)
                if (sets.isNotEmpty()) io.github.alexanderop.eisen.core.ui.ProgressTrack(done.toFloat() / sets.size, EisenColors.Primary)
            }
            if (active == null && routines.size > 1 && (expanded || rows.isEmpty())) {
                ChipRow(Modifier.fillMaxWidth(), selected = routines.indexOfFirst { it.id == next.id }) {
                    items(routines, key = { it.id }) { routine ->
                        FilterChip(
                            selected = routine.id == next.id,
                            onClick = { expanded = true; dispatch(Msg.Routines.Select(routine.id)) },
                            label = { Text(routine.name, Modifier.widthIn(max = ChipLabelMax), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = EisenColors.Muted,
                                labelColor = EisenColors.MutedForeground,
                                selectedContainerColor = EisenColors.Primary,
                                selectedLabelColor = EisenColors.OnPrimary,
                            ),
                            border = null,
                        )
                    }
                }
            }
            if (active != null) {
                val current = active.exercises.firstOrNull { it.id == (selected ?: model.rest?.exerciseId) }
                    ?: active.exercises.firstOrNull { null in it.sets }
                current?.let { log ->
                    val set = log.sets.indexOfFirst { it == null }
                    val note = if (set < 0) "Complete" else "Set ${set + 1} of ${log.sets.size}"
                    Text("${log.name} · $note", color = EisenColors.MutedForeground)
                }
            }
            if (active != null || (rows.isEmpty() && routines.size == 1)) Text(
                active?.name ?: next.name,
                modifier = inset.semantics { heading() },
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp,
            )
            if (rows.isNotEmpty() && active != null) {
                Text(
                    "${counted(rows.size, "exercise")} · ${counted(rows.sumOf { it.sets }, "set")}",
                    modifier = inset,
                    color = onTint.copy(alpha = 0.8f),
                    fontSize = 15.sp,
                )
            }
            if (rows.isEmpty()) {
                Text(
                    "Add exercises to this routine in Train.",
                    modifier = inset.padding(vertical = 12.dp),
                    color = EisenColors.MutedForeground,
                )
            } else {
                val preview = if (expanded) "Hide exercises" else "View exercises"
                if (active == null) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f).clickable { expanded = !expanded }.heightIn(min = 48.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(next.name, Modifier.weight(1f, fill = false),
                                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Icon(if (expanded) Icons.ChevronUp else Icons.ChevronDown, preview)
                            }
                            Text("${counted(rows.size, "exercise")} · ${counted(rows.sumOf { it.sets }, "set")}",
                                color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (!largeText()) StartWorkout(dispatch, Modifier, true)
                    }
                } else {
                    TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp)) { Text(preview) }
                }
                if (expanded) Column(inset.padding(top = 4.dp)) {
                    rows.forEach { row ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExerciseTile(row.image, row.name, size = 40.dp)
                            if (largeText()) {
                                Column(Modifier.weight(1f)) {
                                    Text(row.name)
                                    Text("${row.sets}×${targetText(row.reps, row.timed)} · ${row.load}", color = EisenColors.MutedForeground)
                                }
                                return@Row
                            }
                            Text(row.name, modifier = Modifier.weight(1f))
                            Text("${row.sets}×${targetText(row.reps, row.timed)}", color = EisenColors.MutedForeground, style = LocalTextStyle.current.merge(TabularNumbers))
                            Text(
                                row.load,
                                modifier = Modifier.widthIn(min = 76.dp),
                                maxLines = 1,
                                style = LocalTextStyle.current.merge(TabularNumbers),
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                            )
                        }
                    }
                }
            }
            val button = inset.fillMaxWidth().height(ButtonHeight)
            if (active != null) {
                Button(onClick = { dispatch(Msg.Nav.OpenWorkout) }, modifier = button, shape = MaterialTheme.shapes.medium) {
                    Text("Resume workout", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                // The same question and Undo as the workout screen's menu, see WorkoutSessionHost.
                TextButton(
                    onClick = { dispatch(Msg.Workout(WorkoutEvent.RequestDiscard)) },
                    modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = EisenColors.Destructive),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Text("Discard workout", style = MaterialTheme.typography.labelLarge)
                }
            } else if (largeText() || rows.isEmpty()) {
                StartWorkout(dispatch, button, rows.isNotEmpty())
            }
        }
    }
}

@Composable
private fun StartWorkout(dispatch: (Msg) -> Unit, modifier: Modifier, enabled: Boolean) {
    Button(onClick = { dispatch(Msg.Workout(WorkoutEvent.Start)) }, enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp), shapes = pressShapes(14.dp)) {
        Text("Start workout", fontWeight = FontWeight.Bold)
    }
}
