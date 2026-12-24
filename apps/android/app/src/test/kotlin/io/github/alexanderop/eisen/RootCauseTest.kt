package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.elm.Msg.Planning
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.food.*
import io.github.alexanderop.eisen.feature.timer.*
import io.github.alexanderop.eisen.feature.timer.boxing.*
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

/**
 * Bugs of four kinds, one test each: a fact kept twice, a side effect one path forgot, one value with two meanings, and
 * a form that changed what nobody touched. [STATE_RULES] checks the kinds on every walk, SaveUnchangedScreenTest the forms.
 */
class RootCauseTest {
    private val wed = LocalDate.of(2026, 11, 25).toEpochDay()
    private val now = wed * 86_400_000L + 36_000_000L
    private val base = Step(Model(stepOf().state, now = now)).send(Msg.Routines.SetLoad("A", "bench", 100.0), now)
    private fun Step.own() = state.routines.first { it.id == "A" }.slots.first { it.exerciseId == "bench" }.plan?.weight
    private fun Step.plan() = send(Planning.Build(listOf(PlanChange(wed, PlanTarget("A", true))), null), now, "p")
    private fun Step.startOn(day: Long, at: Long, id: String) = copy(model = model.copy(now = at)).let { s ->
        s.send(Planning.Start(plannedWeek(s.model, day).first { it.day == day }.visits.single().occurrence), at, id) }
    private fun Step.bench() = workout.exercises.first { it.id == "bench" }
    private fun Step.benchAt() = workout.exercises.indexOfFirst { it.id == "bench" }
    private fun Step.lift(at: Long): Step { var s = this; repeat(5) { s = s.send(WorkoutEvent.LogReps(benchAt(), it, 5), at) }; return s.send(WorkoutEvent.FinishReviewed, at) }

    @Test fun `a repeating planned workout starts at the weight the last one earned`() {
        val one = base.plan().startOn(wed, now, "w1").lift(now)
        val two = one.startOn(wed + 7, now + 7 * 86_400_000L, "w3")
        assertEquals(102.5, two.bench().weight, 0.0)
    }
    @Test fun `a planned workout starts in the unit chosen since it was planned`() {
        val s = base.plan().send(Msg.Settings.SetUnit(WeightUnit.LB), now)
        assertEquals(s.own()!!, s.startOn(wed, now, "w1").bench().weight, 0.0)
    }
    @Test fun `a shared weight set in Settings leaves the routine's own weight and the logged sets alone`() {
        val s = base.send(WorkoutEvent.Start, now)
        val l = s.send(WorkoutEvent.LogReps(s.benchAt(), 0, 5), now).send(WorkoutEvent.SetWorkingWeight("bench", 82.5), now)
        assertEquals(100.0, l.bench().weightAt(0), 0.0)
    }
    @Test fun `an exercise removed and added again comes back at the routine's own weight`() {
        val s = base.send(WorkoutEvent.Start, now)
        val r = s.send(WorkoutEvent.RemoveExercise(s.benchAt()), now).send(WorkoutEvent.AddExercise("bench"), now)
        assertEquals(100.0, r.bench().weight, 0.0)
    }
    @Test fun `erasing everything ends the live session's timer service`() {
        val live = Step(Model(freshState(), activityDraft = ActivityDraft(listOf(ActivityBlock("Boxing", 10)), "Box"))).send(Msg.Live.Start())
        assertNotNull(live.state.liveTraining)
        assertTrue("reset", Cmd.HideTimer in live.send(Msg.Live.Minimise).send(Msg.Data.Reset).cmds)
    }
    @Test fun `a restored backup ends the live session's timer service`() {
        val live = Step(Model(freshState(), activityDraft = ActivityDraft(listOf(ActivityBlock("Boxing", 10)), "Box"))).send(Msg.Live.Start())
        val s = live.send(Msg.Live.Minimise).send(Msg.Data.Import(encodeState(freshState())))
        assertTrue("import", Cmd.HideTimer in s.cmds)
    }
    @Test fun `a set of no reps is no record`() {
        assertNull(recordValue(ExerciseLog("bench", "Bench Press", Equipment.BARBELL, 120.0, null, listOf(0)), WeightUnit.KG))
    }
    @Test fun `a schedule that logs itself from now on leaves the days nobody confirmed unlogged`() {
        val z = ZoneId.of("Europe/Berlin")
        fun at(d: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2026, 11, d, h, m, 0, 0, z).toInstant().toEpochMilli()
        fun Step.f(m: Msg, n: Long, id: String = "n1") = update(m, model, Env(n, zone = z) { id }).let { (a, b) -> Step(a, b) }
        val e = FoodEntry("e1", "own:whey", "Whey", 50.0, kcal = 190, protein = 39.0, at = at(23, 7, 30), day = "2026-11-23")
        val manual = Step(Model(freshState(WeightUnit.KG).copy(foodLog = listOf(e)), now = at(23, 10), zone = z)).f(Msg.Food.Open, at(23, 10))
            .f(Msg.Food.NewDaily(listOf("e1")), at(23, 10)).f(Msg.Food.SaveDaily("Shake"), at(23, 10), "d1").f(Msg.Food.CloseSheet, at(23, 10))
        val after = manual.f(Msg.Food.OpenDailies, at(27, 10)).f(Msg.Food.EditDaily("d1"), at(27, 10)).f(Msg.Food.SetDailyAuto(true), at(27, 10))
            .f(Msg.Food.SaveDaily("Shake"), at(27, 10)).f(Msg.Food.DailyTime, at(27, 10, 1))
        assertEquals(listOf("2026-11-23"), after.state.foodLog.map { it.day })
    }
    @Test fun `quick calories without protein are not 0 g of it`() {
        val s = stepOf().state.copy(foodGoal = FoodGoal(2400, 160), foodLog = listOf(quickEntry(900, null, "Pizza", "q", now, "2026-11-25")))
        val p = nutrientPoints(s, Nutrient.PROTEIN, listOf(LocalDate.of(2026,11,25)), LocalDate.of(2026,11,26), s.foodLog.groupBy { it.day })
        assertNull(p.single().value)
    }
    @Test fun `editing a saved boxing timer keeps the combinations of the Boxing setup`() {
        val own = stepOf().send(Msg.Timer.Open(TimerMode.BOXING)).send(Msg.Timer.SavePreset("Bag"), id = "p1").send(Msg.Timer.CloseSetup)
            .send(Msg.Timer.Open(TimerMode.BOXING)).send(Msg.Timer.SaveOwn(null, listOf("1", "2")))
        assertEquals(1, own.state.timerConfigs.getValue(TimerMode.BOXING).boxing!!.own.size)
        val s = own.send(Msg.Timer.CloseSetup).send(Msg.Timer.OpenPreset("p1")).send(Msg.Timer.SetStance(BoxingStance.SOUTHPAW)).send(Msg.Timer.CloseSetup)
        assertEquals(1, s.state.timerConfigs.getValue(TimerMode.BOXING).boxing!!.own.size)
    }
    @Test fun `starting a saved boxing timer keeps the combinations of the Boxing setup`() {
        val own = stepOf().send(Msg.Timer.Open(TimerMode.BOXING)).send(Msg.Timer.SavePreset("Bag"), id = "p1").send(Msg.Timer.CloseSetup)
            .send(Msg.Timer.Open(TimerMode.BOXING)).send(Msg.Timer.SaveOwn(null, listOf("1", "2")))
        val m = own.model.copy(notifications = Notifications(granted = true, asked = true))
        val s = Step(m).send(Msg.Timer.CloseSetup).send(Msg.Timer.StartPreset("p1"))
        assertNotNull(s.model.timerRun)
        assertEquals(1, s.state.timerConfigs.getValue(TimerMode.BOXING).boxing!!.own.size)
    }
    @Test fun `notifications allowed after the start show the live session`() {
        val s = Step(Model(freshState(), notifications = Notifications(false, false), activityDraft = ActivityDraft(listOf(ActivityBlock("Running", 30)), "Run")))
            .send(Msg.Live.Start())
        assertTrue(s.send(Msg.Rest.NotificationPermission(true)).cmds.any { it is Cmd.ShowTimer })
    }
    @Test fun `a protein goal shown as met counts as met in the week`() {
        val e = FoodEntry("e", "own:x", "X", 100.0, kcal = 900, protein = 159.6, at = now, day = "2026-11-25")
        val m = Model(stepOf().state.copy(foodGoal = FoodGoal(2400, 160), foodLog = listOf(e)), now = now)
        assertEquals(1, foodWeek(m)!!.proteinDays)
    }

