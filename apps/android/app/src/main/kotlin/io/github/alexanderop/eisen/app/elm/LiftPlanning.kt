package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.workout.*

internal fun AppState.slot(routine: String, id: String) =
    routines.find { it.id == routine }?.slots?.find { it.exerciseId == id }

internal fun AppState.planFor(routine: String, id: String) =
    slot(routine, id)?.plan ?: progressOf(this, id)

private fun AppState.inSlot(routine: String, id: String, plan: ExerciseProgress): AppState =
    copy(routines = routines.map { row ->
        if (row.id != routine) row else row.copy(slots = row.slots.map {
            if (it.exerciseId == id) it.copy(plan = plan) else it
        })
    })

/**
 * [routine] as it is lifted now: what to do from [routine], how heavy from the lifter's own routine of that id. A planned
 * copy keeps its exercises and sets, but never a weight of its own: the weight moves on with every workout.
 */
internal fun AppState.atLoads(routine: Routine): Routine {
    val own = routines.find { it.id == routine.id }
    return routine.copy(lightNext = own?.lightNext == true, slots = routine.slots.map { it.copy(plan = slot(routine.id, it.exerciseId)?.plan) })
}

/** Equal schemes keep sharing the existing A/B progression until a lifter customizes one. */
internal fun AppState.separateGoals(routine: Routine): AppState {
    if (routine !in routines) return this
    var ready = this
    for (slot in routine.slots) {
        if (slot.plan != null || slot.reps == null || findExercise(slot.exerciseId)?.equipment == Equipment.BODYWEIGHT) continue
        if (routines.any { row -> row.id != routine.id && row.slots.any {
            it.exerciseId == slot.exerciseId && it.plan == null && (it.reps != slot.reps || it.sets != slot.sets)
        } }) {
            ready = ready.inSlot(routine.id, slot.exerciseId, progressOf(this, slot.exerciseId).copy(fails = 0, wins = 0))
        }
    }
    return ready
}

internal fun AppState.forRoutine(routine: String): Progress =
    progress + routines.find { it.id == routine }?.slots.orEmpty().mapNotNull { slot ->
        slot.plan?.let { slot.exerciseId to it }
    }

internal fun AppState.storePlan(routine: String, id: String, plan: ExerciseProgress) =
    if (slot(routine, id)?.plan != null) inSlot(routine, id, plan)
    else copy(progress = progress + (id to plan))

internal fun saveRules(model: Model, msg: Msg.Settings.LiftPlan): Next {
    val state = model.state
    val plan = msg.plan
    val exercise = state.findExercise(msg.id) ?: return model.only()
    if (!plan.validPlan() || exercise.equipment == Equipment.BODYWEIGHT ||
        exercise.timed && plan.rules.mode == LiftMode.RANGE) return model.only()
    val draft = model.nav.draftRoutine?.takeIf { it.id == msg.routine }
    val slot = draft?.slots?.find { it.exerciseId == msg.id } ?: state.slot(msg.routine, msg.id) ?: return model.only()
    if (slot.reps == null) return model.only()
    val old = slot.plan ?: progressOf(state, msg.id)
    val profile = old.copy(increment = plan.increment, rules = plan.rules, lightNext = plan.lightNext,
        wins = if (old.rules == plan.rules) old.wins else 0,
        fails = if (old.rules.mode == plan.rules.mode) old.fails else 0)
    if (draft != null) return model.nav { nav -> nav.copy(draftRoutine = draft.copy(slots = draft.slots.map {
        if (it.exerciseId == msg.id) it.copy(plan = profile) else it
    })) }.only()
    return model.withState { it.inSlot(msg.routine, msg.id, profile) }.only()
}

/** Only the current receipt may change the next load. Only the reset decision is attached to the log. Logged sets stay unchanged. */
internal fun chooseLoad(model: Model, msg: Msg.Settings.NextLoad): Next {
    val workout = model.finish?.recap?.workout ?: return model.only()
    val changes = model.lastChanges ?: return model.only()
    val change = changes.find { it.id == msg.id } ?: return model.only()
    if (model.state.active != null || workout.id != msg.workout || workout.unit != model.settings.unit) return model.only()
    val old = model.state.planFor(workout.routineId, msg.id)
    val value = msg.weight
    if (value != null && value !in 0.0..MAX_WEIGHT) return model.only()
    val plan = if (value == null) {
        val prior = change.undo ?: return model.only()
        old.copy(weight = prior.weight, fails = prior.fails, wins = prior.wins)
    } else if (value == old.weight) old else old.copy(weight = value, fails = 0, wins = 0)
    val kind = when {
        plan.weight > change.from -> ChangeKind.UP
        plan.weight < change.from -> ChangeKind.DELOAD
        else -> ChangeKind.REPEAT
    }
    val edited = change.copy(to = plan.weight, kind = kind, reason = PlanReason.EDITED, offer = null,
        undo = old.takeIf { value != null && plan.weight != old.weight })
    val accepted = change.reason == PlanReason.RESET && value != null && value == change.offer
    return model.withState { state ->
        val updated = state.storePlan(workout.routineId, msg.id, plan)
        if (!accepted && change.reason != PlanReason.EDITED) updated else updated.copy(history = updated.history.map { row ->
            if (row.id != workout.id) row else row.copy(exercises = row.exercises.map { log ->
                if (log.id == msg.id) log.copy(resetAccepted = accepted) else log
            })
        })
    }
        .copy(lastChanges = changes.map { if (it.id == msg.id) edited else it }).only()
}

internal fun AppState.previewLift(routine: Routine, slot: Slot, exercise: Exercise): ExerciseLog =
    createLog(exercise, slot, progress, settings.unit).planned(slot, routine, settings.unit, settings.bar)
