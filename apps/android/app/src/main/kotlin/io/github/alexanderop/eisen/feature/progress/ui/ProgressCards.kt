package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*

private val PinOutline = pathIcon("Pin", "M7 3h10v2l-2 1v5l4 4v1H5v-1l4-4V6L7 5z", "M12 16v6")
private val PinFilled = pathIcon("Pinned", "M7 3h10v2l-2 1v5l4 4v1h-6v6l-2-1v-5H5v-1l4-4V6L7 5z", filled = true)
private val Calendar = pathIcon("Calendar", "M4 5h16v16H4zM4 10h16M8 3v4M16 3v4M8 15l3 3 5-5")

@Composable
internal fun rememberProgressCards(model: Model) =
    remember(model.state, model.health.steps.totals, today(model), model.zone, localMinute(model)) { progressCards(model) }

@Composable
internal fun ProgressCard.tint() = when (group) {
    CardGroup.TRAINING, CardGroup.LIFTS, CardGroup.VOLUME -> EisenColors.Primary
    CardGroup.ACTIVITY -> Color(0xff81c7ff)
    CardGroup.WEIGHT -> Color(0xffc7a6ff)
    CardGroup.FOOD -> Color(0xffffb780)
}

@Composable
internal fun PinButton(card: ProgressCard, cards: ProgressCards, dispatch: (Msg) -> Unit) {
    val copies = cards.copies(card.key)
    val on = copies > 0
    val name = card.insight?.subject?.let { "${card.title} for $it" } ?: card.title
    IconButton(onClick = { dispatch(cards.toggle(card.key)) }) {
        Icon(if (on) PinFilled else PinOutline,
            when {
                copies > 1 -> "Unpin all $copies copies of $name from Today"
                on -> "Unpin $name from Today"
                else -> "Pin $name to Today"
            },
            modifier = Modifier.size(20.dp).rotate(32f), tint = if (on) EisenColors.Primary else EisenColors.MutedForeground)
    }
}