    @Test fun `a plan saved with weights in it loads without them and starts at the routine's`() {
        val old = base.state.copy(plan = listOf(TrainingPlan("p", wed, PlanTarget("A", true, lift = base.state.routines.first { it.id == "A" }.copy(lightNext = true)), 1)))
        assertTrue(encodeState(old).contains("\"lightNext\":true"))
        val loaded = decodeState(encodeState(old))!!
        assertTrue(loaded.plan.single().target.lift!!.slots.all { it.plan == null })
        val heavier = Step(Model(loaded, now = now)).send(Msg.Routines.SetLoad("A", "bench", 120.0), now).startOn(wed, now, "w1")
        assertEquals(120.0, heavier.bench().weight, 0.0)
        assertFalse(heavier.bench().light)
    }

    @Test fun `a routine being made keeps its weights through a unit change`() {
        val draft = base.send(Msg.Routines.Begin(), now, "r9").send(Msg.Routines.AddSlot("r9", "bench"), now).send(Msg.Routines.SetLoad("r9", "bench", 100.0), now)
        fun Step.drafted() = model.nav.draftRoutine!!.slots.first { it.exerciseId == "bench" }.plan!!.weight
        assertEquals(100.0, draft.drafted(), 0.0)
        assertEquals(220.0, draft.send(Msg.Settings.SetUnit(WeightUnit.LB), now).drafted(), 0.0)
    }

    @Test fun `the same lift goal saved in another unit keeps its start`() {
        val goal = LiftGoal(110.0, "2027-03-16", "2026-10-01", 80.0)
        val lb = Step(Model(base.state.copy(liftGoals = mapOf("bench" to goal)), now = now)).send(Msg.Settings.SetUnit(WeightUnit.LB), now)
        val sheet = liftGoalSheetView(lb.model, "bench")!!
        assertEquals(goal, lb.send(Msg.LiftGoals.Set("bench", sheet.value, sheet.day), now).state.liftGoals["bench"])
    }
}
