package io.github.alexanderop.eisen.feature.history.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.StateJson
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.share.ui.ShareWorkoutSheet
import io.github.alexanderop.eisen.feature.timer.*
import io.github.alexanderop.eisen.feature.workout.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MoreIcon = pathIcon(
    "More",
    "M11 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0",
    "M11 5a1 1 0 1 0 2 0a1 1 0 1 0-2 0",
    "M11 19a1 1 0 1 0 2 0a1 1 0 1 0-2 0",
)
private val StopwatchIcon = pathIcon("Stopwatch", "M10 2h4", "M12 14l3-3", "M4 14a8 8 0 1 0 16 0a8 8 0 1 0-16 0")

/** The draft lives as JSON in the saved state, so turning the phone keeps the corrections made so far. */
private val DraftSaver = Saver<Workout?, String>(
    save = { draft -> draft?.let { StateJson.encodeToString(Workout.serializer(), it) } },
    restore = { runCatching { StateJson.decodeFromString(Workout.serializer(), it) }.getOrNull() },
)

/** A line of the log: a finished workout, timer or manual activity session, ordered by when they started. */
private sealed interface LogItem {
    val startedAt: Long
    val key: String
    val name: String
    val seconds: Long
    val sports: List<String>

    class Manual(val session: ActivitySession) : LogItem {
        override val startedAt get() = session.loggedAt
        override val key get() = "a:" + session.id
        override val name get() = session.routine.name
        override val seconds get() = session.routine.blocks.sumOf { it.durationSeconds.toLong() }
        override val sports get() = session.routine.blocks.map { it.sport }
    }

    class Lift(val workout: Workout, val records: Set<String>) : LogItem {
        override val startedAt get() = workout.startedAt
        override val key get() = "w:" + workout.id
        override val name get() = workout.name
        override val seconds get() = (durationMinutes(workout) ?: 0) * 60
        override val sports get() = listOf("Strength")
    }

    /** [record]: a run of a WOD that beat every earlier run of it. */
    class Interval(val session: TimerSession, val record: Boolean) : LogItem {
        override val startedAt get() = session.startedAt
        override val key get() = "t:" + session.id
        override val name get() = session.name
        override val seconds get() = session.seconds.toLong()
        override val sports get() = listOf(session.activity?.label ?: "Intervals")
    }
}

private fun LogItem.icon(): ImageVector = when (this) {
    is LogItem.Interval -> session.activity?.let { sportIcon(it.label) } ?: StopwatchIcon
    else -> sportIcon(sports.firstOrNull().orEmpty())
}

/** What the row says under the name: "4 lifts · 47 min", "14 rounds · 20:00", "Running · 25 min". */
private fun LogItem.summary(): String = when (this) {
    is LogItem.Lift -> listOfNotNull(counted(workout.exercises.size, "lift"), durationMinutes(workout)?.let { "$it min" })
    is LogItem.Interval -> listOfNotNull(activityNote(session), sessionLine(session))
    is LogItem.Manual -> listOfNotNull(
        sports.distinct().joinToString(", ").takeIf { !it.equals(name.trim(), ignoreCase = true) },
        activityDuration(seconds.toInt()),
    )
}.filter { it.isNotBlank() }.joinToString(" · ")

private fun LogItem.records(): Int = when (this) {
    is LogItem.Lift -> records.size
    is LogItem.Interval -> if (record) 1 else 0
    is LogItem.Manual -> 0
}

/** The Monday of [day]'s week. Day 0 of the epoch was a Thursday. */
private fun monday(day: Long): Long = day - Math.floorMod(day + 3, 7L)

private fun weekTitle(first: Long, thisWeek: Long): String {
    if (first == thisWeek) return "This week"
    if (first == thisWeek - 7) return "Last week"
    val from = LocalDate.ofEpochDay(first)
    val to = from.plusDays(6)
    val day = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    val end = if (from.month == to.month) to.dayOfMonth.toString() else day.format(to)
    val year = if (to.year == LocalDate.ofEpochDay(thisWeek).year) "" else ", ${to.year}"
    return "${day.format(from)} – $end$year"
}

/** Whole minutes: "2h 56m". Seconds only when that is all there is. */
private fun weekTime(seconds: Long): String = recapTime(if (seconds < 60) seconds else seconds - seconds % 60)

/**
 * The finished sessions by week, newest first. A row says what it was, a tap opens the rest in a sheet. Which sheet is
 * open and the corrections typed before "Save changes" stay here: nothing else depends on them.
 */
