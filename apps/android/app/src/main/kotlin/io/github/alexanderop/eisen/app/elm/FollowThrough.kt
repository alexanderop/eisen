package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.food.minuteOfDay
import io.github.alexanderop.eisen.feature.workout.PlanTarget
import kotlin.math.abs
import kotlin.math.roundToInt

enum class VisitStatus(val label: String) {
    COMPLETED("Completed"), MISSED("Missed"), EXTRA("Extra"), SKIPPED("Skipped"),

    /** Today's visit before its time. A flexible one has the whole day. */
    PENDING("Not due yet"),
}

data class FollowVisit(val day: Long, val name: String, val status: VisitStatus) {
    val label get() = planDayLabel(day)
}

/** Four weeks of planned visits and the sessions beyond them, oldest first. */
data class FollowPeriod(val first: Long, val visits: List<FollowVisit>) {
    val last get() = first + FOLLOW_DAYS - 1
    val label get() = "${planDayLabel(first)} – ${planDayLabel(last)}"
    fun count(status: VisitStatus) = visits.count { it.status == status }
    val completedVisits = count(VisitStatus.COMPLETED)
    val missed = count(VisitStatus.MISSED)
    val extra = count(VisitStatus.EXTRA)

    // A skipped visit was called off and a pending one can still happen. Neither counts for or against the lifter.
    val due = completedVisits + missed
    val fraction = if (due == 0) null else completedVisits.toFloat() / due
    val result get() = "$completedVisits of $due"
}

data class FollowThrough(val current: FollowPeriod, val previous: FollowPeriod) : TrainingInsight {
    val visits get() = current.completedVisits
    val due get() = current.due
    val extra get() = current.extra
    val fraction get() = current.fraction

    /** Percentage points, so a month with more planned visits stays comparable. */
    val change: Int? = current.fraction?.let { now -> previous.fraction?.let { ((now - it) * 100).roundToInt() } }
    val comparison get() = when {
        change == null -> null
        change == 0 -> "Same rate as the previous 28 days"
        else -> "${if (change > 0) "+" else "−"}${abs(change)} points vs the previous 28 days"
    }
    val lastMissed get() = current.visits.lastOrNull { it.status == VisitStatus.MISSED }
    override val headline = if (due == 0) "No visits due" else "$visits of $due completed"
}

internal const val FOLLOW_DAYS = 28L

/** [target] is null for a session no plan can ask for, such as a timer. */
private class LoggedSession(val at: Long, val name: String, val target: PlanTarget?)

internal fun followThrough(model: Model): FollowThrough {
    val today = planningToday(model)
    val start = today - 2 * FOLLOW_DAYS + 1
    val logged = buildList<LoggedSession> {
        model.state.history.forEach { add(LoggedSession(it.startedAt, it.name, PlanTarget(it.routineId, strength = true))) }
        model.state.timerSessions.forEach { add(LoggedSession(it.startedAt, it.name, null)) }
        for (session in model.state.activitySessions) {
            add(LoggedSession(session.loggedAt, session.routine.name, session.routineSource?.let { key -> PlanTarget(key, strength = false) }))
        }
    }.filter { it.at <= model.now }.groupBy { model.epochDay(it.at) }.filterKeys { it in start..today }
    return FollowThrough(followPeriod(model, today - FOLLOW_DAYS + 1, logged), followPeriod(model, start, logged))
}

private fun followPeriod(model: Model, first: Long, logged: Map<Long, List<LoggedSession>>): FollowPeriod {
    val today = planningToday(model)
    val minute = localMinute(model)
    val planned = if (model.state.plan.isEmpty()) emptyList() else
        (0 until FOLLOW_DAYS step 7).flatMap { plannedWeek(model, first + it) }.flatMap { it.visits }
    fun PlannedVisit.target() = occurrence.entry.target.let { PlanTarget(it.key, it.strength) }
    val completed = planned.filter { it.done }.groupingBy { it.occurrence.entry.day to it.target() }.eachCount()

    class Timed(val visit: FollowVisit, val minute: Int)
    val visits = planned.map { visit ->
        val entry = visit.occurrence.entry
        // A deleted routine leaves no title behind, but its logged session still has one.
        val name = visit.option?.title ?: entry.target.lift?.name ?: entry.target.activity?.name
            ?: logged[entry.day]?.firstOrNull { it.target == visit.target() }?.name ?: "Planned visit"
        val status = when {
            visit.done -> VisitStatus.COMPLETED
            entry.skipped -> VisitStatus.SKIPPED
            entry.day < today || (entry.minute ?: 1440) <= minute -> VisitStatus.MISSED
            else -> VisitStatus.PENDING
        }
        Timed(FollowVisit(entry.day, name, status), entry.minute ?: 1440)
    }
    val extras = (first until first + FOLLOW_DAYS).flatMap { day ->
        logged[day].orEmpty().groupBy { it.target }.flatMap { (target, sessions) ->
            val used = target?.let { completed[day to it] } ?: 0
            sessions.sortedBy { it.at }.drop(used).map {
                Timed(FollowVisit(day, it.name, VisitStatus.EXTRA), minuteOfDay(it.at, model.zone))
            }
        }
    }
    return FollowPeriod(first, (visits + extras).sortedWith(compareBy<Timed>({ it.visit.day }, { it.minute })).map { it.visit })
}
