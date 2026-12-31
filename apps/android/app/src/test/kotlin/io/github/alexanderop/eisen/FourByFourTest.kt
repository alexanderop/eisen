package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.elm.Msg.HeartRate
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.core.HeartTrace
import io.github.alexanderop.eisen.feature.timer.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** The Norwegian 4×4: its blocks, what it asks of the effort, and what it says. */
class FourByFourTest {
    private val plain = DEFAULT_TIMERS.getValue(TimerMode.NORWEGIAN)
    private val goal = fourByFourGoal(185)
    private val config = plain.copy(heart = goal)
    private fun at(second: Int, of: TimerConfig = config) = timerView(of, (TIMER_LEAD_IN_SECONDS + second) * 1000L)
    private fun asks(second: Int, bpm: Int, before: Int = bpm): Steer? {
        val trace = HeartTrace(185).append(second - 15L, before, false).append(second.toLong(), bpm, false)
        return steer(config, at(second), trace, bpm)
    }

    @Test fun `forty minutes from the warm-up to the end of the cool-down`() {
        assertEquals(2400, timerSeconds(plain))
        assertEquals(1140, timerSeconds(plain.copy(rounds = 1)))
        assertEquals(TimerPhase.WARMUP, at(0).phase)
        assertEquals(TimerPhase.WORK to 1, at(600).let { it.phase to it.round })
        assertEquals(TimerPhase.REST to 1, at(840).let { it.phase to it.roundsDone })
        assertEquals(TimerPhase.WORK to 4, at(1860).let { it.phase to it.round })
        assertEquals(TimerPhase.COOLDOWN to 4, at(2100).let { it.phase to it.roundsDone })
        assertEquals(TimerPhase.DONE, at(2400).phase)
        assertEquals(TimerPhase.WORK, at(0, plain.copy(warmup = 0)).phase)
    }

    @Test fun `only the rounds and the warm-up are open`() {
        val odd = timerConfig(TimerConfig(TimerMode.NORWEGIAN, 5, 5, 99, warmup = 99_999, cooldown = -4))
        assertEquals(TimerConfig(TimerMode.NORWEGIAN, 240, 180, 4, warmup = MAX_WARMUP_SECONDS, cooldown = 0), odd)
        assertEquals("no other mode has a warm-up", 0, timerConfig(TimerConfig(TimerMode.TABATA, 20, 10, 8, warmup = 60)).warmup)
        assertTrue(plain.sameTimer(plain.copy(warmup = 123)))
        assertFalse(plain.sameTimer(plain.copy(rounds = 1)))
    }

    @Test fun `the ranges are 85 to 95 and 70 percent of the maximum`() {
        assertEquals(HeartGoal(157, 176, 130), goal)
        assertNull(fourByFourGoal(null))
    }

    @Test fun `the effort follows the pulse and where it is going`() {
        assertEquals(Steer.WARM_UP, asks(300, 120))
        assertEquals(Steer.SLOWER, asks(300, 140))
        assertEquals("climbing is not failing", Steer.BUILD, asks(660, 145, 130))
        assertEquals(Steer.MORE, asks(700, 150))
        assertEquals(Steer.HOLD, asks(700, 166))
        assertEquals("near the top and rising", Steer.LESS, asks(700, 174, 170))
        assertEquals("near the top and steady", Steer.HOLD, asks(700, 174))
        assertEquals(Steer.LESS, asks(700, 180))
        assertEquals("in the zone and on the way out", Steer.MORE, asks(700, 160, 165))
        assertEquals(Steer.FALL, asks(860, 165))
        assertEquals(Steer.EASY, asks(940, 135))
        assertEquals(Steer.SLOWER, asks(940, 150))
        assertEquals(Steer.KEEP_MOVING, asks(940, 110))
        assertEquals(Steer.COOL_DOWN, asks(2200, 160))
        assertNull(steer(plain, at(700), null, 166))
    }

    @Test fun `the lane has no jumps and ends in the ranges`() {
        val blocks = fourBlocks(config)
        for (second in 1 until 2400) {
            val before = fourLane(blocks, goal!!, second - 1)
            val now = fourLane(blocks, goal, second)
            assertTrue("$second", now.low <= now.high && kotlin.math.abs(now.low - before.low) < 2 && kotlin.math.abs(now.high - before.high) < 2)
        }
        assertEquals(Lane(157f, 176f), fourLane(blocks, goal!!, 780))
    }

    @Test fun `each block says what it asks for, in recordings that exist`() {
        val said = timerCues(plain, DEFAULT_TIMER_CALLS).map { it.sound }.filter { it.startsWith("four-") }
        assertEquals(
            listOf("four-warm-up", "four-round-1", "four-easy", "four-round-2", "four-easy", "four-round-3", "four-easy", "four-last-round", "four-cool-down"), said,
        )
        assertEquals("four-round-1", timerCues(plain.copy(rounds = 1), DEFAULT_TIMER_CALLS).map { it.sound }.first { it.startsWith("four-r") })
        for (sound in FOUR_SOUNDS) assertTrue(sound, File("../../web/src/assets/voice/timer/$sound.mp3").isFile)
    }

