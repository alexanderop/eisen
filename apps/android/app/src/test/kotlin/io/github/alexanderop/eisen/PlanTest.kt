package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.NudgeLevel
import io.github.alexanderop.eisen.app.elm.PlanDayState
import io.github.alexanderop.eisen.app.elm.PlanFix
import io.github.alexanderop.eisen.app.elm.UiEvent
import io.github.alexanderop.eisen.app.elm.awardsOf
import io.github.alexanderop.eisen.app.elm.goalOfDay
import io.github.alexanderop.eisen.app.elm.planMismatch
import io.github.alexanderop.eisen.app.elm.planXpEarned
import io.github.alexanderop.eisen.app.elm.weekPlan
import io.github.alexanderop.eisen.app.elm.xpOf
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.awards.Xp
import io.github.alexanderop.eisen.feature.food.FIRST_GOAL_DAY
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodGoal
import io.github.alexanderop.eisen.feature.food.GoalDirection
import io.github.alexanderop.eisen.feature.food.GoalMark
import io.github.alexanderop.eisen.feature.food.WeightEntry
import io.github.alexanderop.eisen.feature.food.WeightGoal
import io.github.alexanderop.eisen.feature.food.goalMarksWithin
import io.github.alexanderop.eisen.feature.food.goalOn
import io.github.alexanderop.eisen.feature.food.offPlan
import io.github.alexanderop.eisen.feature.food.planAddsUp
import io.github.alexanderop.eisen.feature.food.plusDays
import io.github.alexanderop.eisen.feature.food.withGoalMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** Staying on plan: the goal kept per day, a plan that does not add up and its ways out, the week's word, XP and medals. */
class PlanTest {

    /** Thursday, 26 November 2026: its week starts on Monday the 23rd. */
    private val thursday = "2026-11-26"

