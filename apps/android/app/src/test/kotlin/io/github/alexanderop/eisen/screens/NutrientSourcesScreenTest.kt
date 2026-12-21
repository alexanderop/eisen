package io.github.alexanderop.eisen.screens

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NutrientSourcesScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun emptySourcesCanBeClosedWithoutChangingTheDiary() = with(app.screen) {
        tab("Food")
        tap("Nutrient sources")
        has("No protein logged")
        tap("Fat")
        has("No fat logged")
        tap("Close")
        has("Your first meal")
    }

    @Test @Fixture("food-history") @Config(qualifiers = "w320dp-h740dp-xhdpi", fontScale = 2f)
    fun diaryShowsAmountsAndDaysForEachSource() = with(app.screen) {
        tab("Food")
        tap("Nutrient sources")
        tap("30 days")
        has("Share of total")
        tap("Skyr Natur")
        has("Skyr Natur by day")
        tap("Close breakdown")
        gone("Skyr Natur by day")
        tap("Calories")
        has(Regex(".* supplied .* of your logged calories."))
        tap("7 days")
        tap("Close")
        has("Manage")
    }

    @Test @Fixture("food-history")
    fun switchingNutrientsOnlyChangesThePinnedCardOnUpdate() = with(app.screen) {
        tab("Progress")
        tap("Pin Protein sources to Today")
        tab("Today")
        tap("Protein sources")
        tap("Calories")
        tap("Close")
        has("Protein sources")
        tap("Protein sources")
        tap("Calories")
        tap("Update card")
        app.restart()
        has("Calorie sources")
        tap("Calorie sources")
        has("No calories logged")
        tap("30 days")
        has("Share of total")
    }
}
