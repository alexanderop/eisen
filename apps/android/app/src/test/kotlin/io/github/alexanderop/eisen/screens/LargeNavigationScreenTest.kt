package io.github.alexanderop.eisen.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w320dp-h740dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LargeNavigationScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun selectedTabsAndDatesFitAtDoubleSize() = with(app.screen) {
        RuntimeEnvironment.setFontScale(2f)
        activityRule.scenario.recreate()
        waitForIdle()
        assertEquals(2f, activity.resources.configuration.fontScale)
        tab("Progress")
        fun layout(label: String): TextLayoutResult {
            val results = mutableListOf<TextLayoutResult>()
            onAllNodesWithText(label, useUnmergedTree = true).onLast().assertIsDisplayed()
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            return results.single()
        }
        for (label in listOf("Today", "Train", "Food", "Progress")) {
            val text = layout(label)
            assertEquals(label, 1, text.lineCount)
            assertFalse(text.isLineEllipsized(0))
        }
        val date = layout("25")
        assertTrue(date.getLineBottom(0) <= date.size.height)
    }
}
