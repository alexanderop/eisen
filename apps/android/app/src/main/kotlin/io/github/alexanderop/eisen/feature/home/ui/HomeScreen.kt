package io.github.alexanderop.eisen.feature.home.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.feature.workout.completedLoad
import androidx.compose.ui.text.style.TextOverflow
import io.github.alexanderop.eisen.core.ui.ChipLabelMax
import io.github.alexanderop.eisen.core.ui.ChipRow
import io.github.alexanderop.eisen.feature.workout.minutes
import io.github.alexanderop.eisen.core.ui.largeText
import io.github.alexanderop.eisen.core.ui.ScreenBottom
import io.github.alexanderop.eisen.core.counted
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.feature.workout.Change
import io.github.alexanderop.eisen.feature.workout.ChangeKind
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.feature.workout.Outcome
import io.github.alexanderop.eisen.feature.workout.RIR_BOOST_FROM
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.workout.Workout
import io.github.alexanderop.eisen.app.elm.WorkoutEvent
import io.github.alexanderop.eisen.feature.workout.durationMinutes
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.findExercise
import io.github.alexanderop.eisen.app.elm.nextRoutine
import io.github.alexanderop.eisen.app.elm.progressOf
import io.github.alexanderop.eisen.app.elm.settings
import io.github.alexanderop.eisen.feature.workout.outcome
import io.github.alexanderop.eisen.feature.workout.recordIds
import io.github.alexanderop.eisen.core.holdText
import io.github.alexanderop.eisen.feature.workout.longestHold
import io.github.alexanderop.eisen.feature.workout.targetText
import io.github.alexanderop.eisen.feature.workout.totalReps
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.sportIcon
import io.github.alexanderop.eisen.core.ui.pressShapes
import io.github.alexanderop.eisen.core.ui.ExerciseTile
import io.github.alexanderop.eisen.core.ui.fmt
import io.github.alexanderop.eisen.core.ui.fmtLoad
import io.github.alexanderop.eisen.core.ui.ButtonHeight
import io.github.alexanderop.eisen.core.ui.EisenCard
import io.github.alexanderop.eisen.core.ui.TabularNumbers
import androidx.compose.material3.LocalTextStyle
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.core.ui.PillBadge
import io.github.alexanderop.eisen.feature.share.ui.ShareWorkoutSheet
import io.github.alexanderop.eisen.feature.food.ui.FoodTodayCard
import io.github.alexanderop.eisen.feature.food.ui.WeightCardRow
import io.github.alexanderop.eisen.app.elm.weightCard
import io.github.alexanderop.eisen.feature.awards.ui.SavedAwardsReveal
import io.github.alexanderop.eisen.app.elm.Tab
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
fun HomeScreen(model: Model, dispatch: (Msg) -> Unit, selectedExercise: String?) {
    val view = remember(model.state, model.now, model.zone) { todayView(model) }
    val moment = view.moment
    val morning = localMinute(model) < 720
    val weigh = model.state.morningWeighIn && morning && moment == TodayMoment.PLAN
    val history = model.state.history
    var planner by rememberSaveable { mutableStateOf(false) }
    if (planner) {
        val close = { planner = false }
        ModalBottomSheet(onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
            Planner(model, dispatch, close)
        }
    }
    val scroll = key(moment, view.visit?.occurrence?.planId) { rememberScrollState() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val page = maxHeight.coerceAtMost(780.dp)
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = ScreenBottom)) {
            Column(Modifier.fillMaxWidth().heightIn(min = page), verticalArrangement = Arrangement.SpaceBetween) {
                TodayHeader(model, view, dispatch)
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val recap = view.recap
                    val changes = model.lastChanges
                    when {
                        moment == TodayMoment.ACTIVE -> NextCard(model, dispatch, selectedExercise)
                        recap != null && recap.workout != null && changes != null ->
                            SavedCard(changes, recap.workout, history, model.settings.unit, onDismiss = { dispatch(Msg.Home.DismissSummary) }) { SavedAwardsReveal(model) }
                        recap != null -> RecapFocus(model, recap, dispatch)
                        view.next != null -> RestFocus(model, view.next, dispatch) { planner = true }
                        view.visit != null -> VisitFocus(model, view.visit, moment == TodayMoment.READY, dispatch)
                        else -> NextCard(model, dispatch)
                    }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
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
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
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

private fun changeText(kind: ChangeKind) = when (kind) {
    ChangeKind.UP -> "Up"
    ChangeKind.REPEAT -> "Repeat"
    ChangeKind.DELOAD -> "Deload"
}

/** Records the workout that was just saved set, as "Hack Squat 85kg", "Dips 30 reps" or "Plank 1:30". */
private fun records(workout: Workout, history: List<Workout>): List<String> {
    val ids = recordIds(history, 0)
    return workout.exercises.filter { it.id in ids }.map { log ->
        when {
            log.equipment != Equipment.BODYWEIGHT -> "${log.name} ${fmt(log.completedLoad(), workout.unit)}"
            log.timed -> "${log.name} ${holdText(longestHold(log))}"
            else -> "${log.name} ${counted(totalReps(log), "rep")}"
        }
    }
}

@Composable
private fun SavedCard(changes: List<Change>, workout: Workout?, history: List<Workout>, unit: WeightUnit, onDismiss: () -> Unit, awards: @Composable () -> Unit) {
    EisenCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Workout saved", modifier = Modifier.weight(1f).semantics { heading() }, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text("Dismiss", style = MaterialTheme.typography.labelLarge)
                }
            }
            if (workout != null) {
                val sets = workout.exercises.flatMap { it.sets }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // A saved workout always has an end time. The minimum of one minute matches the PWA.
                    Text("${durationMinutes(workout) ?: 1} min", style = MaterialTheme.typography.titleLarge)
                    Text("·", fontSize = 20.sp, color = EisenColors.MutedForeground)
                    Text("${sets.count { it != null }} of ${counted(sets.size, "set")}", style = MaterialTheme.typography.titleLarge)
                }
                val records = records(workout, history)
                if (records.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        PillBadge("New record")
                        Text(records.joinToString(", "), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            awards()
            if (changes.isEmpty()) {
                Text("No weight changes this time.", color = EisenColors.MutedForeground)
            } else {
                Column {
                    changes.forEachIndexed { index, change ->
                        if (index > 0) HorizontalDivider(color = EisenColors.Border)
                        ChangeRow(change, unit)
                    }
                }
            }
            if (workout != null) {
                val skipped = workout.exercises.filter { outcome(it) == Outcome.SKIPPED }.map { it.name }
                if (skipped.isNotEmpty()) {
                    Text("Skipped: ${skipped.joinToString(", ")}", color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                }
                ShareButton(workout, history)
            }
        }
    }
}

@Composable
private fun ChangeRow(change: Change, unit: WeightUnit) {
    val color = when (change.kind) {
        ChangeKind.UP -> EisenColors.Primary
        ChangeKind.DELOAD -> EisenColors.Warn
        ChangeKind.REPEAT -> Color.Unspecified
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(change.name)
            if (change.boosted) {
                Text("double jump · $RIR_BOOST_FROM+ in reserve", color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text(changeText(change.kind), color = EisenColors.MutedForeground)
        Text(fmt(change.to, unit), modifier = Modifier.width(76.dp), color = color, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
    }
}

/** Opens the sheet that shares the workout as a picture, a link or Markdown. */
@Composable
private fun ShareButton(workout: Workout, history: List<Workout>) {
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

    Column(Modifier.fillMaxWidth()) {
        // Children pad themselves, so the chip row can scroll to the card's edges.
        Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val inset = Modifier
            val onTint = EisenColors.MutedForeground
            if (active == null) Eyebrow("Next up", inset, color = onTint)
            else {
                val sets = active.exercises.flatMap { it.sets }
                val done = sets.count { it != null }
                Text("$done of ${counted(sets.size, "set")} logged", color = EisenColors.Primary)
                if (sets.isNotEmpty()) io.github.alexanderop.eisen.core.ui.ProgressTrack(done.toFloat() / sets.size, EisenColors.Primary)
            }
            if (active == null && routines.size > 1) {
                ChipRow(Modifier.fillMaxWidth(), selected = routines.indexOfFirst { it.id == next.id }) {
                    items(routines, key = { it.id }) { routine ->
                        FilterChip(
                            selected = routine.id == next.id,
                            onClick = { dispatch(Msg.Routines.Select(routine.id)) },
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
            if (active != null || routines.size == 1) Text(
                active?.name ?: next.name,
                modifier = inset.semantics { heading() },
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp,
            )
            if (rows.isNotEmpty()) {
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
                var expanded by rememberSaveable(active?.name, next.id) { mutableStateOf(false) }
                Row(inset.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!expanded && !largeText()) {
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            rows.take(3).forEach { row -> ExerciseTile(row.image, row.name, size = 32.dp) }
                        }
                    }
                    TextButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(0.dp),
                    ) { Text(if (expanded) "Hide exercises" else "View exercises") }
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
            } else {
                // A workout whose exercises were all deleted cannot start. The button stays put, like the PWA.
                // A workout that starts shows by itself.
                Button(
                    onClick = { dispatch(Msg.Workout(WorkoutEvent.Start)) },
                    enabled = rows.isNotEmpty(),
                    modifier = button,
                    shapes = pressShapes(14.dp),
                ) {
                    Text("Start workout", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}
