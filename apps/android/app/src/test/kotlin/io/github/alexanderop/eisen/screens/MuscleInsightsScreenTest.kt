package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MuscleInsightsScreenTest {
    @get:Rule val app = EisenApp("lifter")

    @Test fun muscleMapStartsAtThirtyDaysAndFiltersTheSameMuscleAcrossRanges() = with(app.screen) {
        tab("Progress")
        has("198 sets · 30 days")
        tap("Sets by muscle group")
        find("30 days").assertIsSelected()
        has("198 sets")
        onNode(hasText("Quads") and isSelectable()).performScrollTo().performClick()
        waitForIdle()
        has("Quads · 70 sets")
        tap("7 days")
        has("Quads · 7.5 sets")
        tap("1 year")
        has("Quads · 75 sets")
        tap("Close")
        has("216 sets · 1 year")
        app.restart()
        tab("Progress")
        has("198 sets · 30 days")
    }

    @Test @Config(fontScale = 2f)
    fun lastTrainedFiltersRemainReachableAtLargeText() = with(app.screen) {
        tab("Progress")
        tap("Last trained")
        has("Trained in the last 30 days")
        tap("7 days")
        has("Trained in the last 7 days", "7+ days ago")
        tap("1 year")
        has("Trained in the last year", "365+ days ago")
        tap("30 days")
        has("Trained in the last 30 days")
    }

    @Test fun weeklyTargetAndEffortWorkThroughAPinnedMap() = with(app.screen) {
        tab("Progress")
        tap("Pin Sets by muscle group to Today")
        tab("Today")
        tap("Sets by muscle group")
        has("Front", "Back", "By muscle", "Hamstrings", "Side delts")
        tap("Effort")
        has("0 hard sets", "6 hard sets")
        onNode(hasText("Quads") and isSelectable()).performScrollTo().performClick()
        waitForIdle()
        tap("Set weekly target")
        tap("Save target")
        assertTrue(persistedState().muscleTargets.containsKey("QUADS"))
        tap("Close")
        app.restart()
        tap("Sets by muscle group")
        has("Usual or target")
        onNode(hasText("Quads") and isSelectable()).performScrollTo().performClick()
        waitForIdle()
        tap("Remove target")
        assertTrue(persistedState().muscleTargets.isEmpty())
    }

    @Test fun comparisonIsOptionalAndRemembersTheChosenReference() = with(app.screen) {
        tab("Progress")
        tap("Pin Strength profile to Today")
        tab("Today")
        tap("Strength profile")
        has("Strength by movement", "Horizontal press")
        tap("Competition")
        tap("Men")
        tap("25–34")
        tap("75–<85")
        tap("Compare lifts")
        has("Men · 25–34 · 75–<85 kg")
        has(Regex("Percentile .*"))
        tap("Close")
        app.restart()
        tap("Strength profile")
        has("Change group")
        tap("Turn off comparisons")
        assertNull(persistedState().strengthReference)
        tap("My progress")
        has("Strength by movement")
    }

    @Test @Config(fontScale = 2f)
    fun profileAtLargeTextKeepsAllGroupControlsReachable() = with(app.screen) {
        tab("Progress")
        tap("Strength profile")
        tap("Competition")
        has("Women", "55+", "105+", "Compare lifts")
        tap("Close")
    }
}
