package io.github.alexanderop.eisen.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.click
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
    @get:Rule val app = EisenApp("food", touch = true)

    @Config(qualifiers = "w360dp-h710dp-xhdpi")
    @Test fun customRowsPreviewSaveAndSurviveRestart() = with(app.screen) {
        tap("Edit cards")
        tap("My templates")
        tap("Preview Blank")
        tap("Use layout")
        tap("Add card")
        tap("Add Food diary")
        tap("Edit Food diary in row 1, position 1")
        tap("Add beside")
        tap("Add Steps")
        tap("Edit Steps in row 1, position 2")
        tap("3 cards in row 1")
        tap("Add card in row 1, position 3")
        tap("Add Protein")
        has("Preview")
        gone("Keep editing")
        assertNull(persistedState().todayLayout)
        val tiles = listOf("Food diary", "Steps", "Protein").mapIndexed { index, title ->
            find("Edit $title in row 1, position ${index + 1}").fetchSemanticsNode().boundsInRoot
        }
        assertTrue(tiles.zipWithNext().all { (left, right) -> left.right <= right.left && left.top < right.bottom })
        tap("Edit Steps in row 1, position 2")
        tap("2 cards in row 1")
        tap("Edit Protein in row 2, position 1")
        tap("Move row 2 up")
        tap("Save layout")
        app.restart()
        val rows = listOf(listOf("protein"), listOf("@food", "steps"))
        assertEquals(rows, persistedState().todayLayout?.rows)
        has("Edit cards", "Protein", "Food diary", "Steps")
        gone("Start workout", "Good morning.", "At a glance")
        val food = find("Food diary").fetchSemanticsNode().boundsInRoot
        val steps = find("Steps").fetchSemanticsNode().boundsInRoot
        assertTrue(food.right <= steps.left)
        tap("Steps")
        has("Log steps")
        tap("Close")
        tap("Food diary")
        has("Add food")
    }

    @Config(qualifiers = "w320dp-h710dp-xhdpi")
    @Test fun narrowWindowReflowsThreeCardsWithoutRewritingTheRow() = with(app.screen) {
        tap("Edit cards")
        tap("My templates")
        tap("Preview Nutrition")
        tap("Use layout")
        tap("Edit Steps in row 3, position 2")
        tap("Move row 3 up")
        tap("Edit Steps in row 2, position 2")
        tap("Move row 2 up")
        tap("Save layout")
        inView("Workout bonus", "Steps", "Weigh in")
        // Read both positions without scrolling the list between measurements.
        val steps = onNode(hasText("Steps")).fetchSemanticsNode().boundsInRoot
        val weigh = onNode(hasText("Weigh in")).fetchSemanticsNode().boundsInRoot
        assertTrue("Steps $steps should be above Weigh in $weigh", steps.bottom <= weigh.top)
        assertEquals(listOf("@bonus", "steps", "@weigh"), persistedState().todayLayout?.rows?.first())
    }

    @Test fun homeNeverReordersButAStationaryHoldStillOpensTheEditor() = with(app.screen) {
        inView("Start workout", "Weigh in")
        slide("Start workout", 0, "Weigh in")
        gone("Save layout", "Log 80kg × 5 reps")
        assertNull(persistedState().todayLayout)
        hold("Start workout")
        has("Edit Workout in row 2, position 1")
        tap("Cancel editing")
        tap("Start workout")
        has("Log 80kg × 5 reps")
    }

    private fun Screen.dragInEditor(from: String, to: String) {
        find(from)
        find(to)
        // The source can move or wrap under the pointer as the preview changes.
        // Keep both ends in the sheet's coordinates, independent of the animated tile.
        val sheet = onAllNodes(isRoot()).onLast()
        val start = onNode(hasContentDescription(from)).fetchSemanticsNode().boundsInRoot.center
        sheet.performTouchInput { down(start) }
        mainClock.advanceTimeBy(1_000)
        val end = onNode(hasContentDescription(to)).fetchSemanticsNode().boundsInRoot.center
        sheet.performTouchInput {
            for (step in 1..4) moveTo(start + (end - start) * (step / 4f))
            up()
        }
        waitForIdle()
    }

    @Config(qualifiers = "w320dp-h710dp-xhdpi")
    @Test fun dragAcrossWrappedRowsOnlyChangesTheDraftUntilSave() = with(app.screen) {
        tap("Edit cards")
        tap("My templates")
        tap("Preview Nutrition")
        tap("Use layout")
        dragInEditor("Edit Steps in row 3, position 2", "Edit Weigh-in in row 3, position 3")
        has("Edit Steps in row 3, position 3")
        assertNull(persistedState().todayLayout)
        tap("Save layout")
        app.restart()
        assertEquals(listOf("@bonus", "@weigh", "steps"), persistedState().todayLayout?.rows?.get(2))
        tap("Steps")
        has("Log steps")
    }

    @Test fun livePreviewShowsActualFoodDataButTapsOnlyEditTheCard() = with(app.screen) {
        tap("Edit cards")
        tap("My templates")
        tap("Preview Blank")
        tap("Use layout")
        tap("Add card")
        tap("Add Food diary")
        val tile = find("Edit Food diary in row 1, position 1")
        assertTrue("2,400 kcal left" in texts())
        tile.performTouchInput { click(center) }
        has("Replace card", "Move card", "Add beside")
        tap("Remove from Today")
        has("Food diary removed from Today")
        tap("Undo")
        has("Edit Food diary in row 1, position 1")
        tap("Cancel editing")
        tap("Discard changes")
        assertNull(persistedState().todayLayout)
    }

    @Config(qualifiers = "w360dp-h610dp-xhdpi")
    @Test fun dragAtTheEdgeCanReachCardsBelowTheFold() = with(app.screen) {
        tap("Edit cards")
        val start = find("Edit Workout in row 2, position 1").fetchSemanticsNode()
        val list = generateSequence(start) { it.parent }.first { hasScrollToNodeAction().matches(it) }.boundsInRoot
        val edge = Offset(list.center.x, list.bottom - 8f)
        val sheet = onAllNodes(isRoot()).onLast()
        mainClock.autoAdvance = false
        try {
            sheet.performTouchInput { down(start.boundsInRoot.center) }
            mainClock.advanceTimeBy(1_000)
            sheet.performTouchInput { moveTo(edge) }
            mainClock.advanceTimeBy(2_000)
            val food = onNode(hasContentDescription("Edit Food diary in row 9, position 1")).fetchSemanticsNode().boundsInRoot.center
            sheet.performTouchInput {
                moveTo(food)
                up()
            }
        } finally {
            mainClock.autoAdvance = true
        }
        inView("Edit Workout in row 9, position 1")
        assertNull(persistedState().todayLayout)
        tap("Save layout")
        assertEquals(listOf("@food"), persistedState().todayLayout?.rows?.get(1))
    }

    @Test fun findChartsAndSpecificExercisesWithoutChoosingTheirFamilyFirst() = with(app.screen) {
        tap("Edit cards")
        tap("My templates")
        tap("Preview Blank")
        tap("Use layout")
        tap("Add card")
        tap("Charts")
        tap("Search cards and exercises")
        type("weekly sets")
        tap("Add Weekly sets")
        tap("Add card")
        tap("Search cards and exercises")
        type("bench goal")
        tap("Add Lift goal for Bench Press")
        tap("Add card")
        tap("Nutrition")
        tap("Add Carbs")
        tap("Save layout")
        app.restart()
        assertEquals(listOf("weekly-sets", "goal:bench", "carbs"), persistedState().todayLayout?.pins)
        has("Weekly sets", "Lift goal", "Carbs")
    }

    @Test fun hiddenSectionsCanBeRearrangedAfterResizing() = with(app.screen) {
        tap("Edit cards")
        tap("Edit After training in row 5, position 1")
        tap("2 cards in row 5")
        dragInEditor("Edit Weigh-in in row 4, position 1", "Edit Open day in row 5, position 2")
        has("Edit Weigh-in in row 5, position 2", "Edit Open day in row 4, position 1")
        tap("Save layout")
        assertEquals(listOf("@recovery", "@weigh"), persistedState().todayLayout?.rows?.get(4))
        has("Weigh in")
    }

    @Test fun dragCardsAndReplaceOneFromTheGallery() = with(app.screen) {
        tap("Edit cards")
        tap("My templates")
        tap("Preview Nutrition")
        tap("Use layout")
        dragInEditor("Edit Protein in row 2, position 1", "Edit Body weight in row 2, position 2")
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
        tap("Edit cards")
        tap("My templates")
        tap("Preview Blank")
        tap("Use layout")
        tap("Save layout")
        app.restart()
        has("Add your first card", "Settings", "Week planner")
        gone("Start workout", "Good morning.", "Weigh in")
        tab("Train")
        tap("Start Workout A")
        back()
        tab("Today")
        has("Resume workout")
        tap("Resume workout")
        has("Log 80kg × 5 reps")
    }

    @Test fun presetsSwapAndUndoAreDraftOnly() = with(app.screen) {
        hold("Start workout")
        has("Save layout")
        tap("My templates")
        tap("Preview Balanced")
        tap("Use layout")
        tap("Edit Workout in row 2, position 1")
        tap("Move card")
        tap("Swap")
        tap("Swap with Food diary")
        has("Edit Food diary in row 2, position 1")
        tap("Undo layout change")
        has("Edit Workout in row 2, position 1")
        tap("Edit Greeting in row 1, position 1")
        tap("Remove row 1")
        tap("Cancel editing")
        tap("Discard changes")
        has("Good morning.", "Start workout")
        assertNull(persistedState().todayLayout)
        tap("Edit cards")
        tap("My templates")
        tap("Preview Nutrition")
        tap("Use layout")
        tap("Save layout")
        app.restart()
        has("FOOD TODAY", "Protein", "Body weight", "Workout bonus")
        gone("Start workout", "Good morning.", "At a glance")
    }
}
