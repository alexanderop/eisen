package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.core.TimerEpoch
import io.github.alexanderop.eisen.feature.workout.ActivityBlock
import io.github.alexanderop.eisen.feature.workout.Slot
import org.junit.Assert.*
import org.junit.Test

class TrainingClockTest {
    private val start = 1_800_000_000_000L
    private fun epoch(jump: Long) = TimerEpoch(7, start - 60_000 + jump)
    private fun Step.at(msg: Msg, seconds: Int = 0, jump: Long = 0): Step {
        val env = Env(start + seconds * 1000L + jump, epoch = epoch(jump)) { "visit" }
        val (model, cmds) = update(msg, model, env)
        return Step(model, cmds)
    }

    private fun running() = stepOf().at(Msg.Activities.Open)
        .at(Msg.Activities.Put(0, ActivityBlock("Running", 30)))
        .at(Msg.Live.Start()).at(Msg.Live.Tick, 20)

    @Test fun finishBeforeNextTickMeasuresOnlyActiveTime() {
        for (jump in listOf(0L, -30_000L, 3_600_000L)) {
            val review = running().at(Msg.Live.Finish, 21, jump)
            assertEquals("wall change $jump", 21, review.model.activityDraft?.blocks?.single()?.seconds)
            val saved = review.at(Msg.Activities.Save(), 22, jump)
            val restored = requireNotNull(decodeState(encodeState(saved.state)))
            assertEquals(21, restored.activitySessions.single().routine.blocks.single().seconds)
        }
    }

    @Test fun pauseBeforeNextTickAndResumePreserveTime() {
        val paused = running().at(Msg.Live.Pause, 21, -30_000)
        assertEquals(21_000L, paused.state.liveTraining?.elapsed(paused.model.now))
        val continued = paused.at(Msg.Live.Resume, 80, 3_600_000)
        val review = continued.at(Msg.Live.Finish, 85, 3_600_000)
        assertEquals(26, review.model.activityDraft?.blocks?.single()?.seconds)
    }

    @Test fun forwardJumpCannotEndAnActivity() {
        val tick = running().at(Msg.Live.Tick, 21, 3_600_000)
        assertEquals(21_000L, tick.state.liveTraining?.elapsed(tick.model.now))
        assertTrue(tick.cmds.any { it is Cmd.Save })
        assertTrue(tick.cmds.any { it is Cmd.ShowTimer })
    }

    @Test fun holdAndStrengthSessionUseTheSameElapsedTime() {
        val state = freshState()
        val routine = state.routines.first().copy(slots = listOf(Slot("plank", 2, 60)))
        val workout = stepOf(state.copy(routines = listOf(routine), nextRoutineId = routine.id))
            .at(Msg.Workout(WorkoutEvent.Start))
            .at(Msg.Workout(WorkoutEvent.TapSet(0, 0)), 1)
            .at(Msg.Hold.SkipLeadIn, 2)
        for (jump in listOf(0L, -30_000L, 3_600_000L)) {
            val logged = workout.at(Msg.Hold.Stop, 23, jump)
            assertEquals(21, logged.workout.exercises.first().sets.first())
            val saved = logged.at(Msg.Workout(WorkoutEvent.RequestFinish), 25, jump)
                .at(Msg.Workout(WorkoutEvent.Confirm), 26, jump)
            val history = saved.state.history.single()
            assertEquals(26_000L, requireNotNull(history.finishedAt) - history.startedAt)
        }
    }

    @Test fun correctionsWhileClosedAreAppliedOnceAndNeverExported() {
        val state = running().state
        assertNull(decodeState(backupJson(state))!!.trainingEpoch)
        val wall = start + 35_000 + 3_600_000
        fun restore(saved: AppState, clock: TimerEpoch): Step {
            val restored = requireNotNull(decodeState(encodeState(saved)))
            val (model, commands) = init(Flags(restored, null, false, Notifications(true, true), wall, epoch = clock))
            return Step(model, commands)
        }
        val reboot = restore(state, TimerEpoch(8, wall - 1000))
        assertEquals(start, reboot.state.liveTraining?.startedAt)
        val restored = restore(state, epoch(3_600_000))
        assertEquals(35_000L, restored.state.liveTraining?.elapsed(wall))
        assertTrue(Cmd.Save(restored.state) in restored.cmds)
        val again = restore(restored.state, epoch(3_600_000))
        assertEquals(restored.state, again.state)
        assertFalse(again.cmds.any { it is Cmd.Save })
        assertEquals(36, again.at(Msg.Live.Finish, 36, 3_600_000).model.activityDraft?.blocks?.single()?.seconds)
    }

    @Test fun randomClockChangesBetweenActionsPreserveEveryActiveSecond() {
        val dice = java.util.Random(37)
        var step = running()
        var expected = 20L
        var paused = false
        for (second in 21..150) {
            val jump = (dice.nextInt(240) - 120) * 60_000L
            if (!paused) expected++
            val msg = when (dice.nextInt(5)) {
                0 -> Msg.Live.Pause
                1 -> Msg.Live.Resume
                2 -> Msg.App.Foreground(true)
                else -> Msg.Live.Tick
            }
            step = step.at(msg, second, jump)
            if (msg == Msg.Live.Pause) paused = true
            if (msg == Msg.Live.Resume) paused = false
            val live = requireNotNull(step.state.liveTraining)
            assertEquals("second $second, $msg", expected * 1000, live.elapsed(start + second * 1000L + jump))
            assertEquals(paused, live.pausedAt != null)
            assertTrue(live.valid())
        }
    }

    @Test fun correctionsDuringRestMoveItsDeadlineAndDoNotResaveOnEveryTick() {
        val resting = stepOf().at(Msg.Workout(WorkoutEvent.Start))
            .at(Msg.Workout(WorkoutEvent.TapSet(0, 0)), 1)
        val before = requireNotNull(resting.model.rest)
        val moved = resting.at(Msg.Rest.Tick, 5, 3_600_000)
        val after = requireNotNull(moved.model.rest)
        assertEquals(before.endsAt + 3_600_000, after.endsAt)
        assertTrue(Cmd.SaveRest(after) in moved.cmds)
        assertTrue(moved.cmds.any { it is Cmd.ScheduleRestAlarms && it.overAt == after.endsAt })
        val jitter = moved.at(Msg.Rest.Tick, 6, 3_600_003)
        assertFalse(jitter.cmds.any { it is Cmd.Save || it is Cmd.SaveRest })
    }
}
