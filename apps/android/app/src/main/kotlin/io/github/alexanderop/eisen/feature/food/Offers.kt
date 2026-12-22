package io.github.alexanderop.eisen.feature.food

import kotlinx.serialization.Serializable
import java.time.ZoneId

/**
 * A usual meal that was on screen: [ids] on [day], first seen at [at] in place [rank], with [kcal]. [until] is when its
 * time had passed. Only the showing is saved. Whether it was eaten is read from the diary, so Undo, a changed entry and
 * a meal logged by hand are right without anyone keeping them in step.
 */
@Serializable
data class MealOffer(val day: String, val ids: List<String>, val at: Long, val until: Long, val rank: Int = 0, val kcal: Int = 0)

/** What each skip in a row leaves of a meal's score. */
internal const val SKIP_FACTOR = 0.8

/** Three meals at a time, a few times a day, for the four weeks that count. */
private const val MAX_OFFERS = 300
private const val MINUTE_MS = 60_000L

fun mealOffersWithin(values: List<MealOffer>): List<MealOffer> =
    values.filter { it.ids.size in 1..MAX_MEAL_ITEMS && it.ids.all(String::isNotBlank) && weekdayOf(it.day) != null && it.until >= it.at }
        .map { it.copy(ids = it.ids.distinct().sorted(), rank = it.rank.coerceAtLeast(0), kcal = it.kcal.coerceAtLeast(0)) }
        .distinctBy { it.day to it.ids }.takeLast(MAX_OFFERS)

/** [offers] with [usual] shown at [now] in place [rank]. Once a day per meal; what is older than the diary's four weeks goes. */
fun offered(offers: List<MealOffer>, usual: UsualMeal, rank: Int, now: Long, zone: ZoneId): List<MealOffer> {
    val day = localDay(now, zone)
    val ids = usual.preference.ids
    if (offers.any { it.day == day && it.ids == ids }) return offers
    // The meal's usual time may still be ahead: lunch seen at 11:00 is not skipped before lunch.
    val ahead = if (usual.afterTraining) 0 else (usual.minute - minuteOfDay(now, zone) + 1440 + 720) % 1440 - 720
    val until = now + (ahead.coerceAtLeast(0) + NEAR_MINUTES) * MINUTE_MS
    val start = plusDays(day, -USUAL_DAYS.toLong())
    return mealOffersWithin(offers.filter { it.day >= start } + MealOffer(day, ids, now, until, rank, mealTotals(usual.meal).kcal))
}

/**
 * The [offers] whose time passed while something else was eaten. Not opening the app, a coffee or a small snack says
 * nothing, and neither does a meal listed below the one that was eaten: that one was simply found first.
 */
fun skippedOffers(offers: List<MealOffer>, log: List<FoodEntry>, now: Long, zone: ZoneId): List<MealOffer> {
    val eaten = offers.associateWith { offer -> log.filter { it.at in offer.at..offer.until && hasTime(it, zone) } }
    fun found(offer: MealOffer) = eaten.getValue(offer).mapNotNull { it.foodId }.containsAll(offer.ids)
    return offers.filter { offer ->
        val entries = eaten.getValue(offer)
        val had = entries.mapNotNull { it.foodId }.toSet()
        // What a schedule logged by itself was no choice against the suggestion.
        val other = entries.filter { it.daily == null && it.foodId !in offer.ids }
        now > offer.until && offer.ids.count { it in had } * 2 < offer.ids.size &&
            other.isNotEmpty() && other.sumOf { it.kcal } * 2 >= offer.kcal &&
            offers.none { it.day == offer.day && it.rank < offer.rank && it.at <= offer.until && offer.at <= it.until && found(it) }
    }
}
