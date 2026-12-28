package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.HistoryRange
import io.github.alexanderop.eisen.feature.progress.ui.entriesOf
import io.github.alexanderop.eisen.feature.workout.Workout
import java.time.LocalDate
import java.time.ZoneId
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.progress.ui.Entry
import io.github.alexanderop.eisen.feature.progress.ui.liftChange
import io.github.alexanderop.eisen.feature.workout.ExerciseLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StrengthTest {
    private val kg = WeightUnit.KG
    private fun bench(weight: Double, reps: Int, unit: WeightUnit = kg) =
        Entry(0, unit, ExerciseLog("bench", "Bench Press", Equipment.BARBELL, weight, 5, listOf(5, reps)), false)

    @Test fun `a failed attempt at a heavier weight is not a gain`() {
        val missed = bench(100.0, 4)
        val first = bench(80.0, 5)
        assertEquals("No completed lifts", liftChange(listOf(missed), kg).readings)
        assertNull(liftChange(listOf(first, missed), kg).difference)
        val change = liftChange(listOf(first, bench(90.0, 5), missed), kg)
        assertEquals("80 kg → 90 kg", change.readings)
        assertEquals("+10 kg", change.difference)
    }

    @Test fun `the comparison uses the current plate units and can decrease`() {
        val change = liftChange(listOf(bench(90.0, 5), bench(180.0, 5, WeightUnit.LB)), WeightUnit.LB)
        assertEquals("200 lb → 180 lb", change.readings)
        assertEquals("−20 lb", change.difference)
    }

    @Test fun `bodyweight changes compare total reps or the longest hold`() {
        fun body(timed: Boolean, vararg sets: Int) =
            Entry(0, kg, ExerciseLog("body", "Exercise", Equipment.BODYWEIGHT, 0.0, null, sets.toList(), timed), false)
        val holds = liftChange(listOf(body(true, 65, 90), body(true, 20, 25)), kg)
        assertEquals("1:30 → 25s", holds.readings)
        assertEquals("−1:05", holds.difference)
        val reps = liftChange(listOf(body(false, 4, 5), body(false, 5, 5)), kg)
        assertEquals("9 reps → 10 reps", reps.readings)
        assertEquals("+1 rep", reps.difference)
    }

    @Test fun `calendar month starts at local midnight even across daylight saving`() {
        val zone = ZoneId.of("Europe/Berlin")
        val end = LocalDate.of(2026, 4, 25)
        val now = end.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val start = end.minusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli()
        fun workout(id: String, time: Long) = Workout(id, "a", "A", kg, time, time + 60_000, listOf(bench(80.0, 5).log))
        val later = workout("now", now)
        val cutoff = workout("cutoff", start)
        val previous = workout("previous", start - 1)
        val future = workout("future", now + 1)
        val history = listOf(future, later, cutoff, previous)
        assertEquals(listOf(start, now), entriesOf(history, HistoryRange.MONTH, now, zone).map { it.time })
        assertEquals(listOf(start - 1, start, now), entriesOf(history, HistoryRange.THREE_MONTHS, now, zone).map { it.time })
    }
}
