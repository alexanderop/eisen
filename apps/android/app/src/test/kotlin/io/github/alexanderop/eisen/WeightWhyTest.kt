package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.feature.food.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

/** A body that burns what it burns: the scale follows from the food, so the right answer is known. */
class WeightWhyTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val now = LocalDate.of(2027, 1, 2)
    private val time = now.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()

    private fun model(
        span: Int = 63, burn: Int = 2500, goal: WeightGoal = WeightGoal(GoalDirection.LOSE, 0.5),
        logged: (Int, LocalDate, Int) -> Int? = { _, _, kcal -> kcal },
        scale: (Int, Double) -> Double? = { _, kg -> kg },
        eaten: (Int, LocalDate) -> Int,
    ): Model {
        var kg = 85.0
        val food = mutableListOf<FoodEntry>()
        val weights = mutableListOf<WeightEntry>()
        // back: how many days ago; the newest is yesterday. The weight of a morning is before that day's food.
        for (back in span downTo 1) {
            val day = now.minusDays(back.toLong())
            val kcal = eaten(back, day)
            kg += (kcal - burn) / KCAL_PER_KG
            scale(back, kg)?.let { weights += WeightEntry(day.toString(), it, time) }
            logged(back, day, kcal)?.let { food += FoodEntry("f$back", name = "Food", kcal = it, at = time, day = day.toString()) }
        }
        return Model(freshState().copy(foodLog = food, weights = weights, weightGoal = goal, foodGoal = FoodGoal(kcal = 1950)), now = time, zone = zone)
    }

    private fun weekend(day: LocalDate) = day.dayOfWeek >= DayOfWeek.SATURDAY

    @Test fun `a weekend that cancels the week is named`() {
        val why = weightWhy(model { _, day -> if (weekend(day)) 3500 else 2100 })
        assertEquals(WhyVerdict.EVEN, why.verdict)
        assertEquals(listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), why.heavy)
        assertEquals(2500, why.ate)
        assertEquals(2500.0, why.burn!!.toDouble(), 60.0)
        assertEquals(2000.0, why.over.toDouble(), 150.0)
        assertEquals(-2000.0, why.under.toDouble(), 150.0)
        assertEquals(-550.0, why.needed!!.toDouble(), 60.0)
    }

    @Test fun `a steady surplus and a steady deficit are explained by the gap`() {
        val gain = weightWhy(model(goal = WeightGoal()) { _, _ -> 2850 })
        assertEquals(WhyVerdict.OVER, gain.verdict)
        assertEquals(7, gain.heavy.size)
        assertTrue(gain.gap!! > 250)
        assertTrue(gain.needed!! < -250)
        val loss = weightWhy(model { _, _ -> 1950 })
        assertEquals(WhyVerdict.UNDER, loss.verdict)
        assertNull("on pace, nothing to change", loss.needed)
        assertEquals(0, loss.over)
    }

    @Test fun `the first weeks of a diet are not called a wrong food log`() {
        for (weeks in 1..3) for (deficit in listOf(300, 550, 900)) {
            val why = weightWhy(model { back, _ -> if (back > weeks * 7) 2500 else 2500 - deficit })
            assertNotEquals("$weeks weeks at −$deficit: $why", WhyVerdict.MISMATCH, why.verdict)
        }
        val fresh = weightWhy(model { back, _ -> if (back > 21) 2500 else 1950 })
        assertEquals(WhyVerdict.UNDER, fresh.verdict)
        assertEquals(fresh.change!!, fresh.predicted!!, 0.05)
    }

    @Test fun `few weigh-ins slow the prediction as they slow the trend`() {
        val why = weightWhy(model(scale = { back, kg -> kg.takeIf { back % 3 == 0 } }) { back, _ -> if (back > 21) 2500 else 1700 })
        assertEquals(WhyVerdict.UNDER, why.verdict)
        assertEquals(why.change!!, why.predicted!!, 0.06)
    }

    @Test fun `food missing from the log is a mismatch, and short days are listed`() {
        // 2,500 is eaten and the weight holds; five of the last 21 days hold only a breakfast, the rest 300 too little.
        val short = setOf(2, 7, 11, 15, 20)
        val why = weightWhy(model(logged = { back, _, kcal -> if (back > 21) kcal else if (back in short) 700 else kcal - 300 }) { _, _ -> 2500 })
        assertEquals(WhyVerdict.MISMATCH, why.verdict)
        assertEquals(short.map { now.minusDays(it.toLong()) }.sorted(), why.short)
        assertEquals("the burn the food is checked against", 2500.0, why.burn!!.toDouble(), 20.0)
        assertTrue(why.predicted!! < -0.3)
        assertEquals(0.0, why.change!!, 0.05)
        assertNull(why.needed)
    }

    @Test fun `half-logged days never lead to advice to eat less`() {
        // Short days in both windows: the burn of each reads too low, so the two agree and nothing looks wrong.
        val why = weightWhy(model(logged = { back, _, kcal -> if (back % 4 == 0) 600 else kcal }) { _, _ -> 2500 })
        assertEquals(WhyVerdict.EVEN, why.verdict)
        assertEquals(5, why.short.size)
        assertTrue(why.burn!! < 2300)
        assertNull(why.needed)
        assertTrue(why.heavy.isEmpty())
    }

    @Test fun `a jump of the scale does not hide the loss`() {
        val why = weightWhy(model(scale = { back, kg -> if (back <= 2) kg + 1.4 else kg }) { _, _ -> 1950 })
        assertEquals(WhyVerdict.HIDDEN, why.verdict)
        assertEquals(1.3, why.jump!!.kg, 0.15)
        assertTrue(why.change!! < -0.1)
        // An old jump is not news.
        val old = weightWhy(model(scale = { back, kg -> if (back in 8..9) kg + 1.4 else kg }) { _, _ -> 1950 })
        assertEquals(WhyVerdict.UNDER, old.verdict)
        assertNull(old.jump)
    }

    @Test fun `too little data says what is missing and never why`() {
        val first = weightWhy(model(span = 5) { _, _ -> 2500 })
        assertEquals(WhyVerdict.LEARNING, first.verdict)
        assertEquals(9, first.daysLeft)
        assertTrue(first.missing.isEmpty())
        val gaps = weightWhy(model(logged = { back, _, kcal -> kcal.takeIf { back > 30 || back % 2 == 0 } }) { _, _ -> 2500 })
        assertEquals(WhyVerdict.GAPS, gaps.verdict)
        assertEquals(10, gaps.foodDays)
        assertEquals(11, gaps.missing.size)
        val unweighed = weightWhy(model(scale = { back, kg -> kg.takeIf { back % 9 == 0 } }) { _, _ -> 2500 })
        assertEquals(WhyVerdict.FEW_WEIGHTS, unweighed.verdict)
        assertEquals(WhyVerdict.IMPLAUSIBLE, weightWhy(model(logged = { _, _, _ -> 300 }) { _, _ -> 2500 }).verdict)
        for (why in listOf(first, gaps, unweighed, weightWhy(Model(freshState(), now = time, zone = zone)))) {
            assertNull(why.burn)
            assertNull(why.gap)
            assertFalse(why.answered)
        }
    }

    @Test fun `the first answer comes after two weeks, without a check against earlier weeks`() {
        val why = weightWhy(model(span = 15) { _, _ -> 2500 })
        assertEquals(WhyVerdict.EVEN, why.verdict)
        assertNull(why.predicted)
        assertEquals(21, why.days.size)
    }

    @Test fun `the headline never contradicts the bars`() {
        for (kcal in 1500..3500 step 100) for (slack in listOf(-400, -150, 0, 150, 400)) {
            val why = weightWhy(model(logged = { back, _, eaten -> if (back > 21) eaten else eaten + slack }) { _, _ -> kcal })
            when (why.verdict) {
                WhyVerdict.OVER -> assertTrue("$kcal $slack $why", why.gap!! > 0 && why.change!! > 0)
                WhyVerdict.UNDER -> assertTrue("$kcal $slack $why", why.gap!! < 0 && why.change!! < 0)
                WhyVerdict.EVEN -> assertTrue("$kcal $slack $why", abs(why.gap!!) <= 120)
                else -> assertEquals(WhyVerdict.MISMATCH, why.verdict)
            }
        }
    }

    @Test fun `the preview turns calories into a pace`() {
        assertEquals(-0.5, whatIfPace(1950, 2500), 1e-8)
        assertEquals(0.0, whatIfPace(2500, 2500), 1e-8)
        val model = model { _, _ -> 2500 }
        assertEquals(1950, whatIfStart(model, 2500))
        assertEquals(1200, whatIfStart(model.copy(state = model.state.copy(foodGoal = FoodGoal(kcal = 600))), 2500))
        assertEquals(2500, whatIfStart(model.copy(state = model.state.copy(foodGoal = FoodGoal())), 2480))
        assertEquals(6500, whatIfRange(6000).last)
    }
}
