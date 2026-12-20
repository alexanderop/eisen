package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PersonalCardsTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val day = LocalDate.of(2026, 11, 25)
    private val now = day.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
    private val model = Model(freshState(WeightUnit.KG), now = now, zone = zone)
    private val bench = ExerciseLog("bench", "Bench Press", Equipment.BARBELL, 90.0, 5, listOf(5))

    private fun workout(id: String, ago: Long, vararg logs: ExerciseLog) =
        Workout(id, id, id, WeightUnit.KG, now - ago, now - ago + 1, logs.toList())

    @Test fun daysDriveRankingAndPortionsStillCountTowardTotals() {
        fun food(id: String?, ago: Long, name: String = "Sample") = FoodEntry("entry", id, name, 100.0,
            kcal = 150, protein = 10.5, at = now, day = day.minusDays(ago).toString())
        val items = listOf(food("a", 27), food("a", 2, "Renamed"), food("b", 0), food("b", 0), food("b", 0),
            food("c", 1), food("d", 3), food("e", 4), food("f", 5), food("f", 28), food("f", -1), food(null, 0))
        val top = topFoods(items.reversed(), day).foods
        assertEquals(listOf("a", "b", "c", "d", "e"), top.map { it.id })
        assertEquals("Renamed", top.first().name)
        assertEquals(2, top.first().days)
        assertEquals(1, top[1].days)
        assertEquals(3, top[1].logs)
        assertEquals(450L, top[1].kcal)
        assertEquals(31.5, top[1].protein, 0.0)
    }

    @Test fun rotationExtendsTheSameRankingToTenWithoutPaddingShortDiaries() {
        val entries = (0..11).map { index ->
            FoodEntry("entry$index", "food$index", "Dish $index", 100.0,
                kcal = 150, at = now, day = day.minusDays(index.toLong()).toString())
        }
        fun rotation(log: List<FoodEntry>) = foodRotation(model.copy(state = model.state.copy(foodLog = log)))
        assertEquals((0..9).map { "food$it" }, rotation(entries.reversed()).map { it.id })
        assertEquals(topFoods(entries, day).foods, rotation(entries).take(5))
        assertEquals(1, rotation(entries.take(1)).size)
        assertTrue(rotation(emptyList()).isEmpty())
    }

    @Test fun estimatesUseBestEligibleSetOfEachWorkoutAndSeparateActualRecords() {
        val history = listOf(
            workout("B", 10, bench.copy(weight = 100.0, sets = listOf(1))),
            workout("A", 20, bench.copy(sets = listOf(5, 0, null, 11), setWeights = listOf(96.0, 210.0, 195.0, 75.0)), bench),
            workout("C", 10, bench.copy(weight = 50.0, sets = listOf(10))),
            workout("future", -1, bench.copy(weight = 170.0)),
            workout("hold", 100, bench.copy(timed = true)),
            workout("zero", 50, bench.copy(weight = 0.0)),
            workout("bodyweight", 40, bench.copy(equipment = Equipment.BODYWEIGHT)),
            workout("machine", 30, bench.copy(id = "hackSquat")),
        )
        val cards = progressCards(model.copy(state = model.state.copy(history = history))).byKey
        val max = cards.getValue("1rm:bench").insight as MaxHistory
        assertEquals(listOf("A", "B", "C"), max.sessions.map { it.workout })
        assertEquals(listOf("112 kg", "100 kg", "66.7 kg"), max.sessions.map { it.estimatedWeight })
        val reps = cards.getValue("rep-records:bench").insight as RepRecords
        assertEquals(listOf(1, 5, 10, 11), reps.records.map { it.reps })
        val big = cards.getValue("big-three").insight as BigThree
        assertEquals(1, big.logged)
        assertNull(big.lifts.first().heaviest)
        assertEquals("100 kg × 1", big.lifts[1].heaviest?.set)
        assertEquals("96 kg × 5", big.lifts[1].bestEstimate?.set)
        assertFalse("1rm:pullups" in cards)
    }

    @Test fun manualAndPoundWorkoutsShareTheChartAndOlderRecordsStayVisible() {
        val activity = ActivitySession("manual", now, ActivityRoutine("Gym", listOf(ActivityBlock("Strength", 15,
            SportMetrics(sets = listOf(StrengthSet(" bench press ", 6, 80000), StrengthSet("Bench Press", 1)))))))
        val history = (2L..9L).map { workout("W$it", it, bench) } +
            workout("First", 100, bench.copy(weight = 250.0, sets = listOf(1))).copy(unit = WeightUnit.LB)
        val cards = progressCards(model.copy(state = model.state.copy(history = history, activitySessions = listOf(activity))))
        val max = cards.byKey.getValue("1rm:bench").insight as MaxHistory
        assertEquals(8, max.sessions.size)
        assertEquals("Gym", max.sessions.last().workout)
        assertEquals("96 kg", max.headline)
        assertEquals("113.4 kg", max.best?.estimatedWeight)
        assertEquals("First", max.best?.workout)
        val results = cards.catalog("bench one rep max", CardShelf.CHARTS, false)
        assertTrue(results.groups.values.flatten().any { it.card.key == "1rm:bench" })
    }
}
