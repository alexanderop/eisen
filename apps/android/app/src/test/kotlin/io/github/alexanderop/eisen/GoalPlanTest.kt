package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Tone
import io.github.alexanderop.eisen.app.elm.UiEvent
import io.github.alexanderop.eisen.app.elm.goalPlan
import io.github.alexanderop.eisen.app.elm.goalReport
import io.github.alexanderop.eisen.app.elm.paceText
import io.github.alexanderop.eisen.app.elm.weightChart
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodGoal
import io.github.alexanderop.eisen.feature.food.GoalDirection
import io.github.alexanderop.eisen.feature.food.PaceZone
import io.github.alexanderop.eisen.feature.food.TrendDay
import io.github.alexanderop.eisen.feature.food.WeightEntry
import io.github.alexanderop.eisen.feature.food.WeightGoal
import io.github.alexanderop.eisen.feature.food.WeightTarget
import io.github.alexanderop.eisen.feature.food.carbsAndFatFor
import io.github.alexanderop.eisen.feature.food.earliestDay
import io.github.alexanderop.eisen.feature.food.forecastDay
import io.github.alexanderop.eisen.feature.food.plusDays
import io.github.alexanderop.eisen.feature.food.recentPace
import io.github.alexanderop.eisen.feature.food.zoneOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** The goal sheet's verdict (pace, zone, calories) and the goal on Progress (forecast, why, two ways back). */
class GoalPlanTest {
    /** Saturday 2026-12-19; June 19, 2027 is 182 days later. */
    private val today = "2026-12-19"
    private val june = "2027-06-19"

