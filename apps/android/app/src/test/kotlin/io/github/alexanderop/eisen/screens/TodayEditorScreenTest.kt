package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.assertIsSelected
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.state.TodayLayout
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TodayEditorScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun holdingTheSecondCopySelectsThatSlot() = with(app.screen) {
        runOnUiThread { Eisen.dispatch(Msg.Home.SetLayout(TodayLayout(listOf(listOf("steps", "steps"))))) }
        waitForIdle()
        hold("Steps", 1)
        find("Edit Steps in row 1, position 2").assertIsSelected()
        tap("Cancel editing")
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(fontScale = 2f, qualifiers = "w360dp-h800dp-xhdpi")
    fun largeTextLeavesThePlannerAndEditorReachable() = with(app.screen) {
        inView("Nov 25", "Week planner", "Edit cards", "Settings", "Start workout", "Add a card")
        tap("Edit cards")
        inView("Edit Workout in row 2, position 1", "Row tools", "My templates", "Preview", "Save layout")
    }
}
