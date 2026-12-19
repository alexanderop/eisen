package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.roundTo
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.MAX_RIR
import io.github.alexanderop.eisen.feature.workout.rirText
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The body of a strength insight's sheet, under the sheet's own header and variant chips: a headline that answers the
 * card's question, the picture that shows it, then the numbers and rows behind it.
 */
@Composable
internal fun InsightDetail(model: Model, card: ProgressCard, insight: TrainingInsight, scroll: ScrollState, addFood: (String?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (insight) {
            is TopFoods -> FoodRankingDetail(model, insight, card.tint(), addFood)
            is BigThree -> BigThreeDetail(insight)
            is RepRecords -> RepRecordDetail(insight)
            is MaxHistory -> MaxDetail(card, insight)
            is MuscleSets -> MuscleSetsDetail(insight)
            is LastTrained -> LastTrainedDetail(insight)
            is SetEffort -> EffortDetail(insight)
            is SameLoad -> SameLoadDetail(insight)
            is LiftTarget -> LiftGoalDetail(insight)
            is ActiveDays -> ActiveDaysDetail(insight)
            is FollowThrough -> FollowThroughDetail(insight)
            is WorkoutDuration -> TrendDetail(model, card, scroll)
        }
        Caption(card.description)
    }
}

// ——— Shared pieces ———

private val TileShape = RoundedCornerShape(12.dp)
private val RowShape = RoundedCornerShape(12.dp)
private val Ink = Color(0xFF0B0C0E)

/** "12 sets": the number large, its unit small beside it, both on one baseline, wrapping as one text at large sizes. */
@Composable
private fun Headline(kicker: String?, value: String, unit: String?, badge: String? = null, tint: Color = EisenColors.Primary) {
    val large = largeText()
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        kicker?.let { Text(it, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium) }
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontSize = if (large) 34.sp else 46.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.4).sp)) {
                    append(value)
                }
                if (unit != null) withStyle(SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium, color = EisenColors.MutedForeground)) {
                    append(" $unit")
                }
            },
            style = TabularNumbers, lineHeight = if (large) 40.sp else 52.sp,
        )
        badge?.let { Badge(it, tint) }
    }
}