    private val open = stepOf().send(HeartRate.Select(Monitor("AA:BB:CC:DD:EE:FF", "My strap"))).send(HeartRate.Maximum(185)).send(Msg.Timer.Open(TimerMode.NORWEGIAN))
    private fun running() = open.send(Msg.Timer.Start, now = STARTED_AT)
    private fun Step.pulse(second: Int, bpm: Int) = send(HeartRate.Reading(bpm), now = STARTED_AT + (TIMER_LEAD_IN_SECONDS + second) * 1000L)
    private fun Step.after(second: Int, msg: Msg) = send(msg, now = STARTED_AT + (TIMER_LEAD_IN_SECONDS + second) * 1000L)
    private val Step.spoken get() = cmds.filterIsInstance<Cmd.PlayTimerSound>().map { it.sound }

    @Test fun `the voice steers without nagging`() {
        val hold = running().pulse(675, 160)
        assertEquals(listOf(FOUR_HOLD_SOUND), hold.spoken)
        assertEquals("once a round", emptyList<String>(), hold.pulse(699, 162).spoken)
        val ease = hold.pulse(706, 180)
        assertEquals(listOf(FOUR_EASE_SOUND), ease.spoken)
        assertEquals("not again so soon", emptyList<String>(), ease.pulse(740, 181).spoken)
        assertEquals(listOf(FOUR_EASE_SOUND), ease.pulse(755, 181).spoken)
        assertEquals("a new round", listOf(FOUR_HOLD_SOUND), ease.pulse(1095, 165).spoken)
        val quiet = open.send(Msg.Timer.SetCalls(DEFAULT_TIMER_CALLS.copy(phases = false))).send(Msg.Timer.Start, now = STARTED_AT)
        assertEquals(emptyList<String>(), quiet.pulse(675, 160).spoken)
    }

    @Test fun `the ranges come from the maximum at the start and not from the setup`() {
        assertEquals(goal, running().model.timerRun?.config?.heart)
        val without = open.send(HeartRate.Maximum(null)).send(Msg.Timer.Start, now = STARTED_AT)
        assertNull(without.model.timerRun?.config?.heart)
        assertNull("the mode keeps no pulse", running().state.timerConfigs[TimerMode.NORWEGIAN]?.heart)
    }

    @Test fun `Start rounds leaves three beeps and the seconds of the zone still fit their rounds`() {
        val cut = running().pulse(100, 120).after(120, Msg.Timer.SkipPhase)
        assertEquals(124, cut.model.timerRun?.config?.warmup)
        val ahead = cut.cmds.filterIsInstance<Cmd.ScheduleTimer>().single().sounds.take(5).map { it.sound }
        assertEquals(listOf("beep", "beep", "beep", "beep-long", "four-round-1"), ahead)
        val round = cut.pulse(200, 165).pulse(201, 165).pulse(550, 165)
        assertEquals("nothing to skip in a round", round.model.timerRun, round.after(551, Msg.Timer.SkipPhase).model.timerRun)
        val saved = round.after(560, Msg.Timer.SaveAndEnd).state.timerSessions.single()
        assertEquals(FourReview(listOf(2, 1), 720, 76), fourReview(saved))
        assertEquals("the next one warms up as before", 600, round.state.timerConfigs[TimerMode.NORWEGIAN]?.warmup)
    }

    @Test fun `paused, nothing is skipped`() {
        val paused = running().after(50, Msg.Timer.Pause)
        assertEquals(600, paused.after(60, Msg.Timer.SkipPhase).model.timerRun?.config?.warmup)
    }

    @Test fun `Finish in the cool-down files a whole session, with one answer about the effort`() {
        val done = running().pulse(1990, 165).after(2150, Msg.Timer.SkipPhase)
        val session = done.state.timerSessions.single()
        assertTrue(session.completed)
        assertEquals(4, session.rounds)
        assertEquals(2150, session.seconds)
        val answered = done.send(Msg.Timer.SetSpare(session.id, Spare.NONE), now = STARTED_AT + 3_000_000)
        assertEquals(Spare.NONE, lastSpare(answered.state.timerSessions))
        assertEquals(Spare.NONE, (answered.model.timer as? TimerState.Finished)?.session?.spare)
        val back = decodeState(encodeState(answered.state))
        assertEquals(answered.state.timerSessions, back?.timerSessions)
        assertNull(answered.send(Msg.Timer.SetSpare(session.id, null), now = STARTED_AT + 3_000_000).state.timerSessions.single().spare)
        assertEquals(1.0, progressCards(answered.model).byKey.getValue("norwegian").latest)
    }

    @Test fun `a combined session takes it with its warm-up`() {
        val step = sessionChoices(stepOf().model).single { it.title == "Norwegian 4×4" }.steps.single()
        assertEquals(2400, step.guide?.seconds)
        assertEquals(600 to 300, step.guide?.let { it.warmup to it.cooldown })
    }
}
