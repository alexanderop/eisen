package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.awards.Xp
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.feature.food.Estimate
import io.github.alexanderop.eisen.feature.food.EstimateNote
import io.github.alexanderop.eisen.feature.food.GoalDirection
import io.github.alexanderop.eisen.feature.food.KCAL_PER_KG
import io.github.alexanderop.eisen.feature.food.MAX_GOAL_KCAL
import io.github.alexanderop.eisen.feature.food.MIN_TARGET_KCAL
import io.github.alexanderop.eisen.feature.food.bodyIn
import io.github.alexanderop.eisen.feature.food.bodyText
import io.github.alexanderop.eisen.feature.food.entryNumberText
import io.github.alexanderop.eisen.feature.food.changeText
import io.github.alexanderop.eisen.feature.food.excessOf
import io.github.alexanderop.eisen.feature.food.goalOn
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.kgPerWeekAt
import io.github.alexanderop.eisen.feature.food.maxPace
import io.github.alexanderop.eisen.feature.food.offPlan
import io.github.alexanderop.eisen.feature.food.onGoal
import io.github.alexanderop.eisen.feature.food.paceAt
import io.github.alexanderop.eisen.feature.food.planAddsUp
import io.github.alexanderop.eisen.feature.food.roundKcal
import io.github.alexanderop.eisen.feature.food.roundToStep
import io.github.alexanderop.eisen.feature.food.signedPace
import io.github.alexanderop.eisen.feature.food.targetOf
import io.github.alexanderop.eisen.feature.food.weekOf
import io.github.alexanderop.eisen.feature.food.withGoalMark
import kotlin.math.abs

/*
 * Staying on plan: a calorie goal that points the way of the weight goal, the week held against it day by day, a word
 * that gets firmer the more days go off plan, and the goal kept per day so XP and medals never change after the fact.
 * Pure, so a screen and a test read the same.
 */

/** The goal of [day] in [state]: the calorie goal with what the day got or evens out ([goalShift]) and its workouts (null: none), and the direction of the weight goal. */
fun goalOfDay(state: AppState, day: String): Pair<Int?, GoalDirection> {
    val (base, direction) = goalOn(state.goalMarks, day, state.foodGoal.kcal to state.weightGoal.direction)
    return base?.plus(goalShift(state, day) + (state.workoutBonuses[day] ?: 0)) to direction
}

/** What was eaten on each day with food logged, by day. */
internal fun eatenByDay(state: AppState): Map<String, Int> =
    state.foodLog.groupBy { it.day }.mapValues { (_, entries) -> entries.sumOf { it.kcal } }.filterValues { it > 0 }

/** Whether [day] (logged, [kcal] eaten) landed on its own goal: what the streak counts and what earns a plan day's XP. */
internal fun onPlan(state: AppState, day: String, kcal: Int): Boolean {
    val (goal, direction) = goalOfDay(state, day)
    return onGoal(kcal, goal, direction)
}

/** [state] after a change of the goal made [after]: the goal of today kept with what the lifter burns now. */
internal fun withGoalChange(model: Model, after: AppState): AppState {
    val burn = (burnNow(model) as? Estimate.Ready)?.takeIf { it.note != EstimateNote.CLAMPED }?.kcal
    val marks = withGoalMark(
        model.state.goalMarks, model.state.foodGoal.kcal to model.state.weightGoal.direction, today(model),
        after.foodGoal.kcal, after.weightGoal.direction, burn,
    )
    return if (marks == after.goalMarks) after else after.copy(goalMarks = marks)
}

// A plan that does not add up

/**
 * The calorie goal points the other way of the weight goal: [goal] a day while the lifter burns [burn] and wants to
 * [direction]. Eating it adds [kgPerWeek] a week. Three ways out, each of which makes it add up: [fix] for the pace of
 * now, [slower] for a quarter kilogram a week (null when the pace is that slow already), or keeping the goal and turning
 * the weight goal to [flip] at [flipPace].
 */
data class PlanMismatch(
    val goal: Int,
    val burn: Int,
    val direction: GoalDirection,
    val kgPerWeek: Double,
    val fix: Int,
    val pace: Double,
    val slower: Int?,
    val flip: GoalDirection,
    val flipPace: Double,
    val title: String,
    val text: String,
    val fixLabel: String,
    val slowerLabel: String?,
    val flipLabel: String,
    /** The XP a first plan that adds up still brings; 0 once it was earned. */
    val xp: Int,
)

/** The ways out of a plan that does not add up. */
enum class PlanFix { SWITCH, SLOWER, FLIP }

/** The slower pace the mismatch card offers, kilograms a week. */
const val SLOWER_PACE = 0.25

