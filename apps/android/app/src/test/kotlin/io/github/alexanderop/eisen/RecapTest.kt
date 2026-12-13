package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.RecapPeriod
import io.github.alexanderop.eisen.app.elm.recap
import io.github.alexanderop.eisen.app.elm.recapMarkdown
import io.github.alexanderop.eisen.app.elm.progressOverview
import io.github.alexanderop.eisen.app.elm.comparisonRange
import io.github.alexanderop.eisen.app.elm.forSharing
import io.github.alexanderop.eisen.app.elm.recapRange
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.WeightEntry
import io.github.alexanderop.eisen.feature.timer.Activity
import io.github.alexanderop.eisen.feature.timer.TimerConfig
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.TimerSession
import io.github.alexanderop.eisen.feature.workout.ActivityBlock
import io.github.alexanderop.eisen.feature.workout.ActivityRoutine
import io.github.alexanderop.eisen.feature.workout.ActivitySession
import io.github.alexanderop.eisen.feature.workout.ExerciseLog
import io.github.alexanderop.eisen.feature.workout.SportMetrics
import io.github.alexanderop.eisen.feature.workout.Workout
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class RecapTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private fun time(day: String) = LocalDate.parse(day).atStartOfDay(zone).toInstant().toEpochMilli()
    private val monday = time("2024-12-30")
    private val now = time("2025-01-02")

    @Test fun `a local calendar week crossing New Year compares only adjacent readings and never counts a future day`() {
        val state = freshState().copy(weights = listOf(
            WeightEntry("2024-12-29", 90.0, now),
            WeightEntry("2024-12-30", 85.0, now),
            WeightEntry("2024-12-31", 84.0, now),
            WeightEntry("2025-01-02", 84.5, now),
            WeightEntry("2025-01-03", 83.0, now),
        ))
        val model = Model(state, now = now, zone = zone)
        val week = recap(model, RecapPeriod.WEEK, 0)
        assertEquals("Dec 30, 2024 – Jan 2, 2025", week.range.title)
        assertEquals(listOf("−5 kg", "−1 kg", null, null), week.rows.map { it.change })
        assertEquals("−0.5 kg", week.change)
        assertEquals("84.5 kg", week.average)
        assertTrue(recapMarkdown(week).contains("| 2025-01-01 (Wed) | — | — |"))
        val year = recap(model, RecapPeriod.YEAR, 0)
        assertEquals(1, year.rows.size)
        assertNull(year.change)
        assertEquals(366, recap(model, RecapPeriod.YEAR, -1).days.size)
        assertEquals(12, recap(model, RecapPeriod.YEAR, -1).rows.size)
        val month = recap(model, RecapPeriod.MONTH, -1)
        assertEquals(31, month.days.size)
        assertEquals("−1 kg", month.rows.last().change)
        assertEquals(29, recap(model, RecapPeriod.MONTH, -11).days.size)
        assertTrue(recap(model, RecapPeriod.MONTH, -11).empty)
    }

    @Test fun `a mixed visit is one session and its exact sport times join timers and lifting in the selected unit`() {
        val lift = Workout("a", "r", "Private name", WeightUnit.KG, monday, monday + 600_000,
            listOf(ExerciseLog("s", "Squat", Equipment.BARBELL, 50.0, 5, listOf(5, null))))
        val run = TimerSession("b", "Timer", TimerConfig(TimerMode.TABATA, 20, 10, 4), monday, monday + 20_000,
            20, 1, false, activity = Activity.BOXING)
        val visit = ActivitySession("c", monday, ActivityRoutine("Gym", listOf(
            ActivityBlock("boxing", 1, seconds = 40),
            ActivityBlock("Run | walk", 12, SportMetrics(distanceMeters = 2000, notes = "Private notes")),
        )))
        val state = freshState(WeightUnit.LB).copy(history = listOf(lift, lift.copy(startedAt = monday - 1)),
            timerSessions = listOf(run), activitySessions = listOf(visit),
            foodLog = listOf(FoodEntry("f", name = "Private food", kcal = 500, protein = 30.0, at = now, day = "2024-12-31")),
            weights = listOf(WeightEntry("2024-12-30", 80.0, now), WeightEntry("2024-12-31", 81.0, now)))
        val week = recap(Model(state, zone = zone, now = now), RecapPeriod.WEEK, 0)
        assertEquals(1, week.activeDays)
        assertEquals(3, week.rows.first().sessions)
        assertEquals(1380L, week.seconds)
        assertEquals(60L, week.sports.toMap()["Boxing"])
        assertEquals("1 set · 551 lb lifted", week.lifting)
        assertEquals("2 km", week.distance)
        assertEquals("+2.2 lb", week.change)
        assertEquals("500 kcal · 30 g protein / logged day (1)", week.food)
        val file = recapMarkdown(week)
        assertTrue(file.contains("Run \\| walk"))
        assertTrue(file.contains("1 workout · 1 timer · 1 activity"))
        assertFalse(file.contains("Private"))

        val filtered = week.forSharing(weight = false, nutrition = false)
        assertNull(filtered.average)
        assertNull(filtered.change)
        assertNull(filtered.food)
        assertTrue(filtered.rows.all { it.weight == null && it.change == null })
        val privateFile = recapMarkdown(filtered)
        assertFalse(listOf("Weight", "kcal", "Protein", "2.2 lb").any { it in privateFile })
        assertTrue("Boxing" in privateFile)
    }

    @Test fun `partial periods compare matching calendar dates while closed months compare whole months`() {
        val today = LocalDate.parse("2024-03-20")
        val week = comparisonRange(recapRange(today, RecapPeriod.WEEK, 0))
        assertEquals("Mar 11 – Mar 13, 2024", week.title)
        val month = comparisonRange(recapRange(today, RecapPeriod.MONTH, 0))
        assertEquals("2024-02-20", month.end.toString())
        assertEquals("2024-01-31", comparisonRange(recapRange(today, RecapPeriod.MONTH, -1)).end.toString())
        assertEquals("2023-03-20", comparisonRange(recapRange(today, RecapPeriod.YEAR, 0)).end.toString())
    }

    @Test fun `records beat older history and later sessions today stay outside the recap`() {
        fun lift(at: Long, weight: Double) = Workout(at.toString(), "r", "Workout", WeightUnit.KG, at, at + 10_000,
            listOf(ExerciseLog("s", "Squat", Equipment.BARBELL, weight, 5, listOf(5))))
        val model = Model(freshState().copy(history = listOf(
            lift(now + 1000, 100.0), lift(monday + 20_000, 90.0), lift(monday, 70.0), lift(monday - 100_000, 80.0),
        )), zone = zone, now = now)
        val week = recap(model, RecapPeriod.WEEK, 0)
        val overview = progressOverview(model, week.range)
        assertEquals(2, week.sessions)
        assertEquals(10L, week.reps)
        assertEquals("90 kg", overview.records.single().result)
        assertEquals(2L, overview.goals.first().done)
        assertTrue(progressOverview(model, overview.previous.range).goals.isEmpty())
    }
}
