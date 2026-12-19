package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.TodayLayout

/** Reserved keys keep these distinct from progress card keys, including user-defined lifts. */
enum class TodaySection(val key: String, val title: String, val detail: String) {
    GREETING("@greeting", "Greeting", "Time of day and your name"),
    WORKOUT("@workout", "Workout", "Next session, rest day or workout recap"),
    OPEN("@open", "Open day", "Plan or move a workout on an open day"),
    RECOVERY("@recovery", "After training", "Protein and the next visit after a workout"),
    PLANNER("@planner", "Planner", "Plan the week and adjust weekly goals"),
    WEEK("@week", "This week", "Training days and workout count"),
    FOOD("@food", "Food diary", "Remaining calories, macros and food logging"),
    WEIGH("@weigh", "Weigh-in", "Log weight and check the trend"),
    LAST("@last", "Last activity", "Repeat a previous activity session"),
    BONUS("@bonus", "Workout bonus", "Active calories added to today’s goal"),
    PROGRESS("@progress", "All progress", "Open your stats and charts");

    companion object {
        private val byKey = entries.associateBy { it.key }
        fun of(key: String) = byKey[key]
    }
}

enum class TodayPreset(val label: String) {
    BALANCED("Balanced"), STRENGTH("Strength"), CARDIO("Cardio"), FOOD("Nutrition"), BLANK("Blank");

    fun layout() = TodayLayout(when (this) {
        BALANCED -> listOf(listOf("@greeting"), listOf("@workout"), listOf("@food", "@week"),
            listOf("steps", "weight", "protein"), listOf("@planner"))
        STRENGTH -> listOf(listOf("@workout"), listOf("big-three"),
            listOf("1rm:bench", "rep-records:bench"), listOf("volume", "sessions"), listOf("muscle-sets"),
            listOf("protein", "weight", "streak"), listOf("@planner"))
        CARDIO -> listOf(listOf("steps"), listOf("time", "@bonus"), listOf("training-mix"),
            listOf("running", "sessions", "streak"), listOf("@last"))
        FOOD -> listOf(listOf("@food"), listOf("protein", "weight"), listOf("@bonus", "steps", "@weigh"),
            listOf("top-foods"), listOf("protein-sources"))
        BLANK -> emptyList()
    }, level = this != FOOD && this != BLANK)
}

/** A first edit starts with the person's existing progress cards, including repeats. */
fun originalToday(cards: List<String>, weigh: Boolean, morning: Boolean = true): TodayLayout = TodayLayout(buildList {
    add(listOf("@greeting"))
    add(listOf("@workout"))
    // A legacy pin list can come from an imported backup. Only the dashboard creates section keys.
    val pins = cards.filterNot { it.startsWith("@") }
    if (pins.isNotEmpty()) {
        add(pins.take(1))
        addAll(pins.drop(1).chunked(2))
        add(listOf("@progress"))
    }
    if (weigh && morning) add(listOf("@weigh"))
    add(listOf("@recovery"))
    add(listOf("@open"))
    add(listOf("@planner"))
    add(listOf("@week"))
    add(listOf("@food"))
    if (weigh && !morning) add(listOf("@weigh"))
    add(listOf("@last"))
})

/** Drafts may have empty slots. Shrinking spills only this row's extra cards into a new row. */
fun TodayLayout.resizeRow(row: Int, size: Int): TodayLayout {
    if (row !in rows.indices || size !in 1..3 || rows[row].size == size) return this
    val cards = rows[row].filter(String::isNotEmpty)
    val next = rows.toMutableList()
    next[row] = List(size) { cards.getOrNull(it).orEmpty() }
    if (cards.size > size) next.add(row + 1, cards.drop(size))
    return copy(rows = next)
}

data class TodaySlot(val row: Int, val column: Int)

operator fun TodayLayout.get(slot: TodaySlot) = rows[slot.row][slot.column]

fun TodayLayout.place(slot: TodaySlot, key: String): TodayLayout {
    val row = rows.getOrNull(slot.row) ?: return this
    if (slot.column !in row.indices) return this
    return copy(rows = rows.replaced(slot.row, row.replaced(slot.column, key)))
}

fun TodayLayout.swap(from: TodaySlot, to: TodaySlot): TodayLayout {
    val a = rows.getOrNull(from.row)?.getOrNull(from.column) ?: return this
    val b = rows.getOrNull(to.row)?.getOrNull(to.column) ?: return this
    return place(from, b).place(to, a)
}

fun TodayLayout.moveRow(from: Int, to: Int): TodayLayout =
    if (from in rows.indices && to in rows.indices) copy(rows = rows.moved(from, to)) else this

/** Text both the row editor and a compact dashboard tile can show. */
fun sectionSummary(model: Model, view: TodayView, section: TodaySection): String = when (section) {
    TodaySection.GREETING -> model.state.greetingName.ifBlank { "Today" }
    TodaySection.WORKOUT -> when (view.moment) {
        TodayMoment.REST -> "Rest day"
        TodayMoment.ACTIVE -> "In progress"
        else -> view.recap?.title ?: view.visit?.option?.title ?: nextRoutine(model).name
    }
    TodaySection.OPEN -> "Plan a workout"
    TodaySection.RECOVERY -> todayProtein(model).label
    TodaySection.PLANNER -> view.visit?.option?.title ?: view.next?.option?.title ?: "Plan your week"
    TodaySection.WEEK -> todayRings(model).week.value
    TodaySection.FOOD -> kcalHeadline(foodToday(model))
    TodaySection.WEIGH -> morningReading(model)?.value ?: "Log weight"
    TodaySection.LAST -> model.state.activitySessions.firstOrNull()?.routine?.name ?: "No sessions yet"
    TodaySection.BONUS -> "+${io.github.alexanderop.eisen.feature.food.kcalText(foodToday(model).bonus)} kcal"
    TodaySection.PROGRESS -> "View stats"
}

/** The picker can replace a slot, append beside a card or start a new row without creating a draft hole first. */
internal fun TodayLayout.addOrReplace(slot: TodaySlot, key: String): TodayLayout {
    if (slot == TodaySlot(rows.size, 0)) return copy(rows = rows + listOf(listOf(key)))
    val row = rows.getOrNull(slot.row) ?: return this
    if (slot.column == row.size && row.size < 3) return copy(rows = rows.replaced(slot.row, row + key))
    return place(slot, key)
}

/** Removing one card must not discard empty drop targets the person made in other rows. */
internal fun TodayLayout.removeCard(slot: TodaySlot): TodayLayout {
    val row = rows.getOrNull(slot.row) ?: return this
    if (slot.column !in row.indices) return this
    val rest = row.filterIndexed { i, _ -> i != slot.column }
    return copy(rows = if (rest.isEmpty()) rows.filterIndexed { i, _ -> i != slot.row } else rows.replaced(slot.row, rest))
}
