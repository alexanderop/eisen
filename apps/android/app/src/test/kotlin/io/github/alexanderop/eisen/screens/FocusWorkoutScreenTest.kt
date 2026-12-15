package io.github.alexanderop.eisen.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import io.github.alexanderop.eisen.core.ui.EisenColors
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FocusWorkoutScreenTest {
    @get:Rule val app = EisenApp()

    @Test fun inlineRestKeepsTheSetRowAndAdvancesWhenTimeRunsOut() = with(app.screen) {
        tap("Start workout")
        has("Hack Squat", "SET 1 OF 5", "Log 5 reps", "All exercises")
        val title = mutableListOf<TextLayoutResult>()
        find("Hack Squat").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(title) }
        assertEquals(EisenColors.Foreground, title.single().layoutInput.style.color)
        val first = find("Next").fetchSemanticsNode().boundsInRoot.top
        doubleTap("Log 5 reps")
        has("End rest", "REST · SET 1 LOGGED", "Hack Squat", "Next")
        assertEquals(first, find("Logged").fetchSemanticsNode().boundsInRoot.top, 1f)
        assertEquals(json("[5,null,null,null,null]"), saved("active.exercises.0.sets"))
        tap("Rest 15 seconds more")
        tap("Rest 15 seconds less")
        later(91)
        has("SET 2 OF 5", "Log 5 reps")
        gone("End rest")
        tap("Different reps")
        tap("Decrease reps")
        tap("Log set")
        has("REST · SET 2 LOGGED", "End rest")
        has(Regex("Missed reps.*"))
        assertEquals(json("[5,4,null,null,null]"), saved("active.exercises.0.sets"))
    }

    @Test fun aCorrectionAndANewWorkingWeightKeepTheEarlierSetsThroughRestart() = with(app.screen) {
        tap("Start workout")
        tap("Log 5 reps")
        tap("Edit set 1 or rate effort")
        tap("Decrease weight")
        tap("2 reps in reserve")
        tap("Save changes")
        has("End rest")
        assertEquals(json("[77.5]"), saved("active.exercises.0.setWeights"))
        assertEquals(json("[2]"), saved("active.exercises.0.rir"))
        later(1)
        tap("End rest")
        tap("Working weight")
        tap("Increase weight")
        tap("Update weight")
        tap("Log 5 reps")
        app.restart()
        has("Hack Squat", "End rest")
        assertEquals(json("82.5"), saved("active.exercises.0.weight"))
        assertEquals(json("[77.5]"), saved("active.exercises.0.setWeights"))
        tap("Finish")
        has("2 of 18 sets logged")
        tap("Finish early")
        tap("Finish workout")
        has("Workout saved")
        assertEquals(json("[77.5]"), saved("history.0.exercises.0.setWeights"))
    }

    @Test fun switchEquipmentMidRestAndReturnToTheSameSet() = with(app.screen) {
        tap("Start workout")
        tap("Log 5 reps")
        tap("All exercises")
        tap("Bench Press")
        gone("End rest")
        has("Bench Press", "SET 1 OF 5")
        tap("All exercises")
        tap("Hack Squat")
        has("SET 2 OF 5")
        tap("All exercises")
        tap("Bench Press")
        tap("All exercises")
        tap("Warmup")
        has("Workout", "Focus")
        tap("Focus")
        has("Bench Press", "SET 1 OF 5")
    }

    @Test fun lastSetStaysInPlaceUntilNextExerciseAndMaxRepsAreEditable() = with(app.screen) {
        tap("Start workout")
        repeat(5) { set ->
            tap("Log 5 reps")
            later(1)
            if (set < 4) tap("End rest")
        }
        has("EXERCISE COMPLETE", "Next · Bench Press")
        later(3)
        tap("Next · Bench Press")
        has("Bench Press", "SET 1 OF 5")
        tap("All exercises")
        tap("Dips")
        tap("Enter reps")
        tap("Log set")
        has("REST · SET 1 LOGGED")
        tap("Edit set 1")
        tap("Clear set")
        has("SET 1 OF 3")
        gone("End rest")
    }
}
