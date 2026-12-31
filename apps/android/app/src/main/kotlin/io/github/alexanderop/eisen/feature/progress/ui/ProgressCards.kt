package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.feature.food.ui.tint
import io.github.alexanderop.eisen.core.ui.*

internal val PinOutline = pathIcon("Pin", "M7 3h10v2l-2 1v5l4 4v1H5v-1l4-4V6L7 5z", "M12 16v6")
internal val PinFilled = pathIcon("Pinned", "M7 3h10v2l-2 1v5l4 4v1h-6v6l-2-1v-5H5v-1l4-4V6L7 5z", filled = true)
private val Calendar = pathIcon("Calendar", "M4 5h16v16H4zM4 10h16M8 3v4M16 3v4M8 15l3 3 5-5")

@Composable
internal fun rememberProgressCards(model: Model, expandedHistory: Boolean = false) =
    remember(model.state, model.health.steps.totals, today(model), model.zone, localMinute(model), model.musclePeriod, expandedHistory) {
        progressCards(model, expandedHistory)
    }

@Composable
internal fun ProgressCard.tint() = when (group) {
    CardGroup.TRAINING, CardGroup.LIFTS, CardGroup.VOLUME -> EisenColors.Primary
    CardGroup.ACTIVITY -> Color(0xff81c7ff)
    CardGroup.WEIGHT -> Color(0xffc7a6ff)
    CardGroup.FOOD -> nutrient?.tint() ?: Color(0xffffb780)
}

@Composable
internal fun PinButton(card: ProgressCard, cards: ProgressCards, dispatch: (Msg) -> Unit) {
    val copies = cards.copies(card.key)
    val on = copies > 0
    val name = card.insight?.subject?.let { "${card.title} for $it" } ?: card.title
    ActionIcon(
        if (on) PinFilled else PinOutline,
        when {
            copies > 1 -> "Unpin all $copies copies of $name from Today"
            on -> "Unpin $name from Today"
            else -> "Pin $name to Today"
        },
        onClick = { dispatch(cards.toggle(card.key)) },
        glyph = Modifier.size(20.dp).rotate(32f),
        tint = if (on) EisenColors.Primary else EisenColors.MutedForeground,
    )
}

/** A row must still make sense when large type removes its chart. */
@Composable
private fun ProgressCard.rowPeriod(): String? = when {
    insight is GradeInsight && insight.grade == null -> "Last 30 days"
    insight is TopFoods || insight is FollowThrough || insight is SetEffort -> "Last 28 days"
    insight is BigThree || insight is RepRecords -> "All time"
    insight is MaxHistory || group == CardGroup.LIFTS -> points.lastOrNull()?.label
    streakHistory != null -> stringResource(R.string.shared_this_week)
    else -> null
}

