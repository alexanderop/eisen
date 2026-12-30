package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.timer.sameTimer
import io.github.alexanderop.eisen.feature.workout.*
import io.github.alexanderop.eisen.feature.food.*
import java.time.Instant
import java.time.LocalDate

fun localMinute(model: Model) = minuteOfDay(model.now, model.zone)

data class TodayProtein(val label: String, val progress: Float?)

fun todayProtein(model: Model): TodayProtein {
    val eaten = foodToday(model).totals.protein
    val goal = dailyProteinGrams(model.state)
    return TodayProtein(macroText(eaten, goal), goal?.let { (eaten / it).toFloat().coerceIn(0f, 1f) })
}

data class MorningReading(val logged: Boolean, val value: String)

fun morningReading(model: Model): MorningReading? {
    val day = today(model)
    val weight = weightUpTo(model.state.weights, day) ?: return null
    return MorningReading(weight.day == day, bodyEntryText(weight.kg, model.settings.unit))
}

enum class TodayMoment { PLAN, READY, ACTIVE, FINISHED, REST }

data class VisitRecap(
    val title: String, val seconds: Int, val previousSeconds: Int? = null,
    val blocks: List<ActivityBlock> = emptyList(), val workout: Workout? = null,
    val previousBlocks: List<ActivityBlock> = emptyList(),
    val endedAt: Long = 0,
    val short: Boolean = false,
    val calorieSession: CalorieSession? = null,
)

data class TodayView(
    val moment: TodayMoment, val visit: PlannedVisit? = null, val recap: VisitRecap? = null,
    val next: PlannedVisit? = null, val yesterday: VisitRecap? = null,
)

private fun latestVisit(model: Model, day: Long): VisitRecap? {
    val state = model.state
    fun onDay(at: Long) = at <= model.now && Instant.ofEpochMilli(at).atZone(model.zone).toLocalDate().toEpochDay() == day
    val workout = state.history.filter { onDay(it.finishedAt ?: it.startedAt) }.maxByOrNull { it.finishedAt ?: it.startedAt }
    val session = state.activitySessions.filter { onDay(it.finishedAt ?: it.loggedAt) }.maxByOrNull { it.finishedAt ?: it.loggedAt }
    val timer = state.timerSessions.filter { onDay(it.finishedAt) }.maxByOrNull { it.finishedAt }
    val latest = listOfNotNull(workout?.finishedAt ?: workout?.startedAt, session?.finishedAt ?: session?.loggedAt, timer?.finishedAt).maxOrNull() ?: return null
    if (session != null && latest == (session.finishedAt ?: session.loggedAt)) {
        return activityRecap(model, session)
    }
    if (timer != null && latest == timer.finishedAt) {
        val prior = state.timerSessions.filter { it.startedAt < timer.startedAt && it.config.sameTimer(timer.config) }.maxByOrNull { it.startedAt }
        return VisitRecap(timer.name, timer.seconds, prior?.seconds)
    }
    return workout?.let(::strengthRecap)
}

internal fun strengthRecap(workout: Workout) = VisitRecap(
    workout.name, (durationMinutes(workout) ?: 1).toInt() * 60, workout = workout,
    endedAt = workout.finishedAt ?: workout.startedAt, calorieSession = CalorieSession.Lift(workout.id),
    short = workout.exercises.any { log -> log.sets.any { it == null } },
)

internal fun activityRecap(model: Model, session: ActivitySession, short: Boolean = false): VisitRecap {
    val prior = model.state.activitySessions.filter { it.loggedAt < session.loggedAt &&
        if (session.routineSource != null) it.routineSource == session.routineSource
        else it.routine.blocks.map { b -> b.sport } == session.routine.blocks.map { b -> b.sport }
    }.maxByOrNull { it.loggedAt }
    fun seconds(s: ActivitySession) = s.routine.blocks.sumOf { it.durationSeconds }
    return VisitRecap(session.routine.name, seconds(session), prior?.let(::seconds), session.routine.blocks,
        previousBlocks = prior?.routine?.blocks.orEmpty(), endedAt = session.finishedAt ?: session.loggedAt,
        short = short || seconds(session) < 20 * 60, calorieSession = CalorieSession.Activity(session.id))
}

// Include moved dates even when the original series is over, and skip only the edited occurrences.
internal fun upcoming(model: Model, today: Long): PlannedVisit? {
    val visits = buildList {
        for (plan in model.state.plan) {
            fun addDate(original: Long, entry: PlanChange) {
                val option = entry.target.option(model) ?: return
                if (!entry.skipped && entry.day > today) add(PlannedVisit(Occurrence(plan.id, original, entry), option, plan.everyWeeks, false))
            }
            plan.changes.forEach { (original, change) -> addDate(original, change) }
            val step = plan.everyWeeks * 7
            var date = plan.firstDay
            if (step > 0) {
                if (date <= today) date += ((today - date) / step + 1) * step
                while (date in plan.changes) date += step
            }
            if (date !in plan.changes && plan.due(date)) addDate(date, PlanChange(date, plan.target, minute = plan.minute))
        }
    }
    return visits.minWithOrNull(compareBy({ it.occurrence.entry.day }, { it.occurrence.entry.minute ?: 1440 }))
}

private fun startWindow(model: Model, day: Long, minute: Int): Long =
    LocalDate.ofEpochDay(day).atStartOfDay().plusMinutes(minute.toLong()).atZone(model.zone)
        .toInstant().toEpochMilli() - 15 * 60_000L

fun todayView(model: Model): TodayView {
    val state = model.state
    if (state.active != null || state.liveTraining?.reviewing == false) return TodayView(TodayMoment.ACTIVE)
    val today = planningToday(model)
    val schedule = if (state.plan.isEmpty()) null else plannedWeek(model, today).first()
    val remaining = schedule?.visits.orEmpty()
        .filter { !it.done && it.option != null && !it.occurrence.entry.skipped }
    // A missed morning visit should not cover an evening visit when its turn arrives.
    val ready = remaining.lastOrNull { visit ->
        visit.occurrence.entry.minute?.let { model.now >= startWindow(model, today, it) } == true
    }
    if (ready != null) return TodayView(TodayMoment.READY, ready)
    val visit = remaining.firstOrNull()
    val last = latestVisit(model, today)
    if (last != null) return TodayView(TodayMoment.FINISHED, visit, last)
    if (visit != null) return TodayView(TodayMoment.PLAN, visit)
    val next = if (state.plan.isEmpty()) null else upcoming(model, today)
    if (schedule?.rest == true) return TodayView(TodayMoment.REST, next = next, yesterday = latestVisit(model, today - 1))
    return TodayView(TodayMoment.PLAN, next = next)
}

/** Refresh a stationary Today screen only when its greeting, date or start action can change. */
internal fun nextTodayChange(model: Model): Long {
    val local = Instant.ofEpochMilli(model.now).atZone(model.zone).toLocalDate()
    val times = listOf(local.atTime(12, 0), local.atTime(17, 0), local.atTime(20, 0), local.plusDays(1).atStartOfDay())
    val change = times.map { it.atZone(model.zone).toInstant().toEpochMilli() }.first { it > model.now }
    if (model.state.plan.isEmpty()) return change
    val day = local.toEpochDay()
    return model.state.plan.asSequence().flatMap { occurrences(it, day..day) }
        .mapNotNull { it.entry.minute }.map { startWindow(model, day, it) }
        .filter { it > model.now }.minOrNull()?.coerceAtMost(change) ?: change
}
