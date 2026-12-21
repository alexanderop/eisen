package io.github.alexanderop.eisen.feature.workout

import kotlinx.serialization.Serializable
import java.time.LocalDate

val cardioActivities = listOf("Cross trainer", "Boxing", "Running", "Bike", "Indoor cycling",
    "Rowing", "Swimming", "Walking", "Jump rope", "Battle rope")

/** An empty shortlist means any cardio. The choice belongs to an occurrence. */
@Serializable
data class CardioPlan(
    val choices: List<String> = emptyList(),
    val minutes: Int? = null,
    val chosen: String? = null,
) {
    val options get() = choices.ifEmpty { cardioActivities }
    fun valid() = (minutes == null || minutes in 1..MAX_ACTIVITY_MINUTES) &&
        choices.size <= cardioActivities.size && choices.distinct() == choices &&
        choices.all { it in cardioActivities } && (chosen == null || chosen in options)

    fun session(): ActivityRoutine? = chosen?.let {
        ActivityRoutine(it, listOf(ActivityBlock(it, minutes ?: 30, cardioBoxing = it == "Boxing")))
    }
}

/** Strength routines have stable ids. Activity routines are uniquely named. */
@Serializable
data class PlanTarget(
    val key: String,
    val strength: Boolean,
    val unavailable: Boolean = false,
    // Optional snapshots keep planned sessions independent of later edits to the library.
    val lift: Routine? = null,
    val activity: ActivityRoutine? = null,
    val rest: Boolean = false,
    val cardio: CardioPlan? = null,
) {
    fun valid(): Boolean = when {
        key.isBlank() -> false
        cardio != null -> !strength && !rest && lift == null && activity == null && cardio.valid()
        rest -> !strength && lift == null && activity == null
        lift != null -> strength && activity == null && lift.id == key && lift.name.isNotBlank() &&
            lift.slots.isNotEmpty() && lift.slots.distinctBy { it.exerciseId }.size == lift.slots.size &&
            lift.slots.all { it.exerciseId.isNotBlank() && it.sets in 1..MAX_SETS && (it.reps == null || it.reps in 1..MAX_HOLD_SECONDS) }
        activity != null -> !strength && validActivityName(key) && activity.valid()
        else -> true
    }
}

/** What to do, not how heavy: a weight copied into a plan is stale after the next workout and missed by a unit change. */
fun Routine.withoutLoads(): Routine = copy(lightNext = false, slots = slots.map { it.copy(plan = null) })

fun PlanTarget.withoutLoads(): PlanTarget = if (lift == null) this else copy(lift = lift.withoutLoads())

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
    /** Inclusive end for the regular dates. A moved occurrence can still land after it. */
    val lastDay: Long? = null,
    val group: String? = null,
)

data class Occurrence(val planId: String, val originalDay: Long, val entry: PlanChange)

private val planDays = LocalDate.of(1, 1, 1).toEpochDay()..LocalDate.of(9999, 12, 31).toEpochDay()

fun TrainingPlan.due(day: Long): Boolean =
    day in planDays && firstDay in planDays && day >= firstDay && (lastDay == null || day <= lastDay) &&
        (day == firstDay || (everyWeeks in 1..2 && (day - firstDay) % (7 * everyWeeks) == 0L))

/** Plans saved before the weights stayed out of them still carry some. */
fun TrainingPlan.withoutLoads(): TrainingPlan =
    copy(target = target.withoutLoads(), changes = changes.mapValues { (_, change) -> change.copy(target = change.target.withoutLoads()) })

fun TrainingPlan.withinLimits(): TrainingPlan? {
    if (id.isBlank() || firstDay !in planDays || !target.valid() || everyWeeks !in 0..2 ||
        (lastDay != null && (lastDay !in planDays || lastDay < firstDay)) ||
        (target.rest && (everyWeeks != 0 || changes.isNotEmpty()))) return null
    return copy(minute = minute?.takeIf { it in 0..1439 }, changes = changes.filter { (original, change) ->
        due(original) && change.day in planDays && change.target.valid() && !change.target.rest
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
