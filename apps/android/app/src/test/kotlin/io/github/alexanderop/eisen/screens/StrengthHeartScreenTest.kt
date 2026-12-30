package io.github.alexanderop.eisen.screens

import io.github.alexanderop.eisen.app.elm.Monitor
import io.github.alexanderop.eisen.app.elm.Msg.HeartRate
import io.github.alexanderop.eisen.app.runtime.Eisen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StrengthHeartScreenTest {
    @get:Rule val app = EisenApp()

    @Test fun liveHeartIsCompactAndDetailsRemainAvailableAfterSignalLoss() = with(app.screen) {
        tap("Start workout")
        gone("Heart rate · Receiving readings")
        Eisen.dispatch(HeartRate.Select(Monitor("AA:BB:CC:DD:EE:FF", "My strap")))
        Eisen.dispatch(HeartRate.Status("Connecting…"))
        has("Heart rate · Connecting")
        tap("Heart rate · Connecting")
        has("Heart rate", "No readings recorded in this workout yet.")
        tap("Close")
        Eisen.dispatch(HeartRate.Reading(96))
        has("Heart rate · Receiving readings")
        gone("96 bpm", "♥ 96 bpm")
        val id = Eisen.model.state.active?.id
        tap("Heart rate · Receiving readings")
        has("96 bpm", "Last recorded minute", "Workout · 96 avg · 96 peak bpm")
        later(1)
        Eisen.dispatch(HeartRate.Reading(104))
        has("104 bpm", "Workout · 100 avg · 104 peak bpm")
        Eisen.dispatch(HeartRate.Status("Signal lost"))
        has("No live readings", "Signal lost", "Reconnect", "Workout · 100 avg · 104 peak bpm")
        gone("104 bpm")
        tap("Reconnect")
        Eisen.dispatch(HeartRate.Reading(110))
        has("110 bpm")
        tap("Close")
        has("Heart rate · Receiving readings", "Log 80kg × 5 reps")
        gone("110 bpm")
        assertEquals(id, Eisen.model.state.active?.id)
        tap("Log 80kg × 5 reps")
        has("End rest", "Heart rate · Receiving readings", "110 bpm")
        tap("Heart rate · Receiving readings")
        has("110 bpm")
        back()
        has("End rest", "110 bpm")
        tap("End rest")
        gone("110 bpm")
    }

    @Test fun staleReadingStopsLookingLiveWithoutRevealingBpmInToolbar() = with(app.screen) {
        Eisen.dispatch(HeartRate.Select(Monitor("AA:BB:CC:DD:EE:FF", "My strap")))
        tap("Start workout")
        Eisen.dispatch(HeartRate.Reading(99))
        has("Heart rate · Receiving readings")
        later(11)
        has("Heart rate · No live readings")
        tap("Heart rate · No live readings")
        has("No live readings", "Workout · 99 avg · 99 peak bpm")
        gone("99 bpm")
        tap("Close")
        has("Log 80kg × 5 reps")
        tap("All exercises")
        tap("Workout overview")
        has("Heart rate · No live readings")
        tap("Heart rate · No live readings")
        has("Workout · 99 avg · 99 peak bpm")
        tap("Close")
        has("Finish")
    }
}
