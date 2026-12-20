package io.github.alexanderop.eisen.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import io.github.alexanderop.eisen.core.ui.EisenColors
import kotlinx.serialization.json.JsonArray
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinishScreenTest {
    @get:Rule val app = EisenApp("food-routine")

    @Test fun usualPortionUndoAndBackLeaveExactlyOneWorkout() = with(app.screen) {
        val original = saved("foodLog")
        tap("Start workout")
        tap("Log 5 reps")
        tap("Log set")
        tap("Finish")
        has("Finish workout", "Keep training")
        tap("Finish workout")
        has("Workout saved", "1 of 18 sets", "Skyr bowl", "Done")
        // This screen sits outside the tabs' Scaffold and needs its own dark-theme foreground.
        for (label in listOf("Workout saved", "min", "This week", "Skyr bowl")) {
            val layouts = mutableListOf<TextLayoutResult>()
            find(label).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals(label, EisenColors.Foreground, layouts.single().layoutInput.style.color)
        }
        tap("Preview share card")
        has("Share preview", "Share card", "Only this card will be shared. Food and plans stay private.")
        tap("Close")
        tap("Log food")
        has("375 kcal · 51 g protein")
        tap("Smaller portion")
        has("0.5 × usual")
        tap("Log meal")
        has("Logged · Skyr bowl")
        assertEquals(json("225"), saved("foodLog.10.amount"))
        tap("Undo")
        assertEquals(original, saved("foodLog"))
        tap("Log food")
        tap("Log meal")
        back()
        has("Nice work.", "View session recap")
        app.restart()
        tap("View session recap")
        has("Workout saved", "Done")
        gone("Skyr bowl")
        tap("Done")
        assertEquals(1, (saved("history") as JsonArray).size)
        assertEquals(12, (saved("foodLog") as JsonArray).size)
    }

    @Test fun liveReviewCanChangeTheNextVisitWithoutStartingIt() = with(app.screen) {
        tap("Week planner")
        tap("Add", 0)
        tap("Workout B · Strength")
        tap("Add to plan")
        tap("Close planner")
        tap("Quick actions")
        tap("Log activity")
        tap("Running")
        tap("Start training")
        later(12)
        tap("Review session")
        tap("Save session")
        has("Workout saved", "Next · Workout B")
        tap("Next · Workout B")
        tap("10:00")
        has(Regex(".*10:00 · Strength"))
        tap("Next · Workout B")
        tap("Cancel")
        has(Regex(".*10:00 · Strength"))
        tap("Next · Workout B")
        tap("Any time")
        gone("Set time", "Save time")
        check(texts().none { "10:00 · Strength" in it })
        tap("Next · Workout B")
        tap("19:00")
        gone("Set time", "Save time")
        has(Regex(".*19:00 · Strength"))
        tap("Done")
        app.restart()
        tap("View session recap")
        has(Regex(".*19:00 · Strength"))
        assertEquals(1, (saved("activitySessions") as JsonArray).size)
    }

    @Test @Fixture("short-timers")
    fun aCompletedTabataShowsWhatWasActuallyDone() = with(app.screen) {
        tap("Quick actions")
        tap("Plan a session")
        tap("Boxing")
        tap("Timer for Boxing")
        tap("Quick Tabata")
        tap("Save changes")
        tap("Start session")
        later(36)
        tap("Review session")
        tap("Save session")
        has("Workout saved", "BOXING TABATA", "1", "round", "2 intervals · 35 s")
        tap("Details")
        has("Tabata · 10 s work · 5 s rest")
        has(Regex(".*2 intervals"))
        tap("Back to recap")
        tap("Done")
        assertEquals(json("[]"), saved("timerSessions"))
    }
}
