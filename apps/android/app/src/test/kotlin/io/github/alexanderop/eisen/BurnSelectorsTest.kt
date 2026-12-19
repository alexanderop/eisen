package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.BurnQuality
import io.github.alexanderop.eisen.app.elm.CheckInOffer
import io.github.alexanderop.eisen.app.elm.TRY_MAX_KCAL
import io.github.alexanderop.eisen.app.elm.TRY_START_KCAL
import io.github.alexanderop.eisen.app.elm.burnSpanText
import io.github.alexanderop.eisen.app.elm.burnSum
import io.github.alexanderop.eisen.app.elm.burnTry
import io.github.alexanderop.eisen.app.elm.burnTryStart
import io.github.alexanderop.eisen.app.elm.checkInView
import io.github.alexanderop.eisen.app.elm.signedKcal
import io.github.alexanderop.eisen.app.elm.tryMaxChange
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.Estimate
import io.github.alexanderop.eisen.feature.food.EstimateNote
import io.github.alexanderop.eisen.feature.food.MIN_EXPENDITURE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BurnSelectorsTest {

    /** 2,400 eaten a day on 19 of 21 days while the trend fell 0.6 kg: 2,400 + 0.6 × 7,700 / 21 = 2,620. */
    private val losing = Estimate.Ready(2_620, 2_400, -0.2, 19, 12, null, 21)

    @Test fun `the burn is a sum whose terms add up, and says it in words`() {
        val sum = burnSum(losing, WeightUnit.KG)!!
        assertEquals(sum.kcal, sum.ate + sum.body)
        assertEquals(220, sum.body)
        assertEquals("From your body", sum.bodyLabel)
        assertEquals("+220", sum.bodyText)
        assertEquals(
            "Your trend dropped 0.6 kg in 3 weeks. That's about 220 kcal a day your body covered on top of what you ate.",
            sum.sentence,
        )
        assertEquals("19 of 21 days logged", sum.logged)
        assertEquals("12 weigh-ins", sum.weighIns)
        assertEquals(BurnQuality.SOLID, sum.quality)
        assertEquals("last 21 days", burnSpanText(losing))
        assertEquals("", burnSpanText(Estimate.Learning(9)))
    }

    @Test fun `a gain is stored, a steady weight holds, and a younger trend says its days`() {
        val gaining = burnSum(Estimate.Ready(2_250, 2_400, 0.1, 15, 8, null, 21), WeightUnit.LB)!!
        assertEquals("Stored", gaining.bodyLabel)
        assertEquals("−150", gaining.bodyText)
        assertEquals("Your trend rose 0.7 lb in 3 weeks. That's about 150 kcal a day you stored instead of burning.", gaining.sentence)
        val steady = burnSum(Estimate.Ready(2_500, 2_500, 0.0, 16, 16, null, 16), WeightUnit.KG)!!
        assertEquals("Weight held", steady.bodyLabel)
        assertEquals("Your trend held over 16 days, so you burn about what you eat.", steady.sentence)
        assertEquals("16 of 16 days logged", steady.logged)
    }

    @Test fun `a clamped estimate is no sum, and few weights say so`() {
        assertNull(burnSum(Estimate.Ready(6_000, 9_000, 0.0, 21, 22, EstimateNote.CLAMPED), WeightUnit.KG))
        val thin = burnSum(losing.copy(weighIns = 2, note = EstimateNote.FEW_WEIGHTS), WeightUnit.KG)!!
        assertEquals(BurnQuality.FEW_WEIGHTS, thin.quality)
        assertEquals("Based on few weights. Log a few more mornings.", thin.note)
    }

    @Test fun `the explainer works out the same sum as the estimate and stays in its limits`() {
        val shown = burnTry(2_400, -0.6, WeightUnit.KG)
        assertEquals(2_620, shown.kcal)
        assertEquals(220, shown.body)
        assertEquals("−0.6 kg", shown.changeText)
        assertEquals("You lost 0.6 kg, so your body covered about 220 kcal a day on top of what you ate.", shown.sentence)
        assertEquals("flat", burnTry(2_000, 0.0, WeightUnit.KG).changeText)
        assertEquals("Your weight held, so what you ate is what you burn.", burnTry(2_000, 0.0, WeightUnit.KG).sentence)
        // Past the sliders' ends: cut to them, and the burn to its sane range.
        val far = burnTry(9_000, 50.0, WeightUnit.KG)
        assertEquals(TRY_MAX_KCAL, far.intake)
        assertEquals(2.0, far.change, 0.0)
        assertEquals(MIN_EXPENDITURE, burnTry(1_500, 2.0, WeightUnit.KG).kcal)
        assertEquals(4.4, tryMaxChange(WeightUnit.LB), 0.0)
    }

    @Test fun `the explainer starts at the lifter's own numbers, else at an example`() {
        assertEquals(2_400 to -0.6, burnTryStart(losing, WeightUnit.KG))
        assertEquals(TRY_START_KCAL to -0.6, burnTryStart(Estimate.Learning(3), WeightUnit.KG))
        assertEquals(TRY_START_KCAL to -1.3, burnTryStart(Estimate.Learning(3), WeightUnit.LB))
    }

    private val offer = CheckInOffer(
        intake = 2_456, loggedDays = 7, trendFrom = 80.0, trendTo = 79.8, expenditure = 2_620, target = 2_050, was = 2_000,
        burn = losing,
        before = Estimate.Ready(2_560, 2_380, -0.1667, 18, 11, null, 21),
        pace = -0.5,
    )

    @Test fun `the check-in says why the burn moved, and its parts add up to the move`() {
        val view = checkInView(offer, WeightUnit.KG)
        assertEquals("Your burn went up 60 kcal", view.headline)
        assertEquals("2,560", view.before)
        assertEquals("2,620", view.now)
        assertEquals(listOf("+20", "+40"), view.why.map { it.change })
        assertEquals("2,380 → 2,400 a day", view.why[0].detail)
        assertEquals("trend −0.5 kg → −0.6 kg over 3 weeks", view.why[1].detail)
        assertEquals("To lose 0.5 kg a week", view.paceTitle)
        assertEquals("2,000", view.was)
        assertEquals("2,050", view.target)
        assertEquals("2,620 burn − 550 for your pace, to the nearest 50.", view.math)
        assertNull(view.sum)
    }

    @Test fun `the first check-in shows the sum instead, and a held burn or a kept weight says so`() {
        val first = checkInView(offer.copy(before = null), WeightUnit.KG)
        assertEquals("You burn about 2,620 kcal a day", first.headline)
        assertEquals(emptyList<Any>(), first.why)
        assertEquals(220, first.sum?.body)
        val held = checkInView(offer.copy(before = losing.copy(kcal = 2_615), pace = 0.0, target = 2_600), WeightUnit.KG)
        assertEquals("Your burn held at 2,620 kcal", held.headline)
        assertEquals("To keep your weight", held.paceTitle)
        assertEquals("Your burn of 2,620, to the nearest 50.", held.math)
        val floor = checkInView(offer.copy(pace = -1.0, target = 1_200, expenditure = 1_500), WeightUnit.KG)
        assertEquals("1,500 burn − 1,100 for your pace, kept within the goal's limits.", floor.math)
    }

    @Test fun `kcal carry their sign`() {
        assertEquals(listOf("+1,200", "−30", "0"), listOf(signedKcal(1_200), signedKcal(-30), signedKcal(0)))
    }
}
