package io.github.alexanderop.eisen.screens

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The bar's five tabs, the round `+` above it and the gear for Settings. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NavigationScreenTest {
    @get:Rule val app = EisenApp("food")
    private val screen get() = app.screen

    @Test fun `Today shows the rings, the next workout and the food card`() {
        screen.has("Settings", "New", "Today", "Workouts", "Timer", "Food", "Progress", "0 of 3 workouts in the last 7 days. Opens Progress.", "0 of 2,400 kcal today. Opens the Food diary.")
        screen.find("Start workout")
        screen.find("FOOD TODAY")
    }

    @Test fun `the bar opens every tab`() {
        screen.tab("Food")
        screen.has("Change goal", "2,400 kcal left")
        screen.tab("Timer")
        screen.has("WODs", "Timers")
        screen.tab("Workouts")
        screen.has("Workout A")
        screen.tab("Progress")
        screen.has("Log", "Charts")
        screen.tab("Today")
        screen.has("Settings")
    }

    @Test fun `the plus holds the daily things`() {
        screen.tap("New")
        screen.has("Start workout", "Add food", "Log weight")
        screen.tap("Add food")
        screen.has("Search foods")
    }

    @Test fun `the plus stays away from screens with their own buttons at the bottom`() {
        for (tab in listOf("Workouts", "Timer", "Progress")) {
            screen.tab(tab)
            screen.has("New")
        }
        screen.tab("Food")
        screen.gone("New")
        screen.tab("Today")
        screen.tap("Settings")
        screen.gone("New")
    }

    @Test fun `a ring opens what it counts`() {
        screen.tap("0 of 2,400 kcal today. Opens the Food diary.")
        screen.has("Change goal")
        screen.tab("Today")
        screen.tap("0 of 3 workouts in the last 7 days. Opens Progress.")
        screen.has("Log", "Charts")
        screen.tap("Charts")
        // The food fixture has no workout yet.
        screen.has("Finish your first workout and your progress shows up here.", "Weight")
    }

    @Test fun `log weight from the plus opens the weight sheet over Today`() {
        screen.tap("New")
        screen.tap("Log weight")
        screen.has("Weight", "Previous day")
    }
}
