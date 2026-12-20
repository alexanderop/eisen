package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SessionTimersScreenTest {
    @get:Rule val app = EisenApp("short-timers")

    @Test fun plannedIntervalsKeepExactSeconds() = with(app.screen) {
        tap("Quick actions")
        tap("Log activity")
        tap("Boxing")
        tap("Timer for Boxing")
        tap("Short Tabata")
        tap("Adjust intervals")
        tap("Edit work")
        find("Seconds").performTextReplacement("45")
        tap("Set duration")
        tap("Edit work")
        has("45 seconds")
        find("Seconds").performTextReplacement("90")
        tap("Set duration")
        tap("Edit rest")
        find("Seconds").performTextReplacement("37")
        tap("Set duration")
        tap("Save changes")
        has("Tabata · 3 × 1:30 / 37s")
        tap("Save session")
        app.restart()
        val block = persistedState().activitySessions.single().routine.blocks.single()
        assertEquals(90, block.tabata?.work)
        assertEquals(37, block.tabata?.rest)
        assertEquals(354, block.seconds)
    }

    @Test fun addDuringBoxingAndKeepTheRestClockThroughRestart() = with(app.screen) {
        tap("Quick actions")
        tap("Plan a session")
        tap("Cardio + boxing · 60 min")
        has("60 min", "Tabata · 3 × 10:00")
        tap("Timer for Boxing")
        has("Boxing Tabata", "Quick Tabata", "Boxing calls on")
        tap("Save changes")
        tap("Start session")
        later(2)
        tap("Next activity")
        has("Get ready", "Round 1 of 3 · Interval 1 of 20")
        later(12)
        has("Work")
        tap("Add activity")
        has("Still running · Boxing")
        later(19)
        tap("Queue next")
        has("Rest", "Up next · Jump rope · 4 min")
        tap("Pause")
        app.restart()
        has("Paused", "Up next · Jump rope · 4 min")
        tap("Resume")
        later(10)
        has("Work", "Round 1 of 3 · Interval 2 of 20")
        tap("Next activity")
        has("Jump rope", "Get ready")
        later(12)
        tap("Review session")
        tap("Save session")
        assertEquals(json("[]"), saved("timerSessions"))
        assertEquals(json("3"), saved("activitySessions.0.routine.blocks.1.tabata.rounds"))
        assertEquals(json("\"Jump rope\""), saved("activitySessions.0.routine.blocks.2.sport"))
    }

    @Test fun savedTimerAndSpontaneousRopeAfterTheLastBell() = with(app.screen) {
        tap("Quick actions")
        tap("Plan a session")
        tap("Boxing")
        tap("Timer for Boxing")
        tap("Quick Tabata")
        tap("Save changes")
        has("35 s")
        tap("Voice on")
        tap("Start session")
        later(36)
        has("Plan complete", "Keep going", "Jump rope")
        tap("Start")
        has("Jump rope", "Get ready", "Voice off")
        later(11)
        tap("Review session")
        tap("Save session")
        assertEquals(json("35"), saved("activitySessions.0.routine.blocks.0.seconds"))
        assertEquals(json("2"), saved("activitySessions.0.routine.blocks.0.metrics.intervals"))
    }
}
