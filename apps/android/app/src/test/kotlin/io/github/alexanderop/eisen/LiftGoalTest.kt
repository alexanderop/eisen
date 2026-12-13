package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.UiEvent
import io.github.alexanderop.eisen.app.elm.liftGoalAhead
import io.github.alexanderop.eisen.app.elm.liftGoalCard
import io.github.alexanderop.eisen.app.elm.liftGoalLine
import io.github.alexanderop.eisen.app.elm.liftGoalNote
import io.github.alexanderop.eisen.app.elm.liftGoalSheetView
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.MAX_WEIGHT
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.wayTo
import io.github.alexanderop.eisen.feature.workout.ExerciseLog
import io.github.alexanderop.eisen.feature.workout.LiftGoal
import io.github.alexanderop.eisen.feature.workout.Workout
import io.github.alexanderop.eisen.feature.workout.bestKg
import io.github.alexanderop.eisen.feature.workout.liftGoalWithin
import io.github.alexanderop.eisen.feature.workout.liftGoalsWithin
import io.github.alexanderop.eisen.feature.workout.liftWay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** A weight to lift by a day: its arithmetic, both Msgs through `update`, and what Progress › Strength reads. */
class LiftGoalTest {
    /** Thursday 2026-11-26. March 16, 2027 is 110 days later; January 20 is half of the way there. */
    private val thursday = "2026-11-26"
    private val march = "2027-03-16"
    private val halfway = "2027-01-20"

