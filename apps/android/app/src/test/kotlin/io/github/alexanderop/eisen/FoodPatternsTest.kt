package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.feature.food.*
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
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

    @Test fun dismissedFoodStaysHiddenAfterRestartAndNewLogsButOtherFoodsAndManualReviewRemain() {
        val other = food.copy(id = "b", name = "Skyr")
        val log = mondays + mondays.map { it.copy(id = "b-" + it.id, foodId = other.id, name = other.name) }
        val state = freshState().copy(foods = listOf(food, other), foodLog = log)
        val now = requireNotNull(atOfDay(today, 600, zone))
        val env = Env(now, zone = zone) { "new" }
        val opened = update(Msg.Food.Open, Model(state, now = now, zone = zone), env).first
        fun prompt(model: Model) = foodPatternPrompt(diaryPatterns(model), model.state.dismissedFoodPatterns)
        assertEquals(food.id, prompt(opened)?.food?.id)
        val (dismissed, cmds) = update(Msg.Food.DismissPattern(food.id), opened, env)
        assertEquals(setOf(food.id), dismissed.state.dismissedFoodPatterns)
        assertEquals(other.id, prompt(dismissed)?.food?.id)
        assertEquals(state.foodLog, dismissed.state.foodLog)
        assertEquals(state.dailies, dismissed.state.dailies)
        assertTrue(Cmd.Save(dismissed.state) in cmds)
        val duplicate = update(Msg.Food.DismissPattern(food.id), dismissed, env)
        assertEquals(dismissed.state, duplicate.first.state)
        assertFalse(duplicate.second.any { it is Cmd.Save })
        assertEquals(dismissed.state, update(Msg.Food.DismissPattern("missing"), dismissed, env).first.state)

        // The exact state written to disk (or taken through a backup) still remembers the product.
        val restored = requireNotNull(decodeState(backupJson(dismissed.state)))
        assertEquals(setOf(food.id), restored.dismissedFoodPatterns)
        val (started, _) = init(Flags(restored, null, false, Notifications(false, false), now = now, zone = zone))
        val restarted = update(Msg.Food.Open, started, env).first
        assertEquals(other.id, prompt(restarted)?.food?.id)
        assertTrue(diaryPatterns(restarted).any { it.food.id == food.id && it.schedule != null })
        val manual = update(Msg.Food.SchedulePattern(food.id), restarted, env).first
        assertTrue(manual.food.sheet is FoodSheet.Daily)
        assertTrue(manual.state.dailies.isEmpty())

        // Even when the 28-day pattern entirely disappears and later returns, the choice is not time-limited.
        val gap = plusDays(today, 60)
        val gapNow = requireNotNull(atOfDay(gap, 600, zone))
        assertNull(prompt(restarted.copy(now = gapNow)))
        val newerRows = mondays.map { row ->
            val day = plusDays(row.day, 63)
            row.copy(id = "new-" + row.id, day = day, at = requireNotNull(atOfDay(day, 480, zone)))
        }
        val later = restarted.copy(state = restored.copy(foodLog = log + newerRows), now = requireNotNull(atOfDay(plusDays(today, 63), 600, zone)))
        assertTrue(diaryPatterns(later).any { it.food.id == food.id && it.schedule != null })
        assertNull(prompt(later))
    }

    @Test fun recentDistinctDaysBeatRepeatedTapsAndOldHabits() {
        val other = food.copy(id = "b", name = "Skyr")
        val log = List(6) { row(3) } + listOf(row(21), row(26)) + listOf(row(1), row(2)).map { it.copy(foodId = "b") }
        val choices = usualAt(log, { if (it == "a") food else other }, row(0).at, zone)
        assertEquals(other, choices.first().food)
    }
}
