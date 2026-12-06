package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.food.kcalText
import java.time.Instant
import java.time.LocalDate

/** The workouts a week of 5×5 asks for: the week of Today is full at three. */
const val WEEK_GOAL = 3

/** A count of Today against its goal: how full it is (0 to 1, more is over), its number, the words that go with it, and what TalkBack says. */
data class TodayRing(val fraction: Float, val value: String, val label: String, val over: Boolean, val description: String)

/** The two counts of Today: the workouts of the last 7 days (an interval timer counts too), which the week strip shows, and today's calories, the ring of the food card. */
data class TodayRings(val week: TodayRing, val kcal: TodayRing)

fun todayRings(model: Model): TodayRings {
    val done = trainingStats(model.state, model.now)?.lastWeek ?: 0
    val week = TodayRing(
        fraction = done / WEEK_GOAL.toFloat(),
        value = "$done / $WEEK_GOAL",
        label = "workouts, 7 days",
        over = false,
        description = "$done of $WEEK_GOAL workouts in the last 7 days. Opens Progress.",
    )
    val day = foodToday(model)
    val eaten = day.totals.kcal
    val goal = day.goal.kcal?.takeIf { it > 0 }
    val kcal = if (goal == null) {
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
    return TodayRings(week, kcal)
}

/** A day of the week strip of Today: its [letter] ("M"), whether something was [trained] on it, and whether it is today. */
data class TrainingDay(val letter: String, val trained: Boolean, val today: Boolean)

/**
 * The seven days up to today, oldest first, for the strip at the top of Today: which of them had a workout or a
 * finished interval timer. It marks what the week's count counts ([TrainingStats.lastWeek]), which looks back 7 × 24
 * hours: a training of the evening a week ago, the day before the first one shown, can still be in it, and then marks the oldest day, so a count above
 * zero never stands over seven empty days.
 */
fun trainingDays(model: Model): List<TrainingDay> {
    fun dayOf(at: Long): LocalDate = Instant.ofEpochMilli(at).atZone(model.zone).toLocalDate()
    val today = dayOf(model.now)
    val first = today.minusDays(DAYS_SHOWN - 1L)
    val trained = (model.state.history.map { it.startedAt } + model.state.timerSessions.map { it.startedAt })
        .filter { model.now - it < WEEK_MILLIS }
        .map { at -> dayOf(at).let { if (it.isBefore(first)) first else if (it.isAfter(today)) today else it } }
        .toSet()
    return (0 until DAYS_SHOWN).map { index ->
        val day = first.plusDays(index.toLong())
        TrainingDay(day.dayOfWeek.name.take(1), day in trained, day == today)
    }
}

private const val DAYS_SHOWN = 7