    private fun at(day: String, hour: Int = 10): Long = LocalDate.parse(day).atTime(hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private val now = at(thursday)

    private fun eaten(day: String, kcal: Int) = FoodEntry("e-$day", name = "Food", kcal = kcal, at = at(day, 12), day = day)

    private fun model(state: AppState) = Model(state, now = now, zone = ZoneOffset.UTC)

    /**
     * 80 kg every morning from Nov 1 to Nov 25 and 2,500 kcal on each day from Nov 2 to Nov 22: what the lifter burns is
     * 2,500. A goal of 2,800 kcal while wanting to lose 0.5 kg a week: the plan of the owner, which does not add up.
     */
    private val drifting: AppState = freshState(WeightUnit.KG).copy(
        weights = (0..24).map { WeightEntry(plusDays("2026-11-01", it.toLong()), 80.0, at(plusDays("2026-11-01", it.toLong()), 7)) },
        foodLog = (1..21).map { eaten(plusDays("2026-11-01", it.toLong()), 2_500) },
        foodGoal = FoodGoal(2_800, 160),
        weightGoal = WeightGoal(GoalDirection.LOSE, 0.5, adjust = false),
    )

    // The goal kept per day

    @Test fun `the first change keeps the goal before it, later ones add a day, and a day reads its own goal`() {
        val first = withGoalMark(emptyList(), 2_800 to GoalDirection.LOSE, "2026-11-26", 1_950, GoalDirection.LOSE, 2_500)
        assertEquals(listOf(GoalMark(FIRST_GOAL_DAY, 2_800, GoalDirection.LOSE), GoalMark("2026-11-26", 1_950, GoalDirection.LOSE, 2_500)), first)
        assertEquals(2_800 to GoalDirection.LOSE, goalOn(first, "2026-11-25", 0 to GoalDirection.MAINTAIN))
        assertEquals(1_950 to GoalDirection.LOSE, goalOn(first, "2026-11-26", 0 to GoalDirection.MAINTAIN))
        // Nothing moved: no mark. A second change the same day replaces the first.
        assertEquals(first, withGoalMark(first, 1_950 to GoalDirection.LOSE, "2026-11-27", 1_950, GoalDirection.LOSE, 2_500))
        val again = withGoalMark(first, 1_950 to GoalDirection.LOSE, "2026-11-26", 2_100, GoalDirection.LOSE, 2_500)
        assertEquals(listOf(2_800, 2_100), again.map { it.kcal })
        // Without marks a day reads the goal of now; a goal of 0 is none.
        assertEquals(2_400 to GoalDirection.GAIN, goalOn(emptyList(), "2026-11-01", 2_400 to GoalDirection.GAIN))
        assertEquals(null to GoalDirection.LOSE, goalOn(listOf(GoalMark(FIRST_GOAL_DAY, 0, GoalDirection.LOSE)), "2026-11-01", 2_400 to GoalDirection.GAIN))
    }

    @Test fun `marks from a file are kept in their limits`() {
        val messy = listOf(
            GoalMark("2026-11-26", 99_999, GoalDirection.LOSE, 50),
            GoalMark("not a day", 2_000, GoalDirection.LOSE),
            GoalMark("2026-11-20", 2_000, GoalDirection.GAIN),
            GoalMark("2026-11-26", 1_900, GoalDirection.LOSE),
        )
        assertEquals(listOf(GoalMark("2026-11-20", 2_000, GoalDirection.GAIN), GoalMark("2026-11-26", 1_900, GoalDirection.LOSE)), goalMarksWithin(messy))
        assertEquals(1_000, goalMarksWithin((0 until 1_500).map { GoalMark(plusDays("2020-01-01", it.toLong()), 2_000, GoalDirection.LOSE) }).size)
    }

    @Test fun `off plan is the wrong way past the goal, and a plan adds up when it points the way of the weight goal`() {
        assertFalse(offPlan(2_000, 1_950, GoalDirection.LOSE))
        assertTrue(offPlan(2_001, 1_950, GoalDirection.LOSE))
        assertFalse(offPlan(1_500, 1_950, GoalDirection.LOSE))
        assertTrue(offPlan(2_500, 3_000, GoalDirection.GAIN))
        assertTrue(offPlan(3_000, 2_500, GoalDirection.MAINTAIN))
        assertFalse(offPlan(2_700, 2_500, GoalDirection.MAINTAIN))
        assertFalse(offPlan(5_000, null, GoalDirection.LOSE))
        assertTrue(planAddsUp(1_950, GoalDirection.LOSE, 2_500))
        assertFalse(planAddsUp(2_800, GoalDirection.LOSE, 2_500))
        assertFalse(planAddsUp(2_400, GoalDirection.GAIN, 2_500))
    }

    // A plan that does not add up

    @Test fun `eating 2,800 while burning 2,500 and wanting to lose is caught, with three ways out`() {
        val mismatch = planMismatch(model(drifting))
        assertNotNull(mismatch)
        mismatch!!
        assertEquals(
            "You want to lose 0.5 kg a week, but your goal is 2,800 kcal. You burn about 2,500. Eating 2,800 every day adds about 0.3 kg a week.",
            mismatch.text,
        )
        assertEquals("Switch to 1,950 kcal", mismatch.fixLabel)
        assertEquals("Start slower: 2,250 kcal (0.25 kg a week)", mismatch.slowerLabel)
        assertEquals("Keep 2,800 and change my goal to Gain", mismatch.flipLabel)
        assertEquals(Xp.PLAN, mismatch.xp)
        // A plan that adds up, maintaining, or no goal: nothing to catch.
        assertNull(planMismatch(model(drifting.copy(foodGoal = FoodGoal(2_100)))))
        assertNull(planMismatch(model(drifting.copy(weightGoal = WeightGoal(GoalDirection.MAINTAIN)))))
        assertNull(planMismatch(model(drifting.copy(foodGoal = FoodGoal()))))
    }

    @Test fun `switching fixes the goal, keeps the old one for the days before, and brings the plan's XP once`() {
        val step = Step(model(drifting)).send(Msg.Food.FixPlan(PlanFix.SWITCH), now = now)
        assertEquals(1_950, step.state.foodGoal.kcal)
        assertEquals(listOf(GoalMark(FIRST_GOAL_DAY, 2_800, GoalDirection.LOSE), GoalMark(thursday, 1_950, GoalDirection.LOSE, 2_500)), step.state.goalMarks)
        assertEquals(listOf(UiEvent.Snackbar("Plan: 1,950 kcal a day · +${Xp.PLAN} XP", tag = io.github.alexanderop.eisen.app.elm.WEIGHT_SNACKBAR)), step.uiEvents)
        assertNull(planMismatch(step.model))
        assertTrue(planXpEarned(step.state))
        assertEquals(2_800 to GoalDirection.LOSE, goalOfDay(step.state, "2026-11-25"))
        assertEquals(xpOf(drifting, 0, thursday) + Xp.PLAN, xpOf(step.state, 0, thursday))
        // Fixed, a second tap does nothing.
        assertEquals(step.model, step.send(Msg.Food.FixPlan(PlanFix.SWITCH), now = now).model)
    }

    @Test fun `starting slower takes a quarter kilogram a week, and keeping the goal turns the weight goal to match it`() {
        val slower = Step(model(drifting)).send(Msg.Food.FixPlan(PlanFix.SLOWER), now = now).state
        assertEquals(2_250 to 0.25, slower.foodGoal.kcal to slower.weightGoal.pace)
        val flipped = Step(model(drifting)).send(Msg.Food.FixPlan(PlanFix.FLIP), now = now).state
        assertEquals(2_800, flipped.foodGoal.kcal)
        assertEquals(GoalDirection.GAIN to 0.27, flipped.weightGoal.direction to flipped.weightGoal.pace)
        assertNull(planMismatch(model(flipped)))
    }

    // The week

    /** A goal of 1,950 to lose, with this week's Monday to Wednesday logged as [days]. */
    private fun week(vararg days: Int): AppState = drifting.copy(
        foodGoal = FoodGoal(1_950, 160),
        foodLog = drifting.foodLog + days.mapIndexed { index, kcal -> eaten(plusDays("2026-11-23", index.toLong()), kcal) },
    )

    @Test fun `a week on plan says so, with the XP it brought`() {
        val plan = weekPlan(model(week(1_900, 1_940, 1_880)))!!
        assertEquals(listOf(PlanDayState.ON, PlanDayState.ON, PlanDayState.ON, PlanDayState.TODAY, PlanDayState.TO_COME, PlanDayState.TO_COME, PlanDayState.TO_COME), plan.days.map { it.state })
        assertEquals(NudgeLevel.GOOD, plan.nudge?.level)
        assertEquals("3 days on plan this week. +90 XP so far.", plan.nudge?.title)
    }

    @Test fun `one day over is easy to make back, and says by how much`() {
        val plan = weekPlan(model(week(1_900, 2_300, 1_940)))!!
        assertEquals(NudgeLevel.CALM, plan.nudge?.level)
        assertEquals("Tuesday went 350 over. Easy to make back.", plan.nudge?.title)
        // 350 over spread over Thursday to Sunday: 1,950 − 87.5, to ten.
        assertEquals(1_860, plan.cap)
        assertEquals("Stop at 1,860 today and each day until Sunday, and the week still lands on plan.", plan.nudge?.text)
    }

    @Test fun `the word gets firmer with every day off plan, and the third offers a plan that fits`() {
        val two = weekPlan(model(week(2_450, 2_300, 1_900)))!!
        assertEquals(NudgeLevel.FIRM, two.nudge?.level)
        assertEquals("Your week is slipping.", two.nudge?.title)
        assertTrue(two.nudge!!.text, two.nudge!!.text.startsWith("You're 850 over plan. Stop at 1,740 each day until Sunday, or this week ends at "))
        val three = weekPlan(model(week(2_450, 2_300, 2_700)))!!
        assertEquals(NudgeLevel.PICKY, three.nudge?.level)
        assertEquals("This plan isn't working for you right now.", three.nudge?.title)
        assertTrue(three.nudge!!.changePlan)
        assertFalse(three.onTrack)
        // No calorie goal: no week to hold against it.
        assertNull(weekPlan(model(drifting.copy(foodGoal = FoodGoal()))))
    }

    // XP and medals

    @Test fun `a day on plan earns XP once it is over, against the goal it was logged under`() {
        val base = week(1_900, 1_940, 1_880)
        // Monday to Wednesday on 1,950: three days. Today does not count yet, even on plan.
        val withToday = base.copy(foodLog = base.foodLog + eaten(thursday, 1_500))
        val days = (xpOf(withToday, 0, thursday) - xpOf(drifting.copy(foodGoal = FoodGoal(1_950, 160)), 0, thursday) - 4 * Xp.FOOD_DAY) / Xp.PLAN_DAY
        assertEquals(3L, days)
        // The goal raised to 3,000 from today on leaves those three days judged by 1,950.
        val raised = base.copy(foodGoal = FoodGoal(3_000), goalMarks = listOf(GoalMark(FIRST_GOAL_DAY, 1_950, GoalDirection.LOSE), GoalMark(thursday, 3_000, GoalDirection.LOSE)))
        assertEquals(xpOf(base, 0, thursday), xpOf(raised, 0, thursday))
    }

    @Test fun `a comeback is two days on plan right after a day off, and a plan week counts the week, not every day`() {
        val goal = FoodGoal(1_950)
        val comeback = drifting.copy(foodGoal = goal, foodLog = listOf(eaten("2026-11-20", 3_000), eaten("2026-11-21", 1_900), eaten("2026-11-22", 1_900)))
        val medal = awardsOf(comeback, now, ZoneOffset.UTC).medals.first { it.id == "plan:comeback" }
        assertEquals(at("2026-11-22", 12), medal.earnedAt)
        val notYet = comeback.copy(foodLog = comeback.foodLog.dropLast(1))
        assertNull(awardsOf(notYet, now, ZoneOffset.UTC).medals.first { it.id == "plan:comeback" }.earnedAt)

        // Nov 16 to 22: one day 150 over, six 50 under: the week lands.
        val days = (0..6).map { plusDays("2026-11-16", it.toLong()) }
        val made = drifting.copy(foodGoal = goal, foodLog = days.mapIndexed { i, day -> eaten(day, if (i == 2) 2_100 else 1_900) })
        assertEquals(at("2026-11-22", 12), awardsOf(made, now, ZoneOffset.UTC).medals.first { it.id == "plan:week" }.earnedAt)
        val missed = made.copy(foodLog = made.foodLog.filter { it.day != "2026-11-18" })
        assertNull(awardsOf(missed, now, ZoneOffset.UTC).medals.first { it.id == "plan:week" }.earnedAt)
        val over = made.copy(foodLog = days.map { eaten(it, 2_100) })
        assertNull(awardsOf(over, now, ZoneOffset.UTC).medals.first { it.id == "plan:week" }.earnedAt)
    }
}
