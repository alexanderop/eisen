package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.habits.*
import io.github.alexanderop.eisen.feature.food.totalsOf
import io.github.alexanderop.eisen.feature.food.localDay
import java.time.Instant
import java.time.LocalDate

/** Suggested targets from the native logs/settings. The habits UI only sees the scalar. */
fun habitDefaultTarget(model: Model, source: HabitSource): Int = when (source) {
    HabitSource.PROTEIN -> model.state.foodGoal.protein ?: 180
    HabitSource.CALORIES -> model.state.foodGoal.kcal ?: 2500
    HabitSource.STEPS -> model.state.stepGoal ?: 7000
    else -> 1
}

/**
 * The logs automatic habits read, sorted by day once. A screen asks for months of days: keep one of these for all of
 * them. Each log is only read when a habit needs it.
 */
class HabitLogs(private val model: Model) {
    private val food by lazy { model.state.foodLog.groupBy { it.day } }
    private val strength by lazy { count(model.state.history.filter { it.finishedAt != null }.map { it.startedAt }) }
    private val others by lazy { count(model.state.activitySessions.map { it.loggedAt } + model.state.timerSessions.map { it.startedAt }) }

    private fun count(times: List<Long>) = times.groupingBy { localDay(it, model.zone) }.eachCount()

    fun value(source: HabitSource, day: String): Double? = when (source) {
        HabitSource.MANUAL -> null
        HabitSource.PROTEIN -> food[day]?.let { totalsOf(it).protein }
        HabitSource.CALORIES -> food[day]?.let { totalsOf(it).kcal.toDouble() }
        HabitSource.STEPS -> model.stepTotal(day)?.toDouble()
        HabitSource.STRENGTH -> strength[day]?.toDouble()
        HabitSource.WORKOUT -> ((strength[day] ?: 0) + (others[day] ?: 0)).takeIf { it > 0 }?.toDouble()
    }
}

/** One source of truth: editing native activity or diary rows changes their projected habits. */
fun habitReading(model: Model, habit: Habit, day: LocalDate, logs: HabitLogs = HabitLogs(model)): HabitDay {
    val date = day.toString()
    val rule = habit.ruleOn(date)
    val current = LocalDate.ofEpochDay(planningToday(model))
    if (rule == null || !rule.due(day) || day > current) return HabitDay(HabitStatus.NOT_DUE)
    val value = if (rule.source == HabitSource.MANUAL) habit.entries[date] else logs.value(rule.source, date)
    return habitDay(rule, day, current, value)
}

data class HabitWeek(val done: Int, val target: Int)
fun habitWeek(model: Model, habit: Habit, day: LocalDate, logs: HabitLogs = HabitLogs(model)): HabitWeek? {
    val rule = habit.ruleOn(day.toString()) ?: return null
    val goal = rule.weeklyDays ?: return null
    val monday = day.minusDays(day.dayOfWeek.value - 1L)
    val today = LocalDate.ofEpochDay(planningToday(model))
    // Native logs already exist before an automatic habit is created. Credit those days in its first
    // calendar week, without inventing entries or introducing a retrospective daily obligation.
    // Later rule versions (including pause/resume) keep their original effective dates.
    val firstAutomaticRule = rule.source != HabitSource.MANUAL && rule == habit.rules.firstOrNull()
    val done = (0L..6L).count {
        val date = monday.plusDays(it)
        val datedRule = habit.ruleOn(date.toString())
        when {
            datedRule == rule -> habitReading(model, habit, date, logs).status == HabitStatus.COMPLETE
            datedRule == null && firstAutomaticRule ->
                habitDay(rule, date, today, logs.value(rule.source, date.toString())).status == HabitStatus.COMPLETE
            else -> false
        }
    }
    return HabitWeek(done, goal)
}

data class HabitRate(val done: Int, val due: Int, val unknown: Int)
fun habitRate(model: Model, habit: Habit, end: LocalDate, days: Int, logs: HabitLogs = HabitLogs(model)): HabitRate {
    val readings = (0 until days).map { habitReading(model, habit, end.minusDays(it.toLong()), logs) }
        .filter { it.status != HabitStatus.NOT_DUE }
    return HabitRate(readings.count { it.status == HabitStatus.COMPLETE }, readings.size,
        readings.count { it.status == HabitStatus.OPEN || it.status == HabitStatus.IN_PROGRESS })
}

data class HabitStreak(val now: Int, val best: Int)

