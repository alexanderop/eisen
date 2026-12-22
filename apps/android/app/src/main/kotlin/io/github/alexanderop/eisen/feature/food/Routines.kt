package io.github.alexanderop.eisen.feature.food

import kotlinx.serialization.Serializable
import java.time.ZoneId
import kotlin.math.pow

/** Only explicit choices are saved. The evidence and the suggested portions are derived from the diary. */
@Serializable
data class MealPreference(
    val ids: List<String>,
    val hidden: Boolean = false,
    val preferred: Boolean = false,
    val amounts: Map<String, Double> = emptyMap(),
)

fun mealPreferencesWithin(values: List<MealPreference>): List<MealPreference> =
    values.filter { it.ids.size in 1..MAX_MEAL_ITEMS && it.ids.all(String::isNotBlank) }
        .map { p ->
            p.copy(
                ids = p.ids.distinct().sorted(),
                amounts = p.amounts.filter { (id, amount) -> id in p.ids && amount.isFinite() && amount in MIN_AMOUNT..MAX_AMOUNT },
            )
        }.distinctBy { it.ids }.take(100)

data class UsualMeal(
    val meal: Meal,
    val preference: MealPreference,
    val days: Int,
    val minute: Int,
    val afterTraining: Boolean,
    val weekdayPattern: Boolean,
    val weekend: Boolean,
    /** How many times in a row it was offered and something else was eaten. */
    val skips: Int = 0,
    /** The portions logged the last two times, when they agree with each other and not with the ones offered. */
    val changed: Map<String, Double> = emptyMap(),
)

internal const val NEAR_MINUTES = 90
private const val MIN_DAYS = 3
private const val DAY_MS = 86_400_000L

private data class Occasion(
    val entries: List<FoodEntry>,
    val minute: Int,
    val distance: Int,
    val day: String,
    val score: Double,
    val training: Boolean,
    val samePartOfWeek: Boolean,
) {
    val ids = entries.mapNotNull { it.foodId }.sorted()
}

// One different side dish is still the same routine. Never combine portions into a meal the user never ate.
private fun similar(a: List<String>, b: List<String>): Boolean {
    if (a == b) return true
    val size = maxOf(a.size, b.size)
    return size >= 3 && a.count { it in b } >= size - 1
}

internal fun afterSession(at: Long, ends: List<Long>): Boolean =
    ends.any { it <= at && it >= at - NEAR_MINUTES * 60_000L }

/** How much a day [age] days ago says about [today]: the same part of the week, the same weekday and a recent day say more. */
internal fun dayWeight(weekday: Int, today: Int, age: Double): Double =
    (if ((weekday >= 6) == (today >= 6)) 1.0 else 0.22) * (if (weekday == today) 1.4 else 1.0) / (1 + age / 10)

/**
 * Find recurring meals near this local time, or close to a completed workout even when its time varies.
 * A day is one vote. A weekend, a recent occurrence and the same workout context are stronger evidence.
 * A meal that was offered and passed over for another one steps back until it is eaten again ([skippedOffers]).
 * An occasional change of side dish can support a pattern, but only an observed combination is offered.
 */
