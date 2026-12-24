package io.github.alexanderop.eisen.screens

import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.state.TodayLayout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorkoutBonusScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun cardioBonusCanBeChangedFromFoodAndRemovedFromHistory() = with(app.screen) {
        tap("Quick actions")
        tap("Log activity")
        tap("Cross trainer")
        tap("Start training")
        later(12)
        tap("Review session")
        tap("Save session")
        tap("Log calories burned")
        type("900")
        has("Goal · 2,400 → 3,300 kcal")
        tap("Save calories")
        has("+900 kcal workout bonus")
        tap("Done")
        app.restart()
        runOnUiThread { Eisen.dispatch(Msg.Home.SetLayout(TodayLayout(listOf(listOf("@bonus"))))) }
        waitForIdle()
        has("+900 kcal", "Today’s target · 3,300 kcal")
        tap("Workout bonus")
        tap("Macros")
        has("3,300 kcal left", "0 / 3,300 kcal")
        tap("+900 kcal workout bonus")
        has("Base goal", "2,400 kcal", "Today’s goal", "3,300 kcal")
        tap("+900 kcal")
        tap("Add to today’s goal")
        has("Log only · 3,300 → 2,400 kcal")
        tap("Save calories")
        has("2,400 kcal left")
        gone("+900 kcal workout bonus")
        tab("Progress")
        tap("History")
        tap("Cross trainer")
        tap("900 active kcal · Log only")
        tap("Remove calories")
        has("Log calories burned")
        assertEquals(null, persistedState().activitySessions.single().calories)
    }

    @Test fun manualCardioCreditsOnlyASavedVisitAndDoesNotRepeatItsCalories() = with(app.screen) {
        tap("Quick actions")
        tap("Log activity")
        tap("Cross trainer")
        tap("30 min", 1) // The first time is the session total, the second is editable.
        tap("60 min")
        tap("Log calories burned")
        type("900")
        tap("Save calories")
        has("+900 kcal workout bonus")
        check(persistedState().activitySessions.isEmpty())
        tap("Save session")
        tab("Food")
        tap("+900 kcal workout bonus")
        has("Cross trainer · 60 min", "3,300 kcal left")
        tab("Progress")
        tap("History")
        tap("Cross trainer")
        tap("Repeat")
        has("Log calories burned", "Start training")
        tap("Save session")
        tab("Food")
        has("3,300 kcal left")
    }

    @Test fun strengthBonusCanBeAddedAfterLeavingTheRecap() = with(app.screen) {
        tap("Start workout")
        tap("Log 80kg × 5 reps")
        tap("Finish")
        has("Finish workout", "Keep training")
        tap("Finish workout")
        has("Workout saved", "Log calories burned")
        tap("Done")
        tab("Progress")
        tap("History")
        tap("Workout A")
        tap("Log calories burned")
        type("300")
        tap("Save calories")
        tap("Close")
        tab("Food")
        has("2,700 kcal left", "+300 kcal workout bonus")
        assertEquals(300, persistedState().history.single().calories?.kcal)
    }
}
