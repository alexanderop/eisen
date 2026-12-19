package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.counted
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * One bar under the mix dial: a week of the 28 training days, or one day of the 7 diary days. [values] follow
 * [CardMix.slices]. A bar without a single entry is a gap: no diary is not the same as a day without protein.
 */
data class MixBucket(val start: LocalDate, val end: LocalDate, val values: List<Double>, val logged: Boolean) {
    /** All slices, or only [slice] when one is selected. */
    fun total(slice: Int? = null): Double = if (slice == null) values.sum() else values.getOrElse(slice) { 0.0 }
}

private fun key(label: String) = label.trim().lowercase()

/** Whether the last slice gathers everything past the third largest. A sport named "Other" alone is not that. */
val CardMix.grouped: Boolean get() = parts.size > slices.size

/** The names gathered in "Other", largest first. */
val CardMix.others: List<Slice> get() = if (grouped) parts.drop(slices.lastIndex) else emptyList()

/** Each slice's share of the whole, for the dial. */
fun CardMix.shares(): List<Double> = if (total <= 0) slices.map { 0.0 } else slices.map { it.value / total }

/** Weeks for a 28-day mix, days for a 7-day one, oldest first. The last bucket ends on the newest day. */
fun CardMix.buckets(): List<MixBucket> {
    val index = parts.mapIndexed { i, part -> key(part.label) to minOf(i, slices.lastIndex) }.toMap()
    val width = if (daily.size > 7) 7 else 1
    return daily.chunked(width).map { days ->
        val values = DoubleArray(slices.size)
        for ((_, entries) in days) for (entry in entries) {
            if (entry.value > 0) index[key(entry.label)]?.let { values[it] += entry.value }
        }
        MixBucket(days.first().first, days.last().first, values.toList(), days.any { (_, entries) -> entries.isNotEmpty() })
    }
}

/**
 * The slice under a tap on the dial, [degrees] clockwise from twelve o'clock. Null outside every slice, which only
 * happens when nothing was logged.
 */
fun sliceAt(shares: List<Double>, degrees: Double): Int? {
    val turn = ((degrees % 360) + 360) % 360 / 360
    var end = 0.0
    shares.forEachIndexed { index, share ->
        end += share
        if (share > 0 && turn < end) return index
    }
    return shares.indexOfLast { it > 0 }.takeIf { it >= 0 }
}

/** Minutes as the dial says them ("1 h 30 min"), anything else in the card's unit. */
fun mixAmount(card: ProgressCard, value: Double): String {
    if (card.unit != "min") return card.reading(value)
    if (value > 0 && value < 1) return "<1 min"
    val minutes = value.roundToInt()
    return when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}

private val monthDay = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
private val weekday = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)

/** "Nov 22 – Dec 19": the days the mix covers. Null before the days are known. */
fun CardMix.range(): String? {
    val first = daily.firstOrNull()?.first ?: return null
    return "${first.format(monthDay)} – ${daily.last().first.format(monthDay)}"
}

/** Under a bar: the first day of a seven-day interval, or the weekday of a day. */
fun MixBucket.label(): String = if (start == end) start.format(weekday) else start.format(monthDay)

/** What the dial is about, the words of its hub and of the bars' title. */
data class MixWords(val whole: String, val all: String, val count: String, val per: String)

fun mixWords(card: ProgressCard, mix: CardMix): MixWords = if (card.group == CardGroup.FOOD)
    MixWords("Protein", "All foods", counted(mix.parts.size, "food"), "day")
else MixWords("Training time", "All sports", counted(mix.parts.size, "sport"), "week")
