package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.elm.Msg.Live
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.timerSeconds
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test

class LiveTrainingTest {
    private fun start(vararg sports: String): Step {
        val open = stepOf().send(Msg.Activities.Open)
        val ready = sports.foldIndexed(open) { i, step, sport ->
            step.send(Msg.Activities.Put(i, ActivityBlock(sport, 30)))
        }
        return ready.send(Live.Start())
    }

    private fun reload(step: Step, now: Long): Step {
        val state = requireNotNull(decodeState(encodeState(step.state)))
        val (model, cmds) = init(Flags(state, null, false, Notifications(true, true), now))
        return Step(model, cmds)
    }

    @Test fun `applied results survive a restart during review without adding a visit`() {
        val review = start("Running").send(Live.Next, LATER + 120_000)
        val block = requireNotNull(review.model.activityDraft).blocks.single()
        val corrected = block.copy(metrics = SportMetrics(distanceMeters = 400, effort = 5))
        val edited = review.send(Msg.Activities.Put(0, corrected), LATER + 121_000)
        val restored = reload(edited, LATER + 122_000)
        assertEquals(corrected, restored.model.activityDraft?.blocks?.single())
        assertTrue(restored.state.activitySessions.isEmpty())
    }

    @Test fun `a paused clock survives restart, skipped time stays out and review saves only once`() {
        val timed = start("Cross trainer", "Bike", "Running")
        assertTrue(timed.cmds.any { it is Cmd.ShowTimer && it.notice.live })
        assertTrue(timed.cmds.any { it is Cmd.ScheduleTimer && it.sounds.any { sound -> sound.sound == "complete" } })
        assertIgnored(timed, Live.Next)
        val paused = timed.send(Live.Pause, LATER + 12_500)
        val restored = reload(paused, LATER + 42_500)
        assertFalse(subscriptions(restored.model).any { it is Sub.LiveClock })
        val second = restored.send(Live.Resume, LATER + 42_500).send(Live.Next, LATER + 50_000)
        val third = second.send(Live.Skip, LATER + 55_000)
        val review = third.send(Live.Finish, LATER + 65_000)
        assertEquals(listOf(20, 10), review.model.activityDraft?.blocks?.map { it.seconds })
        assertTrue(review.state.activitySessions.isEmpty())
        assertTrue(Cmd.HideTimer in review.cmds)
        val saved = reload(review, LATER + 66_000).send(Msg.Activities.Save("Lunch"), LATER + 67_000)
        assertNull(saved.state.liveTraining)
        assertEquals(3, saved.state.activityRoutines.single().blocks.size)
        assertEquals(2, saved.state.activitySessions.single().routine.blocks.size)
        assertEquals(LATER + 65_000, saved.state.activitySessions.single().finishedAt)
        assertTrue(saved.state.timerSessions.isEmpty())
        assertIgnored(saved, Msg.Activities.Save())
    }

    @Test fun `boxing and rope fit the plan and never create standalone timer sessions`() {
        val timed = start("Boxing", "Jump rope")
        val boxing = liveConfig(timed.model, requireNotNull(timed.state.liveTraining))
        assertEquals(TimerMode.BOXING, boxing.mode)
        assertEquals(1800, timerSeconds(boxing))
        val rope = timed.send(Live.Next, LATER + 1_850_000)
        val intervals = liveConfig(rope.model, requireNotNull(rope.state.liveTraining))
        assertEquals(TimerMode.TABATA, intervals.mode)
        assertEquals(1800, timerSeconds(intervals))
        val review = rope.send(Live.Next, LATER + 3_650_000)
        val blocks = requireNotNull(review.model.activityDraft).blocks
        assertEquals(1800, blocks.first().seconds)
        assertEquals(boxing.rounds, blocks.first().metrics.rounds)
        assertTrue((blocks.first().metrics.punches ?: 0) > 0)
        assertEquals(intervals.rounds, blocks.last().metrics.intervals)
        assertTrue(review.state.timerSessions.isEmpty())
    }

    @Test fun `short and long interval plans keep their rounds and exact total`() {
        val model = stepOf().model
        for (minutes in 1..60) {
            for ((sport, mode) in listOf("Boxing" to TimerMode.BOXING, "Jump rope" to TimerMode.TABATA)) {
                val live = LiveTraining(listOf(ActivityBlock(sport, minutes)), null, LATER, 1)
                val config = liveConfig(model, live)
                assertEquals("$sport $minutes min", mode, config.mode)
                assertEquals(minutes * 60, timerSeconds(config))
            }
        }
    }

    @Test fun `strength sets stay in this block and discard cancels the notification`() {
        val strength = start("Strength", "Running")
        val sets = listOf(StrengthSet("Squat", 5, 80000))
        val logged = strength.send(Live.Sets(sets))
        val run = logged.send(Live.Next, LATER + 20_000)
        assertEquals(sets, run.state.liveTraining?.done?.single()?.metrics?.sets)
        assertTrue(run.state.liveTraining?.sets.isNullOrEmpty())
        assertIgnored(run, Live.Sets(sets))
        val discarded = run.send(Live.Discard)
        assertNull(discarded.state.liveTraining)
        assertTrue(Cmd.HideTimer in discarded.cmds)
        assertTrue(discarded.state.activitySessions.isEmpty())
    }

    @Test fun `a previous timer releasing its service cannot silence live training`() {
        assertIgnored(start("Boxing"), Msg.Timer.Release("previous"))
    }

    @Test fun `returning after the deadline updates the notification even before the next tick`() {
        val away = start("Cross trainer", "Running").send(Msg.App.Background)
        val back = away.send(Msg.App.Foreground(true), LATER + 1_801_000)
        val notice = back.cmds.filterIsInstance<Cmd.ShowTimer>().single().notice
        assertEquals("Up next · Running", notice.text)
        assertNull(notice.base)
        assertFalse(subscriptions(back.model).any { it is Sub.LiveClock })
    }

    @Test fun `a clock correction during a pause cannot make a saved visit disappear on restart`() {
        val paused = start("Running").send(Live.Pause, LATER + 10_000)
        val saved = paused.send(Live.Finish, LATER - 1000).send(Msg.Activities.Save(), LATER)
        assertEquals(10, reload(saved, LATER).state.activitySessions.single().routine.blocks.single().seconds)
    }

    @Test fun `skipping after the clock moves backwards keeps the visit recoverable`() {
        val next = start("Running", "Strength").send(Live.Skip, LATER - 5000)
        val restored = reload(next, LATER)
        assertEquals("Strength", restored.state.liveTraining?.current?.sport)
        assertEquals(5000L, restored.state.liveTraining?.elapsed(LATER))
    }

    @Test fun `resuming after a backward clock change keeps the seconds before the pause`() {
        val paused = start("Running").send(Live.Pause, LATER + 10_000)
        val resumed = paused.send(Live.Resume, LATER - 5000)
        val restored = reload(resumed, LATER)
        assertEquals(15_000L, restored.state.liveTraining?.elapsed(LATER))
    }

    @Test fun `a clock set back while an activity runs keeps the time already trained`() {
        val running = start("Running").send(Live.Tick, LATER + 20_000)
        // The phone corrects its clock by half a minute between two ticks.
        val now = LATER + 21_000 - 30_000
        val back = running.send(Live.Tick, now)
        assertEquals(20_000L, back.state.liveTraining?.elapsed(now))
        assertTrue(back.cmds.any { it is Cmd.Save })
        assertEquals(20_000L, reload(back, now).state.liveTraining?.elapsed(now))
    }
}
