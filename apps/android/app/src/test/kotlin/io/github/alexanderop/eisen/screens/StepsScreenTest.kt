package io.github.alexanderop.eisen.screens

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StepsScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun quickEntryPersistsAndOnlyPinningAddsItToToday() = with(app.screen) {
        tap("Quick actions")
        tap("Log steps")
        tap("Daily steps")
        type("7250")
        tap("Save steps")
        app.restart()
        has("Choose progress cards")
        tab("Progress")
        has("7,250 steps today")
        tap("Pin Steps to Today")
        tab("Today")
        has("Steps", "7,250")
        tap("Steps")
        tap("Set daily goal")
        tap("Steps per day")
        type("8000")
        tap("Save goal")
        has("750 to go", "7,250 steps")
        tap("Close")
        app.restart()
        has("750 to go")
        tap("Steps")
        tap("Edit steps")
        tap("Remove entry")
        has("No entry today")
        tap("Remove from Today")
        has("Choose progress cards")
        assertEquals(8000, persistedState().stepGoal)
        assertEquals(emptyMap<String, Int>(), persistedState().dailySteps)
    }

    @Test fun addFromGalleryAndFillYesterdayWithoutInventingATotalForToday() = with(app.screen) {
        tap("Choose progress cards")
        tap("Add card")
        tap("Add Steps")
        tap("Save layout")
        tap("Steps")
        tap("Log steps")
        tap("Yesterday")
        tap("Daily steps")
        type("6431")
        tap("Save steps")
        tap("28 days")
        has("No entry today", "6,431 avg · 1 day logged", "6,431 steps")
        tap("Close")
        assertEquals(mapOf("2026-11-24" to 6431), persistedState().dailySteps)
    }
}
