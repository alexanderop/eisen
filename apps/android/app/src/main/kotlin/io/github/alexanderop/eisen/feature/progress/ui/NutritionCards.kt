package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.food.ui.FoodIconImage
import io.github.alexanderop.eisen.feature.food.ui.SourceRow
import io.github.alexanderop.eisen.feature.food.ui.tint
import kotlin.math.roundToInt

private const val SHOWN_FOODS = 5

/** Over or under a goal is stated in words. The tint belongs to the card and never judges the number. */
@Composable
private fun Note(text: String) {
    Text(text, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
}

private fun ProgressCard.topFood(point: CardPoint): String? {
    val top = CardMix(1, point.sources).parts.firstOrNull() ?: return null
    return nutrient?.let { "Most from ${top.label} · ${it.amount(top.value)}" }
}

private fun ProgressCard.proteinStatus(point: CardPoint): String? {
    val day = point.food ?: return null
    val goal = day.goal ?: return null
    val value = point.value ?: return null
    if (nutrient != Nutrient.PROTEIN || day.partial) return null
    return if (day.onGoal == true) "Goal reached today" else "${goal - value.roundToInt()} g left today"
}

/** One card per row: today's result, what it came from, the record over the chart's days and the days themselves. */
@Composable
internal fun NutritionStat(card: ProgressCard, count: Int) {
    val recent = card.points.takeLast(count)
    val point = recent.lastOrNull() ?: return
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CardTitle(card)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            if (point.value == null) Note("${card.amountOn(point)} today")
            else FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), itemVerticalAlignment = Alignment.Bottom) {
                Text(card.number(point.value), fontSize = 34.sp, style = TabularNumbers, fontWeight = FontWeight.Bold)
                Text("${card.unit} today", Modifier.padding(bottom = 2.dp), color = EisenColors.MutedForeground, fontWeight = FontWeight.SemiBold)
            }
            card.goalLabel(point)?.let { Note(it) }
        }
        card.proteinStatus(point)?.let { Note(it) }
        card.partialNote(point)?.let { Note(it) }
        card.topFood(point)?.let { Note(it) }
        Note(card.historyNote(recent))
        if (recent.none { it.value != null }) return@Column
        Sparkline(card, Modifier.fillMaxWidth().height(62.dp), count, grid = true)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (label in listOf(recent.first().label, counted(recent.size, "day"), point.label)) {
                Text(label, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Two per row keeps the result, its goal and the record. Three per row keeps the result and one line of context. */
@Composable
internal fun ColumnScope.NutritionTile(card: ProgressCard, third: Boolean) {
    val recent = card.points.takeLast(8)
    val point = recent.lastOrNull() ?: return
    val value = point.value
    val goal = point.food?.goal
    if (value == null) {
        TileNote(if (point.food?.partial == true) "Not recorded today" else "Log a meal in Food")
        card.goalLabel(point)?.let { TileNote(it) }
        if (!third) {
            recent.lastOrNull { it.value != null }?.let { TileNote("${it.label} · ${card.amountOn(it)}") }
            if (goalRecord(recent) != null) TileNote(card.historyNote(recent))
        }
        return
    }
    TileValue(card.reading(value), third)
    if (goal != null) {
        if (!third) card.goalLabel(point)?.let { TileNote(it) }
        ProgressTrack((value / goal).toFloat(), card.tint(), animate = false)
        if (!point.food.partial) TileNote(card.proteinStatus(point) ?: "${(value / goal * 100).roundToInt()}% today")
    } else TileNote(stringResource(R.string.shared_today))
    when {
        third -> if (point.food?.partial == true) TileNote(stringResource(R.string.ui_partial_data))
        else -> {
            card.partialNote(point)?.let { TileNote(it) }
            card.topFood(point)?.let { TileNote(it) } ?: TileNote(card.historyNote(recent))
        }
    }
}

/** The three biggest contributors, with the largest in front. Keep the numbers outside the artwork. */
@Composable
private fun FoodPlate(sources: NutrientSources) {
    val foods = sources.mix.parts.take(3)
    val color = sources.nutrient.tint()
    Box(Modifier.size(108.dp).background(color.copy(alpha = .09f), CircleShape), contentAlignment = Alignment.Center) {
        Box(Modifier.size(88.dp).background(color.copy(alpha = .10f), CircleShape))
        if (foods.size == 3) FoodIconImage(sources.icon(foods[2]), Modifier.offset(23.dp, (-20).dp), 54.dp)
        if (foods.size >= 2) FoodIconImage(sources.icon(foods[1]), Modifier.offset((-21).dp, (-10).dp), 62.dp)
        val offset = if (foods.size == 1) Modifier else Modifier.offset(12.dp, 16.dp)
        FoodIconImage(sources.icon(foods.first()), offset, 74.dp)
    }
}

/** The selected day in the sheet: its amount, the goal of that day, and where the two stand. */
@Composable
internal fun NutritionReading(card: ProgressCard, point: CardPoint, sources: NutrientSources) {
    val day = point.food
    val top = sources.mix.parts.firstOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Note(if (day?.today == true && point.value != null) "Today · ${point.label}" else point.label)
                if (point.value == null) {
                    Text(card.amountOn(point) + if (day?.today == true) " today" else "", style = MaterialTheme.typography.titleLarge)
                } else {
                    if (day?.partial == true) Note("At least")
                    FlowRow(itemVerticalAlignment = Alignment.Bottom) {
                        Text(card.number(point.value), style = TabularNumbers, fontSize = 46.sp, fontWeight = FontWeight.Bold)
                        Text(card.unit, Modifier.padding(start = 6.dp, bottom = 4.dp), color = EisenColors.MutedForeground, style = MaterialTheme.typography.titleMedium)
                    }
                }
                card.goalLabel(point)?.let { Note(it) }
            }
            if (top != null && !largeText()) FoodPlate(sources)
        }
        if (point.value != null) day?.goal?.let { ProgressTrack((point.value / it).toFloat(), card.tint(), height = 9.dp) }
        card.goalGap(point)?.let { Text(it, fontWeight = FontWeight.SemiBold) }
        if (top != null) {
            val basis = if (sources.missing > 0) "known" else "logged"
            Text("${top.label} supplied ${sources.share(0)} of your $basis ${sources.nutrient.label.lowercase()}.",
                style = MaterialTheme.typography.bodyMedium)
        }
        card.partialNote(point)?.let { Note("$it. The total is a minimum.") }
        if (card.points.all { (it.food?.entries ?: 0) == 0 }) Note("Log food in your diary to see daily totals.")
    }
}

