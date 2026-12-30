package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Cmd
import io.github.alexanderop.eisen.app.elm.Monitor
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Msg.HeartRate
import io.github.alexanderop.eisen.app.elm.timerRun
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.core.HeartTrace
import io.github.alexanderop.eisen.core.suggestedMaximum
import io.github.alexanderop.eisen.core.suggestedZones
import io.github.alexanderop.eisen.core.zone
import io.github.alexanderop.eisen.core.zoneRange
import io.github.alexanderop.eisen.core.zonesWithin
import io.github.alexanderop.eisen.feature.timer.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HeartGoalTest {
    private val goal = HeartGoal(160, 180, 100)
    private val norwegian = TimerConfig(TimerMode.TABATA, 240, 180, 4, heart = goal)
    private val tabata = TimerConfig(TimerMode.TABATA, 20, 10, 8, heart = goal)
    private val select = HeartRate.Select(Monitor("AA:BB:CC:DD:EE:FF", "Strap"))

    /** The view [seconds] into the work, the lead-in not counted. */
    private fun at(config: TimerConfig, seconds: Int) = timerView(config, (TIMER_LEAD_IN_SECONDS + seconds) * 1000L)
    private fun pulse(config: TimerConfig, seconds: Int, bpm: Int, trace: HeartTrace? = null) = pulseView(config, at(config, seconds), trace, bpm)

    @Test fun `a pulse is under, in or over the range`() {
        assertEquals(PulseView(PulseState.CLIMBING, 12), pulse(norwegian, 60, 148))
        assertEquals(PulseState.AT_GOAL, pulse(norwegian, 60, 160).state)
        assertEquals(PulseState.AT_GOAL, pulse(norwegian, 60, 180).state)
        assertEquals(PulseView(PulseState.OVER, 4), pulse(norwegian, 60, 184))
        assertEquals("no limit", PulseState.AT_GOAL, pulse(norwegian.copy(heart = HeartGoal(160)), 60, 210).state)
        assertEquals(PulseState.NO_GOAL, pulse(norwegian.copy(heart = null), 60, 148).state)
        assertEquals(PulseState.READY, pulse(norwegian, -5, 170).state)
    }

    @Test fun `a break has its own goal, or asks for nothing`() {
        assertEquals(PulseView(PulseState.ABOVE_REST, 18), pulse(norwegian, 300, 118))
        assertEquals(PulseView(PulseState.UNDER_REST, 4), pulse(norwegian, 300, 96))
        val trace = HeartTrace().append(239, 170, false).append(241, 168, true)
        assertEquals(PulseView(PulseState.RECOVERING, 52), pulse(norwegian.copy(heart = HeartGoal(160, 180)), 300, 118, trace))
        // Ten seconds of rest are too short for the pulse to fall: the goal waits for longer breaks.
        assertNull(restHeartGoal(tabata))
        assertEquals(PulseState.AT_GOAL, pulse(tabata, 25, 165).state)
        assertEquals(100, restHeartGoal(tabata.copy(rest = 60)))
    }

    @Test fun `long rounds count alone, short ones together, and only seconds in the range`() {
        val trace = HeartTrace().append(100, 170, false).append(101, 190, false).append(250, 170, true).append(430, 161, false).append(431, 159, false).append(432, 175, false)
        assertEquals(2, pulse(norwegian, 432, 175, trace).held)
        assertEquals(listOf(1, 2, 0, 0), secondsAtGoal(norwegian, 1500, trace))
        assertEquals("ended in round 2", listOf(1, 2), secondsAtGoal(norwegian, 500, trace))
        assertEquals(1 to 1, secondsAboveRest(norwegian, trace))
        assertEquals(listOf(4), secondsAtGoal(tabata.copy(rounds = 60), 1790, trace))
        assertNull(secondsAboveRest(tabata, trace))
    }

    @Test fun `any numbers become a goal that makes sense`() {
        val limits = timerConfig(norwegian.copy(heart = HeartGoal(Int.MAX_VALUE, Int.MIN_VALUE, Int.MAX_VALUE))).heart
        assertEquals(HeartGoal(MAX_WORK_HEART, MAX_WORK_HEART + HEART_RANGE_GAP, MAX_WORK_HEART - HEART_GOAL_GAP), limits)
        assertEquals(listOf(160, 165, 167, 170), heartStops(160, 170, 167))
        assertTrue(heartStops(60, Int.MAX_VALUE, Int.MAX_VALUE).size < 40)
        assertNull(timerConfig(DEFAULT_TIMERS.getValue(TimerMode.BOXING).copy(heart = goal)).heart)
        assertEquals("a wheel that passes short breaks keeps the rest goal", goal, timerConfig(norwegian.copy(rest = 5)).heart)
    }

    @Test fun `zones follow the maximum until the lifter moves them`() {
        val starts = suggestedZones(180)
        assertEquals(listOf(108, 126, 144, 162), starts)
        for (bpm in 60..200) assertEquals("$bpm", (bpm * 10 / 180 - 4).coerceIn(1, 5), zone(bpm, starts))
        assertEquals(144..161, zoneRange(4, starts, 180))
        assertEquals(162..180, zoneRange(5, starts, 180))
        assertEquals(187, suggestedMaximum(30))
        assertEquals(listOf(177, 178, 179, 180), zonesWithin(listOf(999, 1, 1, 1), 180))
        assertNull(zonesWithin(listOf(1, 2), 180))
        val own = stepOf().send(HeartRate.Maximum(180)).send(HeartRate.Zones(listOf(110, 130, 150, 170)))
        assertEquals(listOf(110, 130, 150, 170), own.model.heart.zones)
        assertEquals(starts, own.send(HeartRate.Zones(null)).model.heart.zones)
        assertNull(own.send(HeartRate.Maximum(null)).model.heart.zones)
        val trace = HeartTrace(180, zones = listOf(110, 130, 150, 170)).append(0, 165, false)
        assertEquals("the zones of the recording", mapOf(4 to 1), trace.zoneSeconds())
        assertTrue(trace.valid())
        assertFalse(trace.copy(zones = listOf(3, 2, 1, 0)).valid())
    }

    private fun running() = stepOf().send(select).send(Msg.Timer.Open(TimerMode.TABATA)).send(Msg.Timer.Edit(norwegian)).send(Msg.Timer.Start, now = STARTED_AT)
    private fun Step.pulse(seconds: Int, bpm: Int) = send(HeartRate.Reading(bpm), now = STARTED_AT + (TIMER_LEAD_IN_SECONDS + seconds) * 1000L)
    private val Step.spoken get() = cmds.filterIsInstance<Cmd.PlayTimerSound>().map { it.sound }

    @Test fun `the voice says each thing once a round and waits while the coach talks`() {
        // "Halfway" is at 120 seconds of the round.
        val busy = running().pulse(119, 165)
        assertEquals(emptyList<String>(), busy.spoken)
        val first = busy.pulse(124, 165)
        assertEquals(listOf(HEART_GOAL_SOUND), first.spoken)
        assertEquals(emptyList<String>(), first.pulse(125, 166).spoken)
        val over = first.pulse(130, 185)
        assertEquals(listOf(HEART_HIGH_SOUND), over.spoken)
        assertEquals(emptyList<String>(), over.pulse(135, 165).spoken)
        val low = over.pulse(330, 97)
        assertEquals(listOf(HEART_LOW_SOUND), low.spoken)
        assertEquals(emptyList<String>(), low.pulse(331, 96).spoken)
        assertEquals("a new round", listOf(HEART_GOAL_SOUND), low.pulse(500, 165).spoken)
    }

    @Test fun `no voice without phase calls or a goal`() {
        val quiet = stepOf().send(select).send(Msg.Timer.SetCalls(DEFAULT_TIMER_CALLS.copy(phases = false))).send(Msg.Timer.Open(TimerMode.TABATA)).send(Msg.Timer.Edit(norwegian)).send(Msg.Timer.Start, now = STARTED_AT)
        assertEquals(emptyList<String>(), quiet.pulse(100, 165).spoken)
        assertEquals(emptyList<String>(), running().send(Msg.Timer.SetHeartGoal(null)).pulse(100, 165).spoken)
    }

    @Test fun `every line about the pulse is recorded`() {
        for (sound in HEART_SOUNDS) assertTrue(sound, File("../../web/src/assets/voice/timer/$sound.mp3").isFile)
    }

    @Test fun `a goal changed in the run goes to the file, the mode and the session`() {
        val changed = running().pulse(100, 150).send(Msg.Timer.SetHeartGoal(HeartGoal(140, 155)), now = STARTED_AT + 112_000)
        assertEquals(HeartGoal(140, 155), changed.model.timerRun?.config?.heart)
        assertEquals(HeartGoal(140, 155), changed.state.timerConfigs[TimerMode.TABATA]?.heart)
        assertEquals(1, changed.cmds.filterIsInstance<Cmd.SaveTimer>().size)
        val saved = changed.send(Msg.Timer.SaveAndEnd, now = STARTED_AT + 120_000)
        val back = decodeState(encodeState(saved.state))
        assertEquals(HeartGoal(140, 155), back?.timerSessions?.single()?.config?.heart)
        assertFalse("no goal, no key", encodeState(stepOf().state).contains("\"heart\""))
    }
}
