package io.github.alexanderop.eisen.screens

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProgressCardsScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun addReorderCancelAndRemoveEveryCard() = with(app.screen) {
        has("At a glance", "Weekly goal")
        tap("Customize")
        tap("Find an exercise or stat")
        type("bench")
        tap("Add Bench Press")
        tap("Move Bench Press up")
        tap("Save layout")
        app.restart()
        assertEquals(listOf("lift:bench:LOAD", "sessions"), persistedState().todayCards)
        tap("Customize")
        tap("Remove Bench Press")
        tap("Close")
        tap("Bench Press")
        has("Log a set in a workout to see your progress.")
        tap("Remove from Today")
        tap("Customize")
        tap("Remove Weekly goal")
        tap("Save layout")
        app.restart()
        has("Choose progress cards", "Start workout", "Week planner")
        gone("At a glance")
        tap("Choose progress cards")
        tap("Add Protein")
        tap("Save layout")
        has("Protein", "No entry today")
    }

    @Test @Fixture("lifter")
    fun aPinFollowsTheExerciseAcrossTabsAndRestarts() = with(app.screen) {
        inView("Start workout", "At a glance", "Bench Press", "+10 kg", "Training time")
        tap("All progress")
        has("Your stats", "Unpin Bench Press from Today")
        tap("Pin Hack Squat to Today")
        has("Unpin Hack Squat from Today")
        app.restart()
        tap("Hack Squat")
        has("Recent results", "140 kg", "Remove from Today")
        tap("4 sessions")
        tap("Remove from Today")
        gone("Hack Squat")
        tab("Progress")
        tap("Strength")
        tap("Pin Hack Squat to Today")
        tab("Today")
        has("Hack Squat")
    }

    @Test fun allProgressAlwaysReturnsToTheCurrentWeek() = with(app.screen) {
        tab("Progress")
        tap("Previous week")
        has("WEEK IN REVIEW")
        tab("Today")
        tap("All progress")
        has("WEEKLY GOAL", "Your stats", "Pin Protein to Today")
    }

    @Test fun anEmptyLayoutCanBeRebuiltFromProgress() = with(app.screen) {
        tab("Progress")
        tap("Unpin Weekly goal from Today")
        tap("Body")
        tap("Pin Calories to Today")
        tab("Today")
        tap("Calories")
        has("Daily energy intake", "No entry today")
        tap("Close")
        tap("All progress")
        has("Overview", "Pin Weekly goal to Today", "Unpin Calories from Today")
    }
}
