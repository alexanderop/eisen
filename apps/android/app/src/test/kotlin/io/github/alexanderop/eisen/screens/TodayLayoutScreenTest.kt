package io.github.alexanderop.eisen.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TodayLayoutScreenTest {
    @get:Rule val app = EisenApp("food")

    @Config(qualifiers = "w360dp-h710dp-xhdpi")
    @Test fun customRowsPreviewSaveAndSurviveRestart() = with(app.screen) {
        tap("Edit Today")
        tap("Blank")
        tap("Add row")
        tap("3 cards in row 1")
        for ((index, name) in listOf("Food diary", "Steps", "Protein").withIndex()) {
            tap("Add card in row 1, position ${index + 1}")
            tap("Add $name")
        }
        tap("Preview")
        has("Food diary", "Steps", "Protein", "Keep editing")
        assertNull(persistedState().todayLayout)
        val tiles = listOf("Food diary", "Steps", "Protein").map { find(it).fetchSemanticsNode().boundsInRoot }
        assertTrue(tiles.zipWithNext().all { (left, right) -> left.right <= right.left && left.top < right.bottom })
        tap("Keep editing")
        tap("2 cards in row 1")
        has("Edit Protein in row 2, position 1")
        tap("Move row 2 up")
        tap("Save layout")
        app.restart()
        val rows = listOf(listOf("protein"), listOf("@food", "steps"))
        assertEquals(rows, persistedState().todayLayout?.rows)
        has("Edit Today", "Protein", "Food diary", "Steps")
        gone("Start workout", "Good morning.", "Choose progress cards")
        val food = find("Food diary").fetchSemanticsNode().boundsInRoot
        val steps = find("Steps").fetchSemanticsNode().boundsInRoot
        assertTrue(food.right <= steps.left)
        tap("Steps")
        has("Log steps")
        tap("Close")
        tap("Food diary")
        has("+ Add food")
    }

    @Config(qualifiers = "w320dp-h710dp-xhdpi")
    @Test fun narrowWindowReflowsThreeCardsWithoutRewritingTheRow() = with(app.screen) {
        tap("Edit Today")
        tap("Nutrition")
        tap("Move row 3 up")
        tap("Move row 2 up")
        tap("Save layout")
        inView("Workout bonus", "Steps", "Weigh in")
        // Read both positions without scrolling the list between measurements.
        val steps = onNode(hasText("Steps")).fetchSemanticsNode().boundsInRoot
        val weigh = onNode(hasText("Weigh in")).fetchSemanticsNode().boundsInRoot
        assertTrue("Steps $steps should be above Weigh in $weigh", steps.bottom <= weigh.top)
        assertEquals(listOf("@bonus", "steps", "@weigh"), persistedState().todayLayout?.rows?.first())
    }

    @Test fun dragOnTodaySwapsSectionsWithoutStartingAWorkoutOrOpeningTheEditor() = with(app.screen) {
        inView("Start workout", "Weigh in")
        slide("Start workout", 0, "Weigh in")
        gone("Save layout", "Log 5 reps")
        app.restart()
        val rows = persistedState().todayLayout?.rows
        assertEquals(listOf(listOf("@greeting"), listOf("@weigh"), listOf("@workout")), rows?.take(3))
        assertTrue(rows.orEmpty().contains(listOf("@recovery")))
        inView("Weigh in", "Start workout")
        assertTrue(onNode(hasText("Weigh in")).fetchSemanticsNode().boundsInRoot.bottom <
            onNode(hasText("Start workout")).fetchSemanticsNode().boundsInRoot.top)
    }

    @Config(qualifiers = "w320dp-h710dp-xhdpi")
    @Test fun dropAcrossWrappedRowsOnlySwapsTheTwoSavedSlots() = with(app.screen) {
        tap("Edit Today")
        tap("Nutrition")
        tap("Move row 3 up")
        tap("Move row 2 up")
        tap("Save layout")
        val before = requireNotNull(persistedState().todayLayout)
        slide("Steps", 0, "Weigh in")
        val after = requireNotNull(persistedState().todayLayout)
        assertEquals(before.copy(rows = listOf(listOf("@bonus", "@weigh", "steps")) + before.rows.drop(1)), after)
        tap("Steps")
        has("Log steps")
    }

    @Test fun droppingOnAControlOutsideTheCardsDoesNothing() = with(app.screen) {
        slide("Start workout", 0, "Choose progress cards")
        gone("Save layout", "Log 5 reps", "Add card")
        assertNull(persistedState().todayLayout)
        hold("Start workout")
        has("Edit Workout in row 2, position 1")
    }

    @Config(qualifiers = "w360dp-h610dp-xhdpi")
    @Test fun holdingAtTheEdgeReachesCardsBelowTheFold() = with(app.screen) {
        val start = find("Start workout").fetchSemanticsNode().boundsInRoot.center
        val list = onAllNodes(hasScrollToNodeAction())[0].fetchSemanticsNode().boundsInRoot
        val edge = Offset(list.center.x, list.bottom - 8f)
        mainClock.autoAdvance = false
        try {
            onRoot().performTouchInput { down(start) }
            mainClock.advanceTimeBy(1_000)
            onRoot().performTouchInput { moveTo(edge) }
            mainClock.advanceTimeBy(2_000)
            val food = onNode(hasText("FOOD TODAY")).fetchSemanticsNode().boundsInRoot.center
            onRoot().performTouchInput {
                moveTo(food)
                up()
            }
        } finally {
            mainClock.autoAdvance = true
        }
        waitForIdle()
        assertEquals(listOf("@food"), persistedState().todayLayout?.rows?.get(1))
        inView("Start workout")
    }

    @Test fun draggingPinsKeepsTheAdaptiveDashboard() = with(app.screen) {
        tap("Choose progress cards")
        for (name in listOf("Protein", "Steps", "Body weight")) {
            tap("Add card")
            tap("Add $name")
        }
        tap("Save layout")
        find("Body weight")
        slide("Steps", 0, "Body weight")
        app.restart()
        assertNull(persistedState().todayLayout)
        assertEquals(listOf("protein", "weight", "steps"), persistedState().todayCards)
        has("Customize", "All progress")
    }

    @Test fun aPinCanSwapWithASectionAndMoveAgainWithoutReloading() = with(app.screen) {
        tap("Choose progress cards")
        tap("Add card")
        tap("Add Steps")
        tap("Save layout")
        slide("Steps", 0, "Start workout")
        assertEquals(listOf("steps"), persistedState().todayLayout?.rows?.get(1))
        slide("Steps", 0, "Start workout")
        assertEquals(listOf("steps"), persistedState().todayLayout?.rows?.get(2))
        tap("Steps")
        has("Log steps")
    }

    @Test fun dragCardsAndReplaceOneFromTheGallery() = with(app.screen) {
        tap("Choose progress cards")
        tap("Edit whole page")
        tap("Nutrition")
        val first = find("Edit Protein in row 2, position 1")
        val second = find("Edit Body weight in row 2, position 2")
        val delta = second.fetchSemanticsNode().boundsInRoot.center - first.fetchSemanticsNode().boundsInRoot.center
        first.performTouchInput { down(center) }
        mainClock.advanceTimeBy(1_000)
        first.performTouchInput {
            for (step in 1..4) moveTo(center + delta * (step / 4f))
            up()
        }
        has("Edit Body weight in row 2, position 1", "Edit Protein in row 2, position 2")
        tap("Edit Protein in row 2, position 2")
        tap("Replace card")
        tap("Search cards and exercises")
        type("workout bonus")
        tap("Add Workout bonus")
        tap("Save layout")
        assertEquals(listOf("weight", "@bonus"), persistedState().todayLayout?.rows?.get(1))
    }

    @Test fun blankPreservesResumeAndNavigation() = with(app.screen) {
        tap("Edit Today")
        tap("Blank")
        tap("Save layout")
        app.restart()
        has("Add your first row", "Settings", "Week planner")
        gone("Start workout", "Good morning.", "Weigh in")
        tab("Train")
        tap("Start workout")
        back()
        tab("Today")
        has("Resume workout")
        tap("Resume workout")
        has("Log 5 reps")
    }

    @Test fun presetsSwapAndUndoAreDraftOnly() = with(app.screen) {
        hold("Start workout")
        has("Save layout")
        tap("Balanced")
        tap("Edit Workout in row 2, position 1")
        tap("Move or swap")
        tap("Edit Food diary in row 3, position 1")
        has("Edit Food diary in row 2, position 1")
        tap("Undo layout change")
        has("Edit Workout in row 2, position 1")
        tap("Remove row 1")
        tap("Cancel editing")
        has("Good morning.", "Start workout")
        assertNull(persistedState().todayLayout)
        tap("Edit Today")
        tap("Nutrition")
        tap("Save layout")
        app.restart()
        has("FOOD TODAY", "Protein", "Body weight", "Workout bonus")
        gone("Start workout", "Good morning.", "At a glance")
    }
}
