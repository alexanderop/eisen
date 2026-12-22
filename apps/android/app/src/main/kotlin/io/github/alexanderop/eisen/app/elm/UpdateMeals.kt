package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.MAX_AMOUNT
import io.github.alexanderop.eisen.feature.food.MAX_MEALS
import io.github.alexanderop.eisen.feature.food.MAX_MEAL_ITEMS
import io.github.alexanderop.eisen.feature.food.MIN_AMOUNT
import io.github.alexanderop.eisen.feature.food.Meal
import io.github.alexanderop.eisen.feature.food.MealPreference
import io.github.alexanderop.eisen.feature.food.mealPreferencesWithin
import io.github.alexanderop.eisen.feature.food.offered
import io.github.alexanderop.eisen.feature.food.entryIds
import io.github.alexanderop.eisen.feature.food.plateItemOfMeal
import io.github.alexanderop.eisen.feature.food.copiedEntries
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.feature.food.dayBefore
import io.github.alexanderop.eisen.feature.food.entriesOf
import io.github.alexanderop.eisen.feature.food.entriesOfMeal
import io.github.alexanderop.eisen.feature.food.itemWithAmount
import io.github.alexanderop.eisen.feature.food.mealItemOf
import io.github.alexanderop.eisen.feature.food.mealWithin
import io.github.alexanderop.eisen.feature.food.round1

/*
 * Meals and "Copy yesterday": a few entries logged in one tap, with Undo. The sheet of the meals changes only in
 * [mealAfter]. Nothing here changes an entry that is already logged: a meal keeps its own numbers, like an entry.
 */

