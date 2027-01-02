package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h900dp-xhdpi")
class WeightInsightsScreenTest {
    @get:Rule val app = EisenApp("food-weight")

    @Test fun linkedChartsBrowseTheSameDateAndKeepTheLog() = with(app.screen) {
        val before = persistedState()
        tab("Progress")
        tap("Body")
        tap("7 days")
        gone("Week in context")
        tap("Show all numbers")
        has("Weight (kg)", "Energy (kcal)", "Week in context", "Today is still in progress.")
        tap("Previous insight day")
        has("Nov 24", "Week in context")
        gone("Today is still in progress.")
        onNode(hasContentDescription("Daily calories, goal and estimated expenditure")).performScrollTo()
            .assert(SemanticsMatcher("Both charts select Nov 24") {
                it.config[SemanticsProperties.StateDescription].startsWith("Nov 24 · Scale ")
            })
        onNode(hasContentDescription("Daily calories, goal and estimated expenditure")).performScrollTo()
            .performTouchInput { click(Offset(width - 1f, centerY)) }
        has("Today is still in progress.")
        onNode(SemanticsMatcher("Weight chart") { node -> node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.startsWith("Weight over time") } == true }).assert(SemanticsMatcher("Weight chart follows calorie tap") {
            it.config[SemanticsProperties.StateDescription].startsWith("Nov 25 · Scale ")
        })
        tap("All")
        has("Total", "Week by week")
        tap("1 month")
        has("Week in context")
        assertEquals(before.weights, persistedState().weights)
        assertEquals(before.foodLog, persistedState().foodLog)
    }

    @Test @Fixture("food-weight-mismatch") fun aLogThatDoesNotFitLeadsToTheDaysThatLookShort() = with(app.screen) {
        tab("Progress")
        tap("Body")
        has("Your food log and your weight don’t match.", "What can cause this", "• Food that isn’t in the log", "Food predicts")
        has("Days with very little food: 2. Check these first.")
        // No advice and no preview from a burn that is in doubt.
        gone("What if you ate…")
        gone("In a typical week")
        tap("Show a day that looks short")
        has("Thu, Nov 19")
        tap("Show a day that looks short")
        has("Fri, Nov 13")
        tap("Show a day that looks short")
        has("Thu, Nov 19")
        tap("Open food log")
        has("700 kcal eaten")
    }

    @Test fun theReasonComesFirstAndNothingInItChangesTheLog() = with(app.screen) {
        val before = persistedState()
        tab("Progress")
        tap("Body")
        has("You’re losing because you eat less than you burn.")
        has(Regex("You eat: [0-9],[0-9]{3} kcal"), Regex("You burn: [0-9],[0-9]{3} kcal"))
        has("Trend shows", "Your goal", "−0.5 kg", "In a typical week", "Left over")
        // Four weeks of data: no burn from earlier weeks to check the food against, so no prediction is claimed.
        gone("Food predicts")
        // The newest day has neither food nor a weight.
        has("Tue, Nov 24", "No food logged")
        tap("Previous day of the explanation")
        tap("Previous day of the explanation")
        has("Sun, Nov 22")
        has(Regex("2,300 kcal, [0-9]+ under · 82\\.4 kg"))
        onNode(hasContentDescription("Food on the last 21 days against what you burn")).performScrollTo()
            .performTouchInput { click(Offset(width - 1f, centerY)) }
        has("Tue, Nov 24")
        // The preview moves, the goal does not.
        has("2,400 kcal a day")
        onNode(hasContentDescription("Calories a day to try")).performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(2000f) }
        has("2,000 kcal a day")
        has(Regex("−0\\.[0-9] kg a week"), Regex("About 8[0-9]\\.[0-9] kg by Dec 23, from 83\\.3 kg now\\."))
        assertEquals(before, persistedState())
        // A day leads to its food, where it can be corrected.
        tap("Previous day of the explanation")
        tap("Previous day of the explanation")
        tap("Open food log")
        has("Sun, Nov 22", "2,300 kcal eaten")
    }

}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w320dp-h740dp-xhdpi", fontScale = 1.3f)
class EmptyWeightInsightsScreenTest {
    @get:Rule val app = EisenApp()

    @Test
    fun noHistoryStillShowsTheRangeAndLogAction() = with(app.screen) {
        tab("Progress")
        tap("Body")
        tap("7 days")
        has("Your answer needs two weeks of food.", "0 of 14 days have food. Eisen compares what you eat with what your weight does to work out what you burn.")
        gone("What if you ate…")
        gone("Show a missing day")
        tap("Show all numbers")
        has("No weigh-ins in this range. Log weight to see the trend.", "Week in context", "Log weight")
        tap("1 month")
        has("Not enough information to assess energy balance yet.")
    }
}
