package io.github.alexanderop.eisen.feature.workout

import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Strength routines have stable ids. Activity routines are uniquely named. */
@Serializable
data class PlanTarget(val key: String, val strength: Boolean, val unavailable: Boolean = false)

/** One exception to a recurring plan, keyed by its original local date. */
@Serializable
data class PlanChange(val day: Long, val target: PlanTarget, val skipped: Boolean = false, val minute: Int? = null)

/** Dates are local epoch days, so a change of time zone or a daylight saving transition never shifts a plan. */
@Serializable
data class TrainingPlan(
    val id: String,
    val firstDay: Long,
    val target: PlanTarget,
    val everyWeeks: Int,
    val changes: Map<Long, PlanChange> = emptyMap(),
    /** Local wall time. Older visits and flexible plans have no time. */
    val minute: Int? = null,
)

data class Occurrence(val planId: String, val originalDay: Long, val entry: PlanChange)

private val planDays = LocalDate.of(1, 1, 1).toEpochDay()..LocalDate.of(9999, 12, 31).toEpochDay()

fun TrainingPlan.due(day: Long): Boolean =
    day in planDays && firstDay in planDays && day >= firstDay &&
        (day == firstDay || (everyWeeks in 1..2 && (day - firstDay) % (7 * everyWeeks) == 0L))

fun TrainingPlan.withinLimits(): TrainingPlan? {
    if (id.isBlank() || firstDay !in planDays || target.key.isBlank() || everyWeeks !in 0..2) return null
    return copy(minute = minute?.takeIf { it in 0..1439 }, changes = changes.filter { (original, change) ->
        due(original) && change.day in planDays && change.target.key.isNotBlank()
    }.mapValues { (_, change) -> change.copy(minute = change.minute?.takeIf { it in 0..1439 }) })
}

/** Only materialise the requested days, including visits moved in from outside the window. */
fun occurrences(plan: TrainingPlan, days: LongRange): List<Occurrence> {
    val regular = days.filter { plan.due(it) && it !in plan.changes }
        .map { Occurrence(plan.id, it, PlanChange(it, plan.target, minute = plan.minute)) }
    val changed = plan.changes.filterValues { it.day in days }.map { (original, value) -> Occurrence(plan.id, original, value) }
    return regular + changed
}

const val DEFAULT_WORKOUT_GOAL = 3
const val MAX_WEEKLY_SESSIONS = 99
const val MAX_WEEKLY_MINUTES = 7 * MAX_ACTIVITY_MINUTES

@Serializable
data class SportGoal(val sport: String, val target: Int, val minutes: Boolean = false)

@Serializable
data class WeeklyGoals(
    val workouts: Int = DEFAULT_WORKOUT_GOAL,
    val activeDays: Int = 0,
    val proteinDays: Int = 0,
    val cardioMinutes: Int = 0,
    val sports: List<SportGoal> = emptyList(),
)

fun WeeklyGoals.withinLimits() = copy(
    workouts = workouts.coerceIn(1, MAX_WEEKLY_SESSIONS),
    activeDays = activeDays.coerceIn(0, 7),
    proteinDays = proteinDays.coerceIn(0, 7),
    cardioMinutes = cardioMinutes.coerceIn(0, MAX_WEEKLY_MINUTES),
    sports = sports.filter { validActivityName(it.sport) && it.target in 1..(if (it.minutes) MAX_WEEKLY_MINUTES else MAX_WEEKLY_SESSIONS) }
        .distinctBy { it.sport.lowercase() },
)
