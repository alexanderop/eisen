package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.TodayLayout
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.macroText
import io.github.alexanderop.eisen.feature.workout.activityDuration
import io.github.alexanderop.eisen.feature.workout.minutes
import io.github.alexanderop.eisen.feature.workout.defaultRoutines

/** Reserved keys keep these distinct from progress card keys, including user-defined lifts. */
enum class TodaySection(val key: String, val title: String, val detail: String) {
    GREETING("@greeting", "Greeting", "Time of day and your name"),
    WORKOUT("@workout", "Workout", "Next session, rest day or workout recap"),
    START("@start", "Start training", "Start empty or create a routine"),
    OPEN("@open", "Open day", "Plan or move a workout on an open day"),
    RECOVERY("@recovery", "After training", "Protein and the next visit after a workout"),
    PLANNER("@planner", "Planner", "Plan the week and adjust weekly goals"),
    WEEK("@week", "This week", "Training days and workout count"),
    FOOD("@food", "Food diary", "Remaining calories, macros and food logging"),
    WEIGH("@weigh", "Weigh-in", "Log weight and check the trend"),
    LAST("@last", "Last activity", "Repeat a previous activity session"),
    BONUS("@bonus", "Workout bonus", "Active calories added to today’s goal"),
    PROGRESS("@progress", "All progress", "Open your stats and charts"),
    HABITS("@habits", "Habits", "Your daily routines and weekly targets");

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
            listOf("1rm:bench", "rep-records:bench"), listOf("volume", "sessions"), listOf("muscle-sets"), listOf("strength-profile"),
            listOf("protein", "weight", "streak"), listOf("@planner"))
        CARDIO -> listOf(listOf("steps"), listOf("time", "@bonus"), listOf("training-mix"),
            listOf("running", "sessions", "streak"), listOf("@last"))
        FOOD -> listOf(listOf("@food"), listOf("protein", "weight"), listOf("@bonus", "steps", "@weigh"),
            listOf("top-foods"), listOf("protein-sources"))
        BLANK -> emptyList()
    }, level = this != FOOD && this != BLANK)
}

/** Give the three starting choices priority on a clean dashboard, without moving existing logs or plans. */
fun Model.adaptiveToday(cards: List<String>, morning: Boolean): TodayLayout {
    val firstVisit = firstLaunch && cards.isEmpty() && state.plan.isEmpty() && state.routines == defaultRoutines()
    return originalToday(cards, state.morningWeighIn, morning, showStart = state.history.isEmpty(), startFirst = firstVisit,
        prioritizeFood = state.foodLog.isNotEmpty(), prioritizeHabits = state.habits.isNotEmpty())
}

