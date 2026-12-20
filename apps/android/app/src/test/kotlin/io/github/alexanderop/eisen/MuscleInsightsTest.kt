package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.progress.*
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class MuscleInsightsTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val date = LocalDate.of(2026, 11, 25)
    private fun time(ago: Int) = date.minusDays(ago.toLong()).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
    private val base = Model(freshState(WeightUnit.KG), now = time(0), zone = zone)
    private fun session(day: Int, id: String, load: Double = 100.0, reps: List<Int?> = listOf(1), ratings: List<Int?> = emptyList()): Workout {
        val exercise = requireNotNull(catalogExercise(id))
        val log = ExerciseLog(id, exercise.name, exercise.equipment, load, 5, reps, rir = ratings)
        return Workout("$id$day", id, id, WeightUnit.KG, time(day), time(day), listOf(log))
    }
    private fun cards(vararg sessions: Workout, reference: String? = null, period: MusclePeriod = base.musclePeriod) =
        progressCards(base.copy(musclePeriod = period, state = base.state.copy(history = sessions.toList(), strengthReference = reference))).byKey

    @Test fun everyStrengthExerciseHasAUniquePrimaryAndNoDuplicateCredit() {
        for (exercise in CATALOG.filter { it.group != "Conditioning" }) {
            val use = requireNotNull(muscleUse(exercise.id)) { exercise.name }
            assertFalse(use.primary in use.assisting)
            assertEquals(use.assisting.distinct(), use.assisting)
        }
    }

    @Test fun aCalfRaiseDoesNotTrainTheWholeLegAndMissingEffortIsNotZero() {
        val data = cards(session(0, "calfRaise"), session(2, "bench", reps = listOf(5, 5, null, 5), ratings = listOf(0, 4, 1, null)),
            session(7, "legCurl"), session(-1, "squat"), period = MusclePeriod.WEEK)
        val sets = data.getValue("muscle-sets").insight as MuscleSets
        val rows = sets.report.rows.associateBy { it.muscle }
        assertEquals(4, sets.groups.sumOf { it.sets })
        assertEquals(1, rows.getValue(Muscle.CALVES).direct)
        assertNull(rows.getValue(Muscle.QUADS).ago)
        assertEquals(7L, rows.getValue(Muscle.HAMSTRINGS).ago)
        assertEquals(1.5, rows.getValue(Muscle.TRICEPS).sets, 0.0)
        assertEquals(2, rows.getValue(Muscle.CHEST).rated)
        assertEquals(1, rows.getValue(Muscle.CHEST).hard)
        assertNull(sets.report.heat(MapMode.EFFORT)["Triceps"])
        assertEquals(MapMode.SETS, sets.report.defaultMode)
        assertTrue(sets.report.heat(MapMode.USUAL).values.all { it == null })
    }

    @Test fun musclePeriodsIncludeTodayAndExcludeTheFirstDayOutsideTheRange() {
        for (period in MusclePeriod.entries) {
            val days = period.days.toInt()
            val sessions = listOf(-1, 0, days - 1, days, days + 27).map { session(it, "bench", ratings = listOf(1)) }
            val sets = cards(*sessions.toTypedArray(), period = period).getValue("muscle-sets").insight as MuscleSets
            assertEquals(2, sets.groups.sumOf { it.sets })
            val chest = sets.report.rows.first { it.muscle == Muscle.CHEST }
            assertEquals(2, chest.direct)
            assertEquals(2, chest.hard)
            assertEquals(listOf("Bench Press · 2 sets"), chest.sources)
            assertEquals(1.0, sets.report.rows.first { it.muscle == Muscle.TRICEPS }.sets, 0.0)
            assertEquals(0.5, chest.usual)
            assertEquals(14.0 / days, chest.weeklySets, 0.0001)
            assertEquals(28f / days, chest.ratio ?: 0f, 0.0001f)
        }
    }

    @Test fun longerRangesDistinguishMusclesWithMoreThanSixHardSets() {
        val history = (0..11).map { session(it, "bench", ratings = listOf(1)) } +
            (0..7).map { session(it, "squat", ratings = listOf(2)) }
        val report = (cards(*history.toTypedArray()).getValue("muscle-sets").insight as MuscleSets).report
        assertEquals(12, report.hardScale)
        assertEquals(1f, report.heat(MapMode.EFFORT)["Chest"])
        assertEquals(8f / 12, report.heat(MapMode.EFFORT)["Quads"])
    }

    @Test fun previousFourFullWeeksExcludeCurrentWeekAndUseLocalCalendarDays() {
        val sessions = listOf(0, 6, 7, 14, 21, 28, 34, 35).map { session(it, "bench") }
        val report = (cards(*sessions.toTypedArray(), period = MusclePeriod.WEEK).getValue("muscle-sets").insight as MuscleSets).report
        val chest = report.rows.first { it.muscle == Muscle.CHEST }
        assertEquals(1.25, chest.usual)
        assertEquals(2, chest.direct)
        assertEquals(1f, report.heat(MapMode.USUAL)["Chest"])
        assertEquals(0.625, report.rows.first { it.muscle == Muscle.TRICEPS }.usual)
    }

    @Test fun machineImprovementStaysPersonalAndUsesTheSameExerciseAcrossUnits() {
        val data = cards(session(0, "legPress", 110.0), session(28, "legPress", 220.462).copy(unit = WeightUnit.LB),
            session(56, "legPress", 500.0), session(1, "legPress", 200.0, listOf(11)), session(-1, "squat"), reference = "M13")
        val profile = data.getValue("strength-profile").insight as StrengthProfile
        assertEquals("+10%", profile.lifts.single().delta)
        assertTrue(profile.ranked.isEmpty())
        assertNull(profile.comparison)
    }

    @Test fun referenceReproducesThePairedCompetitionSampleAndLeavesMissingLiftsOut() {
        val data = cards(session(0, "bench", 140.0), session(2, "squat", 180.0), session(30, "deadlift"), reference = "M13")
        val profile = data.getValue("strength-profile").insight as StrengthProfile
        assertEquals(3743, profile.sampleSize)
        assertEquals(listOf(68, 27), profile.ranked.map { it.percentile })
        assertEquals(SquatRange(140.0, 740, 200.0, 230.0), profile.range)
        assertEquals("Bench Press ranks higher than Squat", profile.comparison)
        val off = cards(session(0, "bench", 140.0)).getValue("strength-profile").insight as StrengthProfile
        assertTrue(off.ranked.isEmpty())
        assertNull(off.range)
    }

    @Test fun allReferenceGroupsHaveBoundedRanksAndEnoughLifters() {
        for ((key, sample) in openIpf) {
            assertTrue(key.matches(Regex("[MF][0-4][0-6]")))
            assertTrue(sample.size >= 100)
            for (id in listOf("bench", "squat", "deadlift")) {
                assertEquals(0, sample.percentile(id, .1))
                assertEquals(100, sample.percentile(id, 1000.0))
            }
            assertNull(sample.percentile("legPress", 100.0))
            for (kg in 25..300 step 5) sample.squatRange(kg.toDouble())?.let {
                assertTrue(it.size in 100..sample.size && it.lower <= it.upper)
            }
        }
    }

    @Test fun goalsAndReferenceSurviveBackupsAndInvalidSelectionsAreDiscarded() {
        val saved = stepOf().send(Msg.Home.MuscleTarget(Muscle.QUADS, 8)).send(Msg.Home.StrengthReference("M13"))
        val restored = requireNotNull(decodeState(backupJson(saved.state)))
        assertEquals("M13", restored.strengthReference)
        assertEquals(mapOf("QUADS" to 8), restored.muscleTargets)
        val invalid = restored.copy(muscleTargets = mapOf("QUADS" to 0, "unknown" to 4), strengthReference = "bad")
        val cleaned = requireNotNull(decodeState(backupJson(invalid)))
        assertNull(cleaned.strengthReference)
        assertTrue(cleaned.muscleTargets.isEmpty())
        assertTrue(saved.send(Msg.Home.MuscleTarget(Muscle.QUADS, null)).state.muscleTargets.isEmpty())
    }

    @Test fun plannedSessionsRespectSkippingAndCreditAssistingMuscles() {
        val today = planningToday(base)
        val lift = Routine("r", "Push day", listOf(Slot("bench", 3, 5)))
        val target = PlanTarget("r", true, lift = lift)
        val plan = TrainingPlan("p", today, target, 1, changes = mapOf(today to PlanChange(today, target, skipped = true)))
        val all = progressCards(base.copy(state = base.state.copy(plan = listOf(plan)))).byKey
        val rows = (all.getValue("muscle-sets").insight as MuscleSets).report.rows.associateBy { it.muscle }
        val next = "${planDayLabel(today + 7)} · Push day"
        assertEquals(next, rows.getValue(Muscle.CHEST).next)
        assertEquals(next, rows.getValue(Muscle.TRICEPS).next)
        assertNull(rows.getValue(Muscle.QUADS).next)
    }

    @Test fun observationsCompareEqualPeriodsAndRequireRepeatedLifts() {
        val history = listOf(session(35, "bench"), session(28, "bench"), session(4, "bench", reps = listOf(1, 1)),
            session(0, "bench", reps = listOf(1, 1)))
        fun chest(data: List<Workout>) = (cards(*data.toTypedArray()).getValue("muscle-sets").insight as MuscleSets)
            .report.rows.first { it.muscle == Muscle.CHEST }
        assertTrue(chest(history).observation.orEmpty().contains("100% more"))
        assertNull(chest(history.drop(1)).observation)
    }
}
