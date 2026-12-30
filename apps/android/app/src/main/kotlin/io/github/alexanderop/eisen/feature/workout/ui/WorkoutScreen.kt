package io.github.alexanderop.eisen.feature.workout.ui

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.core.ui.ActionIcon
import io.github.alexanderop.eisen.core.ui.LeadingIcon
import io.github.alexanderop.eisen.core.ui.moveActions
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.lastReps
import io.github.alexanderop.eisen.feature.workout.ExerciseLog
import io.github.alexanderop.eisen.app.elm.FinishReason
import io.github.alexanderop.eisen.app.elm.OrderedExercise
import io.github.alexanderop.eisen.app.elm.Session
import io.github.alexanderop.eisen.app.state.Settings
import io.github.alexanderop.eisen.app.elm.WorkoutEvent
import io.github.alexanderop.eisen.app.elm.canDefer
import io.github.alexanderop.eisen.app.elm.AddTarget
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.RestScreen
import io.github.alexanderop.eisen.app.elm.RestState
import io.github.alexanderop.eisen.app.elm.hold
import io.github.alexanderop.eisen.app.elm.repsQuestion
import io.github.alexanderop.eisen.app.elm.restScreen
import io.github.alexanderop.eisen.app.elm.exercises
import io.github.alexanderop.eisen.app.elm.findExercise
import io.github.alexanderop.eisen.app.elm.planFor
import io.github.alexanderop.eisen.app.elm.slot
import io.github.alexanderop.eisen.app.elm.settings
import io.github.alexanderop.eisen.core.isPlateLoaded
import io.github.alexanderop.eisen.app.elm.order
import io.github.alexanderop.eisen.core.ui.ChoiceGroup
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.RepsPicker
import io.github.alexanderop.eisen.core.ui.RepsPickerState
import io.github.alexanderop.eisen.core.ui.ReorderableItem
import io.github.alexanderop.eisen.core.ui.rememberHaptics
import io.github.alexanderop.eisen.core.ui.longPressToReorder
import io.github.alexanderop.eisen.core.ui.pathIcon
import io.github.alexanderop.eisen.core.ui.rememberLazyReorderState
import io.github.alexanderop.eisen.core.ui.ConfettiBurst
import io.github.alexanderop.eisen.app.elm.liveRecords
import io.github.alexanderop.eisen.app.elm.comebackOffer

private enum class Mode(val label: Int) { FOCUS(R.string.ui_focus), WORKOUT(R.string.ui_workout), WARMUP(R.string.shared_warmup) }

private val MoreVertical = pathIcon(
    "MoreVertical",
    "M12 7a2 2 0 1 0 0-4 2 2 0 0 0 0 4z",
    "M12 14a2 2 0 1 0 0-4 2 2 0 0 0 0 4z",
    "M12 21a2 2 0 1 0 0-4 2 2 0 0 0 0 4z",
    filled = true,
)

