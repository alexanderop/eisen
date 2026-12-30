package io.github.alexanderop.eisen.screens

import io.github.alexanderop.eisen.app.elm.Monitor
import io.github.alexanderop.eisen.app.elm.Msg.HeartRate
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.core.resting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HeartScreenTest {
    @get:Rule val app = EisenApp("short-timers")

    @Test fun monitorSettings() = with(app.screen) {
        tap("Settings")
        type("bluetooth")
        tap("Heart rate monitor")
        has("Find monitor")
        has("Suggest zones from 187 bpm")
        tap("Decrease Age")
        tap("Suggest zones from 188 bpm")
        has("Zone 4 from", "Turn off zones")
        tap("Increase Zone 4 from")
        assertEquals(listOf(113, 132, 152, 170), Eisen.model.heart.zones)
        tap("Use suggested zones")
        assertEquals(listOf(113, 132, 151, 170), Eisen.model.heart.zones)
        tap("Turn off zones")
        Eisen.dispatch(HeartRate.Select(Monitor("AA:BB:CC:DD:EE:FF", "My strap")))
        has("My strap · EE:FF")
        Eisen.dispatch(HeartRate.Reading(134))
        has("Connected · 134 bpm")
        Eisen.dispatch(HeartRate.Status("Signal lost", "Write 2902 status=5"))
        gone("Connected · 134 bpm")
        has("Last issue · Write 2902 status=5")
        tap("Reconnect")
        Eisen.dispatch(HeartRate.Reading(138))
        has("Connected · 138 bpm")
        tap("Copy diagnostics")
        back()
        gone("Connected · 138 bpm")
        assertEquals(null, Eisen.model.heart.bpm)
        tap("Heart rate monitor")
        has("Allow Nearby devices in Android settings.")
        assertTrue(Eisen.model.heart.events.any { it.contains("Write 2902 status=5") })
        tap("Forget monitor")
        gone("Copy diagnostics")
        has("Find monitor")
    }

    @Test fun ownZonesSurviveARestart() {
        app.screen.runOnUiThread {
            Eisen.dispatch(HeartRate.Maximum(180))
            Eisen.dispatch(HeartRate.Zones(listOf(110, 130, 150, 170)))
        }
        app.screen.waitForIdle()
        app.restart()
        assertEquals(listOf(110, 130, 150, 170), Eisen.model.heart.ownZones)
    }

    @Test fun intervalReadingsAndLostSignal() = with(app.screen) {
        Eisen.dispatch(HeartRate.Select(Monitor("AA:BB:CC:DD:EE:FF", "My strap")))
        tab("Train")
        tap("Timer")
        tap("Start Quick Tabata")
        later(11)
        Eisen.dispatch(HeartRate.Reading(168))
        has("168 bpm")
        Eisen.dispatch(HeartRate.Status("Signal lost"))
        has("No signal", "Signal lost")
        gone("168 bpm")
        later(10)
        Eisen.dispatch(HeartRate.Reading(148))
        later(16)
        tap("Heart rate · 158 avg · 168 peak bpm")
        has("Hide heart rate")
        app.restart()
        tab("Progress")
        tap("History")
        tap("Quick Tabata")
        tap("Heart rate · 158 avg · 168 peak bpm")
        has("Hide heart rate")
        val trace = persistedState().timerSessions.single().heart
        assertEquals(listOf(false, true), trace?.points?.map { it.resting })
    }
}
