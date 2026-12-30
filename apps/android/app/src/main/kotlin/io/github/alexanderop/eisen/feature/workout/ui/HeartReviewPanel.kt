package io.github.alexanderop.eisen.feature.workout.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.findExercise
import io.github.alexanderop.eisen.app.elm.settings
import io.github.alexanderop.eisen.core.bpm
import io.github.alexanderop.eisen.core.holdText
import io.github.alexanderop.eisen.core.second
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*
import kotlin.math.roundToInt

private val PeakColor = EisenColors.Destructive
private val RecoveryColor = EisenColors.Rest
private val numbers @Composable get() = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Bold)

/** The review of [workout] with the lifter's own limit, null when its pulse cannot be matched to its sets. */
@Composable
fun rememberHeartReview(model: Model, workout: Workout): HeartReview? {
    val under = model.settings.recoveredUnder
    return remember(workout, under) { heartReview(workout, under) }
}

/**
 * A finished workout with its pulse: the hardest set, the longest recovery, the pulse over the exercises, and both
 * numbers for each exercise. An exercise opens on its sets. [records] are the exercises that set one.
 */
@Composable
fun HeartReviewPanel(model: Model, workout: Workout, review: HeartReview, records: Set<String>, dispatch: (Msg) -> Unit) {
    var chosen by rememberSaveable(workout.id) { mutableStateOf<String?>(null) }
    var cursor by remember(workout.id, chosen) { mutableStateOf<Int?>(null) }
    val log = workout.exercises.firstOrNull { it.id == chosen && review.of(it.id).isNotEmpty() }
    val top = remember { BringIntoViewRequester() }
    // The rows are under the chart: choosing one far down must show what it did to the chart.
    LaunchedEffect(log?.id) { if (log != null) top.bringIntoView() }
    BackHandler(enabled = log != null) { chosen = null }
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().bringIntoViewRequester(top)) {
            if (log == null) Highlights(workout, review) { chosen = it }
            else TextButton(onClick = { chosen = null }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                Icon(Icons.ChevronLeft, null, Modifier.size(18.dp))
                Text(stringResource(R.string.heart_review_whole), Modifier.padding(start = 6.dp), fontWeight = FontWeight.Bold)
            }
            Readout(workout, review, cursor, if (log == null) R.string.heart_review_slide else R.string.heart_review_slide_only)
            PulseChart(workout, review, log, cursor) { cursor = it }
            if (log == null) ExerciseStrip(model, workout, review) { chosen = it }
        }
        RecoveryLimit(review.under) { dispatch(Msg.Settings.SetRecoveredUnder(it)) }
        if (log == null) {
            ColumnTitles(stringResource(R.string.heart_review_exercise))
            for (each in workout.exercises) ExerciseRow(model, workout, each, review, each.id in records) { chosen = each.id }
            Totals(review)
        } else {
            Row(Modifier.padding(top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ExerciseTile(findExercise(model, log.id)?.image, log.name)
                Text(log.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            }
            ColumnTitles(stringResource(R.string.heart_review_set))
            for (set in log.sets.indices) SetRow(workout, log, set, review)
        }
    }
}

@Composable
private fun Highlights(workout: Workout, review: HeartReview, open: (String) -> Unit) {
    val hardest = review.hardest
    val slowest = review.slowest
    fun name(set: SetPulse) = workout.exercises.firstOrNull { it.id == set.exercise }?.name.orEmpty()
    val tiles: List<@Composable (Modifier) -> Unit> = listOfNotNull(
        hardest?.let { set -> { modifier -> Highlight(modifier, PeakColor, R.string.heart_review_highest, "${set.peak}", "bpm", stringResource(R.string.heart_review_name_set, name(set), set.set + 1)) { open(set.exercise) } } },
        slowest?.let { set -> { modifier -> Highlight(modifier, RecoveryColor, R.string.heart_review_longest, recoveryText(set), "min", stringResource(R.string.heart_review_name_set, name(set), set.set + 1)) { open(set.exercise) } } },
    )
    if (largeText()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { tiles.forEach { it(Modifier.fillMaxWidth()) } }
    else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) { tiles.forEach { it(Modifier.weight(1f).fillMaxHeight()) } }
}

