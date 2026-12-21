package io.github.alexanderop.eisen.feature.workout.ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

private enum class Panel { LIST, EDIT, LOAD, REVIEW }

@Composable
internal fun FocusWorkout(
    model: Model, run: Run, records: Set<String>, dispatch: (Msg) -> Unit,
    selected: String?, onSelect: (String) -> Unit, onAdd: () -> Unit, onReplace: (String) -> Unit, onOverview: () -> Unit, onWarmup: () -> Unit,
) {
    val workout = run.workout
    val logs = workout.exercises
    if (logs.isEmpty()) return
    val index = logs.indexOfFirst { it.id == selected }.coerceAtLeast(0)
    val log = logs[index]
    val next = log.sets.indexOfFirst { it == null }
    val following = (1 until logs.size).map { logs[(index + it) % logs.size] }.firstOrNull { null in it.sets }
    var panel by rememberSaveable(workout.id) { mutableStateOf<Panel?>(null) }
    var editing by rememberSaveable { mutableIntStateOf(0) }
    val rest = model.rest?.takeIf { it.exerciseId == log.id && it.endsAt > model.now && next >= 0 }
    val previous = rest?.set ?: log.sets.indexOfLast { it != null }.takeIf { it >= 0 }
    val history = remember(model.state.history, log.id) { lastTime(model.state.history, log.id) }
    val image = findExercise(model, log.id)?.image
    val inline = !log.timed && next >= 0 && rest == null
    val unit = workout.unit
    val fresh = logs.all { !isStarted(it) } && model.state.history.isEmpty()
    val firstRest = model.state.history.isEmpty() && logs.sumOf { entry -> entry.sets.count { it != null } } == 1
    val draft = rememberSaveable(workout.id, log.id, next, log.weight, rest != null, saver = SetDraft.Saver) {
        SetDraft(log.repFloor ?: log.targetReps ?: lastReps(model.state.history, log.id, next)?.coerceIn(0, MAX_LOGGED_REPS) ?: FIRST_MAX_REPS,
            log.weight, previous == null)
    }
    fun send(event: WorkoutEvent) = dispatch(Msg.Workout(event))
    fun edit(set: Int) {
        editing = set
        panel = Panel.EDIT
    }
    fun select(id: String) {
        if (id != log.id && model.rest != null) dispatch(Msg.Rest.Dismiss)
        onSelect(id)
        panel = null
    }
    // A bounce on Log must not hit End rest or Next in the same position.
    var lastPrimary by remember(log.id, log.sets.size) { mutableLongStateOf(-SET_TAP_GUARD_MILLIS) }
    fun primary() {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastPrimary < SET_TAP_GUARD_MILLIS) return
        if (rest == null && next >= 0) lastPrimary = now
        when {
            rest != null -> dispatch(Msg.Rest.Dismiss)
            next < 0 && following != null -> select(following.id)
            next < 0 -> panel = Panel.REVIEW
            inline -> dispatch(Msg.WorkoutScreen.LogSet(log.id, next, draft.reps, draft.weight, draft.remaining))
            else -> send(WorkoutEvent.TapSet(index, next))
        }
    }

    // Only the open sheet should expose its actions, especially when it also contains effort choices.
    Column(Modifier.fillMaxSize().background(EisenColors.Background).windowInsetsPadding(WindowInsets.safeDrawing)
        .then(if (panel != null) Modifier.clearAndSetSemantics { } else Modifier)) {
        val large = largeText()
        Row(Modifier.fillMaxWidth().padding(end = 12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { dispatch(Msg.Nav.CloseWorkout) }, modifier = if (large) Modifier.weight(1f) else Modifier) {
                LeadingIcon(Icons.ChevronDown)
                Text("Hide workout", maxLines = 1, autoSize = TextAutoSize.StepBased(12.sp, 15.sp))
            }
            if (!large) {
                Text(workout.name, Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Elapsed(model.now, workout.startedAt)
            }
            TextButton(onClick = { panel = Panel.REVIEW }) { LeadingIcon(Icons.Finish); Text("Finish", fontWeight = FontWeight.Bold) }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp)) {
            val compact = maxHeight < 680.dp || largeText()
            val few = log.sets.size <= 3
            // Reserve room for the clock and rating during both phases so the table stays in place.
            val controlsHeight = when {
                compact -> 202.dp
                few -> 276.dp
                else -> 256.dp
            }
            val showArt = !largeText() && (maxHeight >= 680.dp || (few && maxHeight >= 560.dp))
            // Leave a reachable list in landscape and at very large font sizes.
            val short = maxHeight < 480.dp || largeText()
            val scroll = key(log.id, next, rest != null) { rememberScrollState() }
            val layout = if (short) Modifier.verticalScroll(scroll).heightIn(min = maxHeight) else Modifier.fillMaxSize()
            val stacked = large || maxWidth < 340.dp
            Column(layout) {
                if (stacked) ExerciseProgress(logs, index, following, compact) { panel = Panel.LIST }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly) {
                    if (!stacked) Box(Modifier.weight(1f)) {
                        ExerciseProgress(logs, index, following, compact) { panel = Panel.LIST }
                    }
                    if (log.sets.size < MAX_SETS) TextButton(onClick = { send(WorkoutEvent.AddSet(log.id)) }) { LeadingIcon(Icons.AddSet); Text("Add set") }
                    if (next >= 0 && following != null) TextButton(onClick = {
                        dispatch(Msg.WorkoutScreen.SettleNow)
                        send(WorkoutEvent.Defer(index))
                        select(following.id)
                    }) { LeadingIcon(Icons.Later); Text("Do later") }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = if (compact) 4.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(log.name, Modifier.fillMaxWidth().semantics { heading() }, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            fontSize = if (compact) 24.sp else 30.sp, lineHeight = if (compact) 27.sp else 34.sp,
                            fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp)
                        var summaryIcon: ImageVector? = null
                        val summary = when {
                            fresh && !log.timed -> if (log.equipment == Equipment.BODYWEIGHT) "Adjust reps to match your set" else "Check your weight and adjust reps"
                            rest != null && firstRest -> "You can edit your set during rest"
                            next < 0 && model.state.history.isEmpty() && logs.count { isDone(it) } == 1 -> "Continue or add another set"
                            log.light -> "Lighter session · Usual plan resumes next time"
                            log.repFloor != null -> "${counted(log.sets.size, "set")} · ${log.goalText()} per set"
                            history != null -> {
                                summaryIcon = Icons.Previous
                                "Last time · $history"
                            }
                            !log.timed && log.equipment != Equipment.BODYWEIGHT && previous == null -> {
                                summaryIcon = Icons.First
                                "First time · Check your weight"
                            }
                            log.timed -> targetText(log.targetReps, true)
                            workout.routineId == FREE_WORKOUT -> "Log the reps you completed"
                            log.targetReps == null -> "Max reps"
                            else -> "${counted(log.sets.size, "set")} · ${counted(log.targetReps, "rep")}"
                        }
                        if (large) Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(workout.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Elapsed(model.now, workout.startedAt)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!compact) summaryIcon?.let { LeadingIcon(it, EisenColors.MutedForeground) }
                            Text(summary, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium,
                                maxLines = if (compact && !large) 1 else 3, overflow = TextOverflow.Ellipsis)
                        }
                        if (log.id in records) RecordBadge("New record")
                    }
                    if (showArt && image != null) ExerciseTile(image, log.name, size = 72.dp)
                }
                val sets: @Composable ColumnScope.() -> Unit = {
                    key(log.id) {
                        FocusSets(log, workout.unit, next, model.settings.trackRir,
                            if (short) Modifier.height(150.dp) else Modifier.weight(1f), follow = !short) { set ->
                            if (log.timed && log.sets[set] == null) send(WorkoutEvent.TapSet(index, set)) else edit(set)
                        }
                    }
                }
                if (!short) sets()
                Column(
                    Modifier.fillMaxWidth().heightIn(min = controlsHeight)
                        .padding(vertical = if (compact) 2.dp else 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    if (rest != null) {
                        InlineClock(rest, model.now, next, log, workout.unit, compact, dispatch)
                        rest.set?.let { plateChange(log.weightAt(it), log.weight, log.equipment, model.settings) }
                            ?.let { Hint(it) }
                        if (previous != null && model.settings.trackRir && canRate(log, previous)) {
                            Text("Set ${previous + 1} · Reps in reserve · Optional", Modifier.fillMaxWidth().padding(top = if (compact) 4.dp else 12.dp, bottom = 5.dp),
                                fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            EffortChoices(rirOf(log, previous)) { send(WorkoutEvent.RateSet(index, previous, it)) }
                        }
                    } else {
                        if (inline) key(log.id, next) {
                            SetInputs(log, next, draft, model, compact)
                        } else Target(log, next, following, model) { panel = Panel.LOAD }
                        if (next < 0 && model.settings.trackRir && canRate(log, log.sets.lastIndex)) {
                            Text("Last set · How many more reps could you do?", style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 6.dp))
                            EffortChoices(rirOf(log, log.sets.lastIndex)) { send(WorkoutEvent.RateSet(index, log.sets.lastIndex, it)) }
                        }
                        if (next < 0 && workout.routineId == FREE_WORKOUT) {
                            TextButton(onClick = onAdd) { LeadingIcon(Icons.AddExercise); Text("Add exercise") }
                        }
                    }
                }
                if (short) sets()
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (previous != null && !inline) {
                FocusAction("Edit set ${previous + 1}", Modifier.weight(1f)) { edit(previous) }
            }
            val title = when {
                rest != null -> "End rest"
                next < 0 -> following?.let { "Next · ${it.name}" } ?: "Review workout"
                log.timed -> "Start hold"
                else -> "Log ${fmtLoad(log.equipment, draft.weight, unit)} × ${counted(draft.reps, "rep")}"
            }
            Button(
                onClick = ::primary, modifier = Modifier.weight(1.15f).heightIn(min = 56.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                shape = MaterialTheme.shapes.medium,
                colors = if (rest == null) ButtonDefaults.buttonColors() else
                    ButtonDefaults.buttonColors(containerColor = EisenColors.Rest, contentColor = EisenColors.Background),
            ) {
                if (next >= 0 && rest == null && !log.timed && log.targetReps != null && !largeText()) {
                    Icon(Icons.Check, null, Modifier.padding(end = 6.dp).size(18.dp))
                }
                Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    autoSize = TextAutoSize.StepBased(12.sp, 17.sp), fontWeight = FontWeight.Bold)
            }
        }
    }
    fun close() { panel = null }
    when (panel) {
        Panel.LIST -> ExerciseList(workout, index, model, ::select, ::close, onOverview, onWarmup,
            add = { close(); onAdd() },
            replace = { close(); onReplace(log.id) },
            move = { from, to -> send(WorkoutEvent.Move(from, to, inWorkoutOrder = true)) },
            addSet = { close(); send(WorkoutEvent.AddSet(log.id)) })
        Panel.EDIT, Panel.LOAD -> FocusEditor(log, index, if (panel == Panel.EDIT) editing else null, model, run.lastRir, ::send, { dispatch(Msg.WorkoutScreen.ClearSet(log.id, editing)) }, ::close)
        Panel.REVIEW -> WorkoutReview(workout, ::close) {
            close()
            send(WorkoutEvent.FinishReviewed)
        }
        null -> Unit
    }
}

