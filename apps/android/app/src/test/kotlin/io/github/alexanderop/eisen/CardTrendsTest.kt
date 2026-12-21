package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.WeightEntry
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.workout.LiftGoal
import io.github.alexanderop.eisen.feature.workout.ExerciseLog
import io.github.alexanderop.eisen.feature.workout.Workout
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class CardTrendsTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val day = LocalDate.of(2026, 11, 25)
    private val now = day.atStartOfDay(zone).toInstant().toEpochMilli()
    private val model = Model(freshState(), now = now, zone = zone)

    @Test fun goalMilestonesInterpolateBeforeConvertingToDisplayUnits() {
        val goal = LiftGoal(100.0, "2027-01-01", "2026-10-01", 80.0)
        val kg = LiftTarget("bench", "Bench Press", null, goal, WeightUnit.KG)
        assertEquals("85 kg", kg.milestone(.25f))
        assertEquals("198.4 lb", kg.copy(unit = WeightUnit.LB).milestone(.5f))
        assertEquals("220.5 lb", kg.copy(unit = WeightUnit.LB).milestone(1f))
    }

    @Test fun bestRunCountsDistinctLocalMondaysAndSkipsBreaks() {
        val monday = LocalDate.of(2025, 12, 22)
        assertEquals(0, longestWeekRun(emptyList()))
        assertEquals(3, longestWeekRun(listOf(6L, 7L, 14L, 0L, 35L, 42L).map(monday::plusDays)))
        val history = progressCards(model).byKey.getValue("streak").streakHistory
        assertEquals(12, history?.sessions?.size)
        assertEquals(listOf(0, 0, 0), history?.sessions?.last())
    }

    @Test fun averageUsesSevenCalendarDaysEvenAtTheEdgeOfTheChart() {
        val weights = (0..17).map { i ->
            WeightEntry(day.minusDays(17L - i).toString(), 80.0 + i, now)
        }
        val card = progressCards(model.copy(state = model.state.copy(weights = weights))).byKey.getValue("weight")
        assertEquals(12, card.points.size)
        assertEquals(83.0, requireNotNull(card.points.first().weight).average, .001)
        assertEquals(94.0, requireNotNull(card.points.last().weight).average, .001)
        val sparse = rollingWeights(listOf(CardPoint(day.minusDays(7), 70.0), CardPoint(day, 80.0)))
        assertEquals(listOf(70.0, 80.0), sparse)
    }

    @Test fun foodContributionsFollowTheSelectedDayAndKeepGaps() {
        val food = FoodEntry("1", name = "Egg", kcal = 120, protein = 10.0, at = now, day = day.toString())
        val meals = listOf(food, food.copy(id = "2", name = "Rice", day = day.minusDays(2).toString()))
        val cards = progressCards(model.copy(state = model.state.copy(foodLog = meals))).byKey
        val days = cards.getValue("protein").points.takeLast(3)
        assertEquals(listOf("Rice", null, "Egg"), days.map { it.sources.singleOrNull()?.label })
        assertNull(days[1].value)
        val sources = cards.getValue("protein-sources").mix
        assertEquals(days.map { it.date to it.sources }, sources?.daily?.takeLast(3))
        assertEquals(28, cards.getValue("training-mix").mix?.daily?.size)
    }

    @Test fun eachSameDaySessionKeepsItsOwnSetsIncludingCorrections() {
        val log = ExerciseLog("bench", "Bench Press", Equipment.BARBELL, 80.0, 5, listOf(5, null, 4))
        val one = Workout("first", "a", "A", WeightUnit.KG, now - 60_000, now, listOf(log))
        val two = one.copy(id = "second", startedAt = now, exercises = listOf(
            log.copy(sets = listOf(3, 5), setWeights = listOf(90.0, 85.0))))
        val cards = progressCards(model.copy(state = model.state.copy(history = listOf(two, one))))
        val card = cards.byKey.getValue("lift:bench:LOAD")
        assertEquals(listOf(9, 8), card.points.map { it.lift?.reps })
        assertEquals(listOf(720.0, 695.0), card.points.map { it.lift?.volume })
        assertEquals("+5 kg", card.change(card.points.first(), card.points.last()))
    }
}
