package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.food.*

data class MealLook(val title: String, val art: MealArt?, val fallback: FoodIcon, val extras: String? = null)

fun mealItemIcon(model: Model, item: MealItem): FoodIcon =
    item.foodId?.let { knownFood(model, it) }?.let(::iconOf) ?: guessIcon(item.name) ?: FoodIcon.PLATE

/** The diary, plate and saved meals share one picture. Never infer a recipe from a group of undated entries. */
fun mealLook(model: Model, items: List<MealItem>, saved: Meal? = matchingMeal(items, model.state.meals)): MealLook {
    val main = items.maxByOrNull { it.kcal } ?: return MealLook("Meal", null, MEAL_ICON)
    val automatic = if (model.state.settings.recognizeMeals) recognizeMeal(items) { mealItemIcon(model, it) } else null
    val art = mealArt(saved?.picture) ?: automatic
    val title = when {
        saved != null -> saved.name
        art == MealArt.BANANA_YOGURT && items.any { "skyr" in it.name.lowercase() } -> "Skyr bowl"
        art != null -> art.label
        items.size == 1 -> main.name
        items.size == 2 -> items.joinToString(" + ") { it.name.substringBefore(',') }
        else -> main.name.substringBefore(',').take(24) + " + ${items.size - 1} more"
    }
    return MealLook(title, art, mealItemIcon(model, main), automatic?.let { mealExtras(it, items) { item -> mealItemIcon(model, item) } })
}

fun proteinStatus(protein: Double, goal: Int?): String {
    val eaten = roundKcal(protein)
    return when {
        goal == null -> "$eaten g protein"
        proteinMet(protein, goal) -> "Protein goal met"
        else -> "${goal - eaten} g protein left"
    }
}

fun afterMeal(day: FoodDay, total: Totals): String {
    val after = day.totals.copy(kcal = day.totals.kcal + total.kcal, protein = day.totals.protein + total.protein)
    return "${kcalHeadline(day.copy(totals = after))} · ${proteinStatus(after.protein, day.goal.protein)}"
}
