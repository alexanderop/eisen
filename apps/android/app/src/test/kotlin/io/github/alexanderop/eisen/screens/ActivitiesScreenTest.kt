package io.github.alexanderop.eisen.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ActivitiesScreenTest {
    @get:Rule val app = EisenApp("food")

    @Config(qualifiers = "w320dp-h710dp-xhdpi", fontScale = 1.3f)
    @Test fun repeatedMovesStayInTheListAndSaveInOrder() = with(app.screen) {
        tap("Quick actions")
        tap("Log activity")
        tap("Cross trainer")
        for (sport in listOf("Boxing", "Jump rope", "Walking")) {
            tap("Add activity")
            tap(sport)
        }
        tap("Reorder activities")
        find("Move up").assertIsNotEnabled()
        repeat(3) { tap("Move down", it) }
        has("4. Cross trainer · 30 min")
        onAllNodesWithText("Move down")[3].assertIsNotEnabled()
        val actions = find("4. Cross trainer · 30 min").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Move up"), actions.map { it.label })
        runOnIdle { actions.single().action() }
        has("3. Cross trainer · 30 min")
        tap("Move down", 2)
        tap("Done reordering")
        tap("Save session")
        app.restart()
        assertEquals(listOf("Boxing", "Jump rope", "Walking", "Cross trainer"),
            persistedState().activitySessions.single().routine.blocks.map { it.sport })
    }

    @Test fun `a mixed visit repeats in two taps and counts once each time`() = with(app.screen) {
        tap("Quick actions")
        tap("Log activity")
        tap("Cross trainer")
        tap("Add activity")
        tap("Boxing")
        tap("Add activity")
        tap("Jump rope")
        tap("30 min", 2)
        tap("15 min")
        has("75 min", "Today · Counts as one workout")
        tap("Save as routine")
        type("Boxing mix")
        tap("Save session and routine")
        app.restart()
        has("1 of 3 workouts this week. Opens Progress.")
        tap("Repeat · 75 min")
        tap("Save session")
        has("2 of 3 workouts this week. Opens Progress.")
        tab("Progress")
        tap("History")
        tap("Boxing mix")
        has("Jump rope · 15 min")
        tap("Close")
        tap("Summary")
        has("Training time", "150 min", "60 min", "30 min")
        tap("Quick actions")
        tap("Log activity")
        tap("Boxing mix · 75 min")
        tap("15 min")
        tap("10 min")
        tap("Save session")
        has("220 min")
        assertEquals(json("15"), saved("activityRoutines.0.blocks.2.minutes"))
        assertEquals(json("10"), saved("activitySessions.0.routine.blocks.2.minutes"))
    }

    @Test fun `a custom sport becomes a recent choice and history can repeat or delete it`() = with(app.screen) {
        tap("Quick actions")
        tap("Log activity")
        type("Bouldering")
        tap("Add sport")
        tap("Save session")
        tap("Quick actions")
        tap("Log activity")
        has("Recent", "Bouldering")
        tap("Cancel")
        tab("Progress")
        tap("History")
        tap("Bouldering")
        tap("Repeat")
        has("Bouldering", "Save session")
        tap("Cancel")
        tap("Bouldering")
        tap("Delete Bouldering")
        tap("Undo")
        check(persistedState().activitySessions.size == 1)
        tap("Bouldering")
        tap("Delete Bouldering")
        has("Nothing logged yet")
        absentFromList("Bouldering")
        check(persistedState().activitySessions.isEmpty())
    }

    @Test fun `indoor cycling is a sport to log, with its picture on Today`() = with(app.screen) {
        tap("Quick actions")
        tap("Log activity")
        tap("Indoor cycling")
        has("Indoor cycling", "30 min", "Details · Stopwatch")
        tap("Save session")
        has("LAST ACTIVITY SESSION", "Indoor cycling", "Repeat · 30 min")
    }
}
