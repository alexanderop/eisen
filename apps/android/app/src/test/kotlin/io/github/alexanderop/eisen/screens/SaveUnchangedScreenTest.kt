package io.github.alexanderop.eisen.screens

import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Tab
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/**
 * A form opened and saved with nothing touched changes nothing. A control shows a rounded number, and a form that writes
 * back what it shows loses the rest: a pace of 0.21 kg a week became 0.2 by saving the calories. The values here are all
 * finer than their controls. Every form that edits something saved belongs in [forms].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SaveUnchangedScreenTest {
    @get:Rule val app = EisenApp("food-weight")
    private val screen get() = app.screen

    private val today = "2026-11-25"
    private val mix = MealItem(null, "Curry", null, kcal = 612, protein = 31.0)
    private val quark = Food("own:quark", "Quark", kcal = 67.4, protein = 12.3, carbs = 4.1, fat = 0.2, serving = 162.5, source = FoodSource.OWN)

    private fun fine(state: AppState) = state.copy(
        foods = state.foods + quark,
        foodLog = state.foodLog + entryOf(quark, 162.5, "amount", NOW - 3_600_000, today) +
            FoodEntry("quick", null, "Curry", kcal = 612, protein = 31.0, at = NOW - 3_612_345, day = today),
        meals = listOf(Meal("meal", "Bowl", listOf(mix, mealItemOf(entryOf(quark, 162.5, "", 0, ""))))),
        dailies = listOf(Daily("daily", "Bowl", listOf(mix, mealItemOf(entryOf(quark, 162.5, "", 0, ""))), minute = 1_397, auto = false, from = "2026-11-20")),
        weights = state.weights.filter { it.day != today } + WeightEntry(today, 82.14, NOW - 1_234),
        weightGoal = state.weightGoal.copy(direction = GoalDirection.LOSE, pace = 0.21),
    )

    /** What opens each form, and its Save. */
    private val forms: Map<String, Pair<List<Msg>, Regex>> = mapOf(
        "daily targets" to (listOf(Msg.Food.Open, Msg.Food.OpenGoal) to Regex("Save goal")),
        "a food of my own" to (listOf(Msg.Food.Open, Msg.Food.EditOwn("own:quark")) to Regex("Save food")),
        "an entry's amount" to (listOf(Msg.Food.Open, Msg.Food.OpenEntry("amount")) to Regex("Save.*")),
        "a quick entry" to (listOf(Msg.Food.Open, Msg.Food.OpenEntry("quick")) to Regex("Save.*")),
        "a meal" to (listOf(Msg.Food.Open, Msg.Food.OpenMeals, Msg.Food.EditMeal("meal")) to Regex("Save meal")),
        "a schedule" to (listOf(Msg.Food.Open, Msg.Food.OpenDailies, Msg.Food.EditDaily("daily")) to Regex("Save schedule")),
        "a weight" to (listOf(Msg.Food.Open, Msg.Weight.Open(today)) to Regex("Save [0-9.]+ (kg|lb)")),
    )

    private fun start(unit: WeightUnit) {
        Eisen.awaitWrites()
        val state = fine(persistedState()).let { it.copy(settings = it.settings.copy(unit = unit)) }
        File(app.files, "eisen.json").writeText(encodeState(state))
        screen.runOnUiThread { Eisen.restart(RuntimeEnvironment.getApplication()) }
        screen.activityRule.scenario.recreate()
        screen.waitForIdle()
    }

    private fun send(msg: Msg) {
        screen.runOnUiThread { Eisen.dispatch(msg) }
        screen.waitForIdle()
    }

    private fun check(unit: WeightUnit) {
        start(unit)
        val broken = mutableListOf<String>()
        for ((name, form) in forms) {
            val (open, save) = form
            open.forEach(::send)
            val before = Eisen.model.state
            assertTrue("$name did not open", Eisen.model.food.sheet != null || Eisen.model.weight.sheet != null)
            screen.tap(save)
            val after = Eisen.model.state
            if (after != before) broken += "$name: " + changed(before, after)
            send(Msg.Food.CloseSheet)
            send(Msg.Nav.SelectTab(Tab.HOME))
        }
        assertEquals("saved unchanged, but not the same:\n${broken.joinToString("\n")}", 0, broken.size)
    }

    private fun changed(before: AppState, after: AppState) = listOf<Pair<Any?, Any?>>(
        before.foodGoal to after.foodGoal, before.weightGoal to after.weightGoal, before.goalMarks to after.goalMarks, before.foods - after.foods.toSet() to after.foods - before.foods.toSet(),
        before.foodLog - after.foodLog.toSet() to after.foodLog - before.foodLog.toSet(), before.meals to after.meals, before.dailies to after.dailies,
        before.weights - after.weights.toSet() to after.weights - before.weights.toSet(),
    ).filter { it.first != it.second }.joinToString { "${it.first} -> ${it.second}" }

    @Test fun `every form saved untouched in kg leaves what is saved alone`() = check(WeightUnit.KG)

    @Test fun `every form saved untouched in lb leaves what is saved alone`() = check(WeightUnit.LB)
}
