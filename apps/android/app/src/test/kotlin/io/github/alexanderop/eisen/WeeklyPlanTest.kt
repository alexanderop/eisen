package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.elm.Msg.Planning
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class WeeklyPlanTest {
    private val monday = LocalDate.of(2026, 11, 23).toEpochDay()
    private val wed = monday + 2
    private val now = wed * 86_400_000L + 36_000_000L
    private val lift = PlanTarget("A", true)
    private val routine = ActivityRoutine("Boxing mix", listOf(ActivityBlock("Boxing", 30), ActivityBlock("Cross trainer", 15)))
    private val sport = PlanTarget(routine.name, false)
    private val state = stepOf().state.copy(activityRoutines = listOf(routine))
    private val base = Step(Model(state, now = now))

    @Test fun eightWeeksEndEvenWithAMovedLastVisit() {
        val entries = listOf(PlanChange(wed, lift), PlanChange(wed + 2, sport))
        val built = base.send(Planning.Build(entries, 8), now)
        assertEquals(2, built.state.plan.size)
        val last = wed + 49
        val visit = plannedWeek(built.model, last).first().visits.single().occurrence
        val moved = built.send(Planning.Change(visit, visit.entry.copy(day = last + 8)), now)
        assertEquals(moved.state, decodeState(encodeState(moved.state)))
        assertEquals(8, occurrences(moved.state.plan.first(), wed..last + 60).size)
        assertEquals(last + 8, upcoming(moved.model, last + 2)?.occurrence?.entry?.day)
        assertNull(upcoming(moved.model, last + 8))
        assertTrue(moved.send(Planning.RemoveGroup("w2"), now).state.plan.isEmpty())
    }

    @Test fun ongoingStrengthUsesOnlyTheEditedVisitAndRestoresAfterRestart() {
        val built = base.send(Planning.Build(listOf(PlanChange(wed, lift)), null), now)
        val item = plannedWeek(built.model, wed).first().visits.single().occurrence
        val changed = built.send(Planning.Change(item, item.entry.copy(target = lift.fitMinutes(base.model, 20))), now)
        val restored = Model(requireNotNull(decodeState(encodeState(changed.state))), now = now)
        val occurrence = plannedWeek(restored, wed).first().visits.single().occurrence
        val started = Step(restored).send(Planning.Start(occurrence), now)
        assertEquals(6, started.workout.exercises.sumOf { it.sets.size })
        assertEquals(state.routines, started.state.routines)
        assertEquals(state.routines.first(), plannedWeek(restored, wed + 7000).first().visits.single().option?.target?.lift)
    }

    @Test fun oneOffSportCanStartFinishAndCountWithoutLibraryEntry() {
        val target = sport.fitMinutes(base.model, 20).copy(key = DRAFT_KEY)
        val planned = base.send(Planning.Schedule(wed, target, 0), now)
        val visit = requireNotNull(todayView(planned.model).visit)
        val logged = planned.send(Planning.Start(visit.occurrence), now).send(Msg.Activities.Save(), now)
        assertEquals(20, logged.state.activitySessions.single().routine.minutes)
        assertTrue(plannedWeek(logged.model, wed).first().visits.single().done)
        assertEquals(state.activityRoutines, logged.state.activityRoutines)
    }

    @Test fun tuesdayMissOffersWednesdayButNeverRestBookedCompletedOrImpossibleDays() {
        val slots = listOf(1, 3, 5).map { TrainingPlan("day$it", monday + it, lift, 1) }
        val model = base.model.copy(state = state.copy(plan = slots, weeklyGoals = WeeklyGoals(3, sports = listOf(SportGoal("Strength", 3)))))
        val offer = requireNotNull(recoverySuggestion(model))
        assertEquals(wed, offer.destination)
        val occurrence = offer.missed.occurrence
        val moved = Step(model).send(Planning.Change(occurrence, occurrence.entry.copy(day = wed)), now)
        assertNull(recoverySuggestion(moved.model))
        assertTrue(plannedWeek(moved.model, monday + 7)[1].visits.isNotEmpty())
        val rested = Step(model).send(Planning.Rest(wed, true), now)
        assertEquals(TodayMoment.REST, todayView(rested.model).moment)
        assertEquals(wed + 2, recoverySuggestion(rested.model)?.destination)
        val extra = started(state).workout.copy(startedAt = now, finishedAt = now)
        assertNull(recoverySuggestion(model.copy(state = model.state.copy(history = listOf(extra)))))
        val impossible = model.copy(now = now + 4 * 86_400_000L)
        assertNull(recoverySuggestion(impossible))
    }

    @Test fun goalsAndHistoryInfluenceTheSuggestedWeek() {
        val previous = ActivitySession("prev", now - 7 * 86_400_000L, routine)
        val model = base.model.copy(state = state.copy(activitySessions = listOf(previous), weeklyGoals = WeeklyGoals(1)))
        assertEquals(listOf(wed + 7), suggestedDays(model, plannedWeek(model, monday + 7)))
        assertEquals(sport, suggestedTargets(model, 1).single())
        val changed = model.copy(state = model.state.copy(weeklyGoals = WeeklyGoals(1, sports = listOf(SportGoal("Strength", 1)))))
        assertTrue(suggestedTargets(changed, 1).single().strength)
    }

    @Test fun theSuggestedWeekFollowsTheRotation() {
        // B was trained last, which made it the first suggestion although the rotation goes on with A.
        val done = started(state.copy(nextRoutineId = "B")).workout.copy(routineId = "B", startedAt = now - 86_400_000L, finishedAt = now - 86_000_000L)
        val model = base.model.copy(state = state.copy(history = listOf(done), nextRoutineId = "A",
            weeklyGoals = WeeklyGoals(3, sports = listOf(SportGoal("Strength", 3)))))
        assertEquals(listOf("A", "B", "A"), suggestedTargets(model, 3).map { it.key })
        val turned = model.copy(state = model.state.copy(nextRoutineId = "B"))
        assertEquals(listOf("B", "A", "B"), suggestedTargets(turned, 3).map { it.key })
    }

    @Test fun invalidBatchesAndOverlappingSeriesCannotPartiallySave() {
        val entries = listOf(PlanChange(wed, lift), PlanChange(wed + 1, sport))
        val booked = base.send(Planning.Schedule(wed + 8, sport, 1), now, "existing")
        assertIgnored(booked, Planning.Build(entries, 8))
        assertIgnored(base, Planning.Build(entries, 0))
        assertIgnored(base, Planning.Build(entries, MAX_PLAN_WEEKS + 1))
        val bad = Routine("A", "A", listOf(Slot("hackSquat", 2, 100)))
        assertIgnored(base, Planning.Build(entries + PlanChange(wed + 2, lift.copy(lift = bad)), 8))
        val rest = base.send(Planning.Rest(wed + 7, true), now, "rest")
        val plan = rest.send(Planning.Build(entries, 8), now)
        val next = plannedWeek(plan.model, wed + 7).first()
        assertTrue(next.rest)
        assertFalse(next.visits.any { it.pending() })
    }
}