/** A plan that does not add up, as of today, or null: no goal, no estimate yet, maintaining, or a goal that points the right way. */
fun planMismatch(model: Model): PlanMismatch? {
    val state = model.state
    val goal = state.foodGoal.kcal?.takeIf { it > 0 } ?: return null
    val burn = (burnNow(model) as? Estimate.Ready)?.takeIf { it.note != EstimateNote.CLAMPED }?.kcal ?: return null
    val plan = state.weightGoal
    if (plan.direction == GoalDirection.MAINTAIN || planAddsUp(goal, plan.direction, burn)) return null
    val unit = state.settings.unit
    val pace = plan.pace.takeIf { it > 0 } ?: SLOWER_PACE
    val signed = if (plan.direction == GoalDirection.LOSE) -pace else pace
    val fix = targetOf(burn, signed)
    val slower = if (pace > SLOWER_PACE) targetOf(burn, if (plan.direction == GoalDirection.LOSE) -SLOWER_PACE else SLOWER_PACE) else null
    val flip = when {
        goal > burn -> GoalDirection.GAIN
        goal < burn -> GoalDirection.LOSE
        else -> GoalDirection.MAINTAIN
    }
    val most = maxPace(trendNow(model))
    val kg = kgPerWeekAt(goal, burn)
    val want = if (plan.direction == GoalDirection.LOSE) "lose" else "gain"
    val effect = when {
        abs(kg) < 0.05 -> "keeps your weight where it is"
        kg > 0 -> "adds about ${bodyText(kg, unit)} a week"
        else -> "takes off about ${bodyText(-kg, unit)} a week"
    }
    val xp = if (planXpEarned(state)) 0 else Xp.PLAN
    return PlanMismatch(
        goal = goal,
        burn = burn,
        direction = plan.direction,
        kgPerWeek = kg,
        fix = fix,
        pace = pace,
        slower = slower,
        flip = flip,
        flipPace = paceAt(goal, burn).coerceAtMost(most),
        title = "Your plan doesn't add up",
        text = "You want to $want ${bodyText(pace, unit)} a week, but your goal is ${kcalText(goal)} kcal. You burn about ${kcalText(burn)}. Eating ${kcalText(goal)} every day $effect.",
        fixLabel = "Switch to ${kcalText(fix)} kcal",
        slowerLabel = slower?.let { "Start slower: ${kcalText(it)} kcal (${entryNumberText(bodyIn(SLOWER_PACE, unit))} ${unit.label} a week)" },
        flipLabel = "Keep ${kcalText(goal)} and change my goal to ${flip.label}",
        xp = xp,
    )
}

/** The once-only XP for a plan that adds up has been earned: some goal was set, with a known burn, that pointed its way. */
fun planXpEarned(state: AppState): Boolean =
    state.goalMarks.any { mark -> mark.burn != null && mark.kcal > 0 && planAddsUp(mark.kcal, mark.direction, mark.burn) }

/** " · +50 XP" while the once-only XP for a plan that adds up is still to earn, else nothing. */
fun planBonusText(state: AppState): String = if (planXpEarned(state)) "" else " · +${Xp.PLAN} XP"

// The week against the plan

/** Where a day of the week stands against its goal. */
enum class PlanDayState { ON, OFF, OPEN, TODAY, TO_COME }

/** A day of this week: what was eaten, its goal, and how far it went the wrong way ([excess], 0 when it did not). */
data class PlanWeekDay(val day: String, val label: String, val eaten: Int?, val goal: Int?, val state: PlanDayState, val excess: Int)

/** How firm the week's word is: the more days off plan, the firmer. */
enum class NudgeLevel { GOOD, CALM, FIRM, PICKY }

/** The week's word: [title] and [text], and whether it offers to change the plan. */
data class Nudge(val level: NudgeLevel, val eyebrow: String, val title: String, val text: String, val changePlan: Boolean)

/**
 * This week, Monday to Sunday, against the plan: the [days], the [nudge], [cap] (what today and each day left may reach
 * to make the week land), and with an estimate the week [planned] by the pace and what it is [onCourse] for.
 */
data class WeekPlan(
    val days: List<PlanWeekDay>,
    val offDays: Int,
    val excess: Int,
    val cap: Int,
    val goal: Int,
    val nudge: Nudge?,
    val planned: String?,
    val onCourse: String?,
    val onTrack: Boolean,
    val label: String,
)

private val DAY_LABELS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val DAY_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