    private fun at(day: String): Long = LocalDate.parse(day).atTime(10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun days(from: String, through: String): List<String> = generateSequence(from) { plusDays(it, 1) }.takeWhile { it <= through }.toList()

    private fun eaten(day: String, kcal: Int) = FoodEntry("$day-$kcal", name = "Food", kcal = kcal, at = 0, day = day)

    /** 108.4 kg every morning since November 1 and [kcal] eaten every day up to yesterday: the lifter burns [kcal]. */
    private fun steady(kcal: Int = 2_750): AppState = freshState(WeightUnit.KG).copy(
        weights = days("2026-11-01", today).map { WeightEntry(it, 108.4, 0) },
        foodLog = days("2026-11-01", plusDays(today, -1)).map { eaten(it, kcal) },
    )

    private fun model(state: AppState, day: String = today) = Model(state, now = at(day))

    @Test fun `a pace has a zone by its share of the body weight, gaining with half the room of losing`() {
        assertEquals(PaceZone.EASY, zoneOf(GoalDirection.LOSE, 0.5, 100.0))
        assertEquals(PaceZone.FIRM, zoneOf(GoalDirection.LOSE, 0.51, 100.0))
        assertEquals(PaceZone.FIRM, zoneOf(GoalDirection.LOSE, 1.0, 100.0))
        assertEquals(PaceZone.TOO_FAST, zoneOf(GoalDirection.LOSE, 1.01, 100.0))
        // 1 % of 150 kg is 1.5 kg, but no plan goes past a kilogram a week.
        assertEquals(PaceZone.TOO_FAST, zoneOf(GoalDirection.LOSE, 1.2, 150.0))
        assertEquals(PaceZone.EASY, zoneOf(GoalDirection.GAIN, 0.25, 100.0))
        assertEquals(PaceZone.FIRM, zoneOf(GoalDirection.GAIN, 0.5, 100.0))
        assertEquals(PaceZone.TOO_FAST, zoneOf(GoalDirection.GAIN, 0.51, 100.0))
    }

    @Test fun `the earliest day is the first that is not too fast, and no day past ten years`() {
        assertEquals("2027-02-16", earliestDay(today, -8.4, 1.0))
        assertNull(earliestDay(today, -8.4, 0.0))
        assertNull(earliestDay(today, -400.0, 0.1))
    }

    @Test fun `the forecast takes the trend's pace of the last four weeks, or none when it goes the other way`() {
        val trend = days("2026-11-01", today).mapIndexed { i, day -> TrendDay(day, 110.0 - i * 0.05, null) }
        assertEquals(-0.35, recentPace(trend, today)!!, 1e-9)
        assertNull(recentPace(trend.take(10), trend[9].day))
        assertEquals("2027-01-02", forecastDay(108.0, 107.0, -0.5, today))
        assertNull(forecastDay(108.0, 107.0, 0.2, today))
        assertNull(forecastDay(108.0, 107.0, -0.01, today))
        assertEquals(today, forecastDay(108.0, 108.01, -0.35, today))
    }

    @Test fun `100 kg in six months is comfortable, and the sheet says what to eat`() {
        val plan = goalPlan(model(steady()), 100.0, june)
        assertEquals("−0.32 kg a week", plan.pace)
        assertEquals("0.3% of your weight", plan.share)
        assertEquals(listOf("Comfortable", "Ambitious", "Too fast"), plan.zones)
        assertEquals(PaceZone.EASY, plan.zone)
        assertEquals("Easy to hold for months, and it keeps your strength.", plan.why)
        assertEquals("You burn about 2,750 kcal a day", plan.burn)
        assertEquals("Eat about 2,400 kcal a day", plan.eat)
        assertEquals("350 kcal under what you burn", plan.gap)
        assertEquals("Save goal · eat 2,400 kcal", plan.save)
        assertEquals(2_400, plan.kcal)
        assertNull(plan.earliest)
        assertEquals("−0.32 kg a week. 0.3% of your weight. Comfortable. Easy to hold for months, and it keeps your strength. You burn about 2,750 kcal a day. Eat about 2,400 kcal a day. 350 kcal under what you burn.", plan.label)
    }

    @Test fun `in three months it is ambitious, in six weeks too fast, and the sheet offers the first day that is not`() {
        val firm = goalPlan(model(steady()), 100.0, "2027-03-19")
        assertEquals(PaceZone.FIRM, firm.zone)
        assertEquals("Ambitious", firm.verdict)
        assertNotNull(firm.save)

        val fast = goalPlan(model(steady()), 100.0, "2027-01-30")
        assertEquals(PaceZone.TOO_FAST, fast.zone)
        assertEquals("Over 1% of your weight a week costs muscle. Pick a later day.", fast.why)
        assertNull(fast.save)
        assertNull(fast.kcal)
        assertNull(fast.eat)
        assertEquals("2027-02-16", fast.earliest)
        assertEquals("Move the day to Feb 16, 2027", fast.move)
        // The day it offers is one the sheet lets save.
        assertEquals(PaceZone.FIRM, goalPlan(model(steady()), 100.0, fast.earliest!!).zone)
    }

    @Test fun `a pace that takes the calories under 1,200 is too fast however small its share`() {
        val low = goalPlan(model(steady(kcal = 1_800)), 100.0, "2027-03-19")
        assertEquals(PaceZone.TOO_FAST, low.zone)
        assertEquals("This needs under 1,200 kcal a day. Pick a later day.", low.why)
        assertNull(low.save)
        assertEquals("2027-04-06", low.earliest)
        assertEquals(1_200, goalPlan(model(steady(kcal = 1_800)), 100.0, low.earliest!!).kcal)
    }

    @Test fun `a pace too fast for both the body and the calories says the body first`() {
        assertEquals("Over 1% of your weight a week costs muscle. Pick a later day.", goalPlan(model(steady(kcal = 1_800)), 100.0, "2027-01-30").why)
    }

    @Test fun `a goal set today waits two weeks before it judges anything`() {
        val set = Step(model(steady().copy(foodGoal = FoodGoal(2_400)))).send(Msg.Weight.SetTarget(100.0, june), now = at(today))
        val report = goalReport(set.model)!!
        assertEquals("Just started", report.status)
        assertEquals("From Jan 2, 2027", report.forecast)
        assertEquals("The forecast needs two weeks of your new plan.", report.forecastNote)
        assertTrue(report.reasons.isEmpty())
        assertNull(report.keep)
        assertNull(report.move)
        assertTrue(weightChart(set.model, null)!!.forecast.isEmpty())
        // The plan is drawn from today on, at the range the screen opens with too.
        assertEquals(2, weightChart(set.model, 90)!!.plan.size)
        assertEquals(set.state, Step(set.model).send(Msg.Weight.MoveDay, now = at(today)).state)
    }

    @Test fun `gaining has its own names, and calories over what the lifter burns`() {
        val plan = goalPlan(model(steady()), 112.0, june)
        assertEquals(listOf("Lean gain", "Fast gain", "Mostly fat"), plan.zones)
        assertEquals("Lean gain", plan.verdict)
        assertEquals("Eat about 2,900 kcal a day", plan.eat)
        assertEquals("150 kcal over what you burn", plan.gap)
        assertEquals("Mostly fat", goalPlan(model(steady()), 116.0, "2027-03-19").verdict)
    }

    @Test fun `before the burn is known the sheet saves the goal without calories`() {
        val learning = freshState(WeightUnit.KG).copy(weights = days("2026-12-01", today).map { WeightEntry(it, 108.4, 0) })
        val plan = goalPlan(model(learning), 100.0, june)
        assertEquals("Comfortable", plan.verdict)
        assertTrue(plan.burn!!.startsWith("Learning what you burn: 0 of 14 days"))
        assertNull(plan.eat)
        assertEquals("Save goal", plan.save)
        val saved = Step(model(learning)).send(Msg.Weight.SetTarget(100.0, june), now = at(today))
        assertEquals(learning.foodGoal, saved.state.foodGoal)
        assertNull(saved.state.weightGoal.target!!.burn)
    }

    @Test fun `Save sets the target, the pace and the calorie goal the sheet showed, and keeps the burn of the day`() {
        val start = steady().copy(foodGoal = FoodGoal(2_600, 180, 250, 70))
        val saved = Step(model(start)).send(Msg.Weight.OpenTarget, now = at(today)).send(Msg.Weight.SetTarget(100.0, june), now = at(today))
        assertEquals(WeightTarget(100.0, june, today, 108.4, 2_750), saved.state.weightGoal.target)
        assertEquals(GoalDirection.LOSE to 0.32, saved.state.weightGoal.direction to saved.state.weightGoal.pace)
        assertEquals(2_400, saved.state.foodGoal.kcal)
        assertEquals(180, saved.state.foodGoal.protein)
        // Carbs and fat that were set are filled from the rest again.
        assertEquals(carbsAndFatFor(2_400, 180)!!.first, saved.state.foodGoal.carbs)
        assertEquals(listOf("Goal: 100 kg by Jun 19, 2027 · 2,400 kcal a day"), saved.uiEvents.filterIsInstance<UiEvent.Snackbar>().map { it.text })
        assertEquals(saved.state.weightGoal, (loadState(encodeState(saved.state)) as Loaded.Ok).state.weightGoal)
        // A goal from before the burn was kept reads the same.
        assertFalse(encodeState(freshState(WeightUnit.KG).copy(weightGoal = WeightGoal(target = WeightTarget(100.0, june, today)))).contains("\"burn\""))
    }

    @Test fun `pace texts keep two decimals and their sign`() {
        assertEquals("−0.45 kg a week", paceText(-0.45, WeightUnit.KG))
        assertEquals("+0.2 kg a week", paceText(0.2, WeightUnit.KG))
        assertEquals("0 kg a week", paceText(0.001, WeightUnit.KG))
    }

    // The goal on Progress

    /** Eight weeks after the goal was set: weights falling [perWeek] kg a week since, [kcal] eaten a day. */
    private val later = "2027-02-13"

    private fun weeksOn(perWeek: Double, kcal: Int, weights: (String) -> Boolean = { true }): AppState {
        val before = days("2026-11-01", today).map { WeightEntry(it, 108.4, 0) }
        val after = days(plusDays(today, 1), later).mapIndexed { i, day -> WeightEntry(day, 108.4 - (i + 1) * perWeek / 7, 0) }.filter { weights(it.day) }
        return freshState(WeightUnit.KG).copy(
            weights = before + after,
            foodLog = days("2026-11-01", plusDays(today, -1)).map { eaten(it, 2_750) } + days(today, plusDays(later, -1)).map { eaten(it, kcal) },
            foodGoal = FoodGoal(2_400),
            weightGoal = WeightGoal(GoalDirection.LOSE, 0.32, target = WeightTarget(100.0, june, today, 108.4, 2_750)),
        )
    }

    @Test fun `a goal that falls behind says when it gets there, why, and offers two ways back`() {
        val behind = model(weeksOn(perWeek = 0.15, kcal = 2_460), later)
        val report = goalReport(behind)!!
        assertEquals("100 kg by Jun 19", report.title)
        assertTrue(report.status, report.status.endsWith("behind plan"))
        assertEquals(Tone.WARN, report.tone)
        assertEquals("At your pace of the last 4 weeks", report.forecastHead)
        assertTrue(report.forecastNote!!, report.forecastNote!!.startsWith("About "))
        assertTrue(report.forecastNote!!, report.forecastNote!!.contains("weeks after Jun 19"))
        assertEquals("Why you are behind", report.whyHead)
        val food = report.reasons.first()
        assertEquals("+60 kcal", food.tag)
        assertEquals("You ate over your target", food.title)
        assertEquals("2,460 eaten, 2,400 planned. About 0.05 kg a week.", food.detail)
        assertFalse(food.good)
        assertEquals("Your logging is solid", report.reasons.last().title)
        assertNotNull(report.keep)
        assertNotNull(report.move)
        assertTrue(report.move!!.title, report.move!!.title.startsWith("Move the day to "))
        assertEquals("Keep eating as now, about 2,460 kcal.", report.move!!.detail)

        // Keep the day: its calories become the goal.
        val kept = Step(behind).send(Msg.Weight.CatchUp, now = at(later))
        assertEquals(report.catchUpKcal, kept.state.foodGoal.kcal)
        assertEquals(june, kept.state.weightGoal.target!!.day)
        // Move the day: the forecast's day becomes the goal's, the calories stay.
        val moved = Step(behind).send(Msg.Weight.MoveDay, now = at(later))
        assertEquals(report.moveTo, moved.state.weightGoal.target!!.day)
        assertEquals(2_400, moved.state.foodGoal.kcal)
        assertEquals(today, moved.state.weightGoal.target!!.since)

        // The chart draws the plan dashed to June 19 and the forecast from today.
        val chart = weightChart(behind, null)!!
        assertEquals(2, chart.plan.size)
        assertEquals(100.0, chart.plan.last().second, 0.0)
        assertEquals(2, chart.forecast.size)
        assertTrue(chart.forecast.last().second > 100.0)
    }

    @Test fun `a goal on plan says what works and offers nothing`() {
        val report = goalReport(model(weeksOn(perWeek = 0.45, kcal = 2_400), later))!!
        assertEquals(Tone.GOOD, report.tone)
        assertEquals("What is working", report.whyHead)
        assertEquals("You eat what you planned", report.reasons.first().title)
        assertNull(report.keep)
        assertNull(report.move)
        assertNull(report.catchUpKcal)
        // Nothing to take back, nothing changes.
        val step = Step(model(weeksOn(perWeek = 0.45, kcal = 2_400), later))
        assertEquals(step.state, step.send(Msg.Weight.CatchUp, now = at(later)).state)
        assertEquals(step.state, step.send(Msg.Weight.MoveDay, now = at(later)).state)
    }

    @Test fun `with too few weights the forecast waits and says what is missing`() {
        val few = weeksOn(perWeek = 0.3, kcal = 2_400) { it <= "2027-01-23" || it in listOf("2027-01-30", "2027-02-06", "2027-02-10") }
        val report = goalReport(model(few, later))!!
        assertEquals("Trend is unsure", report.status)
        assertEquals(Tone.UNSURE, report.tone)
        assertEquals("Not yet", report.forecast)
        assertEquals("Needs 6 weights in the last 3 weeks. You have 3.", report.forecastNote)
        assertEquals("Why there is no forecast", report.whyHead)
        assertEquals(listOf("3 of 6", "Kept"), report.reasons.map { it.tag })
        assertTrue(report.logToday)
        assertNull(report.keep)
        assertTrue(weightChart(model(few, later), null)!!.forecast.isEmpty())
    }
}
