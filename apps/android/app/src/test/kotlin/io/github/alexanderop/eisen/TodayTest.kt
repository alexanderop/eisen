package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class TodayTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val morning = ZonedDateTime.of(2026, 12, 16, 8, 0, 0, 0, zone)
    private val day = morning.toLocalDate().toEpochDay()
    private val now = morning.toInstant().toEpochMilli()
    private val routine = ActivityRoutine("Cardio + boxing", listOf(
        ActivityBlock("Cross trainer", 30), ActivityBlock("Boxing", 30).withTabata(boxingTabata),
    ))
    private val target = PlanTarget(routine.name, false)
    private val initial = stepOf().model.let {
        it.copy(zone = zone, now = now, visible = true, state = it.state.copy(activityRoutines = listOf(routine)))
    }

    @Test fun timingOneVisitKeepsTheRecurringTimeAndWakesTodayAtTheBoundary() {
        val scheduled = Step(initial).send(Msg.Planning.Schedule(day, target, 1, 18 * 60), now)
        val occurrence = plannedWeek(scheduled.model, day).first().visits.single().occurrence
        val changed = scheduled.send(Msg.Planning.Change(occurrence, occurrence.entry.copy(minute = 10 * 60)), now)
        val model = changed.model.copy(state = requireNotNull(decodeState(encodeState(changed.state))))
        assertEquals(18 * 60, plannedWeek(model, day + 7).first().visits.single().occurrence.entry.minute)
        val at = morning.withHour(9).withMinute(45).toInstant().toEpochMilli()
        assertTrue(Sub.TodayAt(at) in subscriptions(model))
        assertEquals(TodayMoment.PLAN, todayView(model.copy(now = at - 1)).moment)
        val ready = model.copy(now = at)
        val focus = todayView(ready)
        assertEquals(TodayMoment.READY, focus.moment)
        val live = Step(ready).send(Msg.Planning.Start(requireNotNull(focus.visit).occurrence, true), at)
        assertEquals(TodayMoment.ACTIVE, todayView(live.model).moment)
        assertEquals(routine.blocks, live.state.liveTraining?.plan)
        assertNull(live.model.activityDraft)
        val small = live.send(Msg.Live.Minimise, at + 1000)
        assertTrue(small.model.liveMinimised)
        assertEquals(live.state, small.state)
        assertTrue(small.cmds.isEmpty())
        assertNull(small.send(WorkoutEvent.Start, at + 2000).state.active)
        assertEquals(live.state.liveTraining, small.send(Msg.Live.Return, at + 3000).state.liveTraining)
    }

    @Test fun theLaterVisitTakesPriorityEvenIfAnEarlierVisitWasMissed() {
        val early = Step(initial).send(Msg.Planning.Schedule(day, target, 0, 480), now, "early")
        val two = early.send(Msg.Planning.Schedule(day, target, 0, 1080), now, "late")
        assertEquals("early", todayView(two.model).visit?.occurrence?.planId)
        assertEquals("late", todayView(two.model.copy(now = now + 10 * 3_600_000)).visit?.occurrence?.planId)
    }

    @Test fun restUsesAnActualUpcomingVisitAndAccountsForExceptions() {
        assertEquals(TodayMoment.PLAN, todayView(initial).moment)
        val scheduled = Step(initial).send(Msg.Planning.Schedule(day + 1, target, 2, 960), now)
        val tomorrow = requireNotNull(todayView(scheduled.model).next).occurrence
        val skip = scheduled.send(Msg.Planning.Change(tomorrow, tomorrow.entry.copy(skipped = true)), now)
        assertEquals(day + 15, todayView(skip.model).next?.occurrence?.entry?.day)
        assertEquals(TodayMoment.REST, todayView(skip.model).moment)
        val moved = scheduled.send(Msg.Planning.Change(tomorrow, tomorrow.entry.copy(day = day + 3)), now)
        assertEquals(day + 3, todayView(moved.model).next?.occurrence?.entry?.day)
        val forgotten = moved.send(Msg.Activities.Forget(routine.name), now)
        assertEquals(TodayMoment.PLAN, todayView(forgotten.model).moment)
    }

    @Test fun compareActualTimeOnlyWithTheSameRoutineAndRollOverAtLocalMidnight() {
        val current = ActivitySession("now", now, routine, routineSource = routine.name)
        val prior = current.copy(id = "prior", loggedAt = now - 86_400_000, routine = routine.copy(blocks = listOf(ActivityBlock("Boxing", 50))))
        val state = initial.state.copy(activitySessions = listOf(current, prior.copy(id = "other", loggedAt = now - 1, routineSource = "Other"), prior))
        val trained = initial.copy(state = state)
        val recap = requireNotNull(todayView(trained).recap)
        assertEquals(3600, recap.seconds)
        assertEquals(3000, recap.previousSeconds)
        assertEquals(TodayMoment.PLAN, todayView(trained.copy(now = now + 16 * 3_600_000)).moment)
    }
}
