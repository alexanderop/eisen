package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class StepsTrackingTest {
    private val now = Instant.parse("2026-11-25T13:00:00Z").toEpochMilli()
    private val day = "2026-11-25"
    private val available = Step(Model(freshState(), now = now, health = HealthModel(availability = HealthAvailability.AVAILABLE)))

    @Test fun dailyTotalsReplaceAndZeroIsDifferentFromMissing() {
        val logged = available.send(Msg.Steps.Log(day, 5000), now)
            .send(Msg.Steps.Log(day, 7000), now)
            .send(Msg.Steps.Log("2026-11-24", 0), now)
            .send(Msg.Steps.Goal(8000), now)
        val cards = progressCards(logged.model)
        assertTrue(cards.pinned.isEmpty())
        val steps = cards.byKey.getValue("steps")
        assertEquals(8000, steps.goal)
        assertEquals("7,000 steps today", steps.caption)
        assertEquals(listOf(null, 0.0, 7000.0), steps.points.takeLast(3).map { it.value })
        val restored = requireNotNull(decodeState(backupJson(logged.state)))
        assertEquals(logged.state.dailySteps, restored.dailySteps)
        assertEquals(8000, restored.stepGoal)
        val cleared = logged.send(Msg.Steps.Log(day, null), now).send(Msg.Steps.Goal(null), now)
        assertNull(cleared.model.stepTotal(day))
        assertNull(cleared.state.stepGoal)
    }

    @Test fun invalidDatesAndCountsAreRejectedOnEditAndRestore() {
        val invalid = mapOf("2026-02-29" to 10, "bad" to 5, "2026-11-24" to -1, day to MAX_DAILY_STEPS + 1)
        for ((key, count) in invalid + ("2026-11-26" to 42)) {
            assertEquals(available.state, available.send(Msg.Steps.Log(key, count), now).state)
        }
        assertIgnored(available, Msg.Steps.Goal(0))
        val bad = freshState().copy(dailySteps = invalid, stepGoal = -1)
        val cleaned = requireNotNull(decodeState(encodeState(bad)))
        assertTrue(cleaned.dailySteps.isEmpty())
        assertNull(cleaned.stepGoal)
    }

    @Test fun localMidnightMovesTheTotalToYesterday() {
        val zone = ZoneId.of("Europe/Berlin")
        val then = Instant.parse("2026-11-25T23:01:00Z").toEpochMilli()
        val previous = available.send(Msg.Steps.Log(day, 1), now)
        val next = update(Msg.App.Foreground(false), previous.model, Env(then, zone = zone) { "id" }).first
        val card = stepCard(next)
        assertEquals(listOf(1.0, null), card.points.takeLast(2).map { it.value })
        assertEquals("1 step", card.reading(1.0))
    }

    @Test fun onlyOptedInReadsRunAndManualTotalsOverrideWithoutCopyingSensorData() {
        assertIgnored(stepOf(), Msg.Steps.Connect)
        assertIgnored(available, Msg.Steps.Refresh)
        val request = available.send(Msg.Steps.Connect, now, "read")
        assertEquals(listOf(UiEvent.RequestStepsPermission("read")), request.uiEvents)
        assertIgnored(request, Msg.Steps.Connect)
        val granted = request.send(Msg.Steps.Permission("read", true), now)
        assertEquals(listOf(Cmd.Health(HealthJob.ReadSteps("read", LocalDateTime.parse("2026-11-25T13:00")))), granted.cmds)
        val values = mapOf(day to 4050, "2026-11-26" to 10, "2026-10-28" to 80, "2026-11-24" to -1)
        val synced = granted.send(Msg.Steps.Read("read", values), now)
        assertEquals(listOf(Cmd.SaveStepsEnabled(true)), synced.cmds)
        assertFalse(synced.model.health.enabled)
        assertEquals(mapOf(day to 4050), synced.model.health.steps.totals)
        assertEquals(available.state, synced.state)
        val manual = synced.send(Msg.Steps.Log(day, 5000), now)
        assertEquals(5000, manual.model.stepTotal(day))
        val deleted = manual.send(Msg.Steps.Log(day, null), now)
        assertEquals(4050, deleted.model.stepTotal(day))
        val restored = deleted.send(Msg.Steps.UndoDelete, now)
        assertEquals(5000, restored.model.stepTotal(day))
        assertEquals(synced.model.health.steps, restored.model.health.steps)
        assertEquals(restored.model, restored.send(Msg.Steps.UndoDelete, now).model)
        val newer = deleted.send(Msg.Steps.Log(day, 6000), now)
        assertEquals(6000, newer.send(Msg.Steps.UndoDelete, now).model.stepTotal(day))
        val stopped = manual.send(Msg.Steps.Disconnect, now)
        assertEquals(5000, stopped.model.stepTotal(day))
        assertTrue(stopped.model.health.steps.totals.isEmpty())
        assertEquals(listOf(Cmd.SaveStepsEnabled(false)), stopped.cmds)
    }

    @Test fun foregroundRefreshHandlesFailureRevocationAndLateResults() {
        val flags = Flags(freshState(), null, true, Notifications(false, false), now, stepsEnabled = true)
        val started = Step(init(flags).first).send(Msg.App.Foreground(false), now, "new")
        assertTrue(started.cmds.any { it is Cmd.Health && it.job is HealthJob.ReadSteps })
        val reply = Msg.Steps.Read("new", mapOf(day to 1000))
        assertIgnored(started.send(Msg.Steps.Disconnect, now), reply)
        assertIgnored(started.send(Msg.Data.Reset, now), reply)
        assertIgnored(started.send(Msg.Data.Import(encodeState(freshState())), now), reply)
        val denied = started.send(Msg.Steps.Permission("new", false), now)
        assertFalse(denied.model.health.steps.enabled)
        assertTrue(denied.model.health.enabled)
        assertIgnored(denied, reply)
        val failed = started.send(Msg.Steps.Read("new", null), now)
        assertNotNull(failed.model.health.steps.notice)
        assertNull(failed.model.health.steps.request)
        assertTrue(failed.model.health.steps.enabled)
    }
}
