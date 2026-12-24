package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.food.proteinMet
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.feature.food.dayDate
import io.github.alexanderop.eisen.feature.food.totalsOf
import io.github.alexanderop.eisen.feature.workout.*
import java.time.Instant
import java.time.LocalDate

data class PlanOption(val target: PlanTarget, val title: String, val detail: String)
data class PlannedVisit(val occurrence: Occurrence, val option: PlanOption?, val everyWeeks: Int, val done: Boolean)
data class PlanDay(val day: Long, val label: String, val visits: List<PlannedVisit>, val rest: Boolean = false)

fun planOptions(model: Model): List<PlanOption> {
    val strength = model.state.routines.filter { routine -> routine.slots.any { findExercise(model, it.exerciseId) != null } }
    return strength.map { PlanOption(PlanTarget(it.id, strength = true), it.name, "Strength") } +
        model.state.activityRoutines.map { PlanOption(PlanTarget(it.name, strength = false), it.name, "${it.minutes} min") }
}

fun PlanTarget.lifting(model: Model): Routine? =
    if (!strength) null else lift ?: model.state.routines.find { it.id == key }

fun PlanTarget.activities(model: Model): ActivityRoutine? =
    if (strength) null else if (cardio != null) cardio.session() else activity ?: model.state.activityRoutines.find { it.name == key }?.forRepeat()

fun PlanTarget.snapshot(model: Model): PlanTarget = if (cardio != null) this else copy(lift = lifting(model)?.withoutLoads(), activity = activities(model))

fun PlanTarget.option(model: Model): PlanOption? {
    if (!valid() || unavailable || rest) return null
    if (strength) {
        val routine = lifting(model) ?: return null
        if (routine.slots.none { findExercise(model, it.exerciseId) != null }) return null
        if (lift != null && routine.slots.any { slot ->
            val exercise = findExercise(model, slot.exerciseId)
            exercise == null || slot != slotWithin(slot, exercise.timed)
        }) return null
        return PlanOption(this, routine.name, "Strength")
    }
    if (cardio != null) {
        val detail = listOfNotNull(cardio.minutes?.let { "$it min" },
            if (cardio.chosen == null) "Choose on the day" else "Cardio").joinToString(" · ")
        return PlanOption(this, cardio.chosen ?: "Cardio", detail)
    }
    val session = activities(model) ?: return null
    return PlanOption(this, session.name, "${session.minutes} min")
}

