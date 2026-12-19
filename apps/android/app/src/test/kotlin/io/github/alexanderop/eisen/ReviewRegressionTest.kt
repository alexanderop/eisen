package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.core.TimerEpoch
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.feature.food.*
import io.github.alexanderop.eisen.feature.timer.*
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class ReviewRegressionTest {
    private val now = Instant.parse("2026-11-23T12:00:00Z").toEpochMilli()
    private val state = freshState()
    private val run = TimerRun("test", "Quick", TimerConfig(TimerMode.TABATA, 10, 5, 2), DEFAULT_TIMER_CALLS, now)
    private fun boot(saved: AppState = state, timer: TimerRun? = null, at: Long = now, sync: Boolean = false) =
        init(Flags(saved, null, sync, Notifications(true, true), now = at, savedTimer = timer)).let { Step(it.first, it.second) }

    @Test fun invalidRoutinesCannotReplaceAnActiveWorkout() {
        val routine = state.routines.first()
        val active = started()
        for (sets in listOf(-1, 0, Int.MAX_VALUE)) {
            val invalid = state.copy(routines = listOf(routine.copy(slots = listOf(routine.slots.first().copy(sets = sets)))))
            val result = active.send(Msg.Data.Import(encodeState(invalid)))
            assertSame(active.state, result.state)
            assertTrue(result.cmds.isEmpty())
        }
    }

    @Test fun savedTimerCannotAlsoBeRunningAfterRestart() {
        val done = boot(timer = run).send(Msg.Timer.SaveAndEnd, now + 15000)
        val restored = boot(done.state, run, now + 16000)
        assertNull(restored.model.timerRun)
        assertEquals(1, restored.state.timerSessions.size)
    }

    @Test fun backwardCorrectionDuringPauseKeepsElapsedTime() {
        val paused = boot(timer = run).send(Msg.Timer.Pause, now + 20000)
        val resumed = paused.send(Msg.Timer.Resume, now - 10000)
        assertEquals(20000L, activeTime(requireNotNull(resumed.model.timerRun), resumed.model.now))
    }

    @Test fun clockCorrectionsPreserveThePhaseAndTheSavedDuration() {
        val anchored = run.copy(epoch = TimerEpoch(7, now))
        for (shift in listOf(-3600000L, 3600000L)) {
            for (elapsed in listOf(12000L, 21000L, 28000L)) {
                val wall = now + shift + elapsed
                val epoch = TimerEpoch(7, now + shift)
                val (changed, commands) = update(Msg.Timer.Tick, boot(timer = anchored).model, Env(wall, epoch = epoch) { "unused" })
                val adjusted = requireNotNull(changed.timerRun)
                assertEquals(elapsed, activeTime(adjusted, wall))
                assertEquals(timerView(run.config, elapsed), timerView(adjusted.config, activeTime(adjusted, wall)))
                assertEquals(timerSession(run, now + elapsed, false)?.seconds, timerSession(adjusted, wall, false)?.seconds)
                assertTrue(commands.none { it is Cmd.ScheduleTimer })
                assertEquals(adjusted, adjusted.aligned(epoch))
            }
        }
        assertEquals(run.startedAt, anchored.aligned(TimerEpoch(8, now + 30000)).startedAt)
    }

    @Test fun automaticEntriesWaitForStartupPermissions() {
        val milk = MealItem("milk", "Milk", 300.0, FoodUnit.ML, kcal = 140, protein = 13.0)
        val daily = Daily("s", "Shake", listOf(milk), minute = 450, from = "2026-11-22")
        val cold = boot(state.copy(dailies = listOf(daily)), sync = true)
        val checked = cold.send(Msg.Health.PermissionChecked(PermissionCheck.STARTUP, true, true, true), now)
        assertEquals(2, cold.state.foodLog.size)
        val upsert = Cmd.Health(HealthJob.Upsert(emptyList(), food = cold.state.foodLog))
        assertTrue(upsert in checked.cmds)
        val retry = boot(checked.state, sync = true).send(Msg.App.Foreground(true), now)
            .send(Msg.Health.PermissionChecked(PermissionCheck.STARTUP, true, true, false), now)
        assertTrue(upsert in retry.cmds)
        val written = retry.send(Msg.Health.NutritionWritten(cold.state.foodLog), now)
        assertTrue(written.state.pendingNutrition.isEmpty())
        assertFalse(upsert in boot(written.state, sync = true).send(Msg.Health.PermissionChecked(PermissionCheck.STARTUP, true, true, true), now).cmds)
    }

    @Test fun openDiaryFollowsMidnightUnlessBackdated() {
        val midnight = Instant.parse("2026-11-24T00:00:00Z").toEpochMilli()
        val open = stepOf().send(Msg.Food.Open, midnight - 1000)
        fun breakfast(step: Step) = step.send(Msg.Food.OpenQuick, midnight + 1000)
            .send(Msg.Food.SaveQuick(300, null, "Breakfast"), midnight + 2000).state.foodLog.single().day
        val plate = open.send(Msg.Food.OpenAdd, midnight - 900).send(Msg.Food.OpenQuick, midnight - 800)
            .send(Msg.Food.SaveQuick(230, 15, "Toast"), midnight - 700)
        assertEquals("2026-11-24", plate.send(Msg.Food.LogPlate, midnight + 1000).state.foodLog.single().day)
        assertEquals("2026-11-24", breakfast(open))
        assertEquals("2026-11-22", breakfast(open.send(Msg.Food.OpenDay("2026-11-22"), midnight - 500)))
    }

    @Test fun replacingLocalHistoryNeverDeletesHealthRecordsEvenWithPartialGrants() {
        for (food in listOf(false, true)) {
            val current = started().send(Msg.Food.Open, now).send(Msg.Food.OpenQuick, now)
                .send(Msg.Food.SaveQuick(300, null, "Lunch"), now)
            val synced = Step(current.model.copy(health = HealthModel(enabled = true, food = food, weight = !food)))
            val preview = synced.send(Msg.Data.Restore("file"), now, "id")
                .send(Msg.Data.BackupRead(Loaded.Ok(freshState()), "id"), now)
            assertSame(current.state, preview.state)
            val restored = preview.send(Msg.Data.ConfirmRestore("id"), now)
            assertFalse(restored.model.health.enabled)
            assertTrue(restored.cmds.none { it is Cmd.Health })
            assertTrue(restored.state.foodLog.isEmpty())
            assertNull(restored.state.active)
        }
    }

    @Test fun erasingLocalDataStopsSyncWithoutRemoteDeletes() {
        val synced = boot(state.copy(history = listOf(started().workout)), sync = true)
        val reset = synced.send(Msg.Data.Reset)
        assertFalse(reset.model.health.enabled)
        assertTrue(Cmd.SaveHealthEnabled(false) in reset.cmds)
        assertFalse(reset.cmds.any { it is Cmd.Health })
    }
}
