package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PersonalCardsScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun firstFoodCanBeLoggedAgainWithConfirmation() = with(app.screen) {
        tap("Add a card")
        tap("Add Top 5 foods")
        tap("Save layout")
        tap("Top 5 foods")
        has("No foods in the last 28 days")
        tap("Log food")
        tap("Put Banana on the plate")
        tap("Log 1 food · 105 kcal")
        tab("Today")
        tap("Top 5 foods")
        has("Total protein", "1 day")
        tap("Log Banana again")
        has("Add 105 kcal to the plate")
        assertEquals(1, persistedState().foodLog.size)
        tap("Add 105 kcal to the plate")
        tap("Log 1 food · 105 kcal")
        assertEquals(2, persistedState().foodLog.size)
        app.restart()
        tap("Top 5 foods")
        has("1 day", "210")
    }

    @Test @Fixture("food-history")
    fun nutritionPresetRanksFoodsAndLetsMeSelectAnotherPortion() = with(app.screen) {
        tap("Edit cards")
        tap("My templates")
        tap("Preview Nutrition")
        tap("Use layout")
        tap("Save layout")
        tap("Top 5 foods")
        has("Log Apple again", "14 days")
        tap("Share food rotation")
        await(Regex("My food rotation, Apple, Banana.*"))
        back()
        has("Log Apple again")
        onNode(hasText("Banana") and isSelectable()).performScrollTo().performClick()
        waitForIdle()
        has("Log Banana again")
        tap("Log Banana again")
        has("Add 105 kcal to the plate")
    }

    @Test @Fixture("lifter")
    fun strengthPresetShowsActualSetsAndEstimatesAndCanSwitchLifts() = with(app.screen) {
        tap("Edit cards")
        tap("My templates")
        tap("Preview Strength")
        tap("Use layout")
        tap("Save layout")
        app.restart()
        tap("Big three")
        has("Heaviest sets · All time", "Log a weighted set of Squat to see it here.", "140 kg × 5")
        tap("Close")
        tap("Estimated 1RM")
        has("Recent workouts", "105 kg")
        tap("Hack Squat")
        tap("Update card")
        app.restart()
        assertEquals(listOf("big-three", "1rm:hackSquat", "rep-records:bench"), persistedState().todayLayout?.pins?.take(3))
        tap("Rep records")
        has("5 reps", "90 kg")
    }
}