/** Scheduled days in a row that were done. Days off are skipped, and today only counts once it is decided. */
fun habitStreak(model: Model, habit: Habit, logs: HabitLogs = HabitLogs(model)): HabitStreak {
    val today = LocalDate.ofEpochDay(planningToday(model))
    val first = habit.rules.firstOrNull()?.let { habitDate(it.from) } ?: return HabitStreak(0, 0)
    var run = 0
    var best = 0
    var day = maxOf(first, today.minusDays(STREAK_DAYS))
    while (day <= today) {
        val status = habitReading(model, habit, day, logs).status
        when {
            status == HabitStatus.COMPLETE -> run++
            status == HabitStatus.NOT_DUE || (day == today && status != HabitStatus.MISSED) -> Unit
            else -> run = 0
        }
        best = maxOf(best, run)
        day = day.plusDays(1)
    }
    return HabitStreak(run, best)
}

private const val STREAK_DAYS = 3_660L

fun habitsOn(model: Model, day: LocalDate): List<Habit> = model.state.habits.filter { it.ruleOn(day.toString())?.due(day) == true }

fun habitsToday(model: Model): List<Habit> = habitsOn(model, LocalDate.ofEpochDay(planningToday(model)))

fun habitDone(model: Model, habit: Habit, day: LocalDate, logs: HabitLogs = HabitLogs(model)): Boolean {
    if (habitReading(model, habit, day, logs).status == HabitStatus.COMPLETE) return true
    // A flexible weekly goal is no longer due once the week's target is reached.
    return habitWeek(model, habit, day, logs)?.let { it.done >= it.target } == true
}

fun habitDoneToday(model: Model, habit: Habit): Boolean = habitDone(model, habit, LocalDate.ofEpochDay(planningToday(model)))

data class HabitProgress(val done: Int, val due: Int) {
    val fraction: Float get() = if (due == 0) 0f else done.toFloat() / due
}

/** A past day owes nothing to a goal of any three days a week: such a habit counts there only when it was done. */
fun habitProgress(model: Model, day: LocalDate, logs: HabitLogs = HabitLogs(model)): HabitProgress {
    val today = LocalDate.ofEpochDay(planningToday(model))
    if (day > today) return HabitProgress(0, 0)
    val done = habitsOn(model, day).map { habit ->
        val flexible = habit.ruleOn(day.toString())?.weeklyDays != null
        val hit = habitDone(model, habit, day, logs)
        if (flexible && !hit && day < today) null else hit
    }.filterNotNull()
    return HabitProgress(done.count { it }, done.size)
}

private const val HABIT_SNACKBAR = "habit"

private fun shownValue(value: Double) = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