@Composable
private fun Elapsed(now: Long, start: Long) {
    val seconds = ((now - start).coerceAtLeast(0) / 1000).toInt()
    Icon(Icons.Timer, null, Modifier.size(16.dp), tint = EisenColors.MutedForeground)
    Text(formatClock(seconds), Modifier.padding(start = 4.dp), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun FocusAction(title: String, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick, modifier = modifier.heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        border = BorderStroke(1.dp, EisenColors.MutedForeground.copy(alpha = .35f)),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = EisenColors.Muted, contentColor = EisenColors.Foreground),
    ) {
        if (!largeText()) Icon(Icons.Pencil, null, Modifier.padding(end = 6.dp).size(16.dp))
        Text(title, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, maxLines = 2, autoSize = TextAutoSize.StepBased(12.sp, 16.sp))
    }
}

@Composable
private fun Target(log: ExerciseLog, next: Int, following: ExerciseLog?, model: Model, edit: () -> Unit) {
    val unit = model.settings.unit
    if (next < 0) {
        Eyebrow("Exercise complete", color = EisenColors.Primary)
        Text(if (log.timed) holdText(longestHold(log)) else "${counted(log.sets.size, "set")} · ${counted(totalReps(log), "rep")}",
            style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(vertical = 8.dp))
        Hint(following?.let { "Up next · ${it.name}" } ?: "All exercises complete")
        return
    }
    Eyebrow("Set ${next + 1} of ${log.sets.size}", color = EisenColors.Primary)
    val body = log.equipment == Equipment.BODYWEIGHT
    val metric = buildAnnotatedString {
        if (body && log.weight == 0.0) withStyle(SpanStyle(fontSize = .56.em)) { append("BW") }
        else {
            if (body) append("+")
            append(formatNumber(log.weight))
            withStyle(SpanStyle(fontSize = .44.em)) { append(" ${unit.label}") }
        }
        withStyle(SpanStyle(fontSize = .64.em, color = EisenColors.MutedForeground)) { append(" × ") }
        append(log.goalText())
    }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClickLabel = "Change working weight", onClick = edit)
            .semantics { contentDescription = "Working weight" }.padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(metric, fontWeight = FontWeight.ExtraBold, maxLines = 1, autoSize = TextAutoSize.StepBased(16.sp, 50.sp))
    }
    Hint("Tap Start hold when ready")
}

