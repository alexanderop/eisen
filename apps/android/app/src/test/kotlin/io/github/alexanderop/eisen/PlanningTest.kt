package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.elm.Msg.Planning
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.feature.food.FoodGoal
import io.github.alexanderop.eisen.feature.food.quickEntry
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PlanningTest {
    private val routine = ActivityRoutine("Boxing mix", listOf(ActivityBlock("Cross trainer", 30), ActivityBlock("Boxing", 30)))
    private val mix = PlanTarget(routine.name, strength = false)
    private val blank = stepOf()
    private val lift = PlanTarget(blank.state.routines.first().id, strength = true)
    private val ready = stepOf(blank.state.copy(activityRoutines = listOf(routine)))
    private val today = planningToday(ready.model)

    @Test fun `a single moved or replaced visit does not shift recurring dates, even across a week boundary`() {
        val scheduled = ready.send(Planning.Schedule(today, mix, 2))
        val occurrence = plannedWeek(scheduled.model, today).first().visits.single().occurrence
        val change = Planning.Change(occurrence, PlanChange(today + 8, lift))
        val moved = scheduled.send(change)
        assertIgnored(moved, change)
        assertIgnored(moved, Planning.Start(occurrence))
        assertTrue(plannedWeek(moved.model, today).all { it.visits.isEmpty() })
        val next = plannedWeek(moved.model, today + 7)[1].visits.single()
        assertEquals(lift, next.occurrence.entry.target)
        assertEquals(mix, plannedWeek(moved.model, today + 14)[0].visits.single().occurrence.entry.target)
        val skip = moved.send(Planning.Change(next.occurrence, next.occurrence.entry.copy(skipped = true)))
        assertTrue(plannedWeek(skip.model, today + 7)[1].visits.single().occurrence.entry.skipped)
        assertEquals(skip.state, decodeState(encodeState(skip.state)))
        assertTrue(skip.send(Planning.Remove(occurrence.planId)).state.plan.isEmpty())
    }

    @Test fun `start from plan and shorten today's visit without touching the saved routine or double counting completion`() {
        val scheduled = ready.send(Planning.Schedule(today, mix, 1), id = "a")
            .send(Planning.Schedule(today, mix, 0), id = "b")
        val item = plannedWeek(scheduled.model, today).first().visits.first().occurrence
        val logged = scheduled.send(Planning.Start(item)).send(Msg.Activities.Put(1, ActivityBlock("Boxing", 20))).send(Msg.Activities.Save())
        val visits = plannedWeek(logged.model, today).first().visits
        assertEquals(listOf(true, false), visits.map { it.done })
        assertIgnored(logged, Planning.Start(item))
        assertEquals(50, logged.state.activitySessions.single().routine.minutes)
        assertEquals(60, logged.state.activityRoutines.single().minutes)
        val deleted = logged.send(Msg.Activities.Delete("w2"))
        assertTrue(plannedWeek(deleted.model, today).first().visits.none { it.done })
    }

    @Test fun `an unrelated log with the same display name cannot complete a plan`() {
        val scheduled = ready.send(Planning.Schedule(today, mix, 0))
        val unrelated = scheduled.send(Msg.Activities.Open)
            .send(Msg.Activities.Put(0, ActivityBlock(mix.key, 10)))
            .send(Msg.Activities.Save())
        assertFalse(plannedWeek(unrelated.model, today).first().visits.single().done)
        val used = unrelated.send(Msg.Activities.Open).send(Msg.Activities.Use(mix.key))
            .send(Msg.Activities.Save(), id = "from-routine")
        assertTrue(plannedWeek(used.model, today).first().visits.single().done)
    }

    @Test fun `forgetting an activity prevents a later routine with the same name taking its place`() {
        val scheduled = ready.send(Planning.Schedule(today, mix, 1))
        val forgotten = scheduled.send(Msg.Activities.Forget(mix.key))
        val other = routine.copy(blocks = listOf(ActivityBlock("Swimming", 10)))
        val replaced = stepOf(forgotten.state.copy(activityRoutines = listOf(other)))
        val item = plannedWeek(replaced.model, today).first().visits.single()
        assertNull(item.option)
        assertIgnored(replaced, Planning.Start(item.occurrence))
    }

    @Test fun `week goals count sports once per visit, aggregate seconds and use local days for activity and protein`() {
        val zone = ZoneId.of("Europe/Berlin")
        val monday = LocalDate.of(2026, 3, 30)
        val midnight = monday.atStartOfDay(zone).toInstant().toEpochMilli()
        val visit = routine.copy(blocks = listOf(
            ActivityBlock("Running", 1, seconds = 35),
            ActivityBlock("running", 1, seconds = 25),
            ActivityBlock("Boxing", 10),
        ))
        val state = ready.state.copy(
            activitySessions = listOf(-1L, 0L, 1L).map { ActivitySession("visit$it", midnight + it, visit) },
            foodGoal = FoodGoal(protein = 100),
            foodLog = listOf(quickEntry(750, 100, "Meal", "meal", midnight, monday.toString())),
            weeklyGoals = WeeklyGoals(4, 5, 6, 120, listOf(SportGoal("Running", 3), SportGoal("Boxing", 60, minutes = true))),
        )
        val model = Model(state, now = midnight + 100, zone = zone)
        assertEquals(monday.toEpochDay(), firstOfWeek(model))
        assertEquals(mapOf(
            "Workouts" to 2L, "Active days" to 1L, "Running" to 2L, "Boxing" to 20L,
            "Cardio" to 2L, "Protein goal met" to 1L,
        ), weekProgress(model).associate { it.label to it.done })
        assertEquals("2 / 4", todayRings(model).week.value)
    }

    @Test fun `invalid plan dates, intervals and goal values cannot enter through messages or backups`() {
        assertIgnored(ready, Planning.Schedule(Long.MAX_VALUE, mix, 1))
        assertIgnored(ready, Planning.Schedule(today, mix, -1))
        assertIgnored(blank, Planning.Schedule(today, mix, 1))
        assertIgnored(ready, Planning.Goals(WeeklyGoals(workouts = 0)))
        val invalid = ready.state.copy(
            plan = listOf(TrainingPlan("x", Long.MIN_VALUE, lift, 1)),
            weeklyGoals = WeeklyGoals(0, 9, -1, Int.MAX_VALUE, listOf(SportGoal("", 1))),
        )
        val restored = requireNotNull(decodeState(encodeState(invalid)))
        assertEquals(WeeklyGoals(1, 7, 0, MAX_WEEKLY_MINUTES), restored.weeklyGoals)
        assertTrue(restored.plan.isEmpty())
    }

    @Test fun flexibleCardioOnlyCountsTheChosenSession() {
        val plan = CardioPlan(listOf("Boxing", "Cross trainer"), 45)
        val target = PlanTarget(DRAFT_KEY, false, cardio = plan)
        val scheduled = ready.send(Planning.Schedule(today, target, 1))
        val item = plannedWeek(scheduled.model, today).first().visits.single().occurrence
        assertIgnored(scheduled, Planning.Start(item))
        val chosen = item.entry.target.copy(cardio = plan.copy(chosen = "Boxing"))
        val changed = scheduled.send(Planning.Change(item, item.entry.copy(target = chosen)))
        assertEquals(scheduled.state, changed.send(Planning.Undo).state)
        assertEquals(changed.state, decodeState(encodeState(changed.state)))
        val visit = plannedWeek(changed.model, today).first().visits.single()
        val logged = changed.send(Planning.Start(visit.occurrence)).send(Msg.Activities.Save())
        assertEquals(ActivityBlock("Boxing", 45, cardioBoxing = true), logged.state.activitySessions.single().routine.blocks.single())
        val withGoal = logged.send(Planning.Goals(WeeklyGoals(cardioMinutes = 60)))
        assertEquals(45L, weekProgress(withGoal.model).single { it.label == "Cardio" }.done)
        assertTrue(plannedWeek(logged.model, today).first().visits.single().done)
        assertEquals(plan, plannedWeek(logged.model, today + 7).first().visits.single().occurrence.entry.target.cardio)
        assertFalse(target.copy(cardio = plan.copy(chosen = "Running")).valid())
        assertFalse(target.copy(cardio = plan.copy(minutes = -1)).valid())
    }
}
