package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.workout.*

data class AppliedLiftEdit(val before: Routine, val after: Routine, val edit: LiftEdit)

fun AppState.adjusted(routine: Routine, edit: LiftEdit): Routine? {
    if (edit.kind != Adjustment.REPLACE && (edit.replacement != null || edit.weight != null || edit.unit != null)) return null
    if (routine.withoutLoads().slots != edit.expected) return null
    val index = routine.slots.indexOfFirst { it.exerciseId == edit.source }
    val slot = routine.slots.getOrNull(index) ?: return null
    val exercise = findExercise(edit.source) ?: return null
    if (exercise.timed || exercise.equipment == Equipment.BODYWEIGHT) return null
    val slots = when (edit.kind) {
        Adjustment.FIRST -> if (index > 0) routine.slots.moved(index, 0) else return null
        Adjustment.RANGE -> {
            val plan = slot.plan ?: progressOf(this, edit.source)
            val high = slot.reps ?: return null
            if (high !in 2..MAX_REPS || plan.rules.mode == LiftMode.RANGE) return null
            val rules = plan.rules.copy(mode = LiftMode.RANGE, low = high - 1, high = high)
            routine.slots.replaced(index, slot.copy(plan = plan.copy(rules = rules, fails = 0, wins = 0)))
        }
        Adjustment.REPLACE -> {
            val other = alternatives(routine, edit.source).find { it.id == edit.replacement } ?: return null
            val load = edit.weight ?: return null
            val unit = edit.unit ?: return null
            if (load !in 0.0..MAX_WEIGHT) return null
            val weight = if (unit == settings.unit) load else roundTo(convert(load, unit, settings.unit), stepFor(other.equipment, settings.unit))
            if (weight !in 0.0..MAX_WEIGHT) return null
            val plan = progressOf(this, other.id).copy(weight = weight, fails = 0, wins = 0, lightNext = false)
            routine.slots.replaced(index, slot.copy(exerciseId = other.id, plan = plan))
        }
    }
    return routine.copy(slots = slots)
}

fun AppState.upcoming(routine: Routine): Routine =
    nextEdits[routine.id]?.let { adjusted(routine, it) } ?: routine

internal fun adjustLift(model: Model, msg: Msg.Routines.Adjust): Next {
    val state = model.state
    val before = state.routines.find { it.id == msg.expected.id } ?: return model.only()
    if (before != msg.expected || state.active != null || model.nav.draftRoutine != null ||
        state.upcoming(before) != before) return model.only()
    val after = state.adjusted(before, msg.edit) ?: return model.only()
    val next = if (msg.once) state.copy(nextEdits = state.nextEdits + (before.id to msg.edit))
    else state.copy(routines = state.routines.map { if (it == before) after else it }, nextEdits = state.nextEdits - before.id)
    return model.copy(state = next).undo {
        it.copy(liftEdits = if (msg.once) it.liftEdits - before.id
            else it.liftEdits + (before.id to AppliedLiftEdit(before, after, msg.edit)))
    }.only()
}

internal fun undoLift(model: Model, msg: Msg.Routines.UndoAdjustment): Next {
    val state = model.state
    if (state.active != null || model.nav.draftRoutine != null) return model.only()
    val current = state.routines.find { it.id == msg.id } ?: return model.only()
    if (state.nextEdits[msg.id] == msg.edit)
        return model.withState { it.copy(nextEdits = it.nextEdits - msg.id) }.only()
    val change = model.undo.liftEdits[msg.id] ?: return model.only()
    if (change.after != current || change.edit != msg.edit) return model.only()
    return model.withState { it.copy(routines = it.routines.map { row -> if (row == current) change.before else row }) }
        .undo { it.copy(liftEdits = it.liftEdits - msg.id) }.only()
}

internal fun Model.cleanLiftEdits(): Model {
    if (state.nextEdits.isEmpty() && undo.liftEdits.isEmpty()) return this
    val pending = state.nextEdits.filter { (id, edit) ->
        state.routines.any { it.id == id && state.adjusted(it, edit) != null }
    }
    val applied = undo.liftEdits.filterValues { it.after in state.routines }
    val ready = if (pending.size == state.nextEdits.size) this else withState { it.copy(nextEdits = pending) }
    return if (applied.size == undo.liftEdits.size) ready else ready.undo { it.copy(liftEdits = applied) }
}
