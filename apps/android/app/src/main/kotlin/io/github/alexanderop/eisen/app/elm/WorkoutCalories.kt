package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.food.localDay
import io.github.alexanderop.eisen.feature.workout.*

/** IDs are unique within each history, not across the two histories. */
sealed interface CalorieSession {
    data object Draft : CalorieSession
    data class Lift(val id: String) : CalorieSession
    data class Activity(val id: String) : CalorieSession
}

data class CalorieLog(
    val session: CalorieSession, val title: String, val day: String,
    val kcal: Int?, val addToGoal: Boolean, val goal: Int?,
    /** What the lifter gave this day to eat for its training. The workout does not add to the goal then. */
    val extra: Int = 0,
) {
    val bonus get() = if (addToGoal && goal != null && extra == 0) kcal ?: 0 else 0
    fun preview(value: Int, add: Boolean): Int? {
        val existing = if (session == CalorieSession.Draft) 0 else bonus
        return goal?.let { it - existing + if (add && extra == 0) value else 0 }
    }
}

const val MAX_ACTIVE_KCAL = MAX_WORKOUT_KCAL

private fun Model.logFor(session: CalorieSession, title: String, end: Long, saved: WorkoutCalories?): CalorieLog {
    val day = saved?.day ?: localDay(end, zone)
    val goal = goalOfDay(state, day).first
    return CalorieLog(session, title, day, saved?.kcal, goal != null && (saved?.addToGoal ?: true), goal, (state.goalExtras[day] ?: 0).coerceAtLeast(0))
}

private fun Model.logFor(workout: Workout): CalorieLog {
    val duration = durationMinutes(workout)?.let { " · $it min" }.orEmpty()
    return logFor(CalorieSession.Lift(workout.id), workout.name + duration, workout.finishedAt ?: workout.startedAt, workout.calories)
}

private fun Model.logFor(activity: ActivitySession): CalorieLog {
    val duration = activityDuration(activity.routine.blocks.sumOf { it.durationSeconds })
    return logFor(CalorieSession.Activity(activity.id), "${activity.routine.name} · $duration",
        activity.finishedAt ?: activity.loggedAt, activity.calories)
}

fun calorieLog(model: Model, session: CalorieSession): CalorieLog? = when (session) {
    CalorieSession.Draft -> model.activityDraft?.takeIf { !it.planning && it.blocks.isNotEmpty() && model.state.liveTraining == null }?.let {
        val name = it.title ?: it.blocks.singleOrNull()?.sport ?: "Mixed session"
        model.logFor(session, "$name · ${activityDuration(it.blocks.sumOf { block -> block.durationSeconds })}", model.now, it.calories)
    }
    is CalorieSession.Lift -> model.state.history.firstOrNull { it.id == session.id }?.let { model.logFor(it) }
    is CalorieSession.Activity -> model.state.activitySessions.firstOrNull { it.id == session.id }?.let { model.logFor(it) }
}

fun bonusLogs(model: Model, day: String): List<CalorieLog> = buildList {
    fun included(value: WorkoutCalories?) = value?.day == day && value.addToGoal && (model.state.goalExtras[day] ?: 0) <= 0
    for (lift in model.state.history) if (included(lift.calories)) add(model.logFor(lift))
    for (activity in model.state.activitySessions) if (included(activity.calories)) add(model.logFor(activity))
}

internal fun setWorkoutCalories(model: Model, msg: Msg.Activities.SetCalories): Model {
    val log = calorieLog(model, msg.session) ?: return model
    val value = msg.kcal?.let {
        if (it !in 1..MAX_ACTIVE_KCAL) return model
        WorkoutCalories(log.day, it, msg.addToGoal && log.goal != null)
    }
    return when (val session = msg.session) {
        CalorieSession.Draft -> model.copy(activityDraft = model.activityDraft?.copy(calories = value))
        is CalorieSession.Lift -> model.withState { state ->
            state.copy(history = state.history.map { if (it.id == session.id) it.copy(calories = value) else it })
        }
        is CalorieSession.Activity -> model.withState { state ->
            state.copy(activitySessions = state.activitySessions.map { if (it.id == session.id) it.copy(calories = value) else it })
        }
    }
}
