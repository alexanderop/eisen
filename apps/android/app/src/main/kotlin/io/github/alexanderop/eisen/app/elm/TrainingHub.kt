package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.timerSummary
import io.github.alexanderop.eisen.feature.timer.wod.findWod
import io.github.alexanderop.eisen.feature.timer.wod.wodFormat
import io.github.alexanderop.eisen.feature.timer.wod.wodName
import io.github.alexanderop.eisen.feature.workout.*

/** A shortcut is resolved from current data, never stored as a second copy of the training log. */
internal sealed interface TrainingPick {
    data class Lift(val routine: Routine) : TrainingPick
    data class Unsaved(val workout: Workout) : TrainingPick
    data class Circuit(val id: String, val name: String, val format: String, val exerciseId: String?) : TrainingPick
    data class Clock(val name: String, val summary: String, val setup: Msg.Timer.Open) : TrainingPick
    data class Mixed(val session: ActivitySession) : TrainingPick
}

internal fun circuitPick(model: Model, id: String): TrainingPick.Circuit? {
    val wod = findWod(model.state.wods, id) ?: return null
    return TrainingPick.Circuit(id, wodName(wod), wodFormat(wod), bannerSlots(wod).firstOrNull())
}

internal fun recentTraining(model: Model): List<TrainingPick> {
    val state = model.state
    val lifts = state.history.asSequence().distinctBy { it.routineId }.mapNotNull { workout ->
        val routine = state.routines.find { it.id == workout.routineId }
        val pick = when {
            routine != null && routine.slots.any { findExercise(model, it.exerciseId) != null } -> TrainingPick.Lift(routine)
            workout.exercises.any { log -> log.sets.any { it != null } && findExercise(model, log.id) != null } -> TrainingPick.Unsaved(workout)
            else -> return@mapNotNull null
        }
        workout.startedAt to pick
    }
    val clocks = state.timerSessions.asSequence().distinctBy { it.wodId ?: it.config }.mapNotNull { session ->
        val pick = if (session.wodId != null) circuitPick(model, session.wodId) ?: return@mapNotNull null
        else TrainingPick.Clock(session.name, timerSummary(session.config), Msg.Timer.Open(session.config.mode, session.id, fromTrain = true))
        session.startedAt to pick
    }
    val mixed = state.activitySessions.asSequence().distinctBy { it.routine.forRepeat() }
        .filter { validBlocks(it.routine.forRepeat().blocks) }
        .map { (it.startedAt ?: it.loggedAt) to TrainingPick.Mixed(it) }
    return (lifts + clocks + mixed).sortedByDescending { it.first }.take(4).map { it.second }.toList()
}

internal fun boxingSetupFromTrain() = Msg.Timer.Open(TimerMode.BOXING, fromTrain = true)
