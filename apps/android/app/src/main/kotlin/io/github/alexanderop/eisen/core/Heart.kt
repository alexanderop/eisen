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

fun zone(bpm: Int, maximum: Int): Int = (bpm * 10 / maximum.coerceAtLeast(1) - 4).coerceIn(1, 5)

/** One observation per elapsed second. Store a single integer per point in the workout backup.
 * Last three digits hold BPM plus 500 during a rest interval. Missing seconds are never filled. */
@Serializable
data class HeartTrace(val maximum: Int? = null, val points: List<Int> = emptyList()) {
    fun append(second: Long, bpm: Int, rest: Boolean): HeartTrace {
        if (second !in 0L..2_000_000L || second <= (points.lastOrNull()?.second ?: -1) || bpm !in 1..300) return this
        return copy(points = points + (second.toInt() * 1000 + bpm + if (rest) 500 else 0))
    }

    fun valid() = maximum?.let { it in 100..250 } != false &&
        points.all { it >= 0 && it.bpm in 1..300 } &&
        (1 until points.size).all { points[it - 1].second < points[it].second }

    val average get() = (points.sumOf { it.bpm.toLong() }.toDouble() / points.size).roundToInt()
    val peak get() = points.maxOf { it.bpm }
    fun zoneSeconds() = maximum?.let { max -> points.groupingBy { zone(it.bpm, max) }.eachCount() }.orEmpty()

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
