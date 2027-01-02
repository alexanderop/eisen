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
        has("No weigh-ins in this range. Log weight to see the trend.", "Week in context", "Log weight")
        tap("1 month")
        has("Not enough information to assess energy balance yet.")
    }
}
