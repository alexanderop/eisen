package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.habits.*
import io.github.alexanderop.eisen.feature.food.entriesOf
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

/** One source of truth: editing native activity or diary rows changes their projected habits. */
fun habitReading(model: Model, habit: Habit, day: LocalDate): HabitDay {
    val date = day.toString()
    val rule = habit.ruleOn(date)
    val current = LocalDate.ofEpochDay(planningToday(model))
    if (rule == null || !rule.due(day) || day > current) return HabitDay(HabitStatus.NOT_DUE)
    val value = when (rule.source) {
        HabitSource.MANUAL -> habit.entries[date]
        HabitSource.PROTEIN, HabitSource.CALORIES -> {
            val logs = entriesOf(model.state.foodLog, date)
            if (logs.isEmpty()) null else totalsOf(logs).let {
                if (rule.source == HabitSource.PROTEIN) it.protein else it.kcal.toDouble()
            }
        }
        HabitSource.STEPS -> model.stepTotal(date)?.toDouble()
        HabitSource.STRENGTH, HabitSource.WORKOUT -> {
            fun sameDay(at: Long) = localDay(at, model.zone) == date
            val strength = model.state.history.count { it.finishedAt != null && sameDay(it.startedAt) }
            val others = if (rule.source == HabitSource.WORKOUT)
                model.state.activitySessions.count { sameDay(it.loggedAt) } +
                    model.state.timerSessions.count { sameDay(it.startedAt) } else 0
            (strength + others).takeIf { it > 0 }?.toDouble()
        }
    }
    return habitDay(rule, day, current, value)
}

data class HabitWeek(val done: Int, val target: Int)
fun habitWeek(model: Model, habit: Habit, day: LocalDate): HabitWeek? {
    val rule = habit.ruleOn(day.toString()) ?: return null
    val goal = rule.weeklyDays ?: return null
    val monday = day.minusDays(day.dayOfWeek.value - 1L)
    val done = (0L..6L).count {
        val date = monday.plusDays(it)
        habit.ruleOn(date.toString()) == rule && habitReading(model, habit, date).status == HabitStatus.COMPLETE
    }
    return HabitWeek(done, goal)
}

data class HabitRate(val done: Int, val due: Int, val unknown: Int)
fun habitRate(model: Model, habit: Habit, end: LocalDate, days: Int): HabitRate {
    val readings = (0 until days).map { habitReading(model, habit, end.minusDays(it.toLong())) }
        .filter { it.status != HabitStatus.NOT_DUE }
    return HabitRate(readings.count { it.status == HabitStatus.COMPLETE }, readings.size,
        readings.count { it.status == HabitStatus.OPEN || it.status == HabitStatus.IN_PROGRESS })
}

/** Only whole, elapsed weeks count towards a flexible weekly adherence rate.
 * A partial first week or a midweek target change is left out, not treated as failure. */
fun habitWeeklyRate(model: Model, habit: Habit, end: LocalDate): HabitRate {
    val monday = end.minusDays(end.dayOfWeek.value - 1L)
    val weeks = (1L..4L).mapNotNull { offset ->
        val start = monday.minusWeeks(offset)
        val rule = habit.ruleOn(start.toString()) ?: return@mapNotNull null
        val goal = rule.weeklyDays ?: return@mapNotNull null
        if (rule.paused || (0L..6L).any { habit.ruleOn(start.plusDays(it).toString()) != rule }) return@mapNotNull null
        val values = (0L..6L).map { habitReading(model, habit, start.plusDays(it)) }
        val completed = values.count { it.status == HabitStatus.COMPLETE }
        val unknown = values.count { it.status == HabitStatus.OPEN || it.status == HabitStatus.IN_PROGRESS }
        when {
            completed >= goal -> HabitStatus.COMPLETE
            completed + unknown >= goal -> HabitStatus.OPEN
            else -> HabitStatus.MISSED
        }
    }
    return HabitRate(weeks.count { it == HabitStatus.COMPLETE }, weeks.size, weeks.count { it == HabitStatus.OPEN })
}

fun habitsToday(model: Model): List<Habit> = model.state.habits.filter {
    val date = LocalDate.ofEpochDay(planningToday(model))
    it.ruleOn(date.toString())?.due(date) == true
}

fun habitDoneToday(model: Model, habit: Habit): Boolean {
    val date = LocalDate.ofEpochDay(planningToday(model))
    // A flexible weekly goal is no longer due once the week's target is reached.
    val week = habitWeek(model, habit, date)
    return week?.let { it.done >= it.target } == true || habitReading(model, habit, date).status == HabitStatus.COMPLETE
}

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
            current.withState { it.copy(habits = it.habits.map { h -> if (h.id == habit.id) h.copy(entries = entries) else h }) }.only()
        }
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
    return (0L..7L).flatMap { offset ->
        val day = date.plusDays(offset)
        model.state.habits.mapNotNull { habit ->
            val minute = habit.reminderMinute ?: return@mapNotNull null
            val rule = habit.ruleOn(day.toString()) ?: return@mapNotNull null
            if (!rule.due(day) || (offset == 0L && habitDoneToday(model, habit))) return@mapNotNull null
            day.atStartOfDay().plusMinutes(minute.toLong()).atZone(model.zone).toInstant().toEpochMilli()
                .takeIf { it > model.now }
        }
    }.minOrNull()
}
