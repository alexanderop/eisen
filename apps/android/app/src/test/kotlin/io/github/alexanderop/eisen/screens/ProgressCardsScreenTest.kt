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

    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    @Test fun firstWeighInAndTrendStayInViewAsTheCardCatalogGrows() = with(app.screen) {
        tab("Progress")
        tap("History")
        tap("Summary")
        tap("Body")
        inView("Log weight")
        tap("Log weight")
        tap("Save 80 kg")
        inView("Log weight", "Weight over time, 1 weight, trend 80 kg, from 80 kg today")
        has("Pin Weight trend to Today", "Pin Carbs to Today", "Pin Fat to Today")
    }

    @Test fun emptyCardsOpenTheUsualEditorsWithoutSavingOnCancel() = with(app.screen) {
        tab("Progress")
        tap("Pin Weight trend to Today")
        tap("Pin Protein to Today")
        tab("Today")
        tap("Weight trend")
        tap("Log weight")
        has("Save 80 kg")
        back()
        tap("Weight trend")
        has("Log weight")
        tap("Close")
        tap("Protein")
        tap("Log food")
        has("Add food", "Search foods")
        back()
        assertEquals(listOf("weight-trend", "protein"), persistedState().todayCards)
    }

    @Test fun addReorderCancelAndRemoveEveryCard() = with(app.screen) {
        inView("Add a card", "Start workout")
        gone("At a glance", "Customize")
        tap("Add a card")
        tap("Add Weekly goal")
        tap("Add card")
        tap("Search cards and exercises")
        type("bench")
        tap("Add Bench Press")
        tap("Edit Bench Press in row 4, position 1")
        tap("Feature Bench Press")
        tap("Save layout")
        app.restart()
        assertEquals(listOf("lift:bench:LOAD", "sessions"), persistedState().todayCards)
        tap("Edit cards")
        tap("Edit Bench Press in row 3, position 1")
        tap("Remove from Today")
        tap("Cancel editing")
        tap("Discard changes")
        tap("Bench Press")
        has("Log a set in a workout to see your progress.")
        tap("Remove from Today")
        tap("Edit cards")
        tap("Edit Weekly goal in row 3, position 1")
        tap("Remove from Today")
        tap("Save layout")
        app.restart()
        has("Add a card", "Start workout", "Week planner")
        gone("At a glance")
        tap("Add a card")
        tap("Add Protein")
        tap("Save layout")
        has("Protein", "No entry today")
    }

    private fun Screen.chooseThreeCards() {
        tap("Edit cards")
        for (name in listOf("Bench Press", "Weekly goal", "Training time")) {
            tap("Add card")
            tap("Add $name")
        }
        tap("Save layout")
    }

    @Test @Fixture("lifter")
    fun historyDoesNotSelectCardsAndCancelLeavesTodayEmpty() = with(app.screen) {
        inView("Add a card")
        gone("At a glance", "All progress")
        tap("Add a card")
        tap("Quick add Training mix")
        tap("Cancel editing")
        tap("Discard changes")
        app.restart()
        inView("Add a card")
        tab("Progress")
        has("Pin Bench Press to Today", "Pin Weekly goal to Today")
        tap("Pin Training time to Today")
        app.restart()
        assertEquals(listOf("time"), persistedState().todayCards)
        has("At a glance", "Training time")
    }

    @Test @Fixture("lifter")
    fun aPinFollowsTheExerciseAcrossTabsAndRestarts() = with(app.screen) {
        chooseThreeCards()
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

    @Test @Fixture("lifter")
    fun previewMovesRealChartsAndOnlySavesOnRequest() = with(app.screen) {
        chooseThreeCards()
        tap("Edit cards")
        has("Edit Bench Press in row 3, position 1", "Edit Weekly goal in row 4, position 1", "Save layout")
        tap("Edit Training time in row 4, position 2")
        tap("Feature Training time")
        has("Edit Training time in row 3, position 1", "Edit Bench Press in row 4, position 1")
        tap("Add card")
        tap("Back to layout")
        tap("Cancel editing")
        tap("Discard changes")
        tap("Edit cards")
        has("Edit Bench Press in row 3, position 1")
        tap("Add card")
        tap("Quick add Training mix")
        tap("Edit Training mix in row 5, position 1")
        tap("Feature Training mix")
        tap("Preview")
        org.junit.Assert.assertTrue("Last 28 days" in texts())
        tap("Save layout")
        app.restart()
        tap("Training mix")
        has("Training time by sport", "Last 28 days", "Strength")
    }

    @Test fun repeatedCardsScrollAndCanBeRemovedIndividually() = with(app.screen) {
        tap("Edit cards")
        repeat(11) {
            tap("Add card")
            tap("Add Weekly goal")
        }
        inView("Edit Weekly goal in row 8, position 2", "Save layout", "Add card")
        tap("Edit Weekly goal in row 8, position 2")
        tap("Remove from Today")
        tap("Save layout")
        app.restart()
        assertEquals(List(10) { "sessions" }, persistedState().todayCards)
        has("All progress", "Week planner")
        tap("Weekly goal")
        tap("Remove from Today")
        assertEquals(List(9) { "sessions" }, persistedState().todayCards)
    }

    @Test @Fixture("lifter")
    fun chooseAllTenCardsAndKeepTheExerciseAndRoutine() = with(app.screen) {
        val picks = linkedMapOf(
            "Training mix" to null, "Sets by muscle group" to null, "Protein sources" to null,
            "Same lift, same load" to "Bench Press", "Last trained" to null, "Lift goal" to "Bench Press",
            "Workout duration" to "Workout B", "Reps in reserve" to null, "Active days" to null, "Plan follow-through" to null,
        )
        tap("Edit cards")
        for ((title, choice) in picks) {
            tap("Add card")
            tap("Add $title")
            if (choice != null) tap("Add $title for $choice")
        }
        tap("Save layout")
        app.restart()
        assertEquals(listOf("training-mix", "muscle-sets", "protein-sources", "compare:bench", "last-trained",
            "goal:bench", "duration:B", "rir", "active-days", "plan-follow"), persistedState().todayCards)
        for (title in picks.keys) has(title)
        tap("Lift goal")
        tap("Set lift goal")
        has("Bench Press goal")
        tap("Save goal")
        has("Edit lift goal", "Milestones", "Next")
        tap("Close")
        tap("Workout duration")
        tap("Workout A")
        tap("Update card")
        app.restart()
        assertEquals("duration:A", persistedState().todayCards?.single { it.startsWith("duration:") })
        tab("Progress")
        has("Unpin Sets by muscle group from Today", "Unpin Active days from Today", "Unpin Protein sources from Today")
    }

    @Test fun allProgressAlwaysReturnsToTheCurrentWeek() = with(app.screen) {
        tab("Progress")
        tap("Pin Weekly goal to Today")
        tap("Previous week")
        has("WEEK IN REVIEW")
        tab("Today")
        tap("All progress")
        has("WEEKLY GOAL", "Your stats", "Pin Protein to Today")
    }

    @Test fun anEmptyLayoutCanBeRebuiltFromProgress() = with(app.screen) {
        tab("Progress")
        tap("Pin Weekly goal to Today")
        tap("Unpin Weekly goal from Today")
        tap("Body")
        tap("Pin Calories to Today")
        has("Unpin Calories from Today")
        gone("Undo")
        tab("Today")
        tap("Calories")
        has("Daily energy intake", "No entry today")
        tap("Close")
        tap("All progress")
        has("Overview", "Pin Weekly goal to Today", "Unpin Calories from Today")
    }
}