/**
 * The running workout. The exercise being worked on rises to the top, finished ones sink to the
 * bottom and fold up, so the top of the screen is what to do now. The exercise tapped last holds
 * its place for a moment ([Model.settling], decided by `update`); a manual order wins over the
 * rising. See `order` in `app/elm/WorkoutMachine.kt`.
 *
 * Kept here because it is presentation only: the Workout/Warmup switch, which exercise's edit sheet,
 * the picker and the menu are open, which finished cards are unfolded, and the scroll position.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutScreen(model: Model, dispatch: (Msg) -> Unit, selected: String?, select: (String?) -> Unit) {
    val session = model.session
    // Confirmations show on top of the running workout. A discarded one is closed by `update`.
    if (session !is Session.WithRun || session is Session.Discarded) return
    val run = session.run
    val workout = run.workout
    val settings = model.settings

    // The preview precedes every logging layout, including starts from Today and a scheduled visit.
    val comeback = if (session is Session.Running) comebackOffer(model.state, workout) else null
    if (comeback != null) {
        ComebackSheet(workout, comeback, settings.bar) { percent, fewer ->
            dispatch(Msg.WorkoutScreen.Comeback(workout.id, percent, fewer))
        }
        return
    }

    var mode by rememberSaveable(workout.id) { mutableStateOf(Mode.FOCUS) }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var replacing by rememberSaveable(workout.id) { mutableStateOf<String?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var heartOpen by rememberSaveable(workout.id) { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(emptySet<String>()) }
    val listState = rememberLazyListState()
    val picker = remember { RepsPickerState() }
    val haptics = rememberHaptics()

    // The lifter looks at the phone between sets without touching it; it must not go dark.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    fun send(event: WorkoutEvent) = dispatch(Msg.Workout(event))

    val settling = model.settling?.id
    val ordered = order(run, settling)
    // Keep the selected exercise through warmup and when completed rows move in the overview.
    val initialId by rememberSaveable(workout.id) {
        mutableStateOf(model.rest?.exerciseId ?: run.lastTap?.exerciseId ?: ordered.firstOrNull()?.log?.id)
    }
    val focusedId = (selected ?: initialId)?.takeIf { id -> ordered.any { it.log.id == id } }
        ?: ordered.firstOrNull()?.log?.id
    val doneCount = ordered.count { it.done }
    val openIds = ordered.filterNot { it.done }.map { it.log.id }
    // Numbers that were opened over a set no longer sit over it once the cards move: they close.
    LaunchedEffect(ordered.map { it.log.id }) { picker.close() }
    // The hold is explained on the first open exercise it picks reps for, until the lifter has done it once.
    val hintOn = if (model.state.pickedReps) null else ordered.firstOrNull { !it.done && !it.log.timed && it.log.targetReps != null }?.log?.id
    val quiet = followSettled(listState, settling.takeUnless { mode == Mode.FOCUS }, openIds.firstOrNull())

    /** Settles the exercise tapped last without the list following it: the lifter is placing cards. */
    fun quietly(msg: Msg) {
        if (settling != null) quiet.value = true
        dispatch(msg)
    }

    fun defer(index: Int) {
        send(WorkoutEvent.Defer(index))
        editing = null
    }

    fun actionsFor(row: OrderedExercise, position: Int): List<CustomAccessibilityAction> = buildList {
        if (row.done) return@buildList
        addAll(moveActions(position, openIds.size) { from, to ->
            quietly(Msg.WorkoutScreen.MoveBy(row.log.id, to - from))
        })
        if (canDefer(ordered, row)) add(CustomAccessibilityAction("Do later") { defer(row.index); true })
    }

    val reorder = rememberLazyReorderState(
        listState,
        keys = openIds,
        onMove = { from, to -> send(WorkoutEvent.Move(from, to)) },
        // Commits the card that is about to move, so the order under the finger holds still.
        onDragStart = { quietly(Msg.WorkoutScreen.SettleNow) },
    )

    // A record as the medals count it: a short burst of confetti over everything, no stop, and a word for TalkBack.
    val records = liveRecords(model)
    val celebration = rememberCelebration(records, workout)

    val hold = model.hold
    val holding = hold?.let { workout.exercises.getOrNull(it.exercise) }
    val restScreen = model.restScreen
    val rest = model.rest
    // A minimised one leaves the rest bar. The "set done" screen after the last set of an exercise has no rest.
    val resting = restScreen?.takeIf { it !is RestScreen.Minimised }?.let { workout.exercises.getOrNull(it.exercise) }

    Box(Modifier.fillMaxSize()) {
        // Under an open hold timer, rest screen or the numbers of a set the workout is out of reach, for TalkBack too.
        val covered = holding != null || resting != null || picker.pick != null || heartOpen
        if (mode == Mode.FOCUS) {
            // Inline rest uses the very same alarms and saved rest as the overview's minimised bar.
            LaunchedEffect(restScreen) {
                if (restScreen != null && restScreen !is RestScreen.Minimised) dispatch(Msg.Rest.Minimise)
            }
            Box(if (holding != null) Modifier.clearAndSetSemantics { } else Modifier) {
                // Keep tonal stepper controls neutral alongside the primary workout action.
                MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(
                    secondaryContainer = EisenColors.Muted, onSecondaryContainer = EisenColors.Foreground,
                )) {
                    FocusWorkout(
                        model, run, records, dispatch, focusedId, onSelect = select,
                        onAdd = { picking = true }, onReplace = { replacing = it; picking = true }, onOverview = { mode = Mode.WORKOUT }, onWarmup = { mode = Mode.WARMUP },
                    )
                }
            }
        } else Column(Modifier.fillMaxSize().background(EisenColors.Background).then(if (covered) Modifier.clearAndSetSemantics { } else Modifier)) {
            WorkoutOverviewHeader(model, workout.name, dispatch) { heartOpen = true }

            // The rest timer hangs below the header, at the top of the screen and away from the thumb.
            Box(Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
                val bottom = WindowInsets.navigationBars.union(WindowInsets.ime).asPaddingValues().calculateBottomPadding()
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottom + 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "mode") {
                        ModeSwitch(mode, onChange = { target ->
                            if (target == Mode.FOCUS) {
                                select(rest?.exerciseId ?: focusedId)
                            }
                            mode = target
                        })
                    }
                    if (mode == Mode.WORKOUT) {
                        ordered.forEachIndexed { position, row ->
                            if (row.done && position == ordered.size - doneCount) {
                                item(key = "done-title") {
                                    Text(
                                        "DONE · $doneCount OF ${ordered.size}",
                                        Modifier.animateItem().padding(top = 8.dp),
                                        color = EisenColors.MutedForeground,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp,
                                    )
                                }
                            }
                            item(key = row.log.id) {
                                ReorderableItem(reorder, key = row.log.id, shape = CardShape) {
                                    DeferSwipe(
                                        enabled = canDefer(ordered, row) && !reorder.isDragging,
                                        onDefer = { defer(row.index) },
                                    ) {
                                        ExerciseCard(
                                            item = row,
                                            first = position == 0,
                                            expanded = row.log.id in expanded,
                                            image = findExercise(model, row.log.id)?.image,
                                            settings = settings,
                                            lastTime = lastTime(model.state.history, row.log.id),
                                            showRir = settings.trackRir,
                                            lastSets = row.log.sets.indices.map { lastReps(model.state.history, row.log.id, it) },
                                            onToggle = { expanded = if (row.log.id in expanded) expanded - row.log.id else expanded + row.log.id },
                                            onEdit = { editing = row.index },
                                            onAddSet = { send(WorkoutEvent.AddSet(row.log.id)) },
                                            onTap = { set -> send(WorkoutEvent.TapSet(row.index, set)) },
                                            holds = SetHolds(
                                                picker = picker,
                                                haptics = haptics,
                                                onPick = { set, reps -> dispatch(Msg.WorkoutScreen.PickReps(row.index, set, reps)) },
                                                onEnter = { set -> send(WorkoutEvent.EnterReps(row.index, set)) },
                                            ),
                                            hint = row.log.id == hintOn,
                                            record = row.log.id in records,
                                            modifier = Modifier.longPressToReorder(reorder, row.log.id, enabled = !row.done && openIds.size > 1),
                                            actions = actionsFor(row, position),
                                        )
                                    }
                                }
                            }
                        }
                        item(key = "add") {
                            SecondaryButton(stringResource(R.string.shared_add_exercise), Modifier.animateItem()) { picking = true }
                        }
                        if (doneCount == ordered.size) {
                            item(key = "finish") {
                                PrimaryButton(stringResource(R.string.shared_finish_workout), Modifier.animateItem(), onClick = { send(WorkoutEvent.RequestFinish) })
                            }
                        }
                        item(key = "hint") {
                            Hint(stringResource(R.string.ui_tap_a_set_when_you_finish_it_tap_again_for_every_rep_you_missed), Modifier.animateItem())
                        }
                    } else {
                        warmupItems(
                            workout.exercises.filter { isPlateLoaded(it.equipment) },
                            settings = settings,
                            done = model.warmupDone,
                            onToggle = { dispatch(Msg.WorkoutScreen.ToggleWarmup(it)) },
                        )
                    }
                }
                RestTimerBar(
                    rest = model.rest,
                    now = model.now,
                    onExtend = { dispatch(Msg.Rest.Extend) },
                    onDismiss = { dispatch(Msg.Rest.Dismiss) },
                    modifier = Modifier.align(Alignment.TopCenter),
                    onOpen = if (restScreen is RestScreen.Minimised) ({ dispatch(Msg.Rest.Open) }) else null,
                )
            }
        }
        if (mode != Mode.FOCUS) RestScreenOverlay(if (restScreen != null && resting != null) Triple(restScreen, rest, resting) else null, model, dispatch) { heartOpen = true }
        if (hold != null && holding != null) HoldTimerScreen(hold, holding, model.now, dispatch)
        RepsPicker(picker)
        ConfettiBurst(celebration.burst, Modifier.fillMaxSize())
        RecordAnnouncement(celebration.said)
    }

    var focusAfterAdd by rememberSaveable(workout.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(workout.exercises.size, focusAfterAdd) {
        val added = workout.exercises.firstOrNull { it.name.equals(focusAfterAdd, ignoreCase = true) }
        if (added != null) {
            if (model.rest != null) dispatch(Msg.Rest.Dismiss)
            select(added.id)
            focusAfterAdd = null
        }
    }
    if (picking) {
        ExercisePickerSheet(
            exercises = exercises(model),
            replacing = replacing?.let { id -> workout.exercises.find { it.id == id }?.name },
            exclude = workout.exercises.map { it.id }.toSet(),
            onPick = {
                if (mode == Mode.FOCUS) {
                    if (model.rest != null) dispatch(Msg.Rest.Dismiss)
                    select(it)
                }
                send(WorkoutEvent.AddExercise(it, replacing))
                replacing = null
                picking = false
            },
            onDismiss = { picking = false; replacing = null },
            onCreate = { name, equipment, timed ->
                if (mode == Mode.FOCUS) focusAfterAdd = name.trim()
                dispatch(Msg.Exercises.AddCustom(name, equipment, addTo = AddTarget.Workout, timed = timed))
                picking = false
            },
        )
    }

    if (heartOpen && mode != Mode.FOCUS) StrengthHeartSheet(model, dispatch) { heartOpen = false }

    val editIndex = editing
    val edited = editIndex?.let { index -> ordered.firstOrNull { it.index == index } }
    if (editIndex != null && edited != null) {
        EditExerciseSheet(
            log = edited.log,
            settings = settings,
            increment = model.state.planFor(workout.routineId, edited.log.id).increment,
            onWeightChange = { send(WorkoutEvent.SetWeight(editIndex, it)) },
            onIncrementChange = { increment ->
                val plan = model.state.slot(workout.routineId, edited.log.id)?.plan
                if (plan == null) dispatch(Msg.Settings.SetIncrement(edited.log.id, increment))
                else dispatch(Msg.Settings.LiftPlan(workout.routineId, edited.log.id, plan.copy(increment = increment)))
            },
            canDefer = canDefer(ordered, edited),
            onDefer = { defer(editIndex) },
            canRemove = workout.exercises.size > 1,
            onRemove = {
                send(WorkoutEvent.RemoveExercise(editIndex))
                editing = null
            },
            onDismiss = { editing = null },
        )
    }

    model.repsQuestion?.let { question ->
        val log = workout.exercises.getOrNull(question.exercise) ?: return@let
        // The count being chosen is the lifter's draft until "Save set"; a new question starts over.
        var reps by remember(question) { mutableIntStateOf(question.reps) }
        RepsEntrySheet(
            title = "${log.name} · Set ${question.set + 1}",
            reps = reps,
            onRepsChange = { reps = it },
            onSave = { send(WorkoutEvent.LogReps(question.exercise, question.set, it)) },
            onDismiss = { dispatch(Msg.WorkoutScreen.CloseRepsEntry) },
        )
    }

    if (session is Session.ConfirmingFinish) WorkoutFinishDialog(session, ::send)
}


