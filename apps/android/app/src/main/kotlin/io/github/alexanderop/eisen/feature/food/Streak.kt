package io.github.alexanderop.eisen.feature.food

/*
 * The calorie streak: days in a row the lifter landed on the calorie goal. Pure: today comes in. Every day is held
 * against the goal as it is now, the way the week strip and the week of food in Progress hold it: the app keeps no
 * history of goals.
 */

/** How far from the goal a day may land and still count: a tenth of it. */
const val STREAK_TOLERANCE = 0.10

/**
 * True when [kcal] eaten on a day lands on a goal of [goal] kcal, in the direction of the weight goal: losing, up to the
 * goal and no more than [STREAK_TOLERANCE] under it; gaining, the goal reached and no more than [STREAK_TOLERANCE] past
 * it; maintaining, within [STREAK_TOLERANCE] either way. A day with nothing logged never counts, nor does one without a
 * goal.
 */
fun onGoal(kcal: Int, goal: Int?, direction: GoalDirection): Boolean {
    if (goal == null || goal <= 0 || kcal <= 0) return false
    val slack = goal * STREAK_TOLERANCE
    val (low, high) = when (direction) {
        GoalDirection.LOSE -> goal - slack to goal.toDouble()
        GoalDirection.MAINTAIN -> goal - slack to goal + slack
        GoalDirection.GAIN -> goal.toDouble() to goal + slack
    }
    return kcal >= low && kcal <= high
}

/** The calories that land on a goal of [goal] kcal, both ends counted: what [onGoal] takes, as whole kcal. */
fun goalRange(goal: Int, direction: GoalDirection): IntRange {
    val slack = goal * STREAK_TOLERANCE
    val low = if (direction == GoalDirection.GAIN) goal else kotlin.math.ceil(goal - slack).toInt()
    val high = if (direction == GoalDirection.LOSE) goal else kotlin.math.floor(goal + slack).toInt()
    return low..high
}

/**
 * The streak as of today: [days] in a row on goal up to today, or up to yesterday while today is not (yet) on goal, so an
 * unfinished day breaks nothing. [today]: today is already on goal. [best]: the longest run there ever was, [days]
 * included.
 */
data class Streak(val days: Int, val today: Boolean, val best: Int)

/** The streak of [log] against a goal of [goal] kcal as of [today]; nothing without a goal. */
fun kcalStreak(log: List<FoodEntry>, goal: Int?, direction: GoalDirection, today: String): Streak {
    if (goal == null || goal <= 0) return Streak(0, false, 0)
    val hit = log.filter { it.day <= today }.groupBy { it.day }
        .filterValues { entries -> onGoal(entries.sumOf { it.kcal }, goal, direction) }.keys
    val onToday = today in hit
    var day = if (onToday) today else dayBefore(today)
    var days = 0
    while (day in hit) {
        days++
        day = dayBefore(day).takeIf { it < day } ?: break
    }
    var best = 0
    var run = 0
    var last: String? = null
    for (each in hit.sorted()) {
        run = if (last != null && dayAfter(last) == each) run + 1 else 1
        best = maxOf(best, run)
        last = each
    }
    return Streak(days, onToday, maxOf(best, days))
}

/**
 * The streak in words, or null without a calorie goal: "5 days in a row on goal", "5 days in a row on goal · today keeps
 * it going" while today is still open, "Land on your goal today to start a streak" with none, and the best run after it
 * when it was longer.
 */
fun streakText(streak: Streak, goal: Int?): String? {
    if (goal == null || goal <= 0) return null
    val best = if (streak.best > streak.days) " · best ${streak.best}" else ""
    return when {
        streak.days == 0 -> "Land on your goal today to start a streak$best"
        streak.today -> "${daysInARow(streak.days)} on goal$best"
        else -> "${daysInARow(streak.days)} on goal · today keeps it going$best"
    }
}

private fun daysInARow(days: Int): String = if (days == 1) "1 day" else "$days days in a row"