internal fun Model.epochDay(at: Long): Long = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toEpochDay()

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
    val finished = mutableMapOf<Pair<Long, PlanTarget>, Int>()
    fun record(at: Long, target: PlanTarget) {
        val day = model.epochDay(at)
        if (day in days && at <= model.now) {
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
        val entries = scheduled[day].orEmpty()
        val visits = entries.filterNot { it.first.entry.target.rest }.sortedBy { it.first.entry.minute ?: 1440 }.map { (occurrence, interval) ->
            val target = occurrence.entry.target
            val key = day to PlanTarget(target.key, target.strength)
            val remaining = finished[key] ?: 0
            val done = !occurrence.entry.skipped && remaining > 0
            if (done) finished[key] = remaining - 1
            PlannedVisit(occurrence, target.option(model), interval, done)
        }
        PlanDay(day, planDayLabel(day), visits, entries.any { it.first.entry.target.rest } && visits.none { !it.occurrence.entry.skipped })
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

/** A second recurring slot on this weekday must be intentional (use Add on the day). */
fun repeatingConflict(model: Model, day: Long, weeks: Int?): Boolean {
    if (weeks == 1) return false
    val through = weeks?.let { day + 7L * (it - 1) }
    return model.state.plan.any { other ->
        if (other.everyWeeks == 0 || (day - other.firstDay) % 7 != 0L) return@any false
        val step = 7L * other.everyWeeks
        var date = other.firstDay
        if (date < day) date += (day - date + step - 1) / step * step
        while (date in other.changes) date += step
        (through == null || date <= through) && other.due(date)
    }
}

data class PlanEdit(val before: List<TrainingPlan>, val after: List<TrainingPlan>, val label: String)

internal fun planning(msg: Msg.Planning, model: Model, env: Env): Next {
    val plans = model.state.plan
    fun save(items: List<TrainingPlan>): Next {
        if (items == plans) return model.only()
        val label = when (msg) {
            is Msg.Planning.Build -> "Plan saved"
            is Msg.Planning.Schedule -> "Added to ${planDayLabel(msg.day)}"
            is Msg.Planning.Change -> if (msg.entry.day != msg.occurrence.entry.day)
                "Moved to ${planDayLabel(msg.entry.day)}" else "Updated ${planDayLabel(msg.entry.day)}"
            else -> "Plan updated"
        }
        return model.withState { it.copy(plan = items) }.undo { it.copy(plan = PlanEdit(plans, items, label)) }.only()
    }
    fun known(target: PlanTarget) = target.option(model) != null
    fun occupied(day: Long) = plans.any { plan ->
        occurrences(plan, day..day).any { !it.entry.skipped }
    }
    fun clearRest(day: Long) = plans.filterNot { it.target.rest && it.firstDay == day }

    return when (msg) {
        Msg.Planning.Undo -> {
            val edit = model.undo.plan ?: return model.only()
            if (plans != edit.after) return model.only()
            model.withState { it.copy(plan = edit.before) }.undo { it.copy(plan = null) }.only()
        }
        is Msg.Planning.Rest -> {
            if (msg.day < planningToday(model)) return model.only()
            if (!msg.enabled) return save(clearRest(msg.day))
            if (occupied(msg.day)) return model.only()
            val rest = TrainingPlan(env.newId(), msg.day, PlanTarget("Rest", false, rest = true), 0)
            if (rest.withinLimits() == null || plans.any { it.id == rest.id }) model.only() else save(plans + rest)
        }
        is Msg.Planning.Build -> {
            val weeks = msg.weeks
            if (weeks != null && weeks !in 1..MAX_PLAN_WEEKS || msg.entries.isEmpty()) return model.only()
            val group = env.newId()
            if (group.isBlank() || plans.any { it.group == group }) return model.only()
            val reserved = plans.flatMap { other ->
                listOf(other.firstDay) + other.changes.values.filterNot { it.skipped }.map { it.day }
            }.distinct()
            val additions = msg.entries.mapIndexed { index, entry ->
                val day = entry.day
                if (day < planningToday(model) || entry.skipped || !known(entry.target) || occupied(day) ||
                    repeatingConflict(model, day, weeks)) return model.only()
                val target = entry.target.snapshot(model).identified("$group:$index")
                val item = TrainingPlan("$group:$index", day, target, if (weeks == 1) 0 else 1,
                    minute = entry.minute, lastDay = weeks?.let { day + 7L * (it - 1) }, group = group)
                if (item.withinLimits() != item || plans.any { it.id == item.id }) return model.only()
                // Explicit rest and existing bookings win over a newly generated weekly pattern.
                val exceptions = reserved.filter { it > day && item.due(it) && occupied(it) }
                item.copy(changes = exceptions.associateWith { PlanChange(it, target, skipped = true) })
            }
            save(plans + additions)
        }
        is Msg.Planning.RemoveGroup -> save(plans.filterNot { it.group == msg.group })
        is Msg.Planning.Schedule -> {
            if (!known(msg.target)) return model.only()
            val id = env.newId()
            val plan = TrainingPlan(id, msg.day, msg.target.identified(id), msg.everyWeeks, minute = msg.minute).withinLimits() ?: return model.only()
            if (plans.any { it.id == plan.id }) return model.only()
            save(clearRest(msg.day) + plan)
        }
        is Msg.Planning.Remove -> if (plans.none { it.id == msg.planId }) model.only()
            else save(plans.filterNot { it.id == msg.planId })
        is Msg.Planning.Change -> {
            val (id, original, old) = msg.occurrence
            val plan = plans.find { it.id == id } ?: return model.only()
            if (!plan.due(original) || (plan.changes[original] ?: PlanChange(original, plan.target, minute = plan.minute)) != old) return model.only()
            if (msg.entry.target != old.target && !known(msg.entry.target)) return model.only()
            val updated = msg.entry.copy(target = msg.entry.target.identified(id))
            val changes = if (updated == PlanChange(original, plan.target, minute = plan.minute)) plan.changes - original
                else plan.changes + (original to updated)
            val changed = plan.copy(changes = changes)
            if (changed.withinLimits() != changed || changed == plan) return model.only()
            save(clearRest(msg.entry.day).map { if (it.id == id) changed else it })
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
                val selected = if (model.state.routines.any { it.id == target.key }) {
                    model.withState { it.copy(nextRoutineId = target.key) }
                } else model
                workout(WorkoutEvent.Start, selected, env, target.lift)
            } else {
                val routine = target.activities(model) ?: return model.only()
                val prepared = model.copy(activityDraft = ActivityDraft(routine.forRepeat().blocks, routine.name,
                    routineSource = target.key, planning = visit.occurrence.entry.minute != null), now = env.now)
                if (msg.directly) liveUpdate(Msg.Live.Start(), prepared, env) else prepared.only()
            }
        }
        is Msg.Planning.Goals -> {
            if (msg.value == model.state.weeklyGoals || msg.value != msg.value.withinLimits()) return model.only()
            model.withState { it.copy(weeklyGoals = msg.value) }.only()
        }
    }
}

data class GoalProgress(val label: String, val done: Long, val target: Int, val unit: String = "")

val cardioSports = cardioActivities - "Boxing"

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
    var cardioBoxingSeconds = 0L
    state.activitySessions.forEach { visit ->
        if (visit.loggedAt <= model.now && model.epochDay(visit.loggedAt) in days) {
            cardioBoxingSeconds += visit.routine.blocks.filter { it.sport == "Boxing" && it.cardioBoxing }
                .sumOf { it.durationSeconds.toLong() }
        }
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
            val cardio = cardioBoxingSeconds + cardioSports.sumOf { seconds[it.lowercase()] ?: 0 }
            add(GoalProgress("Cardio", cardio / 60, goals.cardioMinutes, " min"))
        }
        if (goals.proteinDays > 0) {
            val protein = dailyProteinGrams(state)
            val dates = days.map { LocalDate.ofEpochDay(it).toString() }.toSet()
            val logged = state.foodLog.filter { it.day in dates }.groupBy { it.day }
            val achieved = logged.values.count { protein != null && proteinMet(totalsOf(it).protein, protein) }
            add(GoalProgress("Protein goal met", achieved.toLong(), goals.proteinDays, if (goals.proteinDays == 1) " day" else " days"))
        }
    }
}
