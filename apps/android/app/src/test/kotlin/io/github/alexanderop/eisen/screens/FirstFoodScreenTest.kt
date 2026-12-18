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
        has("Log your first meal", "Set a goal", "+ Add food", "Log weight")
        gone("Meals · None yet", "Daily foods · None yet", "Goals · Not set")
        tap("+ Add food")
        tap("Put Banana on the plate")
        tap("Log 105 kcal")
        has("105 kcal eaten", "Food diary", "Banana, 118 g, 105 kcal")
        gone("Log your first meal")
    }
}
