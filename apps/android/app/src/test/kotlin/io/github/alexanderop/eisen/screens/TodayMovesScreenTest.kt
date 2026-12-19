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
        tap("Edit Today")
        tap("Blank")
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
        tap("Add beside row 1")
        tap("Add Carbs")
        tap("Insert between cards in row 1")
        tap("Add Fat")
        tap("Insert row before row 2")
        tap("Add Workout bonus")
        tap("Appearance and reset")
        tap("Save preset")
        tap("Preset name")
        type("My stats")
        tap("Add preset")
        tap("Blank")
        tap("Save layout")
        app.restart()
        tap("Edit Today")
        tap("My stats")
        tap("Save layout")
        app.restart()
        assertEquals(listOf(listOf("steps", "fat", "carbs"), listOf("@bonus"), listOf("protein")),
            persistedState().todayLayout?.rows)
    }

    @Test fun resizeDragWholeRowAndRemoveWithUndo() = with(app.screen) {
        setupCards()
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
}
