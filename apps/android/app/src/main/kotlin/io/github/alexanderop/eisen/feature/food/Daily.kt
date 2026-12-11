package io.github.alexanderop.eisen.feature.food

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.ZoneId

/*
 * Dailies: what the lifter eats every day (50 g of whey at 07:30, the milk in the coffee), logged by itself. Pure: the
 * clock and the time zone come in. A daily keeps the numbers of each item, like a meal: editing or deleting it changes no
 * entry. Each daily logs at most once a day; a day it was logged, skipped or switched off on stays that way.
 */

/**
 * A food or a meal logged every day at [minute] (of the day, 450 is 07:30), on the [days] of the week it has (1 is
 * Monday, 7 Sunday). [auto]: it logs itself once its time has come; otherwise it waits on the day as planned until the
 * lifter ticks it. [from]: the first day it counts for, so a new daily fills in nothing before it was made. [on]: off,
 * it logs nothing and is not planned.
 */
@Serializable
data class Daily(
    val id: String,
    val name: String,
    val items: List<MealItem>,
    val minute: Int = 0,
    val days: List<Int> = EVERY_DAY,
    val auto: Boolean = true,
    val from: String = "",
    val on: Boolean = true,
)

/** Monday to Sunday, as `java.time` counts them. */
val EVERY_DAY: List<Int> = (1..7).toList()

/** The most dailies the lifter keeps. */
const val MAX_DAILIES = 20

/**
 * How many days back, today included, a daily that logs itself fills in when the app was not opened: a week away from the
 * phone still counts what was eaten every day, a month does not.
 */
const val DAILY_CATCH_UP_DAYS = 7

private const val DAY_MINUTES = 24 * 60

/** [daily] in its limits: a name, at most [MAX_MEAL_ITEMS] items each in the limits of an entry, a time, a day of the week. Null without items. */
fun dailyWithin(daily: Daily): Daily? {
    val items = daily.items.take(MAX_MEAL_ITEMS).map(::itemWithin)
    if (items.isEmpty() || daily.id.isBlank()) return null
    val days = daily.days.filter { it in 1..7 }.distinct().sorted()
    return daily.copy(
        name = daily.name.trim().take(MAX_MEAL_NAME).ifEmpty { items.first().name },
        items = items,
        minute = daily.minute.coerceIn(0, DAY_MINUTES - 1),
        days = days.ifEmpty { EVERY_DAY },
        from = if (date(daily.from) == null) "" else daily.from,
    )
}

/** What a daily adds to each day it counts for. */
fun dailyTotals(daily: Daily): Totals = totalsOf(daily.items.map { entryOfItem(it, "", 0, "") })

/** The day of the week of [day], 1 for Monday; null for a day that is not a date. */
fun weekdayOf(day: String): Int? = date(day)?.dayOfWeek?.value

/** True when [daily] counts for [day]: it is on, [day] is not before its first day, and it is one of its days of the week. */
fun countsOn(daily: Daily, day: String): Boolean =
    daily.on && (daily.from.isEmpty() || daily.from <= day) && weekdayOf(day) in daily.days

/**
 * True when [daily] is done on [day]: [done] says so (it was logged, ticked or skipped there or later), or an entry of the
 * [log] on that day came from it (a copied day, an Undo).
 */
fun doneOn(daily: Daily, done: Map<String, String>, log: List<FoodEntry>, day: String): Boolean =
    done[daily.id]?.let { it >= day } == true || log.any { it.daily == daily.id && it.day == day }

/** The id of the first entry [daily] logs on [day]: one per daily and day, so the log can never hold it twice. */
fun dailyEntryId(daily: Daily, day: String): String = "daily:${daily.id}:$day"

/** The entries [daily] logs on [day] at [at]: one per item, in its order, each marked as the daily's. */
fun entriesOfDaily(daily: Daily, day: String, at: Long): List<FoodEntry> =
    daily.items.zip(entryIds(dailyEntryId(daily, day), daily.items.size)) { item, id -> entryOfItem(item, id, at, day).copy(daily = daily.id) }

/**
 * The first day a daily made or switched on at [now] counts for: today while its [minute] is still to come, else
 * tomorrow, so nothing is logged for a time already gone by.
 */
fun firstDay(minute: Int, now: Long, zone: ZoneId): String {
    val today = localDay(now, zone)
    return if (minuteOfDay(now, zone) < minute) today else dayAfter(today)
}

/**
 * What the dailies that log themselves log as of [now]: for each, every day it counts for and is not done on, from its
 * first day or [DAILY_CATCH_UP_DAYS] back (today included) to today, today only once its time has come. Each entry is
 * dated at the daily's time on its day, whenever the app saw it. And [done] after them: a daily is done up to the last
 * day looked at, so a day passed by (a day of the week it skips, a day before it was switched on) is never looked at
 * again. A daily that asks first logs nothing here.
 */
fun dueDailies(dailies: List<Daily>, done: Map<String, String>, log: List<FoodEntry>, now: Long, zone: ZoneId): Pair<List<FoodEntry>, Map<String, String>> {
    val today = localDay(now, zone)
    val minute = minuteOfDay(now, zone)
    val oldest = plusDays(today, -(DAILY_CATCH_UP_DAYS - 1L))
    val entries = mutableListOf<FoodEntry>()
    val next = done.toMutableMap()
    for (daily in dailies) {
        if (!daily.auto || !daily.on) continue
        val last = if (minute >= daily.minute) today else dayBefore(today)
        var day = listOfNotNull(oldest, daily.from.ifEmpty { null }, done[daily.id]?.let(::dayAfter)).max()
        while (day <= last) {
            if (countsOn(daily, day) && !doneOn(daily, done, log, day)) {
                entries += entriesOfDaily(daily, day, atOfDay(day, daily.minute, zone) ?: now)
            }
            day = dayAfter(day).takeIf { it > day } ?: break
        }
        if (done[daily.id].let { it == null || it < last }) next[daily.id] = last
    }
    return entries to next
}

/**
 * The dailies still to come on [today], in the order of their time: they count for today and are not done. One that logs
 * itself is planned until its time, one that asks first until the lifter ticks or skips it.
 */
fun plannedDailies(dailies: List<Daily>, done: Map<String, String>, log: List<FoodEntry>, today: String): List<Daily> =
    dailies.filter { countsOn(it, today) && !doneOn(it, done, log, today) }.sortedBy { it.minute }

/** The days of the week of a daily as the lifter reads them: "Every day", "Weekdays", "Weekends" or "Mon, Wed, Fri". */
fun daysText(days: List<Int>): String = when (days.sorted()) {
    EVERY_DAY -> "Every day"
    (1..5).toList() -> "Weekdays"
    listOf(6, 7) -> "Weekends"
    else -> days.sorted().joinToString(", ") { DAY_NAMES.getOrElse(it - 1) { "" } }
}

/** "Mon" to "Sun". */
val DAY_NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

private fun date(day: String): LocalDate? = runCatching { LocalDate.parse(day) }.getOrNull()