/** The sheet of the meals after [msg], with the meals and the log it changes. The one place it changes, see [MealSheet]. */
internal fun mealAfter(msg: Msg.Food, model: Model, env: Env): Next {
    val day = model.food.day ?: return model.only()
    val current = (model.food.sheet as? FoodSheet.Meal)?.sheet
    val meals = model.state.meals
    fun sheet(next: MealSheet?) = model.food { it.copy(sheet = next?.let(FoodSheet::Meal)) }
    fun log(meal: Meal): Next {
        val entries = entriesOfMeal(meal, env.newId(), env.now, day)
        return added(sheet(null), entries.map { it.id }, "Added ${meal.name}, ${counted(entries.size, "food")}") { it + entries }
    }
    fun rememberPreference(pref: MealPreference, text: String): Next =
        sheet(null).withState { it.copy(mealPreferences = mealPreferencesWithin(listOf(pref) + it.mealPreferences)) } and
            Cmd.Ui(UiEvent.Snackbar(text, tag = FOOD_SNACKBAR))

    return when (msg) {
        Msg.Food.RestoreSuggestions -> model.withState { state ->
            state.copy(mealPreferences = state.mealPreferences.map { it.copy(hidden = false) })
        }.only()
        is Msg.Food.UsualSeen -> {
            val meals = suggestedMeals(model)
            val rank = meals.indexOfFirst { it.preference.ids == msg.ids }
            val usual = meals.getOrNull(rank) ?: return model.only()
            val offers = offered(model.state.mealOffers, usual, rank, model.now, model.zone)
            if (offers == model.state.mealOffers) model.only() else model.withState { it.copy(mealOffers = offers) }.only()
        }
        is Msg.Food.Usual -> {
            if (model.food.sheet != null || (model.food.add != null) != (msg.action == UsualAction.PLATE)) return model.only()
            val usual = suggestedMeals(model).firstOrNull { it.preference.ids == msg.ids } ?: return model.only()
            val pref = usual.preference
            val meal = usual.meal
            when (msg.action) {
                UsualAction.LOG -> log(meal)
                UsualAction.ADJUST -> sheet(MealSheet.Edit("", meal.items.map { MealRow(it, it.amount) }, usual)).only()
                UsualAction.PREFER -> rememberPreference(pref.copy(preferred = !pref.preferred),
                    if (pref.preferred) "Usual ranking restored" else "Prioritized around this time")
                UsualAction.HIDE -> rememberPreference(pref.copy(hidden = true), "Suggestion hidden. Restore it in Manage.")
                UsualAction.PORTIONS -> if (usual.changed.isEmpty()) model.only()
                    else rememberPreference(pref.copy(amounts = pref.amounts + usual.changed), "Usual portions updated")
                UsualAction.PLATE -> {
                    val items = meal.items.filter { item -> model.food.plate.none { it.entry.foodId == item.foodId } }
                    if (items.isEmpty()) return model.only()
                    plateAfter(PlateEvent.Put(items.zip(entryIds(env.newId(), items.size), ::plateItemOfMeal)), model, env)
                }
            }
        }
        Msg.Food.LogAdjusted, Msg.Food.RememberPortions, is Msg.Food.SaveUsual -> {
            val edit = current as? MealSheet.Edit ?: return model.only()
            val usual = edit.usual ?: return model.only()
            if (edit.rows.isEmpty() || day != today(model)) return model.only()
            val meal = usual.meal.copy(items = edit.items())
            when (msg) {
                Msg.Food.LogAdjusted -> log(meal)
                Msg.Food.RememberPortions -> {
                    if (edit.rows.size != usual.meal.items.size) return model.only()
                    val amounts = meal.items.associate { item ->
                        val id = item.foodId ?: return model.only()
                        id to (item.amount ?: return model.only())
                    }
                    rememberPreference(usual.preference.copy(amounts = amounts), "Usual portions updated")
                }
                is Msg.Food.SaveUsual -> {
                    if (msg.name.isBlank() || meals.size >= MAX_MEALS) return model.only()
                    val saved = mealWithin(meal.copy(id = "meal:${env.newId()}", name = msg.name, picture = msg.picture)) ?: return model.only()
                    sheet(null).withState { it.copy(meals = meals + saved) } and Cmd.Ui(UiEvent.Snackbar("Saved ${saved.name}", tag = FOOD_SNACKBAR))
                }
                else -> model.only()
            }
        }
        Msg.Food.OpenMeals -> if (current == MealSheet.All) model.only() else sheet(MealSheet.All).only()
        Msg.Food.NewMeal -> {
            val entries = entriesOf(model.state.foodLog, day)
            if (entries.isEmpty() || meals.size >= MAX_MEALS) model.only() else sheet(MealSheet.Pick(entries.take(MAX_MEAL_ITEMS).map { it.id })).only()
        }
        is Msg.Food.NewMealOf -> {
            val picked = entriesOf(model.state.foodLog, day).filter { it.id in msg.ids }
            if (picked.isEmpty() || meals.size >= MAX_MEALS) model.only() else sheet(MealSheet.Pick(picked.take(MAX_MEAL_ITEMS).map { it.id })).only()
        }
        is Msg.Food.TogglePick -> {
            val pick = current as? MealSheet.Pick ?: return model.only()
            val order = entriesOf(model.state.foodLog, day).map { it.id }
            if (msg.entryId !in order) return model.only()
            val picked = if (msg.entryId in pick.picked) pick.picked - msg.entryId else pick.picked + msg.entryId
            if (picked.size > MAX_MEAL_ITEMS) return model.only()
            sheet(MealSheet.Pick(order.filter { it in picked })).only()
        }
        is Msg.Food.SaveNewMeal -> {
            val pick = current as? MealSheet.Pick ?: return model.only()
            val entries = entriesOf(model.state.foodLog, day).filter { it.id in pick.picked }
            if (msg.name.isBlank() || entries.isEmpty() || meals.size >= MAX_MEALS) return model.only()
            val meal = mealWithin(Meal("meal:${env.newId()}", msg.name, entries.map(::mealItemOf), msg.picture)) ?: return model.only()
            // Said where it went: the chips of the meals, which log it again with one tap.
            sheet(null).withState { it.copy(meals = it.meals + meal) } and
                Cmd.Ui(UiEvent.Snackbar("Saved ${meal.name}. One tap under Log again adds it.", tag = FOOD_SNACKBAR))
        }
        is Msg.Food.EditMeal -> {
            val meal = meals.firstOrNull { it.id == msg.id } ?: return model.only()
            val edit = MealSheet.Edit(meal.id, meal.items.map { MealRow(it, it.amount) })
            if (current == edit) model.only() else sheet(edit).only()
        }
        is Msg.Food.SetMealAmount -> {
            val edit = current as? MealSheet.Edit ?: return model.only()
            val row = edit.rows.getOrNull(msg.index) ?: return model.only()
            if (row.amount == null) return model.only()
            val amount = if (msg.amount.isFinite()) round1(msg.amount.coerceIn(MIN_AMOUNT, MAX_AMOUNT)) else row.amount
            if (amount == row.amount) model.only() else sheet(edit.copy(rows = edit.rows.mapIndexed { i, it -> if (i == msg.index) it.copy(amount = amount) else it })).only()
        }
        is Msg.Food.RemoveMealItem -> {
            val edit = current as? MealSheet.Edit ?: return model.only()
            if (msg.index !in edit.rows.indices) model.only() else sheet(edit.copy(rows = edit.rows.filterIndexed { i, _ -> i != msg.index })).only()
        }
        is Msg.Food.SaveMeal -> {
            val edit = current as? MealSheet.Edit ?: return model.only()
            if (edit.usual != null) return model.only()
            val old = meals.firstOrNull { it.id == edit.id } ?: return sheet(null).only()
            if (msg.name.isBlank() || edit.rows.isEmpty()) return model.only()
            val items = edit.items()
            val meal = mealWithin(old.copy(name = msg.name, picture = msg.picture, items = items)) ?: return model.only()
            sheet(MealSheet.All).withState { state -> state.copy(meals = state.meals.map { if (it.id == meal.id) meal else it }) }.only()
        }
        is Msg.Food.DeleteMeal -> {
            if (meals.none { it.id == msg.id }) return model.only()
            val stays = !(current is MealSheet.Edit && current.id == msg.id)
            val deleted = model.withState { state -> state.copy(meals = state.meals.filter { it.id != msg.id }) }
            if (stays) deleted.only() else deleted.food { it.copy(sheet = FoodSheet.Meal(MealSheet.All)) }.only()
        }
        is Msg.Food.AddMeal -> {
            val meal = meals.firstOrNull { it.id == msg.id } ?: return model.only()
            log(meal)
        }
        Msg.Food.CopyDayBefore -> {
            if (entriesOf(model.state.foodLog, day).isNotEmpty()) return model.only()
            val before = entriesOf(model.state.foodLog, dayBefore(day))
            if (before.isEmpty()) return model.only()
            val entries = copiedEntries(before, env.newId(), env.now, day)
            added(model, entries.map { it.id }, "Copied ${counted(entries.size, "food")}") { log -> log + entries }
        }
        Msg.Food.UndoAdded -> {
            val ids = model.undo.addedEntries.toSet()
            if (ids.isEmpty()) return model.only()
            model.undo { it.copy(addedEntries = emptyList()) }.withState { state -> state.copy(foodLog = state.foodLog.filter { it.id !in ids }) }.only()
        }
        else -> model.only()
    }
}

/** Preview and logging must use exactly the same numbers, including an unchanged portion. */
fun MealSheet.Edit.items() = rows.map { row ->
    if (row.amount == null || row.amount == row.saved.amount) row.saved else itemWithAmount(row.saved, row.amount)
}

/** Entries [ids] logged by one tap: the log [change]d, Undo offered in a snackbar that says [text]. */
private fun added(model: Model, ids: List<String>, text: String, change: (List<FoodEntry>) -> List<FoodEntry>): Next {
    val felt = if (model.state.settings.haptics) listOf(Cmd.Ui(UiEvent.Haptic(Feel.TAP))) else emptyList()
    return model.withState { it.copy(foodLog = change(it.foodLog)) }.undo { it.copy(addedEntries = ids) } and
        felt + Cmd.Ui(UiEvent.Snackbar(text, actionLabel = "Undo", onAction = Msg.Food.UndoAdded, millis = FOOD_UNDO_MS, tag = FOOD_SNACKBAR))
}
