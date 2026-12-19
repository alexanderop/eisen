package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.Exercise
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.workout.ExerciseLog
import io.github.alexanderop.eisen.feature.workout.StrengthSet
import org.junit.Assert.*
import org.junit.Test

class LiftCardDetailsTest {
    private fun log(
        equipment: Equipment, weight: Double, sets: List<Int?>,
        setWeights: List<Double?> = emptyList(), timed: Boolean = false,
    ) = ExerciseLog("lift", "Lift", equipment, weight, 5, sets, timed = timed, setWeights = setWeights)

    @Test fun keepsEachLoggedSetAtItsCorrectedWeightInTheLiftersUnit() {
        val logged = log(Equipment.BARBELL, 100.0, listOf(5, 5, null, 4), setWeights = listOf(null, 95.0))
        val session = liftSession(logged, WeightUnit.LB, WeightUnit.KG)
        assertEquals(Measure.LOAD, session.measure)
        assertEquals(listOf(LiftSet(1, 5, 45.4), LiftSet(2, 5, 43.1), LiftSet(4, 4, 45.4)), session.sets)
        assertTrue(session.mixed)
        assertEquals(1375 / 2.20462, session.volume, 1e-9)
        assertEquals("14 reps · 623.7 kg total volume", session.caption)
        // The card's point is the lightest logged set: the same weight the set breakdown shows.
        assertEquals(liftReading(logged, WeightUnit.LB, WeightUnit.KG).value, session.sets.minOf { it.load ?: 0.0 }, 1e-9)
    }

    @Test fun oneWeightReadsAsRepsTimesLoadWithItsVolume() {
        val session = liftSession(log(Equipment.BARBELL, 92.5, listOf(5, 5, 5)), WeightUnit.KG, WeightUnit.KG)
        assertFalse(session.mixed)
        assertEquals("5 reps", session.sets.first().countText())
        assertEquals("15 reps × 92.5 kg · 1,387.5 kg total volume", session.caption)
        assertEquals("12,000 kg", volumeText(12000.0, WeightUnit.KG))
    }

    @Test fun aBarbellGetsOnePlateSetupPerSide() {
        val session = liftSession(log(Equipment.BARBELL, 92.5, listOf(5)), WeightUnit.KG, WeightUnit.KG)
        val loadout = liftLoadout(session, 92.5, 20.0)
        assertNotNull(loadout)
        loadout ?: return
        assertTrue(loadout.onBar)
        assertEquals(listOf(20.0, 15.0, 1.25), loadout.perSide)
        assertEquals("20 + 15 + 1.25 kg", loadout.perSideText)
        assertEquals("20 kg bar + 2 × 36.25 kg of plates = 92.5 kg. One possible setup for this session.", loadout.explanation)

        val pounds = liftSession(log(Equipment.BARBELL, 225.0, listOf(5)), WeightUnit.LB, WeightUnit.LB)
        assertEquals("45 + 45 lb", liftLoadout(pounds, 225.0, 45.0)?.perSideText)
        assertEquals("The 20 kg bar alone.", liftLoadout(session, 20.0, 20.0)?.explanation)
        assertEquals("Empty bar", liftLoadout(session, 20.0, 20.0)?.perSideText)
    }

    @Test fun aWeightThePlatesCannotMakeSaysHowFarOffItIs() {
        val converted = liftSession(log(Equipment.BARBELL, 135.0, listOf(5)), WeightUnit.LB, WeightUnit.KG)
        val load = converted.sets.single().load ?: 0.0
        assertEquals(61.2, load, 1e-9)
        val loadout = liftLoadout(converted, load, 20.0)
        assertEquals(listOf(20.0), loadout?.perSide)
        assertEquals("20 kg bar + 2 × 20 kg of plates = 60 kg. One possible setup for this session. " +
            "Standard plates come up 1.2 kg short of 61.2 kg.", loadout?.explanation)
    }

