package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.workout.*
import io.github.alexanderop.eisen.feature.timer.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class TrainingCardsTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val now = ZonedDateTime.of(2026, 11, 25, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val base = Model(freshState(WeightUnit.KG), now = now, zone = zone)
    private val today = planningToday(base)
    private val bench = ExerciseLog("bench", "Bench Press", Equipment.BARBELL, 90.0, 5, listOf(5, 5), rir = listOf(null, 1))

    private fun lift(daysAgo: Int, log: ExerciseLog = bench, minutes: Int = 35, routine: String = "A"): Workout {
        val finish = now - daysAgo * 86_400_000L
        return Workout("$daysAgo-$routine", routine, "Workout $routine", WeightUnit.KG, finish - minutes * 60_000L, finish, listOf(log))
    }

    private fun cards(vararg lifts: Workout) = progressCards(base.copy(state = base.state.copy(history = lifts.toList()))).byKey

    @Test fun matchingRequiresSameSetsRepsAndWeightAndLastSetRatings() {
        val unmatched = arrayOf(
            lift(4, bench.copy(sets = listOf(4, 5))),
            lift(3, bench.copy(setWeights = listOf(89.0))),
            lift(2, bench.copy(rir = listOf(3, null))),
            lift(1, bench.copy(weight = 95.0)),
            lift(-1),
        )
        fun match(vararg logs: Workout) = (cards(*logs).getValue("compare:bench").insight as SameLoad).match
        assertNull(match(lift(5), *unmatched))
        val pair = match(lift(0, bench.copy(rir = listOf(2, 4))), *unmatched, lift(5))
        assertEquals(1, pair?.previous?.rir)
        assertEquals(4, pair?.recent?.rir)
        assertEquals("90 kg · 2 × 5", pair?.work)
    }

    @Test fun ratingsCountOnlyEligibleLoggedSetsAndKeepZeroDistinctFromMissing() {
        val log = bench.copy(sets = listOf(2, 5, null, 2), rir = listOf(0, null, 3, 4))
        val cards = cards(lift(27, log), lift(28), lift(-1), lift(1, bench.copy(timed = true)), lift(2, bench.copy(targetReps = null)))
        assertEquals(SetEffort(listOf(1, 0, 0, 0, 1), 3), cards.getValue("rir").insight)
    }

    @Test fun setGroupsIncludeManualLogsAndLastTrainedLooksBeyondTheWeek() {
        val metrics = SportMetrics(sets = listOf(StrengthSet("Bench Press", 4), StrengthSet("Unknown", 8)))
        val activity = ActivitySession("one", now, ActivityRoutine("Mixed", listOf(ActivityBlock("Strength", 15, metrics))))
        val state = base.state.copy(history = listOf(lift(7, bench.copy(id = "squat")), lift(6), lift(2, bench.copy(sets = listOf(null, 5))), lift(-1)),
            activitySessions = listOf(activity))
        val all = progressCards(base.copy(state = state, musclePeriod = MusclePeriod.WEEK)).byKey
        val groups = (all.getValue("muscle-sets").insight as MuscleSets).groups
        assertEquals(MuscleWork("Chest", 4, 0), groups.first())
        assertEquals(MuscleWork("Other", 1, 0), groups[1])
        assertEquals(5, groups.sumOf { it.sets })
        val since = (all.getValue("last-trained").insight as LastTrained).groups
        assertEquals(MuscleWork("Legs", 0, 7), since.first())
        assertNull(since.last().daysAgo)
    }

    @Test fun durationExcludesMissingTimesAndSeparatesRoutines() {
        val all = cards(lift(2, minutes = 45), lift(5, minutes = 30), lift(1, minutes = 0),
            lift(0, routine = "B"), lift(3).copy(finishedAt = null), lift(-1))
        assertFalse(all.getValue("duration:A").weekly)
        val a = all.getValue("duration:A").insight as WorkoutDuration
        assertEquals(37.5, a.median)
        assertEquals(listOf(30.0, 45.0), a.sessions.map { it.value })
        assertEquals(35.0, (all.getValue("duration").insight as WorkoutDuration).median)
        val same = cards(lift(2), lift(1)).getValue("duration").insight as WorkoutDuration
        assertEquals("2 workouts", same.range)
    }

    @Test fun calendarAndPlanUseLocalDaysAndOnlyVisitsDue() {
        val target = PlanTarget("A", true)
        val state = base.state.copy(history = listOf(lift(0), lift(0, routine = "B"), lift(22), lift(-1)),
            plan = listOf(TrainingPlan("1", today, target, 0, minute = 540),
                TrainingPlan("2", today, target, 0, minute = 660),
                TrainingPlan("3", today, target, 0),
                TrainingPlan("4", today - 1, target, 0),
                TrainingPlan("5", today - 3, target, 0, changes = mapOf(today - 3 to PlanChange(today - 3, target, skipped = true))),
                TrainingPlan("6", today + 1, target, 0)))
        val all = progressCards(base.copy(state = state)).byKey
        val calendar = all.getValue("active-days").insight as ActiveDays
        assertEquals(2, calendar.active)
        assertEquals(1, calendar.days.first().date.dayOfWeek.value)
        assertEquals(2, calendar.days.last().sessions)
        assertEquals(today, calendar.days.last().date.toEpochDay())
        val follow = all.getValue("plan-follow").insight as FollowThrough
        assertEquals(1, follow.visits)
        assertEquals(2, follow.due)
        assertEquals(2, follow.extra)
        assertNull((cards().getValue("plan-follow").insight as FollowThrough).fraction)
    }

    @Test fun calendarSessionRowsMatchRecapDaysAndKeepSeparateIdsForSameSport() {
        val midnight = ZonedDateTime.of(2026, 11, 25, 0, 0, 0, 0, zone).toInstant().toEpochMilli()
        val a = ActivitySession("same", midnight + 60_000, ActivityRoutine("Cardio", listOf(ActivityBlock("Cross trainer", 20))))
        val b = a.copy(id = "second", loggedAt = a.loggedAt + 60_000)
        val prior = a.copy(id = "prior", loggedAt = midnight - 60_000)
        val future = a.copy(id = "future", loggedAt = now + 60_000)
        val workout = lift(0).copy(id = "same")
        val timer = TimerSession("same", "Intervals", DEFAULT_TIMERS.getValue(TimerMode.TABATA),
            midnight, midnight + 240_000, 240, 8, true, activity = Activity.CROSS_TRAINER)
        val model = base.copy(state = base.state.copy(history = listOf(workout),
            activitySessions = listOf(a, b, prior, future), timerSessions = listOf(timer)))
        val items = logItems(model)
        val selected = sessionsOnDay(items, today, model)
        assertEquals(listOf("w:same", "a:second", "a:same", "t:same"), selected.map { it.key })
        assertEquals(listOf("a:prior"), sessionsOnDay(items, today - 1, model).map { it.key })
        val day = recap(model, RecapPeriod.WEEK, 0).days.last()
        assertEquals(day.sessions, selected.size)
        assertEquals(day.seconds, selected.sumOf { it.seconds })
        assertEquals(Msg.Activities.Delete("same"), selected[2].deleteMessage())
        assertEquals(Msg.Timer.DeleteSession("same"), selected[3].deleteMessage())
    }

    @Test fun goalUsesCompletedBestAndConfiguredStart() {
        val goal = LiftGoal(100.0, "2027-01-01", "2026-11-01", 80.0)
        val state = base.state.copy(history = listOf(lift(1), lift(0, bench.copy(weight = 100.0, sets = listOf(4, 5)))),
            liftGoals = mapOf("bench" to goal))
        val card = progressCards(base.copy(state = state)).byKey.getValue("goal:bench").insight as LiftTarget
        assertEquals("50%", card.target?.percent)
    }
}
