package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId

/** What the usual meals learn from being passed over, and what must not count as that. */
class OffersTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = "2026-11-25" // Wednesday
    private fun at(offset: Int, minute: Int = 720) = requireNotNull(atOfDay(plusDays(today, offset.toLong()), minute, zone))
    private fun food(id: String) = Food(id, id, kcal = if (id == "Coffee") 2.0 else 100.0, protein = 10.0, source = FoodSource.OWN)
    private fun eaten(offset: Int, name: String, minute: Int = 720, grams: Double = 500.0) =
        entryOf(food(name), grams, "$offset-$minute-$name", at(offset, minute), plusDays(today, offset.toLong()))
    private fun offer(offset: Int, name: String, rank: Int = 0) =
        MealOffer(plusDays(today, offset.toLong()), listOf(name), at(offset, 700), at(offset, 810), rank, 500)

    private fun skipped(vararg log: FoodEntry, offers: List<MealOffer> = listOf(offer(-1, "Rice")), now: Long = at(0)) =
        skippedOffers(offers, log.toList(), now, zone).map { it.ids.single() }

    @Test fun `only another meal in the time of the suggestion passes it over`() {
        assertEquals(listOf("Rice"), skipped(eaten(-1, "Wrap")))
        assertEquals("the app was not used", emptyList<String>(), skipped())
        assertEquals("a coffee", emptyList<String>(), skipped(eaten(-1, "Coffee")))
        assertEquals("a small snack", emptyList<String>(), skipped(eaten(-1, "Wrap", grams = 200.0)))
        assertEquals("eaten as well", emptyList<String>(), skipped(eaten(-1, "Wrap"), eaten(-1, "Rice", 740)))
        assertEquals("before it was seen", emptyList<String>(), skipped(eaten(-1, "Wrap", 690)))
        assertEquals("dinner", emptyList<String>(), skipped(eaten(-1, "Wrap", 1140)))
        assertEquals("its time is not over", emptyList<String>(), skipped(eaten(-1, "Wrap"), now = at(-1, 800)))
        assertEquals("a schedule logged it", emptyList<String>(), skipped(eaten(-1, "Wrap").copy(daily = "d")))
        assertEquals("filled in for that day later", emptyList<String>(), skipped(eaten(-1, "Wrap").copy(day = plusDays(today, -2))))
    }

    @Test fun `choosing the first suggestion says nothing about the ones below, choosing the second does about the first`() {
        val both = listOf(offer(-1, "Rice", 0), offer(-1, "Wrap", 1))
        assertEquals(emptyList<String>(), skipped(eaten(-1, "Rice"), offers = both))
        assertEquals(listOf("Rice"), skipped(eaten(-1, "Wrap"), offers = both))
    }

    // Four working weeks of rice, then wraps: the new lunch leads on its fifth day instead of the eighth.
    @Test fun `a new habit takes the first place sooner, and eating the old meal again starts over`() {
        val rice = (-34..-7).filter { weekdayOf(plusDays(today, it.toLong()))!! < 6 }.map { eaten(it, "Rice") }
        val days = listOf(-6, -5, -2, -1)
        val log = rice + days.map { eaten(it, "Wrap") }
        val offers = days.map { offer(it, "Rice") }
        fun meals(log: List<FoodEntry>, offers: List<MealOffer>) = usualMeals(log, at(0), zone, ::food, offers = offers)
        assertEquals("Rice", meals(log, emptyList()).first().meal.name)
        val learned = meals(log, offers)
        assertEquals(listOf("Wrap", "Rice"), learned.map { it.meal.name })
        assertEquals(listOf(0, 4), learned.map { it.skips })
        assertEquals(0, meals(log + eaten(-1, "Rice", 730), offers).single { it.meal.name == "Rice" }.skips)
        val preferred = usualMeals(log, at(0), zone, ::food, offers = offers, preferences = listOf(MealPreference(listOf("Rice"), preferred = true)))
        assertEquals("a choice the lifter made wins", "Rice", preferred.first().meal.name)
    }

    @Test fun `the same new portion twice is offered as the usual one, and taking it changes only that`() {
        val before = (-7..-3).map { eaten(it, "Rice", grams = 200.0) }
        fun rice(vararg grams: Double) = usualMeals(before + grams.mapIndexed { i, g -> eaten(-2 + i, "Rice", grams = g) }, at(0), zone, ::food).single()
        assertEquals(emptyMap<String, Double>(), rice(200.0, 300.0).changed)
        assertEquals(emptyMap<String, Double>(), rice(250.0, 300.0).changed)
        assertEquals(mapOf("Rice" to 300.0), rice(300.0, 300.0).changed)

        val log = before + eaten(-2, "Rice", grams = 300.0) + eaten(-1, "Rice", grams = 300.0)
        val env = Env(at(0), zone = zone) { "new" }
        val state = freshState(WeightUnit.KG).copy(foodLog = log, foods = listOf(food("Rice")))
        val open = update(Msg.Food.Open, Model(state, now = at(0), zone = zone), env).first
        val taken = update(Msg.Food.Usual(listOf("Rice"), UsualAction.PORTIONS), open, env).first
        assertEquals(300.0, suggestedMeals(taken).single().meal.items.single().amount)
        assertEquals(emptyMap<String, Double>(), suggestedMeals(taken).single().changed)
        assertEquals(log, taken.state.foodLog)
    }

    @Test fun `a meal is noted once a day, only while it is offered, and survives the file`() {
        val log = (-4..-1).map { eaten(it, "Rice") }
        val state = freshState(WeightUnit.KG).copy(foodLog = log, foods = listOf(food("Rice")),
            mealOffers = listOf(offer(-40, "Rice")))
        val seenAt = at(0, 660)
        val open = update(Msg.Food.Open, Model(state, now = seenAt, zone = zone), Env(seenAt, zone = zone) { "a" }).first
        val seen = update(Msg.Food.UsualSeen(listOf("Rice")), open, Env(seenAt, zone = zone) { "a" }).first
        // Seen an hour before lunch: its time is over an hour and a half after the usual one. The old offer is gone.
        assertEquals(listOf(MealOffer(today, listOf("Rice"), seenAt, at(0, 810), 0, 500)), seen.state.mealOffers)
        assertEquals(seen, update(Msg.Food.UsualSeen(listOf("Rice")), seen, Env(at(0, 670), zone = zone) { "b" }).first)
        assertEquals(seen, update(Msg.Food.UsualSeen(listOf("Wrap")), seen, Env(seenAt, zone = zone) { "b" }).first)
        assertEquals(seen.state.mealOffers, (loadState(encodeState(seen.state)) as Loaded.Ok).state.mealOffers)
        val broken = MealOffer("no day", listOf("Rice"), 0, 1)
        assertEquals(emptyList<MealOffer>(), mealOffersWithin(listOf(broken, offer(0, " "), offer(0, "Rice").copy(until = 0))))
    }

    @Test fun `single foods follow the part of the week and a workout that just ended`() {
        val oats = listOf(-1, -2, -5, -6).map { eaten(it, "Oats", 540) }
        val pancakes = listOf(-3, -4).map { eaten(it, "Pancakes", 540) }
        fun names(offset: Int, minute: Int = 540, log: List<FoodEntry> = oats + pancakes, ends: List<Long> = emptyList()) =
            usualAt(log, ::food, at(offset, minute), zone, ends).map { it.food.name }
        assertEquals(listOf("Oats", "Pancakes"), names(0))
        assertEquals(listOf("Pancakes", "Oats"), names(3))
        // The shake follows the workout, whatever the hour.
        val shakes = listOf(-1, -2).map { eaten(it, "Shake", 1140) }
        assertEquals(listOf("Oats", "Pancakes"), names(0, log = oats + pancakes + shakes))
        val ends = listOf(at(-1, 1120), at(-2, 1120), at(0, 530))
        assertEquals(listOf("Shake", "Oats", "Pancakes"), names(0, log = oats + pancakes + shakes, ends = ends))
    }
}
