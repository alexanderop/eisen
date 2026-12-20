package io.github.alexanderop.eisen.feature.history.ui

import io.github.alexanderop.eisen.feature.workout.withSetWeight
import io.github.alexanderop.eisen.feature.workout.weightAt
import io.github.alexanderop.eisen.feature.workout.loadRows
import io.github.alexanderop.eisen.feature.workout.ActivitySession
import io.github.alexanderop.eisen.feature.workout.activityDuration
import io.github.alexanderop.eisen.feature.workout.durationSeconds
import io.github.alexanderop.eisen.feature.workout.metricSummary
import io.github.alexanderop.eisen.core.ui.ConfirmButton
import io.github.alexanderop.eisen.core.ui.EmptyPanel
import io.github.alexanderop.eisen.core.ui.ScreenInset
import io.github.alexanderop.eisen.core.ui.SectionTabs
import io.github.alexanderop.eisen.core.ui.ScreenTitle
import io.github.alexanderop.eisen.core.ui.ScreenBottom
import io.github.alexanderop.eisen.feature.workout.MAX_LOGGED_REPS
import io.github.alexanderop.eisen.core.MAX_WEIGHT
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.feature.workout.ExerciseLog
import io.github.alexanderop.eisen.app.state.StateJson
import io.github.alexanderop.eisen.feature.timer.TimerSession
import io.github.alexanderop.eisen.app.elm.wasWodRecord
import io.github.alexanderop.eisen.feature.workout.Workout
import io.github.alexanderop.eisen.feature.timer.sessionLine
import io.github.alexanderop.eisen.feature.timer.activityNote
import io.github.alexanderop.eisen.feature.timer.ACTIVITIES
import io.github.alexanderop.eisen.app.elm.activitySheet
import io.github.alexanderop.eisen.core.ui.ChipChoice
import io.github.alexanderop.eisen.feature.timer.OUTCOME_LABELS
import io.github.alexanderop.eisen.feature.timer.TimerOutcome
import io.github.alexanderop.eisen.feature.timer.timerOutcome
import io.github.alexanderop.eisen.app.elm.HistoryView
import io.github.alexanderop.eisen.app.elm.Tab
import io.github.alexanderop.eisen.feature.progress.ui.ProgressScreen
import io.github.alexanderop.eisen.feature.progress.ui.WeightScreen
import io.github.alexanderop.eisen.feature.progress.ui.WeeklyProgress
import io.github.alexanderop.eisen.app.elm.progressWeek
import androidx.compose.foundation.horizontalScroll
import io.github.alexanderop.eisen.core.ui.scrollFade
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.FlowRow
import io.github.alexanderop.eisen.core.ui.largeText
import io.github.alexanderop.eisen.app.elm.epochDay
import io.github.alexanderop.eisen.app.elm.firstOfWeek
import io.github.alexanderop.eisen.feature.share.ui.ShareRecapSheet
import io.github.alexanderop.eisen.app.elm.RecapPeriod
import io.github.alexanderop.eisen.app.elm.recap
import io.github.alexanderop.eisen.app.elm.today
import io.github.alexanderop.eisen.core.ui.ChoiceGroup
import io.github.alexanderop.eisen.feature.awards.ui.MedalsView
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import io.github.alexanderop.eisen.feature.workout.durationMinutes
import io.github.alexanderop.eisen.app.elm.CalorieSession
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.feature.workout.HOLD_STEP_SECONDS
import io.github.alexanderop.eisen.feature.workout.MAX_HELD_SECONDS
import io.github.alexanderop.eisen.core.holdText
import io.github.alexanderop.eisen.feature.workout.nextReps
import io.github.alexanderop.eisen.feature.workout.rirLine
import io.github.alexanderop.eisen.feature.workout.rirOf
import io.github.alexanderop.eisen.feature.workout.rirText
import io.github.alexanderop.eisen.feature.workout.withReps
import io.github.alexanderop.eisen.feature.workout.setText
import io.github.alexanderop.eisen.feature.workout.recordEvents
import io.github.alexanderop.eisen.core.stepFor
import io.github.alexanderop.eisen.core.typedWeightSnap
import io.github.alexanderop.eisen.core.ui.AddedWeightStepper
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.sportIcon
import io.github.alexanderop.eisen.core.ui.SwipeHaptics
import io.github.alexanderop.eisen.core.ui.Haptic
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.IntStepper
import io.github.alexanderop.eisen.core.ui.SetButton
import io.github.alexanderop.eisen.core.ui.SetState
import io.github.alexanderop.eisen.core.ui.Stepper
import io.github.alexanderop.eisen.core.ui.fmt
import io.github.alexanderop.eisen.core.ui.fmtLoad
import io.github.alexanderop.eisen.core.ui.formatDate
import io.github.alexanderop.eisen.core.ui.pathIcon
import io.github.alexanderop.eisen.core.ui.rememberHaptics
import io.github.alexanderop.eisen.feature.share.ui.ShareWorkoutSheet
import io.github.alexanderop.eisen.feature.workout.ui.setDescription
import kotlinx.coroutines.launch
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState

