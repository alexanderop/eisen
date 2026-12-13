package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Tab
import io.github.alexanderop.eisen.app.elm.UiEvent
import io.github.alexanderop.eisen.app.elm.targetCard
import io.github.alexanderop.eisen.app.elm.targetNote
import io.github.alexanderop.eisen.app.elm.targetSheetView
import io.github.alexanderop.eisen.app.elm.weightCard
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.GoalDirection
import io.github.alexanderop.eisen.feature.food.MAX_BODY_KG
import io.github.alexanderop.eisen.feature.food.TrendDay
import io.github.alexanderop.eisen.feature.food.WeightEntry
import io.github.alexanderop.eisen.feature.food.WeightGoal
import io.github.alexanderop.eisen.feature.food.WeightTarget
import io.github.alexanderop.eisen.feature.food.paceFor
import io.github.alexanderop.eisen.feature.food.plusDays
import io.github.alexanderop.eisen.feature.food.targetProgress
import io.github.alexanderop.eisen.feature.food.targetWithin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** The weight to reach by a day: its arithmetic, every Msg of it through `update`, and what the screens read. */
class WeightTargetTest {
    /** Thursday 2026-11-26. March 16, 2027 is 110 days later; January 20 is half of the way there. */
    private val thursday = "2026-11-26"
    private val march = "2027-03-16"
    private val halfway = "2027-01-20"

