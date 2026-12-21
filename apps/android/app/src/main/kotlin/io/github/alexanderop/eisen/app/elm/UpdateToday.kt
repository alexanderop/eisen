package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.TodayLayout
import io.github.alexanderop.eisen.core.counted

/** What Today shows as saved: pins on the adaptive page or a customized grid. */
data class TodayPins(val cards: List<String>?, val layout: TodayLayout?)

/** Undo brings [before] back exactly, and only while Today is still [after]. `follow` drops it after any other edit. */
data class Unpinned(val before: TodayPins, val after: TodayPins)

const val TODAY_SNACKBAR = "today"

internal fun AppState.todayPins() = TodayPins(todayCards, todayLayout)

/** Saves an edit of Today. One that only takes pins away, from any screen, can be undone. */
internal fun editToday(model: Model, change: (AppState) -> AppState): Next {
    val changed = model.withState(change)
    val edit = Unpinned(model.state.todayPins(), changed.state.todayPins())
    val gone = edit.removed()
    if (gone.isEmpty()) return changed.only()
    return changed.undo { it.copy(unpinned = edit) } and
        recordDeleted("${removedName(model, gone)} removed from Today", Msg.Home.UndoUnpin, TODAY_SNACKBAR)
}

internal fun undoUnpin(model: Model): Next {
    val before = model.undo.unpinned?.before ?: return model.only()
    return model.undo { it.copy(unpinned = null) }
        .withState { it.copy(todayCards = before.cards, todayLayout = before.layout) }.only()
}

/** The pins this edit took away, every copy. Empty when it added, moved or replaced anything as well. */
private fun Unpinned.removed(): List<String> {
    val old = before.layout
    val new = after.layout
    if ((old == null) != (new == null) || old?.copy(rows = emptyList()) != new?.copy(rows = emptyList())) return emptyList()
    val oldRows = old?.rows ?: listOf(before.cards.orEmpty())
    val newRows = new?.rows ?: listOf(after.cards.orEmpty())
    var row = 0
    for (keys in oldRows) if (row < newRows.size && newRows[row].isLeftOf(keys)) row++
    if (row < newRows.size) return emptyList()
    val gone = oldRows.flatten().toMutableList()
    for (key in newRows.flatten()) gone.remove(key)
    return if (gone.any { it.startsWith("@") }) emptyList() else gone
}

/** True when removing keys from [all] can give this list, with the order kept. */
private fun List<String>.isLeftOf(all: List<String>): Boolean {
    var at = 0
    for (key in all) if (at < size && this[at] == key) at++
    return at == size
}

/** A key without a card (its exercise was deleted) was not on screen, so it is not named. */
private fun removedName(model: Model, gone: List<String>): String {
    val byKey = progressCards(model).byKey
    val cards = gone.mapNotNull(byKey::get)
    val card = cards.firstOrNull() ?: return "Card"
    if (cards.any { it.key != card.key }) return counted(cards.size, "card")
    val name = listOfNotNull(card.title, card.insight?.subject).joinToString(" · ")
    return if (cards.size == 1) name else "${cards.size} copies of $name"
}
