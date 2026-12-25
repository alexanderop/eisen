package io.github.alexanderop.eisen.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Strength training retains the detailed preview, planned visits and alternative routines. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xhdpi")
class TrainScreenTest {
    @get:Rule val app = EisenApp("lifter")

    @Test fun theNextWorkoutShowsItsLoadsAndStarts() = with(app.screen) {
        tab("Train")
        tap("Workout A")
        has("NEXT UP", "Workout A", "Hack Squat", "Bench Press", "Barbell Row", "0 of 3 workouts this week")
        gone("Dips")
        tap("+ 1 more")
        has("Dips")
        tap("Start workout")
        assertEquals(json("\"A\""), saved("active.routineId"))
    }

    @Test fun choosingAnotherRoutineOnlyChangesTheCard() = with(app.screen) {
        tab("Train")
        tap("Strength training")
        tap("Workout B")
        has("INSTEAD OF WORKOUT A", "Overhead Press")
        assertEquals("A", persistedState().nextRoutineId)
        tap("Workout A")
        has("NEXT UP", "Bench Press")
        tap("Workout B")
        tap("Edit routine")
        has("Edit routine")
        back()
        has("INSTEAD OF WORKOUT A")
        assertNull(persistedState().active)
    }

    @Test fun thePlannerAndTheLibraryReturnToTheOverview() = with(app.screen) {
        tab("Train")
        tap("Plan week")
        has("Week planner", "Suggested week")
        tap("Plan today")
        back()
        has("Suggested week")
        activityRule.scenario.recreate()
        has("Suggested week")
        tap("Back")
        has("NEXT UP")
        tap("Exercises")
        has("Search exercises")
        tab("Train")
        has("NEXT UP")
    }

    @Test fun todaysPlanReplacesTheRotation() = with(app.screen) {
        tab("Train")
        tap("Plan week")
        tap("Plan today")
        tap("Workout B · Strength")
        tap("Add to plan")
        back()
        has("PLANNED TODAY", "Workout B")
        tap("Workout B")
        has("PLANNED TODAY", "Open week planner", "Workout B", "Planned Wed.")
        tap("Open week planner")
        has("Week planner", "Workout B · Once")
        back()
        gone("NEXT UP")
        tap("Strength training")
        tap("Workout A")
        has("INSTEAD OF WORKOUT B")
        tap("Workout B")
        has("PLANNED TODAY")
        tap("Start workout")
        assertEquals(json("\"B\""), saved("active.routineId"))
        back()
        has("IN PROGRESS", "Finish your current session before starting another.")
        gone("Start workout", "Start empty workout")
        tap("Workout A")
        has("Bench Press", "Edit routine")
        gone("Start workout")
        tap("Resume workout")
        has("Workout B", "Finish")
    }

    @Fixture("food")
    @Config(fontScale = 2f, qualifiers = "w320dp-h710dp-xhdpi")
    @Test fun aFirstVisitOffersWaysToBeginAtLargeText() = with(app.screen) {
        tab("Train")
        has("Strength training", "WODs", "Timer", "Boxing", "Cardio", "Combine", "Plan week")
        tap("Strength training")
        has("Train today, plan later", "Sample routine", "Start workout", "Start empty workout", "New routine", "Plan week", "Workout B")
        gone("0 of 3 workouts this week")
        tap("Start empty workout")
        has("Search exercises")
    }
}