private val ShareIcon = pathIcon(
    "Share",
    "M15 5a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
    "M3 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
    "M15 19a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
    "M8.59 13.51 15.42 17.49",
    "M15.41 6.51 8.59 10.49",
)
private val MoreIcon = pathIcon(
    "More",
    "M11 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0",
    "M11 5a1 1 0 1 0 2 0a1 1 0 1 0-2 0",
    "M11 19a1 1 0 1 0 2 0a1 1 0 1 0-2 0",
)

/** The draft lives as JSON in the saved state, so turning the phone keeps the corrections made so far. */
private val DraftSaver = Saver<Workout?, String>(
    save = { draft -> draft?.let { StateJson.encodeToString(Workout.serializer(), it) } },
    restore = { runCatching { StateJson.decodeFromString(Workout.serializer(), it) }.getOrNull() },
)

private fun duration(workout: Workout): String = durationMinutes(workout)?.let { "$it min" } ?: ""

private val MedalIcon = pathIcon("Medal", "M4 3h6l4 7M20 3h-6l-4 7", "M6 15a6 6 0 1 0 12 0a6 6 0 1 0-12 0", "m10 15 1.5 1.5L14 14")
private val PreviousIcon = pathIcon("Previous", "m15 18-6-6 6-6")

@Composable
fun HistoryScreen(model: Model, dispatch: (Msg) -> Unit, calories: @Composable (CalorieSession) -> Unit) {
    var sharing by rememberSaveable { mutableStateOf(false) }
    var period by rememberSaveable { mutableStateOf(RecapPeriod.WEEK) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var weekOffset by rememberSaveable { mutableIntStateOf(0) }
    val weekly = model.nav.history in listOf(HistoryView.OVERVIEW, HistoryView.ACTIVITIES, HistoryView.STRENGTH)
    val selectedPeriod = if (weekly && !sharing) RecapPeriod.WEEK else period
    val selectedOffset = if (selectedPeriod == RecapPeriod.WEEK) weekOffset else offset
    val report = remember(model.state, today(model), model.zone, selectedPeriod, selectedOffset) {
        recap(model, selectedPeriod, selectedOffset)
    }
    fun shift(delta: Int) {
        if (period == RecapPeriod.WEEK) weekOffset += delta else offset += delta
    }
    val picker: @Composable () -> Unit = {
        ChoiceGroup(RecapPeriod.entries, period, { it.label }, {
            period = it
            offset = 0
        })
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { shift(-1) }) {
                Icon(PreviousIcon, "Previous ${period.label.lowercase()}")
            }
            Text(report.range.title, Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            IconButton(onClick = { shift(1) }, enabled = selectedOffset < 0) {
                Icon(Icons.ChevronRight, "Next ${period.label.lowercase()}")
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = ScreenInset, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScreenTitle("Progress", Modifier.weight(1f))
            IconButton(onClick = { dispatch(Msg.Nav.OpenMedals) }) {
                Icon(MedalIcon, "Medals", tint = if (model.nav.history == HistoryView.MEDALS) EisenColors.Primary else EisenColors.Foreground)
            }
            IconButton(onClick = {
                if (weekly) period = RecapPeriod.WEEK
                sharing = true
            }) { Icon(ShareIcon, "Share recap") }
        }
        ViewSwitch(model.nav.history) { dispatch(Msg.Nav.ShowHistory(it)) }
        when (model.nav.history) {
            HistoryView.LOG -> HistoryLog(model, dispatch, weekOffset, calories)
            HistoryView.PROGRESS -> ProgressScreen(model, dispatch, report, picker)
            HistoryView.STRENGTH, HistoryView.ACTIVITIES, HistoryView.OVERVIEW -> {
                val week = remember(model.state, today(model), model.zone, weekOffset) {
                    progressWeek(model, if (selectedPeriod == RecapPeriod.WEEK) report else recap(model, RecapPeriod.WEEK, weekOffset))
                }
                WeeklyProgress(model, dispatch, week, weekOffset) { weekOffset = it }
            }
            HistoryView.WEIGHT -> WeightScreen(model, dispatch, report, picker)
            HistoryView.MEDALS -> MedalsView(model)
        }
    }
    if (sharing) ShareRecapSheet(report, picker) { sharing = false }
}

@Composable
private fun ViewSwitch(view: HistoryView, onChange: (HistoryView) -> Unit) {
    val views = listOf(
        HistoryView.OVERVIEW to "Overview",
        HistoryView.STRENGTH to "Strength",
        HistoryView.ACTIVITIES to "Activities",
        HistoryView.WEIGHT to "Body",
        HistoryView.LOG to "History",
    )
    val tab = if (view == HistoryView.PROGRESS) HistoryView.LOG else view
    if (tab == HistoryView.MEDALS) {
        TextButton(onClick = { onChange(HistoryView.OVERVIEW) }) {
            Icon(PreviousIcon, null)
            Text("Overview")
        }
    } else if (largeText()) {
        FlowRow(Modifier.padding(horizontal = ScreenInset), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((value, label) in views) {
                FilterChip(selected = value == tab, onClick = { onChange(value) }, label = { Text(label) })
            }
        }
    } else SectionTabs(views, tab, onChange)
    if (tab == HistoryView.LOG) {
        ChoiceGroup(
            listOf(HistoryView.LOG, HistoryView.PROGRESS), view,
            { if (it == HistoryView.LOG) "Training log" else "Summary" }, onChange,
            Modifier.padding(horizontal = ScreenInset).padding(bottom = 8.dp),
        )
    }
}

/** A line of the log: a finished workout, timer or manual activity session, ordered by when they started. */
private sealed interface LogItem {
    val startedAt: Long
    val key: String

    class Manual(val session: ActivitySession) : LogItem {
        override val startedAt get() = session.loggedAt
        override val key get() = "a:" + session.id
    }

    class Lift(val workout: Workout, val records: Set<String>) : LogItem {
        override val startedAt get() = workout.startedAt
        override val key get() = "w:" + workout.id
    }

    /** [record]: a run of a WOD that beat every earlier run of it. */
    class Interval(val session: TimerSession, val record: Boolean) : LogItem {
        override val startedAt get() = session.startedAt
        override val key get() = "t:" + session.id
    }
}

/**
 * The finished workouts and timers, newest first. Which card's menu, dialog or sheet is open and the
 * corrections typed into the edit sheet before "Save changes" stay here: nothing else depends on them.
 */
@Composable
private fun HistoryLog(model: Model, dispatch: (Msg) -> Unit, weekOffset: Int, calories: @Composable (CalorieSession) -> Unit) {
    val history = model.state.history
    val timers = model.state.timerSessions
    // Per workout, the exercises that set a record on that day.
    val records = remember(history) { recordEvents(history).groupBy({ it.workout.id }, { it.log.id }) }
    val activities = model.state.activitySessions
    val items = remember(history, records, timers, activities) {
        val lifts = history.map { workout -> LogItem.Lift(workout, records[workout.id].orEmpty().toSet()) }
        val intervals = timers.map { LogItem.Interval(it, wasWodRecord(timers, it)) }
        (lifts + intervals + activities.map { LogItem.Manual(it) }).sortedByDescending { it.startedAt }
    }
    fun LogItem.sports() = when (this) {
        is LogItem.Lift -> listOf("Strength")
        is LogItem.Interval -> listOf(session.activity?.label ?: "Intervals")
        is LogItem.Manual -> session.routine.blocks.map { it.sport }
    }
    val sports = remember(items) { items.flatMap { it.sports() }.distinctBy { it.lowercase() } }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val chosen = filter?.takeIf { it in sports && sports.size > 1 }
    val first = firstOfWeek(model) + 7L * weekOffset
    var limitWeek by rememberSaveable(first) { mutableStateOf(weekOffset != 0) }
    val visible = remember(items, chosen, limitWeek, first, model.zone) {
        items.filter { item ->
            (!limitWeek || model.epochDay(item.startedAt) in first..first + 6) &&
                (chosen == null || item.sports().any { it.equals(chosen, true) })
        }
    }
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var sharing by rememberSaveable { mutableStateOf<String?>(null) }
    val haptics = rememberHaptics()

    // A swipe deletes at once. The root's snackbar offers the way back instead of a dialog in the way.
    fun deleteWithUndo(workout: Workout) {
        if (history.none { it.id == workout.id }) return
        dispatch(Msg.History.Delete(workout.id, offerUndo = true))
        haptics.perform(Haptic.TAP)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = ScreenBottom, top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (items.isEmpty()) {
            item(key = "empty") {
                EmptyPanel("Nothing logged yet", "Workouts, timers and logged activities will appear here.") {
                    TextButton(onClick = { dispatch(Msg.Nav.ShowTrain(exerciseLibrary = false)) }) { Text("View routines") }
                    TextButton(onClick = { dispatch(Msg.Nav.SelectTab(Tab.TIMER)) }) { Text("Open timer") }
                }
            }
        }
        if (items.isNotEmpty()) item(key = "filters") {
            val scroll = rememberScrollState()
            Row(Modifier.scrollFade(scroll).horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val label = when (weekOffset) {
                    0 -> "This week"
                    -1 -> "Last week"
                    else -> "Week of " + java.time.LocalDate.ofEpochDay(first)
                }
                FilterChip(selected = limitWeek, onClick = { limitWeek = !limitWeek }, label = { Text(label) })
                if (sports.size > 1) for (sport in listOf(null) + sports) {
                    FilterChip(selected = chosen == sport, onClick = { filter = sport }, label = { Text(sport ?: "All") })
                }
            }
        }
        if (items.isNotEmpty() && visible.isEmpty()) item(key = "no-matches") {
            Text("No sessions match these filters.", color = EisenColors.MutedForeground)
            TextButton(onClick = { limitWeek = false; filter = null }) { Text("Show all sessions") }
        }
        items(visible, key = { it.key }) { item ->
            when (item) {
                is LogItem.Manual -> {
                    val session = item.session
                    HistoryCard {
                        Text(session.routine.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("${formatDate(session.loggedAt)} · ${activityDuration(session.routine.blocks.sumOf { it.durationSeconds })}", color = EisenColors.MutedForeground)
                        session.origin?.let { Text("Health Connect · $it", color = EisenColors.MutedForeground) }
                        session.routine.blocks.forEach { block ->
                            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(sportIcon(block.sport), contentDescription = null, Modifier.size(20.dp), tint = EisenColors.Primary)
                                Text("${block.sport} · ${activityDuration(block.durationSeconds)}")
                            }
                            val summary = block.metricSummary()
                            if (summary.isNotEmpty()) Text(summary, color = EisenColors.Primary)
                            block.metrics.sets.forEach { Text(it.summary(model.state.settings.unit), color = EisenColors.MutedForeground) }
                            if (block.metrics.notes.isNotBlank()) Text(block.metrics.notes, color = EisenColors.MutedForeground)
                        }
                        calories(CalorieSession.Activity(session.id))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { dispatch(Msg.Activities.Repeat(session.id)) }) { Text("Repeat") }
                            ConfirmButton("Delete", "Confirm delete", { dispatch(Msg.Activities.Delete(session.id)) }, ghost = true)
                        }
                    }
                }
                is LogItem.Lift -> {
                    val workout = item.workout
                    SwipeToDelete(workout.name, onDelete = { deleteWithUndo(workout) }, modifier = Modifier.animateItem()) {
                        WorkoutCard(
                            workout = workout,
                            records = item.records,
                            calories = { calories(CalorieSession.Lift(workout.id)) },
                            onShare = { sharing = workout.id },
                            onSaveRoutine = { dispatch(Msg.Routines.Begin(workout.id)) },
                            onEdit = { draft = workout },
                            onDelete = { deleting = workout.id },
                        )
                    }
                }
                is LogItem.Interval -> {
                    val session = item.session
                    SwipeToDelete(session.name, onDelete = {
                        if (timers.any { it.id == session.id }) {
                            dispatch(Msg.Timer.DeleteSession(session.id))
                            haptics.perform(Haptic.TAP)
                        }
                    }, modifier = Modifier.animateItem()) {
                        // A WOD is what it was: only a plain timer opens "What was it?".
                        TimerRow(session, item.record, onOpen = if (session.wodId == null) ({ dispatch(Msg.History.OpenActivity(session.id)) }) else null)
                    }
                }
            }
        }
    }

    // The sheet lives in the model's overlay: Back closes it, and it goes when its timer does.
    model.activitySheet?.let { sheet ->
        timers.firstOrNull { it.id == sheet.sessionId }?.let { session ->
            ActivitySheet(session, dispatch)
        }
    }

    history.firstOrNull { it.id == sharing }?.let { workout ->
        ShareWorkoutSheet(workout, history, onDismiss = { sharing = null })
    }

    draft?.let { current ->
        EditSheet(
            draft = current,
            onChange = { draft = it },
            onSave = {
                dispatch(Msg.History.Edit(current.id, current.exercises))
                draft = null
            },
            onClose = { draft = null },
        )
    }

    val doomed = history.firstOrNull { it.id == deleting }
    if (doomed != null) {
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete this workout?") },
            text = { Text("${doomed.name} on ${formatDate(doomed.startedAt)} is removed from your history. It cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        dispatch(Msg.History.Delete(doomed.id))
                        deleting = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = EisenColors.Destructive),
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

private val CardShape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
private val OnDestructive = Color(0xFF2B0A0A)

/**
 * Swiping a card to the left deletes the workout. It takes 40% of the width or a fling, so a
 * sloppy vertical scroll does not delete anything. TalkBack gets the same as an action.
 */
@Composable
private fun SwipeToDelete(name: String, onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // Not saved: a workout brought back by Undo must come back as a card, not as a swiped-away one.
    val state = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.4f }) }
    SwipeHaptics(state)
    SwipeToDismissBox(
        state = state,
        backgroundContent = {
            // Only while swiping: at rest the red would show at the card's round corners.
            if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Row(
                    Modifier.fillMaxSize().clip(CardShape).background(EisenColors.Destructive).padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Trash, contentDescription = null, tint = OnDestructive)
                    Text("Delete", color = OnDestructive, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        },
        modifier = modifier.semantics {
            customActions = listOf(CustomAccessibilityAction("Delete $name") { onDelete(); true })
        },
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        onDismiss = { onDelete() },
    ) {
        content()
    }
}

