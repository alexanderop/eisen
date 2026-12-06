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

    @Test fun `Today shows the week, the next workout and the food card`() {
        screen.has("Settings", "New", "Today", "Workouts", "Timer", "Food", "Progress", "0 of 3 workouts in the last 7 days. Opens Progress.")
        // The workout leads the page: what it is and how much of it, above its button.
        screen.has("NEXT UP", "Workout A", "4 exercises · 18 sets", "Start workout")
        screen.find("FOOD TODAY")
        // The day's calories stand on Today once, in the food card.
        screen.has("2,400 kcal left", "0 / 2,400 kcal", "Protein 0 / 160 g, carbs 0 g, fat 0 g")
        screen.gone("0 of 2,400 kcal today. Opens the Food diary.")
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

    @Test fun `the food card and the week strip open what they count`() {
        screen.tap("FOOD TODAY")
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
