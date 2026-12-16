package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.feature.food.dayDate
import io.github.alexanderop.eisen.feature.food.totalsOf
import io.github.alexanderop.eisen.feature.workout.*
import java.time.Instant
import java.time.LocalDate

data class PlanOption(val target: PlanTarget, val title: String, val detail: String)
data class PlannedVisit(val occurrence: Occurrence, val option: PlanOption?, val everyWeeks: Int, val done: Boolean)
data class PlanDay(val day: Long, val label: String, val visits: List<PlannedVisit>)

fun planOptions(model: Model): List<PlanOption> {
    val strength = model.state.routines.filter { routine -> routine.slots.any { findExercise(model, it.exerciseId) != null } }
    return strength.map { PlanOption(PlanTarget(it.id, strength = true), it.name, "Strength") } +
        model.state.activityRoutines.map { PlanOption(PlanTarget(it.name, strength = false), it.name, "${it.minutes} min") }
}

private fun Model.epochDay(at: Long): Long = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toEpochDay()

fun planningToday(model: Model): Long = model.epochDay(model.now)

fun firstOfWeek(model: Model): Long {
    val day = planningToday(model)
    return day - LocalDate.ofEpochDay(day).dayOfWeek.value + 1
}

fun planDayLabel(day: Long): String = dayDate(LocalDate.ofEpochDay(day).toString()).substringBeforeLast(',')

/** A single logged visit can complete only one matching slot, even if a routine was planned twice that day. */
fun plannedWeek(model: Model, first: Long): List<PlanDay> {
    val days = first..first + 6
    val scheduled = model.state.plan.flatMap { plan ->
        occurrences(plan, days).map { occurrence -> occurrence to plan.everyWeeks }
    }.groupBy { it.first.entry.day }
    val options = planOptions(model).associateBy { it.target }
    val finished = mutableMapOf<Pair<Long, PlanTarget>, Int>()
    fun record(at: Long, target: PlanTarget) {
        val day = model.epochDay(at)
        if (day in days) {
            val key = day to target
            finished[key] = (finished[key] ?: 0) + 1
        }
    }
    if (scheduled.isNotEmpty()) {
        model.state.history.forEach { record(it.startedAt, PlanTarget(it.routineId, strength = true)) }
        model.state.activitySessions.forEach { session ->
            session.routineSource?.let { record(session.loggedAt, PlanTarget(it, strength = false)) }
        }
    }
    return days.map { day ->
        val visits = scheduled[day].orEmpty().sortedBy { it.first.entry.minute ?: 1440 }.map { (occurrence, interval) ->
            val target = occurrence.entry.target
            val key = day to target
            val remaining = finished[key] ?: 0
            val done = !occurrence.entry.skipped && remaining > 0
            if (done) finished[key] = remaining - 1
            PlannedVisit(occurrence, options[target], interval, done)
        }
        PlanDay(day, planDayLabel(day), visits)
    }
}

/** A later routine with the same name must not take over a forgotten routine's dates. */
fun AppState.forgetPlannedActivity(name: String): AppState {
    val forgotten = PlanTarget(name, strength = false)
    fun detached(target: PlanTarget) = if (target == forgotten) target.copy(unavailable = true) else target
    return copy(plan = plan.map { slot ->
        slot.copy(
            target = detached(slot.target),
            changes = slot.changes.mapValues { (_, change) -> change.copy(target = detached(change.target)) },
        )
    })
}

internal fun planning(msg: Msg.Planning, model: Model, env: Env): Next {
    val plans = model.state.plan
    fun save(items: List<TrainingPlan>): Next = model.withState { it.copy(plan = items) }.only()
    fun known(target: PlanTarget) = planOptions(model).any { it.target == target }

    return when (msg) {
        is Msg.Planning.Schedule -> {
            if (!known(msg.target)) return model.only()
            val plan = TrainingPlan(env.newId(), msg.day, msg.target, msg.everyWeeks, minute = msg.minute).withinLimits() ?: return model.only()
            if (plans.any { it.id == plan.id }) return model.only()
            save(plans + plan)
        }
        is Msg.Planning.Remove -> if (plans.none { it.id == msg.planId }) model.only()
            else save(plans.filterNot { it.id == msg.planId })
        is Msg.Planning.Change -> {
            val (id, original, old) = msg.occurrence
            val plan = plans.find { it.id == id } ?: return model.only()
            if (!plan.due(original) || (plan.changes[original] ?: PlanChange(original, plan.target, minute = plan.minute)) != old) return model.only()
            if (msg.entry.target != old.target && !known(msg.entry.target)) return model.only()
            val changes = if (msg.entry == PlanChange(original, plan.target, minute = plan.minute)) plan.changes - original
                else plan.changes + (original to msg.entry)
            val changed = plan.copy(changes = changes)
            if (changed.withinLimits() != changed || changed == plan) return model.only()
            save(plans.map { if (it.id == id) changed else it })
        }
        is Msg.Planning.Start -> {
            val today = model.epochDay(env.now)
            if (msg.occurrence.entry.day != today || msg.occurrence.entry.skipped) return model.only()
            val visit = plannedWeek(model, today).first().visits.find { it.occurrence == msg.occurrence } ?: return model.only()
            if (visit.done || visit.option == null || model.activityDraft != null || model.timer != null ||
                model.state.liveTraining != null) return model.only()
            val target = visit.option.target
            if (target.strength) {
                if (model.state.active != null) return model.only()
                workout(WorkoutEvent.Start, model.withState { it.copy(nextRoutineId = target.key) }, env)
            } else {
                val routine = model.state.activityRoutines.find { it.name == target.key } ?: return model.only()
                val prepared = model.copy(activityDraft = ActivityDraft(routine.forRepeat().blocks, routine.name,
                    routineSource = routine.name, planning = visit.occurrence.entry.minute != null), now = env.now)
                if (msg.directly) liveUpdate(Msg.Live.Start, prepared, env) else prepared.only()
            }
        }
        is Msg.Planning.Goals -> {
            if (msg.value == model.state.weeklyGoals || msg.value != msg.value.withinLimits()) return model.only()
            model.withState { it.copy(weeklyGoals = msg.value) }.only()
        }
    }
}