@Composable
private fun Highlight(modifier: Modifier, color: Color, title: Int, value: String, unit: String, detail: String, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(16.dp), color = EisenColors.Muted, contentColor = EisenColors.Foreground) {
        Column(Modifier.padding(horizontal = 13.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Dot(color)
                Text(stringResource(title), style = MaterialTheme.typography.labelMedium, color = EisenColors.MutedForeground)
            }
            Text(buildAnnotatedString {
                append(value)
                withStyle(MaterialTheme.typography.bodyMedium.toSpanStyle().copy(color = EisenColors.MutedForeground)) { append(" $unit") }
            }, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Black)
            Text(detail, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Dot(color: Color) = Box(Modifier.size(9.dp).background(color, CircleShape))

@Composable
private fun readout(workout: Workout, review: HeartReview, second: Int): Pair<String, String> {
    val points = review.trace.points
    val at = points.binarySearchBy(second) { it.second }
    val near = (if (at < 0) listOf(-at - 2, -at - 1) else listOf(at)).mapNotNull(points::getOrNull).minByOrNull { kotlin.math.abs(it.second - second) }
    val pulse = near?.takeIf { kotlin.math.abs(it.second - second) <= SIGNAL_GAP / 2 }
    val exercise = review.exerciseAt(second)
    val sets = review.of(exercise.orEmpty())
    val during = sets.firstOrNull { second in it.at - SET_SECONDS..it.at }
    val after = sets.lastOrNull { it.at < second }
    val name = workout.exercises.firstOrNull { it.id == exercise }?.name.orEmpty()
    val place = when {
        during != null -> stringResource(R.string.heart_review_name_set, name, during.set + 1)
        after != null -> stringResource(R.string.heart_review_after_set, name, after.set + 1)
        else -> name
    }
    return (pulse?.let { "${it.bpm} bpm" } ?: stringResource(R.string.heart_review_no_reading)) to "${formatClock(second)} · $place"
}

@Composable
private fun Readout(workout: Workout, review: HeartReview, cursor: Int?, hint: Int) {
    FlowRow(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp).heightIn(min = 24.dp), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        if (cursor == null) Text(stringResource(hint), style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
        else {
            val (pulse, place) = readout(workout, review, cursor)
            Text(pulse, fontWeight = FontWeight.Bold)
            Text(place, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
        }
    }
}

/** Where a second and a pulse are drawn. The labels of the peaks go above [top], the sets' numbers below [bottom]. */
private class Plot(val range: IntRange, val floor: Int, val ceiling: Int, val width: Float, val top: Float, val bottom: Float) {
    fun x(second: Int) = width * (second - range.first) / (range.last - range.first).coerceAtLeast(1)
    fun y(bpm: Int) = top + (bottom - top) * (ceiling - bpm) / (ceiling - floor)
}

@Composable
private fun PulseChart(workout: Workout, review: HeartReview, log: ExerciseLog?, cursor: Int?, onCursor: (Int) -> Unit) {
    val range = remember(review, log?.id) { review.range(log?.id) }
    val under = review.under
    val points = review.trace.points
    val floor = remember(review) { minOf(points.minOf { it.bpm }, under) - 5 }
    val ceiling = remember(review) { maxOf(points.maxOf { it.bpm }, under) + 5 }
    val shown = remember(review, range) { points.filter { it.second in range } }
    val sets = remember(review, log?.id) { if (log == null) workout.exercises.mapNotNull { review.peakOf(it.id) } else review.of(log.id) }
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelMedium.copy(color = EisenColors.Foreground, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
    val quiet = label.copy(color = EisenColors.MutedForeground)
    val setName = log?.let { review.of(it.id).associate { set -> set.set to stringResource(R.string.heart_review_set_number, set.set + 1) } }.orEmpty()
    val title = stringResource(R.string.heart_review_chart)
    val state = cursor?.let { readout(workout, review, it) }?.let { "${it.first}, ${it.second}" }.orEmpty()
    val move by rememberUpdatedState(onCursor)
    val line = if (largeText()) 26.dp else 20.dp
    fun DrawScope.plot() = Plot(range, floor, ceiling, size.width, line.toPx(), size.height - if (log == null) 2.dp.toPx() else line.toPx())
    Box(
        Modifier.fillMaxWidth().height(if (log == null) 150.dp else 170.dp)
            .pointerInput(range) { detectTapGestures { move(at(it.x, size.width, range)) } }
            .pointerInput(range) { detectHorizontalDragGestures { change, _ -> change.consume(); move(at(change.position.x, size.width, range)) } }
            .semantics {
                contentDescription = title
                stateDescription = state
                progressBarRangeInfo = ProgressBarRangeInfo((cursor ?: range.first).toFloat(), range.first.toFloat()..range.last.toFloat().coerceAtLeast(range.first + 1f))
                setProgress { value -> move(value.roundToInt().coerceIn(range)); true }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val plot = plot()
            val limit = plot.y(under)
            drawLine(EisenColors.MutedForeground, Offset(0f, limit), Offset(size.width, limit), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
            if (log == null) for (span in review.spans.drop(1)) drawLine(EisenColors.Border, Offset(plot.x(span.from), plot.top), Offset(plot.x(span.from), size.height), 1.dp.toPx())
            pulse(plot, shown, review.sets.filter { it.recovery != null })
            place(measurer, "$under", quiet, 0f, limit - line.toPx() + 2.dp.toPx(), mutableListOf(), centered = false)
            // The highest first: where two peaks are too close for both numbers, the higher one keeps its own.
            val taken = mutableListOf<ClosedFloatingPointRange<Float>>()
            for (set in sets.sortedByDescending { it.peak ?: 0 }) {
                val peak = set.peak ?: continue
                val spot = Offset(plot.x(set.peakAt), plot.y(peak))
                drawCircle(EisenColors.Card, 6.dp.toPx(), spot)
                drawCircle(EisenColors.Foreground, 4.dp.toPx(), spot)
                place(measurer, "$peak", label, spot.x, spot.y - line.toPx() - 3.dp.toPx(), taken)
            }
            val names = mutableListOf<ClosedFloatingPointRange<Float>>()
            if (log != null) for (set in sets) place(measurer, setName[set.set].orEmpty(), quiet, plot.x(set.at), plot.bottom + 2.dp.toPx(), names)
        }
        if (cursor != null) Canvas(Modifier.fillMaxSize()) {
            val plot = plot()
            val x = plot.x(cursor.coerceIn(range))
            drawLine(EisenColors.Foreground, Offset(x, 0f), Offset(x, plot.bottom), 1.dp.toPx())
        }
    }
}

private fun at(x: Float, width: Int, range: IntRange) =
    (range.first + x / width.coerceAtLeast(1) * (range.last - range.first)).roundToInt().coerceIn(range)

/** The line in two colours: blue from a peak until the pulse is down, red for the rest. A lost signal stays a gap. */
private fun DrawScope.pulse(plot: Plot, points: List<Int>, sets: List<SetPulse>) {
    val climb = Path()
    val calm = Path()
    var last: Int? = null
    var index = 0
    for (point in points) {
        val before = last
        last = point
        while (index < sets.lastIndex && point.second > sets[index].downAt) index++
        val set = sets.getOrNull(index)
        val path = if (set != null && point.second > set.peakAt && point.second <= set.downAt) calm else climb
        if (before == null || point.second - before.second > SIGNAL_GAP) {
            drawCircle(PeakColor, 1.dp.toPx(), Offset(plot.x(point.second), plot.y(point.bpm)))
            continue
        }
        path.moveTo(plot.x(before.second), plot.y(before.bpm))
        path.lineTo(plot.x(point.second), plot.y(point.bpm))
    }
    drawPath(climb, PeakColor, style = Stroke(2.dp.toPx()))
    drawPath(calm, RecoveryColor, style = Stroke(2.5.dp.toPx()))
}

private val SetPulse.downAt: Int get() = at + (recovery?.seconds ?: 0)

/** Draws [text] at [x], unless a label in [taken] is already there. */
private fun DrawScope.place(measurer: TextMeasurer, text: String, style: TextStyle, x: Float, y: Float, taken: MutableList<ClosedFloatingPointRange<Float>>, centered: Boolean = true) {
    val layout = measurer.measure(text, style, softWrap = false, maxLines = 1)
    val left = (if (centered) x - layout.size.width / 2f else x).coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
    val room = left - 3.dp.toPx()..left + layout.size.width + 3.dp.toPx()
    if (taken.any { it.start < room.endInclusive && room.start < it.endInclusive }) return
    taken += room
    drawText(layout, topLeft = Offset(left, y.coerceAtLeast(0f)))
}

/** The exercises under the line, each as wide as its time. The rows below offer the same with names, so TalkBack skips these. */
@Composable
private fun ExerciseStrip(model: Model, workout: Workout, review: HeartReview, open: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 4.dp).height(48.dp).clearAndSetSemantics {}) {
        for (span in review.spans) {
            val width: Dp = (maxWidth * ((span.to - span.from).toFloat() / review.end) - 3.dp).coerceAtLeast(2.dp)
            Box(
                Modifier.offset(x = maxWidth * (span.from.toFloat() / review.end)).width(width).fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp)).background(EisenColors.Muted).clickable { open(span.exercise) },
                contentAlignment = Alignment.Center,
            ) {
                val name = workout.exercises.firstOrNull { it.id == span.exercise }?.name.orEmpty()
                if (width >= 30.dp) ExerciseTile(findExercise(model, span.exercise)?.image, name, size = minOf(40.dp, width - 4.dp))
            }
        }
    }
}

@Composable
private fun RecoveryLimit(under: Int, onPick: (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Dot(RecoveryColor)
        Text(stringResource(R.string.heart_review_limit, under), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
        TextButton(onClick = { open = !open }) { Text(stringResource(if (open) R.string.shared_done else R.string.heart_review_change)) }
    }
    if (open) ChipChoice(stringResource(R.string.heart_review_limit_title), listOf(100, 110, 120, 130, 140), under, { "$it" }, { it?.let(onPick) }, Modifier.padding(bottom = 8.dp))
}

@Composable
private fun ColumnTitles(first: String) {
    if (largeText()) return
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clearAndSetSemantics {}) {
        val style = MaterialTheme.typography.labelMedium.copy(color = EisenColors.MutedForeground)
        Text(first, Modifier.weight(1f), style = style)
        Text(stringResource(R.string.heart_review_peak), Modifier.width(PEAK_WIDTH), style = style, textAlign = TextAlign.End)
        Text(stringResource(R.string.heart_review_recovery), Modifier.width(RECOVERY_WIDTH), style = style, textAlign = TextAlign.End)
    }
}

private val PEAK_WIDTH = 56.dp
private val RECOVERY_WIDTH = 84.dp

@Composable
private fun ExerciseRow(model: Model, workout: Workout, log: ExerciseLog, review: HeartReview, record: Boolean, open: () -> Unit) {
    val known = review.of(log.id).isNotEmpty()
    PulseRow(review, review.peakOf(log.id), review.slowestOf(log.id), Modifier.clickable(enabled = known, onClick = open)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!largeText()) ExerciseTile(findExercise(model, log.id)?.image, log.name)
            Column {
                for ((index, row) in log.loadRows(record).withIndex()) {
                    val (part, best) = row
                    if (index == 0) Text(log.name, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SetsLine(part, workout)
                        if (best) RecordMark()
                    }
                    rirLine(part)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground) }
                }
            }
        }
    }
}

