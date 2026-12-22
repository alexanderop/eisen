package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.elm.Msg.HeartRate
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.workout.ActivityBlock
import org.junit.Assert.*
import org.junit.Test

class HeartTest {
    private val select = HeartRate.Select(Monitor("AA:BB:CC:DD:EE:FF", "Strap"))

    @Test fun measurementFlags() {
        assertEquals(180, heartBpm(byteArrayOf(0, -76)))
        assertEquals(260, heartBpm(byteArrayOf(7, 4, 1)))
        assertEquals(145, heartBpm(byteArrayOf(22, -111, 1, 2)))
        assertNull(heartBpm(byteArrayOf(1, 4)))
        assertNull(heartBpm(byteArrayOf(4, 100)))
        assertNull(heartBpm(byteArrayOf(0, 0)))
        assertNull(heartBpm(byteArrayOf(1, 45, 1)))
    }

    @Test fun recoveryRequiresContinuousRest() {
        val trace = (0L..60L).fold(HeartTrace(200)) { prev, i -> prev.append(i, 180 - i.toInt(), i > 0) }
        assertEquals(60, trace.recovery())
        assertNull(trace.copy(points = trace.points.filter { it.second != 45 }).recovery())
        assertEquals(150, trace.average)
        assertEquals(1, trace.zoneSeconds()[5])
        assertSame(trace, trace.append(60, 200, false))
    }

    @Test fun strengthRecordsSurviveBackupWithoutMonitorIdentity() {
        val saved = started().send(select).send(HeartRate.Reading(138))
            .send(WorkoutEvent.TapSet(0, 0)).send(WorkoutEvent.RequestFinish).send(WorkoutEvent.Confirm)
        val json = encodeState(saved.state)
        assertFalse(json.contains("AA:BB"))
        assertEquals(138, decodeState(json)?.history?.single()?.heart?.peak)
        assertNull(saved.model.heart.bpm)
        assertIgnored(saved, HeartRate.Reading(110))
    }

    @Test fun checkpointDoesNotInvalidateUndo() {
        var step = started().send(select).send(WorkoutEvent.TapSet(0, 0))
        for (i in 1..14) step = step.send(HeartRate.Reading(120), LATER + i * 1000)
        val cleared = step.send(Msg.WorkoutScreen.ClearSet(step.workout.exercises.first().id, 0), LATER + 14500)
        val undo = cleared.uiEvents.filterIsInstance<UiEvent.Snackbar>().single { it.tag == "clear-set" }
        val checkpoint = cleared.send(HeartRate.Reading(125), LATER + 15000)
        val restored = checkpoint.send(requireNotNull(undo.onAction), LATER + 16000)
        assertEquals(step.workout.exercises.first().sets, restored.workout.exercises.first().sets)
        assertEquals(15, restored.workout.heart?.points?.size)
    }

    @Test fun liveReviewKeepsSamplesAndExcludesPause() {
        val saved = stepOf().send(select).send(Msg.Activities.Open)
            .send(Msg.Activities.Put(0, ActivityBlock("Running", 5))).send(Msg.Live.Start)
            .send(HeartRate.Reading(120), LATER + 1000).send(Msg.Live.Pause, LATER + 2000)
            .send(HeartRate.Reading(190), LATER + 3000).send(Msg.Live.Resume, LATER + 4000)
            .send(HeartRate.Reading(140), LATER + 5000).send(Msg.Live.Finish, LATER + 70000)
            .send(Msg.Activities.Save(), LATER + 71000)
        assertEquals(130, saved.state.activitySessions.single().heart?.average)
        assertNull(saved.model.heart.activity)
    }
}
