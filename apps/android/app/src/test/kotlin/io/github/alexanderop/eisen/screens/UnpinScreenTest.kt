package io.github.alexanderop.eisen.screens

import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.state.TodayLayout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UnpinScreenTest {
    @get:Rule val app = EisenApp("lifter")

    private val grid = TodayLayout(listOf(listOf("sessions", "time", "sessions"), listOf("@workout"), listOf("sessions")))

    private fun Screen.useGrid(layout: TodayLayout = grid) {
        runOnUiThread { Eisen.dispatch(Msg.Home.SetLayout(layout)) }
        waitForIdle()
    }

    @Test fun undoInTheDetailPutsTheCopyBackInItsRow() = with(app.screen) {
        useGrid()
        tap("Training time")
        tap("Remove from Today")
        has("Training time removed from Today")
        assertEquals(listOf("sessions", "sessions"), persistedState().todayLayout?.rows?.first())
        tap("Undo")
        gone("Undo")
        app.restart()
        assertEquals(grid, persistedState().todayLayout)
        has("Training time")
    }

    @Test fun undoInProgressRestoresEveryCopy() = with(app.screen) {
        useGrid()
        tab("Progress")
        tap("Unpin all 3 copies of Weekly goal from Today")
        has("3 copies of Weekly goal removed from Today", "Pin Weekly goal to Today")
        tap("Undo")
        has("Unpin all 3 copies of Weekly goal from Today")
        assertEquals(grid, persistedState().todayLayout)
    }

    @Test fun anotherEditOrWaitingEndsTheOffer() = with(app.screen) {
        useGrid()
        tab("Progress")
        tap("Unpin Training time from Today")
        has("Undo")
        val edited = TodayLayout(listOf(listOf("time"), listOf("sessions")))
        useGrid(edited)
        gone("Undo")
        assertEquals(edited, persistedState().todayLayout)
        tap("Unpin Training time from Today")
        has("Undo")
        later(9)
        gone("Undo")
        app.restart()
        assertEquals(listOf(listOf("sessions")), persistedState().todayLayout?.rows)
    }
}
