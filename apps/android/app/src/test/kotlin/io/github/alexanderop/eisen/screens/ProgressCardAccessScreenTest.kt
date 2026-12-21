package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.unit.dp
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
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class ProgressCardAccessScreenTest {
    @get:Rule val app = EisenApp("lifter")

    private fun checkHistory() = with(app.screen) {
        val row = listOf("lift:bench:LOAD", "weekly-sets", "time")
        runOnUiThread { Eisen.dispatch(Msg.Home.SetLayout(TodayLayout(listOf(row)))) }
        waitForIdle()
        has(Regex("Chart from .* to Nov 18, low .* kg, high .* kg"))
        find("Bench Press").assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        tap("Bench Press")
        has("Bench Press history", "Nov 18 · Session 6 of 6")
        tap("Nov 4")
        has("22 reps × 85 kg · 1,870 kg total volume")
        tap("Close")
        has("Bench Press", "Weekly sets", "Training time")
    }

    @Test @Config(qualifiers = "w320dp-h740dp-xhdpi") fun narrow() = checkHistory()
    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi") fun threeAcross() = checkHistory()
    @Test @Config(qualifiers = "w320dp-h740dp-xhdpi", fontScale = 1.3f) fun narrowLarge() = checkHistory()
    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi", fontScale = 1.3f) fun large() = checkHistory()
    @Test @Config(qualifiers = "w320dp-h740dp-xhdpi", fontScale = 2f) fun narrowLargest() = checkHistory()
    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi", fontScale = 2f) fun largest() = checkHistory()
}
