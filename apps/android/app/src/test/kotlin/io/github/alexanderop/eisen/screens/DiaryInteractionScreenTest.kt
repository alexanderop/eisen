package io.github.alexanderop.eisen.screens

import org.junit.Assert.assertEquals
import androidx.compose.ui.test.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DiaryInteractionScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun changingASelectedFoodReplacesItsPortionAndOnlyLogCountsIt() = with(app.screen) {
        tab("Food")
        tap("Add food")
        tap("Put Banana on the plate")
        tap("Put Oats, rolled on the plate")
        tap("Oats, rolled")
        tap("amount 80 g")
        type("40")
        done()
        tap("Update selection")
        has("Edit portions", "Log 2 foods · 257 kcal")
        assertEquals(json("[]"), saved("foodLog"))
        tap("Log 2 foods · 257 kcal")
        has("2,143 kcal left")
        assertEquals(json("[[118,105],[40,152]]"), savedRows("foodLog", "amount", "kcal"))
        tap("10:00, 2 foods, 257 kcal")
        tap("Remove from diary")
        has("2,400 kcal left")
        tap("Undo")
        assertEquals(json("[[118,105],[40,152]]"), savedRows("foodLog", "amount", "kcal"))
    }

    @Test fun quickCaloriesFromTodayCanBeCancelled() = with(app.screen) {
        tap("Quick kcal")
        has("Add 0 kcal")
        back()
        has("Your first meal")
        assertEquals(json("[]"), saved("foodLog"))
    }

    @Test fun scheduleFromManageDoesNotChangeTheDiary() = with(app.screen) {
        tab("Food")
        tap("Manage")
        tap("Schedules")
        tap("Schedule food")
        tap("Search foods")
        type("Banana")
        tap("Choose Banana")
        has("Weekdays", "Time 08:00", "From tomorrow · Confirmation required")
        tap("Save schedule")
        has("08:00 · Weekdays · asks first")
        onNodeWithTag("meal-picture:BANANA", useUnmergedTree = true).assertExists()
        tap("08:00 · Weekdays · asks first")
        tap("Edit")
        onNodeWithTag("food-picture:BANANA", useUnmergedTree = true).assertExists()
        assertEquals(json("[]"), saved("foodLog"))
    }

    @Test fun schedulingAnEditedPortionLeavesTheOriginalEntryAlone() = with(app.screen) {
        tab("Food")
        tap("Add food")
        tap("Put Banana on the plate")
        tap("Log 1 food · 105 kcal")
        tap("Banana, 118 g, 105 kcal")
        tap("amount 118 g")
        type("80")
        done()
        tap("Schedule this food…")
        has("80 g Banana")
        tap("Save schedule")
        assertEquals(json("[[80]]"), savedRows("dailies.0.items", "amount"))
        assertEquals(json("[[118]]"), savedRows("foodLog", "amount"))
    }

    @Test fun entryEditorOffersRemovalAndUndo() = with(app.screen) {
        tab("Food")
        tap("Add food")
        tap("Put Banana on the plate")
        tap("Log 1 food · 105 kcal")
        tap("Banana, 118 g, 105 kcal")
        tap("Remove from diary")
        has("Deleted Banana", "2,400 kcal left")
        tap("Undo")
        has("Banana, 118 g, 105 kcal")
    }
}
