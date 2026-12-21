package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.performTextReplacement
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DraftContinuityScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun plannedWorkoutFromProgress() = with(app.screen) {
        has("Workout A")
        tap("Week planner")
        tap("Plan today")
        tap("Workout B · Strength")
        tap("Add to plan")
        tap("Close planner")
        has("Start planned workout", "Workout B")
        tab("Progress")
        tap("Quick actions")
        tap("Start Workout B")
        has("Workout B", "Finish")
        back()
        tap("Quick actions")
        tap("Resume workout")
        has("Workout B", "Finish")
    }

    @Test fun correctDayAfterTyping() = with(app.screen) {
        tap("Quick actions")
        tap("Log steps")
        tap("Daily steps")
        type("6431")
        tap("Yesterday")
        has("6431")
        tap("Save steps")
        app.restart()
        org.junit.Assert.assertEquals(mapOf("2026-11-24" to 6431), persistedState().dailySteps)
    }

    @Test fun dismissPhotoKeepsFood() = with(app.screen) {
        tab("Food")
        tap("+ Add food")
        tap("New food")
        tap("Name")
        type("Skyr")
        tap("calories per 100 g 0 kcal")
        type("250")
        tap("Read from a photo")
        tap("Close")
        has("Skyr", "calories per 100 g 250 kcal")
        tap("Read from a photo")
        back()
        tap("Save food")
        has("Add 250 kcal to the plate")
    }

    @Test fun configuredIntervalSurvivesBack() = with(app.screen) {
        tap("Quick actions")
        tap("Choose timer")
        tap("Tabata")
        tap("Edit work")
        find("Seconds").performTextReplacement("90")
        tap("Set duration")
        back()
        tap("Tabata")
        gone("Total 3:50")
        tap("Edit work")
        has("1 minute 30 seconds")
    }
}