    @Test fun onlyBarbellsAndPlateMachinesGetPlates() {
        val machine = liftLoadout(liftSession(log(Equipment.MACHINE, 100.0, listOf(5)), WeightUnit.KG, WeightUnit.KG), 100.0, 20.0)
        assertEquals(false, machine?.onBar)
        assertEquals(listOf(20.0, 20.0, 10.0), machine?.perSide)
        assertEquals("2 × 50 kg of plates = 100 kg on the machine. One possible setup for this session.", machine?.explanation)

        val dumbbell = liftSession(log(Equipment.WEIGHT, 30.0, listOf(10)), WeightUnit.KG, WeightUnit.KG)
        assertNull(liftLoadout(dumbbell, 30.0, 20.0))
        val bodyweight = liftSession(log(Equipment.BODYWEIGHT, 20.0, listOf(10)), WeightUnit.KG, WeightUnit.KG)
        assertNull(liftLoadout(bodyweight, 10.0, 20.0))
        val unknown = manualLiftSession(listOf(StrengthSet("Sled push", 10, 60_000)), null, WeightUnit.KG)
        assertNull(liftLoadout(unknown, 60.0, 20.0))
        val lighterThanTheBar = liftSession(log(Equipment.BARBELL, 15.0, listOf(5)), WeightUnit.KG, WeightUnit.KG)
        assertNull(liftLoadout(lighterThanTheBar, 15.0, 20.0))
    }

    @Test fun bodyweightCountsRepsAndOnlyAddedWeightAsVolume() {
        val plain = liftSession(log(Equipment.BODYWEIGHT, 0.0, listOf(8, 6)), WeightUnit.KG, WeightUnit.KG)
        assertEquals(Measure.REPS, plain.measure)
        assertEquals(listOf(null, null), plain.sets.map { it.load })
        assertEquals(0.0, plain.volume, 0.0)
        assertEquals("14 reps · Bodyweight", plain.caption)

        val weighted = liftSession(log(Equipment.BODYWEIGHT, 10.0, listOf(8, 6)), WeightUnit.KG, WeightUnit.KG)
        assertEquals("BW + 10 kg", weighted.loadText(10.0))
        assertEquals("14 reps × BW + 10 kg · 140 kg total volume", weighted.caption)
    }

    @Test fun holdsShowTheirTimeAndAddNoVolume() {
        val plank = liftSession(log(Equipment.BODYWEIGHT, 0.0, listOf(60, 45, null), timed = true), WeightUnit.KG, WeightUnit.KG)
        assertEquals(Measure.HOLD, plank.measure)
        assertEquals(0, plank.reps)
        assertEquals(0.0, plank.volume, 0.0)
        assertEquals("1:00", plank.sets.first().countText())
        assertEquals("2 holds · longest 1:00", plank.caption)
        assertEquals("1:30" to "", liftHeadline(Measure.HOLD, 90.0, "s"))
    }

    @Test fun manualSetsUseTheCardsMeasureAndKeepEachWeight() {
        val sets = listOf(StrengthSet("Sled push", 10, 40_000), StrengthSet("Sled push", 8, 50_000))
        val unknown = manualLiftSession(sets, null, WeightUnit.KG)
        assertEquals(manualReading("sled push", sets, null, WeightUnit.KG).measure, unknown.measure)
        assertNull(unknown.equipment)
        assertEquals(listOf(40.0, 50.0), unknown.sets.map { it.load })
        assertEquals("18 reps · 800 kg total volume", unknown.caption)

        val dips = Exercise("dips", "Dips", "Arms", Equipment.BODYWEIGHT, 0.0, 0.0)
        val belt = listOf(StrengthSet("Dips", 10, 10_000))
        val weighted = manualLiftSession(belt, dips, WeightUnit.KG)
        assertEquals(manualReading("dips", belt, dips, WeightUnit.KG).measure, weighted.measure)
        assertEquals(Measure.REPS, weighted.measure)
        assertEquals("10 reps × BW + 10 kg · 100 kg total volume", weighted.caption)
    }

    @Test fun theHeadlineNamesWhatTheNumberMeasures() {
        assertEquals(Measure.LOAD, liftMeasureOf("lift:bench:LOAD"))
        assertEquals(Measure.HOLD, liftMeasureOf("manual:plank:HOLD"))
        assertNull(liftMeasureOf("weight"))
        assertEquals("Working weight", liftLabel(Measure.LOAD))
        assertEquals("1" to "rep", liftHeadline(Measure.REPS, 1.0, "reps"))
        assertEquals("92.5" to "kg", liftHeadline(Measure.LOAD, 92.5, "kg"))
    }
}