/** This week against the plan as of today, or null without a calorie goal or while maintaining. */
fun weekPlan(model: Model): WeekPlan? {
    val state = model.state
    val now = today(model)
    val (goal, direction) = goalOfDay(state, now)
    // Maintaining has no week to win: a half-logged day would only read as a day off.
    if (goal == null || direction == GoalDirection.MAINTAIN) return null
    val eaten = eatenByDay(state)
    val week = weekOf(now)
    val days = week.mapIndexed { index, day ->
        val kcal = eaten[day]
        val (dayGoal, dayDirection) = goalOfDay(state, day)
        val stateOf = when {
            day > now -> PlanDayState.TO_COME
            day == now -> PlanDayState.TODAY
            kcal == null || dayGoal == null -> PlanDayState.OPEN
            offPlan(kcal, dayGoal, dayDirection) -> PlanDayState.OFF
            else -> PlanDayState.ON
        }
        val excess = if (stateOf == PlanDayState.OFF && kcal != null && dayGoal != null) excessOf(kcal, dayGoal, dayDirection) else 0
        PlanWeekDay(day, DAY_LABELS.getOrElse(index) { "" }, kcal, dayGoal, stateOf, excess)
    }
    val off = days.filter { it.state == PlanDayState.OFF }
    val on = days.count { it.state == PlanDayState.ON }
    val excess = off.sumOf { it.excess }
    val left = days.count { it.day >= now }.coerceAtLeast(1)
    val share = excess.toDouble() / left
    // Only today's allowance includes today's training. Later days start from the base again.
    val bonus = state.workoutBonuses[now] ?: 0
    val base = goal - bonus
    val cap = when (direction) {
        GoalDirection.LOSE -> roundToStep(base - share, 10).coerceAtLeast(MIN_TARGET_KCAL.coerceAtMost(base)) + bonus
        GoalDirection.GAIN -> roundToStep(base + share, 10).coerceAtMost(MAX_GOAL_KCAL) + bonus
        GoalDirection.MAINTAIN -> goal
    }
    // The days after today have goals of their own once one of them evens out an extra. One number then only fits while
    // they are all the same.
    val later = days.filter { it.day > now }.mapNotNull { it.goal }.distinct()
    val laterCap = later.singleOrNull()?.let {
        if (direction == GoalDirection.LOSE) roundToStep(it - share, 10).coerceAtLeast(MIN_TARGET_KCAL.coerceAtMost(it))
        else roundToStep(it + share, 10).coerceAtMost(MAX_GOAL_KCAL)
    }
    val rest = when {
        later.isEmpty() -> RestOfWeek.None
        laterCap == null -> RestOfWeek.Each(roundToStep(share, 10))
        else -> RestOfWeek.Same(laterCap)
    }
    val unit = state.settings.unit
    val burn = (burnNow(model) as? Estimate.Ready)?.takeIf { it.note != EstimateNote.CLAMPED }?.kcal
    val planned = signedPace(state.weightGoal)
    // The week as it stands: logged days as eaten, open ones at their goal, today at least its goal, the rest at it.
    val projected = burn?.let {
        val total = days.sumOf { day ->
            when (day.state) {
                PlanDayState.ON, PlanDayState.OFF -> day.eaten ?: goal
                PlanDayState.TODAY -> maxOf(day.eaten ?: 0, goal)
                PlanDayState.OPEN, PlanDayState.TO_COME -> day.goal ?: base
            }
        }
        (total - it * 7) / KCAL_PER_KG
    }
    val onTrack = projected == null || when (direction) {
        GoalDirection.LOSE -> projected <= planned + 0.05
        GoalDirection.GAIN -> projected >= planned - 0.05
        GoalDirection.MAINTAIN -> abs(projected) <= 0.1
    }
    val course = projected?.let { if (abs(it) < 0.05) "0 ${unit.label}" else changeText(it, unit) }
    return WeekPlan(
        days = days,
        offDays = off.size,
        excess = excess,
        cap = cap,
        goal = goal,
        nudge = nudgeOf(off, on, excess, cap, bonus, rest, goal, direction, course,
            days.firstOrNull { it.state == PlanDayState.TODAY }?.eaten ?: 0),
        planned = if (burn == null) null else if (direction == GoalDirection.MAINTAIN) "0 ${unit.label}" else changeText(planned, unit),
        onCourse = course,
        onTrack = onTrack,
        label = "This week against a plan of ${kcalText(baseGoalOf(state, now) ?: base)} kcal" +
            (if (days.any { it.day in state.workoutBonuses }) " plus workout bonuses" else "") +
            ": ${counted(on, "day")} on plan, ${counted(off.size, "day")} off" +
            (course?.let { ", on course for $it" } ?: ""),
    )
}

