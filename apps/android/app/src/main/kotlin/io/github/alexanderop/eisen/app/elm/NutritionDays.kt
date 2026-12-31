package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.food.proteinMet
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.STREAK_TOLERANCE
import io.github.alexanderop.eisen.feature.food.round1
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * What a nutrition card knows about one diary day besides its total: how many [entries] it has, how many of them are
 * [missing] the nutrient, and the [goal] it is held against. [onGoal] is null when the day cannot be judged: nothing
 * logged, no goal, or an entry without the nutrient.
 */
data class NutrientDay(val entries: Int, val missing: Int, val goal: Int?, val onGoal: Boolean?, val today: Boolean) {
    val partial get() = missing > 0
}

/** [hits] of [days] finished, fully recorded days landed on their goal. [partial] days could not be judged. */
data class GoalRecord(val hits: Int, val days: Int, val partial: Int)

/** Calories keep the goal of each day. Protein, carbs and fat only have the goal of now, and carbs carry what a day got more or less. */
private fun goalFor(state: AppState, nutrient: Nutrient, day: String): Int? = when (nutrient) {
    Nutrient.CALORIES -> goalOfDay(state, day).first
    Nutrient.PROTEIN -> dailyProteinGrams(state)
    Nutrient.CARBS -> carbsGoalOf(state, day)
    Nutrient.FAT -> state.foodGoal.fat
}?.takeIf { it > 0 }

private fun meetsGoal(state: AppState, nutrient: Nutrient, day: String, value: Double, goal: Int): Boolean = when (nutrient) {
    Nutrient.CALORIES -> onPlan(state, day, value.roundToInt())
    Nutrient.PROTEIN -> proteinMet(value, goal)
    Nutrient.CARBS, Nutrient.FAT -> abs(value - goal) <= goal * STREAK_TOLERANCE
}

/** One point per calendar day. A day without entries, or without a recorded amount, has no value. */
internal fun nutrientPoints(
    state: AppState, nutrient: Nutrient, dates: List<LocalDate>, today: LocalDate, meals: Map<String, List<FoodEntry>>,
): List<CardPoint> = dates.map { date ->
    val day = date.toString()
    val entries = meals[day].orEmpty()
    val sources = entries.mapNotNull { entry -> nutrient.value(entry)?.let { Slice(entry.name, it) } }
    val total = sources.sumOf { it.value }
    val value = when {
        sources.isEmpty() -> null
        nutrient == Nutrient.PROTEIN -> total.roundToInt().toDouble()
        else -> round1(total)
    }
    val goal = goalFor(state, nutrient, day)
    val missing = entries.size - sources.size
    val met = if (value == null || goal == null || missing > 0) null else meetsGoal(state, nutrient, day, value, goal)
    CardPoint(date, value, sources = sources, food = NutrientDay(entries.size, missing, goal, met, date == today))
}

/** Today is still being eaten, so it never counts for or against the record. */
fun goalRecord(points: List<CardPoint>): GoalRecord? {
    val days = points.mapNotNull { it.food }.filter { !it.today && it.entries > 0 && it.goal != null }
    if (days.isEmpty()) return null
    val judged = days.mapNotNull { it.onGoal }
    return GoalRecord(judged.count { it }, judged.size, days.size - judged.size)
}

fun GoalRecord.text(nutrient: Nutrient?): String {
    val verb = if (nutrient == Nutrient.PROTEIN) "Goal reached" else "On goal"
    val kind = if (partial > 0) "complete day" else "logged day"
    return "$verb $hits of ${counted(days, kind)}"
}

/** The day's amount. With entries missing the nutrient, the known part is a minimum. */
fun ProgressCard.amountOn(point: CardPoint): String {
    val day = point.food ?: return reading(point.value)
    return when {
        point.value == null -> if (day.entries > 0) "Not recorded" else "No entry"
        day.partial -> "At least ${reading(point.value)}"
        else -> reading(point.value)
    }
}

/** Macro goals keep no history, so an earlier day says which goal it is compared with. */
fun ProgressCard.goalLabel(point: CardPoint): String? {
    val day = point.food ?: return null
    val goal = reading((day.goal ?: return null).toDouble())
    return if (day.today || nutrient == Nutrient.CALORIES) "Goal · $goal" else "Current goal · $goal"
}

/** Where the day stands against its goal, in words. Null when unrecorded amounts could change the answer. */
fun ProgressCard.goalGap(point: CardPoint): String? {
    val day = point.food ?: return null
    val goal = day.goal ?: return null
    val gap = round1((point.value ?: return null) - goal)
    val amount = reading(abs(gap))
    val side = if (gap > 0) "over" else "under"
    return when {
        nutrient == Nutrient.PROTEIN && gap >= 0 -> "Goal reached"
        day.partial && gap <= 0 -> null
        gap == 0.0 -> "Right on goal"
        day.today && gap < 0 -> if (nutrient == Nutrient.PROTEIN) "$amount to go" else "$amount under goal so far"
        !day.today && day.onGoal == true -> "On goal · $amount $side"
        else -> "$amount $side goal"
    }
}

fun ProgressCard.partialNote(point: CardPoint): String? {
    val day = point.food?.takeIf { it.partial } ?: return null
    return "Partial data · ${counted(day.missing, "entry", "entries")} without ${nutrient?.label.orEmpty().lowercase()}"
}

/** The line under a nutrition result: goal consistency, else the usual day, else what will unlock them. */
fun ProgressCard.historyNote(points: List<CardPoint>): String {
    val record = goalRecord(points)?.takeIf { it.days > 0 }
    if (record != null) return record.text(nutrient)
    val full = points.filter { point -> point.food?.let { !it.today && !it.partial } == true }.mapNotNull { it.value }
    return when {
        full.isNotEmpty() -> "${reading(round1(full.average()))} average · ${counted(full.size, "full day")} logged"
        points.none { (it.food?.entries ?: 0) > 0 } -> "Log food in your diary to see daily totals."
        else -> "Averages start after a full day with complete data."
    }
}

/** The rule behind [goalRecord], and the days it leaves out. */
fun ProgressCard.goalRule(points: List<CardPoint>): String = buildList {
    add(when (nutrient) {
        Nutrient.CALORIES -> "Each day uses its own calorie goal and the same range as your food streak."
        Nutrient.PROTEIN -> "Reaching your current protein goal counts."
        else -> "Within 10% of your current goal counts."
    })
    val skipped = points.count { point -> point.food?.let { !it.today && it.entries == 0 } == true }
    if (skipped > 0) add("${counted(skipped, "day")} without entries left out.")
    val partial = goalRecord(points)?.partial ?: 0
    if (partial > 0) add("${counted(partial, "day")} with partial data left out.")
    add("Today counts once it is over.")
}.joinToString(" ")
