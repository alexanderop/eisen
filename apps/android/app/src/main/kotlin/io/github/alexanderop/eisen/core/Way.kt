package io.github.alexanderop.eisen.core

import kotlin.math.abs

/**
 * How far a number is on the way to a target that has a day: from [start] over [now] to [target]. [fraction]: the share
 * of the way done, 0 to 1 (a number that went the other way is 0). [left]: target minus now, with its sign. [daysLeft]:
 * to the target's day, negative once it passed. [line]: where a straight line from the start to the target is today.
 * [perWeek]: the change a week that reaches the target on its day, with its sign; null once it is reached or its day has
 * come. A body weight on its trend and a lift on its best are both such a way.
 */
data class Way(
    val start: Double,
    val now: Double,
    val target: Double,
    val fraction: Double,
    val left: Double,
    val daysLeft: Long,
    val line: Double,
    val perWeek: Double?,
    val reached: Boolean,
)

/**
 * The way from [start] to [target] with the number at [now], [daysGone] of [daysAll] days after it was set out on.
 * Within [near] of the target it is reached, from the side it was set out from. A target that is the start itself has
 * no side: it is reached while the number stays within [hold] of it.
 */
fun wayTo(start: Double, now: Double, target: Double, daysAll: Long, daysGone: Long, near: Double, hold: Double = near): Way {
    val way = target - start
    val reached = when {
        way >= near -> now >= target - near
        way <= -near -> now <= target + near
        else -> abs(now - target) <= hold
    }
    val fraction = when {
        reached -> 1.0
        abs(way) < near -> 0.0
        else -> ((now - start) / way).let { if (it.isFinite()) it.coerceIn(0.0, 1.0) else 0.0 }
    }
    val daysLeft = daysAll - daysGone
    val line = if (daysAll <= 0) target else start + way * daysGone.coerceIn(0, daysAll) / daysAll
    val perWeek = if (reached || daysLeft <= 0) null else (target - now) / daysLeft * 7
    return Way(start, now, target, fraction, target - now, daysLeft, line, perWeek, reached)
}
