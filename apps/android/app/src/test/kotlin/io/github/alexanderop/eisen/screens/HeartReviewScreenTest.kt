package io.github.alexanderop.eisen.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import io.github.alexanderop.eisen.app.elm.Monitor
import io.github.alexanderop.eisen.app.elm.Msg.HeartRate
import io.github.alexanderop.eisen.app.runtime.Eisen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HeartReviewScreenTest {
    @get:Rule val app = EisenApp("heart")

    @Test fun historyMatchesThePulseToExercisesAndSets() = with(app.screen) {
        tab("Progress")
        tap("History")
        tap("Workout B", 0)
        has("Highest pulse", "Deadlift · set 5", "Longest recovery")
        has("Hack Squat", "Overhead Press", "Pull-ups", "Slide along the line, or tap an exercise")
        gone("Whole workout")
        tap("Overhead Press")
        has("Whole workout", "52.5kg × 5")
        // The signal was lost during these presses: that is said, never filled.
        has("Peak – bpm", "Recovery –, not recorded", "Slide along the line")
        gone("Highest pulse")
        tap("Whole workout")
        find("Pulse over the workout").performSemanticsAction(SemanticsActions.SetProgress) { it(170f) }
        has("2:50 · Hack Squat · set 1")
        gone("Slide along the line, or tap an exercise")
        tap("Change")
        tap("140")
        has("Recovering to under 140 bpm")
        assertEquals(140, persistedState().settings.recoveredUnder)
        app.restart()
        assertEquals(140, Eisen.model.state.settings.recoveredUnder)
    }

    @Test fun aWorkoutWithoutSetTimesKeepsItsPlainPulse() = with(app.screen) {
        tab("Progress")
        tap("History")
        tap("Workout A", 0)
        has("The times of the sets were not saved for this workout, so its pulse can't be matched to exercises.")
        has(Regex("Heart rate · \\d+ avg · \\d+ peak bpm"))
        gone("Highest pulse")
    }

    @Test @Fixture("lifter") fun aFinishedWorkoutOpensItsPulse() = with(app.screen) {
        Eisen.dispatch(HeartRate.Select(Monitor("AA:BB:CC:DD:EE:FF", "My strap")))
        tap("Start workout")
        repeat(12) { Eisen.dispatch(HeartRate.Reading(100 + it * 5)); later(4) }
        tap(Regex("Log .* × 5 reps"))
        repeat(20) { Eisen.dispatch(HeartRate.Reading(155 - it * 3)); later(4) }
        runOnUiThread { Eisen.dispatch(io.github.alexanderop.eisen.app.elm.Msg.Workout(io.github.alexanderop.eisen.app.elm.WorkoutEvent.FinishReviewed)) }
        waitForIdle()
        has("Highest pulse", "Hack Squat · set 1")
        tap("Highest pulse")
        has("Heart rate by exercise", "Longest recovery")
        tap("Close")
        has("Workout saved")
    }
}
