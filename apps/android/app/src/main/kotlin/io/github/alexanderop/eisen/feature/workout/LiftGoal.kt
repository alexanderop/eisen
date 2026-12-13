package io.github.alexanderop.eisen.feature.workout

import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.Exercise
import io.github.alexanderop.eisen.core.MAX_WEIGHT
import io.github.alexanderop.eisen.core.Way
import io.github.alexanderop.eisen.core.wayTo
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/*
 * A strength goal: a weight to lift in an exercise by a day ("Bench Press 110 kg by March 16"). Progress is how far the
 * best completed lift came from where it stood when the goal was chosen. Only a workout with every rep done counts, as
 * for a record (see [recordValue]): the working weight alone is a plan, not a lift. Pure: the day comes in as a value.
 * Weights are kept in kilograms, like records, so a change of the unit leaves a goal where it is.
 */

/**
 * Lift [kg] by [day] (`2027-03-16`), chosen on [since] with the best completed lift at [from] kilograms (the working
 * weight when nothing was completed yet).
 */
@Serializable
data class LiftGoal(val kg: Double, val day: String, val since: String, val from: Double)

/** The furthest day a lift goal can have, counted from the day it was chosen: ten years. */
const val MAX_LIFT_GOAL_DAYS = 3_660L

/** What the goal sheet's day starts at: twelve weeks from today. */
const val START_LIFT_GOAL_DAYS = 84L

/** More goals than exercises anyone trains: a hand-edited file cannot grow the state without end. */
const val MAX_LIFT_GOALS = 200

/** A best this close to the goal, in kilograms, has reached it: the noise a change of unit leaves. */
const val LIFT_REACHED_KG = 0.05

private fun date(day: String): LocalDate? = runCatching { LocalDate.parse(day) }.getOrNull()

private fun kilograms(value: Double): Double =
    BigDecimal.valueOf(if (value.isFinite()) value.coerceIn(0.0, MAX_WEIGHT) else 0.0).setScale(3, RoundingMode.HALF_UP).toDouble()

/** Only a lift with a weight on it has a weight to reach: not a bodyweight exercise, not a hold. */
fun canHaveLiftGoal(exercise: Exercise): Boolean = exercise.equipment != Equipment.BODYWEIGHT && !exercise.timed

/**
 * [goal] in its limits: a weight above none and up to [MAX_WEIGHT], by a day after the day it was chosen and at most
 * [MAX_LIFT_GOAL_DAYS] later. Null when one of its days is not a date, the day is not after [LiftGoal.since], or the
 * weight is none (a hand-edited file).
 */
fun liftGoalWithin(goal: LiftGoal): LiftGoal? {
    val since = date(goal.since) ?: return null
    val day = date(goal.day) ?: return null
    if (!day.isAfter(since)) return null
    val kg = kilograms(goal.kg)
    if (kg <= 0.0) return null
    val last = since.plusDays(MAX_LIFT_GOAL_DAYS)
    return LiftGoal(kg, (if (day.isAfter(last)) last else day).toString(), since.toString(), kilograms(goal.from))
}

/** The goals of a file in their limits, by exercise id: at most [MAX_LIFT_GOALS], none without an id. */
fun liftGoalsWithin(goals: Map<String, LiftGoal>): Map<String, LiftGoal> =
    goals.entries.filter { it.key.isNotBlank() }.mapNotNull { (id, goal) -> liftGoalWithin(goal)?.let { id to it } }.take(MAX_LIFT_GOALS).toMap()

/** The heaviest weight of the exercise [id] with every rep done, in kilograms; null when no workout completed it. */
fun bestKg(history: List<Workout>, id: String): Double? = recordOf(history, id)?.let { recordValue(it.log, it.workout.unit) }

private fun days(from: String, to: String): Long {
    val a = date(from) ?: return 0
    val b = date(to) ?: return 0
    return ChronoUnit.DAYS.between(a, b)
}

/**
 * How far the best completed lift is on the way to [goal] as of [today]: from [LiftGoal.from] over [best] (in
 * kilograms, null when nothing was completed; never under the start, a best does not fall) to the goal's weight.
 */
fun liftWay(goal: LiftGoal, best: Double?, today: String): Way =
    wayTo(goal.from, maxOf(goal.from, best ?: goal.from), goal.kg, days(goal.since, goal.day), days(goal.since, today), LIFT_REACHED_KG)
