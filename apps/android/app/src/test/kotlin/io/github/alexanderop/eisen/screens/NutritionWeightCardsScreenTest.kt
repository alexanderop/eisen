package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.*
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.state.TodayLayout
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h900dp-xhdpi")
class NutritionWeightCardsScreenTest {
    @get:Rule val app = EisenApp("food-weight")

    private fun Screen.row(vararg keys: String) {
        runOnUiThread { Eisen.dispatch(Msg.Home.SetLayout(TodayLayout(listOf(keys.toList())))) }
        waitForIdle()
    }

    private fun Screen.pickRow(text: String) {
        onNode(hasText(text) and isSelectable()).performScrollTo().performClick()
        waitForIdle()
    }

    @Test fun aCalorieDayShowsItsFoodsAndGoalAndComesBack() = with(app.screen) {
        row("energy")
        has("No entry today", "Goal · 2,400 kcal", "On goal 2 of 5 logged days")
        tap("Calories")
        has("Goal consistency")
        pickRow("Nov 22")
        has("Calorie sources · Nov 22", "850 kcal · 37%", "On goal · 100 kcal under")
        has("Lunch supplied 37% of your logged calories.")
        pickRow("Nov 21")
        has("Calorie sources · Nov 21", "300 kcal over goal")
        gone("Calorie sources · Nov 22")
        pickRow("Nov 24")
        gone("Calorie sources · Nov 21")
        tap("Close")
        has("Calories", "On goal 2 of 5 logged days")
    }

    @Test fun missingCarbsAreNotAnEmptyDay(): Unit = with(app.screen) {
        row("carbs")
        has("Averages start after a full day with complete data.")
        tap("Carbs")
        pickRow("Nov 22")
        has("Not recorded", "Partial data · 3 entries without carbs. The total is a minimum.")
        gone("Carb sources · Nov 22", "Log food")
        onNode(hasStateDescription("Nov 22, Not recorded")).assertExists()
    }

    @Test @Fixture("food-history")
    fun aLongDayOfFoodsOpensInFull() = with(app.screen) {
        row("carbs")
        tap("Carbs")
        pickRow("Nov 18")
        has("Carb sources · Nov 18", "Oats, rolled")
        gone("Chicken breast, grilled")
        tap(Regex("Show all \\d+ foods"))
        has("Cottage cheese, 2% fat")
        tap("Show fewer foods")
        gone("Cottage cheese, 2% fat")
    }

    @Test @Fixture("food-history")
    @Config(qualifiers = "w320dp-h740dp-xhdpi", fontScale = 2f)
    fun eachNutrientFollowsTheSelectedDayAtLargeText() = with(app.screen) {
        for (name in listOf("Calories", "Fat", "Protein", "Carbs")) {
            row(if (name == "Calories") "energy" else name.lowercase())
            tap(name)
            pickRow("Nov 18")
            val summary = Regex(".+ supplied .+ of your logged ${name.lowercase()}\\.")
            has(summary)
            pickRow("Nov 25")
            has("No entry today")
            check(texts().none(summary::matches))
            tap("Close")
        }
    }

    @Test fun emptyTodayStillOffersLoggingAfterPreviousMeals() = with(app.screen) {
        row("protein", "steps", "sessions")
        val before = persistedState().foodLog
        tap("Protein")
        has("Protein history", "No entry today")
        tap("Log food")
        has("Search foods")
        tap("Back")
        has("+ Add food")
        tab("Today")
        has("Log a meal in Food")
        check(persistedState().foodLog == before)
    }

    @Config(qualifiers = "w344dp-h800dp-xhdpi", fontScale = 1.15f)
    @Test fun proteinShowsGramsLeftInEachSize() = with(app.screen) {
        row("protein", "steps", "sessions")
        tap("Protein")
        tap("Log food")
        tap("Put Banana on the plate")
        tap("Log 1 food · 105 kcal")
        tab("Today")
        has("159 g left today")
        row("protein", "steps")
        has("159 g left today")
        row("protein")
        has("159 g left today")
    }

    @Test fun nutritionKeepsItsGoalAtEverySize() = with(app.screen) {
        row("protein", "steps")
        has("Log a meal in Food", "Goal · 160 g", "Goal reached 0 of 5 logged days")
        row("protein", "steps", "sessions")
        has("Log a meal in Food", "Goal · 160 g")
        gone("Goal reached 0 of 5 logged days")
        tap("Protein")
        has("Protein history")
    }

    @Test fun weightNamesItsSeriesAtEverySize() = with(app.screen) {
        row("weight")
        has("Scale · Nov 22")
        has(Regex("7-day average · .* kg"), Regex("Smoothed trend · .* kg"), Regex("Scale · [−+].* kg since .*"))
        row("weight", "weight-trend")
        has("Scale · Nov 22", "Trend · Nov 22", "Scale 82.4 kg")
        has(Regex("7-day avg .* kg"), Regex("Trend · [−+].* kg since .*"))
        row("weight", "weight-trend", "steps")
        has("82.4 kg", "Scale · Nov 22", "Trend · Nov 22", "Scale 82.4 kg")
        tap("Weight trend")
        has("Smoothed trend · Nov 22", "Weight trend history", "Scale · 82.4 kg")
        pickRow("Nov 20")
        has("Smoothed trend · Nov 20", "Scale · 82.6 kg")
        tap("Close")
        has("Body weight")
    }

    private fun narrow() = with(app.screen) {
        row("weight", "energy")
        has("Scale · Nov 22", "Goal · 2,400 kcal")
        tap("Calories")
        pickRow("Nov 22")
        has("Calorie sources · Nov 22", "On goal · 100 kcal under")
        tap("Close")
        tap("Body weight")
        pickRow("Nov 20")
        has("Scale · Nov 20")
        has(Regex("Smoothed trend · .* kg"))
    }

    @Test @Config(qualifiers = "w320dp-h740dp-xhdpi") fun narrowPhone() = narrow()
    @Test @Config(qualifiers = "w320dp-h740dp-xhdpi", fontScale = 1.3f) fun narrowPhoneLargeText() = narrow()
    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi", fontScale = 2f) fun largestText() = narrow()
}
