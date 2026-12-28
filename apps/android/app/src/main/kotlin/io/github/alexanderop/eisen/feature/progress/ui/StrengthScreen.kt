package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.app.elm.TrainPage
import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.core.ui.RemoveGoal
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.ProgressCards
import io.github.alexanderop.eisen.app.elm.HistoryRange
import io.github.alexanderop.eisen.app.elm.liftKey
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.exercises
import io.github.alexanderop.eisen.app.elm.progressOf
import io.github.alexanderop.eisen.app.elm.liftGoalAhead
import io.github.alexanderop.eisen.app.elm.liftGoalCard
import io.github.alexanderop.eisen.app.elm.liftGoalLine
import io.github.alexanderop.eisen.app.elm.liftGoalNote
import io.github.alexanderop.eisen.app.elm.liftGoalSheetView
import io.github.alexanderop.eisen.app.elm.longDay
import io.github.alexanderop.eisen.app.elm.today
import io.github.alexanderop.eisen.core.ui.ActionIcon
import io.github.alexanderop.eisen.core.ui.DayPickerDialog
import io.github.alexanderop.eisen.core.ui.Stepper
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.holdText
import io.github.alexanderop.eisen.core.ui.ChoiceGroup
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.EmptyPanel
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.ScreenBottom
import io.github.alexanderop.eisen.core.ui.fmt
import io.github.alexanderop.eisen.core.ui.formatDate
import io.github.alexanderop.eisen.core.ui.formatShortDate
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState
import io.github.alexanderop.eisen.feature.workout.*
import io.github.alexanderop.eisen.feature.workout.Workout
import io.github.alexanderop.eisen.feature.workout.recordOf
import io.github.alexanderop.eisen.feature.workout.setText
import kotlin.math.roundToInt

