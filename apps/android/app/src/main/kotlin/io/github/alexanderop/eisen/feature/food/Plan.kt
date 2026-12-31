package io.github.alexanderop.eisen.feature.food

import kotlinx.serialization.Serializable
import java.time.LocalDate

/*
 * The plan: the calorie goal and the weight goal's direction, as they were on each day. Days are held against the goal
 * of their own day, so changing the goal today never turns yesterday's XP or streak into something else. Pure.
 */

/**
 * From [day] on the calorie goal was [kcal] and the weight goal pointed [direction]. [burn]: what the lifter burnt when
 * it was set (null: not known yet, or the goal from before marks were kept).
 */
@Serializable
data class GoalMark(val day: String, val kcal: Int, val direction: GoalDirection, val burn: Int? = null)

/** The day of the mark that stands for the goal from before marks were kept: before any day a lifter logs. */
const val FIRST_GOAL_DAY = "0001-01-01"

/** Far more goal changes than a lifter makes: a hand-edited file cannot grow the state without end. */
const val MAX_GOAL_MARKS = 1_000

/** A day this many kcal past its goal, in the wrong direction, is off plan; less is rounding. */
const val PLAN_GRACE_KCAL = 50

/** [marks] in their limits: real days, a goal from 0 to [MAX_GOAL_KCAL], one mark a day (the last wins), in order. */
fun goalMarksWithin(marks: List<GoalMark>): List<GoalMark> = marks.mapNotNull { mark ->
    val day = runCatching { LocalDate.parse(mark.day) }.getOrNull()?.toString() ?: return@mapNotNull null
    mark.copy(day = day, kcal = mark.kcal.coerceIn(0, MAX_GOAL_KCAL), burn = mark.burn?.coerceIn(MIN_EXPENDITURE, MAX_EXPENDITURE))
}.associateBy { it.day }.values.sortedBy { it.day }.takeLast(MAX_GOAL_MARKS)

/**
 * [marks] after the goal became [kcal] and [direction] on [day], with [burn] known then. The first change also keeps the
 * goal [before] it (from [FIRST_GOAL_DAY]), so the days logged under it stay judged by it. Unchanged when nothing moved.
 */
fun withGoalMark(marks: List<GoalMark>, before: Pair<Int?, GoalDirection>, day: String, kcal: Int?, direction: GoalDirection, burn: Int?): List<GoalMark> {
    val (wasKcal, wasDirection) = before
    if (wasKcal == kcal && wasDirection == direction) return marks
    val seeded = if (marks.isEmpty()) listOf(GoalMark(FIRST_GOAL_DAY, wasKcal ?: 0, wasDirection)) else marks
    return goalMarksWithin(seeded.filter { it.day != day } + GoalMark(day, kcal ?: 0, direction, burn))
}

/** The goal of [day]: its mark's, else (no marks yet) the goal of now, [current]. A goal of 0 is none. */
fun goalOn(marks: List<GoalMark>, day: String, current: Pair<Int?, GoalDirection>): Pair<Int?, GoalDirection> {
    val mark = marks.lastOrNull { it.day <= day } ?: marks.firstOrNull() ?: return current
    return mark.kcal.takeIf { it > 0 } to mark.direction
}

/**
 * How far [kcal] eaten went past a goal of [goal] the wrong way: over it while losing, under it while gaining, more than
 * [STREAK_TOLERANCE] either way while maintaining. 0 or less is on the right side.
 */
fun excessOf(kcal: Int, goal: Int, direction: GoalDirection): Int = when (direction) {
    GoalDirection.LOSE -> kcal - goal
    GoalDirection.GAIN -> goal - kcal
    GoalDirection.MAINTAIN -> kotlin.math.abs(kcal - goal) - (goal * STREAK_TOLERANCE).toInt()
}

/** Whether [kcal] logged on a day with a goal of [goal] is off plan: more than [PLAN_GRACE_KCAL] the wrong way. */
fun offPlan(kcal: Int, goal: Int?, direction: GoalDirection): Boolean =
    goal != null && goal > 0 && kcal > 0 && excessOf(kcal, goal, direction) > PLAN_GRACE_KCAL

/** Whether a goal of [kcal] points the way of [direction], against a burn of [burn]: under it to lose, over it to gain. */
fun planAddsUp(kcal: Int, direction: GoalDirection, burn: Int): Boolean = when (direction) {
    GoalDirection.LOSE -> kcal < burn
    GoalDirection.GAIN -> kcal > burn
    GoalDirection.MAINTAIN -> kotlin.math.abs(kcal - burn) <= burn * STREAK_TOLERANCE
}

/** The kilograms a week that eating [kcal] a day against a burn of [burn] adds (negative: takes off). */
fun kgPerWeekAt(kcal: Int, burn: Int): Double = (kcal - burn) * 7 / KCAL_PER_KG

/** The pace that a goal of [kcal] against [burn] makes, in kilograms a week, to a hundredth. */
fun paceAt(kcal: Int, burn: Int): Double = kotlin.math.round(kotlin.math.abs(kgPerWeekAt(kcal, burn)) * 100) / 100

// More or less for one day

/** How many days after it even out what one day got more or less. */
const val EVEN_OUT_DAYS = 5

/** The most a lifter gives one day more, and less, than its goal. */
const val MAX_EXTRA_KCAL = 1_000
const val MIN_EXTRA_KCAL = -500

/** An extra is in steps of this, so each of the [EVEN_OUT_DAYS] carries a round number. */
const val EXTRA_STEP = 50

/** The lowest a day goes to even out others: a quarter under [base], never under [MIN_TARGET_KCAL] (or [base], when that is lower). */
fun lowestGoal(base: Int): Int = maxOf(roundToStep(base * 0.75, 10), minOf(base, MIN_TARGET_KCAL)).coerceAtMost(base)

/** The least a day with a goal of [base] can be given: the goal it leaves is still a day's food. */
fun leastExtra(base: Int): Int = ((lowestGoal(base) - base) / EXTRA_STEP * EXTRA_STEP).coerceIn(MIN_EXTRA_KCAL, 0)

/** What each day carries for the ones before it, by day: a fifth of every one of [extras], the other way, on the days after it. */
fun eveningOut(extras: Map<String, Int>): Map<String, Int> = buildMap {
    for ((day, kcal) in extras) for (after in 1..EVEN_OUT_DAYS) {
        val date = plusDays(day, after.toLong())
        put(date, (get(date) ?: 0) - kcal / EVEN_OUT_DAYS)
    }
}

/** The goal of a day of [base] that got [extra] and carries [evening] for the days before it, in its limits. */
fun goalWith(base: Int, extra: Int, evening: Int): Int =
    if (extra == 0 && evening == 0) base else (base + extra + evening).coerceIn(lowestGoal(base), maxOf(base, MAX_GOAL_KCAL) + MAX_EXTRA_KCAL)

/** [extras] of a file in their limits: real days, whole steps, and no day that got nothing. */
fun extrasWithin(extras: Map<String, Int>): Map<String, Int> = extras
    .filterKeys { day -> runCatching { LocalDate.parse(day).toString() == day }.getOrDefault(false) }
    .mapValues { (_, kcal) -> kcal.coerceIn(MIN_EXTRA_KCAL, MAX_EXTRA_KCAL) / EXTRA_STEP * EXTRA_STEP }
    .filterValues { it != 0 }
