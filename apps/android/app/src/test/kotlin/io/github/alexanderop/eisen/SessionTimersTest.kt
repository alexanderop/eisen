package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.elm.Msg.Live
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test

class SessionTimersTest {
    private val rope = ActivityBlock("Jump rope", 4).withTabata(SessionTabata())
    private val planned = stepOf().send(Msg.Activities.Plan).send(Msg.Activities.CardioBoxing)
    private val boxingAt = LATER + 1_800_000L
    private fun boxing() = planned.send(Live.Start()).send(Live.Next, boxingAt)
    private fun Step.audio() = cmds.filterIsInstance<Cmd.ScheduleTimer>().single().sounds

    @Test fun thePlanCuesAndScreenAgreeFromReadyToTheLastBell() {
        val step = boxing()
        val live = requireNotNull(step.state.liveTraining)
        val guide = LiveGuide(step.model, live)
        assertEquals(1_800_000L, live.limit)
        assertEquals("Get ready", guide.phase(0).label)
        assertEquals("Work", guide.phase(10_000).label)
        assertEquals("Rest", guide.phase(30_000).label)
        assertEquals(10, guide.phase(30_000).left)
        assertEquals("Round 2 of 3 · Interval 1 of 20", guide.phase(610_000).detail)
        assertEquals("Round 3 of 3 · Interval 20 of 20", guide.phase(1_799_000).detail)
        val sounds = step.audio()
        fun times(name: String) = sounds.filter { it.sound == name }.map { it.at - boxingAt }
        assertEquals(listOf(0L, 600_700L, 1_200_700L), times("get-ready"))
        assertEquals(listOf(610_700L), times("round-2"))
        assertEquals(listOf(1_210_700L), times("last-round"))
        assertEquals(57, times("rest").size)
        assertEquals(listOf(1_800_700L), times("complete"))
        val calls = sounds.filter { it.sound.startsWith("box-") }
        assertTrue(calls.isNotEmpty())
        for (call in calls) {
            val phase = guide.phase(call.at - boxingAt)
            assertEquals("Work", phase.label)
            assertNotNull(phase.call)
        }
    }

    @Test fun addingRopeKeepsTheTimerAndSavesOneVisitWithSixtyFourMinutes() {
        val first = boxing()
        val queued = first.send(Live.Add(rope), boxingAt + 31_000)
        assertEquals(first.state.liveTraining?.anchor, queued.state.liveTraining?.anchor)
        assertFalse(queued.cmds.any { it is Cmd.ScheduleTimer })
        val restored = requireNotNull(decodeState(encodeState(queued.state)))
        val (model, cmds) = init(Flags(restored, null, false, Notifications(true, true), boxingAt + 32_000))
        assertEquals(first.audio().filter { it.at >= boxingAt + 32_000 }, Step(model, cmds).audio())
        val start = boxingAt + 1_800_000
        val last = Step(model).send(Live.Next, start)
        val review = last.send(Live.Next, start + 240_000)
        val saved = review.send(Msg.Activities.Save(), start + 241_000)
        val training = saved.state.activitySessions.single().routine
        assertEquals(listOf(1800, 1800, 240), training.blocks.map { it.durationSeconds })
        assertEquals(3, training.blocks[1].metrics.rounds)
        assertEquals(60, training.blocks[1].metrics.intervals)
        assertEquals(8, training.blocks[2].metrics.intervals)
        assertTrue(saved.state.timerSessions.isEmpty())
        assertEquals(boxingTabata, training.forRepeat().blocks[1].tabata)
    }

    @Test fun mutedCuesPauseAndANewActivityAtTheEndRespectTheCurrentClock() {
        val muted = boxing().send(Live.Voice(false), boxingAt + 5000)
        assertTrue(muted.audio().all { it.sound.startsWith("beep") })
        val paused = muted.send(Live.Pause, boxingAt + 12_000)
        val resumed = paused.send(Live.Resume, boxingAt + 22_000).send(Live.Voice(true), boxingAt + 23_000)
        assertEquals(boxingAt + 40_700, resumed.audio().first { it.sound == "rest" }.at)
        val last = resumed.send(Live.Add(rope, start = true), boxingAt + 1_810_000)
        assertEquals("Jump rope", last.state.liveTraining?.current?.sport)
        assertEquals(2, last.state.liveTraining?.done?.size)
        assertEquals("get-ready", last.audio().first().sound)
    }

    @Test fun badDurationsAreRejectedAndEndingEarlyKeepsTheWholePresetForNextTime() {
        val step = boxing()
        assertIgnored(step, Live.Add(rope.copy(tabata = SessionTabata(work = -1))))
        assertIgnored(step, Live.Add(ActivityBlock("Rowing", 1440)))
        val review = step.send(Live.Finish, boxingAt + 75_000)
        val saved = review.send(Msg.Activities.Save(), boxingAt + 76_000)
        val block = saved.state.activitySessions.single().routine.blocks.last()
        assertEquals(75, block.durationSeconds)
        assertEquals(1800, block.forRepeat().durationSeconds)
    }
}