fun usualMeals(
    log: List<FoodEntry>,
    now: Long,
    zone: ZoneId,
    find: (String) -> Food?,
    trainingEnds: List<Long> = emptyList(),
    preferences: List<MealPreference> = emptyList(),
    meals: List<Meal> = emptyList(),
    planned: List<Daily> = emptyList(),
    goal: FoodGoal = FoodGoal(),
    offers: List<MealOffer> = emptyList(),
): List<UsualMeal> {
    val today = localDay(now, zone)
    val start = plusDays(today, -USUAL_DAYS.toLong())
    val minute = minuteOfDay(now, zone)
    val weekday = weekdayOf(today) ?: return emptyList()
    val weekend = weekday >= 6
    val trained = afterSession(now, trainingEnds)
    val todayEntries = entriesOf(log, today)
    val totals = totalsOf(todayEntries)
    val recent = todayEntries.filter { it.at in (now - NEAR_MINUTES * 60_000L)..now }
    val occupied = recent.mapNotNull { it.foodId }.toSet() +
        planned.filter { minutesApart(minute, it.minute) <= NEAR_MINUTES }.flatMap { d -> d.items.mapNotNull { it.foodId } }
    val history = log.filter { it.day >= start && it.day < today && it.at < now && hasTime(it, zone) }
    val skipped = skippedOffers(offers.filter { it.day >= start }, log.filter { it.day >= start }, now, zone)
        .filter { trained || minutesApart(minuteOfDay(it.at, zone), minute) <= 2 * NEAR_MINUTES }
    val occasions = buildList {
        for ((day, entries) in history.groupBy { it.day }) {
            val dow = weekdayOf(day) ?: continue
            val same = (dow >= 6) == weekend
            for (group in timeline(entries, zone)) {
                val at = group.entries.first().at
                val time = group.minute ?: continue
                val distance = minutesApart(time, minute)
                val training = trained && afterSession(at, trainingEnds)
                if (distance > NEAR_MINUTES && !training) continue
                if (group.entries.size > MAX_MEAL_ITEMS || group.entries.any { it.foodId == null || it.amount == null || it.daily != null }) continue
                if (group.entries.distinctBy { it.foodId }.size != group.entries.size) continue
                val age = (now - at).toDouble() / DAY_MS
                val proximity = 1.0 - distance.coerceAtMost(NEAR_MINUTES).toDouble() / NEAR_MINUTES
                val score = (1 + proximity + (if (training) 2.0 else 0.0)) *
                    dayWeight(dow, weekday, age)
                add(Occasion(group.entries, time, distance, day, score, training, same))
            }
        }
    }
    val combinations = occasions.groupBy { it.ids }
    // A logged lunch should not immediately give way to a second, alternative lunch.
    val justEaten = recent.mapNotNull { it.foodId }.toSet()
    if (combinations.any { (ids, events) -> justEaten.containsAll(ids) && events.distinctBy { it.day }.size >= MIN_DAYS }) return emptyList()
    val choices = combinations.mapNotNull { (ids, exact) ->
        if (ids.any { it in occupied } || ids.all { id -> todayEntries.any { it.foodId == id } }) return@mapNotNull null
        val preference = preferences.firstOrNull { it.ids == ids } ?: MealPreference(ids)
        if (preference.hidden || preferences.any { it.hidden && similar(it.ids, ids) }) return@mapNotNull null
        val family = occasions.filter { similar(it.ids, ids) }
            .sortedByDescending { it.score }.distinctBy { it.day }
        val training = trained && family.count { it.training } >= MIN_DAYS
        val evidence = family.filter { if (training) it.training else it.distance <= NEAR_MINUTES }
        if (evidence.size < MIN_DAYS) return@mapNotNull null
        val matching = evidence.filter { it.samePartOfWeek }
        val specific = !training && matching.size >= MIN_DAYS
        val sample = if (specific) matching else evidence
        val repeats = exact.filter { event -> sample.any { it.day == event.day } && (if (training) event.training else event.distance <= NEAR_MINUTES) }
            .sortedByDescending { it.entries.first().at }.distinctBy { it.day }
        val representative = repeats.firstOrNull() ?: return@mapNotNull null
        val items = representative.entries.map { entry ->
            val id = entry.foodId ?: return@mapNotNull null
            val food = find(id)?.takeIf { it.unit == entry.unit } ?: return@mapNotNull null
            val amounts = repeats.take(5).mapNotNull { event -> event.entries.firstOrNull { it.foodId == id && it.unit == food.unit }?.amount }
            val amount = preference.amounts[id] ?: if (amounts.size < 3) (amounts.firstOrNull() ?: return@mapNotNull null) else amounts.sorted()[amounts.size / 2]
            mealItemOf(entryOf(food, amount, "", 0, ""))
        }
        val lastTwo = repeats.take(2)
        val changed = items.mapNotNull { item ->
            val id = item.foodId ?: return@mapNotNull null
            val amounts = lastTwo.map { event -> event.entries.firstOrNull { it.foodId == id && it.unit == item.unit }?.amount }
            val latest = amounts.firstOrNull() ?: return@mapNotNull null
            if (amounts.size == 2 && amounts[1] == latest && latest != item.amount) id to latest else null
        }.toMap()
        val saved = matchingMeal(items, meals)
        val extra = if (items.size > 3) " + ${items.size - 3} more" else ""
        val name = saved?.name ?: (items.take(3).joinToString(" + ") { it.name.substringBefore(',') } + extra)
        val meal = Meal("", name, items, saved?.picture)
        val nutrition = mealTotals(meal)
        val fits = goal.kcal?.let { totals.kcal + nutrition.kcal <= it } == true
        val protein = goal.protein?.let { (it - totals.protein).coerceAtLeast(0.0) } ?: 0.0
        // Eating it again, offered or not, alone or with more beside it, starts the count over.
        val lastEaten = occasions.filter { similar(it.ids, ids) || it.ids.containsAll(ids) }.maxOf { it.day }
        val skips = skipped.filter { it.day > lastEaten && similar(it.ids, ids) }.distinctBy { it.day }.size
        val score = (sample.sumOf { it.score } + repeats.sumOf { it.score } +
            (if (fits) 0.3 else 0.0) + minOf(protein, nutrition.protein) / 100) * SKIP_FACTOR.pow(skips)
        // Sort relative to now so 23:55 and 00:05 are neighbours.
        val time = sample.sortedBy { (it.minute - minute + 1440 + 720) % 1440 }[sample.size / 2].minute
        UsualMeal(meal, preference, sample.size, time, training, specific, weekend, skips, changed) to score
    }.sortedWith(compareByDescending<Pair<UsualMeal, Double>> { it.first.preference.preferred }.thenByDescending { it.second })
    val result = mutableListOf<UsualMeal>()
    for ((choice, _) in choices) {
        if (result.none { similar(it.preference.ids, choice.preference.ids) }) result += choice
        if (result.size == 3) break
    }
    return result
}