    private fun at(day: String): Long = LocalDate.parse(day).atTime(10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun stepAt(state: AppState, day: String = thursday) = Step(Model(state, now = at(day)))

    private fun Step.on(msg: Msg, day: String = thursday) = send(msg, now = at(day))

    /** 100 kg every morning from November 1 to [last]: the trend is 100 kg. */
    private fun steady(last: String = thursday): AppState =
        freshState(WeightUnit.KG).copy(weights = generateSequence("2026-11-01") { plusDays(it, 1) }.takeWhile { it <= last }.map { WeightEntry(it, 100.0, 0) }.toList())

    @Test fun `the pace to a target is its distance over the weeks left`() {
        assertEquals(GoalDirection.GAIN to 0.5, paceFor(100.0, 105.0, 70))
        assertEquals(GoalDirection.LOSE to 1.0, paceFor(100.0, 90.0, 70))
        assertEquals(GoalDirection.MAINTAIN to 0.0, paceFor(100.0, 100.02, 70))
        assertEquals(GoalDirection.MAINTAIN to 0.0, paceFor(100.0, 105.0, 0))
    }

    @Test fun `progress is the share of the way the trend came, against a straight line to the day`() {
        val target = WeightTarget(110.0, march, thursday)
        val trend = listOf(TrendDay(thursday, 100.0, 100.0), TrendDay(halfway, 104.0, 104.0))
        val progress = targetProgress(target, trend, halfway)!!
        assertEquals(100.0, progress.startKg, 0.0)
        assertEquals(0.4, progress.fraction, 1e-9)
        assertEquals(6.0, progress.leftKg, 1e-9)
        assertEquals(55, progress.daysLeft)
        assertEquals(105.0, progress.lineKg, 1e-9)
        assertEquals(6.0 / 55 * 7, progress.perWeek!!, 1e-9)
        assertFalse(progress.reached)
        // A trend that went the other way is no progress, not less than none.
        assertEquals(0.0, targetProgress(target, listOf(TrendDay(thursday, 100.0, 100.0), TrendDay(halfway, 98.0, 98.0)), halfway)!!.fraction, 0.0)
        // No weight yet: nothing to measure.
        assertNull(targetProgress(target, emptyList(), halfway))
        // The first weight came after the target was chosen: it is the start.
        assertEquals(101.0, targetProgress(target, listOf(TrendDay(halfway, 101.0, 101.0)), halfway)!!.startKg, 0.0)
        // The trend the target was chosen at is the start, whatever the log says of that day now.
        assertEquals(0.5, targetProgress(target.copy(from = 98.0), trend, halfway)!!.fraction, 1e-9)
    }

    @Test fun `a target is reached once the trend is there, whichever way it lies, and after its day nothing is asked`() {
        val lose = WeightTarget(95.0, march, thursday)
        val there = targetProgress(lose, listOf(TrendDay(thursday, 100.0, 100.0), TrendDay(halfway, 94.98, 94.9)), halfway)!!
        assertTrue(there.reached)
        assertEquals(1.0, there.fraction, 0.0)
        assertNull(there.perWeek)
        val past = targetProgress(lose, listOf(TrendDay(thursday, 100.0, 100.0), TrendDay("2027-03-20", 97.0, 97.0)), "2027-03-20")!!
        assertFalse(past.reached)
        assertEquals(-4, past.daysLeft)
        assertEquals(95.0, past.lineKg, 0.0)
        assertNull(past.perWeek)
        assertEquals(0.6, past.fraction, 1e-9)
        // A target at the weight of the start: reached while the trend stays near it.
        val keep = WeightTarget(100.0, march, thursday)
        assertTrue(targetProgress(keep, listOf(TrendDay(thursday, 100.0, 100.0), TrendDay(halfway, 100.3, 100.3)), halfway)!!.reached)
        assertFalse(targetProgress(keep, listOf(TrendDay(thursday, 100.0, 100.0), TrendDay(halfway, 101.0, 101.0)), halfway)!!.reached)
    }

    @Test fun `a target from a file is kept in its limits or dropped`() {
        assertEquals(WeightTarget(MAX_BODY_KG, march, thursday, MAX_BODY_KG), targetWithin(WeightTarget(1e9, march, thursday, 1e9)))
        assertEquals(WeightTarget(110.0, "2036-12-03", thursday), targetWithin(WeightTarget(110.0, "9999-01-01", thursday)))
        assertNull(targetWithin(WeightTarget(110.0, "soon", thursday)))
        assertNull(targetWithin(WeightTarget(110.0, march, "then")))
        assertNull(targetWithin(WeightTarget(110.0, thursday, thursday)))
    }

    @Test fun `the sheet opens from Progress, and closes by Close, Back and another tab`() {
        val progress = stepAt(steady()).on(Msg.Nav.SelectTab(Tab.HISTORY))
        val open = progress.on(Msg.Weight.OpenTarget)
        assertTrue(open.model.weight.target)
        assertSame(open.model, open.on(Msg.Weight.OpenTarget).model)
        assertFalse(open.on(Msg.Weight.CloseTarget).model.weight.target)
        assertFalse(open.on(Msg.Nav.Back).model.weight.target)
        assertEquals(Tab.HISTORY, open.on(Msg.Nav.Back).model.nav.tab)
        assertFalse(open.on(Msg.Nav.SelectTab(Tab.FOOD)).model.weight.target)
        assertIgnored(progress, Msg.Weight.CloseTarget)
        // Not over the weight sheet.
        assertFalse(progress.on(Msg.Weight.Open()).on(Msg.Weight.OpenTarget).model.weight.target)
    }

    @Test fun `110 kg by March 16 is saved with today as its start, and the pace follows it`() {
        val set = stepAt(steady()).on(Msg.Weight.OpenTarget).on(Msg.Weight.SetTarget(110.0, march))
        assertFalse(set.model.weight.target)
        // 10 kg in 110 days: 0.64 kg a week, under the 1 kg that 1 % of 100 kg allows.
        assertEquals(WeightGoal(GoalDirection.GAIN, 0.64, target = WeightTarget(110.0, march, thursday, 100.0)), set.state.weightGoal)
        assertEquals(listOf("Goal: 110 kg by Mar 16, 2027"), set.uiEvents.filterIsInstance<UiEvent.Snackbar>().map { it.text })
        // It survives the file.
        assertEquals(set.state.weightGoal, (loadState(encodeState(set.state)) as Loaded.Ok).state.weightGoal)

        val card = targetCard(set.model)!!
        assertEquals("110 kg by Mar 16, 2027", card.title)
        assertEquals("0%", card.percent)
        assertEquals("From 100 kg · now 100 kg", card.way)
        assertEquals("10 kg to go · 110 days left", card.left)
        assertEquals("Takes +0.6 kg a week", card.pace)
        assertEquals("On pace", card.line)
        assertEquals("Goal 110 kg by Mar 16, 2027, 0% of the way, From 100 kg, now 100 kg, 10 kg to go, 110 days left, Takes +0.6 kg a week, On pace", card.label)
        assertEquals("Goal 110 kg by Mar 16, 2027 · 0%", weightCard(set.model)!!.goal)

        // A weight logged later that day moves the trend, and that is progress: the start stays where it was.
        val weighed = Step(set.model).on(Msg.Weight.Open()).on(Msg.Weight.SetValue(105.0)).on(Msg.Weight.Save)
        assertEquals("From 100 kg · now 100.5 kg", targetCard(weighed.model)!!.way)
        assertEquals("5%", targetCard(weighed.model)!!.percent)

        // The same target saved again keeps its start; another day starts anew.
        val later = "2026-12-10"
        val again = Step(set.model).on(Msg.Weight.SetTarget(110.0, march), later)
        assertEquals(thursday, again.state.weightGoal.target!!.since)
        assertEquals(later, Step(set.model).on(Msg.Weight.SetTarget(110.0, "2027-04-01"), later).state.weightGoal.target!!.since)
    }

    @Test fun `the card says how far behind a trend that did not move is, and when the goal is reached`() {
        val set = stepAt(steady()).on(Msg.Weight.SetTarget(110.0, march))
        val still = targetCard(Model(set.state.copy(weights = steady(halfway).weights), now = at(halfway)))!!
        assertEquals("110 kg by Mar 16", still.title)
        assertEquals("0%", still.percent)
        assertEquals("10 kg to go · 55 days left", still.left)
        assertEquals("Takes +1.3 kg a week", still.pace)
        assertEquals("5 kg behind pace", still.line)

        val lose = stepAt(steady()).on(Msg.Weight.SetTarget(99.5, march))
        assertEquals(GoalDirection.LOSE, lose.state.weightGoal.direction)
        // Weeks at 99 kg bring the trend under 99.5.
        val down = steady().weights + generateSequence(plusDays(thursday, 1)) { plusDays(it, 1) }.takeWhile { it <= halfway }.map { WeightEntry(it, 99.0, 0) }
        val reached = targetCard(Model(lose.state.copy(weights = down), now = at(halfway)))!!
        assertEquals("100%", reached.percent)
        assertEquals("Reached", reached.left)
        assertNull(reached.pace)
        assertNull(reached.line)
    }

    @Test fun `a pace faster than a goal may be is cut to the most, and without a weight it stays`() {
        // 20 kg in 110 days would be 1.27 kg a week.
        val fast = stepAt(steady()).on(Msg.Weight.SetTarget(120.0, march))
        assertEquals(GoalDirection.GAIN to 1.0, fast.state.weightGoal.direction to fast.state.weightGoal.pace)
        assertEquals("That takes 1.3 kg a week from your trend of 100 kg. Your pace becomes Gain at the most, 1 kg a week.", targetNote(stepAt(steady()).model, 120.0, march))
        assertEquals("That takes 0.6 kg a week from your trend of 100 kg. Your pace becomes Gain 0.6 kg a week.", targetNote(stepAt(steady()).model, 110.0, march))
        assertEquals("Your trend is 100 kg: you are there. Your pace becomes Maintain.", targetNote(stepAt(steady()).model, 100.0, march))

        val before = freshState(WeightUnit.KG).copy(weightGoal = WeightGoal(GoalDirection.LOSE, 0.5))
        val unweighed = stepAt(before).on(Msg.Weight.SetTarget(110.0, march))
        assertEquals(WeightGoal(GoalDirection.LOSE, 0.5, target = WeightTarget(110.0, march, thursday)), unweighed.state.weightGoal)
        assertEquals("Log a weight to see the pace this takes.", targetNote(stepAt(before).model, 110.0, march))
        val card = targetCard(unweighed.model)!!
        assertNull(card.fraction)
        // The first weight after is the start.
        val first = Step(unweighed.model).on(Msg.Weight.Open(), "2026-11-28").on(Msg.Weight.SetValue(104.0), "2026-11-28").on(Msg.Weight.Save, "2026-11-28")
        assertEquals("From 104 kg · now 104 kg", targetCard(first.model)!!.way)
        assertEquals("Goal 110 kg by Mar 16, 2027. Log a weight to see your progress.", card.label)
    }

    @Test fun `a day that is not to come, a number that is none and pounds`() {
        val open = stepAt(steady()).on(Msg.Weight.OpenTarget)
        for (msg in listOf(Msg.Weight.SetTarget(110.0, thursday), Msg.Weight.SetTarget(110.0, "2026-01-01"), Msg.Weight.SetTarget(110.0, "soon"), Msg.Weight.SetTarget(Double.NaN, march))) {
            val after = open.on(msg)
            assertNull("$msg", after.state.weightGoal.target)
            assertSame(open.state, after.state)
            assertFalse(after.model.weight.target)
        }
        val pounds = stepAt(steady().let { it.copy(settings = it.settings.copy(unit = WeightUnit.LB)) }).on(Msg.Weight.SetTarget(242.5, march))
        assertEquals(109.996, pounds.state.weightGoal.target!!.kg, 0.001)
        assertEquals("242.5 lb by Mar 16, 2027", targetCard(pounds.model)!!.title)
    }

    @Test fun `the sheet starts at the trend and twelve weeks out, or at the goal there is, and Remove takes it away`() {
        val fresh = targetSheetView(stepAt(steady()).model)
        assertEquals(100.0, fresh.value, 0.0)
        assertEquals("2027-02-18", fresh.day)
        assertEquals("2026-11-27", fresh.firstDay)
        assertFalse(fresh.hasTarget)
        assertEquals(80.0, targetSheetView(stepAt(freshState(WeightUnit.KG)).model).value, 0.0)

        val set = stepAt(steady()).on(Msg.Weight.SetTarget(110.0, march))
        val view = targetSheetView(set.model)
        assertEquals(110.0 to march, view.value to view.day)
        assertTrue(view.hasTarget)
        // Past its day the sheet offers a new day, at the weight of the goal no more.
        assertEquals("2027-06-23", targetSheetView(Model(set.state, now = at("2027-03-31"))).day)

        val removed = Step(set.model).on(Msg.Weight.OpenTarget).on(Msg.Weight.ClearTarget)
        assertNull(removed.state.weightGoal.target)
        assertFalse(removed.model.weight.target)
        // The pace stays.
        assertEquals(GoalDirection.GAIN to 0.64, removed.state.weightGoal.direction to removed.state.weightGoal.pace)
        assertNull(targetCard(removed.model))
        assertSame(removed.state, removed.on(Msg.Weight.ClearTarget).state)
    }

    @Test fun `the goal sheet of the Food tab keeps the target`() {
        val set = stepAt(steady()).on(Msg.Weight.SetTarget(110.0, march))
        val saved = Step(set.model).on(Msg.Food.Open).on(Msg.Food.OpenGoal).on(Msg.Food.SaveGoal(2_400, 160, 0, 0, WeightGoal(GoalDirection.GAIN, 0.3)))
        assertEquals(WeightGoal(GoalDirection.GAIN, 0.3, target = WeightTarget(110.0, march, thursday, 100.0)), saved.state.weightGoal)
    }
}
