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
class LiveTrainingScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun `train live from quick actions and review before counting it`() = with(app.screen) {
        tap("Quick actions")
        tap("Log activity")
        tap("Cross trainer")
        tap("Add activity")
        tap("Running")
        tap("Start training")
        has("Activity 1 of 2", "Cross trainer", "Up next · Running · 30 min")
        // The live screen sits outside Scaffold. Its labels must use the dark theme foreground.
        for (label in listOf("Cross trainer", "Up next · Running · 30 min")) {
            val layouts = mutableListOf<TextLayoutResult>()
            find(label).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals(label, EisenColors.Foreground, layouts.single().layoutInput.style.color)
        }
        later(10)
        tap("Pause")
        has("Paused", "Resume")
        later(5)
        tap("Resume")
        later(5)
        tap("Next activity")
        has("Activity 2 of 2", "Running", "Stopwatch")
        later(10)
        tap("Review session")
        has("Review training", "Recorded time · One workout")
        tap("Save session")
        has("Workout saved", "You made time for yourself today.")
        tap("Done")
        has("1 of 3 workouts this week. Opens Progress.")
        assertEquals(json("\"Running\""), saved("activitySessions.0.routine.blocks.1.sport"))
        assertEquals(json("[]"), saved("timerSessions"))
    }

    @Test fun `ending a paused activity keeps sets logged before its first second`() = with(app.screen) {
        tap("Quick actions")
        tap("Log activity")
        tap("Running")
        tap("Add activity")
        tap("Strength")
        tap("Start training")
        later(5)
        tap("Next activity")
        tap("Pause")
        tap("Exercise")
        type("Squat")
        tap("Reps")
        type("8")
        tap("Log set")
        has("Squat · 8 × bodyweight")
        tap("End training")
        tap("Review now")
        tap("Save session")
        app.restart()
        tab("Progress")
        tap("History")
        tap("Mixed session")
        has("Squat · 8 × bodyweight")
    }

    @Test fun `a set logged before the first tick can be reviewed without resuming`() = with(app.screen) {
        tap("Quick actions")
        tap("Log activity")
        tap("Strength")
        tap("Start training")
        tap("Pause")
        tap("Exercise")
        type("Squat")
        tap("Reps")
        type("8")
        tap("Log set")
        tap("Review session")
        has("Review training")
        tap("Save session")
        app.restart()
        tab("Progress")
        tap("History")
        tap("Strength", 1)
        has("Squat · 8 × bodyweight")
    }
}
