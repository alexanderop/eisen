package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.feature.workout.ActivitySession
import io.github.alexanderop.eisen.feature.workout.durationSeconds
import io.github.alexanderop.eisen.feature.workout.valid

/** A separate id space keeps an activity from overwriting a lift or interval with the same id. */
internal fun activityRecordId(id: String) = "activity:$id"

internal fun AppState.localActivities() = activitySessions.filter { it.origin == null }

internal val ActivitySession.endMillis: Long get() = finishedAt ?: loggedAt
internal val ActivitySession.startMillis: Long
    get() = startedAt ?: endMillis - routine.blocks.sumOf { it.durationSeconds } * 1000L

/** Independent trackers often start a few seconds apart. A short set inside a longer visit also overlaps. */
private data class Visit(val start: Long, val end: Long) {
    fun overlaps(other: Visit): Boolean {
        val common = minOf(end, other.end) - maxOf(start, other.start)
        return common > 0 && common >= 0.8 * minOf(end - start, other.end - other.start)
    }
}

internal fun finishImport(msg: Msg.Health.Imported, model: Model, now: Long): Next {
    if (model.health.importId != msg.id) return model.only()
    val sessions = msg.sessions ?: return model.health {
        it.copy(importId = null, notice = "Could not read workouts from Health Connect. Check exercise access.")
    }.only()
    val state = model.state
    val known = state.activitySessions.mapTo(mutableSetOf()) { it.id }
    val visits = buildList {
        state.history.forEach { workout -> workout.finishedAt?.let { add(Visit(workout.startedAt, it)) } }
        state.timerSessions.forEach { add(Visit(it.startedAt, it.finishedAt)) }
        state.activitySessions.forEach { add(Visit(it.startMillis, it.endMillis)) }
    }.filterTo(mutableListOf()) { it.end >= now - WEEK_MILLIS && it.end > it.start }

    // Prefer a complete session when several sources supply the same time range.
    val additions = sessions.sortedByDescending { it.endMillis - it.startMillis }.filter { session ->
        val visit = Visit(session.startMillis, session.endMillis)
        if (session.origin == null || !session.valid() ||
            visit.start !in (now - WEEK_MILLIS)..now || visit.end !in (visit.start + 1)..now ||
            !known.add(session.id) || visits.any { it.overlaps(visit) }
        ) return@filter false
        visits.add(visit)
        true
    }
    val skipped = sessions.size - additions.size
    val notice = "Imported ${counted(additions.size, "workout")}." + if (skipped > 0) " Skipped $skipped already logged or overlapping." else ""
    val done = model.copy(now = now).health { it.copy(importId = null, notice = notice) }
    if (additions.isEmpty()) return done.only()
    return done.withState { it.copy(activitySessions = (it.activitySessions + additions).sortedByDescending { entry -> entry.loggedAt }) }.only()
}
