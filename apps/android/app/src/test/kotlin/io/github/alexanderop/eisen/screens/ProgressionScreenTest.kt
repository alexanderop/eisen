package io.github.alexanderop.eisen.screens

import io.github.alexanderop.eisen.feature.workout.LiftMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProgressionScreenTest {
    @get:Rule val app = EisenApp()

    @Test fun finishExplainsOpenSetsAndSeparatesOneTimeChangesFromSavedRules() = with(app.screen) {
        tap("Start workout")
        tap("Log 5 reps")
        tap("Log set")
        tap("Finish")
        tap("Finish workout")
        has("Next · 80kg", "Open sets don’t count as a miss. Your previous progress stays.")
        tap("Why this weight?")
        has("Target · 5 × 5 at 80kg")
        tap("Adjust once")
        tap("Increase next weight")
        tap("Use 82.5kg")
        tap("Undo · 80kg")
        tap("Progression")
        tap("Manual")
        tap("Cancel")
        tap("Progression")
        tap("Rep range")
        tap("Save rules")
        tap("Done")
        app.restart()
        val state = persistedState()
        assertEquals(LiftMode.RANGE, state.routines.first().slots.first().plan?.rules?.mode)
        assertEquals(80.0, state.history.first().exercises.first().weight, 0.0)
        assertEquals(0, state.progress.getValue("hackSquat").fails)
    }
}