@Composable
internal fun HistoryLog(model: Model, dispatch: (Msg) -> Unit, weekOffset: Int, calories: @Composable (CalorieSession) -> Unit) {
    val history = model.state.history
    val timers = model.state.timerSessions
    val activities = model.state.activitySessions
    // Per workout, the exercises that set a record on that day.
    val records = remember(history) { recordEvents(history).groupBy({ it.workout.id }, { it.log.id }) }
    val items = remember(history, records, timers, activities) {
        val lifts = history.map { workout -> LogItem.Lift(workout, records[workout.id].orEmpty().toSet()) }
        val intervals = timers.map { LogItem.Interval(it, wasWodRecord(timers, it)) }
        (lifts + intervals + activities.map { LogItem.Manual(it) }).sortedByDescending { it.startedAt }
    }
    val sports = remember(items) { items.flatMap { it.sports }.distinctBy { it.lowercase() } }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val chosen = filter?.takeIf { it in sports && sports.size > 1 }
    val thisWeek = firstOfWeek(model)
    val first = thisWeek + 7L * weekOffset
    var limitWeek by rememberSaveable(first) { mutableStateOf(weekOffset != 0) }
    val weeks = remember(items, chosen, limitWeek, first, model.zone) {
        items.filter { item -> chosen == null || item.sports.any { it.equals(chosen, true) } }
            .groupBy { monday(model.epochDay(it.startedAt)) }
            .filterKeys { !limitWeek || it == first }
    }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(null) }
    var sharing by rememberSaveable { mutableStateOf<String?>(null) }
    val haptics = rememberHaptics()

    // Deletes at once and closes the sheet over it. The root's snackbar offers the way back instead of a dialog in the way.
    fun delete(item: LogItem) {
        opened = null
        if (items.none { it.key == item.key }) return
        dispatch(when (item) {
            is LogItem.Lift -> Msg.History.Delete(item.workout.id)
            is LogItem.Interval -> Msg.Timer.DeleteSession(item.session.id)
            is LogItem.Manual -> Msg.Activities.Delete(item.session.id)
        })
        haptics.perform(Haptic.TAP)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ScreenInset, end = ScreenInset, bottom = ScreenBottom),
    ) {
        item(key = "switch") { LogSwitch(HistoryView.LOG, { dispatch(Msg.Nav.ShowHistory(it)) }) }
        if (items.isEmpty()) item(key = "empty") {
            Spacer(Modifier.height(12.dp))
            EmptyPanel(stringResource(R.string.shared_nothing_logged_yet), stringResource(R.string.ui_workouts_timers_and_logged_activities_will_appear_here)) {
                TextButton(onClick = { dispatch(Msg.Nav.ShowTrain(TrainPage.STRENGTH)) }) { Text(stringResource(R.string.shared_view_routines)) }
                TextButton(onClick = { dispatch(Msg.Nav.SelectTab(Tab.TIMER)) }) { Text(stringResource(R.string.shared_open_timer)) }
            }
        }
        // The weeks have headings: a week is only a filter when it was picked on another page.
        if (items.isNotEmpty() && (weekOffset != 0 || sports.size > 1)) item(key = "filters") {
            val scroll = rememberScrollState()
            Row(Modifier.padding(top = 8.dp).scrollFade(scroll).horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (weekOffset != 0) {
                    FilterChip(selected = limitWeek, onClick = { limitWeek = !limitWeek }, label = { Text(weekTitle(first, thisWeek)) })
                }
                if (sports.size > 1) for (sport in listOf(null) + sports) {
                    FilterChip(selected = chosen == sport, onClick = { filter = sport }, label = { Text(sport ?: "All") })
                }
            }
        }
        if (items.isNotEmpty() && weeks.isEmpty()) item(key = "no-matches") {
            Text(stringResource(R.string.ui_no_sessions_match_these_filters), Modifier.padding(top = 16.dp), color = EisenColors.MutedForeground)
            TextButton(onClick = { limitWeek = false; filter = null }) { Text(stringResource(R.string.ui_show_all_sessions)) }
        }
        for ((week, sessions) in weeks) {
            item(key = "week:$week") {
                WeekHeading(weekTitle(week, thisWeek), "${counted(sessions.size, "session")} · ${weekTime(sessions.sumOf { it.seconds })}")
            }
            itemsIndexed(sessions, key = { _, item -> item.key }) { index, item ->
                val shape = groupedShape(index == 0, index == sessions.lastIndex)
                SwipeToDelete(item.name, shape, onDelete = { delete(item) }, modifier = Modifier.animateItem().padding(bottom = 2.dp)) {
                    LogRow(item, shape) {
                        // Only a plain timer can be asked "What was it?": its sheet lives in the model's overlay.
                        if (item is LogItem.Interval && item.session.wodId == null) dispatch(Msg.History.OpenActivity(item.session.id))
                        else opened = item.key
                    }
                }
            }
        }
    }

    model.activitySheet?.let { sheet ->
        (items.firstOrNull { it.key == "t:" + sheet.sessionId } as? LogItem.Interval)?.let { item ->
            TimerSheet(item, onDelete = { delete(item) }, onClose = { dispatch(Msg.History.CloseActivity) }) {
                dispatch(Msg.Timer.SetActivity(item.session.id, it))
            }
        }
    }

    items.firstOrNull { it.key == opened }?.let { item ->
        val close = { opened = null }
        when (item) {
            is LogItem.Interval -> TimerSheet(item, onDelete = { delete(item) }, onClose = close, onActivity = null)
            is LogItem.Manual -> ActivityDetail(
                item, model,
                calories = { calories(CalorieSession.Activity(item.session.id)) },
                onRepeat = { close(); dispatch(Msg.Activities.Repeat(item.session.id)) },
                onDelete = { delete(item) },
                onClose = close,
            )
            is LogItem.Lift -> WorkoutDetail(
                item,
                calories = { calories(CalorieSession.Lift(item.workout.id)) },
                onShare = { sharing = item.workout.id },
                onSaveRoutine = { close(); dispatch(Msg.Routines.Begin(item.workout.id)) },
                onEdit = { draft = item.workout },
                onDelete = { delete(item) },
                onClose = close,
            )
        }
    }

    // Both lie over the workout they came from and return to it.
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
}

