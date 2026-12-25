package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.feature.food.*
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.WeightUnit
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId

class FoodRoutinesTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = "2026-11-25" // Wednesday
    private fun at(offset: Int, minute: Int = 720) = requireNotNull(atOfDay(plusDays(today, offset.toLong()), minute, zone))
    private fun food(id: String) = Food(id, id, kcal = 100.0, protein = 10.0, source = FoodSource.OWN)
    private fun meal(offset: Int, vararg names: String, minute: Int = 720, grams: Double = 100.0) =
        names.zip(entryIds("$offset-$minute", names.size)) { name, id -> entryOf(food(name), grams, id, at(offset, minute), plusDays(today, offset.toLong())) }
    private val weekdays = listOf(-1, -2, -5, -6, -7)
    private val lunches = weekdays.flatMap { meal(it, "Chicken", "Rice", "Broccoli", minute = 720 + it) }
    private fun suggestions(log: List<FoodEntry>, now: Long = at(0)) = usualMeals(log, now, zone, ::food)

    @Test fun threeDaysAreNecessaryAndAnOccasionalChangeOfSideDoesNotSplitTheRoutine() {
        assertTrue(suggestions(lunches.take(6)).isEmpty())
        val variation = lunches + meal(-8, "Chicken", "Rice", "Beans", minute = 712)
        val choice = suggestions(variation).single()
        assertEquals(6, choice.days)
        assertEquals("Chicken + Rice + Broccoli", choice.meal.name)
        assertEquals(715, choice.minute)
        assertTrue(suggestions(variation, at(0, 900)).isEmpty())
    }

    @Test fun repeatedTapsBackfillsForgottenFoodsAndAutomatedEntriesCannotManufactureARecommendation() {
        val sameDay = listOf(665, 712, 750).flatMap { meal(-1, "Soup", minute = it) }
        assertTrue(suggestions(sameDay).isEmpty())
        assertTrue(suggestions(lunches.map { it.copy(day = today) }).isEmpty())
        assertTrue(suggestions(lunches.map { it.copy(daily = "d") }).isEmpty())
        assertTrue(suggestions(lunches.map { it.copy(day = dayBefore(it.day)) }).isEmpty())
        assertTrue(usualMeals(lunches, at(0), zone, { null }).isEmpty())
        assertTrue(suggestions((-40..-30).flatMap { meal(it, "Toast") }).isEmpty())
    }

    @Test fun chooseTheWeekendBreakfastOnSaturdayAndRespectPriorityAndPortions() {
        val log = lunches + listOf(-3, -4, -10, -11).flatMap { meal(it, "Pancakes") }
        assertEquals("Chicken + Rice + Broccoli", suggestions(log).first().meal.name)
        assertEquals("Pancakes", suggestions(log, at(3)).first().meal.name)
        val choice = MealPreference(listOf("Pancakes"), preferred = true, amounts = mapOf("Pancakes" to 140.0))
        val first = usualMeals(log, at(0), zone, ::food, preferences = listOf(choice)).first()
        assertEquals(140, mealTotals(first.meal).kcal)
        assertEquals(1, usualMeals(log, at(0), zone, ::food, preferences = listOf(choice.copy(hidden = true))).size)
    }

    @Test fun aWorkoutCanMoveAndTheShakeFollowsIt() {
        val ends = weekdays.mapIndexed { i, day -> at(day, 900 + 60 * i) }
        val log = weekdays.flatMapIndexed { i, day -> meal(day, "Shake", minute = 930 + 60 * i) }
        assertTrue(usualMeals(log, at(0), zone, ::food, ends).isEmpty())
        val choice = usualMeals(log, at(0), zone, ::food, ends + at(0, 700)).single()
        assertTrue(choice.afterTraining)
        assertEquals("Shake", choice.meal.name)
    }

    @Test fun nearMidnightRecentPortionsWinAndTheOlderOutlierDoesNotChangeThem() {
        val log = weekdays.mapIndexed { i, day -> meal(day, "Milk", minute = 1425, grams = if (i == 4) 600.0 else 200.0) }.flatten()
        val milk = suggestions(log, at(0, 10)).single()
        assertEquals(200.0, milk.meal.items.single().amount)
        assertEquals(1425, milk.minute)
    }

    @Test fun aMealDoesNotLeadToAnotherLunchAndRepeatedTapsCannotLogItTwice() {
        val log = lunches + listOf(-8, -9, -12).flatMap { meal(it, "Wrap") }
        val state = freshState(WeightUnit.KG).copy(foodLog = log, foods = log.map { food(it.name) }.distinctBy { it.id })
        val env = Env(at(0), zone = zone) { "new" }
        val model = update(Msg.Food.Open, Model(state, now = at(0), zone = zone), env).first
        assertEquals(2, suggestedMeals(model).size)
        val message = Msg.Food.Usual(suggestedMeals(model).first().preference.ids, UsualAction.LOG)
        val logged = update(message, model, env).first
        assertTrue(suggestedMeals(logged).isEmpty())
        assertEquals(logged, update(message, logged, env).first)
        val tomorrow = update(Msg.Home.Refresh, logged, Env(at(1, 0), zone = zone) { "midnight" }).first
        assertEquals("2026-11-26", tomorrow.food.day)
    }

    @Test fun preventAlreadyEatenAndPlannedMealsAndPreferFamiliarProductsInSearch() {
        assertTrue(suggestions(lunches + meal(0, "Rice")).isEmpty())
        val planned = Daily("d", "Lunch", lunches.take(3).map(::mealItemOf), minute = 750)
        assertTrue(usualMeals(lunches, at(0), zone, ::food, planned = listOf(planned)).isEmpty())
        val kinds = listOf(food("Milk"), food("Milk by our dairy"))
        assertEquals(kinds.last(), searchFoods(kinds, "milk", emptyList(), usual = setOf(kinds.last().id)).first())
    }
}