@Composable
private fun HistoryCard(content: @Composable ColumnScope.() -> Unit) {
    io.github.alexanderop.eisen.core.ui.EisenCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(ScreenInset), content = content)
    }
}

private val StopwatchIcon = pathIcon("Stopwatch", "M10 2h4", "M12 14l3-3", "M4 14a8 8 0 1 0 16 0a8 8 0 1 0-16 0")

/**
 * A finished interval timer: compact, no detail screen. What it was for comes first in the line under the
 * name ("Jump rope · Wed, Nov 25 · 2 rounds · 25s"). [onOpen]: a tap opens "What was it?"; null for a WOD.
 */
@Composable
private fun TimerRow(session: TimerSession, record: Boolean, onOpen: (() -> Unit)?) {
    val colors = CardDefaults.cardColors(containerColor = EisenColors.Card, contentColor = EisenColors.Foreground)
    val border = BorderStroke(1.dp, EisenColors.Border)
    if (onOpen == null) {
        Card(Modifier.fillMaxWidth(), shape = CardShape, colors = colors, border = border) { TimerRowContent(session, record) }
    } else {
        Card(
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth(),
            shape = CardShape,
            colors = colors,
            border = border,
        ) { TimerRowContent(session, record) }
    }
}

@Composable
private fun TimerRowContent(session: TimerSession, record: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(EisenColors.Muted), contentAlignment = Alignment.Center) {
            Icon(StopwatchIcon, contentDescription = null, tint = EisenColors.Primary, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(session.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).semantics { heading() })
                if (record) {
                    Spacer(Modifier.width(6.dp))
                    Badge(containerColor = EisenColors.Primary, contentColor = EisenColors.OnPrimary) {
                        Text("Record", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
                    }
                }
            }
            val line = listOfNotNull(activityNote(session), formatDate(session.startedAt), sessionLine(session)).joinToString(" · ")
            Text(line, fontSize = 13.sp, color = EisenColors.MutedForeground)
        }
        val outcome = timerOutcome(session)
        if (outcome != TimerOutcome.COMPLETED) {
            Spacer(Modifier.width(8.dp))
            Text(OUTCOME_LABELS.getValue(outcome), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = EisenColors.Warn)
        }
    }
}

