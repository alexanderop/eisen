package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.food.WeightEntry
import io.github.alexanderop.eisen.feature.timer.*
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class ProgressReviewTest {
    @Test fun increasesRequireComparableAttemptsInAdjacentWeeks() {
        val prior = ResultPoint(1, 7, 40.0, "")
        val latest = ResultPoint(2, 14, 45.0, "")
        fun increased(vararg attempts: ResultPoint) =
            ResultLine("lift", "Row", "Strength", Measure.LOAD, attempts.toList(), WeightUnit.KG).increased(14)

        assertTrue(increased(prior, latest))
        assertFalse(increased(latest))
        assertFalse(increased(prior.copy(day = 6), latest))
        assertFalse(increased(prior.copy(missed = true), latest))
        assertFalse(increased(prior, latest.copy(mixed = true)))
        assertFalse(increased(prior, latest.copy(missed = true)))
        assertFalse(increased(prior, latest.copy(value = 40.0)))
    }

    private val zone = ZoneId.of("Europe/Berlin")
    private fun time(d: Int) = LocalDate.of(2026, 12, d).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
    private val model = Model(freshState(WeightUnit.KG), now = time(18), zone = zone)

    @Test fun noTrendFromOneOldReading() {
        val stale = model.copy(state = model.state.copy(weights = listOf(WeightEntry("2026-12-01", 82.0, time(1)))))
        assertNull(weightCard(stale)?.change)
        assertNull(weightChart(stale, 91)?.changeText)
    }

    @Test fun wodRecordsAppearInTheSameWeekAsTheirHistoryBadge() {
        fun run(d: Int, rounds: Int) = TimerSession("c$d", "Cindy", TimerConfig(TimerMode.AMRAP, 1200, 0, 1),
            time(d), time(d) + 1200000, 1200, rounds, true, "wod-cindy")
        val timers = listOf(run(16, 15), run(9, 14))
        val trained = model.copy(state = model.state.copy(timerSessions = timers))
        assertTrue(wasWodRecord(timers, timers.first()))
        assertEquals("15 rounds", progressOverview(trained, recap(trained, RecapPeriod.WEEK, 0).range).records.single().result)
    }

    private fun week(model: Model, offset: Int = 0) = progressWeek(model, recap(model, RecapPeriod.WEEK, offset))

    @Test fun repeatedBlocksCountAsOneVisitAndOnlyEqualDistancesCompare() {
        fun run(meters: Int, minutes: Int) = ActivityBlock("Running", minutes, SportMetrics(distanceMeters = meters))
        fun session(day: Int, vararg blocks: ActivityBlock) =
            ActivitySession("id$day", time(day), ActivityRoutine("Park", blocks.toList()))
        val strength = ActivityBlock("Strength", 10, SportMetrics(sets = listOf(
            StrengthSet("Squat", 5, 80000), StrengthSet("Squat", 5, 85000))))
        val trained = model.copy(state = model.state.copy(activitySessions = listOf(
            session(19, run(5000, 25)), session(17, run(3000, 18), strength, run(2000, 11)),
            session(11, run(10000, 60)), session(10, run(5000, 30)),
        )))
        val week = week(trained)
        assertEquals(1, week.report.sessions)
        assertEquals(1, week.visits.size)
        assertEquals(2, week.report.sets)
        assertEquals(825L, week.report.volume)
        assertEquals("Mixed loads", week.lifts.single().change(week.first))
        assertEquals(80.0, week.lifts.single().latest.value, 0.0)
        assertNull(week.nextLift)
        assertEquals("1:00 faster", week.activities.single().change(week.first))
        assertEquals(2, week.activities.single().points.size)
        assertEquals(2, week(trained, -1).activities.size)
    }

    @Test fun repeatAndDeloadMatchTheLiftingProgramAndStayOutOfPastWeeks() {
        val log = ExerciseLog("bench", "Bench Press", Equipment.BARBELL, 85.0, 5, listOf(5, 5, 4))
        fun press(day: Int) = Workout("b$day", "A", "Workout A", WeightUnit.KG, time(day), time(day) + 60000, listOf(log))
        val trained = model.copy(state = model.state.copy(history = listOf(press(17), press(10)),
            progress = mapOf("bench" to ExerciseProgress(85.0, 2, 2.5))))
        val next = requireNotNull(week(trained).nextLift)
        assertEquals("Repeat 85 kg", next.action)
        assertEquals("2 missed targets in a row.", next.reason)
        val reduced = deloadWeight(85.0, Equipment.BARBELL, WeightUnit.KG, trained.settings.bar)
        assertEquals("One more miss offers a reset to ${formatWeight(reduced, WeightUnit.KG)}.", next.warning)
        assertNull(week(trained, -1).nextLift)
    }

    @Test fun aSingleWeighInShowsTheReadingAndDoesNotInventAComparison() {
        val measured = model.copy(state = model.state.copy(weights = listOf(WeightEntry("2026-12-17", 81.5, time(17)))))
        val result = week(measured).highlights.single()
        assertEquals("Scale reading", result.name)
        assertEquals("First result", result.change(firstOfWeek(measured)))
        assertNull(week(measured, -1).weight)
    }
}
