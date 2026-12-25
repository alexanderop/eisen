package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.feature.workout.durationMinutes
import io.github.alexanderop.eisen.feature.workout.Routine
import io.github.alexanderop.eisen.feature.workout.defaultRoutines
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** What the Train tab shows. The planner and the library are children of the overview: Back returns to it. */
enum class TrainPage { OVERVIEW, STRENGTH, CARDIO, PLAN, EXERCISES }

data class TrainDay(val name: String, val date: Int, val trained: Boolean, val planned: Boolean, val today: Boolean)

/** Monday to Sunday: what was trained, and what is still planned from today on. */
fun trainWeek(model: Model): List<TrainDay> {
    val now = planningToday(model)
    return plannedWeek(model, firstOfWeek(model)).zip(trainingDays(model)) { plan, day ->
        val date = LocalDate.ofEpochDay(plan.day)
        TrainDay(
            name = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
            date = date.dayOfMonth,
            trained = day.trained,
            planned = plan.day >= now && plan.visits.any { it.pending() },
            today = day.today,
        )
    }
}

fun describeWeek(days: List<TrainDay>): String {
    fun names(which: (TrainDay) -> Boolean) = days.filter(which).joinToString { it.name }
    val trained = names { it.trained }
    val planned = names { it.planned }
    return listOfNotNull(
        trained.takeIf { it.isNotEmpty() }?.let { "Trained $it." },
        planned.takeIf { it.isNotEmpty() }?.let { "Planned $it." },
    ).joinToString(" ").ifEmpty { "Nothing trained or planned this week." }
}

/** "4 exercises · 18 sets · 5 days ago, 52 min". A routine never finished has only its size. */
fun routineFacts(model: Model, routine: Routine, sets: Boolean = true): String {
    val last = model.state.history.filter { it.routineId == routine.id && it.startedAt <= model.now }.maxByOrNull { it.startedAt }
    val visit = last?.let {
        val ago = daysAgoText(planningToday(model) - model.epochDay(it.startedAt))
        listOfNotNull(ago, durationMinutes(it)?.takeIf { minutes -> sets && minutes > 0 }?.let { minutes -> "$minutes min" }).joinToString()
    }
    return listOfNotNull(
        counted(routine.slots.size, "exercise"),
        counted(routine.slots.sumOf { it.sets }, "set").takeIf { sets },
        visit,
    ).joinToString(" · ")
}

/** Nothing logged or planned and only the samples to pick from: the overview offers ways to begin instead of a week. */
fun firstTraining(model: Model): Boolean =
    trainingTimes(model.state).isEmpty() && model.state.plan.isEmpty() && model.state.routines == defaultRoutines()
