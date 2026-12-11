package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.GoalDirection
import io.github.alexanderop.eisen.feature.food.Streak
import io.github.alexanderop.eisen.feature.food.kcalStreak
import io.github.alexanderop.eisen.feature.food.onGoal
import io.github.alexanderop.eisen.feature.food.streakText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The calorie streak: which day lands on the goal in which direction, the run up to today, and its words. */
class StreakTest {
    private fun eaten(day: String, kcal: Int) = FoodEntry(id = "$day-$kcal", name = "Quick kcal", kcal = kcal, at = 0, day = day)
    private val today = "2026-11-25"

    @Test fun `a day lands on goal within a tenth, in the direction of the weight goal`() {
        // Maintaining 2,600: 2,340 to 2,860.
        assertTrue(onGoal(2600, 2600, GoalDirection.MAINTAIN))
        assertTrue(onGoal(2340, 2600, GoalDirection.MAINTAIN))
        assertTrue(onGoal(2860, 2600, GoalDirection.MAINTAIN))
        assertFalse(onGoal(2339, 2600, GoalDirection.MAINTAIN))
        assertFalse(onGoal(2861, 2600, GoalDirection.MAINTAIN))
        // Gaining: the goal has to be reached.
        assertTrue(onGoal(2600, 2600, GoalDirection.GAIN))
        assertTrue(onGoal(2860, 2600, GoalDirection.GAIN))
        assertFalse(onGoal(2599, 2600, GoalDirection.GAIN))
        // Losing: no more than the goal.
        assertTrue(onGoal(2340, 2600, GoalDirection.LOSE))
        assertFalse(onGoal(2601, 2600, GoalDirection.LOSE))
        assertFalse(onGoal(2339, 2600, GoalDirection.LOSE))
    }

    @Test fun `nothing logged or no goal is never on goal`() {
        assertFalse(onGoal(0, 2600, GoalDirection.LOSE))
        assertFalse(onGoal(2600, null, GoalDirection.MAINTAIN))
        assertFalse(onGoal(2600, 0, GoalDirection.MAINTAIN))
        assertEquals(Streak(0, false, 0), kcalStreak(listOf(eaten(today, 2600)), null, GoalDirection.MAINTAIN, today))
        assertNull(streakText(Streak(3, true, 3), null))
    }

    @Test fun `the run counts up to today once today lands, else up to yesterday`() {
        val log = listOf(eaten("2026-11-22", 2600), eaten("2026-11-23", 2500), eaten("2026-11-24", 1300), eaten("2026-11-24", 1350))
        assertEquals(Streak(3, false, 3), kcalStreak(log, 2600, GoalDirection.MAINTAIN, today))
        assertEquals(Streak(4, true, 4), kcalStreak(log + eaten(today, 2600), 2600, GoalDirection.MAINTAIN, today))
        // Today past the goal breaks nothing yet: the run up to yesterday stands.
        assertEquals(Streak(3, false, 3), kcalStreak(log + eaten(today, 4000), 2600, GoalDirection.MAINTAIN, today))
    }

    @Test fun `a day missed or off goal ends a run, and the best run is kept`() {
        val log = listOf(
            eaten("2026-11-15", 2600), eaten("2026-11-16", 2600), eaten("2026-11-17", 2600), eaten("2026-11-18", 2600),
            // the 19th not logged
            eaten("2026-11-20", 2600), eaten("2026-11-21", 2600),
            eaten("2026-11-22", 3500), // off goal
            eaten("2026-11-23", 2600), eaten("2026-11-24", 2600),
        )
        assertEquals(Streak(2, false, 4), kcalStreak(log, 2600, GoalDirection.MAINTAIN, today))
        // A day after today (a wrong clock) counts for nothing.
        assertEquals(Streak(2, false, 4), kcalStreak(log + eaten("2026-11-26", 2600), 2600, GoalDirection.MAINTAIN, today))
    }

    @Test fun `the streak in words`() {
        assertEquals("Land on your goal today to start a streak", streakText(Streak(0, false, 0), 2600))
        assertEquals("Land on your goal today to start a streak · best 5", streakText(Streak(0, false, 5), 2600))
        assertEquals("1 day on goal", streakText(Streak(1, true, 1), 2600))
        assertEquals("5 days in a row on goal", streakText(Streak(5, true, 5), 2600))
        assertEquals("5 days in a row on goal · today keeps it going · best 9", streakText(Streak(5, false, 9), 2600))
    }
}
