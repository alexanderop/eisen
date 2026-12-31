package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.*
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** More or less to eat for one day, evened out by the five after it. */
class ExtraTodayTest {
    /** Tuesday, 24 November 2026. */
    private val tuesday = "2026-11-24"
    private fun at(day: String) = LocalDate.parse(day).atTime(18, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun day(after: Int) = plusDays(tuesday, after.toLong())
    private fun eaten(day: String, kcal: Int) = FoodEntry("e-$day", name = "Food", kcal = kcal, day = day, at = at(day))

    private val state = freshState(WeightUnit.KG).copy(
        foodGoal = FoodGoal(2150, 160, 230, 65), weightGoal = WeightGoal(GoalDirection.LOSE, 0.5),
        activitySessions = listOf(ActivitySession("run", at(tuesday), ActivityRoutine("Run", listOf(ActivityBlock("Running", 60))))),
    )
    private fun step(state: AppState = this.state, day: String = tuesday) = Step(Model(state, now = at(day), zone = ZoneOffset.UTC))
    private fun Step.extra(kcal: Int, day: String = tuesday) = send(Msg.Food.SetExtra(kcal), at(day))
    private fun Step.goals(days: IntRange) = days.map { goalOfDay(state, day(it)).first }

    @Test fun theNextFiveDaysEvenOutTodaysExtra() {
        val more = step().extra(500)
        assertEquals(listOf(2150, 2650, 2050, 2050, 2050, 2050, 2050, 2150), more.goals(-1..6))
        assertEquals(state.foodGoal, more.state.foodGoal)
        assertEquals(state.goalMarks, more.state.goalMarks)
        val less = step().extra(-300)
        assertEquals(listOf(1850, 2210, 2210, 2210, 2210, 2210, 2150), less.goals(0..6))
        assertEquals(state, more.extra(0).state)
    }

    @Test fun extrasOnSeveralDaysAddUpAndTheTotalStays() {
        val both = step().extra(500).extra(500, day(1))
        assertEquals(listOf(2650, 2550, 1950, 1950, 1950, 1950, 2050, 2150), both.goals(0..7))
        assertEquals(2150 * 8, both.goals(0..7).sumOf { it ?: 0 })
        // The day before keeps what it got: only today changes.
        assertEquals(mapOf(tuesday to 500), both.extra(0, day(1)).state.goalExtras)
    }

    @Test fun carbsCarryTheChangeAndProteinAndFatStay() {
        val more = step().extra(500)
        assertEquals(FoodGoal(2650, 160, 355, 65), foodToday(more.model).goal)
        assertEquals(FoodGoal(2050, 160, 205, 65), foodDay(more.model, day(1)).goal)
    }

    @Test fun aDayGivenMoreDoesNotCountItsWorkoutTwice() {
        val run = CalorieSession.Activity("run")
        val logged = step().send(Msg.Activities.SetCalories(run, 600, true), at(tuesday))
        assertEquals(2750, goalOfDay(logged.state, tuesday).first)
        val more = logged.extra(500)
        assertEquals(2650, goalOfDay(more.state, tuesday).first)
        assertEquals(0, foodToday(more.model).bonus)
        assertEquals(emptyList<CalorieLog>(), bonusLogs(more.model, tuesday))
        assertEquals(2650, calorieLog(more.model, run)?.preview(900, true))
        // Back to the usual day, or less to eat: the workout counts again.
        assertEquals(2750, goalOfDay(more.extra(0).state, tuesday).first)
        assertEquals(2450, goalOfDay(more.extra(-300).state, tuesday).first)
    }

    @Test fun noDayGoesUnderItsFloorAndTheChoiceSaysSo() {
        val once = step().extra(500)
        assertNull(extraToday(once.model)?.floor)
        var heavy = step()
        for (i in 0..3) heavy = heavy.extra(1000, day(i))
        assertEquals(1610, goalOfDay(heavy.state, day(4)).first)
        assertEquals(1610, extraToday(heavy.model)?.floor)
        // A low goal leaves little to take away, and none at all under the minimum.
        val low = step(state.copy(foodGoal = FoodGoal(1300)))
        assertEquals(1200, goalOfDay(low.extra(-300).state, tuesday).first)
        val least = step(state.copy(foodGoal = FoodGoal(1000)))
        assertSame(least.state, least.extra(-300).state)
        assertEquals(1000, goalOfDay(least.extra(500).state, day(1)).first)
    }

    @Test fun withoutAGoalThereIsNothingToGive() {
        val none = step(state.copy(foodGoal = FoodGoal()))
        assertNull(extraToday(none.model))
        assertSame(none.state, none.extra(500).state)
    }

    @Test fun aBackupKeepsRealExtrasAndDropsTheRest() {
        val more = step().extra(500)
        assertEquals(more.state, decodeState(backupJson(more.state)))
        assertFalse(backupJson(state).contains("goalExtras"))
        val bad = state.copy(goalExtras = mapOf("not a day" to 500, tuesday to Int.MAX_VALUE, day(1) to Int.MIN_VALUE, day(2) to 20, day(3) to 330))
        assertEquals(mapOf(tuesday to 1000, day(1) to -500, day(3) to 300), decodeState(encodeState(bad))?.goalExtras)
    }

    @Test fun theDayAndTheWeekAreHeldAgainstTheirOwnGoals() {
        // 2,650 on the day that got 500 more is on plan; 2,150 on the next one is 100 over.
        val food = state.copy(foodLog = listOf(eaten(tuesday, 2650), eaten(day(1), 2150)))
        val next = Model(step(food).extra(500).state, now = at(day(2)), zone = ZoneOffset.UTC)
        assertTrue(onPlan(next.state, tuesday, 2650))
        val week = weekPlan(next)!!
        assertEquals(listOf(day(1)), week.days.filter { it.state == PlanDayState.OFF }.map { it.day })
        // Thursday to Sunday all have 2,050, less a quarter of the 100.
        assertEquals("Stop at 2,030 today and each day until Sunday, and the week still lands on plan.", week.nudge?.text)
    }

    @Test fun theWeeksWordFitsDaysWithDifferentGoals() {
        val over = state.copy(foodLog = listOf(eaten("2026-11-23", 2650)))
        val more = step(over).extra(500)
        assertEquals("Stop at 2,570 today, then stop at 1,970 each day until Sunday, and the week still lands on plan.", weekPlan(more.model)?.nudge?.text)
        // An extra on Monday is evened out until Saturday: Sunday has another goal than the days before it.
        val monday = step(state, "2026-11-23").extra(500, "2026-11-23").state.copy(foodLog = listOf(eaten("2026-11-23", 3250)))
        assertEquals("Stop at 1,950 today, then stay 100 under each day's goal until Sunday, and the week still lands on plan.", weekPlan(step(monday).model)?.nudge?.text)
    }
}
