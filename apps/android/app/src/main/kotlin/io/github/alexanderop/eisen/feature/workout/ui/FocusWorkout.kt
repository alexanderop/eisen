package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
import androidx.compose.ui.platform.testTag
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

private enum class Panel { LIST, SETS, PLATES, EDIT, LOAD, REVIEW, HEART }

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
    val previous = rest?.set?.takeIf { log.sets.getOrNull(it) != null } ?: log.sets.indexOfLast { it != null }.takeIf { it >= 0 }
    val history = remember(model.state.history, log.id) { lastTime(model.state.history, log.id) }
    val image = findExercise(model, log.id)?.image
    val inline = !log.timed && next >= 0 && rest == null
    val unit = workout.unit
    val fresh = logs.all { !isStarted(it) } && model.state.history.isEmpty()
    val firstRest = model.state.history.isEmpty() && logs.sumOf { entry -> entry.sets.count { it != null } } == 1
    // Keep a draft with its lift when the lifter switches equipment or reorders the list.
    val draft = logs.map { lift ->
        key(lift.id) {
            val set = lift.sets.indexOfFirst { it == null }
            rememberSaveable(workout.id, set, lift.weight, saver = SetDraft.Saver) {
                val reps = lift.repFloor ?: lift.targetReps ?: lastReps(model.state.history, lift.id, set)
                    ?.coerceIn(0, MAX_LOGGED_REPS) ?: FIRST_MAX_REPS
                SetDraft(reps, lift.weight, !isStarted(lift))
            }
        }
    }[index]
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
    fun openHeart() {
        // A separate deliberate action breaks the Log → End rest double-tap sequence.
        // On return from the sheet the lifter can end rest immediately.
        lastPrimary = -SET_TAP_GUARD_MILLIS
        panel = Panel.HEART
    }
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
        FocusHeader(model, workout.name, workout.startedAt, large, onHide = { dispatch(Msg.Nav.CloseWorkout) },
            onHeart = ::openHeart, onFinish = { panel = Panel.REVIEW })
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp)) {
            val compact = maxHeight < 680.dp || largeText()
            val scroll = key(log.id, next, rest != null) { rememberScrollState() }
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = maxHeight)) {
                ExerciseProgress(logs, index, following) { panel = Panel.LIST }
                Row(Modifier.fillMaxWidth().padding(vertical = if (compact) 4.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(log.name, Modifier.fillMaxWidth().semantics { heading() }, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            fontSize = if (compact) 24.sp else 30.sp, lineHeight = if (compact) 27.sp else 34.sp,
                            fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp)
                        var summaryIcon: ImageVector? = null
                        val summary = when {
                            fresh && !log.timed -> if (log.equipment == Equipment.BODYWEIGHT) stringResource(R.string.ui_adjust_reps_to_match_your_set) else stringResource(R.string.ui_check_your_weight_and_adjust_reps)
                            rest != null && firstRest -> stringResource(R.string.ui_you_can_edit_your_set_during_rest)
                            next < 0 && model.state.history.isEmpty() && logs.count { isDone(it) } == 1 -> stringResource(R.string.ui_continue_or_add_another_set)
                            previous != null && !log.timed -> {
                                val load = fmtLoad(log.equipment, log.weightAt(previous), unit)
                                "Last set · $load × ${counted(requireNotNull(log.sets[previous]), "rep")}"
                            }
                            log.light -> stringResource(R.string.ui_lighter_session_usual_plan_resumes_next_time)
                            log.comeback -> stringResource(R.string.comeback_rir_hint)
                            log.repFloor != null -> "${counted(log.sets.size, "set")} · ${log.goalText()} per set"
                            history != null -> {
                                summaryIcon = Icons.Previous
                                "Last time · $history"
                            }
                            !log.timed && log.equipment != Equipment.BODYWEIGHT && previous == null -> {
                                summaryIcon = Icons.First
                                stringResource(R.string.ui_first_time_check_your_weight)
                            }
                            log.timed -> targetText(log.targetReps, true)
                            workout.routineId == FREE_WORKOUT -> stringResource(R.string.ui_log_the_reps_you_completed)
                            log.targetReps == null -> stringResource(R.string.ui_max_reps)
                            else -> "${counted(log.sets.size, "set")} · ${counted(log.targetReps, "rep")}"
                        }
                        if (large) Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(workout.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Elapsed(model.now, workout.startedAt)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!compact) summaryIcon?.let { LeadingIcon(it, EisenColors.MutedForeground) }
                            Text(summary, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium,
                                maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        if (log.id in records) Text(stringResource(R.string.shared_new_record), fontWeight = FontWeight.Bold)
                    }
                    if (!large && image != null) ExerciseTile(image, log.name, size = if (compact) 52.dp else 72.dp)
                }
                SetProgress(log, next, rest != null) { panel = Panel.SETS }
                Column(
                    Modifier.fillMaxWidth().padding(vertical = if (compact) 6.dp else 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    if (rest != null) {
                        InlineClock(rest, model.now, next, log, workout.unit, compact, dispatch)
                        rest.set?.let { plateChange(log.weightAt(it), log.weight, log.equipment, model.settings) }
                            ?.let { Hint(it) }
                        if (!compact) RestHeartCard(model, ::openHeart)
                        if (previous != null && model.settings.trackRir && canRate(log, previous)) {
                            EffortPrompt(previous, rirOf(log, previous)) { send(WorkoutEvent.RateSet(index, previous, it)) }
                        }
                        if (compact) RestHeartCard(model, ::openHeart)
                    } else {
                        if (inline) key(log.id, next) {
                            SetInputs(log, draft, model) { panel = Panel.PLATES }
                        } else Target(log, next, following, model) { panel = Panel.LOAD }
                        if (next < 0 && previous != null && model.settings.trackRir && canRate(log, previous)) {
                            EffortPrompt(previous, rirOf(log, previous)) { send(WorkoutEvent.RateSet(index, previous, it)) }
                        }
                        if (next < 0 && workout.routineId == FREE_WORKOUT) {
                            TextButton(onClick = onAdd, colors = ButtonDefaults.textButtonColors(contentColor = EisenColors.Foreground)) {
                                LeadingIcon(Icons.AddExercise)
                                Text(stringResource(R.string.shared_add_exercise))
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (previous != null && !inline) {
                FocusAction(stringResource(R.string.ui_edit_set_1_s, previous + 1), Modifier.weight(1f)) { edit(previous) }
            }
            val title = when {
                rest != null -> stringResource(R.string.ui_end_rest)
                next < 0 -> following?.let { stringResource(R.string.ui_next_1_s, it.name) } ?: stringResource(R.string.ui_review_workout)
                log.timed -> stringResource(R.string.ui_start_hold)
                else -> pluralStringResource(R.plurals.log_reps, draft.reps, fmtLoad(log.equipment, draft.weight, unit), draft.reps)
            }
            Button(
                onClick = ::primary, modifier = Modifier.weight(1.15f).heightIn(min = 56.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                if (rest != null && !large) LeadingIcon(Icons.Skip)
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
            defer = if (next < 0 || following == null) null else ({
                dispatch(Msg.WorkoutScreen.SettleNow)
                send(WorkoutEvent.Defer(index))
                select(following.id)
            }),
            add = { close(); onAdd() },
            replace = { close(); onReplace(log.id) },
            move = { from, to -> send(WorkoutEvent.Move(from, to, inWorkoutOrder = true)) },
            addSet = { close(); send(WorkoutEvent.AddSet(log.id)) })
        Panel.SETS -> WorkoutSheet(log.name, ::close) {
            FocusSets(log, unit, next, model.settings.trackRir) { set ->
                if (log.timed && log.sets[set] == null) {
                    close()
                    send(WorkoutEvent.TapSet(index, set))
                } else edit(set)
            }
            if (log.sets.size < MAX_SETS) SecondaryButton(stringResource(R.string.shared_add_set)) {
                close()
                send(WorkoutEvent.AddSet(log.id))
            }
        }
        Panel.PLATES -> PlateGuide(log, draft, model, ::close)
        Panel.EDIT, Panel.LOAD -> FocusEditor(log, index, if (panel == Panel.EDIT) editing else null, model, run.lastRir, ::send, { dispatch(Msg.WorkoutScreen.ClearSet(log.id, editing)) }, ::close)
        Panel.HEART -> StrengthHeartSheet(model, dispatch, ::close)
        Panel.REVIEW -> WorkoutReview(workout, ::close) {
            close()
            send(WorkoutEvent.FinishReviewed)
        }
        null -> Unit
    }
}

/** The single-line status bar keeps the rest of the focus screen independent of connection UI. */
@Composable
private fun FocusHeader(
    model: Model, name: String, startedAt: Long, large: Boolean,
    onHide: () -> Unit, onHeart: () -> Unit, onFinish: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(end = 12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        ActionIcon(Icons.ChevronDown, stringResource(R.string.ui_hide_workout), onClick = onHide, tint = EisenColors.Foreground)
        if (large) Spacer(Modifier.weight(1f)) else {
            Text(name, Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        StrengthHeartIcon(model, onHeart)
        if (!large) Elapsed(model.now, startedAt)
        TextButton(onClick = onFinish) { LeadingIcon(Icons.Finish); Text(stringResource(R.string.shared_finish), fontWeight = FontWeight.Bold) }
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
        Text(if (log.timed) holdText(longestHold(log)) else "${counted(log.sets.size, "set")} · ${counted(totalReps(log), "rep")}",
            style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(vertical = 8.dp))
        if (following == null) Hint(stringResource(R.string.ui_all_exercises_complete))
        return
    }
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
    Hint(stringResource(R.string.ui_tap_start_hold_when_ready))
}

@Composable
private fun InlineClock(rest: RestState, now: Long, next: Int, log: ExerciseLog, unit: WeightUnit, compact: Boolean, dispatch: (Msg) -> Unit) {
    val remaining = restSecondsLeft(rest, now)
    val clockColor = restCountdownColor(remaining)
    val logged = rest.set?.let { log.sets.getOrNull(it) }
    val missed = logged != null && log.targetReps != null && logged < log.minimumReps
    if (missed) Text(rest.note, style = MaterialTheme.typography.bodyMedium, color = EisenColors.Foreground)
    else Text(stringResource(R.string.ui_rest_remaining), fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold, color = clockColor)
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        RestAdjustment(false) { dispatch(Msg.Rest.Shorten) }
        Text(formatClock(remaining), Modifier.weight(1f).testTag("inline-rest-countdown"), fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
            color = clockColor, maxLines = 1, autoSize = TextAutoSize.StepBased(18.sp, if (compact) 50.sp else 68.sp), style = TabularNumbers)
        RestAdjustment(true) { dispatch(Msg.Rest.Lengthen) }
    }
    val total = (rest.endsAt - rest.startedAt).coerceAtLeast(1)
    ProgressTrack((rest.endsAt - now).toFloat() / total, clockColor, height = 4.dp)
    val upcoming = if (log.sets.count { it == null } == 1) stringResource(R.string.ui_final_set) else stringResource(R.string.ui_set_1_s, next + 1)
    Text("Next up · $upcoming · ${fmtLoad(log.equipment, log.weight, unit)} × ${log.goalText()}",
        Modifier.padding(top = if (compact) 3.dp else 6.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
}

@Composable
private fun RestAdjustment(more: Boolean, onClick: () -> Unit) {
    TextButton(onClick, Modifier.size(width = 64.dp, height = 52.dp).semantics {
        contentDescription = if (more) "Rest 15 seconds more" else "Rest 15 seconds less"
    }, shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, EisenColors.Foreground.copy(alpha = .35f)),
        contentPadding = PaddingValues(horizontal = 5.dp), colors = ButtonDefaults.textButtonColors(
            containerColor = EisenColors.Muted, contentColor = EisenColors.Foreground,
        )) { Text(if (more) "+15s" else "−15s", fontWeight = FontWeight.Bold, maxLines = 1, autoSize = TextAutoSize.StepBased(11.sp, 17.sp)) }
}
