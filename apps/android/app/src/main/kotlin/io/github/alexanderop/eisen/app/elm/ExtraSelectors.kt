package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.feature.food.EVEN_OUT_DAYS
import io.github.alexanderop.eisen.feature.food.EXTRA_STEP
import io.github.alexanderop.eisen.feature.food.MAX_EXTRA_KCAL
import io.github.alexanderop.eisen.feature.food.goalOn
import io.github.alexanderop.eisen.feature.food.goalWith
import io.github.alexanderop.eisen.feature.food.leastExtra
import io.github.alexanderop.eisen.feature.food.lowestGoal
import io.github.alexanderop.eisen.feature.food.plusDays
import io.github.alexanderop.eisen.feature.food.roundKcal

/*
 * More or less to eat for one day, decided on the day: a hard session, a big dinner. The next days even it out, so the
 * average stays where the goal has it. Pure, so a screen and a test read the same.
 */

/** The goal of [day] as it was set, before an extra, what it evens out and a workout's bonus. */
internal fun baseGoalOf(state: AppState, day: String): Int? =
    goalOn(state.goalMarks, day, state.foodGoal.kcal to state.weightGoal.direction).first?.takeIf { it > 0 }

/** How far the goal of [day] is from the one that was set, workouts aside: what the lifter gave it and what it evens out. */
internal fun goalShift(state: AppState, day: String): Int {
    val base = baseGoalOf(state, day) ?: return 0
    return goalWith(base, state.goalExtras[day] ?: 0, state.goalEvening[day] ?: 0) - base
}

/** The carbs of [day]: they carry the whole [goalShift], so protein and fat stay as they are. Null without a carbs goal. */
internal fun carbsGoalOf(state: AppState, day: String): Int? =
    state.foodGoal.carbs?.let { (it + roundKcal(goalShift(state, day) / KCAL_PER_CARB)).coerceAtLeast(0) }

private const val KCAL_PER_CARB = 4.0

/**
 * Today's choice: [kcal] more (or less) than the goal, how much [evening] today carries for the days before it (negative:
 * less today), and the [floor] when a day to come would have to go under it, so part of the extra is not evened out.
 */
data class ExtraToday(val kcal: Int, val evening: Int, val goal: Int, val floor: Int?, val least: Int) {
    /** What each of the next days gets the other way. */
    val perDay: Int get() = perDay(kcal)

    /** Today's goal with [other] in place of [kcal]. */
    fun goalWithExtra(other: Int): Int = goal - kcal + other

    companion object {
        fun perDay(kcal: Int): Int = -kcal / EVEN_OUT_DAYS
    }
}

/** Today's choice, or null without a calorie goal to give more or less than. */
fun extraToday(model: Model): ExtraToday? {
    val state = model.state
    val day = today(model)
    val base = baseGoalOf(state, day) ?: return null
    val floor = lowestGoal(base)
    val short = (1..EVEN_OUT_DAYS).any { base + (state.goalEvening[plusDays(day, it.toLong())] ?: 0) < floor }
    return ExtraToday(
        kcal = state.goalExtras[day] ?: 0,
        evening = state.goalEvening[day] ?: 0,
        goal = goalOfDay(state, day).first ?: base,
        floor = floor.takeIf { short },
        least = leastExtra(base),
    )
}

/** [model] with today given [kcal] more (or less), 0 for the usual day. Only today: a day that is over keeps its goal. */
internal fun setExtra(model: Model, kcal: Int): Model {
    val day = today(model)
    val base = baseGoalOf(model.state, day) ?: return model
    val value = kcal.coerceIn(leastExtra(base), MAX_EXTRA_KCAL) / EXTRA_STEP * EXTRA_STEP
    if ((model.state.goalExtras[day] ?: 0) == value) return model
    return model.withState { it.copy(goalExtras = if (value == 0) it.goalExtras - day else it.goalExtras + (day to value)) }
}
