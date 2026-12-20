package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.share.*
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.assertEquals
import org.junit.Test

class SetWeightsTest {
    private val bench = ExerciseLog("bench", "Bench Press", Equipment.BARBELL, 80.0, 5, listOf(5, 5, 5))
    private val kg = WeightUnit.KG

    @Test fun exceedingTheTargetEarnsTheSameProgressionAsMeetingIt() {
        val plan = mapOf("bench" to ExerciseProgress(80.0, 0, 2.5))
        val extra = bench.copy(sets = listOf(6, 5, 8))
        val expected = applyProgression(plan, workout(bench), 20.0)
        val actual = applyProgression(plan, workout(extra), 20.0)
        assertEquals(expected.progress, actual.progress)
        assertEquals(expected.changes, actual.changes)
    }
    private fun workout(log: ExerciseLog) = Workout("a", "b", "Workout A", kg, 0, 60_000, listOf(log))

    @Test fun changingTheTargetFreezesPastSetsAndClearingOneRemovesItsOverride() {
        val first = bench.copy(sets = listOf(5, 5, null)).withSetWeight(0, 75.0)
        val changed = first.withWorkingWeight(82.5, keepLogged = true)
        assertEquals(listOf(75.0, 80.0, 82.5), changed.sets.indices.map(changed::weightAt))
        val cleared = withReps(withReps(changed, 0, null), 1, null)
        assertEquals(emptyList<Double?>(), cleared.setWeights)
        assertEquals(82.5, withReps(cleared, 1, 5).weightAt(1), 0.0)
    }

    @Test fun mixedLoadsShareInOrderAndCountTheActualVolume() {
        val log = bench.withSetWeight(1, 70.0).copy(rir = listOf(2, 1, 0))
        val shared = toShared(workout(log))
        assertEquals(listOf(80.0, 70.0, 80.0), shared.exercises.map { it.weight })
        assertEquals(listOf(2, 1, 0), log.loadRuns().map { rirOf(it, 0) })
        assertEquals(SharedStats(1150.0, 3, 15), sharedStats(shared))
        assertEquals(shared, decodeShared(encodeShared(shared)))
    }

    @Test fun onlyTheWeightCompletedAcrossAllSetsGetsTheRecordBadge() {
        val log = bench.withSetWeight(1, 70.0)
        val rows = toShared(workout(log), setOf("bench")).exercises
        assertEquals(listOf(70.0), rows.filter { it.record }.map { it.weight })
    }

    @Test fun aLighterSetCannotEarnAHeavierRecordOrAdvanceThePlan() {
        val log = bench.withSetWeight(2, 70.0)
        val plan = mapOf("bench" to ExerciseProgress(80.0, 0, 2.5))
        assertEquals(70.0, recordValue(log, kg))
        val result = applyProgression(plan, workout(log), 20.0)
        assertEquals(plan, result.progress)
        assertEquals(ChangeKind.REPEAT, result.changes.single().kind)
    }
}