/** Keep the overview's header and menu independent of the scrolling workout body. */
@Composable
private fun WorkoutOverviewHeader(model: Model, name: String, dispatch: (Msg) -> Unit, openHeart: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ActionIcon(Icons.Back, stringResource(R.string.shared_back), onClick = { dispatch(Msg.Nav.CloseWorkout) })
            Spacer(Modifier.weight(1f))
            StrengthHeartIcon(model, openHeart)
            TextButton(onClick = { dispatch(Msg.Workout(WorkoutEvent.RequestFinish)) }) {
                LeadingIcon(Icons.Finish)
                Text(stringResource(R.string.shared_finish), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Box {
                ActionIcon(MoreVertical, stringResource(R.string.shared_more_options), onClick = { menuOpen = true }, glyph = Modifier.size(20.dp))
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = EisenColors.Muted,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.shared_discard_workout), fontWeight = FontWeight.SemiBold) },
                        onClick = {
                            menuOpen = false
                            dispatch(Msg.Workout(WorkoutEvent.RequestDiscard))
                        },
                        leadingIcon = { Icon(Icons.Trash, contentDescription = null) },
                        colors = MenuDefaults.itemColors(textColor = EisenColors.Destructive, leadingIconColor = EisenColors.Destructive),
                    )
                }
            }
        }
        Text(
            name, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WorkoutFinishDialog(session: Session.ConfirmingFinish, send: (WorkoutEvent) -> Unit) {
    val nothingLogged = session.reason == FinishReason.NOTHING_LOGGED
    AlertDialog(
        onDismissRequest = { send(WorkoutEvent.Cancel) },
        containerColor = EisenColors.Card,
        title = { Text(if (nothingLogged) stringResource(R.string.ui_nothing_logged) else stringResource(R.string.ui_finish_early)) },
        text = {
            Text(
                if (nothingLogged) stringResource(R.string.ui_this_workout_has_no_sets_it_will_not_be_saved)
                else stringResource(R.string.ui_some_sets_are_not_logged_exercises_you_started_kee),
                color = EisenColors.MutedForeground,
            )
        },
        confirmButton = {
            TextButton(onClick = { send(WorkoutEvent.Confirm) }) {
                if (nothingLogged) Text(stringResource(R.string.shared_discard_workout), color = EisenColors.Destructive, fontWeight = FontWeight.Bold)
                else { LeadingIcon(Icons.Finish); Text(stringResource(R.string.shared_finish_workout), fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = {
            TextButton(onClick = { send(WorkoutEvent.Cancel) }) { Text(stringResource(R.string.shared_keep_going), color = EisenColors.Foreground) }
        },
    )
}

/**
 * The rest screen slides up over the workout when a rest starts and down to the bar when it is put
 * away. [shown] is the screen, its rest and its exercise, null when it is closed or minimised. The last
 * one stays on screen while it slides away.
 */
@Composable
private fun RestScreenOverlay(shown: Triple<RestScreen, RestState?, ExerciseLog>?, model: Model, dispatch: (Msg) -> Unit, openHeart: () -> Unit) {
    val last = remember { mutableStateOf(shown) }
    if (shown != null) last.value = shown
    AnimatedVisibility(
        visible = shown != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        last.value?.let { (screen, rest, log) ->
            RestTimerScreen(screen, rest, log, model.settings, model.now, dispatch, shown = shown != null) {
                RestHeartCard(model, openHeart)
            }
        }
    }
}

/**
 * When the exercise that settled rose to the top, the list scrolls up after it. Returns a flag to set
 * before a settle the lifter caused by moving cards (a drag, TalkBack's move): then the list stays.
 * Scrolling is presentation; which card rises is decided by `update`.
 */
@Composable
private fun followSettled(listState: LazyListState, settling: String?, top: String?): MutableState<Boolean> {
    val quiet = remember { mutableStateOf(false) }
    val seen = remember { mutableStateOf(settling to top) }
    LaunchedEffect(settling, top) {
        val (before, beforeTop) = seen.value
        seen.value = settling to top
        if (before == null || before == settling) return@LaunchedEffect
        val follow = !quiet.value && top == before && beforeTop != before
        quiet.value = false
        if (follow) {
            // Waits for the list to show the new order before it scrolls.
            withFrameNanos { }
            listState.animateScrollToItem(0)
        }
    }
    return quiet
}

@Composable
private fun ModeSwitch(mode: Mode, onChange: (Mode) -> Unit) {
    val labels = Mode.entries.associateWith { stringResource(it.label) }
    ChoiceGroup(Mode.entries, mode, labels::getValue, onChange, fontSize = 14.sp)
}

@Composable
internal fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.fillMaxWidth(), color = EisenColors.MutedForeground, fontSize = 13.sp, textAlign = TextAlign.Center)
}

private fun LazyListScope.warmupItems(logs: List<ExerciseLog>, settings: Settings, done: Set<String>, onToggle: (key: String) -> Unit) {
    if (logs.isEmpty()) {
        item(key = "warmup-hint") { Hint(stringResource(R.string.ui_warmup_sets_are_worked_out_for_barbell_and_plate_machine_exercise)) }
    }
    for (log in logs) {
        item(key = "warmup-${log.id}") { WarmupCard(log, settings, done, onToggle) }
    }
}
