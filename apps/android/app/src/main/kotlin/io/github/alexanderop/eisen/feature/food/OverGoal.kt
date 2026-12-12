package io.github.alexanderop.eisen.feature.food

/*
 * The brake on the calorie goal: what is about to be logged is held against the goal of its day before it goes in, so
 * going over it takes a second, deliberate tap and the lifter sees by how much. Pure: the numbers come in.
 */

/**
 * A day about to go over its calorie goal: [eaten] kcal already logged on it, the [goal], and [over], by how much the day
 * lands past the goal once the new food is in. [today]: the day is today (the words say "today").
 */
data class OverGoal(val eaten: Int, val goal: Int, val over: Int, val today: Boolean)

/**
 * Whether a change that takes a day from [before] to [after] kcal lands it over a goal of [goal] kcal: only a change that
 * adds, only past the goal, never without one, and never while the weight goal is to gain, where reaching it is the
 * point. [eaten]: what is logged on the day, for the words.
 */
fun overGoal(eaten: Int, before: Int, after: Int, goal: Int?, direction: GoalDirection, today: Boolean): OverGoal? {
    if (goal == null || goal <= 0 || direction == GoalDirection.GAIN) return null
    if (after <= before || after <= goal) return null
    return OverGoal(eaten, goal, after - goal, today)
}

/**
 * The warning over the button: "You've had 1,900 of 2,400 kcal today. With this you'd be 120 kcal over." or, past the goal
 * already, "You're already 150 kcal over your 2,400 kcal goal today. With this you'd be 650 over."
 */
fun overGoalText(over: OverGoal): String {
    val day = if (over.today) "today" else "that day"
    return if (over.eaten > over.goal) {
        "You're already ${kcalText(over.eaten - over.goal)} kcal over your ${kcalText(over.goal)} kcal goal $day. With this you'd be ${kcalText(over.over)} over."
    } else {
        "You've had ${kcalText(over.eaten)} of ${kcalText(over.goal)} kcal $day. With this you'd be ${kcalText(over.over)} kcal over."
    }
}

/** What the button says once it was tapped and waits for the second tap. */
fun overGoalConfirm(over: OverGoal): String = "Tap again to go ${kcalText(over.over)} kcal over"

/** The end of the snackbar of a one-tap add that went past the goal: " · 300 kcal over your goal". */
fun overGoalNote(over: OverGoal?): String = over?.let { " · ${kcalText(it.over)} kcal over your goal" }.orEmpty()
