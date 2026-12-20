package io.github.alexanderop.eisen.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h900dp-xhdpi")
class TodayMovesScreenTest {
    @get:Rule val app = EisenApp("food")

    private fun Screen.setupCards() {
        tap("Edit cards")
        tap("My templates")
        tap("Preview Blank")
        tap("Use layout")
        tap("Add card")
        tap("Add Steps")
        tap("Add card")
        tap("Add Protein")
    }

    private fun Screen.drag(
        source: String, destination: String, point: (Rect) -> Offset = { it.center }, preview: String? = null,
    ) {
        val start = find(source).fetchSemanticsNode().boundsInRoot.center
        val sheet = onAllNodes(isRoot()).onLast()
        mainClock.autoAdvance = false
        try {
            sheet.performTouchInput { down(start) }
            mainClock.advanceTimeBy(800)
            val bounds = onNode(hasContentDescription(destination) or hasText(destination)).fetchSemanticsNode().boundsInRoot
            sheet.performTouchInput { moveTo(point(bounds)) }
            mainClock.advanceTimeBy(250)
            if (preview != null) onNode(hasContentDescription(preview)).assertExists()
            sheet.performTouchInput { up() }
        } finally {
            mainClock.autoAdvance = true
        }
        waitForIdle()
    }

    @Test fun sideAndBottomEdgesMergeAndSplitBeforeRelease() = with(app.screen) {
        setupCards()
        val protein = "Edit Protein in row 2, position 1"
        val steps = "Edit Steps in row 1, position 1"
        val beside = "Edit Protein in row 1, position 2"
        drag(protein, steps, { Offset(it.right - 12f, it.center.y) }, beside)
        has(beside)
        drag(beside, steps, { Offset(it.center.x, it.bottom - 8f) }, protein)
        has(protein)
        tap("Undo layout change")
        has(beside)
        tap("Redo layout change")
        has(protein)
        assertNull(persistedState().todayLayout)
        tap("Save layout")
        assertEquals(listOf(listOf("steps"), listOf("protein")), persistedState().todayLayout?.rows)
    }

    @Test fun twoRowsBecomeThreeThenThreeCardsFitAcross() = with(app.screen) {
        setupCards()
        tap("Row tools")
        tap("Add beside row 1")
        tap("Add Carbs")
        tap("Add beside row 2")
        tap("Add Fat")
        drag("Edit Protein in row 2, position 1", "Insert row before row 2",
            preview = "Edit Fat in row 3, position 1")
        has("Edit Fat in row 3, position 1")
        drag("Edit Protein in row 2, position 1", "Insert between cards in row 1",
            preview = "Edit Protein in row 1, position 2")
        tap("Save layout")
        assertEquals(listOf(listOf("steps", "protein", "carbs"), listOf("fat")), persistedState().todayLayout?.rows)
    }

    @Test fun gapsAddAtTheChosenPositionAndPresetsSurviveRestart() = with(app.screen) {
        setupCards()
        tap("Row tools")
        tap("Add beside row 1")
        tap("Add Carbs")
        tap("Insert between cards in row 1")
        tap("Add Fat")
        tap("Insert row before row 2")
        tap("Add Workout bonus")
        tap("Appearance and reset")
        tap("Save as template")
        tap("Template name")
        type("My stats")
        tap("Save template")
        tap("My templates")
        tap("Preview Blank")
        tap("Use layout")
        tap("Save layout")
        app.restart()
        tap("Edit cards")
        tap("My templates")
        tap("Preview My stats")
        tap("Use layout")
        tap("Save layout")
        app.restart()
        assertEquals(listOf(listOf("steps", "fat", "carbs"), listOf("@bonus"), listOf("protein")),
            persistedState().todayLayout?.rows)
    }

    @Test fun resizeDragWholeRowAndRemoveWithUndo() = with(app.screen) {
        setupCards()
        tap("Row tools")
        drag("Resize row 1", "Resize row 1", { it.center - Offset(110f, 0f) })
        has("Edit Protein in row 1, position 2")
        tap("Add card")
        tap("Add Carbs")
        drag("Move row 1", "Edit Carbs in row 2, position 1", { Offset(it.center.x, it.bottom - 15f) })
        has("Edit Protein in row 2, position 2", "Edit Steps in row 2, position 1")
        drag("Edit Steps in row 2, position 1", "Remove card")
        has("Edit Protein in row 2, position 1")
        tap("Undo layout change")
        has("Edit Steps in row 2, position 1")
        tap("Save layout")
        assertEquals(listOf(listOf("carbs"), listOf("steps", "protein")), persistedState().todayLayout?.rows)
    }

    @Test fun tapResizeFillsFromBelowJustLikeDragging() = with(app.screen) {
        setupCards()
        tap("Edit Steps in row 1, position 1")
        tap("2 cards in row 1")
        has("Edit Protein in row 1, position 2")
        tap("Save layout")
        app.restart()
        assertEquals(listOf(listOf("steps", "protein")), persistedState().todayLayout?.rows)
    }

    @Test fun cancelProtectsTheDraftUntilDiscarded() = with(app.screen) {
        setupCards()
        val sheet = org.robolectric.shadows.ShadowDialog.getLatestDialog() as androidx.activity.ComponentDialog
        tap("Cancel editing")
        tap("Keep editing")
        has("Edit Protein in row 2, position 1")
        // The editor owns a dialog window with its own Back dispatcher.
        runOnUiThread {
            sheet.onBackPressedDispatcher.onBackPressed()
        }
        tap("Discard changes")
        assertNull(persistedState().todayLayout)
    }

    @Test fun tapGripOffersNamedDestinationsAndPreviewDoesNotOverwriteDraft() = with(app.screen) {
        setupCards()
        tap("Move Protein in row 2, position 1")
        tap("Beside")
        tap("Beside Steps")
        has("Edit Protein in row 1, position 2", "Protein moved to row 1")
        tap("My templates")
        tap("Preview Strength")
        tap("Back to layouts")
        tap("Back to layout")
        has("Edit Protein in row 1, position 2")
        tap("Move Protein in row 1, position 2")
        tap("Above Steps")
        has("Edit Protein in row 1, position 1", "Edit Steps in row 2, position 1")
        tap("Move Steps in row 2, position 1")
        tap("Above Protein")
        tap("Preview")
        tap("Keep editing")
        assertNull(persistedState().todayLayout)
        tap("Save layout")
        app.restart()
        assertEquals(listOf(listOf("steps"), listOf("protein")), persistedState().todayLayout?.rows)
    }

    @Test fun rowGripsOpenRowToolsWithoutTargetingTheFirstCard() = with(app.screen) {
        setupCards()
        tap("Row tools")
        tap("Resize row 1")
        gone("Remove from Today")
        tap("2 cards in row 1")
        tap("Move row 1")
        gone("Replace card")
        tap("1 card in row 1")
        has("Edit Protein in row 2, position 1")
    }
}
