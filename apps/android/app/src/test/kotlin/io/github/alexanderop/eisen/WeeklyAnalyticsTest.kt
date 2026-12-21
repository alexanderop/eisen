package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class WeeklyAnalyticsTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val wednesday = LocalDate.of(2026, 11, 25)
    private fun at(day: LocalDate, hour: Int = 9) = day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    private fun day(month: Int, day: Int) = LocalDate.of(2026, month, day)

    private fun lift(id: String, name: String, kg: Double, vararg reps: Int?) =
        ExerciseLog(id, name, Equipment.BARBELL, kg, 5, reps.toList())

    private fun workout(date: LocalDate, vararg logs: ExerciseLog) =
        Workout("w-$date", "a", "Workout A", WeightUnit.KG, at(date), at(date) + 3_600_000, logs.toList())

    private fun bench(date: LocalDate, volume: Int) = workout(date, lift("bench", "Bench Press", 100.0, volume / 100))

    private fun cards(state: AppState, today: LocalDate = wednesday) =
        progressCards(Model(state, now = at(today, 10), zone = zone)).byKey

    private fun lifted(vararg workouts: Workout) = freshState().copy(history = workouts.sortedByDescending { it.startedAt })

    private fun run(date: LocalDate, vararg meters: Int?) = ActivitySession("run-$date", at(date), ActivityRoutine("Run",
        meters.map { ActivityBlock("Running", 30, SportMetrics(distanceMeters = it)) }))

    @Test fun wednesdayComparesWithLastWednesdayAndNeverWithTheOldestWeek() {
        val card = cards(lifted(bench(day(10, 5), 10_000), bench(day(11, 16), 5_600), bench(day(11, 20), 9_000),
            bench(day(11, 23), 6_400))).getValue("volume")
        val week = requireNotNull(card.week)
        assertEquals(6_400.0, card.latest)
        assertEquals("+800 kg vs Mon–Wed last week", card.weekChange(week.current))
        assertEquals(5_600.0, week.current.comparison?.baseline)
        // First against last of the window is the bug this replaces.
        assertNull(card.change(8))
        val last = week.reading(day(11, 18))
        assertEquals(14_600.0, last.value)
        assertEquals("+14,600 kg vs the week of Nov 9", card.weekChange(last))
        assertEquals(card.points.map { it.value }, week.weeks.map { it.value })
    }

    @Test fun theLabelNamesTheElapsedDays() {
        val state = lifted(bench(day(11, 9), 1_000), bench(day(11, 16), 2_000), bench(day(11, 22), 3_000))
        fun label(today: LocalDate) = cards(state, today).getValue("volume").week?.current?.comparison
        assertEquals("last Monday", label(day(11, 23))?.label)
        assertEquals(2_000.0, label(day(11, 23))?.baseline)
        assertEquals("Mon–Sat last week", label(day(11, 28))?.label)
        assertEquals("last week", label(day(11, 29))?.label)
        assertEquals(5_000.0, label(day(11, 29))?.baseline)
    }

    @Test fun missingHistoryIsNotAZeroAndSaysWhenItUnlocks() {
        val state = lifted(bench(day(11, 20), 1_000))
        val early = cards(state).getValue("volume")
        assertEquals(0.0, early.latest)
        assertNull(early.points[early.points.size - 3].value)
        val current = requireNotNull(early.week).current
        assertNull(current.comparison)
        assertEquals("Comparison starts Nov 30, after a full week of history.", current.missing)
        val friday = requireNotNull(cards(state, day(11, 27)).getValue("volume").week)
        assertNull(friday.current.comparison)
        val monday = cards(state, day(11, 30)).getValue("volume")
        val week = requireNotNull(monday.week)
        assertNull(week.reading(day(11, 23)).comparison)
        assertEquals(listOf(0.0), week.fullWeekValues(monday.points))
        assertEquals("Same as last Monday", monday.weekChange(week.current))
    }

    @Test fun aWeekWithoutTrainingAfterTheFirstLogIsARecordedZero() {
        val card = cards(lifted(bench(day(11, 9), 1_000), bench(day(11, 24), 500))).getValue("volume")
        val week = requireNotNull(card.week)
        assertEquals(0.0, week.reading(day(11, 16)).value)
        assertEquals("+500 kg vs Mon–Wed last week", card.weekChange(week.current))
    }

    @Test fun firstUseExplainsTheCardAndTheGoalStartsAtZero() {
        val cards = cards(freshState())
        for (key in listOf("volume", "weekly-sets", "time", "running")) {
            assertNull(key, cards.getValue(key).latest)
            assertEquals("Nothing logged yet", cards.getValue(key).summary)
        }
        assertEquals(0.0, cards.getValue("sessions").latest)
        assertNull(cards.getValue("sessions").points.first().value)
        assertEquals("Train once this week to start a streak.", cards.getValue("streak").streakHistory?.context)
    }

    @Test fun volumeExplainsItsLiftsSetsAndDriversOverTheComparedDays() {
        val state = lifted(
            workout(day(11, 16), lift("bench", "Bench Press", 80.0, 5, 5), lift("squat", "Squat", 100.0, 5)),
            workout(day(11, 20), lift("squat", "Squat", 100.0, 50)),
            workout(day(11, 23), lift("bench", "Bench Press", 90.0, 5, 5), lift("squat", "Squat", 100.0, 10)),
        )
        val card = cards(state).getValue("volume")
        val week = requireNotNull(card.week)
        assertEquals(listOf("Squat" to 500.0, "Bench Press" to 100.0), week.drivers(week.current).map { it.label to it.delta })
        val lifts = week.groups(week.current, WeekSplit.EXERCISE)
        assertEquals(listOf(1_000.0, 900.0), lifts.map { it.value })
        assertEquals(100, lifts.sumOf { it.percent ?: 0 })
        assertEquals("90 kg × 5, 5", lifts.last().lines.single().detail)
        val session = week.groups(week.current, WeekSplit.SESSION).single()
        assertEquals(1_900.0, session.value, 0.0)
        assertEquals(listOf("Bench Press", "Squat"), session.lines.map { it.label })
        assertEquals(listOf("Bench Press"), week.records(week.current).map { it.name })
        assertEquals("Most from Squat · 1,000 kg · 1 lift record", card.weekLeader(week, week.current))
        assertEquals(day(11, 16), week.best?.start)
    }

    @Test fun weeklySetsAgreeAcrossMusclesExercisesAndSessions() {
        val manual = ActivitySession("manual", at(day(11, 24)), ActivityRoutine("Mixed", listOf(ActivityBlock("Strength", 10,
            SportMetrics(sets = listOf(StrengthSet("bench press", 5, 60_000), StrengthSet("Tire flip", 5)))))))
        val state = lifted(workout(day(11, 23), lift("bench", "Bench Press", 80.0, 5, null, 5), lift("squat", "Squat", 80.0, 5)))
            .copy(activitySessions = listOf(manual))
        val week = requireNotNull(cards(state).getValue("weekly-sets").week)
        for (split in WeekMetric.SETS.splits) assertEquals(5.0, week.groups(week.current, split).sumOf { it.value }, 0.0)
        assertEquals(mapOf("Chest" to 3.0, "Legs" to 1.0, "Other" to 1.0),
            week.groups(week.current, WeekSplit.MUSCLE).associate { it.label to it.value })
        assertEquals("2 sessions", week.groups(week.current, WeekSplit.EXERCISE).first().detail)
    }

    @Test fun timeSplitsBySportDayAndSession() {
        val state = lifted(bench(day(11, 23), 1_000)).copy(activitySessions = listOf(run(day(11, 24), 5_000, null)))
        val week = requireNotNull(cards(state).getValue("time").week)
        assertEquals(120.0, week.current.value)
        assertEquals(setOf("Strength" to 60.0, "Running" to 60.0),
            week.groups(week.current, WeekSplit.SPORT).map { it.label to it.value }.toSet())
        assertEquals(listOf("Tue, Nov 24", "Mon, Nov 23"), week.groups(week.current, WeekSplit.DAY).map { it.label })
        assertEquals(listOf("Run", "Workout A"), week.groups(week.current, WeekSplit.SESSION).map { it.label })
    }

    @Test fun shortRunsNeverAddUpToAMilestone() {
        val state = freshState().copy(activitySessions = listOf(run(day(11, 24), 3_000, 2_500), run(day(11, 17), null)))
        val card = cards(state).getValue("running")
        val week = requireNotNull(card.week)
        assertEquals(5.5, card.latest)
        assertNull(card.weekChange(week.current))
        val prior = run(day(11, 9), 2_000)
        val incomplete = cards(state.copy(activitySessions = state.activitySessions + prior)).getValue("running")
        assertNull(incomplete.weekChange(requireNotNull(incomplete.week).current))
        val recorded = cards(state.copy(activitySessions = listOf(state.activitySessions.first(), prior))).getValue("running")
        assertEquals("+5.5 km vs Mon–Wed last week", recorded.weekChange(requireNotNull(recorded.week).current))
        assertEquals(2, week.groups(week.current, WeekSplit.RUN).size)
        assertEquals("Longest run · 3 km", card.weekLeader(week, week.current))
        assertTrue(week.milestones().all { it.reached == null })
        val far = cards(state.copy(activitySessions = state.activitySessions + run(day(9, 1), 10_000))).getValue("running").week
        assertEquals(listOf("Sep 1, 2026", "Sep 1, 2026", null, null), far?.milestones()?.map { it.reached })
        assertEquals(10_000.0, far?.longest?.value)
    }

    @Test fun streaksListPastRunsAndTheBestOne() {
        val monday = day(11, 23)
        val days = listOf(10L, 9L, 8L, 4L, 2L, 1L).map { monday.minusWeeks(it).plusDays(2) }
        val runs = weekRuns(days, wednesday)
        assertEquals(listOf(2, 1, 3), runs.map { it.weeks })
        assertEquals(listOf(true, false, false), runs.map { it.current })
        assertEquals("Nov 9 – now", runs.first().dates)
        assertEquals("Sep 14 – Oct 4", runs.last().dates)
        val history = StreakHistory(listOf(List(3) { 0 }), longestWeekRun(days), runs)
        assertEquals("Personal best · 3 weeks · 1 week to match it. Train by Sunday to keep your streak.", history.context)
        assertEquals(listOf(2, 3), history.shownRuns(1).map { it.weeks })
        assertFalse(weekRuns(listOf(monday.minusWeeks(2)), wednesday).single().current)
    }
}
