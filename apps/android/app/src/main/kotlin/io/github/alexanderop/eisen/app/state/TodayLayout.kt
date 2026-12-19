package io.github.alexanderop.eisen.app.state

import kotlinx.serialization.Serializable

/** A null layout keeps the original adaptive Today. An explicitly empty layout is a blank page. */
@Serializable
data class TodayLayout(
    val rows: List<List<String>> = emptyList(),
    val artwork: Boolean = true,
    val level: Boolean = true,
) {
    val pins: List<String> get() = rows.flatten().filterNot { it.startsWith("@") }
    val hasWeighIn: Boolean get() = rows.any { "@weigh" in it }

    fun withWeighIn(show: Boolean): TodayLayout = when {
        show == hasWeighIn -> this
        show -> copy(rows = rows + listOf(listOf("@weigh")))
        else -> copy(rows = rows.map { row -> row.filterNot { it == "@weigh" } }).cleaned()
    }

    /** Empty editor slots never reach disk. Split oversized imported rows without losing their cards. */
    fun cleaned() = copy(rows = rows.flatMap { cleanTodayCards(it).chunked(3) }.filter { it.isNotEmpty() })
}

val AppState.pinnedToday: List<String>
    get() = todayLayout?.pins ?: todayCards.orEmpty()

internal fun Map<String, TodayLayout>.cleanLayouts(): Map<String, TodayLayout> = buildMap {
    for ((name, layout) in this@cleanLayouts) {
        val label = name.trim().take(32)
        if (label.isNotEmpty()) put(label, layout.cleaned())
    }
}
