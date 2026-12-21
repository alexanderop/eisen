package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.workout.*
import java.time.LocalDate

const val MAX_PLAN_WEEKS = 520

fun PlannedVisit.pending() = option != null && !done && !occurrence.entry.skipped

data class RecoverySuggestion(val missed: PlannedVisit, val destination: Long)

/** Count unscheduled training too. A missed lift can't be recovered by doing an extra run. */
fun recoverySuggestion(model: Model): RecoverySuggestion? {
    val today = planningToday(model)
    val days = plannedWeek(model, firstOfWeek(model))
    val upcoming = days.filter { it.day >= today }.flatMap { it.visits }.filter { it.pending() }
    val trained = loggedDays(model)
    val available = days.filter { day ->
        day.day >= today && !day.rest && day.day !in trained && day.visits.isEmpty()
    }
    val open = available.firstOrNull() ?: return null
    val progress = weekProgress(model)
    val missing = days.filter { it.day < today }.flatMap { it.visits }.filter { it.pending() }
    val missed = missing.lastOrNull { visit ->
        val sports = visit.occurrence.entry.target.sports(model)
        val goals = model.state.weeklyGoals.sports.filter { goal -> sports.any { it.equals(goal.sport, true) } }
        if (goals.isEmpty()) progress.first().target - progress.first().done - upcoming.size in 1L..available.size.toLong()
        else goals.any { goal ->
            val done = progress.firstOrNull { it.label == goal.sport }?.done ?: 0L
            val planned = upcoming.sumOf { future ->
                val target = future.occurrence.entry.target
                when {
                    !target.sports(model).any { it.equals(goal.sport, true) } -> 0L
                    !goal.minutes -> 1L
                    else -> target.minutesFor(model, goal.sport).toLong()
                }
            }
            val gap = goal.target - done - planned
            val perDay = if (goal.minutes) visit.occurrence.entry.target.minutesFor(model, goal.sport) else 1
            gap in 1L..(available.size.toLong() * perDay)
        }
    } ?: return null
    return RecoverySuggestion(missed, open.day)
}

private fun loggedDays(model: Model) = with(model.state) {
    (history.map { it.startedAt } + activitySessions.map { it.loggedAt } + timerSessions.map { it.startedAt })
        .filter { it <= model.now }.map { model.epochDay(it) }
}

private fun PlanTarget.sports(model: Model) =
    if (strength) listOf("Strength") else activities(model)?.blocks.orEmpty().map { it.sport }

private fun PlanTarget.minutesFor(model: Model, sport: String): Int =
    if (strength) lifting(model)?.slots.orEmpty().sumOf { it.sets } * 3
    else activities(model)?.blocks.orEmpty().filter { it.sport.equals(sport, true) }.sumOf { it.minutes }

/** Prefer familiar weekdays, then spread the remaining goal over available days. */
fun suggestedDays(model: Model, days: List<PlanDay>): List<Long> {
    val logged = loggedDays(model)
    val available = days.filter { it.day >= planningToday(model) && it.visits.isEmpty() && !it.rest && it.day !in logged }
    val count = model.state.weeklyGoals.workouts -
        days.sumOf { day -> day.visits.count { it.pending() } + logged.count { it == day.day } }
    val weekdays = logged.sortedDescending().take(28).groupingBy { LocalDate.ofEpochDay(it).dayOfWeek }.eachCount()
    val order = listOf(0, 2, 4, 6, 1, 3, 5)
    return available.map { it.day }.sortedWith(compareByDescending<Long> {
        weekdays[LocalDate.ofEpochDay(it).dayOfWeek] ?: 0
    }.thenBy { order.indexOf(LocalDate.ofEpochDay(it).dayOfWeek.value - 1) })
        .take(count.coerceAtLeast(0)).sorted()
}

fun recentPlans(model: Model): List<PlanTarget> {
    val lifts = model.state.history.take(5).mapNotNull { workout ->
        val slots = workout.exercises.mapNotNull slot@{ log ->
            val exercise = findExercise(model, log.id) ?: return@slot null
            slotWithin(Slot(log.id, log.sets.size, log.targetReps), exercise.timed)
        }.distinctBy { it.exerciseId }
        if (slots.isEmpty()) null else workout.startedAt to PlanTarget(workout.routineId, true,
            lift = Routine(workout.routineId, workout.name, slots))
    }
    val sports = model.state.activitySessions.take(5).map { visit ->
        visit.loggedAt to PlanTarget(visit.routineSource ?: DRAFT_KEY, false, activity = visit.routine.forRepeat())
    }
    return (lifts + sports).sortedByDescending { it.first }.map { it.second }.filter { it.option(model) != null }
        .distinctBy { it.option(model)?.title }.take(4)
}

