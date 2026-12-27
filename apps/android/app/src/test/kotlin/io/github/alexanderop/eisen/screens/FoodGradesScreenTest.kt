package io.github.alexanderop.eisen.screens

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FoodGradesScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test @Fixture("food-history")
    fun overviewOpensFromProgressAndPreservesUnknownCalories() = with(app.screen) {
        tab("Progress")
        tap("Pin Food grades to Today")
        tab("Today")
        tap("Food grades")
        tap(Regex("Ungraded · .*%"))
        has("Ungraded foods", "Oats, rolled")
        tap("Show all")
        has("All foods")
        back()
        has("Food grades")
    }

    @Test @Fixture("food-history")
    fun missingGradesPreviewCanBeCancelledAndCopiedWithoutBarcodes() = with(app.screen) {
        tab("Food")
        val before = persistedState().foodLog
        tap("Food grades")
        tap("Request missing grades (3)")
        has("Grade requests")
        tap("Cancel")
        tap(Regex("Ungraded · .*%"))
        tap("Request missing grades (3)")
        tap("Include product barcodes")
        tap("Copy 3 requests")
        val copied = org.robolectric.RuntimeEnvironment.getApplication()
            .getSystemService(android.content.ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text.toString()
        org.junit.Assert.assertTrue("Oats, rolled" in copied && "Skyr Natur" in copied && "Cottage cheese, 2% fat" in copied)
        org.junit.Assert.assertFalse("4056489000006" in copied || "Banana" in copied || "kcal" in copied)
        tap("Done")
        has("Ungraded foods")
        tap("Close")
        assertEquals(before, persistedState().foodLog)
    }

    @Test fun firstVisitReturnsToAnEmptyDiary() = with(app.screen) {
        tab("Food")
        tap("Food grades")
        has("No foods logged in this period")
        tap("Close")
        has("Your first meal")
    }

    @Test @Fixture("food-history") @Config(qualifiers = "w320dp-h740dp-xhdpi", fontScale = 2f)
    fun reviewAndCompareWithoutEditingTheLog() = with(app.screen) {
        tab("Food")
        val before = persistedState().foodLog
        tap("Food grades")
        tap("12 months")
        tap(Regex("D · .*%"))
        has("No matching foods. Choose another period or show all.")
        tap("Show all")
        tap(Regex("A · .*%"))
        tap("Most calories")
        tap("Banana")
        tap("Compare with another logged food")
        tap("Apple · A")
        has(Regex("Per 100 g · Banana .* vs Apple .*"))
        back()
        has("Grade A foods")
        tap("Close")
        assertEquals(before, persistedState().foodLog)
    }

    @Test @Fixture("food-history")
    fun pinKeepsTheChosenGradeAndPeriodAcrossRestart() = with(app.screen) {
        tab("Food")
        tap("Food grades")
        tap("12 months")
        tap(Regex("B · .*%"))
        tap("Pin Frequent B foods · 12 months to Today")
        has("On Today · Frequent B foods · 12 months")
        tap("Close")
        app.restart()
        tap("Frequent foods")
        has("Grade B foods", "On Today · Frequent B foods · 12 months")
        tap("30 days")
        tap("Close")
        has("Grade B · 12 months")
        tap("Frequent foods")
        tap("30 days")
        tap("Update card")
        has("Grade B · 30 days")
        tap("Frequent foods")
        tap("Remove from Today")
        gone("Frequent foods")
    }
}
