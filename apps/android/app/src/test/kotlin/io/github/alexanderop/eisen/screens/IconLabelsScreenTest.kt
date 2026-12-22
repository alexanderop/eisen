package io.github.alexanderop.eisen.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** DESIGN.md#icons-and-labels on a narrow phone: a bare icon gives its space to the content and can say its name. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xhdpi")
class IconLabelsScreenTest {
    @get:Rule val app = EisenApp("lifter", touch = true)

    private fun Screen.lines(text: String): List<String> = onAllNodesWithText(text, useUnmergedTree = true).let { nodes ->
        nodes.fetchSemanticsNodes().indices.flatMap { index ->
            val results = mutableListOf<TextLayoutResult>()
            nodes[index].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            val result = results.single()
            assertFalse("$text is cut off", (0 until result.lineCount).any(result::isLineEllipsized))
            (0 until result.lineCount).map { text.substring(result.getLineStart(it), result.getLineEnd(it)).trim() }
        }
    }

    @Test fun aLongPressNamesTheIconWithoutUsingIt() = with(app.screen) {
        tap("Start workout")
        hold("Hide workout")
        assertTrue("No tooltip", onAllNodesWithText("Hide workout").fetchSemanticsNodes().isNotEmpty())
        has("Log 145kg × 5 reps")
        mainClock.advanceTimeBy(3_000)
        waitForIdle()
        assertTrue("The tooltip stays", onAllNodesWithText("Hide workout").fetchSemanticsNodes().isEmpty())
        tap("Hide workout")
        has("Resume workout")
    }

    @Test fun theWorkoutKeepsItsNameInTheHeader() = with(app.screen) {
        tap("Start workout")
        assertEquals(listOf("Workout A"), lines("Workout A"))
    }

    @Test fun aRecordLeavesTheNameOfTheLiftWhole() = with(app.screen) {
        tab("Progress")
        tap("History")
        tap("Workout B")
        find("Overhead Press")
        has("Record")
        val words = lines("Overhead Press").flatMap { it.split(' ') }.toSet()
        assertEquals(setOf("Overhead", "Press"), words)
    }

    @Test fun theBarShowsIconsAndWholeLabelsInOneRow() = with(app.screen) {
        val tabs = listOf("Today", "Train", "Food", "Progress")
        for (name in tabs) assertEquals(listOf(name), lines(name).distinct())
        val tops = onAllNodes(SemanticsMatcher("is a tab of the bar") { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text in tabs }
        }.and(hasClickAction())).fetchSemanticsNodes().map { it.boundsInRoot.top }
        assertEquals(4, tops.size)
        assertEquals("One row", 1, tops.distinct().size)
    }
}
