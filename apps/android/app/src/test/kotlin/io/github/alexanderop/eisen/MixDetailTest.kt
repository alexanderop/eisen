package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.feature.food.FoodEntry
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class MixDetailTest {
    private val today = LocalDate.of(2026, 12, 19)

    private fun days(count: Int, slices: (Int) -> List<Slice>) =
        (0 until count).map { today.minusDays(count - 1L - it) to slices(it) }

    private fun mix(count: Int, slices: (Int) -> List<Slice>): CardMix {
        val daily = days(count, slices)
        return CardMix(count, daily.flatMap { it.second }, daily)
    }

    private fun card(mix: CardMix, food: Boolean = false) = ProgressCard(
        if (food) "protein-sources" else "training-mix", "Mix", if (food) CardGroup.FOOD else CardGroup.ACTIVITY,
        if (food) "g" else "min", "", emptyList(), mix = mix,
    )

    @Test fun trainingFillsFourWeeksOldestFirstAndGroupsSmallSportsAsOther() {
        val sports = listOf("Strength", "Running", "Cycling", "Rowing", "Swimming")
        val training = mix(28) { day -> if (day % 7 == 6) emptyList() else listOf(Slice(sports[day % 5], 10.0 + day % 5)) }
        val buckets = training.buckets()
        assertEquals(4, buckets.size)
        assertEquals(today.minusDays(27), buckets.first().start)
        assertEquals(today, buckets.last().end)
        assertTrue(training.grouped)
        assertEquals("Other", training.slices.last().label)
        assertEquals(training.slices.map { it.value }, training.slices.indices.map { i -> buckets.sumOf { it.values[i] } })
        assertEquals(training.total, buckets.sumOf { it.total() }, 1e-9)
        assertEquals(training.others.map { it.label }.toSet(), setOf("Rowing", "Strength"))
    }

    @Test fun aPickedSliceShowsOnlyItsOwnTime() {
        val training = mix(28) { listOf(Slice("Running", 20.0), Slice("strength ", 40.0)) }
        val week = training.buckets().last()
        assertEquals(listOf("strength ", "Running"), training.slices.map { it.label })
        assertEquals(280.0, week.total(0), 1e-9)
        assertEquals(140.0, week.total(1), 1e-9)
        assertEquals(420.0, week.total(), 1e-9)
        assertEquals("Mon", MixBucket(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 14), emptyList(), true).label())
        assertEquals("Nov 22", training.buckets().first().label())
        assertEquals("Nov 22 – Dec 19", training.range())
    }

    @Test fun aSportCalledOtherIsNotAGroup() {
        val training = mix(28) { listOf(Slice("Other", 5.0), Slice("Running", 10.0)) }
        assertFalse(training.grouped)
        assertTrue(training.others.isEmpty())
    }

    @Test fun proteinUsesSevenDaysAndKeepsGapsApartFromZeroes() {
        val protein = mix(7) { day ->
            when (day) {
                1 -> emptyList()
                2 -> listOf(Slice("Apple", 0.0))
                else -> listOf(Slice("Egg", 12.0), Slice("Skyr", 20.0))
            }
        }
        val buckets = protein.buckets()
        assertEquals(7, buckets.size)
        assertTrue(buckets.all { it.start == it.end })
        assertFalse(buckets[1].logged)
        assertTrue(buckets[2].logged)
        assertEquals(0.0, buckets[2].total(), 0.0)
        assertEquals(protein.total, buckets.sumOf { it.total() }, 1e-9)
    }

    @Test fun noDaysMeansNoBars() {
        assertTrue(CardMix(28, emptyList()).buckets().isEmpty())
        assertNull(CardMix(28, emptyList()).range())
    }

    @Test fun aTapFindsTheSliceClockwiseFromTwelve() {
        val shares = listOf(.5, .25, .25)
        assertEquals(0, sliceAt(shares, 10.0))
        assertEquals(1, sliceAt(shares, 200.0))
        assertEquals(2, sliceAt(shares, 300.0))
        assertEquals(2, sliceAt(shares, -10.0))
        assertEquals(0, sliceAt(shares, 360.0))
        assertEquals(1, sliceAt(listOf(0.0, 1.0), 0.0))
        assertNull(sliceAt(listOf(0.0, 0.0), 90.0))
    }

    @Test fun minutesReadAsHoursAndGramsKeepTheirUnit() {
        val training = mix(28) { listOf(Slice("Running", 1.0)) }
        assertEquals("<1 min", mixAmount(card(training), 0.25))
        assertEquals("45 min", mixAmount(card(training), 45.0))
        assertEquals("1 h", mixAmount(card(training), 60.0))
        assertEquals("10 h 5 min", mixAmount(card(training), 605.2))
        assertEquals("1 sport", mixWords(card(training), training).count)
        val protein = mix(7) { listOf(Slice("Egg", 12.5)) }
        assertEquals("12.5 g", mixAmount(card(protein, food = true), 12.5))
        assertEquals("by day", "by " + mixWords(card(protein, food = true), protein).per)
    }

    @Test fun theProteinCardBucketsTheDiaryByDayEndingToday() {
        val zone = ZoneId.of("Europe/Berlin")
        val now = ZonedDateTime.of(2026, 11, 25, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val model = Model(freshState(), now = now, zone = zone)
        val log = listOf("2026-11-25" to "Egg", "2026-11-23" to "Skyr", "2026-11-23" to "Tofu", "2026-11-10" to "Old")
            .mapIndexed { i, (day, name) -> FoodEntry("$i", name = name, kcal = 100, protein = 10.0, at = now, day = day) }
        val mix = checkNotNull(progressCards(model.copy(state = model.state.copy(foodLog = log))).byKey.getValue("protein-sources").mix)
        val buckets = mix.buckets()
        assertEquals(LocalDate.of(2026, 11, 19), buckets.first().start)
        assertEquals(LocalDate.of(2026, 11, 25), buckets.last().end)
        assertEquals(listOf(false, false, false, false, true, false, true), buckets.map { it.logged })
        assertEquals(mix.total, buckets.sumOf { it.total() }, 1e-9)
    }
}