const val DRAFT_KEY = "@new-session"

/** The target as a plan keeps it: under a key of its own when it is new, and without weights, see [atLoads]. */
fun PlanTarget.identified(id: String): PlanTarget {
    if (key != DRAFT_KEY) return withoutLoads()
    val fresh = "plan:$id"
    return copy(key = fresh, lift = lift?.copy(id = fresh)).withoutLoads()
}

fun sportOptions(model: Model): List<PlanTarget> {
    val choices = activityChoices(model.state)
    return (choices.recent + choices.other).filterNot { it.sport == "Strength" }.map {
        PlanTarget(DRAFT_KEY, false, activity = ActivityRoutine(it.sport, listOf(it)))
    }
}

/** User choices always take precedence over this editable starting point. */
fun suggestedTargets(model: Model, count: Int): List<PlanTarget> {
    val saved = planOptions(model).map { it.target }
    val recent = recentPlans(model)
    val pool = (saved + recent + sportOptions(model)).distinctBy { it.option(model)?.title }
    if (pool.isEmpty()) return emptyList()
    val ordered = pool.sortedBy { option ->
        recent.indexOfFirst { it.option(model)?.title == option.option(model)?.title }.takeIf { it >= 0 } ?: Int.MAX_VALUE
    }
    val goals = model.state.weeklyGoals
    val result = mutableListOf<PlanTarget>()
    for (goal in goals.sports) {
        val choices = ordered.filter { it.sports(model).any { sport -> sport.equals(goal.sport, true) } }
        if (choices.isEmpty()) continue
        var left = goal.target
        var index = 0
        while (result.size < count && left > 0) {
            val choice = choices[index++ % choices.size]
            result.add(choice)
            left -= if (goal.minutes) choice.minutesFor(model, goal.sport).coerceAtLeast(1) else 1
        }
    }
    if (goals.cardioMinutes > 0 && result.size < count && result.none { it.sports(model).any { sport -> sport in cardioSports } }) {
        ordered.firstOrNull { it.sports(model).any { sport -> sport in cardioSports } }?.let { result.add(it) }
    }
    val familiar = ordered.filter { it in saved || it in recent }.ifEmpty { ordered }
    val week = List(count) { result.getOrNull(it) ?: familiar[it % familiar.size] }
    // The rotation decides which saved routine comes next, here as on Today and Train. The history only decides how
    // many of the days are for one.
    val lifts = planOptions(model).map { it.target }.filter { it.strength }
    val next = lifts.indexOfFirst { it.key == nextRoutine(model).id }.coerceAtLeast(0)
    var turn = next
    return week.map { if (it in lifts) lifts[turn++ % lifts.size] else it }
}

/** Keep timed intervals intact. Ordinary blocks split the remaining minutes proportionally. */
fun PlanTarget.fitMinutes(model: Model, budget: Int?): PlanTarget {
    val base = snapshot(model)
    if (budget == null || budget <= 0) return base
    base.cardio?.let { return base.copy(cardio = it.copy(minutes = budget)) }
    val lift = base.lift
    if (lift != null) {
        val slots = lift.slots.toMutableList()
        val limit = (budget / 3).coerceAtLeast(slots.size)
        var total = slots.sumOf { it.sets }
        while (total > limit) {
            val index = slots.indices.maxByOrNull { slots[it].sets } ?: break
            slots[index] = slots[index].copy(sets = slots[index].sets - 1)
            total--
        }
        return base.copy(lift = lift.copy(slots = slots))
    }
    val activity = base.activity ?: return base
    val ordinary = activity.blocks.filter { it.tabata == null }
    var remaining = budget - activity.blocks.filter { it.tabata != null }.sumOf { it.minutes }
    var weight = ordinary.sumOf { it.minutes }
    var count = ordinary.size
    if (count == 0 || remaining < count || budget > MAX_ACTIVITY_MINUTES) return base
    return base.copy(activity = activity.copy(blocks = activity.blocks.map { block ->
        if (block.tabata != null) block else {
            count--
            val minutes = ((remaining * block.minutes + weight / 2) / weight).coerceIn(1, remaining - count)
            weight -= block.minutes
            remaining -= minutes
            block.copy(minutes = minutes, seconds = null)
        }
    }))
}