/** "102.5kg · 5 5 4", a missed set in the colour of one. */
@Composable
private fun SetsLine(log: ExerciseLog, workout: Workout) {
    val spoken = "Sets: " + log.sets.joinToString(", ") { it?.let { count -> setText(count, log.timed) } ?: "not logged" }
    val load = fmtLoad(log.equipment, log.weight, workout.unit)
    Text(buildAnnotatedString {
        append("$load ·")
        for (reps in log.sets) {
            append(" ")
            val target = log.targetReps
            val missed = reps == null || target != null && reps < target
            withStyle(TextStyle(color = if (missed) EisenColors.Warn else EisenColors.Foreground).toSpanStyle()) { append(reps?.let { setText(it, log.timed) } ?: "–") }
        }
    }, Modifier.semantics { contentDescription = "$load. $spoken" }, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
}

@Composable
private fun SetRow(workout: Workout, log: ExerciseLog, set: Int, review: HeartReview) {
    val pulse = review.of(log.id).firstOrNull { it.set == set }
    PulseRow(review, pulse, pulse, Modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("${set + 1}", Modifier.background(EisenColors.Muted, RoundedCornerShape(9.dp)).padding(horizontal = 10.dp, vertical = 4.dp), style = numbers)
            val reps = log.sets[set]
            val target = log.targetReps
            Text(
                if (reps == null) "–" else "${fmtLoad(log.equipment, log.weightAt(set), workout.unit)} × ${setText(reps, log.timed)}",
                fontWeight = FontWeight.Bold,
                color = if (reps == null || target != null && reps < target) EisenColors.Warn else EisenColors.Foreground,
            )
        }
    }
}