/** The dashed line is the goal of the selected day, which is not the goal of every bar once a goal has changed. */
@Composable
internal fun NutritionBars(card: ProgressCard, points: List<CardPoint>, index: Int, select: (Int) -> Unit) {
    val goal = points[index].food?.goal
    ReadingBars(card.copy(goal = goal), points, index, select)
    if (goal != null && points.mapNotNull { it.food?.goal }.distinct().size > 1) Caption("Dashed line: the goal of ${points[index].label}")
}

/** Which foods made the selected day, then how the days of the range did against the goal. */
@Composable
internal fun NutritionDetail(card: ProgressCard, points: List<CardPoint>, point: CardPoint, sources: NutrientSources) {
    val foods = sources.mix.parts
    if (foods.isNotEmpty()) {
        var all by rememberSaveable(point.date.toString()) { mutableStateOf(false) }
        Text("${sources.nutrient.title} · ${point.label}", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        val visible = if (all) foods.size else minOf(foods.size, SHOWN_FOODS)
        for (i in 0 until visible) SourceRow(sources, i)
        if (foods.size > SHOWN_FOODS) TextButton(onClick = { all = !all }) {
            Text(if (all) stringResource(R.string.ui_show_fewer_foods) else "Show all ${foods.size} foods")
        }
        if (point.food?.partial == true) Caption("Shares use known amounts only.")
    }
    if (points.none { (it.food?.entries ?: 0) > 0 }) return
    val record = goalRecord(points)
    Text(if (record != null) stringResource(R.string.ui_goal_consistency) else stringResource(R.string.ui_usual_day), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    Text(card.historyNote(points))
    if (record != null) Caption(card.goalRule(points))
}
