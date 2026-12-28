package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.*
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.exportJson
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.feature.food.WeightEntry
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
        onNode(hasContentDescription("3 months") and isSelectable()).performScrollTo().performClick()
        waitForIdle()
        has("Nov 18 · Session 6 of 6")
        find("Bench Press history").performTouchInput { swipeLeft() }
        has("Oct 26 · Session 1 of 6", "25 reps × 80 kg · 2,000 kg total volume")
        tap("Replay")
        mainClock.advanceTimeBy(6_000)
        has("Nov 18 · Session 6 of 6", "Replay")
        tap("Nov 13")
        has("Nov 13 · Session 5 of 6")
        tap("Close")
        has("Bench Press")
    }

    @Test @Config(fontScale = 2f, qualifiers = "w360dp-h760dp-xhdpi")
    fun largeTextKeepsMonthRangesAccessible() = with(app.screen) {
        pinAndOpen("Bench Press")
        has("Months", "12 months")
        onNode(hasContentDescription("3 months") and isSelectable()).performScrollTo().performClick()
        waitForIdle()
        has("Nov 18 · Session 6 of 6")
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
        tap("1 month")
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
        val model = Eisen.model
        val older = WeightEntry("2026-09-10", 99.0, NOW)
        runOnUiThread { Eisen.dispatch(Msg.Data.Import(exportJson(model.copy(state = model.state.copy(weights = model.state.weights + older))))) }
        waitForIdle()
        pinAndOpen("Body weight")
        val average = texts().first { it.startsWith("7-day average") }
        has("1 month", "3 months", "12 months")
        gone("Sep 10")
        tap("3 months")
        has(average, "Sep 10")
        tap("12 months")
        has(average, "Sep 10")
        tap("1 month")
        has(average)
        gone("Sep 10")
    }

    @Test @Fixture("food-weight")
    fun anEmptyMonthCanRecoverByChoosingALongerRange() = with(app.screen) {
        val model = Eisen.model
        val older = WeightEntry("2026-09-10", 99.0, NOW)
        runOnUiThread { Eisen.dispatch(Msg.Data.Import(exportJson(model.copy(state = model.state.copy(weights = listOf(older)))))) }
        waitForIdle()
        pinAndOpen("Body weight")
        has("No entries in this time range", "1 month", "3 months", "12 months")
        tap("3 months")
        has("Scale · Sep 10", "99 kg")
        tap("1 month")
        has("No entries in this time range")
    }
}