@Composable
private fun Badge(text: String, tint: Color) {
    Text(text, Modifier.clip(RoundedCornerShape(8.dp)).background(tint.copy(alpha = .12f)).padding(horizontal = 8.dp, vertical = 4.dp),
        color = tint, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun InsightSection(text: String) {
    Text(text, Modifier.padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun Caption(text: String) {
    Text(text, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
}

private class InsightStat(val label: String, val value: String, val tint: Color? = null)

/** Small numbers on soft tiles, a row of [perRow], one a row at large text so no value is cut. */
@Composable
private fun InsightStats(stats: List<InsightStat>, perRow: Int = 3) {
    FlowRow(
        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = if (largeText()) 1 else perRow,
    ) {
        for (stat in stats) {
            Column(
                Modifier.weight(1f).clip(TileShape).background(EisenColors.Muted).padding(horizontal = 10.dp, vertical = 9.dp)
                    .semantics(mergeDescendants = true) {},
            ) {
                Text(stat.label, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                Text(stat.value, color = stat.tint ?: EisenColors.Foreground, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumbers))
            }
        }
    }
}

/** A labelled row that picks what the picture above shows; a second tap takes it back. */
@Composable
private fun PickRow(
    selected: Boolean, onClick: () -> Unit, color: Color, name: String, value: String,
    detail: String? = null, fraction: Float? = null, hollow: Boolean = false,
) {
    val large = largeText()
    val spec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val ground by animateColorAsState(if (selected) EisenColors.Muted else Color.Transparent, spec, label = "row ground")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RowShape).background(ground)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(12.dp).clip(CircleShape)
                .then(if (hollow) Modifier.border(1.5.dp, color, CircleShape) else Modifier.background(color)),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(name, color = if (selected) EisenColors.Primary else EisenColors.Foreground, fontWeight = FontWeight.SemiBold)
            detail?.let { Caption(it) }
            if (large) Text(value, fontWeight = FontWeight.SemiBold)
            fraction?.let { ProgressTrack(it, color, height = 4.dp) }
        }
        if (!large) Text(value, fontWeight = FontWeight.SemiBold, style = LocalTextStyle.current.merge(TabularNumbers))
    }
}

/** A pick that buzzes like an option chosen or taken back. */
@Composable
private fun rememberToggle(current: String?, set: (String?) -> Unit): (String) -> Unit {
    val haptics = rememberHaptics()
    val now by rememberUpdatedState(current)
    return remember(haptics) {
        { name: String ->
            val off = now == name
            haptics.toggle(!off)
            set(if (off) null else name)
        }
    }
}

private fun percentOf(part: Int, whole: Int) = if (whole == 0) 0 else (part * 100f / whole).roundToInt()

// ——— Sets by muscle group ———

@Composable
private fun MuscleSetsDetail(insight: MuscleSets) {
    val groups = insight.groups
    val total = groups.sumOf { it.sets }
    val max = groups.maxOfOrNull { it.sets }?.coerceAtLeast(1) ?: 1
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val pick = rememberToggle(chosen) { chosen = it }
    val selected = groups.firstOrNull { it.name == chosen }
    val heat = groups.associate { it.name to it.sets.toFloat() / max }
    val trained = groups.filter { it.sets > 0 }

    if (selected == null) {
        Headline("Last 7 days", total.toString(), if (total == 1) "set" else "sets",
            badge = if (total == 0) null else "${trained.size} of ${counted(groups.size, "group")} trained")
    } else {
        Headline(selected.name, selected.sets.toString(), if (selected.sets == 1) "set" else "sets",
            badge = if (selected.sets == 0) "Last trained · ${selected.recency}"
                else "${percentOf(selected.sets, total)}% of all sets · ${selected.recency}")
    }
    val said = if (trained.isEmpty()) "Body map, no sets in the last 7 days"
        else "Body map, " + trained.joinToString { "${it.name} ${counted(it.sets, "set")}" }
    MuscleMap(heat, chosen, pick, said)
    HeatLegend("Fewer sets", "More sets")
    if (total == 0) {
        EmptyPanel("No sets in the last 7 days", "Log a working set in a workout and its muscle group lights up here.")
    } else {
        val top = trained.first()
        val untrained = groups.filter { it.sets == 0 && it.name in MAPPED_GROUPS }
        InsightStats(listOf(
            InsightStat("Most sets", top.name, EisenColors.Primary),
            InsightStat("Groups", "${trained.size} of ${groups.size}"),
            InsightStat("Sets per group", formatNumber(roundTo(total.toDouble() / trained.size, .1))),
        ))
        if (untrained.isNotEmpty()) Caption("No sets in the last 7 days for " + untrained.joinToString { it.name })
    }
    InsightSection("By group")
    Column(Modifier.selectableGroup()) {
        for (group in groups) {
            val onMap = group.name in MAPPED_GROUPS
            PickRow(
                chosen == group.name, { pick(group.name) }, heatColor(heat[group.name] ?: 0f), group.name,
                counted(group.sets, "set"),
                detail = if (onMap) (if (group.sets > 0) "${percentOf(group.sets, total)}% of sets" else "Last · ${group.recency}")
                    else "Not on the map",
                fraction = group.sets.toFloat() / max, hollow = !onMap,
            )
        }
    }
    Caption(insight.headline)
}

/** The scale under a map: the unlit colour fading into the accent. */
@Composable
private fun HeatLegend(low: String, high: String) {
    val stops = listOf(0f, .25f, .5f, .75f, 1f).map { heatColor(if (it == 0f) .01f else it) }
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Caption(low)
        Row(Modifier.weight(1f).height(6.dp).clip(CircleShape)) {
            for (color in stops) Box(Modifier.weight(1f).fillMaxHeight().background(color))
        }
        Caption(high)
    }
}

// ——— Last trained ———

/** How lit a group is by how fresh its last set is: today brightest, a fortnight or more faint, never unlit. */
private fun freshness(daysAgo: Long?): Float = when {
    daysAgo == null -> 0f
    daysAgo <= 1 -> 1f
    daysAgo <= 3 -> .72f
    daysAgo <= 7 -> .45f
    daysAgo <= 14 -> .22f
    else -> .08f
}

@Composable
private fun LastTrainedDetail(insight: LastTrained) {
    val groups = insight.groups
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val pick = rememberToggle(chosen) { chosen = it }
    val selected = groups.firstOrNull { it.name == chosen }
    val heat = groups.associate { it.name to freshness(it.daysAgo) }
    val logged = groups.filter { it.daysAgo != null }
    val week = logged.count { (it.daysAgo ?: Long.MAX_VALUE) < 7 }

    when {
        selected == null -> Headline("Trained in the last 7 days", "$week of ${groups.size}", "groups",
            badge = logged.minByOrNull { it.daysAgo ?: Long.MAX_VALUE }?.let { "Latest · ${it.name}, ${it.recency.lowercase()}" })
        selected.daysAgo == null || selected.daysAgo < 2 -> Headline(selected.name, selected.recency, null,
            badge = "${counted(selected.sets, "set")} in the last 7 days")
        else -> Headline(selected.name, selected.daysAgo.toString(), "days ago",
            badge = "${counted(selected.sets, "set")} in the last 7 days")
    }
    val said = if (logged.isEmpty()) "Body map, no sets logged"
        else "Body map, " + logged.joinToString { "${it.name} ${it.recency}" }
    MuscleMap(heat, chosen, pick, said)
    HeatLegend("Weeks ago", "Today")
    if (logged.isEmpty()) {
        EmptyPanel("No sets logged yet", "Finish a workout and each muscle group you trained starts its clock here.")
    } else {
        val freshest = logged.minBy { it.daysAgo ?: Long.MAX_VALUE }
        val oldest = logged.maxBy { it.daysAgo ?: Long.MIN_VALUE }
        val never = groups.count { it.daysAgo == null }
        InsightStats(listOf(
            InsightStat("Freshest", freshest.name, EisenColors.Primary),
            InsightStat("Longest gap", oldest.name),
            InsightStat("Never", if (never == 0) "None" else counted(never, "group")),
        ))
        val waiting = groups.filter { it.name in MAPPED_GROUPS && (it.daysAgo ?: Long.MAX_VALUE) >= 7 }
        if (waiting.isNotEmpty()) Caption("A week or more since: " + waiting.joinToString { it.name })
    }
    InsightSection("By group")
    Column(Modifier.selectableGroup()) {
        for (group in groups) {
            val onMap = group.name in MAPPED_GROUPS
            PickRow(
                chosen == group.name, { pick(group.name) }, heatColor(heat[group.name] ?: 0f), group.name, group.recency,
                detail = if (onMap) "${counted(group.sets, "set")} in 7 days" else "Not on the map · ${counted(group.sets, "set")} in 7 days",
                hollow = !onMap,
            )
        }
    }
}

// ——— Reps in reserve ———

private fun repsLeft(rir: Int) = when {
    rir == 0 -> "No reps left"
    rir >= MAX_RIR -> "$MAX_RIR or more reps left"
    else -> counted(rir, "rep") + " left"
}

@Composable
private fun EffortDetail(insight: SetEffort) {
    if (insight.rated == 0) {
        EmptyPanel("No effort ratings yet", "Log an effort rating during rest to see it here.")
        Caption("${insight.headline} · 28 days")
        return
    }
    val counts = insight.counts
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val pick = rememberToggle(chosen) { chosen = it }
    val picked = chosen?.toIntOrNull()?.takeIf { it in counts.indices }
    val shown = picked ?: counts.indices.maxBy { counts[it] }
    Headline(if (picked == null) "Most common rating" else repsLeft(shown), rirText(shown), "RIR",
        badge = "${percentOf(counts[shown], insight.rated)}% of rated sets · ${counted(counts[shown], "set")}",
        tint = EffortColors[shown])
    EffortStrip(counts, picked)
    val hard = counts.take(2).sum()
    val easy = counts.drop(3).sum()
    InsightStats(listOf(
        InsightStat("Rated", "${insight.rated} of ${insight.total}"),
        InsightStat("0–1 RIR", "${percentOf(hard, insight.rated)}%", EffortColors[0]),
        InsightStat("3+ RIR", "${percentOf(easy, insight.rated)}%", EffortColors[MAX_RIR]),
    ))
    InsightSection("By rating")
    Column(Modifier.selectableGroup()) {
        for ((i, count) in counts.withIndex()) {
            PickRow(picked == i, { pick(i.toString()) }, EffortColors[i], "${rirText(i)} RIR", counted(count, "set"),
                detail = "${repsLeft(i)} · ${percentOf(count, insight.rated)}%",
                fraction = count.toFloat() / (counts.maxOrNull() ?: 1).coerceAtLeast(1))
        }
    }
    InsightSection("Rated sets")
    ProgressTrack(insight.rated.toFloat() / insight.total.coerceAtLeast(1), EisenColors.Primary)
    Caption("${insight.headline} · 28 days. Unrated sets stay out of the bar.")
}

/** Every rated set as one bar, split by rating, growing in from the left; a picked rating keeps its colour. */
@Composable
private fun EffortStrip(counts: List<Int>, picked: Int?) {
    val grow = grownFraction(1f)
    val spec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val alphas = counts.indices.map { i ->
        animateFloatAsState(if (picked == null || picked == i) 1f else .25f, spec, label = "rating alpha").value
    }
    Box(Modifier.fillMaxWidth().height(22.dp).clearAndSetSemantics {}) {
        Row(Modifier.fillMaxWidth(grow.coerceAtLeast(.001f)).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for ((i, count) in counts.withIndex()) if (count > 0) {
                Box(Modifier.weight(count.toFloat()).fillMaxHeight().clip(RoundedCornerShape(6.dp))
                    .background(EffortColors[i].copy(alpha = alphas[i])))
            }
        }
    }
}

// ——— Same lift, same load ———

@Composable
private fun SameLoadDetail(insight: SameLoad) {
    val match = insight.match
    if (match == null) {
        EmptyPanel("No matching pair yet", "Rate the final set in two workouts with the same weight, sets and reps.")
        return
    }
    val before = match.previous.rir.coerceIn(0, MAX_RIR)
    val after = match.recent.rir.coerceIn(0, MAX_RIR)
    val (verdict, tint) = when {
        match.recent.rir > match.previous.rir -> "More reps left on the final set" to Mint
        match.recent.rir < match.previous.rir -> "Fewer reps left on the final set" to EisenColors.Warn
        else -> "Same final-set rating" to Sky
    }
    Headline("${insight.subject} · ${match.work}", "${rirText(match.previous.rir)} → ${rirText(match.recent.rir)}", "RIR",
        badge = verdict, tint = tint)
    RirScale(before, after, tint)
    InsightStats(listOf(
        InsightStat(match.previous.day, "${rirText(match.previous.rir)} RIR"),
        InsightStat(match.recent.day, "${rirText(match.recent.rir)} RIR", tint),
    ), perRow = 2)
    Caption("Final set of the latest two workouts with ${match.work}. The hollow mark is the earlier one.")
}

/** The ratings 0 to 4+ on a line: the earlier rating hollow, the latest sliding over from it. */
@Composable
private fun RirScale(before: Int, after: Int, tint: Color) {
    val steps = MAX_RIR + 1
    val moved = remember { Animatable(before.toFloat()) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(before, after) { moved.snapTo(before.toFloat()); moved.animateTo(after.toFloat(), spec) }
    val track = EisenColors.Border
    val ground = EisenColors.Card
    Column(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        Canvas(Modifier.fillMaxWidth().height(40.dp)) {
            val cell = size.width / steps
            fun x(value: Float) = cell * (value + .5f)
            val y = size.height / 2
            drawLine(track, Offset(x(0f), y), Offset(x(MAX_RIR.toFloat()), y), 4.dp.toPx(), StrokeCap.Round)
            for (i in 0 until steps) drawCircle(track, 4.dp.toPx(), Offset(x(i.toFloat()), y))
            if (before != after) drawLine(tint.copy(alpha = .45f), Offset(x(before.toFloat()), y), Offset(x(moved.value), y),
                4.dp.toPx(), StrokeCap.Round)
            drawCircle(ground, 9.dp.toPx(), Offset(x(before.toFloat()), y))
            drawCircle(EisenColors.MutedForeground, 8.dp.toPx(), Offset(x(before.toFloat()), y), style = Stroke(2.dp.toPx()))
            drawCircle(tint.copy(alpha = .2f), 15.dp.toPx(), Offset(x(moved.value), y))
            drawCircle(tint, 9.dp.toPx(), Offset(x(moved.value), y))
        }
        Row(Modifier.fillMaxWidth()) {
            for (i in 0 until steps) Text(rirText(i), Modifier.weight(1f), textAlign = TextAlign.Center,
                color = if (i == after) tint else EisenColors.MutedForeground, style = MaterialTheme.typography.labelMedium)
        }
    }
}

// ——— Lift goal ———

private val MILESTONES = listOf(.25f, .5f, .75f, 1f)

@Composable
private fun LiftGoalDetail(insight: LiftTarget) {
    val goal = insight.target
    if (goal == null) {
        EmptyPanel("No goal for ${insight.subject}", "Choose a target weight and date. The arc fills as your best completed lift closes the gap.")
        return
    }
    val fraction = goal.fraction ?: 0f
    Text(insight.subject, color = EisenColors.MutedForeground, style = MaterialTheme.typography.labelLarge)
    Text(goal.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    GoalGauge(goal, fraction)
    goal.way?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
    goal.left?.let { Text(it) }
    goal.pace?.let { Caption(it) }
    MilestoneList(fraction, insight)

}

/**
 * Three quarters of a circle from the starting weight to the goal. The arc grows to the best lift when the sheet
 * opens and each milestone lights as the arc passes it; with animations off it is drawn full at once.
 */
@Composable
private fun GoalGauge(goal: TargetCard, fraction: Float) {
    val shown = grownFraction(fraction.coerceIn(0f, 1f))
    val accent = EisenColors.Primary
    val track = EisenColors.Muted
    val unlit = EisenColors.Border
    val ground = EisenColors.Card
    val reached = fraction >= 1f
    val large = largeText()
    val hub = @Composable {
        Column(Modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (reached) Icon(Icons.Check, null, Modifier.size(28.dp), tint = accent)
            Text(goal.percent ?: "–", fontSize = if (large) 30.sp else 44.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1.4).sp, style = TabularNumbers)
            Caption(if (reached) "Reached" else "of the way")
            goal.line?.let { Badge(it, accent) }
        }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.widthIn(max = 232.dp).fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
                val stroke = 16.dp.toPx()
                val radius = size.minDimension / 2 - stroke
                val center = Offset(size.width / 2, size.height / 2)
                val topLeft = center - Offset(radius, radius)
                val arc = Size(radius * 2, radius * 2)
                drawArc(track, GAUGE_START, GAUGE_SWEEP, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
                if (shown > 0f) {
                    drawArc(accent.copy(alpha = .16f), GAUGE_START, GAUGE_SWEEP * shown, false, topLeft, arc,
                        style = Stroke(stroke * 1.9f, cap = StrokeCap.Round))
                    drawArc(accent, GAUGE_START, GAUGE_SWEEP * shown, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                fun at(share: Float): Offset {
                    val angle = Math.toRadians((GAUGE_START + GAUGE_SWEEP * share).toDouble())
                    return center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * radius
                }
                for (m in MILESTONES) {
                    val lit = shown >= m - 1e-4f
                    drawCircle(ground, 5.5.dp.toPx(), at(m))
                    drawCircle(if (lit) accent else unlit, 3.5.dp.toPx(), at(m))
                }
                if (shown > 0f && !reached) {
                    drawCircle(ground, 11.dp.toPx(), at(shown))
                    drawCircle(accent, 8.dp.toPx(), at(shown))
                }
            }
            if (!large) hub()
        }
        if (large) hub()
    }
}

private const val GAUGE_START = 135f
private const val GAUGE_SWEEP = 270f

@Composable
private fun MilestoneList(fraction: Float, insight: LiftTarget) {
    InsightSection("Milestones")
    val next = MILESTONES.firstOrNull { fraction < it - 1e-4f }
    Column {
        for (m in MILESTONES) {
            val lit = fraction >= m - 1e-4f
            val weight = insight.milestone(m)
            if (m != MILESTONES.first()) HorizontalDivider(color = EisenColors.Border)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(24.dp).clip(CircleShape)
                        .background(if (lit) EisenColors.Primary else Color.Transparent)
                        .border(1.5.dp, if (lit) EisenColors.Primary else if (m == next) EisenColors.Foreground else EisenColors.Border, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { if (lit) Icon(Icons.Check, null, Modifier.size(15.dp), tint = EisenColors.OnPrimary) }
                Text("${(m * 100).roundToInt()}%", Modifier.widthIn(min = 44.dp), fontWeight = FontWeight.SemiBold,
                    style = LocalTextStyle.current.merge(TabularNumbers))
                Text(weight.orEmpty(), Modifier.weight(1f), style = LocalTextStyle.current.merge(TabularNumbers))
                Text(when {
                    lit -> "Reached"
                    m == next -> "Next"
                    else -> ""
                }, color = if (lit) EisenColors.Primary else EisenColors.MutedForeground, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

// ——— Active days ———

@Composable
private fun ActiveDaysDetail(insight: ActiveDays) {
    val days = insight.days
    val weeks = days.chunked(7)
    var longest = 0
    var run = 0
    for (day in days) {
        run = if (day.sessions > 0) run + 1 else 0
        longest = maxOf(longest, run)
    }
    val sessions = days.sumOf { it.sessions }
    Headline("Last 4 weeks", insight.active.toString(), if (insight.active == 1) "active day" else "active days",
        badge = if (longest >= 2) "Longest run · $longest days in a row" else null, tint = Sky)
    MonthGrid(days)
    Caption("Brighter days have more sessions. Today is outlined.")
    if (insight.active == 0) {
        EmptyPanel("No active days yet", "Each day with a workout, a timer or an activity lights up a square.")
        return
    }
    InsightStats(listOf(
        InsightStat("Sessions", sessions.toString(), Sky),
        InsightStat("This week", weeks.lastOrNull()?.count { it.sessions > 0 }?.let { "$it of 7" } ?: "–"),
        InsightStat("Longest run", counted(longest, "day")),
    ))
    InsightSection("By week")
    for (week in weeks) {
        val count = week.count { it.sessions > 0 }
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(week.first().label, Modifier.widthIn(min = 92.dp), color = EisenColors.MutedForeground)
            ProgressTrack(count / 7f, Sky, Modifier.weight(1f))
            Text("$count/7", fontWeight = FontWeight.SemiBold, style = LocalTextStyle.current.merge(TabularNumbers))
        }
    }
    InsightSection("Sessions")
    for (day in days.filter { it.sessions > 0 }.asReversed()) {
        HorizontalDivider(color = EisenColors.Border)
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(day.label, Modifier.weight(1f))
            Text(counted(day.sessions, "session"), fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Four weeks of squares, Monday first, each with its date; they fade in one after another when the sheet opens. */
@Composable
private fun MonthGrid(days: List<RecapDay>) {
    val grow = grownFraction(1f)
    val said = days.filter { it.sessions > 0 }.joinToString { it.label }.ifEmpty { "No active days" }
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = said }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (label in "MTWTFSS") Text(label.toString(), Modifier.weight(1f), textAlign = TextAlign.Center,
                color = EisenColors.MutedForeground, style = MaterialTheme.typography.labelMedium)
        }
        for ((w, week) in days.chunked(7).withIndex()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (slot in 0 until 7) {
                    val index = w * 7 + slot
                    val day = week.getOrNull(slot)
                    val shown = ((grow * (days.size + 6) - index) / 6f).coerceIn(0f, 1f)
                    val color = when {
                        day == null -> Color.Transparent
                        day.sessions == 0 -> EisenColors.Muted
                        day.sessions == 1 -> Sky.copy(alpha = .6f)
                        else -> Sky
                    }
                    val today = index == days.lastIndex
                    Box(
                        Modifier.weight(1f).heightIn(min = 36.dp).aspectRatio(1f, matchHeightConstraintsFirst = false)
                            .clip(RoundedCornerShape(9.dp)).background(color.copy(alpha = color.alpha * shown))
                            .then(if (today) Modifier.border(2.dp, EisenColors.Foreground, RoundedCornerShape(9.dp)) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (day != null) Text(day.date.dayOfMonth.toString(),
                            color = if (day.sessions > 0) Ink else EisenColors.MutedForeground,
                            fontWeight = if (day.sessions > 0) FontWeight.Bold else FontWeight.Normal,
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

// ——— Plan follow-through ———

@Composable
private fun FollowThroughDetail(insight: FollowThrough) {
    if (insight.due == 0) {
        EmptyPanel("No visits due", "Planned visits from the last 28 days count here once their day has passed or you complete them.")
        if (insight.extra > 0) Caption(counted(insight.extra, "extra session") + " in the last 28 days")
        return
    }
    val fraction = insight.fraction ?: 0f
    val percent = "${(fraction * 100).roundToInt()}%"
    val missed = (insight.due - insight.visits).coerceAtLeast(0)
    val large = largeText()
    Box(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$percent, ${insight.headline}" },
        contentAlignment = Alignment.Center) {
        ProgressRing(fraction, Sky, 176.dp, 14.dp) {
            if (!large) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(percent, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.2).sp, style = TabularNumbers)
                Caption("followed")
            }
        }
    }
    Headline("Last 28 days", "${insight.visits} of ${insight.due}", "planned visits",
        badge = if (large) percent else null, tint = Sky)
    InsightStats(listOf(
        InsightStat("Completed", insight.visits.toString(), Sky),
        InsightStat("Missed", missed.toString(), if (missed > 0) EisenColors.Warn else null),
        InsightStat("Extra", insight.extra.toString(), Mint),
    ))
    InsightSection("Visits")
    FlowRow(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(insight.due) { i ->
            val done = i < insight.visits
            Box(Modifier.size(18.dp).clip(RoundedCornerShape(5.dp))
                .background(if (done) Sky else Color.Transparent)
                .border(1.5.dp, if (done) Sky else EisenColors.Border, RoundedCornerShape(5.dp)))
        }
        repeat(insight.extra) {
            Box(Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(Mint.copy(alpha = .55f)))
        }
    }
    Caption("Filled: completed. Outlined: missed. Green: sessions beyond the plan.")
}

@Composable
private fun FoodRankingDetail(model: Model, insight: TopFoods, tint: Color, add: (String?) -> Unit) {
    val first = insight.foods.firstOrNull()
    if (first == null) {
        EmptyPanel("No foods in the last 28 days", "Choose a food in your diary to start your list.")
        Button(onClick = { add(null) }, modifier = Modifier.fillMaxWidth()) { Text("Log food") }
        return
    }
    var selected by rememberSaveable { mutableStateOf(first.id) }
    val food = insight.foods.firstOrNull { it.id == selected } ?: first
    Headline(food.name, food.days.toString(), if (food.days == 1) "day" else "days", "Last 28 days", tint)
    InsightStats(listOf(
        InsightStat("Times logged", food.logs.toString()),
        InsightStat("Total kcal", food.kcal.toString()),
        InsightStat("Total protein", "${formatNumber(roundTo(food.protein, .1))} g"),
    ))
    val currentName = food.currentName(model)
    if (currentName != null) {
        Button(onClick = { add(food.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Log $currentName again")
        }
    } else Caption("This food is no longer in your library.")
    Column(Modifier.selectableGroup()) {
        for (row in insight.foods) {
            PickRow(food.id == row.id, { selected = row.id }, tint, row.name, counted(row.days, "day"),
                detail = "Last logged · ${row.lastDay}", fraction = row.days.toFloat() / first.days)
        }
    }
}

@Composable
private fun BigThreeDetail(insight: BigThree) {
    InsightSection("Heaviest sets · All time")
    for (lift in insight.lifts) {
        val set = lift.heaviest
        Column(Modifier.fillMaxWidth().clip(TileShape).background(EisenColors.Muted).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(lift.name, style = MaterialTheme.typography.titleMedium)
            if (set == null) Caption("Log a weighted set of ${lift.name} to see it here.")
            else {
                Text(set.set, color = Mint, style = MaterialTheme.typography.titleLarge)
                Caption("${set.workout} · ${set.date}")
                lift.bestEstimate?.let {
                    Text("Best estimated 1RM · ${it.estimatedWeight}", fontWeight = FontWeight.SemiBold)
                    Caption("${it.set} · ${it.date}")
                }
            }
        }
    }
}

@Composable
private fun RepRecordDetail(insight: RepRecords) {
    val first = insight.records.firstOrNull()
    if (first == null) {
        EmptyPanel(insight.subject, "Log a weighted set to see your rep records.")
        return
    }
    var selected by rememberSaveable { mutableIntStateOf(first.reps) }
    val set = insight.records.firstOrNull { it.reps == selected } ?: first
    Headline("${insight.subject} · ${counted(set.reps, "rep")}", formatNumber(set.load), set.unit.label,
        "${set.workout} · ${set.date}")
    val peak = insight.records.maxOf { it.load }
    Column(Modifier.selectableGroup()) {
        for (row in insight.records) PickRow(row.reps == set.reps, { selected = row.reps }, Mint,
            counted(row.reps, "rep"), row.weight, detail = row.date.toString(), fraction = (row.load / peak).toFloat())
    }
}

@Composable
private fun MaxDetail(card: ProgressCard, insight: MaxHistory) {
    if (insight.sessions.isEmpty()) {
        EmptyPanel(insight.subject, "Log a weighted set of 1–10 reps to see your estimate.")
        return
    }
    var cursor by rememberSaveable { mutableIntStateOf(insight.sessions.lastIndex) }
    val index = cursor.coerceIn(insight.sessions.indices)
    val set = insight.sessions[index]
    Headline(insight.subject, formatNumber(set.estimate), set.unit.label, "${set.set} · ${set.date}")
    Text(set.workout, style = MaterialTheme.typography.titleMedium)
    insight.best?.let { Caption("All-time best · ${it.estimatedWeight} from ${it.set} · ${it.date}") }
    if (insight.sessions.size > 1) ReadingLines(card, card.points, index) { cursor = it }
    InsightSection("Recent workouts")
    Column(Modifier.selectableGroup()) {
        for (i in insight.sessions.indices.reversed()) {
            val row = insight.sessions[i]
            PickRow(i == index, { cursor = i }, EisenColors.Primary, row.workout, row.estimatedWeight,
                detail = "${row.date} · ${row.set}")
        }
    }
}