/** Colours checked for colour-blind separation on the card surface. A lift keeps its colour. */
private val SERIES_COLORS = listOf(
    Color(0xFF3987E5),
    Color(0xFFD95926),
    Color(0xFF199E70),
    Color(0xFFC98500),
    Color(0xFFD55181),
    Color(0xFF0CA30C),
    Color(0xFF9085E9),
    Color(0xFFE66767),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StrengthScreen(
    model: Model, dispatch: (Msg) -> Unit, hasWeeklyLifts: Boolean, cards: ProgressCards, header: @Composable () -> Unit,
) {
    val state = model.state
    val unit = state.settings.unit
    val now = remember(state.history, today(model), model.zone) { model.now }
    val history = remember(state.history, now) { state.history.filter { it.startedAt <= now } }
    var weeks by rememberSaveable { mutableIntStateOf(4) }
    var recent by rememberSaveable { mutableStateOf(false) }
    val reviews = remember(state.routines, history, unit, now, weeks) { liftReviews(state.routines, history, unit, now, weeks) }
    var range by rememberSaveable { mutableStateOf(HistoryRange.THREE_MONTHS) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    // The exercise whose goal sheet is open, over its detail.
    var goalFor by rememberSaveable { mutableStateOf<String?>(null) }
    val options = remember(state.routines, history, state.customExercises) {
        optionsOf(state.routines, history, exercises(model))
    }
    val entries = remember(history, range, now, model.zone) { entriesOf(history, range, now, model.zone) }
    val byExercise = remember(entries) { entries.groupBy { it.log.id } }
    val logged = remember(options, byExercise) { options.filter { it.id in byExercise } }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 4.dp, bottom = ScreenBottom),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ActiveLifts(model, reviews, weeks, { weeks = it }) { recent = true; picked = it }
        header()
        if (history.isEmpty() && hasWeeklyLifts) return@Column
        if (history.isEmpty() || (range == HistoryRange.ALL && entries.isEmpty())) {
            Column(Gutter) {
                EmptyPanel(stringResource(R.string.ui_no_lifts_yet), stringResource(R.string.ui_log_sets_in_a_workout_to_see_how_each_exercise_changes_over_time)) {
                    TextButton(onClick = { dispatch(Msg.Nav.ShowTrain(TrainPage.STRENGTH)) }) { Text(stringResource(R.string.shared_view_routines)) }
                }
            }
            return@Column
        }
        RangePicker(range, onChange = { range = it })
        if (logged.isEmpty()) {
            Section(Gutter) {
                Text(stringResource(R.string.ui_no_sets_logged_in_this_range), color = EisenColors.MutedForeground)
                TextButton(onClick = { range = HistoryRange.ALL }) { Text(stringResource(R.string.ui_show_all_time)) }
            }
            return@Column
        }
        Section(Gutter) {
            SectionHead(stringResource(R.string.shared_exercises), "First → latest")
            Text(stringResource(R.string.ui_completed_lifts_total_reps_or_longest_holds), style = MaterialTheme.typography.bodyMedium,
                color = EisenColors.MutedForeground, modifier = Modifier.padding(bottom = 8.dp))
            for (option in logged) {
                HorizontalDivider(color = EisenColors.Border)
                val logs = byExercise.getValue(option.id)
                val change = remember(logs, unit) { liftChange(logs, unit) }
                Row(
                    Modifier.fillMaxWidth().clickable(onClickLabel = "View ${option.name} progress") { recent = false; picked = option.id }
                        .heightIn(min = 64.dp).padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(option.name, style = MaterialTheme.typography.titleMedium)
                        Text(change.readings, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
                        liftGoalLine(model, option.id)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground) }
                    }
                    change.difference?.let {
                        Text(it, color = if (change.increased) EisenColors.Primary else EisenColors.Foreground,
                            style = MaterialTheme.typography.labelLarge)
                    }
                    cards.byKey[liftKey(option.id, option.equipment, option.timed)]?.let { PinButton(it, cards, dispatch) }
                }
            }
        }
        AllLifts(unit, logged, byExercise, range)
    }

    val selected = logged.firstOrNull { it.id == picked } ?: return
    ModalBottomSheet(onDismissRequest = { picked = null }, sheetState = rememberFullSheetState()) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(selected.name, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                ActionIcon(Icons.Close, stringResource(R.string.shared_close), onClick = { picked = null })
            }
            val detail = byExercise.getValue(selected.id)
            val shown = if (recent) detail.filter { it.time >= now - weeks * 7 * 86_400_000L }.ifEmpty { detail } else detail
            LiftCoach(model, selected.id, reviews.find { it.id == selected.id }, dispatch)
            ExerciseCard(history, unit, selected, shown, range, progressOf(model, selected.id).weight,
                if (recent) "$weeks weeks" else range.label())
            if (liftGoalSheetView(model, selected.id) != null) LiftGoal(model, selected.id) { goalFor = selected.id }
        }
    }
    if (goalFor == selected.id) LiftGoalSheet(model, selected.id, dispatch) { goalFor = null }
}

/** The goal of the exercise under its chart: how far the best lift is on the way, or the offer to set one. */
@Composable
private fun LiftGoal(model: Model, id: String, onEdit: () -> Unit) {
    val goal = liftGoalCard(model, id)
    Column(Modifier.padding(top = 16.dp)) {
        HorizontalDivider(color = EisenColors.Border)
        Text(stringResource(R.string.shared_goal), Modifier.padding(top = 12.dp).semantics { heading() }, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
        if (goal == null) {
            Text(stringResource(R.string.ui_pick_a_weight_and_a_day_to_lift_it_by_and_follow_how_far_you_are), Modifier.padding(top = 4.dp, bottom = 12.dp), color = EisenColors.MutedForeground)
        } else {
            GoalWay(goal, "")
        }
        OutlinedButton(onClick = onEdit, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (goal == null) stringResource(R.string.shared_set_a_goal) else stringResource(R.string.ui_change_goal)) }
    }
}

