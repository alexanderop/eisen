package io.github.alexanderop.eisen.screens

import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.core.Accent
import io.github.alexanderop.eisen.core.FoodPictures
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.feature.food.ui.drawableOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Settings through the Today gear, including the editors shared with other tabs. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsScreenTest {
    @get:Rule val app = EisenApp()
    private val screen get() = app.screen

    @Test @Config(qualifiers = "fr-rFR") fun `language can override Android and return to the system preference`() {
        val manager = screen.activity.getSystemService(android.app.LocaleManager::class.java)
        screen.tap("Settings")
        screen.tap("Language")
        screen.has("System default", "Deutsch", "English")
        screen.tap("Deutsch")
        assertEquals("de", manager.applicationLocales.toLanguageTags())
        screen.tap("English")
        assertEquals("en", manager.applicationLocales.toLanguageTags())
        screen.tap("System default")
        assertEquals("", manager.applicationLocales.toLanguageTags())
    }

    @Test @Config(qualifiers = "de-rAT") fun `German device shows German navigation and language settings`() {
        screen.has("Heute", "Training", "Fortschritt")
        screen.tap("Einstellungen")
        screen.has("Einstellungen durchsuchen", "Ziele")
        screen.tap("Sprache")
        screen.has("System", "Deutsch", "English")
    }

    @Test fun `the accent is lime until the lifter picks another, and the pick stays after a restart`() {
        screen.tap("Settings")
        screen.find("Accent colour")
        screen.has("Lime")

        screen.tap("Accent colour")
        screen.has("Lime", "Mint", "Violet", "Pink", "Chalk", "Buttons, rings and highlights. The timers keep their amber and blue.")
        screen.tap("Violet")
        // The sheet stays open: the app behind it is the preview.
        screen.has("Mint", "Done")
        assertEquals(Accent.VIOLET, Eisen.model.state.settings.accent)
        assertEquals(json("\"violet\""), saved("settings.accent"))

        screen.tap("Done")
        screen.gone("Mint")
        screen.has("Violet")

        app.restart()
        assertEquals(Accent.VIOLET, Eisen.model.state.settings.accent)
    }

    @Test @Fixture("food-history") fun `foods show plain packs until the lifter picks the original ones, and back`() {
        screen.tap("Settings")
        screen.tap("Food pictures")
        screen.has("Food picture style", "Plain packs")
        screen.has("Simple colours, no brand names", "The package pictures from before")
        screen.tap("Original packs")
        assertEquals(FoodPictures.ORIGINAL, persistedState().settings.foodPictures)
        assertEquals(R.drawable.classic_milka_oreo, drawableOf(FoodIcon.MILKA_OREO, FoodPictures.ORIGINAL))
        assertEquals(R.drawable.food_banana, drawableOf(FoodIcon.BANANA, FoodPictures.ORIGINAL))
        screen.tap("Back")

        app.restart()
        screen.tap("Settings")
        screen.tap("Food pictures")
        screen.tap("Plain packs")
        assertEquals(FoodPictures.PLAIN, persistedState().settings.foodPictures)
        assertEquals(R.drawable.food_milka_oreo, drawableOf(FoodIcon.MILKA_OREO, FoodPictures.PLAIN))
    }

    @Test fun pictureRequestsStartEmptyAndAreSearchable() = with(screen) {
        tap("Settings")
        type("icons")
        tap("Food pictures")
        tap("Missing pictures")
        has("No named foods logged yet. Log a food to see how Eisen picks its picture.")
        gone("Show all logged foods")
    }

    @Test fun searchFindsNestedSettingsAndBackRestoresTheResults() = with(screen) {
        tap("Settings")
        has("Search settings", "Today and goals", "Training", "App preferences", "Your data", "About Eisen")
        gone("Working weights", "Erase all data", "Play sample")
        type("  Lb  ")
        has("Weights", "Unit", "Clear search")
        gone("Rest timer", "Accent colour")
        tap("Weights")
        has("Unit", "Kilograms", "Bar weight", "Working weights", "Track reps in reserve")
        tap("Unit")
        tap("Pounds")
        has("Pounds")
        back()
        has("Weights", "Unit", "Clear search")
        gone("Rest timer")
        tap("Clear search")
        type("zzzz")
        has("No settings found")
        tap("Show all settings")
        tap("Rest timer")
        has("After a full set", "After missed reps", "Sound when rest ends")
        gone("Track reps in reserve", "Vibrate on taps")
        tap("Back")
        tap("Timer voice")
        has("Halfway", "3-2-1 beeps", "Play sample")
        back()
        back()
        has("Start workout")
        assertEquals("lb", persistedState().settings.unit.label)
    }

    @Test @Fixture("food") fun goalsUseTheSameSavedValuesAsFoodAndProgress() = with(screen) {
        tap("Settings")
        type("protein")
        has("Goals", "Nutrition goals")
        tap("Goals")
        tap("Weekly goals")
        tap("Increase Workouts")
        tap("Save weekly goals")
        has("4 workouts per week")
        tap("Daily step goal")
        tap("Steps per day")
        type("8200")
        tap("Save goal")
        has("8,200 steps per day")
        tap("Nutrition goals")
        tap("Increase calorie goal")
        tap("Save goal")
        has("Nutrition goals")
        assertEquals(4, persistedState().weeklyGoals.workouts)
        assertEquals(8200, persistedState().stepGoal)
        assertEquals(2450, persistedState().foodGoal.kcal)
        app.restart()
        tab("Food")
        tap("Manage")
        tap("Daily targets")
        has("calorie goal 2,450 kcal")
    }

    @Test fun layoutAndResetCanBeCancelledWithoutChangingToday() = with(screen) {
        tap("Settings")
        tap("Today")
        tap("Today layout")
        tap("My templates")
        tap("Preview Blank")
        tap("Use layout")
        tap("Cancel editing")
        tap("Discard changes")
        has("Today layout")
        tap("Back")
        tap("Backups and reset")
        tap("Erase all data")
        has("Erase all data?", "Erase everything")
        tap("Cancel")
        tap("Back")
        tap("Back")
        has("Start workout", "Settings")
    }

    @Test fun mergedPagesAreFoundByTheNamesOfTheirControls() = with(screen) {
        tap("Settings")
        type("arrange cards")
        has("Today", "Today layout")
        gone("Goals")
        tap("Clear search")
        type("weigh in")
        has("Today", "Morning weigh-in")
        tap("Clear search")
        type("original packs")
        has("Food pictures", "Food picture style")
        gone("Goals", "Accent colour")
    }

    @Test fun searchCanBeClearedWithBackAndFindsAlternativeSpellings() = with(screen) {
        tap("Settings")
        type("color")
        has("Accent colour")
        gone("Weights")
        back()
        has("Weights", "Search settings")
        type("haptics")
        tap("Vibrate on taps")
        assertEquals(false, persistedState().settings.haptics)
        tap("Back")
        has("Search settings")
        tap("About Eisen")
        has("Version", "Build", "Check for updates")
    }

    @Test @Fixture("food") fun aWorkingWeightCanBeFoundByExerciseName() = with(screen) {
        tap("Settings")
        type("squat hack")
        has("Working weights", "Hack Squat", "80kg")
        gone("Bench Press", "Rest timer")
        tap("Hack Squat")
        has("Add after all reps")
        tap("Increase Hack Squat weight")
        tap("Done")
        has("82.5kg")
        tap("Clear search")
        tap("Weights")
        has("Hack Squat", "82.5kg")
    }

    @Test @Config(fontScale = 2f, qualifiers = "w360dp-h760dp-xhdpi")
    fun largeTextKeepsValuesAndNavigationReachable() = with(screen) {
        tap("Settings")
        inView("Back", "Search settings", "Today")
        tap("Weights")
        inView("Unit", "Kilograms", "Bar weight", "20kg")
        tap("Back")
        tap("Backups and reset")
        find("Erase all data")
        inView("Back", "Erase all data")
    }
}
