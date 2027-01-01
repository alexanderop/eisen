package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.assertIsNotEnabled
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.exportJson
import io.github.alexanderop.eisen.feature.workout.ActivityBlock
import io.github.alexanderop.eisen.feature.workout.ActivityRoutine
import io.github.alexanderop.eisen.feature.workout.ActivitySession
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.state.TodayLayout
import io.github.alexanderop.eisen.feature.habits.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HabitsScreenTest {
    @get:Rule val app = EisenApp("food", touch = true)

    private fun Screen.openHabits() = runOnUiThread { Eisen.dispatch(Msg.Habits.Open) }

    @Test fun createCompleteCorrectAndReopenFromToday() = with(app.screen) {
        runOnUiThread { Eisen.dispatch(Msg.Home.SetLayout(TodayLayout(listOf(listOf("@habits"))))) }
        tap("Add habit")
        has("Pick your first habit")
        tap("See all habits")
        type("Morning walk")
        tap("Create")
        tap("Add habit")
        has("Today", "0 of 1 done")
        tap("Back")
        tap("Complete Morning walk")
        assertEquals(1.0, persistedState().habits.single().entries.values.single(), 0.0)
        has("All done")
        app.restart()
        tap("Clear Morning walk")
        assertTrue(persistedState().habits.single().entries.isEmpty())
        tap("Habits")
        tap("Morning walk")
        tap("Edit Morning walk")
        val before = persistedState().habits
        tap("Save habit")
        assertEquals(before, persistedState().habits)
        back()
        has("0 of 1 done")
    }

    @Test fun addingAWorkoutGoalMidweekShowsTheWorkoutsAlreadyLogged() = with(app.screen) {
        // Wednesday's fixture clock. Two earlier days, one today, plus Sunday and a second session on Monday.
        fun workout(daysAgo: Long, id: String) = ActivitySession(id, NOW - daysAgo * 86_400_000 - 3_600_000,
            ActivityRoutine("Cardio", listOf(ActivityBlock("Cross trainer", 20))))
        val sessions = listOf(workout(3, "sunday"), workout(2, "monday"), workout(2, "duplicate-day"),
            workout(1, "tuesday"), workout(0, "today"))
        val state = Eisen.model.state.copy(activitySessions = sessions, history = emptyList(), timerSessions = emptyList())
        runOnUiThread { Eisen.dispatch(Msg.Data.Import(exportJson(Eisen.model.copy(state = state)))) }
        waitForIdle()
        openHabits()
        tap("Any workout")
        tap("5× a week, any day")
        tap("Add habit")
        has("Any workout", "3 of 5 this week")
        assertTrue(persistedState().habits.single().entries.isEmpty())
        app.restart()
        openHabits()
        has("3 of 5 this week")
    }

    @Test fun anIdeaBringsItsAmountAndACountCanBeUndoneAndTyped() = with(app.screen) {
        openHabits()
        tap("Drink water")
        has("8 glasses · Every day")
        tap("Change icon")
        tap("Search icons")
        type("coffee")
        tap("Coffee")
        tap("Blue")
        tap("Add habit")
        val habit = persistedState().habits.single()
        assertEquals(HabitIcon.COFFEE to HabitColor.BLUE, habit.icon to habit.color)
        assertEquals(8.0 to "glasses", habit.rules.single().target to habit.rules.single().unit)
        tap("Add 1 to Drink water")
        has("1 of 8 glasses")
        tap("Undo")
        has("0 of 8 glasses")
        tap("Drink water")
        tap("Increase Drink water")
        assertEquals(mapOf("2026-11-25" to 1.0), persistedState().habits.single().entries)
        tap("Clear entry")
        assertTrue(persistedState().habits.single().entries.isEmpty())
    }

    @Test fun everyLayoutLogsAndTheChoiceStays() = with(app.screen) {
        openHabits()
        tap("Read")
        tap("Just do it")
        tap("Add habit")
        for ((name, layout) in listOf("Tiles" to HabitLayout.TILES, "History" to HabitLayout.HISTORY, "Rows" to HabitLayout.ROWS)) {
            tap("Layout")
            tap(name)
            assertEquals(layout, persistedState().settings.habitLayout)
            tap("Complete Read")
            has("All done")
            tap("Clear Read")
            has("0 of 1 done")
        }
        tap("Layout")
        tap("Tiles")
        app.restart()
        openHabits()
        tap("View Read")
        has("Edit Read", "in a row")
    }

    @Test fun leavingAsksDeletingIsUndoneAndAPauseIsKeptApart() = with(app.screen) {
        openHabits()
        tap("No alcohol")
        tap("Per week")
        back()
        tap("Keep editing")
        has("None at all · 3× a week, any day")
        tap("Add habit")
        tap("No alcohol")
        tap("Slipped")
        assertEquals(1.0, persistedState().habits.single().entries.values.single(), 0.0)
        tap("Edit No alcohol")
        tap("Delete habit")
        assertTrue(persistedState().habits.isEmpty())
        tap("Undo")
        assertEquals("No alcohol", persistedState().habits.single().name)
        tap("No alcohol")
        tap("Edit No alcohol")
        tap("Pause habit")
        has("Paused", "Nothing planned")
        gone("Complete No alcohol")
        tap("No alcohol")
        tap("Edit No alcohol")
        tap("Resume habit")
        has("Complete No alcohol")
    }

    @Test fun compactCardsCompleteAndClearWithoutLeavingToday() = with(app.screen) {
        openHabits()
        tap("Read")
        tap("Just do it")
        tap("Add habit")
        tap("Back")
        for (row in listOf(listOf("@habits", "@food"), listOf("@habits", "@food", "@weigh"))) {
            runOnUiThread { Eisen.dispatch(Msg.Home.SetLayout(TodayLayout(listOf(row)))) }
            tap("Complete Read")
            has(if (row.size == 2) "All done" else "1/1")
            assertEquals(1.0, persistedState().habits.single().entries.values.single(), 0.0)
            tap("Clear Read")
            has(if (row.size == 2) "0 of 1 done" else "0/1")
            assertTrue(persistedState().habits.single().entries.isEmpty())
        }
    }

    @Test fun compactCardsShowTheDayAndOpenHabits() = with(app.screen) {
        runOnUiThread { Eisen.dispatch(Msg.Home.SetLayout(TodayLayout(listOf(listOf("@habits", "@food"))))) }
        tap("Add habit")
        tap("Read")
        tap("Add habit")
        tap("Back")
        has("0 of 1 done", "Next: Read")
        runOnUiThread { Eisen.dispatch(Msg.Home.SetLayout(TodayLayout(listOf(listOf("@habits", "@food", "@weigh"))))) }
        has("0/1")
        tap("Add 5 to Read")
        assertEquals(5.0, persistedState().habits.single().entries.values.single(), 0.0)
        tap("Undo")
        assertTrue(persistedState().habits.single().entries.isEmpty())
        tap("Habits")
        has("Add 5 to Read")
    }

    @Test fun quickActionsOpenHabitsAndTheBarLeavesThemWithoutLosingADraft() = with(app.screen) {
        tab("Food")
        tap("Quick actions")
        has("Add your first")
        tap("Habits")
        tap("Read")
        // A tab would drop the form without asking.
        gone("Progress")
        tap("Just do it")
        tap("Add habit")
        tap("Read")
        has("Edit Read")
        tab("Food")
        tap("Quick actions")
        has("0 of 1 done")
        tap("Habits")
        // A new visit starts on the list, not on the habit left open.
        gone("Edit Read")
        tap("Complete Read")
        tap("Quick actions")
        gone("Add your first")
        back()
        tab("Today")
        tap("Clear Read")
        assertTrue(persistedState().habits.single().entries.isEmpty())
    }

    @Test fun anEarlierWeekIsBrowsedAndCorrected() = with(app.screen) {
        openHabits()
        tap("Read")
        tap("Just do it")
        tap("Add habit")
        has("This week · Nov 23 – Nov 29")
        find("Previous week").assertIsNotEnabled()
        find("Next week").assertIsNotEnabled()
        tap(Regex("Tuesday, November 24, 2026, .*"))
        has("YESTERDAY", "Nothing planned")
        tap("Back to today")
        has("Complete Read")
    }
}
