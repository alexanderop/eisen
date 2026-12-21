package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.MAX_WEIGHT
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.convert
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.feature.food.daysBetween
import io.github.alexanderop.eisen.feature.food.localDay
import io.github.alexanderop.eisen.feature.food.plusDays
import io.github.alexanderop.eisen.feature.workout.LiftGoal
import io.github.alexanderop.eisen.feature.workout.LIFT_REACHED_KG
import io.github.alexanderop.eisen.feature.workout.MAX_LIFT_GOALS
import io.github.alexanderop.eisen.feature.workout.MAX_LIFT_GOAL_DAYS
import io.github.alexanderop.eisen.feature.workout.START_LIFT_GOAL_DAYS
import io.github.alexanderop.eisen.feature.workout.bestKg
import io.github.alexanderop.eisen.feature.workout.canHaveLiftGoal
import io.github.alexanderop.eisen.feature.workout.liftGoalWithin
import io.github.alexanderop.eisen.feature.workout.liftWay
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

/*
 * Strength goals: the two Msgs that set and remove the weight to lift in an exercise by a day, and what Progress ›
 * Strength reads of it. The sheet that chooses the weight and the day keeps what is being chosen itself; "Save goal"
 * sends it. Every Msg reads the clock and the time zone, so "today" is the day the phone is in.
 */

internal fun liftGoals(msg: Msg.LiftGoals, model: Model, env: Env): Next {
    val today = localDay(env.now, env.zone)
    val unit = model.state.settings.unit
    val goals = model.state.liftGoals
    return when (msg) {
        is Msg.LiftGoals.Set -> {
            val exercise = findExercise(model, msg.id)?.takeIf(::canHaveLiftGoal) ?: return model.only()
            if (!msg.value.isFinite() || msg.value <= 0) return model.only()
            val kg = convert(msg.value.coerceAtMost(MAX_WEIGHT), unit, WeightUnit.KG)
            // The start is the best lift there is; before a first one, the weight the lifter works with.
            val from = bestKg(model.state.history.filter { it.startedAt <= env.now }, exercise.id) ?: convert(progressOf(model, exercise.id).weight, unit, WeightUnit.KG)
            // A goal is heavier than what is lifted already: anything else has no way to go.
            val asked = liftGoalWithin(LiftGoal(kg, msg.day, today, from))?.takeIf { it.day > today && it.kg > it.from + LIFT_REACHED_KG } ?: return model.only()
            // The same goal again keeps the day and the lift it was chosen at, and with them the progress made since.
            val goal = goals[exercise.id]?.takeIf { liftIn(it.kg, unit) == liftIn(asked.kg, unit) && it.day == asked.day } ?: asked
            if (goal == goals[exercise.id] || (exercise.id !in goals && goals.size >= MAX_LIFT_GOALS)) return model.only()
            model.copy(now = env.now, zone = env.zone).withState { it.copy(liftGoals = it.liftGoals + (exercise.id to goal)) } and
                Cmd.Ui(UiEvent.Snackbar("Goal: ${exercise.name} ${liftText(goal.kg, unit)} by ${shortDay(goal.day, today)}"))
        }
        is Msg.LiftGoals.Clear ->
            if (msg.id !in goals) model.only() else model.copy(now = env.now, zone = env.zone).withState { it.copy(liftGoals = it.liftGoals - msg.id) }.only()
    }
}

/** [kg] in [unit] to a tenth, the way the goal's texts show it: "110 kg", "242.5 lb". */
internal fun liftIn(kg: Double, unit: WeightUnit): Double = round(convert(kg, WeightUnit.KG, unit) * 10) / 10

private fun liftText(kg: Double, unit: WeightUnit): String = "${formatNumber(liftIn(kg, unit))} ${unit.label}"

/** A best this close to the straight line to the goal, in kilograms, is on it. */
const val LIFT_ON_LINE_KG = 0.5

/**
 * The goal of the exercise [id] as Progress › Strength shows it: [TargetCard.title] "110 kg by Mar 16", the share of the
 * way the best completed lift came, "From 100 kg · best 105 kg", "5 kg to go · 93 days left", "Takes +0.4 kg a week" and
 * where the best is against a straight line to the day. Null without a goal, or for an exercise that is gone.
 */
