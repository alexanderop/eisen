package io.github.alexanderop.eisen.screens

import io.github.alexanderop.eisen.app.elm.Monitor
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Msg.HeartRate
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.feature.timer.Spare
import io.github.alexanderop.eisen.feature.timer.TimerMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Norwegian 4×4 from its card to the next one's advice. A test sends the readings a strap would send. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class FourByFourScreenTest {
    @get:Rule val app = EisenApp("short-timers", touch = true)
    private val strap = Monitor("AA:BB:CC:DD:EE:FF", "My strap")

    private fun Screen.send(msg: Msg) {
        runOnUiThread { Eisen.dispatch(msg) }
        waitForIdle()
    }

    private fun Screen.pulse(bpm: Int) = send(HeartRate.Reading(bpm))

    private fun Screen.setup() {
        tab("Train")
        tap("Timer")
        tap("Norwegian 4×4")
    }

    @Test fun aWholeSessionSteersTheEffortAndRemembersHowItWent() = with(app.screen) {
        send(HeartRate.Select(strap))
        send(HeartRate.Maximum(185))
        setup()
        has("40 min", "Hard 157–176 · easy near 130")
        tap("Start")
        has("GET READY", "Then round 1 of 4")
        later(40)
        pulse(110)
        has("WARM UP", "Easy, you can still talk", "110 bpm")
        tap("Start rounds")
        later(40)
        pulse(140)
        has("WORK", "Round 1 of 4", "Build up to 157")
        later(40)
        pulse(165)
        later(1)
        pulse(165)
        has("Hold this effort", "0:02", "of 12:00")
        later(30)
        pulse(182)
        has("Ease back")
        send(HeartRate.Status("Signal lost"))
        has("No signal", "Only a few words at a time")
        later(135)
        pulse(168)
        has("EASY", "Then round 2 of 4", "Let it fall")
        gone("Start rounds")
        later(1260)
        pulse(150)
        has("COOL DOWN")
        tap("Finish")
        later(2)
        has("in your zone", "11:58 short of 12:00", "Could you do one more round?")
        tap("No way")
        has("Next time start round 1 a little slower.")
        tap("Done")
        assertEquals(Spare.NONE, persistedState().timerSessions.first { it.config.mode == TimerMode.NORWEGIAN }.spare)
        tap("Norwegian 4×4")
        has("Last time you had nothing left. Start round 1 a little slower.")
    }

    @Test fun aShortDayWithoutAStrapGoesByFeel() = with(app.screen) {
        setup()
        has("Connect a strap or watch, or go by feel")
        tap("Short · 1 round")
        has("19 min")
        tap("Off")
        has("9 min")
        app.restart()
        setup()
        has("9 min")
        tap("Start")
        later(15)
        has("WORK", "Round 1 of 1", "Only a few words at a time")
        gone("In the zone")
        tap("Pause")
        has("PAUSED")
        tap("Resume")
        tap("End")
        tap("Save and end")
        has("Stopped early", "Could you do one more round?")
    }

    @Test fun theMaximumIsSetHereAndAHigherPulseIsOffered() = with(app.screen) {
        send(HeartRate.Select(strap))
        setup()
        has("Set your maximum pulse to get your two ranges")
        tap("Pulse")
        tap("Suggest zones from 187 bpm")
        has("Hard 159–178 · easy near 131")
        tap("Done")
        has("Hard 159–178 · easy near 131")
        tap("Off")
        tap("Start")
        later(100)
        pulse(191)
        tap("End")
        tap("Save and end")
        later(2)
        tap("Your pulse reached 191. Use it as your maximum")
        gone("Your pulse reached 191. Use it as your maximum")
        assertEquals(191, Eisen.model.heart.maximum)
    }
}