/** What was lifted on the left, [peak] and [recovery] in their columns. Large text takes the numbers under it. */
@Composable
private fun PulseRow(review: HeartReview, peak: SetPulse?, recovery: SetPulse?, modifier: Modifier, content: @Composable () -> Unit) {
    val hardest = peak != null && peak == review.hardest
    val bpm = peak?.peak
    val peakSpoken = stringResource(R.string.heart_review_peak_spoken, bpm?.toString() ?: "–")
    val time = recovery?.recovery?.let { recoveryText(recovery) } ?: "–"
    val note = recovery?.recovery?.low?.let { stringResource(R.string.heart_review_still, it) }
        ?: stringResource(R.string.heart_review_missing).takeIf { recovery != null && recovery.recovery == null }
    val timeSpoken = stringResource(R.string.heart_review_recovery_spoken, time) + note?.let { ", $it" }.orEmpty()
    HorizontalDivider(color = EisenColors.Border)
    if (largeText()) Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 10.dp)) {
        content()
        Text(peakSpoken, fontWeight = FontWeight.Bold)
        Text(timeSpoken, fontWeight = FontWeight.Bold)
    } else Row(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.heightIn(min = 64.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { content() }
        Box(Modifier.width(PEAK_WIDTH).clearAndSetSemantics { contentDescription = peakSpoken }, contentAlignment = Alignment.CenterEnd) {
            Text(
                bpm?.toString() ?: "–", if (hardest) Modifier.background(PeakColor, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 2.dp) else Modifier,
                style = numbers, color = if (hardest) EisenColors.Background else EisenColors.Foreground, maxLines = 1,
            )
        }
        Column(Modifier.width(RECOVERY_WIDTH).clearAndSetSemantics { contentDescription = timeSpoken }, horizontalAlignment = Alignment.End) {
            Text(time, style = numbers, maxLines = 1)
            if (note != null) Text(note, style = MaterialTheme.typography.labelSmall, color = EisenColors.MutedForeground, maxLines = 1)
        }
    }
}

/** "1:32", or ">2:13" when the next set came before the pulse was down. */
private fun recoveryText(set: SetPulse): String = set.recovery?.let { (if (it.low != null) ">" else "") + formatClock(it.seconds) } ?: "–"

@Composable
private fun Totals(review: HeartReview) {
    HorizontalDivider(color = EisenColors.Border)
    val zones = remember(review) { review.trace.zoneSeconds() }
    Column(Modifier.padding(vertical = 10.dp)) {
        val style = MaterialTheme.typography.bodyMedium.copy(color = EisenColors.MutedForeground)
        Text(stringResource(R.string.heart_review_average, review.trace.average), style = style)
        if (zones.isNotEmpty()) Text((1..5).joinToString(" · ") { "Z$it ${holdText(zones[it] ?: 0)}" }, style = style)
    }
}