@Composable
private fun InlineClock(rest: RestState, now: Long, next: Int, log: ExerciseLog, unit: WeightUnit, compact: Boolean, dispatch: (Msg) -> Unit) {
    val remaining = restSecondsLeft(rest, now)
    val logged = rest.set?.let { log.sets.getOrNull(it) }
    val missed = logged != null && log.targetReps != null && logged < log.minimumReps
    if (missed) Text(rest.note, style = MaterialTheme.typography.bodyMedium, color = EisenColors.Warn)
    else Text("REST REMAINING", fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold, color = EisenColors.Rest)
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        RestAdjustment(false) { dispatch(Msg.Rest.Shorten) }
        Text(formatClock(remaining), Modifier.weight(1f), fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
            maxLines = 1, autoSize = TextAutoSize.StepBased(18.sp, if (compact) 50.sp else 68.sp), style = TabularNumbers)
        RestAdjustment(true) { dispatch(Msg.Rest.Lengthen) }
    }
    val total = (rest.endsAt - rest.startedAt).coerceAtLeast(1)
    ProgressTrack((rest.endsAt - now).toFloat() / total, EisenColors.Rest, height = 4.dp)
    Text("Next up · Set ${next + 1} · ${fmtLoad(log.equipment, log.weight, unit)} × ${log.goalText()}",
        Modifier.padding(top = if (compact) 3.dp else 6.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
}

@Composable
private fun RestAdjustment(more: Boolean, onClick: () -> Unit) {
    TextButton(onClick, Modifier.size(width = 64.dp, height = 52.dp).semantics {
        contentDescription = if (more) "Rest 15 seconds more" else "Rest 15 seconds less"
    }, shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, EisenColors.Rest.copy(alpha = .35f)),
        contentPadding = PaddingValues(horizontal = 5.dp), colors = ButtonDefaults.textButtonColors(
            containerColor = EisenColors.Rest.copy(alpha = .12f), contentColor = EisenColors.Rest,
        )) { Text(if (more) "+15s" else "−15s", fontWeight = FontWeight.Bold, maxLines = 1, autoSize = TextAutoSize.StepBased(11.sp, 17.sp)) }
}
