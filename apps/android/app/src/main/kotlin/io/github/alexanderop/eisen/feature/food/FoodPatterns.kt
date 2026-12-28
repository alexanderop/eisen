package io.github.alexanderop.eisen.feature.food

import java.time.ZoneId
import kotlin.math.abs

/** One vote per completed local day. A repeat is useful even without a predictable schedule. */
data class FoodPattern(
    val food: Food,
    val days: Int,
    val schedule: PatternSchedule?,
    val existing: Daily?,
)

data class PatternSchedule(val weekdays: List<Int>, val minute: Int, val amount: Double, val matches: Int)

/** The diary's unsolicited prompt; the on-demand overview still shows all the patterns. */
fun foodPatternPrompt(patterns: List<FoodPattern>, dismissed: Set<String>): FoodPattern? =
    patterns.firstOrNull { it.schedule != null && it.food.id !in dismissed }

fun foodPatterns(
    log: List<FoodEntry>,
    today: String,
    zone: ZoneId,
    dailies: List<Daily>,
    find: (String) -> Food?,
): List<FoodPattern> {
    val start = plusDays(today, -USUAL_DAYS.toLong())
    val lastWeek = plusDays(today, -7)
    return log.filter { it.day >= start && it.day < today && it.daily == null && it.foodId != null }
        .groupBy { it.foodId }.mapNotNull { (id, entries) ->
            val days = entries.groupBy { it.day }
            if (days.size < 3) return@mapNotNull null
            val food = id?.let(find) ?: return@mapNotNull null
            val existing = dailies.firstOrNull { daily -> daily.items.any { it.foodId == id } }
            val draft = if (existing == null) scheduleFor(food, days, lastWeek, zone) else null
            FoodPattern(food, days.size, draft, existing)
        }.sortedWith(compareByDescending<FoodPattern> { it.schedule != null }
            .thenByDescending { it.days }.thenBy { it.food.name })
}

// Three of the last four occurrences of each weekday, including the latest. Multiple servings
// or a backfill can count as a day in the overview but cannot establish a recurring portion.
private fun scheduleFor(food: Food, days: Map<String, List<FoodEntry>>, lastWeek: String, zone: ZoneId): PatternSchedule? {
    val samples = days.values.mapNotNull { it.singleOrNull() }.filter {
        it.unit == food.unit && it.amount != null && it.amount in MIN_AMOUNT..MAX_AMOUNT && hasTime(it, zone)
    }
    val byWeekday = samples.groupBy { weekdayOf(it.day) }
    val weekdays = EVERY_DAY.filter { day ->
        val occurrences = byWeekday[day].orEmpty()
        occurrences.size >= 3 && occurrences.any { it.day >= lastWeek }
    }
    if (weekdays.isEmpty()) return null
    val selected = weekdays.flatMap { byWeekday[it].orEmpty() }
    val amounts = selected.mapNotNull { it.amount }.sorted()
    val amount = amounts[amounts.size / 2]
    val minutes = selected.map { minuteOfDay(it.at, zone) }.sorted()
    val minute = minutes[minutes.size / 2]
    // Require joint support for the proposed time AND amount on each selected weekday.
    val matches = selected.filter {
        val portion = it.amount ?: return@filter false
        abs(portion - amount) <= amount * 0.1 && abs(minuteOfDay(it.at, zone) - minute) <= 60
    }
    val reliable = weekdays.filter { day ->
        val hits = matches.filter { weekdayOf(it.day) == day }
        hits.size >= 3 && hits.any { it.day >= lastWeek }
    }
    if (reliable.isEmpty()) return null
    return PatternSchedule(reliable, minute, amount, matches.count { weekdayOf(it.day) in reliable })
}
