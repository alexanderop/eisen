package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CardDetailScreenTest {
    @get:Rule val app = EisenApp("lifter")

    private fun Screen.pinAndOpen(title: String) {
        tab("Progress")
        tap("Pin $title to Today")
        tab("Today")
        tap(title)
    }

    private fun Screen.pickRow(text: String) {
        onNode(hasText(text) and isSelectable()).performScrollTo().performClick()
        waitForIdle()
    }

    @Test fun muscleRowsSelectAndClearTheMap() = with(app.screen) {
        pinAndOpen("Sets by muscle group")
        has("Front", "Back", "By group")
        tap("7 days")
        pickRow("Legs")
        has(Regex("28% of all sets .*"))
        pickRow("Legs")
        has("3 of 7 groups trained")
    }

    @Test fun liftRangeAndDragSelectTheUnderlyingSets() = with(app.screen) {
        pinAndOpen("Bench Press")
        has("Nov 18 · Session 6 of 6", "Replay", "25 reps × 90 kg · 2,250 kg total volume")
        onNode(hasContentDescription("4 sessions") and isSelectable()).performScrollTo().performClick()
        waitForIdle()
        has("Nov 18 · Session 4 of 4")
        find("Bench Press history").performTouchInput { swipeLeft() }
        has("Nov 4 · Session 1 of 4", "22 reps × 85 kg · 1,870 kg total volume")
        tap("Replay")
        mainClock.advanceTimeBy(4_000)
        has("Nov 18 · Session 4 of 4", "Replay")
        tap("Nov 13")
        has("Nov 13 · Session 3 of 4")
        tap("Close")
        has("Bench Press")
    }

    @Test @Config(fontScale = 2f, qualifiers = "w360dp-h760dp-xhdpi")
    fun largeTextKeepsSessionRangesAccessible() = with(app.screen) {
        pinAndOpen("Bench Press")
        has("Sessions", "12 sessions")
        onNode(hasContentDescription("4 sessions") and isSelectable()).performScrollTo().performClick()
        waitForIdle()
        has("Nov 18 · Session 4 of 4")
    }

    @Test fun sportSelectionFiltersWeeklyBreakdown() = with(app.screen) {
        pinAndOpen("Training mix")
        has("All sports by week")
        pickRow("Strength")
        has("Strength by week", "Show all")
        tap("Show all")
        has("All sports by week")
    }

    @Test fun streakShowsActiveDaysAndRecord() = with(app.screen) {
        pinAndOpen("Week streak")
        has("Week streak history")
        has(Regex("Personal best · .*"))
        tap("4 weeks")
        has("Week starting Monday")
    }

    @Test @Fixture("food-weight")
    fun aFoodGapAndLoggedDayAreDifferent() = with(app.screen) {
        pinAndOpen("Protein")
        has("No entry today")
        pickRow("Nov 22")
        has("Protein sources · Nov 22", "Lunch", "Dinner")
        pickRow("Nov 25")
        gone("Protein sources · Nov 22")
    }

    @Test @Fixture("food-weight")
    fun weightDetailsKeepTheAverageAcrossRanges() = with(app.screen) {
        pinAndOpen("Body weight")
        val average = texts().first { it.startsWith("7-day average") }
        tap("4 readings")
        has(average)
        tap("12 readings")
        has(average)
    }
}
