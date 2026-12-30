package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import io.github.alexanderop.eisen.app.elm.Monitor
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Msg.HeartRate
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.feature.timer.HeartGoal
import io.github.alexanderop.eisen.feature.timer.TimerConfig
import io.github.alexanderop.eisen.feature.timer.TimerMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A pulse goal from the setup of a timer to its result. A test sends the readings a strap would send. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HeartGoalScreenTest {
    @get:Rule val app = EisenApp("short-timers", touch = true)
    private val strap = Monitor("AA:BB:CC:DD:EE:FF", "My strap")

    private fun Screen.send(msg: Msg) {
        runOnUiThread { Eisen.dispatch(msg) }
        waitForIdle()
    }

    private fun Screen.wheel(label: String, row: Int) {
        onNode(hasContentDescription(label)).performSemanticsAction(SemanticsActions.SetProgress) { it(row.toFloat()) }
        waitForIdle()
    }

    /** A 4 × 4 as the lifter set it before, opened from Timer. */
    private fun Screen.intervals(goal: HeartGoal? = null) {
        send(HeartRate.Select(strap))
        send(Msg.Timer.Open(TimerMode.TABATA))
        send(Msg.Timer.Edit(TimerConfig(TimerMode.TABATA, 240, 180, 4, heart = goal)))
    }

    private fun goal() = persistedState().timerConfigs[TimerMode.TABATA]?.heart

    @Test fun rangeAndRestGoalAreSetSavedAndRemoved() = with(app.screen) {
        intervals()
        has("No goal · shows your pulse")
        tap("Heart rate")
        has("At least", "Not over", "Work · 160–180", "Rest · Off")
        tap("Rest · Off")
        wheel("Not under", 9)
        has("Rest · 100")
        tap("Close")
        assertNull("leaving the sheet changes nothing", goal())
        tap("Heart rate")
        tap("Rest · Off")
        wheel("Not under", 9)
        tap("Set goal")
        has("160–180 · rest not under 100")
        app.restart()
        assertEquals(HeartGoal(160, 180, 100), goal())
        tab("Train")
        tap("Timer")
        tap("Tabata")
        tap("Heart rate")
        tap("Set goal")
        assertEquals("set untouched", HeartGoal(160, 180, 100), goal())
        tap("Heart rate")
        tap("Remove goal")
        has("No goal · shows your pulse")
        assertNull(goal())
    }

    @Test fun aZoneOfMyOwnIsTheGoal() = with(app.screen) {
        intervals()
        tap("Heart rate")
        tap("Set up my zones")
        tap("Suggest zones from 187 bpm")
        tap("Increase Zone 4 from")
        tap("Done")
        tap("Zone 4 · 151–168")
        has("Work · 151–168")
        tap("Set goal")
        has("Goal Zone 4 · 151–168 bpm")
        assertEquals(HeartGoal(151, 168), goal())
    }

    @Test fun findsAMonitorFirst() = with(app.screen) {
        send(Msg.Timer.Open(TimerMode.TABATA))
        has("Connect a strap or watch")
        tap("Heart rate")
        has("Find monitor")
        send(HeartRate.Select(strap))
        has("At least", "Set goal")
        gone("Rest · Off")
    }

    @Test fun theCardFollowsThePulseThroughARound() = with(app.screen) {
        intervals(HeartGoal(160, 180, 100))
        tap("Start")
        send(HeartRate.Reading(110))
        has("Goal 160–180", "Each work round")
        later(70)
        send(HeartRate.Reading(148))
        has("148 bpm", "12 to go")
        later(5)
        send(HeartRate.Reading(165))
        has("At goal", "0:01 this round")
        send(HeartRate.Status("Signal lost"))
        has("No signal", "Signal lost")
        gone("At goal", "165 bpm")
        later(5)
        send(HeartRate.Reading(184))
        has("Ease off", "4 over 180")
        later(180)
        send(HeartRate.Reading(118))
        has("REST", "Above 100", "18 to spare")
        later(10)
        send(HeartRate.Reading(96))
        has("Keep moving", "4 under 100")
        assertSaid("heart-goal", "heart-high", "heart-low")
        // The goal changes in the run, which goes on.
        tap("Keep moving")
        tap("Rest · 100")
        wheel("Not under", 0)
        tap("Set goal")
        has("Recover", "Down 88 bpm")
        tap("End")
        tap("Save and end")
        has("At 160–180 bpm", "1s")
    }

    @Test fun withoutAGoalThePulseAndItsZoneShow() = with(app.screen) {
        intervals()
        send(HeartRate.Maximum(180))
        tap("Start")
        later(20)
        send(HeartRate.Reading(150))
        has("150 bpm", "Zone 4")
        gone("Goal 160–180")
    }
}