/** A first edit starts with the person's existing progress cards, including repeats. */
fun originalToday(
    cards: List<String>, weigh: Boolean, morning: Boolean = true, showStart: Boolean = false, startFirst: Boolean = false,
    prioritizeFood: Boolean = false, prioritizeHabits: Boolean = false,
): TodayLayout = TodayLayout(buildList {
    add(listOf("@greeting"))
    if (showStart && startFirst) add(listOf("@start"))
    add(listOf("@workout"))
    // Once someone keeps habits they are ticked daily. Before that the card only offers the first one, further down.
    if (prioritizeHabits) add(listOf("@habits"))
    // A legacy pin list can come from an imported backup. Only the dashboard creates section keys.
    val pins = cards.filterNot { it.startsWith("@") }
    if (pins.isNotEmpty()) {
        add(pins.take(1))
        addAll(pins.drop(1).chunked(2))
        add(listOf("@progress"))
    }
    // A first workout shortcut must not displace metrics the lifter already featured.
    if (showStart && !startFirst) add(listOf("@start"))
    if (prioritizeFood) add(listOf("@food"))
    if (weigh && morning) add(listOf("@weigh"))
    add(listOf("@recovery"))
    add(listOf("@open"))
    add(listOf("@planner"))
    add(listOf("@week"))
    if (!prioritizeFood) add(listOf("@food"))
    if (weigh && !morning) add(listOf("@weigh"))
    if (!prioritizeHabits) add(listOf("@habits"))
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

/** Short hint for a third of a row and supporting detail for a half. */
internal data class SectionTile(val value: String, val hint: String, val detail: String, val fraction: Float? = null)

internal fun sectionTile(model: Model, view: TodayView, section: TodaySection, formatTime: (Int) -> String): SectionTile {
    val plan = view.visit ?: view.next
    val date = plan?.occurrence?.entry?.let { entry ->
        val day = if (entry.day == planningToday(model)) "Today" else planDayLabel(entry.day)
        listOfNotNull(day, entry.minute?.let(formatTime)).joinToString(" · ")
    }
    return when (section) {
        TodaySection.GREETING -> {
            val greeting = when (view.moment) {
                TodayMoment.REST -> "Rest day"
                TodayMoment.READY -> "Ready to train?"
                TodayMoment.ACTIVE -> "In progress"
                TodayMoment.FINISHED -> "Nice work"
                TodayMoment.PLAN -> when {
                    localMinute(model) < 720 -> "Morning"
                    localMinute(model) < 1020 -> "Afternoon"
                    else -> "Evening"
                }
            }
            val name = model.state.greetingName
            val today = planDayLabel(planningToday(model))
            SectionTile(greeting, name.ifBlank { today }, listOf(name, today).filter(String::isNotBlank).joinToString(" · "))
        }
        TodaySection.START -> SectionTile("Start training", "Start empty", "Create routine")
        TodaySection.WORKOUT -> when {
            view.moment == TodayMoment.REST -> SectionTile("Rest day", date ?: "View plan", plan?.option?.title ?: "View weekly plan")
            view.recap != null -> SectionTile(view.recap.title, "Finished", "Finished · ${activityDuration(view.recap.seconds)}")
            view.visit != null -> SectionTile(view.visit.option?.title ?: "Workout",
                view.visit.occurrence.entry.minute?.let(formatTime) ?: "Today",
                listOfNotNull(date, view.visit.option?.detail).joinToString(" · "))
            else -> {
                val next = nextRoutine(model)
                val moves = counted(next.slots.size, "exercise")
                SectionTile(next.name, moves, "$moves · ${counted(next.slots.sumOf { it.sets }, "set")}")
            }
        }
        TodaySection.OPEN -> SectionTile("Plan a workout", "Today", plan?.option?.title?.let { "Next · $it" } ?: "Plan your next workout")
        TodaySection.RECOVERY -> {
            val protein = todayProtein(model)
            SectionTile(protein.label, "Protein", "Protein · ${view.visit?.option?.title ?: "Log food"}", protein.progress)
        }
        TodaySection.PLANNER -> SectionTile(plan?.option?.title ?: "Plan a session", date ?: "This week",
            date ?: "Weekly goal · ${counted(model.state.weeklyGoals.workouts, "workout")}")
        TodaySection.WEEK -> {
            val week = weekRing(model)
            val days = trainingDays(model).count { it.trained }
            SectionTile(week.value, "Workouts", "Workouts · ${counted(days, "active day")}", week.fraction)
        }
        TodaySection.FOOD, TodaySection.BONUS -> {
            val day = foodToday(model)
            val fraction = day.goal.kcal?.takeIf { it > 0 }?.let { day.totals.kcal.toFloat() / it }
            if (section == TodaySection.FOOD) {
                val kcal = calorieRing(day)
                val protein = macroText(day.totals.protein, dailyProteinGrams(model.state))
                val extra = extraToday(model)?.kcal?.takeIf { it != 0 }
                SectionTile(kcal.value, kcal.label, "${kcal.label} · " + if (extra != null) "${signedKcal(extra)} today" else "Protein $protein", fraction)
            } else {
                val target = day.goal.kcal
                when {
                    target == null -> SectionTile("No bonus yet", "No kcal goal", "Set a calorie goal in Food")
                    day.bonus == 0 -> SectionTile("No bonus yet", "Today", "No workout calories added today")
                    else -> SectionTile("+${kcalText(day.bonus)} kcal", "Added today", "Today’s target · ${kcalText(target)} kcal")
                }
            }
        }
        TodaySection.WEIGH -> {
            val reading = morningReading(model)
            val hint = when {
                reading == null -> "First entry"
                reading.logged -> "Today"
                else -> "Last entry"
            }
            SectionTile(reading?.value ?: "Log weight", hint, weightCard(model)?.let { "$hint · Trend ${it.trend}" } ?: "Start your weight trend")
        }
        TodaySection.LAST -> {
            val last = model.state.activitySessions.firstOrNull()?.routine
            val duration = last?.let { "${it.minutes} min" } ?: "No sessions"
            SectionTile(last?.name ?: "No activity", duration, "Repeat · $duration")
        }
        TodaySection.HABITS -> {
            val due = habitsToday(model)
            val done = due.count { habitDoneToday(model, it) }
            if (due.isEmpty()) SectionTile("Habits", "Today", "View or create a habit")
            else SectionTile("$done / ${due.size}", "Today", "Daily and weekly habits", done.toFloat() / due.size)
        }
        TodaySection.PROGRESS -> {
            val stats = trainingStats(model.state, model.now)
            SectionTile(counted(stats?.lastWeek ?: 0, "session"), "Last 7 days",
                "Last 7 days · ${stats?.total ?: 0} all time")
        }
    }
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