/** The word "over" while losing, "under" while gaining, "off" while maintaining. */
private fun wrongWay(direction: GoalDirection): String = when (direction) {
    GoalDirection.LOSE -> "over"
    GoalDirection.GAIN -> "under"
    GoalDirection.MAINTAIN -> "off"
}

/** "Stop at 1,860" while losing, "Reach 2,900" while gaining, "Stay near 2,500" while maintaining. */
private fun capText(cap: Int, direction: GoalDirection): String = when (direction) {
    GoalDirection.LOSE -> "Stop at ${kcalText(cap)}"
    GoalDirection.GAIN -> "Reach ${kcalText(cap)}"
    GoalDirection.MAINTAIN -> "Stay near ${kcalText(cap)}"
}

/** What the days after today may reach: nothing left, the [Same] number each, or [Each] its own goal and this far inside it. */
private sealed interface RestOfWeek {
    data object None : RestOfWeek
    data class Same(val cap: Int) : RestOfWeek
    data class Each(val inside: Int) : RestOfWeek
}

private fun nudgeOf(
    off: List<PlanWeekDay>, on: Int, excess: Int, cap: Int, bonus: Int, rest: RestOfWeek,
    goal: Int, direction: GoalDirection, course: String?, todayEaten: Int,
): Nudge? {
    val way = wrongWay(direction)
    val dailyCap = when {
        rest is RestOfWeek.Each -> "${capText(cap, direction)} today, then stay ${kcalText(rest.inside)} ${if (direction == GoalDirection.LOSE) "under" else "over"} each day's goal until Sunday"
        rest is RestOfWeek.Same && rest.cap != cap -> "${capText(cap, direction)} today, then ${capText(rest.cap, direction).lowercase()} each day until Sunday"
        rest == RestOfWeek.None && bonus != 0 -> "${capText(cap, direction)} today"
        off.size == 1 -> "${capText(cap, direction)} today and each day until Sunday"
        else -> "${capText(cap, direction)} each day until Sunday"
    }
    val ending = course?.let { ", or this week ends at $it" }.orEmpty()
    return when (off.size) {
        0 -> if (on == 0) null else Nudge(
            NudgeLevel.GOOD, "On plan",
            "${counted(on, "day")} on plan this week. +${on * Xp.PLAN_DAY} XP so far.",
            if (direction == GoalDirection.LOSE) "Today: ${kcalText((goal - todayEaten).coerceAtLeast(0))} kcal left." else "Today's goal: ${kcalText(goal)} kcal.",
            false,
        )
        1 -> {
            val day = off.first()
            val name = DAY_NAMES.getOrElse(DAY_LABELS.indexOf(day.label)) { day.label }
            Nudge(
                NudgeLevel.CALM, "One day $way",
                "$name went ${kcalText(day.excess)} $way. Easy to make back.",
                "$dailyCap, and the week still lands on plan.",
                false,
            )
        }
        2 -> Nudge(
            NudgeLevel.FIRM, "Second day $way",
            "Your week is slipping.",
            "You're ${kcalText(excess)} $way plan. $dailyCap$ending.",
            false,
        )
        else -> Nudge(
            NudgeLevel.PICKY, "${counted(off.size, "day")} $way",
            "This plan isn't working for you right now.",
            "${kcalText(excess)} $way in ${counted(off.size, "day")}${course?.let { ". Even back on plan, the week ends at $it" }.orEmpty()}. A plan you can keep beats a plan you break.",
            true,
        )
    }
}

/** The plan in words for the goal sheet: what the pace costs a day and what it means, from a burn of [burn]. */
fun planMath(burn: Int, direction: GoalDirection, pace: Double, unit: WeightUnit): String? {
    if (direction == GoalDirection.MAINTAIN || pace <= 0) return null
    val daily = roundKcal(pace * KCAL_PER_KG / 7)
    val way = if (direction == GoalDirection.LOSE) "less" else "more"
    val verb = if (direction == GoalDirection.LOSE) "Losing" else "Gaining"
    return "$verb 1 kg takes about ${kcalText(KCAL_PER_KG.toInt())} kcal. ${bodyText(pace, unit)} a week is ${kcalText(daily)} kcal a day $way than you burn (${kcalText(burn)})."
}

/** A pace this fast or faster, in kilograms a week, is hard to keep up while training. */
const val HARD_PACE = 0.75

/** The warning for a hard pace, or null. */
fun paceWarning(direction: GoalDirection, pace: Double): String? =
    if (direction == GoalDirection.LOSE && pace >= HARD_PACE) "Hard to keep up, and your training may suffer. Most people stay with 0.5 kg a week." else null
