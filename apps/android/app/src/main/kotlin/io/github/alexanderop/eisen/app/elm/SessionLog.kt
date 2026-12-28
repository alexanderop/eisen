package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.timer.TimerSession
import io.github.alexanderop.eisen.feature.workout.ActivitySession
import io.github.alexanderop.eisen.feature.workout.Workout
import io.github.alexanderop.eisen.feature.workout.durationMinutes
import io.github.alexanderop.eisen.feature.workout.durationSeconds
import io.github.alexanderop.eisen.feature.workout.recordEvents

/** A line of the log: a finished workout, timer or manual activity session, ordered by when they started. */
internal sealed interface LogItem {
    val startedAt: Long
    val key: String
    val name: String
    val seconds: Long
    val sports: List<String>

    class Manual(val session: ActivitySession) : LogItem {
        override val startedAt get() = session.loggedAt
        override val key get() = "a:" + session.id
        override val name get() = session.routine.name
        override val seconds get() = session.routine.blocks.sumOf { it.durationSeconds.toLong() }
        override val sports get() = session.routine.blocks.map { it.sport }
    }

    class Lift(val workout: Workout, val records: Set<String>) : LogItem {
        override val startedAt get() = workout.startedAt
        override val key get() = "w:" + workout.id
        override val name get() = workout.name
        override val seconds get() = (durationMinutes(workout) ?: 0) * 60
        override val sports get() = listOf("Strength")
    }

    /** [record]: a run of a WOD that beat every earlier run of it. */
    class Interval(val session: TimerSession, val record: Boolean) : LogItem {
        override val startedAt get() = session.startedAt
        override val key get() = "t:" + session.id
        override val name get() = session.name
        override val seconds get() = session.seconds.toLong()
        override val sports get() = listOf(session.activity?.label ?: "Intervals")
    }
}

/** History and calendar inspect the same records, including record markers. */
internal fun logItems(model: Model): List<LogItem> {
    val history = model.state.history
    val timers = model.state.timerSessions
    val activities = model.state.activitySessions
    val records = recordEvents(history).groupBy({ it.workout.id }, { it.log.id })
    val lifts = history.map { workout -> LogItem.Lift(workout, records[workout.id].orEmpty().toSet()) }
    val intervals = timers.map { LogItem.Interval(it, wasWodRecord(timers, it)) }
    return (lifts + intervals + activities.map { LogItem.Manual(it) }).sortedByDescending { it.startedAt }
}

/** Match recap's local calendar boundary and exclude future sessions. */
internal fun sessionsOnDay(items: List<LogItem>, day: Long, model: Model): List<LogItem> =
    items.filter { it.startedAt <= model.now && model.epochDay(it.startedAt) == day }

internal fun LogItem.deleteMessage(): Msg = when (this) {
    is LogItem.Lift -> Msg.History.Delete(workout.id)
    is LogItem.Interval -> Msg.Timer.DeleteSession(session.id)
    is LogItem.Manual -> Msg.Activities.Delete(session.id)
}