@Composable
private fun WeekHeading(title: String, total: String) {
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text(total, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
    }
}

/** The rows of a week read as one card: round at its ends, nearly square between them. */
private fun groupedShape(first: Boolean, last: Boolean): Shape {
    val top = if (first) 18.dp else 4.dp
    val bottom = if (last) 18.dp else 4.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
private fun LogRow(item: LogItem, shape: Shape, onOpen: () -> Unit) {
    Surface(onClick = onOpen, modifier = Modifier.fillMaxWidth(), shape = shape, color = EisenColors.Card, contentColor = EisenColors.Foreground) {
        Row(
            Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val spoken = formatDate(item.startedAt)
            Column(
                // As wide as the widest weekday at any text size, so the names line up.
                Modifier.widthIn(min = with(LocalDensity.current) { 34.sp.toDp() }).clearAndSetSemantics { contentDescription = spoken },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(formatWeekday(item.startedAt), fontSize = 12.sp, lineHeight = 16.sp, color = EisenColors.MutedForeground)
                Text(formatDayOfMonth(item.startedAt), fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
            }
            if (!largeText()) Icon(item.icon(), contentDescription = null, Modifier.size(22.dp), tint = EisenColors.MutedForeground)
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.summary(), style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
                    if (item is LogItem.Interval) Outcome(item.session)
                }
            }
            val records = item.records()
            if (records > 0) Row(
                Modifier.clearAndSetSemantics { contentDescription = counted(records, "record") },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Trophy, contentDescription = null, Modifier.size(18.dp), tint = EisenColors.Achievement)
                if (records > 1) Text(records.toString(), color = EisenColors.Achievement, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Says so when a timer did not run to its end. */
@Composable
private fun Outcome(session: TimerSession) {
    val outcome = timerOutcome(session)
    if (outcome != TimerOutcome.COMPLETED) {
        Text(OUTCOME_LABELS.getValue(outcome), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = EisenColors.Warn)
    }
}

private val OnDestructive = Color(0xFF2B0A0A)

/**
 * Swiping a row to the left deletes the session. It takes 40% of the width or a fling, so a
 * sloppy vertical scroll does not delete anything. TalkBack gets the same as an action.
 */
@Composable
private fun SwipeToDelete(name: String, shape: Shape, onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // Not saved: a session brought back by Undo must come back as a row, not as a swiped-away one.
    val state = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.4f }) }
    SwipeHaptics(state)
    SwipeToDismissBox(
        state = state,
        backgroundContent = {
            // Only while swiping: at rest the red would show at the row's round corners.
            if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Row(
                    Modifier.fillMaxSize().clip(shape).background(EisenColors.Destructive).padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Trash, contentDescription = null, tint = OnDestructive)
                    Text(stringResource(R.string.shared_delete), color = OnDestructive, fontWeight = FontWeight.Bold, fontSize = 16.sp)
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

/** One session, opened from its row: the name, when it was, its [actions] beside that, and the [content] below. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionSheet(
    title: String,
    line: String,
    onClose: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val state = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { state.hide() }.invokeOnCompletion { onClose() } }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = state, containerColor = EisenColors.Card, contentColor = EisenColors.Foreground) {
        Column(Modifier.padding(start = ScreenInset, end = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                ActionIcon(Icons.Close, stringResource(R.string.shared_close), onClick = close)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(line, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
                actions()
            }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = ScreenInset).padding(top = 8.dp, bottom = 20.dp)) {
            content(close)
        }
    }
}

/** A timer of the log. [onActivity]: the chips of "What was it?" set, change or clear it at once; null for a WOD, which is what it was. */
@Composable
private fun TimerSheet(item: LogItem.Interval, onDelete: () -> Unit, onClose: () -> Unit, onActivity: ((Activity?) -> Unit)?) {
    val session = item.session
    SessionSheet(
        session.name, "${formatDate(session.startedAt)} · ${sessionLine(session)}", onClose,
        actions = {
            if (item.record) RecordMark()
            ActionIcon(Icons.Trash, "Delete ${session.name}", onClick = onDelete)
        },
    ) { close ->
        Outcome(session)
        HeartChart(session.heart)
        if (onActivity != null) {
            Spacer(Modifier.height(8.dp))
            ChipChoice("What was it?", ACTIVITIES, session.activity, { it.label }, onActivity, icon = { sportIcon(it.label) })
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = close, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.shared_done), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
private fun ActivityDetail(item: LogItem.Manual, model: Model, calories: @Composable () -> Unit, onRepeat: () -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    val session = item.session
    SessionSheet(
        item.name, "${formatDate(session.loggedAt)} · ${activityDuration(item.seconds.toInt())}", onClose,
        actions = { ActionIcon(Icons.Trash, "Delete ${item.name}", onClick = onDelete) },
    ) {
        session.origin?.let { Text("Health Connect · $it", color = EisenColors.MutedForeground) }
        session.routine.blocks.forEach { block ->
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(sportIcon(block.sport), contentDescription = null, Modifier.size(20.dp), tint = EisenColors.MutedForeground)
                Text("${block.sport} · ${activityDuration(block.durationSeconds)}")
            }
            val summary = block.metricSummary()
            if (summary.isNotEmpty()) Text(summary, fontWeight = FontWeight.SemiBold)
            block.metrics.sets.forEach { Text(it.summary(model.state.settings.unit), color = EisenColors.MutedForeground) }
            if (block.metrics.notes.isNotBlank()) Text(block.metrics.notes, color = EisenColors.MutedForeground)
        }
        HeartChart(session.heart)
        calories()
        Button(onClick = onRepeat, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 52.dp)) {
            Text(stringResource(R.string.shared_repeat), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
private fun WorkoutDetail(
    item: LogItem.Lift,
    calories: @Composable () -> Unit,
    onShare: () -> Unit,
    onSaveRoutine: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    val workout = item.workout
    var menuOpen by remember { mutableStateOf(false) }
    SessionSheet(
        workout.name, listOfNotNull(formatDate(workout.startedAt), durationMinutes(workout)?.let { "$it min" }).joinToString(" · "), onClose,
        actions = {
            ActionIcon(ShareIcon, "Share ${workout.name}", onClick = onShare)
            ActionIcon(Icons.Pencil, "Edit ${workout.name}", onClick = onEdit)
            Box {
                ActionIcon(MoreIcon, "More options for ${workout.name}", onClick = { menuOpen = true })
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.shared_save_as_routine)) },
                        onClick = {
                            menuOpen = false
                            onSaveRoutine()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.shared_delete), color = EisenColors.Destructive) },
                        leadingIcon = { Icon(Icons.Trash, contentDescription = null, tint = EisenColors.Destructive) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        },
    ) {
        workout.exercises.forEachIndexed { index, log ->
            if (index > 0) HorizontalDivider(color = EisenColors.Border)
            for ((part, record) in log.loadRows(log.id in item.records)) LiftRow(part, workout, record)
        }
        HeartChart(workout.heart)
        calories()
    }
}

@Composable
private fun LiftRow(log: ExerciseLog, workout: Workout, record: Boolean) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        // Large text leaves no room for a name beside its sets: it takes a line of its own.
        val stacked = largeText()
        if (stacked) LiftName(log, record, Modifier.fillMaxWidth())
        LogLine(log, workout, record, stacked)
        rirLine(log)?.let { Text(it, Modifier.fillMaxWidth().padding(top = 2.dp), fontSize = 13.sp, color = EisenColors.MutedForeground, textAlign = TextAlign.End) }
    }
}

@Composable
private fun LiftName(log: ExerciseLog, record: Boolean, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(log.name, fontSize = 15.sp, modifier = Modifier.weight(1f, fill = false))
        if (record) {
            Spacer(Modifier.width(6.dp))
            RecordMark()
        }
    }
}

@Composable
private fun LogLine(log: ExerciseLog, workout: Workout, record: Boolean, stacked: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (stacked) Spacer(Modifier.weight(1f)) else LiftName(log, record, Modifier.weight(1f))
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
                val missed = reps == null || (log.targetReps != null && reps < log.targetReps)
                Text(
                    reps?.let { setText(it, log.timed) } ?: "–",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (missed) EisenColors.Warn else EisenColors.Foreground,
                )
            }
        }
    }
}
