package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.feature.food.iconOfEntry

data class FoodDiscovery(val name: String, val icons: List<FoodIcon>, val count: Int, val total: Int)

/** Count real foods across the diary, including backdated entries. Undo needs no separate history. */
internal fun Model.discovery(entries: List<FoodEntry>): FoodDiscovery? {
    if (entries.none { it.foodId != null }) return null
    val seen = state.foodLog.mapNotNullTo(mutableSetOf()) { it.foodId }
    val fresh = entries.filter { entry -> entry.foodId?.let(seen::add) == true }
    if (fresh.isEmpty()) return null
    val icons = fresh.take(3).map { iconOfEntry(it, it.foodId?.let { id -> knownFood(this, id) }) }
    return FoodDiscovery(fresh.first().name, icons, fresh.size, seen.size)
}

internal fun Model.foodConfirmation(text: String, entries: List<FoodEntry>, undo: Msg) =
    Cmd.Ui(UiEvent.Snackbar(text, actionLabel = "Undo", onAction = undo, millis = FOOD_UNDO_MS,
        tag = FOOD_SNACKBAR, discovery = discovery(entries)))