/** "What was it?" for a finished timer of the log: the chips set, change or clear it at once. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActivitySheet(session: TimerSession, dispatch: (Msg) -> Unit) {
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { dispatch(Msg.History.CloseActivity) }
    }
    ModalBottomSheet(onDismissRequest = { dispatch(Msg.History.CloseActivity) }, sheetState = sheetState) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(session.name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
                Text("${formatDate(session.startedAt)} · ${sessionLine(session)}", fontSize = 13.sp, color = EisenColors.MutedForeground)
            }
            IconButton(onClick = { close() }) { Icon(Icons.Close, contentDescription = "Close") }
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ChipChoice("What was it?", ACTIVITIES, session.activity, { it.label }, { dispatch(Msg.Timer.SetActivity(session.id, it)) }, icon = { sportIcon(it.label) })
            Button(onClick = { close() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text("Done", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun WorkoutCard(
    workout: Workout,
    records: Set<String>,
    calories: @Composable () -> Unit,
    onShare: () -> Unit,
    onSaveRoutine: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    HistoryCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(workout.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                Text("${formatDate(workout.startedAt)} · ${duration(workout)}", fontSize = 13.sp, color = EisenColors.MutedForeground)
            }
            IconButton(onClick = onShare) { Icon(ShareIcon, contentDescription = "Share ${workout.name}") }
            IconButton(onClick = onEdit) { Icon(Icons.Pencil, contentDescription = "Edit ${workout.name}") }
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(MoreIcon, contentDescription = "More options for ${workout.name}") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Save as routine") },
                        onClick = {
                            menuOpen = false
                            onSaveRoutine()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = EisenColors.Destructive) },
                        leadingIcon = { Icon(Icons.Trash, contentDescription = null, tint = EisenColors.Destructive) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
        calories()
        for (log in workout.exercises) {
            HorizontalDivider(color = EisenColors.Border)
            for ((part, record) in log.loadRows(log.id in records)) LogRow(part, workout, record)
        }
    }
}

@Composable
private fun LogRow(log: ExerciseLog, workout: Workout, record: Boolean) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        LogLine(log, workout, record)
        rirLine(log)?.let { Text(it, Modifier.fillMaxWidth().padding(top = 2.dp), fontSize = 13.sp, color = EisenColors.MutedForeground, textAlign = TextAlign.End) }
    }
}

@Composable
private fun LogLine(log: ExerciseLog, workout: Workout, record: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(log.name, fontSize = 15.sp, modifier = Modifier.weight(1f, fill = false))
            if (record) {
                Spacer(Modifier.width(6.dp))
                Badge(containerColor = EisenColors.Primary, contentColor = EisenColors.OnPrimary) {
                    Text("Record", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            fmtLoad(log.equipment, log.weight, workout.unit),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Visible,
            modifier = Modifier.widthIn(min = 64.dp),
        )
        Spacer(Modifier.width(8.dp))
        Row(
            Modifier.widthIn(min = 92.dp).clearAndSetSemantics {
                contentDescription = "Sets: " + log.sets.joinToString(", ") { it?.let { count -> setText(count, log.timed) } ?: "not logged" }
            },
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
        ) {
            for (reps in log.sets) {
                val missed = reps == null || (log.targetReps != null && reps != log.targetReps)
                Text(
                    reps?.let { setText(it, log.timed) } ?: "–",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (missed) EisenColors.Warn else EisenColors.Primary,
                )
            }
        }
    }
}

private fun setState(log: ExerciseLog, reps: Int?): SetState = when {
    reps == null -> SetState.EMPTY
    log.targetReps != null && reps < log.targetReps -> SetState.MISSED
    else -> SetState.DONE
}

/** A copy of the workout being corrected. Nothing changes until it is saved. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditSheet(draft: Workout, onChange: (Workout) -> Unit, onSave: () -> Unit, onClose: () -> Unit) {
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    fun closeThen(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { action() }
    }
    fun editLog(index: Int, change: (ExerciseLog) -> ExerciseLog) =
        onChange(draft.copy(exercises = draft.exercises.mapIndexed { at, log -> if (at == index) change(log) else log }))
    fun setReps(index: Int, setIndex: Int, reps: Int?) = editLog(index) { withReps(it, setIndex, reps) }

    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Edit ${draft.name}",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            IconButton(onClick = { closeThen(onClose) }) { Icon(Icons.Close, contentDescription = "Close") }
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "${formatDate(draft.startedAt)}. This corrects the log. Your next weights stay as they are.",
                fontSize = 13.sp,
                color = EisenColors.MutedForeground,
            )
            draft.exercises.forEachIndexed { index, log ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(color = EisenColors.Border)
                    if (remember(draft.id, log.id) { log.setWeights.isNotEmpty() }) {
                        Text(log.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        log.sets.forEachIndexed { at, count ->
                            if (count != null) Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Set ${at + 1}", Modifier.weight(1f))
                                Stepper(
                                    value = log.weightAt(at),
                                    onValueChange = { weight -> editLog(index) { it.withSetWeight(at, weight) } },
                                    step = stepFor(log.equipment, draft.unit),
                                    label = "${log.name} set ${at + 1} weight",
                                    max = MAX_WEIGHT,
                                    format = { fmtLoad(log.equipment, it, draft.unit) },
                                    snap = typedWeightSnap(log.equipment, draft.unit),
                                )
                            }
                        }
                    } else Row(verticalAlignment = Alignment.CenterVertically) {
                        if (log.equipment == Equipment.BODYWEIGHT) {
                            Column(Modifier.weight(1f)) {
                                Text(log.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text("Added weight", fontSize = 13.sp, color = EisenColors.MutedForeground)
                            }
                            AddedWeightStepper(
                                value = log.weight,
                                onValueChange = { weight -> editLog(index) { it.copy(weight = weight) } },
                                unit = draft.unit,
                                label = "${log.name} added weight",
                            )
                        } else {
                            Text(log.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            val step = stepFor(log.equipment, draft.unit)
                            Stepper(
                                value = log.weight,
                                onValueChange = { weight -> editLog(index) { it.copy(weight = weight) } },
                                step = step,
                                min = step,
                                max = MAX_WEIGHT,
                                label = "${log.name} weight",
                                format = { fmt(it, draft.unit) },
                                snap = typedWeightSnap(log.equipment, draft.unit),
                            )
                        }
                    }
                    val target = log.targetReps
                    if (log.timed) {
                        // A hold is corrected in seconds, five at a time. 0 is a set that was not done.
                        log.sets.forEachIndexed { setIndex, seconds ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Set ${setIndex + 1}", color = EisenColors.MutedForeground, modifier = Modifier.weight(1f))
                                IntStepper(
                                    value = seconds ?: 0,
                                    onValueChange = { setReps(index, setIndex, if (it == 0) null else it) },
                                    label = "${log.name} set ${setIndex + 1} seconds held",
                                    step = HOLD_STEP_SECONDS,
                                    max = MAX_HELD_SECONDS,
                                    format = { if (it == 0) "–" else holdText(it) },
                                    snap = 1,
                                    typedSuffix = "s",
                                )
                            }
                        }
                    } else if (target != null) {
                        for (row in log.sets.indices.chunked(5)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                for (setIndex in row) {
                                    val reps = log.sets[setIndex]
                                    SetButton(
                                        text = (reps ?: target).toString(),
                                        state = setState(log, reps),
                                        onClick = {
                                            setReps(index, setIndex, nextReps(reps, target))
                                            haptics.perform(Haptic.TAP)
                                        },
                                        description = "${log.name} set ${setIndex + 1}: ${setDescription(log, reps, rirOf(log, setIndex))}",
                                        modifier = Modifier.weight(1f),
                                        badge = rirOf(log, setIndex)?.let(::rirText),
                                    )
                                }
                                // Keeps a short last row on the same grid as the full rows above it.
                                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    } else {
                        log.sets.forEachIndexed { setIndex, reps ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Set ${setIndex + 1}", color = EisenColors.MutedForeground, modifier = Modifier.weight(1f))
                                IntStepper(
                                    value = reps ?: 0,
                                    onValueChange = { setReps(index, setIndex, if (it == 0) null else it) },
                                    label = "${log.name} set ${setIndex + 1} reps",
                                    max = MAX_LOGGED_REPS,
                                    format = { if (it == 0) "–" else it.toString() },
                                )
                            }
                        }
                    }
                }
            }
            Button(onClick = { closeThen(onSave) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text("Save changes", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            FilledTonalButton(
                onClick = { closeThen(onClose) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = EisenColors.Muted, contentColor = EisenColors.Foreground),
            ) {
                Text("Cancel", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}