/**
 * The sheet that sets the weight to lift in an exercise: the number in the unit of the settings, the day to lift it by
 * (a day to come, from the date picker), what that takes, "Save goal" and, with a goal set, "Remove goal". What is being
 * chosen lives here until Save sends it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiftGoalSheet(model: Model, id: String, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val view = liftGoalSheetView(model, id) ?: return
    var value by rememberSaveable(id) { mutableDoubleStateOf(view.value) }
    var day by rememberSaveable(id) { mutableStateOf(view.day) }
    var picking by rememberSaveable(id) { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberFullSheetState()) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${view.name} goal", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                ActionIcon(Icons.Close, stringResource(R.string.ui_close_goal), onClick = close)
            }
            Text(stringResource(R.string.ui_weight_to_lift), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            Stepper(
                value = value,
                onValueChange = { value = it },
                step = view.step,
                snap = 0.5,
                min = view.step,
                max = view.max,
                label = "goal weight",
                format = { "${formatNumber(it)} ${view.unit.label}" },
                large = true,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Text(stringResource(R.string.ui_lift_it_by), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(longDay(day)) }
            Text(liftGoalNote(model, id, value, day), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            Button(
                onClick = {
                    dispatch(Msg.LiftGoals.Set(id, value, day))
                    close()
                },
                enabled = liftGoalAhead(model, id, value),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text(stringResource(R.string.shared_save_goal)) }
            if (view.hasGoal) {
                RemoveGoal("Remove goal", "lift goal") {
                    dispatch(Msg.LiftGoals.Clear(id))
                    close()
                }
            }
        }
    }
    if (picking) DayPickerDialog(day, view.firstDay, view.lastDay, onPick = { day = it }, onDismiss = { picking = false })
}

@Composable
private fun RangePicker(range: HistoryRange, onChange: (HistoryRange) -> Unit) {
    HistoryRangePicker(range, onChange, Gutter, allTime = true)
}

/** Every weighted exercise as its own line on one axis. */
@Composable
private fun AllLifts(unit: WeightUnit, options: List<Option>, entries: Map<String, List<Entry>>, range: HistoryRange) {
    val weighted = options.filter { it.equipment != Equipment.BODYWEIGHT }
    val lifts = remember(weighted, entries, unit) {
        weighted.take(SERIES_COLORS.size)
            .mapIndexed { index, option ->
                ChartSeries(
                    id = option.id,
                    name = option.name,
                    color = SERIES_COLORS[index],
                    points = entries.getValue(option.id).map { ChartPoint(it.time, valueOf(it, unit)) },
                )
            }
    }
    if (lifts.size <= 1) return

    // A day from another range would sit outside the chart, so a new range starts at rest.
    var liftsAt by rememberSaveable(range) { mutableStateOf<Long?>(null) }

    Section(Gutter) {
        SectionHead("All lifts", liftsAt?.let(::formatDate) ?: "Latest")
        TimeChart(
            series = lifts,
            active = liftsAt,
            onActiveChange = { liftsAt = it },
            format = { fmt(it, unit) },
            formatTime = ::formatShortDate,
            label = "Weight of every lift over time",
        )
        Column(Modifier.padding(top = 12.dp)) {
            for (line in lifts) {
                // Each lift's weight on the day under the crosshair: the last one logged up to then.
                val upTo = liftsAt ?: Long.MAX_VALUE
                val value = line.points.lastOrNull { it.time <= upTo }?.let { fmt(it.value, unit) } ?: "–"
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.width(16.dp).height(3.dp).background(line.color, RoundedCornerShape(2.dp)))
                    Text(line.name, Modifier.weight(1f), color = EisenColors.MutedForeground, fontSize = 15.sp)
                    Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
                }
            }
        }
        if (weighted.size > SERIES_COLORS.size) {
            Text(
                "Showing the first ${SERIES_COLORS.size} exercises.",
                Modifier.padding(top = 4.dp),
                color = EisenColors.MutedForeground,
                fontSize = 13.sp,
            )
        }
    }
}

