package io.github.alexanderop.eisen.screens

import android.os.SystemClock
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FoodPatternsScreenTest {
    @get:Rule val app = EisenApp("food-patterns")

    @Test fun reviewStartsWithConfirmationAndAutomaticRequiresAnExplicitChoice() = with(app.screen) {
        tab("Food")
        val history = saved("foodLog")
        tap("Review food patterns")
        has("20 of 20 days matched this schedule", "Banana")
        tap("Review schedule")
        has("Weekdays · 08:15", "From tomorrow · Confirmation required")
        tap("Automatically")
        tap("Save schedule")
        has("08:15 · Weekdays · logs itself")
        assertEquals(history, saved("foodLog"))
        app.restart()
        tab("Food")
        gone("Review food patterns")
        tap("Manage")
        tap("Food patterns")
        has("20 days · Scheduled")
        gone("Review schedule")
        tap("Close")
        assertEquals(450.0, persistedState().dailies.single().items.single().amount)
        SystemClock.setCurrentTimeMillis(NOW + 86_400_000L)
        app.restart()
        tab("Food")
        has("2,130 kcal left")
        tap("Add Banana 118 g again")
        has("2,025 kcal left")
        assertEquals(1, persistedState().foodLog.count { it.daily != null })
    }

    @Test fun dismissKeepsManageAndClosingADraftDoesNotCreateASchedule() = with(app.screen) {
        tab("Food")
        tap("Stop suggesting this food")
        gone("Review food patterns")
        tab("Today")
        tab("Food")
        gone("Review food patterns")
        app.restart()
        tab("Food")
        gone("Review food patterns")
        tap("Manage")
        tap("Food patterns")
        tap("Review schedule")
        tap("Automatically")
        tap("Close")
        assertTrue(persistedState().dailies.isEmpty())
        assertEquals(setOf("off:4056489000006"), persistedState().dismissedFoodPatterns)
    }

    @Test @Fixture("food")
    fun noHistoryStillAllowsManualScheduling() = with(app.screen) {
        tab("Food")
        tap("Manage")
        tap("Food patterns")
        has("No repeats yet")
        tap("Manage schedules")
        has("Schedule food")
    }
}
