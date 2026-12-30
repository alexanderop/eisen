package io.github.alexanderop.eisen.core

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** Heart Rate Measurement (2A37). Bits 1 and 2 distinguish lost contact from unsupported detection. */
fun heartBpm(bytes: ByteArray): Int? {
    val flags = bytes.firstOrNull()?.toInt() ?: return null
    if (flags and 6 == 4) return null
    val low = bytes.getOrNull(1)?.toInt()?.and(255) ?: return null
    val high = if (flags and 1 == 0) 0 else bytes.getOrNull(2)?.toInt()?.and(255) ?: return null
    return (low + high * 256).takeIf { it in 1..300 }
}

/** Where zones 2, 3, 4 and 5 begin, in bpm. */
fun suggestedZones(maximum: Int): List<Int> = listOf(6, 7, 8, 9).map { (maximum * it + 9) / 10 }

/** Four starts of the lifter's own, in order and under [maximum]. Null for anything else than four. */
fun zonesWithin(starts: List<Int>?, maximum: Int): List<Int>? {
    if (starts?.size != 4) return null
    var last = 40
    return starts.mapIndexed { index, start -> start.coerceIn(last + 1, maximum - 3 + index).also { last = it } }
}

fun zone(bpm: Int, starts: List<Int>): Int = 1 + starts.count { bpm >= it }

/** The beats of [zone], 2 to 5. The last one ends at [maximum]. */
fun zoneRange(zone: Int, starts: List<Int>, maximum: Int): IntRange = starts[zone - 2]..(starts.getOrNull(zone - 1)?.minus(1) ?: maximum)

/** A first guess at the maximum heart rate from the age: 208 - 0.7 × age. */
fun suggestedMaximum(age: Int): Int = (208 - 0.7 * age).roundToInt()

/** One observation per elapsed second. Store a single integer per point in the workout backup.
 * Last three digits hold BPM plus 500 during a rest interval. Missing seconds are never filled. */
@Serializable
data class HeartTrace(val maximum: Int? = null, val points: List<Int> = emptyList(), val zones: List<Int>? = null) {
    fun append(second: Long, bpm: Int, rest: Boolean): HeartTrace {
        if (second !in 0L..2_000_000L || second <= (points.lastOrNull()?.second ?: -1) || bpm !in 1..300) return this
        return copy(points = points + (second.toInt() * 1000 + bpm + if (rest) 500 else 0))
    }

    fun valid() = maximum?.let { it in 100..250 } != false &&
        (zones == null || maximum != null && zonesWithin(zones, maximum) == zones) &&
        points.all { it >= 0 && it.bpm in 1..300 } &&
        (1 until points.size).all { points[it - 1].second < points[it].second }

    val average get() = (points.sumOf { it.bpm.toLong() }.toDouble() / points.size).roundToInt()
    val peak get() = points.maxOf { it.bpm }
    /** [zones] are the lifter's own when recording began. Without them they follow from [maximum]. */
    fun zoneSeconds() = (zones ?: maximum?.let(::suggestedZones))?.let { starts -> points.groupingBy { zone(it.bpm, starts) }.eachCount() }.orEmpty()

    /** Compare the end of work with one minute into uninterrupted rest, never across missing data. */
    fun recovery(): Int? {
        for (i in points.lastIndex downTo 60) {
            val end = points[i]
            val start = points[i - 60]
            if (end.resting && !start.resting && end.second - start.second == 60 &&
                (i - 59..i).all { points[it].resting }) return start.bpm - end.bpm
        }
        return null
    }
}

val Int.second get() = this / 1000
val Int.bpm get() = this % 500
val Int.resting get() = this % 1000 >= 500
