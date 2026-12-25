package io.github.alexanderop.eisen.feature.food

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Entries eaten together: at [minute] of the day (the first of them), or with no time ([minute] null: filled in later for
 * an earlier day, see [hasTime]), and what they add up to.
 */
data class TimeGroup(val minute: Int?, val entries: List<FoodEntry>, val totals: Totals)

/** [entryIds] assigns a UUID or daily key, then the same key with .2, .3, etc.
 * The key survives edits and even deletion of the first ingredient. */
private fun FoodEntry.logKey(): String {
    val index = id.substringAfterLast('.', "").toIntOrNull()
    return if (index != null && index >= 2) id.substringBeforeLast('.') else id
}

/** One day's diary. Times order rows but never decide membership, even for backfilled foods. */
fun timeline(entries: List<FoodEntry>, zone: ZoneId, groupFoods: Boolean = true): List<TimeGroup> {
    val ordered = entries.sortedWith(compareBy<FoodEntry> { entryMinute(it, zone) ?: Int.MAX_VALUE }.thenBy { it.at })
    return ordered.groupBy { entry ->
        val choice = entry.diary
        when {
            choice?.separate == true -> "single:${entry.id}"
            choice?.combinedId != null -> "combined:${choice.combinedId}"
            groupFoods -> "log:${entry.logKey()}"
            else -> "single:${entry.id}"
        }
    }.values.map { TimeGroup(entryMinute(it.first(), zone), it, totalsOf(it)) }
}

/** A minute of the day as "07:30". */
fun clockText(minute: Int): String = "%02d:%02d".format(minute.coerceIn(0, 24 * 60 - 1) / 60, minute.coerceIn(0, 24 * 60 - 1) % 60)

/** The moment of [minute] on [day] in [zone]; null for a day that is not a date. */
fun atOfDay(day: String, minute: Int, zone: ZoneId): Long? {
    val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: return null
    val clamped = minute.coerceIn(0, 24 * 60 - 1)
    return date.atTime(LocalTime.of(clamped / 60, clamped % 60)).atZone(zone).toInstant().toEpochMilli()
}

/** The minute of the day [entry] was eaten at, or null when it has no time of its own. */
fun entryMinute(entry: FoodEntry, zone: ZoneId): Int? = if (hasTime(entry, zone)) minuteOfDay(entry.at, zone) else null
