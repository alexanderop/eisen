package io.github.alexanderop.eisen

import androidx.health.connect.client.records.ExerciseSessionRecord
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.feature.health.platform.activityFields
import io.github.alexanderop.eisen.feature.health.platform.importedSession
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneOffset

class HealthActivitiesTest {
    private val now = 1_800_000_000_000L
    private val mix = ActivityRoutine("Boxing mix", listOf(ActivityBlock("Boxing", 30), ActivityBlock("Jump rope", 15)))
    private val manual = ActivitySession("visit", now, mix)
    private val external = requireNotNull(importedSession(
        "eisen", "watch", "123", "Park run", ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
        now - 1_805_000, now, SportMetrics(heartRate = 148, distanceMeters = 5000),
    ))
    private fun available(writing: Boolean = false) =
        Step(Model(freshState(), health = HealthModel(enabled = writing, availability = HealthAvailability.AVAILABLE)))

    @Test fun `one record for one visit with actual live timestamps or a manual ending at log time`() {
        val fields = requireNotNull(activityFields(manual, ZoneOffset.UTC))
        assertEquals(ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT, fields.exerciseType)
        assertEquals("Boxing · 30 min\nJump rope · 15 min", fields.notes)
        assertEquals(now - 45 * 60_000, fields.start.toEpochMilli())
        assertEquals(now, fields.end.toEpochMilli())
        val live = manual.copy(startedAt = now - 4_000_000, finishedAt = now - 1000)
        val actual = requireNotNull(activityFields(live, ZoneOffset.UTC))
        assertEquals(live.startedAt, actual.start.toEpochMilli())
        assertEquals(live.finishedAt, actual.end.toEpochMilli())
        assertNull(activityFields(live.copy(startedAt = now), ZoneOffset.UTC))
        assertNull(activityFields(external, ZoneOffset.UTC))
        assertNull(importedSession("eisen", "eisen", "id", "Own", 0, 0, 1000, SportMetrics()))
        assertNull(importedSession("eisen", "watch", "id", "Bad", 0, 0, Long.MAX_VALUE, SportMetrics()))
    }

    @Test fun `indoor cycling is a stationary ride in Health Connect, both ways`() {
        val ride = ActivitySession("ride", now, ActivityRoutine("Indoor cycling", listOf(ActivityBlock("Indoor cycling", 45))))
        assertEquals(ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY, requireNotNull(activityFields(ride, ZoneOffset.UTC)).exerciseType)
        val read = requireNotNull(importedSession(
            "eisen", "watch", "9", null, ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY, now - 2_700_000, now, SportMetrics(),
        ))
        assertEquals("Indoor cycling", read.routine.blocks.single().sport)
    }

    @Test fun `writes follow only local records across individual saves, deletes, backups and sync past`() {
        val state = freshState().copy(activitySessions = listOf(external, manual))
        val expected = listOf(Cmd.Health(HealthJob.Upsert(emptyList(), activities = listOf(manual))))
        assertEquals(expected, healthFollows(freshState(), state))
        assertEquals(listOf(Cmd.Health(HealthJob.Delete(listOf("activity:visit")))), healthFollows(state, freshState()))
        val step = Step(Model(state, health = HealthModel(enabled = true)))
        assertEquals(listOf(Cmd.Health(HealthJob.SyncPast(emptyList(), activities = listOf(manual)))), step.send(Msg.Health.SyncPast).cmds)
        val deleted = step.send(Msg.Activities.Delete(external.id))
        assertFalse(deleted.cmds.any { it is Cmd.Health })
        val recovered = deleted.send(Msg.Activities.UndoDelete)
        assertEquals(state.activitySessions, recovered.state.activitySessions)
        assertEquals(recovered.model, recovered.send(Msg.Activities.UndoDelete).model)
        val newer = external.copy(loggedAt = external.loggedAt + 1)
        val changed = Step(deleted.model.copy(state = deleted.state.copy(activitySessions = listOf(newer))))
        assertEquals(listOf(newer), changed.send(Msg.Activities.UndoDelete).state.activitySessions)
        val restored = available(true).send(Msg.Data.Import(encodeState(state)))
        assertFalse(restored.model.health.enabled)
        assertTrue(Cmd.SaveHealthEnabled(false) in restored.cmds)
        assertTrue(restored.cmds.none { it is Cmd.Health })
    }