/** One exercise, with what happened in every workout. */
@Composable
private fun ExerciseCard(
    history: List<Workout>,
    unit: WeightUnit,
    selected: Option,
    entries: List<Entry>,
    range: HistoryRange,
    workingWeight: Double,
    rangeLabel: String,
) {
    val bodyweight = selected.equipment == Equipment.BODYWEIGHT
    // A timed bodyweight exercise charts its longest hold, in seconds.
    val holds = bodyweight && selected.timed
    val points = remember(selected.id, entries, history, unit) { pointsOf(selected.id, entries, history, unit) }
    var pointAt by rememberSaveable(selected.id, range) { mutableStateOf<Long?>(null) }

    fun format(value: Double): String = when {
        holds -> holdText(value.roundToInt())
        bodyweight -> if (value == 1.0) "1 rep" else "${formatNumber(value)} reps"
        else -> "${formatNumber(value)} ${unit.label}"
    }

    val change = remember(entries, unit) { liftChange(entries, unit) }
    val metric = when {
        holds -> "Longest hold"
        bodyweight -> "Total reps"
        else -> "Completed lifts"
    }
    Text("$metric · $rangeLabel", color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
    Text(listOfNotNull(change.readings, change.difference).joinToString("  ·  "),
        style = MaterialTheme.typography.titleLarge, color = EisenColors.Primary, modifier = Modifier.padding(vertical = 8.dp))

    // The workout under the crosshair, or the latest one when the chart is at rest.
    val shown = points.firstOrNull { it.time == pointAt } ?: points.last()
    Readout(
        value = format(shown.value),
        sets = shown.log.sets.joinToString(" ") { it?.let { count -> setText(count, shown.log.timed) } ?: "–" },
        date = (
            listOf(formatDate(shown.time)) + listOfNotNull(
                if (shown.best) "Best ever" else if (shown.record) "Record that day" else null,
                if (shown.missed) (if (shown.log.timed) "Hold cut short" else "Missed reps") else null,
                when {
                    shown.log.light -> "Planned light day"
                    shown.deload -> "Lower load"
                    else -> null
                },
                if (shown.log.resetAccepted) "Reset accepted" else null,
            )
            ).joinToString(" · "),
    )

    if (shown.log.setWeights.isNotEmpty()) {
        val loads = shown.log.sets.indices.filter { shown.log.sets[it] != null }.map { shown.log.weightAt(it) }
        val original = entries.first { it.log === shown.log }.unit
        Text("Top set ${fmt(loads.max(), original)} · " + loads.joinToString(" / ") { fmt(it, original) },
            style = MaterialTheme.typography.bodyMedium)
    }
    if (!selected.timed) {
        Text(rirLine(shown.log)?.let { "$it · reps in reserve" } ?: "Reps in reserve not rated",
            style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
    }
    val position = points.indexOf(shown)
    if (points.size > 1) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = { pointAt = points[position - 1].time }, enabled = position > 0) { Text(stringResource(R.string.ui_previous_session)) }
        TextButton(onClick = { pointAt = points[position + 1].time }, enabled = position < points.lastIndex) { Text(stringResource(R.string.ui_next_session)) }
    }
    var graph by rememberSaveable(selected.id) { mutableStateOf("Weight") }
    val metrics = listOfNotNull("Weight", "Total reps", "Last RIR".takeIf { points.any { rirOf(it.log, it.log.sets.lastIndex) != null } })
    val activeMetric = graph.takeIf { it in metrics && !selected.timed && !bodyweight } ?: "Weight"
    if (!bodyweight && !selected.timed) ChoiceGroup(metrics, activeMetric, { it }, { graph = it })
    val line = points.mapNotNull { point ->
        when (activeMetric) {
            "Total reps" -> ChartPoint(point.time, totalReps(point.log).toDouble())
            "Last RIR" -> rirOf(point.log, point.log.sets.lastIndex)?.let { ChartPoint(point.time, it.toDouble()) }
            else -> ChartPoint(point.time, point.value, point.missed, point.deload, record = point.best)
        }
    }
    if (activeMetric == "Last RIR") Text(stringResource(R.string.ui_last_set_only_unrated_sessions_omitted), style = MaterialTheme.typography.bodySmall)
    if (activeMetric == "Total reps") Text(counted(totalReps(shown.log), "rep"), style = MaterialTheme.typography.titleMedium)
    TimeChart(
        series = listOf(ChartSeries(selected.id, selected.name, EisenColors.Primary, line, dots = activeMetric == "Last RIR")),
        active = pointAt?.takeIf { time -> line.any { it.time == time } },
        onActiveChange = { pointAt = it },
        format = {
            when {
                activeMetric == "Last RIR" -> rirText(it.roundToInt())
                activeMetric == "Total reps" -> formatNumber(it)
                holds -> holdText(it.roundToInt())
                bodyweight -> formatNumber(it)
                else -> fmt(it, unit)
            }
        },
        formatTime = ::formatShortDate,
        label = if (activeMetric == "Weight") "${selected.name} over time" else "${selected.name} · $activeMetric",
        events = activeMetric == "Weight",
    )

    if (activeMetric == "Weight") Marks(bodyweight, holds)

    // The best fully completed workout of the exercise ever, and the day it happened.
    val record = remember(history, selected.id) { recordOf(history, selected.id) }
    Stats(
        listOf(
            Stat("Workouts", points.size.toString()),
            Stat(
                "Best ever",
                record?.let { found -> format(valueOf(found.log, found.workout.unit, unit)) } ?: "–",
                record?.let { formatShortDate(it.workout.startedAt) },
            ),
            if (bodyweight || workingWeight <= 0) Stat("First in range", formatShortDate(points.first().time))
            else Stat("Working weight", format(workingWeight)),
        ),
    )
}

