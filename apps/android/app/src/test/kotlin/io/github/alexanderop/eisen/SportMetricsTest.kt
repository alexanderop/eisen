package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Msg.Activities
import io.github.alexanderop.eisen.app.elm.activityChoices
import io.github.alexanderop.eisen.app.elm.trainingSeconds
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test

class SportMetricsTest {
    @Test fun `rates follow the corrected distance and precise time with units for the sport`() {
        val run = ActivityBlock("Running", 25, SportMetrics(distanceMeters = 5000))
        assertEquals("5 km · 5:00 / km", run.metricSummary())
        assertEquals("4:59 / km", run.copy(seconds = 1495).rateText())
        assertEquals("12 km/h", run.copy(sport = "Bike").rateText())
        assertEquals("2:30 / 100 m", run.copy(sport = "Swimming", metrics = SportMetrics(distanceMeters = 1000)).rateText())
        assertNull(run.copy(metrics = SportMetrics()).rateText())
        assertEquals("Squat · 8 × 82.5kg", StrengthSet("Squat", 8, 82500).summary(WeightUnit.KG))
    }

    @Test fun `templates and recent choices keep tracking preferences and discard observations`() {
        val fields = setOf(SportField.EFFORT, SportField.ROUNDS)
        val block = ActivityBlock("Climbing", 5, SportMetrics(rounds = 3, effort = 8, notes = "Blue route"),
            TrainingMode.STOPWATCH, seconds = 266, fields = fields)
        val entered = stepOf().send(Activities.Open).send(Activities.Put(0, block))
        val saved = entered.send(Activities.Save("Boulder"))
        val state = requireNotNull(decodeState(encodeState(saved.state)))
        val expected = ActivityBlock("Climbing", 5, mode = TrainingMode.STOPWATCH, fields = fields)
        assertEquals(block, state.activitySessions.single().routine.blocks.single())
        assertEquals(266L, trainingSeconds(state, LATER)["Climbing"])
        assertEquals(expected, state.activityRoutines.single().blocks.single())
        assertEquals(expected, activityChoices(state).recent.single())
        assertEquals(expected, saved.send(Activities.Repeat("w2")).model.activityDraft?.blocks?.single())
    }

    @Test fun `all metric limits apply at entry and backup boundaries`() {
        val open = stepOf().send(Activities.Open)
        val block = ActivityBlock("Run", 10)
        val bad = listOf(
            SportMetrics(heartRate = 301), SportMetrics(effort = 0), SportMetrics(distanceMeters = -1),
            SportMetrics(sets = listOf(StrengthSet("Squat", 0))), SportMetrics(notes = "a".repeat(501)),
        )
        for (metrics in bad) {
            val invalid = block.copy(metrics = metrics)
            assertIgnored(open, Activities.Put(0, invalid))
            val backup = open.state.copy(activityRoutines = listOf(ActivityRoutine("Bad", listOf(invalid))))
            assertTrue(requireNotNull(decodeState(encodeState(backup))).activityRoutines.isEmpty())
        }
        assertIgnored(open, Activities.Put(0, block.copy(seconds = Int.MAX_VALUE)))
        val planned = open.send(Activities.Put(0, block)).send(Activities.Save("Future", routineOnly = true))
        assertTrue(planned.state.activitySessions.isEmpty())
        assertEquals("Future", planned.state.activityRoutines.single().name)
    }
}