    @Test fun `a restored session needs a coherent source identity and timeline`() {
        val live = manual.copy(id = "live", startedAt = now, finishedAt = now + 60_000)
        val trusted = freshState().copy(activitySessions = listOf(manual, live, external))
        val invalid = listOf(
            external.copy(id = "hc:watch:wrong-origin", origin = "other"),
            external.copy(id = "hc:watch:no-origin", origin = null),
            external.copy(id = "hc:watch:inverted", finishedAt = external.loggedAt - 1),
            external.copy(id = "hc:watch:bad-day", loggedAt = now),
            external.copy(id = "hc:watch:bad-duration", finishedAt = now + 5_000),
            external.copy(id = "hc:watch:orphan", startedAt = null),
            external.copy(id = "hc:watch:", origin = "watch"),
            external.copy(id = "hc:watch app:spaces", origin = "watch app"),
            external.copy(id = "hc:watch:spoof", routineSource = "Planned run"),
            manual.copy(id = "orphan", startedAt = now),
            manual.copy(id = "extreme", loggedAt = Long.MAX_VALUE),
        )
        val backup = encodeState(trusted.copy(activitySessions = invalid + trusted.activitySessions))
        assertEquals(trusted, decodeState(backup))
    }

    @Test fun `reads are separate from writes and late imports never overwrite reset or restored data`() {
        assertIgnored(stepOf(), Msg.Health.ImportWorkouts)
        val request = available(true).send(Msg.Health.ImportWorkouts, now, "read")
        assertEquals(listOf(Cmd.Health(HealthJob.ReadWorkouts("read", now, true))), request.cmds)
        assertIgnored(request, Msg.Health.ImportWorkouts)
        assertEquals(listOf(UiEvent.RequestImportPermission("read")), request.send(Msg.Health.AskToImport("read")).uiEvents)
        assertEquals(listOf(Cmd.Health(HealthJob.ReadWorkouts("read", now, false))), request.send(Msg.Health.ImportPermission("read", true), now).cmds)
        val denied = request.send(Msg.Health.ImportPermission("read", false))
        assertTrue(denied.model.health.enabled)
        assertNull(denied.model.health.importId)
        val answer = Msg.Health.Imported("read", listOf(external))
        assertIgnored(denied, answer)
        assertIgnored(request.send(Msg.Data.Reset), answer)
        assertIgnored(request.send(Msg.Data.Import(encodeState(freshState()))), answer)
    }

    @Test fun `multiple sources, repeated imports and partial watch recordings do not inflate totals`() {
        val partial = requireNotNull(importedSession(
            "eisen", "tracker", "other", "Short run", ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
            now - 600_000, now, SportMetrics(),
        ))
        val message = Msg.Health.Imported("read", listOf(partial, external, external))
        fun import(step: Step) = step.send(Msg.Health.ImportWorkouts, now, "read").send(message, now)
        val first = import(available(true))
        assertEquals(listOf(external), first.state.activitySessions)
        assertFalse(first.cmds.any { it is Cmd.Health })
        assertEquals(first.state, decodeState(encodeState(first.state)))
        assertEquals(first.state, import(first).state)
        assertEquals(mapOf("Running" to 1805L), trainingSeconds(first.state, now))
        val metrics = first.state.activitySessions.single().routine.blocks.single().metrics
        assertEquals(148, metrics.heartRate)
        assertEquals(5000, metrics.distanceMeters)
        val manualState = freshState().copy(activitySessions = listOf(manual))
        val known = Step(available().model.copy(state = manualState))
        assertEquals(manualState, import(known).state)
    }
}
