package io.github.alexanderop.eisen.screens

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The bar's four tabs, contextual actions and the gear for Settings. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NavigationScreenTest {
    @get:Rule val app = EisenApp("food")
    private val screen get() = app.screen

    @Test fun `Today shows the week, the next workout and the food card`() {
        screen.has("Settings", "Today", "Train", "Quick actions", "Food", "Progress", "0 of 3 workouts this week. Opens Progress.")
        // The workout leads the page: what it is and how much of it, above its button.
        screen.has("NEXT UP", "Workout A", "4 exercises · 18 sets", "Start workout")
        screen.find("FOOD TODAY")
        // The day's calories stand on Today once, in the food card.
        screen.has("2,400 kcal left", "0 / 2,400 kcal", "Protein 0 / 160 g, carbs 0 g, fat 0 g")
        screen.gone("0 of 2,400 kcal today. Opens the Food diary.")
    }


    @Config(qualifiers = "w900dp-h820dp-xhdpi")
    @Test fun wideWindowKeepsDestinationsAndQuickActions() {
        screen.tab("Food")
        screen.tap("Quick actions")
        screen.tap("Log weight")
        screen.back()
        screen.has("Manage")
        screen.tab("Progress")
        screen.has("Overview")
    }

    @Test fun `the bar opens every tab`() {
        screen.tab("Food")
        screen.has("Manage", "2,400 kcal left")
        screen.tab("Train")
        screen.tap("Timer")
        screen.has("Timer", "Tabata", "EMOM")
        screen.gone("New WOD")
        screen.tab("Train")
        screen.has("Workout A")
        screen.tab("Progress")
        screen.has("History", "Strength")
        screen.tab("Today")
        screen.has("Settings")
    }

    @Test fun `quick actions start and resume the same workout from Progress`() {
        screen.tab("Progress")
        screen.tap("Quick actions")
        screen.tap("Start Workout A")
        screen.has("Workout A", "Finish")
        screen.back()
        screen.tab("Progress")
        screen.tap("Quick actions")
        screen.tap("Resume workout")
        screen.has("Workout A", "Finish")
    }

    @Test fun `quick actions log weight over Train and open food entry`() {
        screen.tab("Train")
        screen.tap("Quick actions")
        screen.tap("Log weight")
        screen.tap(Regex("Save .* kg"))
        screen.has("Exercises", "Plan week")
        screen.tap("Quick actions")
        screen.has("Update weight")
        screen.tap("Log food")
        screen.has("Add food", "Search foods")
    }

    @Test fun `quick actions log first and leave building a session and timers to Train`() {
        screen.tab("Train")
        screen.has("Combine")
        screen.tap("Timer")
        screen.has("Tabata")
        screen.back()
        screen.has("Strength training")
        screen.tab("Progress")
        screen.tap("Quick actions")
        screen.has("Log food", "Log weight", "Log steps", "Start Workout A", "Start empty workout", "Log activity")
        screen.gone("Combine", "Choose timer")
    }

    @Test fun `a running workout leads quick actions and can still log food`() {
        screen.tab("Progress")
        screen.tap("Quick actions")
        screen.tap("Start Workout A")
        screen.back()
        screen.tab("Train")
        screen.tap("Quick actions")
        screen.has("Resume workout", "Log activity")
        screen.gone("Start Workout A", "Start empty workout")
        screen.tap("Log food")
        screen.has("Add food", "Search foods")
    }

    @Config(qualifiers = "w320dp-h740dp-xhdpi", fontScale = 2f)
    @Test fun `large text turns the log tiles into rows`() {
        screen.tap("Quick actions")
        screen.tap("Log steps")
        screen.has("Save steps")
    }

    @Test fun `Today previews the routine without starting it`() {
        screen.tap("View exercises")
        screen.has("Hack Squat", "Hide exercises")
        screen.tap("Hide exercises")
        screen.gone("Hack Squat")
    }

    @Test fun `Train owns routine creation and the exercise library`() {
        screen.tab("Train")
        screen.tap("Strength training")
        screen.has("Exercises", "New routine")
        screen.tap("New routine")
        screen.has("Create routine", "Add exercise")
        screen.gone("Progress")
        screen.tap("Back")
        screen.tap("Exercises")
        screen.has("Search exercises", "Create your own exercise")
        screen.tap("Hack Squat")
        screen.has("Close")
        screen.tap("Close")
        screen.back()
        screen.has("Strength training")
        screen.tap("Strength training")
        screen.has("New routine")
    }

    @Test fun `start the second routine directly from Train and resume it`() {
        screen.tab("Train")
        screen.tap("Strength training")
        screen.tap("Workout B")
        screen.has("INSTEAD OF WORKOUT A")
        screen.tap("Start workout")
        screen.has("Workout B", "Finish")
        screen.back()
        screen.tap("Resume workout")
        screen.has("Workout B", "Finish")
    }

    @Test fun `diary management is discoverable before saving a meal`() {
        screen.tab("Food")
        screen.has("Manage")
        screen.gone("Saved meals", "Schedules", "Weight")
        screen.tap("Manage")
        screen.has("Saved meals", "0 saved", "Schedules", "Daily targets", "2,400 kcal · 160 g protein")
        screen.tap("Saved meals")
        screen.has(Regex("No meals yet.*"))
        screen.tap("Close")
        screen.tap("Manage")
        screen.tap("Schedules")
        screen.has("Schedule food")
    }

    @Test fun `the food card and the week strip open what they count`() {
        screen.tap("FOOD TODAY")
        screen.has("Manage")
        screen.tab("Today")
        screen.tap("0 of 3 workouts this week. Opens Progress.")
        screen.has("History", "Strength")
        screen.tap("Summary")
        // The food fixture has no workout yet.
        screen.has("Finish your first workout and your progress shows up here.", "Body")
        screen.tap("Strength")
        screen.has("No lifts yet", "View routines")
    }

    @Test fun `log weight from Today opens the weight sheet over Today`() {
        screen.tap("Log weight")
        screen.has("Weight", "Pick date")
    }

    @Test fun `weekly shortcut opens training history even after visiting medals`() {
        screen.tab("Progress")
        screen.tap("Medals")
        screen.tab("Today")
        screen.tap("0 of 3 workouts this week. Opens Progress.")
        screen.has("Nothing logged yet")
    }

    @Test fun `library creates a custom exercise without changing the routine`() {
        screen.tab("Train")
        screen.tap("Exercises")
        screen.tap("Create your own exercise")
        screen.tap("Name")
        screen.type("Test lift")
        screen.tap("Create exercise")
        screen.has("Test lift")
        screen.tab("Today")
        screen.has("4 exercises · 18 sets")
    }

    @Test fun `view routines bypasses the last exercise search`() {
        screen.tab("Train")
        screen.tap("Exercises")
        screen.tab("Progress")
        screen.tap("View routines")
        screen.has("New routine")
        screen.gone("Search exercises")
    }
}