internal fun habits(msg: Msg.Habits, model: Model, env: Env): Next {
    val day = localDay(env.now, env.zone)
    val current = model.copy(now = env.now, zone = env.zone)
    return when (msg) {
        Msg.Habits.Open -> {
            val (home, cmds) = nav(Msg.Nav.SelectTab(Tab.HOME), current, env)
            home.copy(habitsOpen = true) and cmds
        }
        Msg.Habits.Close -> current.copy(habitsOpen = false).only()
        is Msg.Habits.Save -> {
            val previous = model.state.habits.firstOrNull { it.id == msg.id }
            if (msg.id != null && previous == null) return model.only()
            if (previous == null && model.state.habits.size >= MAX_HABITS) return model.only()
            val rule = msg.rule.copy(from = day).validated() ?: return model.only()
            val former = previous?.ruleOn(day)
            if (former != null && (former.kind != rule.kind || former.source != rule.source)) return model.only()
            val rules = if (previous == null) listOf(rule)
                else if (former?.copy(from = day) == rule) previous.rules
                else previous.rules.filter { it.from < day } + rule
            val candidate = Habit(previous?.id ?: env.newId(), msg.name, rules, msg.description, msg.color, msg.icon,
                msg.reminderMinute, previous?.entries.orEmpty()).validated() ?: return model.only()
            if (previous == null && model.state.habits.any { it.id == candidate.id || it.copy(id = candidate.id) == candidate }) return model.only()
            val next = current.withState { state -> state.copy(habits = if (previous == null) state.habits + candidate
                else state.habits.map { if (it.id == candidate.id) candidate else it }) }
            if (candidate.reminderMinute != null && !next.notifications.granted && !next.notifications.asked)
                next.notifications { it.copy(asked = true) } and listOf(Cmd.MarkNotificationsAsked, Cmd.Ui(UiEvent.RequestNotificationPermission))
            else next.only()
        }
        is Msg.Habits.Record -> {
            val habit = model.state.habits.firstOrNull { it.id == msg.id } ?: return model.only()
            val date = habitDate(msg.day) ?: return model.only()
            val rule = habit.ruleOn(msg.day) ?: return model.only()
            if (msg.day > day || !rule.due(date) || rule.source != HabitSource.MANUAL ||
                (msg.value != null && !rule.validValue(msg.value))) return model.only()
            val entries = if (msg.value == null) habit.entries - msg.day else habit.entries + (msg.day to msg.value)
            val next = current.withState { it.copy(habits = it.habits.map { h -> if (h.id == habit.id) h.copy(entries = entries) else h }) }
            if (!msg.offerUndo || msg.value == null) next.only()
            else next and Cmd.Ui(UiEvent.Snackbar("${habit.name}: ${shownValue(msg.value)} ${rule.unit}".trim(), actionLabel = "Undo",
                onAction = Msg.Habits.Record(habit.id, msg.day, habit.entries[msg.day]), tag = HABIT_SNACKBAR))
        }
        is Msg.Habits.Delete -> {
            val index = model.state.habits.indexOfFirst { it.id == msg.id }
            val habit = model.state.habits.getOrNull(index) ?: return model.only()
            current.withState { it.copy(habits = it.habits - habit) }.undo { it.copy(deletedHabit = habit to index) } and
                recordDeleted("${habit.name} deleted", Msg.Habits.UndoDelete, HABIT_SNACKBAR)
        }
        Msg.Habits.UndoDelete -> {
            val (habit, index) = model.undo.deletedHabit ?: return model.only()
            val cleared = current.undo { it.copy(deletedHabit = null) }
            if (model.state.habits.size >= MAX_HABITS || model.state.habits.any { it.id == habit.id }) return cleared.only()
            cleared.withState { state ->
                state.copy(habits = state.habits.toMutableList().apply { add(index.coerceAtMost(size), habit) })
            }.only()
        }
        is Msg.Habits.SetLayout -> current.withState { it.copy(settings = it.settings.copy(habitLayout = msg.layout)) }.only()
        is Msg.Habits.Pause -> {
            val habit = model.state.habits.firstOrNull { it.id == msg.id } ?: return model.only()
            val rule = habit.ruleOn(day) ?: return model.only()
            if (rule.paused == msg.paused) return model.only()
            val next = habit.copy(rules = habit.rules.filter { it.from < day } + rule.copy(from = day, paused = msg.paused))
            current.withState { it.copy(habits = it.habits.map { h -> if (h.id == next.id) next else h }) }.only()
        }
        Msg.Habits.Reschedule -> current and Cmd.ScheduleHabitReminder(nextHabitReminder(current))
        is Msg.Habits.Reminder -> {
            val scheduled = Instant.ofEpochMilli(msg.at).atZone(env.zone)
            val now = Instant.ofEpochMilli(env.now).atZone(env.zone)
            val names = if (scheduled.toLocalDate() != now.toLocalDate() || msg.at > env.now) emptyList()
                else current.state.habits.filter {
                    it.reminderMinute == scheduled.hour * 60 + scheduled.minute &&
                        it.ruleOn(day)?.due(now.toLocalDate()) == true && !habitDoneToday(current, it)
                }.map { it.name }
            current and listOfNotNull(Cmd.NotifyHabits(names).takeIf { names.isNotEmpty() && current.notifications.granted },
                Cmd.ScheduleHabitReminder(nextHabitReminder(current)))
        }
    }
}

/** One inexact wall-clock alarm, at the next enabled reminder. No alarm for days that are off. */
internal fun nextHabitReminder(model: Model): Long? {
    if (!model.notifications.granted || model.state.habits.none { it.reminderMinute != null }) return null
    val date = LocalDate.ofEpochDay(planningToday(model))
    val logs = HabitLogs(model)
    return (0L..7L).flatMap { offset ->
        val day = date.plusDays(offset)
        model.state.habits.mapNotNull { habit ->
            val minute = habit.reminderMinute ?: return@mapNotNull null
            val rule = habit.ruleOn(day.toString()) ?: return@mapNotNull null
            if (!rule.due(day) || (offset == 0L && habitDone(model, habit, day, logs))) return@mapNotNull null
            day.atStartOfDay().plusMinutes(minute.toLong()).atZone(model.zone).toInstant().toEpochMilli()
                .takeIf { it > model.now }
        }
    }.minOrNull()
}
