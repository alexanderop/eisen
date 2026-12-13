package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.timerRun
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.feature.timer.DEFAULT_TIMERS
import io.github.alexanderop.eisen.feature.timer.DEFAULT_TIMER_CALLS
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.boxing.BOXING_THEMES
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingRound
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingTheme
import io.github.alexanderop.eisen.feature.timer.boxing.KnownCombos
import io.github.alexanderop.eisen.feature.timer.boxing.OwnCombo
import io.github.alexanderop.eisen.feature.timer.boxing.cueCombo
import io.github.alexanderop.eisen.feature.timer.timerCues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class KnownCombosTest {
    private val boxing = DEFAULT_TIMERS.getValue(TimerMode.BOXING)
    private val known = KnownCombos(listOf("jab-cross", "jab-cross-hook"), enabled = true)

    @Test fun `every theme including build-ups and non-stop finishes stays inside the selection`() {
        for (theme in BOXING_THEMES) {
            val round = BoxingRound(theme, 4, 15, burnout = 30)
            val config = boxing.copy(rounds = 1, boxing = boxing.boxing!!.copy(rounds = listOf(round)))
            val filtered = known.forSession(config)
            val expected = when (theme) {
                BoxingTheme.FREESTYLE -> emptySet()
                BoxingTheme.TWO, BoxingTheme.WARMUP -> setOf("jab-cross")
                BoxingTheme.THREE -> setOf("jab-cross-hook")
                else -> known.ids.toSet()
            }
            for (seed in 1..5) {
                val calls = timerCues(filtered, DEFAULT_TIMER_CALLS, seed).mapNotNull { cueCombo(it, emptyList())?.id }
                assertEquals("$theme, seed $seed", expected, calls.toSet())
            }
        }
    }

    @Test fun `a custom combination keeps its moves across presets even when the same id means something else`() {
        val moves = listOf("1", "back", "2")
        val selection = KnownCombos(custom = listOf(moves), enabled = true)
        val other = OwnCombo("own-1", listOf("1", "3"))
        val plan = boxing.boxing!!.copy(own = listOf(other), rounds = listOf(BoxingRound(BoxingTheme.OWN, 4, 0)))
        val filtered = selection.forSession(boxing.copy(rounds = 1, boxing = plan))
        val calls = timerCues(filtered, DEFAULT_TIMER_CALLS, 5).mapNotNull { cueCombo(it, filtered.boxing!!.own) }
        assertTrue(calls.isNotEmpty() && calls.all { it.moves == moves })
        assertEquals(listOf(moves, other.moves), selection.choices(plan.own).map { it.moves })
    }

    @Test fun `only the session is filtered and replay does not replace the original plan`() {
        val opened = stepOf().send(Msg.Timer.Open(TimerMode.BOXING))
        val saved = opened.send(Msg.Timer.SavePreset("Test")).send(Msg.Timer.SetKnownCombos(known))
        val state = decodeState(encodeState(saved.state))!!
        assertEquals(known, state.knownCombos)
        val preset = state.timerPresets.single()
        val started = stepOf(state).send(Msg.Timer.StartPreset(preset.id), STARTED_AT)
        val session = known.forSession(boxing)
        assertEquals(session, started.model.timerRun!!.config)
        val replay = started.send(Msg.Timer.SaveAndEnd, STARTED_AT + 27_000).send(Msg.Timer.Again, LATER)
        assertEquals(session, replay.model.timerRun!!.config)
        assertEquals(boxing, replay.state.timerConfigs[TimerMode.BOXING])
        assertEquals(boxing, replay.state.timerPresets.single().config)
        val off = opened.send(Msg.Timer.SetKnownCombos(known.copy(enabled = false)))
        assertEquals(known.ids, off.state.knownCombos.ids)
        assertEquals(boxing, off.send(Msg.Timer.Start).model.timerRun!!.config)
    }

    @Test fun `unknown and duplicate ids or malformed custom moves cannot expand a selection`() {
        val bad = KnownCombos(listOf("bad", "jab", "jab"), listOf(listOf("unknown", "1")), enabled = true)
        val state = decodeState(encodeState(freshState().copy(knownCombos = bad)))!!
        assertEquals(KnownCombos(listOf("jab"), enabled = true), state.knownCombos)
        assertEquals(KnownCombos(), KnownCombos(listOf("missing"), enabled = true).validated())
        assertSame(boxing, KnownCombos().forSession(boxing))
        val tabata = DEFAULT_TIMERS.getValue(TimerMode.TABATA)
        assertSame(tabata, known.forSession(tabata))
    }
}