@Composable
internal fun StatList(model: Model, cards: ProgressCards, dispatch: (Msg) -> Unit, groups: List<CardGroup> = CardGroup.entries,
                      showGoal: Boolean = true) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val origin = remember { CardOrigin() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Text(stringResource(R.string.ui_your_stats), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.ui_tap_a_pin_to_show_a_stat_on_today), color = EisenColors.MutedForeground,
                style = MaterialTheme.typography.bodyMedium)
        }
        for (group in groups) {
            val rows = cards.options.filter { it.group == group && (showGoal || it.key != "sessions") }.flatMap { card ->
                cards.variants(card).filter { cards.copies(it.key) > 0 }.ifEmpty { listOf(card) }
            }
            if (rows.isEmpty()) continue
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(group.label, style = MaterialTheme.typography.titleMedium)
                if (rows.none { it.mix != null || it.insight != null }) Text("Last 8 ${group.period}",
                    color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
            }
            EisenCard(Modifier.fillMaxWidth()) {
                rows.forEachIndexed { index, card ->
                    if (index > 0) HorizontalDivider(color = EisenColors.Border)
                    Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        val source = remember { CardOrigin() }
                        Row(Modifier.weight(1f).trackCard(source).clickable { origin.bounds = source.bounds; selected = card.key }.heightIn(min = 68.dp)
                            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(card.title, fontWeight = FontWeight.SemiBold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Text(card.caption, color = EisenColors.MutedForeground,
                                        style = MaterialTheme.typography.bodyMedium)
                                    card.rowPeriod()?.let {
                                        Text(it, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    val copies = cards.copies(card.key)
                                    if (copies > 1) Text("$copies on Today", color = EisenColors.Primary,
                                        style = MaterialTheme.typography.bodyMedium)
                                    card.week?.let { card.weekChange(it.current) }?.let {
                                        Text(it, color = card.tint(), style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (group == CardGroup.LIFTS) card.change(8)?.let {
                                        Text("$it since ${card.points.takeLast(8).first().label}",
                                            color = card.tint(), style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                            if (!largeText()) CardMiniature(card)
                        }
                        PinButton(card, cards, dispatch)
                    }
                }
            }
        }
    }
    selected?.let { cards.byKey[it] }?.let { card -> CardDetail(model, card, cards, dispatch, origin = origin) { selected = null } }
}

internal fun todayProgressHeader(empty: Boolean, add: () -> Unit): LazyListScope.() -> Unit = {
    item("progressHeader") {
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically) {
            Text(if (empty) stringResource(R.string.ui_track_your_progress) else stringResource(R.string.ui_at_a_glance), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            TextButton(onClick = add) {
                Icon(Icons.Plus, null, Modifier.size(18.dp))
                Text(stringResource(R.string.shared_add_a_card), Modifier.padding(start = 4.dp))
            }
        }
    }
}

@Composable
internal fun TodayStat(card: ProgressCard, columns: Int) {
    when {
        card.sources != null -> SourceCard(card.sources, columns)
        columns > 1 -> CompactStat(card, third = columns == 3)
        card.key == "steps" -> StepsCard(card)
        card.insight != null -> InsightCard(card, card.insight)
        card.mix != null -> MixCard(card, card.mix)
        else -> CardChart(card, 8)
    }
}

internal fun cardIcon(card: ProgressCard) = when (card.group) {
    CardGroup.TRAINING, CardGroup.LIFTS -> Icons.Workouts
    CardGroup.VOLUME -> if (card.key == "weekly-sets") Icons.Sets else Icons.Workouts
    CardGroup.WEIGHT -> Icons.Scale
    CardGroup.FOOD -> Icons.Food
    CardGroup.ACTIVITY -> when (card.family) {
        "sessions", "active-days", "plan-follow" -> Calendar
        "steps" -> sportIcon("Walking")
        "duration", "time", "norwegian" -> Icons.Timer
        "streak" -> Icons.Streak
        "running" -> sportIcon("Running")
        else -> Icons.Progress
    }
}

@Composable
internal fun CardTitle(card: ProgressCard, small: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Icon(cardIcon(card), null, Modifier.size(if (small) 18.dp else 21.dp), tint = card.tint())
        Text(card.title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold,
            style = if (small) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium)
        if (!small) Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
    }
}

@Composable
internal fun CardValue(card: ProgressCard) {
    val value = card.latest
    if (value == null) {
        Text(stringResource(R.string.shared_no_entries_yet), color = EisenColors.MutedForeground)
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), itemVerticalAlignment = Alignment.Bottom) {
        Text(card.number(value), fontSize = 34.sp, style = TabularNumbers, fontWeight = FontWeight.Bold)
        val suffix = when {
            card.key == "sessions" || card.key == "norwegian" -> "/ ${card.goal}"
            value == 1.0 && card.unit in listOf("weeks", "reps", "sets") -> card.unit.dropLast(1)
            else -> card.unit
        }
        Text(suffix, color = EisenColors.MutedForeground,
            modifier = Modifier.padding(bottom = 2.dp), fontWeight = FontWeight.SemiBold)
    }
}

/** Weekly cards explain themselves in [WeekCard]. Nutrition and weight do in [NutritionStat] and [WeightStat]. */
private fun chartContext(card: ProgressCard, recent: List<CardPoint>): String? {
    val last = recent.lastOrNull()
    return when {
        last?.lift != null -> last.lift.caption
        card.group == CardGroup.LIFTS -> "Log a set in a workout to see your progress."
        card.streakHistory != null -> card.streakHistory.context
        else -> null
    }
}

@Composable
internal fun CardChart(card: ProgressCard, count: Int) {
    if (card.week != null) {
        WeekCard(card, card.week)
        return
    }
    if (card.nutrient != null) {
        NutritionStat(card, count)
        return
    }
    if (card.group == CardGroup.WEIGHT) {
        WeightStat(card, count)
        return
    }
    val recent = card.points.takeLast(count)
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CardTitle(card)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically) {
            CardValue(card)
            val note = card.goal?.let { "of $it ${card.unit}" } ?: card.change(count)
            note?.let {
                Surface(color = card.tint().copy(alpha = .10f), shape = MaterialTheme.shapes.extraSmall) {
                    Text(it, Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontWeight = FontWeight.SemiBold, color = card.tint(), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        chartContext(card, recent)?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
        }
        if (recent.none { it.value != null }) return@Column
        Sparkline(card, Modifier.fillMaxWidth().height(62.dp), count, grid = true)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val period = counted(recent.size, card.group.period.dropLast(1))
            val end = if (card.weekly) stringResource(R.string.shared_this_week) else recent.last().label
            for (label in listOf(recent.first().label, period, end).distinct()) {
                Text(label, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
internal fun Sparkline(card: ProgressCard, modifier: Modifier, count: Int = 8, grid: Boolean = false) {
    val recent = card.points.takeLast(count)
    val values = recent.map { it.value }
    val present = values.filterNotNull()
    if (present.isEmpty()) return
    val summary = buildString {
        append("Chart from ${recent.first().label} to ")
        append(if (card.weekly) "this week" else recent.last().label)
        val low = present.min()
        val high = present.max()
        if (low == high) append(", ${card.reading(low)}")
        else append(", low ${card.reading(low)}, high ${card.reading(high)}")
        if (present.size < recent.size) append(", ${recent.size - present.size} missing")
    }
    PlotReadings(values, card.tint(), modifier.semantics { contentDescription = summary }, grid, card.bars, card.goal)
}

@Composable
internal fun PlotReadings(
    values: List<Double?>, color: Color, modifier: Modifier, grid: Boolean, bars: Boolean = false, goal: Int? = null,
) {
    val present = values.filterNotNull()
    if (present.isEmpty()) return
    val low = if (bars) 0.0 else present.min()
    val high = maxOf(present.max(), goal?.toDouble() ?: low)
    Canvas(modifier) {
        val pad = if (grid) 6.dp.toPx() else 3.dp.toPx()
        val h = size.height - pad * 2
        if (grid) repeat(3) { row ->
            val y = pad + h * row / 2
            drawLine(Color.White.copy(alpha = .09f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())))
        }
        val slot = size.width / values.size
        val points = values.mapIndexedNotNull { i, value ->
            if (value == null) return@mapIndexedNotNull null
            val fraction = if (high == low) (if (bars) 0f else .5f) else ((value - low) / (high - low)).toFloat()
            val y = pad + h * (1f - fraction)
            if (bars) {
                drawRoundRect(if (i == values.lastIndex) color else color.copy(alpha = .55f),
                    Offset((i + .16f) * slot, y), Size(slot * .68f, (size.height - pad - y).coerceAtLeast(1.dp.toPx())),
                    CornerRadius(3.dp.toPx()))
            }
            Offset(if (values.size == 1) size.width / 2 else pad + i * (size.width - 2 * pad) / values.lastIndex, y)
        }
        if (bars) return@Canvas
        val fill = Path().apply {
            moveTo(points.first().x, size.height)
            for (point in points) lineTo(point.x, point.y)
            lineTo(points.last().x, size.height)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = .26f), Color.Transparent)))
        points.zipWithNext { a, b -> drawLine(color, a, b, if (grid) 2.5.dp.toPx() else 1.8.dp.toPx(), StrokeCap.Round) }
        if (grid) points.forEach { drawCircle(color, 2.5.dp.toPx(), it) }
        drawCircle(color, if (grid) 4.dp.toPx() else 2.5.dp.toPx(), points.last())
    }
}