data class GoalProgress(val label: String, val done: Long, val target: Int, val unit: String = "")

val cardioSports = listOf("Running", "Bike", "Indoor cycling", "Cross trainer", "Rowing", "Swimming", "Walking", "Jump rope", "Battle rope")

fun dailyProteinGrams(state: AppState): Int? = state.foodGoal.protein?.takeIf { it > 0 }

fun goalSports(state: AppState): List<String> {
    val choices = activityChoices(state)
    return ((choices.recent + choices.other).map { it.sport } +
        state.activityRoutines.flatMap { routine -> routine.blocks.map { it.sport } } +
        state.activitySessions.flatMap { session -> session.routine.blocks.map { it.sport } } +
        state.weeklyGoals.sports.map { it.sport }).distinctBy { it.lowercase() }
}

/** Monday through today. A mixed visit counts once overall and at most once towards each sport's session goal. */
fun weekProgress(model: Model): List<GoalProgress> {
    val state = model.state
    val goals = state.weeklyGoals
    val days = firstOfWeek(model)..planningToday(model)
    val visits = mutableListOf<Long>()
    val sessions = mutableMapOf<String, Long>()
    val seconds = mutableMapOf<String, Long>()
    fun count(at: Long, sports: List<Pair<String, Long>>) {
        val day = model.epochDay(at)
        if (day !in days || at > model.now) return
        visits.add(day)
        val seen = mutableSetOf<String>()
        for ((sport, time) in sports) {
            val key = sport.lowercase()
            seconds[key] = (seconds[key] ?: 0) + time.coerceAtLeast(0)
            if (seen.add(key)) sessions[key] = (sessions[key] ?: 0) + 1
        }
    }
    state.history.forEach { count(it.startedAt, listOf("Strength" to (durationMinutes(it) ?: 0) * 60)) }
    state.timerSessions.forEach { count(it.startedAt, listOf((it.activity?.label ?: "Intervals") to it.seconds.toLong())) }
    state.activitySessions.forEach { visit ->
        count(visit.loggedAt, visit.routine.blocks.map { it.sport to it.durationSeconds.toLong() })
    }

    return buildList {
        add(GoalProgress("Workouts", visits.size.toLong(), goals.workouts))
        if (goals.activeDays > 0) add(GoalProgress("Active days", visits.distinct().size.toLong(), goals.activeDays))
        goals.sports.forEach {
            val sport = it.sport.lowercase()
            if (it.minutes) add(GoalProgress(it.sport, (seconds[sport] ?: 0) / 60, it.target, " min"))
            else add(GoalProgress(it.sport, sessions[sport] ?: 0, it.target, if (it.target == 1) " session" else " sessions"))
        }
        if (goals.cardioMinutes > 0) {
            val cardio = cardioSports.sumOf { seconds[it.lowercase()] ?: 0 }
            add(GoalProgress("Cardio", cardio / 60, goals.cardioMinutes, " min"))
        }
        if (goals.proteinDays > 0) {
            val protein = dailyProteinGrams(state)
            val dates = days.map { LocalDate.ofEpochDay(it).toString() }.toSet()
            val logged = state.foodLog.filter { it.day in dates }.groupBy { it.day }
            val achieved = logged.values.count { protein != null && totalsOf(it).protein >= protein }
            add(GoalProgress("Protein goal met", achieved.toLong(), goals.proteinDays, if (goals.proteinDays == 1) " day" else " days"))
        }
    }
}