    private fun at(day: String): Long = LocalDate.parse(day).atTime(10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun stepAt(state: AppState, day: String = thursday) = Step(Model(state, now = at(day)))

    private fun Step.on(msg: Msg, day: String = thursday) = send(msg, now = at(day))

    /** A bench press of 5×5 at [weight], every rep done unless [sets] says otherwise, on [day]. */
    private fun benched(weight: Double, day: String, sets: List<Int?> = List(5) { 5 }, unit: WeightUnit = WeightUnit.KG) =
        Workout("w-$day", "A", "Workout A", unit, at(day) - 3_600_000, at(day) - 600_000, listOf(ExerciseLog("bench", "Bench Press", Equipment.BARBELL, weight, 5, sets)))

    /** The bench press completed at 100 kg two days ago; the history is newest first. */
    private fun lifter(vararg more: Workout): AppState = freshState(WeightUnit.KG).copy(history = more.toList().sortedByDescending { it.startedAt } + benched(100.0, "2026-11-24"))

    @Test fun `the way to a target is the share done, what is left and where a straight line would be`() {
        val way = wayTo(start = 100.0, now = 104.0, target = 110.0, daysAll = 110, daysGone = 55, near = 0.05)
        assertEquals(0.4, way.fraction, 1e-9)
        assertEquals(6.0, way.left, 1e-9)
        assertEquals(55, way.daysLeft)
        assertEquals(105.0, way.line, 1e-9)
        assertEquals(6.0 / 55 * 7, way.perWeek!!, 1e-9)
        assertFalse(way.reached)
        // Down works the same; past the day nothing is asked for; a number that went the other way is no progress.
        assertTrue(wayTo(100.0, 94.98, 95.0, 110, 55, 0.05).reached)
        assertNull(wayTo(100.0, 104.0, 110.0, 110, 114, 0.05).perWeek)
        assertEquals(110.0, wayTo(100.0, 104.0, 110.0, 110, 114, 0.05).line, 0.0)
        assertEquals(0.0, wayTo(100.0, 98.0, 110.0, 110, 55, 0.05).fraction, 0.0)
        // A target that is the start: reached while the number holds, and no way to divide by.
        assertTrue(wayTo(100.0, 100.3, 100.0, 110, 55, 0.05, hold = 0.5).reached)
        assertEquals(0.0, wayTo(100.0, 101.0, 100.0, 110, 55, 0.05, hold = 0.5).fraction, 0.0)
        assertEquals(110.0, wayTo(100.0, 104.0, 110.0, 0, 0, 0.05).line, 0.0)
    }

    @Test fun `only a workout with every rep done is a best, and a best never falls under the start`() {
        assertEquals(100.0, bestKg(lifter(benched(105.0, "2026-12-01", listOf(5, 5, 5, 5, 4))).history, "bench")!!, 0.0)
        assertEquals(105.0, bestKg(lifter(benched(105.0, "2026-12-01")).history, "bench")!!, 0.0)
        assertNull(bestKg(freshState(WeightUnit.KG).history, "bench"))
        val goal = LiftGoal(110.0, march, thursday, 100.0)
        assertEquals(0.5, liftWay(goal, 105.0, halfway).fraction, 1e-9)
        assertEquals(100.0, liftWay(goal, 90.0, halfway).now, 0.0)
        assertEquals(100.0, liftWay(goal, null, halfway).now, 0.0)
        assertTrue(liftWay(goal, 110.0, halfway).reached)
    }

    @Test fun `a goal from a file is kept in its limits or dropped`() {
        assertEquals(LiftGoal(MAX_WEIGHT, march, thursday, MAX_WEIGHT), liftGoalWithin(LiftGoal(1e9, march, thursday, 1e9)))
        assertEquals(LiftGoal(110.0, "2036-12-03", thursday, 0.0), liftGoalWithin(LiftGoal(110.0, "9999-01-01", thursday, Double.NaN)))
        for (broken in listOf(LiftGoal(110.0, "soon", thursday, 100.0), LiftGoal(110.0, march, "then", 100.0), LiftGoal(110.0, thursday, thursday, 100.0), LiftGoal(0.0, march, thursday, 100.0), LiftGoal(Double.NaN, march, thursday, 100.0))) {
            assertNull("$broken", liftGoalWithin(broken))
        }
        val goal = LiftGoal(110.0, march, thursday, 100.0)
        assertEquals(mapOf("bench" to goal), liftGoalsWithin(mapOf("bench" to goal, "" to goal, "row" to goal.copy(day = "never"))))
    }

    @Test fun `bench press 110 kg by March 16 is saved with the best lift as its start`() {
        val set = stepAt(lifter()).on(Msg.LiftGoals.Set("bench", 110.0, march))
        assertEquals(mapOf("bench" to LiftGoal(110.0, march, thursday, 100.0)), set.state.liftGoals)
        assertEquals(listOf("Goal: Bench Press 110 kg by Mar 16, 2027"), set.uiEvents.filterIsInstance<UiEvent.Snackbar>().map { it.text })
        // It survives the file, and a file without goals says nothing of them.
        assertEquals(set.state.liftGoals, (loadState(encodeState(set.state)) as Loaded.Ok).state.liftGoals)
        assertFalse("liftGoals" in encodeState(lifter()))

        val card = liftGoalCard(set.model, "bench")!!
        assertEquals("110 kg by Mar 16, 2027", card.title)
        assertEquals("0%", card.percent)
        assertEquals("From 100 kg · best 100 kg", card.way)
        assertEquals("10 kg to go · 110 days left", card.left)
        assertEquals("Takes +0.6 kg a week", card.pace)
        assertEquals("On pace", card.line)
        assertEquals("Goal Bench Press 110 kg by Mar 16, 2027, 0% of the way, From 100 kg, best 100 kg, 10 kg to go, 110 days left, Takes +0.6 kg a week, On pace", card.label)
        assertEquals("Goal 110 kg by Mar 16, 2027 · 0%", liftGoalLine(set.model, "bench"))
        assertNull(liftGoalCard(set.model, "row"))

        // The same goal again keeps its start; another weight starts anew, from the best of then.
        val later = set.state.copy(history = listOf(benched(105.0, "2026-12-08")) + set.state.history)
        assertSame(later, stepAt(later, "2026-12-10").on(Msg.LiftGoals.Set("bench", 110.0, march), "2026-12-10").state)
        assertEquals(LiftGoal(120.0, march, "2026-12-10", 105.0), stepAt(later, "2026-12-10").on(Msg.LiftGoals.Set("bench", 120.0, march), "2026-12-10").state.liftGoals["bench"])
    }

    @Test fun `a heavier completed workout moves the goal on, one with a missed rep does not, and 110 reaches it`() {
        val set = stepAt(lifter()).on(Msg.LiftGoals.Set("bench", 110.0, march))
        fun cardWith(vararg more: Workout) = liftGoalCard(Model(set.state.copy(history = more.toList().sortedByDescending { it.startedAt } + set.state.history), now = at(halfway)), "bench")!!

        val still = cardWith()
        assertEquals("110 kg by Mar 16", still.title)
        assertEquals(listOf("0%", "10 kg to go · 55 days left", "Takes +1.3 kg a week", "5 kg behind pace"), listOf(still.percent, still.left, still.pace, still.line))

        val half = cardWith(benched(102.5, "2026-12-10"), benched(105.0, "2027-01-10"))
        assertEquals(listOf("50%", "From 100 kg · best 105 kg", "5 kg to go · 55 days left", "Takes +0.6 kg a week", "On pace"), listOf(half.percent, half.way, half.left, half.pace, half.line))

        assertEquals("0%", cardWith(benched(107.5, "2027-01-10", listOf(5, 5, 5, 5, 4))).percent)
        assertEquals("2.5 kg ahead of pace", cardWith(benched(107.5, "2027-01-10")).line)
        // A workout dated after now is not one that happened.
        assertEquals("0%", cardWith(benched(107.5, "2027-02-10")).percent)

        val reached = cardWith(benched(110.0, "2027-01-15"))
        assertEquals(listOf("100%", "Reached", null, null), listOf(reached.percent, reached.left, reached.pace, reached.line))
    }

    @Test fun `before a first completed lift the working weight is the start`() {
        val fresh = freshState(WeightUnit.KG)
        val working = fresh.progress.getValue("bench").weight
        assertEquals(80.0, working, 0.0)
        val set = stepAt(fresh).on(Msg.LiftGoals.Set("bench", 100.0, march))
        assertEquals(LiftGoal(100.0, march, thursday, 80.0), set.state.liftGoals["bench"])
        assertEquals("You work with 80 kg. That takes +1.3 kg a week.", liftGoalNote(stepAt(fresh).model, "bench", 100.0, march))
        assertEquals("From 80 kg · best 80 kg", liftGoalCard(set.model, "bench")!!.way)
        // A weight that is lifted already is no goal.
        assertTrue(liftGoalAhead(stepAt(fresh).model, "bench", 82.5))
        assertFalse(liftGoalAhead(stepAt(fresh).model, "bench", 80.0))
        assertSame(fresh, stepAt(fresh).on(Msg.LiftGoals.Set("bench", 80.0, march)).state)
        assertSame(fresh, stepAt(fresh).on(Msg.LiftGoals.Set("bench", 60.0, march)).state)
    }

    @Test fun `a day that is not to come, a number that is none, an exercise without a weight, and pounds`() {
        val start = stepAt(lifter())
        for (msg in listOf(
            Msg.LiftGoals.Set("bench", 110.0, thursday), Msg.LiftGoals.Set("bench", 110.0, "2026-01-01"), Msg.LiftGoals.Set("bench", 110.0, "soon"),
            Msg.LiftGoals.Set("bench", Double.NaN, march), Msg.LiftGoals.Set("bench", 0.0, march), Msg.LiftGoals.Set("bench", -5.0, march),
            Msg.LiftGoals.Set("dips", 20.0, march), Msg.LiftGoals.Set("plank", 20.0, march), Msg.LiftGoals.Set("no such exercise", 20.0, march), Msg.LiftGoals.Clear("bench"),
        )) {
            val after = start.on(msg)
            assertSame("$msg", start.model, after.model)
            assertTrue("$msg", after.cmds.isEmpty())
        }
        assertNull(liftGoalSheetView(start.model, "dips"))

        val pounds = lifter().let { it.copy(settings = it.settings.copy(unit = WeightUnit.LB)) }
        val set = stepAt(pounds).on(Msg.LiftGoals.Set("bench", 245.0, march))
        assertEquals(111.13, set.state.liftGoals.getValue("bench").kg, 0.01)
        val card = liftGoalCard(set.model, "bench")!!
        assertEquals("245 lb by Mar 16, 2027", card.title)
        assertEquals("From 220.5 lb · best 220.5 lb", card.way)
        // The unit changed back: the goal is where it was.
        assertEquals(set.state.liftGoals, set.send(Msg.Settings.SetUnit(WeightUnit.KG), now = at(thursday)).state.liftGoals)
    }

    @Test fun `the sheet starts at the working weight and twelve weeks out, or at the goal there is, and Remove takes it away`() {
        val fresh = liftGoalSheetView(stepAt(lifter()).model, "bench")!!
        assertEquals(lifter().progress.getValue("bench").weight, fresh.value, 0.0)
        assertEquals(listOf("Bench Press", "2027-02-18", "2026-11-27"), listOf(fresh.name, fresh.day, fresh.firstDay))
        assertEquals(2.5, fresh.step, 0.0)
        assertFalse(fresh.hasGoal)
        assertEquals("Your best with every rep done is 100 kg. That takes +0.6 kg a week.", liftGoalNote(stepAt(lifter()).model, "bench", 110.0, march))
        assertEquals("Your best with every rep done is 100 kg: pick a heavier weight to have a way to go.", liftGoalNote(stepAt(lifter()).model, "bench", 100.0, march))

        val set = stepAt(lifter()).on(Msg.LiftGoals.Set("bench", 110.0, march))
        val view = liftGoalSheetView(set.model, "bench")!!
        assertEquals(110.0 to march, view.value to view.day)
        assertTrue(view.hasGoal)
        // Past its day the sheet offers a new day.
        assertEquals("2027-06-23", liftGoalSheetView(Model(set.state, now = at("2027-03-31")), "bench")!!.day)
        assertEquals("Mar 16 has passed", liftGoalCard(Model(set.state, now = at("2027-03-31")), "bench")!!.left!!.substringAfter(" · "))

        val removed = Step(set.model).on(Msg.LiftGoals.Clear("bench"))
        assertTrue(removed.state.liftGoals.isEmpty())
        assertNull(liftGoalCard(removed.model, "bench"))
    }
}
