package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.feature.food.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId

class FoodPatternsTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = "2026-11-25"
    private val food = Food("a", "Oats", kcal = 360.0, source = FoodSource.OWN)
    private fun row(age: Int, minute: Int = 480, grams: Double = 60.0): FoodEntry {
        val day = plusDays(today, -age.toLong())
        return entryOf(food, grams, "$age-$minute", requireNotNull(atOfDay(day, minute, zone)), day)
    }
    private val mondays = listOf(2, 9, 16, 23).map { row(it) }
    private fun patterns(entries: List<FoodEntry>, schedules: List<Daily> = emptyList()) =
        foodPatterns(entries, today, zone, schedules) { food }

    @Test fun threeWeeksIncludingTheLatestWithOneOutlier() {
        val log = mondays.take(3) + row(23, 720, 120.0) + row(0) + row(30)
        assertEquals(PatternSchedule(listOf(1), 480, 60.0, 3), patterns(log).single().schedule)
        assertNull(patterns(mondays.drop(1)).single().schedule)
        assertNull(patterns(mondays.take(2) + row(16, 720) + row(23, 480, 140.0)).single().schedule)
    }

    @Test fun backfillsDuplicatesAndScheduledEntriesDoNotManufactureSchedules() {
        assertTrue(patterns(mondays.map { it.copy(daily = "d") }).isEmpty())
        assertNull(patterns(mondays.map { it.copy(day = dayBefore(it.day)) }).single().schedule)
        assertNull(patterns(mondays + row(2, 590)).single().schedule)
        val paused = Daily("d", "Breakfast", listOf(mealItemOf(row(1))), on = false)
        assertNull(patterns(mondays, listOf(paused)).single().schedule)
    }

    @Test fun recentDistinctDaysBeatRepeatedTapsAndOldHabits() {
        val other = food.copy(id = "b", name = "Skyr")
        val log = List(6) { row(3) } + listOf(row(21), row(26)) + listOf(row(1), row(2)).map { it.copy(foodId = "b") }
        val choices = usualAt(log, { if (it == "a") food else other }, row(0).at, zone)
        assertEquals(other, choices.first().food)
    }
}