@Composable
internal fun StatList(model: Model, cards: ProgressCards, dispatch: (Msg) -> Unit, groups: List<CardGroup> = CardGroup.entries,
                      showGoal: Boolean = true) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Text("Your stats", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Text("Tap a pin to show a stat on Today.", color = EisenColors.MutedForeground,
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
                        Row(Modifier.weight(1f).clickable { selected = card.key }.heightIn(min = 68.dp)
                            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(card.title, fontWeight = FontWeight.SemiBold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Text(card.caption, color = EisenColors.MutedForeground,
                                        style = MaterialTheme.typography.bodyMedium)
                                    val copies = cards.copies(card.key)
                                    if (copies > 1) Text("$copies on Today", color = EisenColors.Primary,
                                        style = MaterialTheme.typography.bodyMedium)
                                    if (group == CardGroup.LIFTS) card.change(8)?.let {
                                        Text(it, color = card.tint(), style = MaterialTheme.typography.bodyMedium)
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
    selected?.let { cards.byKey[it] }?.let { card -> CardDetail(model, card, cards, dispatch) { selected = null } }
}

@Composable
fun todayCardItems(model: Model, cards: ProgressCards, dispatch: (Msg) -> Unit, editPage: (String) -> Unit): LazyListScope.() -> Unit {
    var editing by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    if (editing) EditCards(cards, dispatch, editPage = { editing = false; editPage("") }) { editing = false }
    selected?.let { index ->
        cards.pinned.getOrNull(index)?.let { card ->
            CardDetail(model, card, cards, dispatch, index) { selected = null }
        }
    }
    val columns = if (largeText()) 1 else 2
    return {
        item("progressHeader") {
            if (cards.keys.isEmpty()) {
                TextButton(onClick = { editing = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Plus, null)
                    Text("Choose progress cards")
                }
            } else {
                FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically) {
                    Text("At a glance", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold)
                    TextButton(onClick = { editing = true }) {
                        Icon(Icons.Pencil, null, Modifier.size(16.dp))
                        Text("Customize", Modifier.padding(start = 6.dp))
                    }
                }
            }
        }
        if (cards.keys.isNotEmpty()) {
            progressRows(cards.pinned, columns, editPage = editPage) { selected = it }
            item("allProgress") {
                TextButton(onClick = { dispatch(Msg.Nav.OpenProgress) }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Text("All progress")
                    Icon(Icons.ChevronRight, null, Modifier.size(18.dp))
                }
            }
        }
    }
}

internal fun cardRow(index: Int, columns: Int) = if (index == 0) 0 else 1 + (index - 1) / columns

/** Today and its editor lay out the same rows, composing only the ones near the viewport. */
internal fun LazyListScope.progressRows(cards: List<ProgressCard>, columns: Int, selection: Int? = null, editPage: ((String) -> Unit)? = null, select: (Int) -> Unit) {
    if (cards.isEmpty()) return
    items(cardRow(cards.lastIndex, columns) + 1) { row ->
        val start = if (row == 0) 0 else 1 + (row - 1) * columns
        val end = if (row == 0) 1 else minOf(start + columns, cards.size)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp).height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (index in start until end) {
                val card = cards[index]
                val outline = if (selection == index) Modifier.border(2.dp, EisenColors.Primary, MaterialTheme.shapes.large)
                    else Modifier
                val edit = if (selection == null) Modifier else Modifier.semantics {
                    selected = selection == index
                    contentDescription = "Select ${card.title}, card ${index + 1}"
                }
                EisenCard(Modifier.weight(1f).fillMaxHeight().then(outline).then(edit).editOnHold(card.key, editPage), onClick = { select(index) }) {
                    TodayStat(card, if (index == 0) 1 else 2)
                }
            }
        }
    }
}

@Composable
internal fun TodayStat(card: ProgressCard, columns: Int) {
    when {
        columns == 3 -> Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(card.title, style = MaterialTheme.typography.labelMedium, color = card.tint(), fontWeight = FontWeight.Bold)
            card.insight?.subject?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            Text(card.summary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        card.key == "steps" -> StepsCard(card, small = columns > 1)
        card.insight != null -> InsightCard(card, card.insight, small = columns > 1)
        card.mix != null -> MixCard(card, card.mix, small = columns > 1)
        columns == 1 -> CardChart(card, 8)
        else -> CompactCard(card)
    }
}

@Composable
internal fun CardTitle(card: ProgressCard, small: Boolean = false) {
    val icon = when (card.group) {
        CardGroup.TRAINING, CardGroup.LIFTS, CardGroup.VOLUME -> Icons.Workouts
        CardGroup.WEIGHT -> Icons.Scale
        CardGroup.FOOD -> Icons.Food
        CardGroup.ACTIVITY -> when (card.family) {
            "sessions", "active-days", "plan-follow" -> Calendar
            "steps" -> sportIcon("Walking")
            "duration" -> Icons.Timer
            else -> Icons.Progress
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Icon(icon, null, Modifier.size(if (small) 18.dp else 21.dp), tint = card.tint())
        Text(card.title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold,
            style = if (small) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium)
        if (!small) Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
    }
}

@Composable
private fun CardValue(card: ProgressCard, small: Boolean) {
    val value = card.latest
    if (value == null) {
        Text(if (card.group == CardGroup.FOOD) "No entry today" else "No entries yet", color = EisenColors.MutedForeground)
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), itemVerticalAlignment = Alignment.Bottom) {
        Text(card.number(value), fontSize = if (small) 24.sp else 34.sp, style = TabularNumbers, fontWeight = FontWeight.Bold)
        val suffix = when {
            card.key == "sessions" -> "/ ${card.goal}"
            value == 1.0 && card.unit in listOf("weeks", "reps") -> card.unit.dropLast(1)
            else -> card.unit
        }
        Text(suffix, color = EisenColors.MutedForeground,
            modifier = Modifier.padding(bottom = 2.dp), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CompactCard(card: ProgressCard) {
    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CardTitle(card, small = true)
        CardValue(card, small = true)
        val goal = card.goal
        if (card.key == "sessions" && goal != null && goal > 12) {
            ProgressTrack(((card.latest ?: 0.0) / goal).toFloat(), card.tint(), animate = false)
        } else if (card.key == "sessions" && goal != null) {
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(goal) { i ->
                    ProgressTrack(if (i < (card.latest ?: 0.0)) 1f else 0f, card.tint(), Modifier.weight(1f), animate = false)
                }
            }
        } else Sparkline(card, Modifier.fillMaxWidth().height(26.dp))
        val note = when {
            card.weekly -> "This week"
            card.group == CardGroup.FOOD -> goal?.let { "of $it ${card.unit} today" } ?: "Today"
            else -> card.points.lastOrNull()?.label
        }
        note?.let { Text(it, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
internal fun CardChart(card: ProgressCard, count: Int, detail: Boolean = false) {
    val recent = card.points.takeLast(count)
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!detail) CardTitle(card)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically) {
            CardValue(card, small = false)
            val note = card.goal?.let { if (card.key == "sessions") (if (it == 1) "session" else "sessions") else "of $it ${card.unit}" } ?: card.change(count)
            note?.let {
                Surface(color = card.tint().copy(alpha = .10f), shape = MaterialTheme.shapes.extraSmall) {
                    Text(it, Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontWeight = FontWeight.SemiBold, color = card.tint(), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (recent.isEmpty()) return@Column
        Sparkline(card, Modifier.fillMaxWidth().height(if (detail) 106.dp else 62.dp), count, grid = true)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val period = counted(recent.size, card.group.period.dropLast(1))
            val end = if (card.weekly) "This week" else recent.last().label
            for (label in listOf(recent.first().label, period, end).distinct()) {
                Text(label, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
internal fun Sparkline(card: ProgressCard, modifier: Modifier, count: Int = 8, grid: Boolean = false) {
    val values = card.points.takeLast(count).map { it.value }
    val present = values.filterNotNull()
    if (present.isEmpty()) return
    val color = card.tint()
    val low = if (card.bars) 0.0 else present.min()
    val high = maxOf(present.max(), card.goal?.toDouble() ?: low)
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
            val fraction = if (high == low) (if (card.bars) 0f else .5f) else ((value - low) / (high - low)).toFloat()
            val y = pad + h * (1f - fraction)
            if (card.bars) {
                drawRoundRect(if (i == values.lastIndex) color else color.copy(alpha = .55f),
                    Offset((i + .16f) * slot, y), Size(slot * .68f, (size.height - pad - y).coerceAtLeast(1.dp.toPx())),
                    CornerRadius(3.dp.toPx()))
            }
            Offset(if (values.size == 1) size.width / 2 else pad + i * (size.width - 2 * pad) / values.lastIndex, y)
        }
        if (card.bars) return@Canvas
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
