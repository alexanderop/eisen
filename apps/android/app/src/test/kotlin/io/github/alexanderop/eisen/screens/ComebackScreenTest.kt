package io.github.alexanderop.eisen.screens

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ComebackScreenTest {
    @get:Rule val app = EisenApp("comeback")

    @Test fun returningLifterCanPreviewAdjustAndApply() = with(app.screen) {
        val before = persistedState()
        tap("Start workout")
        has("Welcome back", "14 days since your last logged strength session")
        tap("−15%")
        has("80kg → 67.5kg · Sets 5 → 3")
        tap("Apply comeback plan")
        has("Log 67.5kg × 5 reps")
        val after = persistedState()
        assertEquals(before.history, after.history)
        assertEquals(before.progress, after.progress)
        assertEquals(15, after.active?.comebackPercent)
        app.restart()
        has("Log 67.5kg × 5 reps")
        gone("Welcome back")
    }

    @Test fun decliningKeepsTheUsualPlan() = with(app.screen) {
        tap("Start workout")
        has("Welcome back")
        tap("Keep usual plan")
        has("Log 80kg × 5 reps")
        assertEquals(0, persistedState().active?.comebackPercent)
        app.restart()
        gone("Welcome back")
    }
}