fun liftGoalCard(model: Model, id: String): TargetCard? {
    val goal = model.state.liftGoals[id] ?: return null
    val exercise = findExercise(model, id) ?: return null
    val unit = model.state.settings.unit
    val now = today(model)
    val way = liftWay(goal, bestKg(model.state.history.filter { it.startedAt <= model.now }, id), now)
    val title = "${liftText(goal.kg, unit)} by ${shortDay(goal.day, now)}"
    val percent = "${floor(way.fraction * 100 + 1e-9).toInt()}%"
    val from = "From ${liftText(way.start, unit)} · best ${liftText(way.now, unit)}"
    val days = when {
        way.daysLeft > 0 -> "${counted(way.daysLeft.toInt(), "day")} left"
        way.daysLeft == 0L -> "today is the day"
        else -> "${shortDay(goal.day, now)} has passed"
    }
    val left = if (way.reached) "Reached" else "${liftText(abs(way.left), unit)} to go · $days"
    val pace = way.perWeek?.let { "Takes +${liftText(it, unit)} a week" }
    val ahead = way.now - way.line
    val line = when {
        way.reached || way.daysLeft <= 0 -> null
        abs(ahead) < LIFT_ON_LINE_KG -> "On pace"
        ahead > 0 -> "${liftText(ahead, unit)} ahead of pace"
        else -> "${liftText(-ahead, unit)} behind pace"
    }
    val said = listOfNotNull("Goal ${exercise.name} $title", "$percent of the way", from.replace(" · ", ", "), left.replace(" · ", ", "), pace, line).joinToString(", ")
    return TargetCard(title, way.fraction.toFloat(), percent, from, left, pace, line, said)
}

/** The goal in a line under the exercise in the list: "Goal 110 kg by Mar 16 · 50%"; null without one. */
fun liftGoalLine(model: Model, id: String): String? = liftGoalCard(model, id)?.let { "Goal ${it.title} · ${it.percent}" }

/**
 * The goal sheet of an exercise: what its number and its day start at ([value] in the unit: the goal of now, else the
 * working weight; [day] the goal's, else [START_LIFT_GOAL_DAYS] from today), the step of its stepper and the limits of
 * both, and whether there is a goal to remove. Null for an exercise that takes no goal.
 */
data class LiftGoalSheetView(val name: String, val value: Double, val day: String, val step: Double, val max: Double, val firstDay: String, val lastDay: String, val unit: WeightUnit, val hasGoal: Boolean)

fun liftGoalSheetView(model: Model, id: String): LiftGoalSheetView? {
    val exercise = findExercise(model, id)?.takeIf(::canHaveLiftGoal) ?: return null
    val unit = model.state.settings.unit
    val now = today(model)
    val goal = model.state.liftGoals[id]
    val open = goal?.takeIf { it.day > now }
    val step = if (unit == WeightUnit.KG) 2.5 else 5.0
    return LiftGoalSheetView(
        name = exercise.name,
        value = (open?.let { liftIn(it.kg, unit) } ?: progressOf(model, id).weight).coerceIn(step, MAX_WEIGHT),
        day = open?.day ?: plusDays(now, START_LIFT_GOAL_DAYS),
        step = step,
        max = MAX_WEIGHT,
        firstDay = plusDays(now, 1),
        lastDay = plusDays(now, MAX_LIFT_GOAL_DAYS),
        unit = unit,
        hasGoal = goal != null,
    )
}

/** [value] (in the unit) is heavier than the best completed lift of the exercise [id], or than its working weight before a first one: it can be a goal. */
fun liftGoalAhead(model: Model, id: String, value: Double): Boolean {
    val unit = model.state.settings.unit
    val from = bestKg(model.state.history.filter { it.startedAt <= model.now }, id) ?: convert(progressOf(model, id).weight, unit, WeightUnit.KG)
    return value.isFinite() && convert(value, unit, WeightUnit.KG) > from + LIFT_REACHED_KG
}

/** What the goal sheet says under its number and day: where the best lift stands, and the change a week [value] by [day] takes. */
fun liftGoalNote(model: Model, id: String, value: Double, day: String): String {
    val unit = model.state.settings.unit
    val best = bestKg(model.state.history.filter { it.startedAt <= model.now }, id)
    val from = best ?: convert(progressOf(model, id).weight, unit, WeightUnit.KG)
    val kg = convert(value, unit, WeightUnit.KG)
    val start = if (best != null) "Your best with every rep done is ${liftText(best, unit)}" else "You work with ${liftText(from, unit)}"
    val weeks = daysBetween(today(model), day) / 7.0
    return when {
        kg <= from + LIFT_REACHED_KG -> "$start: pick a heavier weight to have a way to go."
        weeks <= 0 -> "$start."
        else -> "$start. That takes +${liftText((kg - from) / weeks, unit)} a week."
    }
}
