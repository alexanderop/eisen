package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.WeightEntry
import io.github.alexanderop.eisen.feature.workout.ExerciseLog
import io.github.alexanderop.eisen.feature.workout.Workout
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class HistoryRangeTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 11, 25)
    private fun at(day: LocalDate) = day.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()

    @Test fun rollingMonthsUseCalendarDatesAndExcludeTheFuture() {
        val end = LocalDate.of(2028, 3, 31)
        assertEquals(LocalDate.of(2028, 2, 29), HistoryRange.MONTH.start(end))
        assertEquals(LocalDate.of(2027, 12, 31), HistoryRange.THREE_MONTHS.start(end))
        assertEquals(LocalDate.of(2027, 3, 31), HistoryRange.YEAR.start(end))
        assertTrue(HistoryRange.MONTH.contains(LocalDate.of(2028, 2, 29), end))
        assertFalse(HistoryRange.MONTH.contains(LocalDate.of(2028, 2, 28), end))
        assertFalse(HistoryRange.YEAR.contains(end.plusDays(1), end))
    }

    @Test fun longHistoryUsesAllRecordedDataAndKeepsShortCardSummaries() {
        val recent = (0L..19L).map(today::minusDays)
        val before = listOf(today.minusMonths(2), today.minusMonths(7))
        val days = (recent + before + today.minusMonths(13) + today.plusDays(1)).sorted()
        val bench = ExerciseLog("bench", "Bench Press", Equipment.BARBELL, 80.0, 5, listOf(5, 5, 5))
        val state = freshState().copy(
            weights = days.map { WeightEntry(it.toString(), 80.0, at(it)) },
            foodLog = days.mapIndexed { i, day -> FoodEntry("food$i", name = "Meal", kcal = 500, protein = 30.0, at = at(day), day = day.toString()) },
            dailySteps = days.associate { it.toString() to 6000 },
            history = days.mapIndexed { i, day -> Workout("workout$i", "a", "A", WeightUnit.KG, at(day), at(day) + 60_000, listOf(bench)) }.asReversed(),
        )
        val model = Model(state, now = at(today), zone = zone)
        val compact = progressCards(model).byKey.getValue("weight")
        val detailed = progressCards(model, expandedHistory = true).byKey
        val weight = detailed.getValue("weight")
        assertEquals(12, compact.points.size)
        assertEquals(compact.points.last().weight, weight.points.last().weight)
        for (key in listOf("weight", "weight-trend", "lift:bench:LOAD", "energy", "protein", "steps")) {
            val card = detailed.getValue(key)
            val month = card.history(HistoryRange.MONTH, today).filter { it.value != null }.map { it.date }
            val quarter = card.history(HistoryRange.THREE_MONTHS, today).filter { it.value != null }.map { it.date }
            val year = card.history(HistoryRange.YEAR, today).filter { it.value != null }.map { it.date }
            assertEquals(key, recent.sorted(), month)
            assertEquals(key, (recent + before.first()).sorted(), quarter)
            assertEquals(key, (recent + before).sorted(), year)
        }
        assertTrue(detailed.getValue("sessions").history(HistoryRange.YEAR, today).size > 50)
        assertNull(detailed.getValue("energy").history(HistoryRange.YEAR, today).first().value)
    }
}
