package io.github.alexanderop.eisen.screens

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirstFoodScreenTest {
    @get:Rule val app = EisenApp()

    @Test fun firstMealRequiresNoGoalOrSetup() = with(app.screen) {
        tab("Food")
        has("Your first meal", "Set daily targets", "+ Add food", "Manage")
        gone("Saved meals", "Schedules", "Weight", "Food diary")
        tap("+ Add food")
        tap("Put Banana on the plate")
        tap("Log 1 food · 105 kcal")
        has("105 kcal eaten", "Food diary", "Banana, 118 g, 105 kcal")
        gone("Your first meal")
    }
}