@Composable
private fun Readout(value: String, sets: String, date: String) {
    Column(Modifier.padding(bottom = 8.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                value,
                Modifier.alignByBaseline(),
                fontSize = 30.sp,
                lineHeight = 33.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.02).em,
            )
            Text(
                sets,
                Modifier.weight(1f).alignByBaseline(),
                fontWeight = FontWeight.SemiBold,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                textAlign = TextAlign.End,
            )
        }
        Text(date, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
    }
}

/** What the chart's markers mean. The legend only lists what this exercise can show. */
@Composable
private fun Marks(bodyweight: Boolean, holds: Boolean) {
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Mark(if (holds) "Held" else "All reps", MarkKind.DONE)
        if (!bodyweight) Mark("Missed reps", MarkKind.MISSED)
        if (!bodyweight) Mark("Lower load", MarkKind.DELOAD)
        Mark("Best ever", MarkKind.BEST)
    }
}

private enum class MarkKind { DONE, MISSED, DELOAD, BEST }

@Composable
private fun Mark(text: String, mark: MarkKind) {
    val primary = EisenColors.Primary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        // Drawn on the web's 16-unit grid so the shapes match the chart markers.
        Canvas(Modifier.size(14.dp)) {
            val unit = size.width / 16f
            val center = Offset(8 * unit, 8 * unit)
            when (mark) {
                MarkKind.DONE -> drawCircle(primary, 4.5f * unit, center)
                MarkKind.MISSED -> drawCircle(EisenColors.Warn, 4.5f * unit, center, style = Stroke(2 * unit))
                MarkKind.DELOAD -> drawPath(
                    Path().apply {
                        moveTo(2.5f * unit, 3.5f * unit)
                        lineTo(13.5f * unit, 3.5f * unit)
                        lineTo(8 * unit, 13.5f * unit)
                        close()
                    },
                    primary,
                )
                MarkKind.BEST -> {
                    drawCircle(primary, 3 * unit, center)
                    drawCircle(primary, 6.5f * unit, center, alpha = 0.7f, style = Stroke(1.5f * unit))
                }
            }
        }
        Text(text, color = EisenColors.MutedForeground, fontSize = 12.sp)
    }
}
