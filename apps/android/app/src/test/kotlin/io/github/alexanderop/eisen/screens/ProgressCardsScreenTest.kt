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

    @Test fun addReorderCancelAndRemoveEveryCard() = with(app.screen) {
        inView("Choose progress cards", "Start workout")
        gone("At a glance", "Customize")
        tap("Choose progress cards")
        tap("Add card")
        tap("Add Weekly goal")
        tap("Add card")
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
        tap("Add card")
        tap("Add Protein")
        tap("Save layout")
        has("Protein", "No entry today")
    }

    private fun Screen.chooseThreeCards() {
        tap("Choose progress cards")
        for (name in listOf("Bench Press", "Weekly goal", "Training time")) {
            tap("Add card")
            tap("Add $name")
        }
        tap("Save layout")
    }

    @Test @Fixture("lifter")
    fun historyDoesNotSelectCardsAndCancelLeavesTodayEmpty() = with(app.screen) {
        inView("Choose progress cards")
        gone("At a glance", "All progress")
        tap("Choose progress cards")
        tap("Quick add Training mix")
        tap("Close")
        app.restart()
        inView("Choose progress cards")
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
        tap("Customize")
        inView("Select Bench Press, card 1", "Select Weekly goal, card 2", "Save layout")
        tap("Select Training time, card 3")
        tap("Feature Training time")
        has("Select Training time, card 1", "Select Bench Press, card 2")
        tap("Add card")
        tap("Back to layout")
        tap("Close")
        tap("Customize")
        has("Select Bench Press, card 1")
        tap("Quick add Training mix")
        has("Select Training mix, card 4", "Last 28 days")
        tap("Feature Training mix")
        tap("Save layout")
        app.restart()
        tap("Training mix")
        has("Training time by sport", "Last 28 days", "Strength")
    }

    @Test fun repeatedCardsScrollAndCanBeRemovedIndividually() = with(app.screen) {
        tap("Choose progress cards")
        repeat(11) {
            tap("Add card")
            tap("Add Weekly goal")
        }
        inView("Select Weekly goal, card 11", "Save layout", "Add card")
        tap("Remove Weekly goal")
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
        tap("Choose progress cards")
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
        tab("Today")
        tap("Calories")
        has("Daily energy intake", "No entry today")
        tap("Close")
        tap("All progress")
        has("Overview", "Pin Weekly goal to Today", "Unpin Calories from Today")
    }
}
