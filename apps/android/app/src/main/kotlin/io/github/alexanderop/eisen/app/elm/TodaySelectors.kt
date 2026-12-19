package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.feature.food.kcalText
import java.time.LocalDate

/** A count of Today against its goal: how full it is (0 to 1, more is over), its number, the words that go with it, and what TalkBack says. */
data class TodayRing(val fraction: Float, val value: String, val label: String, val over: Boolean, val description: String)

/** The two counts of Today: the workouts this calendar week (an interval timer counts too), which the week strip shows, and today's calories, the ring of the food card. */
data class TodayRings(val week: TodayRing, val kcal: TodayRing)

fun todayRings(model: Model) = TodayRings(weekRing(model), calorieRing(foodToday(model)))

internal fun weekRing(model: Model): TodayRing {
    val target = model.state.weeklyGoals.workouts
    val done = weekProgress(model).first().done.toInt()
    return TodayRing(
        fraction = done / target.toFloat(),
        value = "$done / $target",
        label = "workouts this week",
        over = false,
        description = "$done of ${counted(target, "workout")} this week. Opens Progress.",
    )
}

internal fun calorieRing(day: FoodDay): TodayRing {
    val eaten = day.totals.kcal
    val goal = day.goal.kcal?.takeIf { it > 0 }
    return if (goal == null) {
        TodayRing(0f, kcalText(eaten), "kcal eaten", false, "${kcalText(eaten)} kcal eaten today. Opens the Food diary.")
    } else {
        val over = eaten > goal
        TodayRing(
            fraction = eaten / goal.toFloat(),
            value = kcalText(kotlin.math.abs(goal - eaten)),
            label = if (over) "kcal over" else "kcal left",
            over = over,
            description = "${kcalText(eaten)} of ${kcalText(goal)} kcal today. Opens the Food diary.",
        )
    }
}

/** A day of the week strip of Today: its [letter] ("M"), whether something was [trained] on it, and whether it is today. */
data class TrainingDay(val letter: String, val trained: Boolean, val today: Boolean)

/** Monday to Sunday, matching the planner and the weekly target. */
fun trainingDays(model: Model): List<TrainingDay> {
    val first = firstOfWeek(model)
    val today = planningToday(model)
    val trained = trainingTimes(model.state).filter { it <= model.now }.map { model.epochDay(it) }.toSet()
    return (first..first + 6).map { day ->
        TrainingDay(LocalDate.ofEpochDay(day).dayOfWeek.name.take(1), day in trained, day == today)
    }
}
