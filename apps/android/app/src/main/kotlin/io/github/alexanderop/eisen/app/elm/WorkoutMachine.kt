package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.workout.withWorkingWeight
import io.github.alexanderop.eisen.feature.workout.planned
import io.github.alexanderop.eisen.feature.workout.withSetWeight
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.Exercise
import io.github.alexanderop.eisen.core.catalogExercise
import io.github.alexanderop.eisen.core.holdText
import io.github.alexanderop.eisen.feature.workout.Change
import io.github.alexanderop.eisen.feature.workout.ExerciseLog
import io.github.alexanderop.eisen.feature.workout.ExerciseProgress
import io.github.alexanderop.eisen.feature.workout.MAX_HELD_SECONDS
import io.github.alexanderop.eisen.feature.workout.MAX_LOGGED_REPS
import io.github.alexanderop.eisen.core.MAX_WEIGHT
import io.github.alexanderop.eisen.feature.workout.MAX_RIR
import io.github.alexanderop.eisen.feature.workout.Outcome
import io.github.alexanderop.eisen.feature.workout.Progress
import io.github.alexanderop.eisen.feature.workout.Workout
import io.github.alexanderop.eisen.feature.workout.Routine
import io.github.alexanderop.eisen.feature.workout.applyProgression
import io.github.alexanderop.eisen.feature.workout.minimumReps
import io.github.alexanderop.eisen.feature.workout.canRate
import io.github.alexanderop.eisen.feature.workout.createLog
import io.github.alexanderop.eisen.feature.workout.createWorkout
import io.github.alexanderop.eisen.feature.workout.defaultSlot
import io.github.alexanderop.eisen.feature.workout.isComplete
import io.github.alexanderop.eisen.feature.workout.nextReps
import io.github.alexanderop.eisen.feature.workout.nextRoutineId
import io.github.alexanderop.eisen.feature.workout.outcome
import io.github.alexanderop.eisen.feature.workout.rirOf
import io.github.alexanderop.eisen.feature.workout.stampSets
import io.github.alexanderop.eisen.feature.workout.startProgress
import io.github.alexanderop.eisen.feature.workout.prefilledRir
import io.github.alexanderop.eisen.feature.workout.withReps
import io.github.alexanderop.eisen.feature.workout.withRir
import io.github.alexanderop.eisen.app.state.AppState

/*
 * The running workout as a finite state machine. Every rule about what a tap, a finish or a
 * discard does lives in [transition]. It is the workout's part of the app's `update` (see
 * `app/elm/Update.kt`), which keeps the result in the Model and turns the [Effect]s into
 * model changes and Cmds. Screens send [WorkoutEvent]s as `Msg.Workout(event)`. Pure Kotlin,
 * so all of it is covered by unit tests.
 *
 *                 ┌──────────────── Start ────────────────┐
 *                 │                                       ▼
 *            ┌────────┐  RequestFinish, all sets done ┌─────────┐  TapSet LogReps EnterReps LogHold SetWeight AddExercise
 *            │  Idle  │ ◀──────── (saves) ─────────── │ Running │  CorrectReps RateSet RemoveExercise Defer Move Rise
 *            └────────┘                               └─────────┘  (all stay in Running)
 *              ▲    ▲                            │  ▲       │  ▲
 *              │    │     RequestFinish,         │  │       │  │   RequestDiscard,
 *              │    │     sets open              ▼  │Cancel ▼  │Cancel  sets logged
 *              │    │  Confirm,          ┌──────────────────┐  ┌───────────────────┐
 *              │    └─ sets logged ───── │ ConfirmingFinish │  │ ConfirmingDiscard │
 *              │       (saves)           └──────────────────┘  └───────────────────┘
 *              │                           │ Confirm,                │ Confirm
 *              │                           │ nothing logged          │
 *              │                           ▼                         ▼
 *              │    Forget            ┌─────────────────────────────────┐   RequestDiscard,
 *              └───────────────────── │            Discarded            │ ◀ nothing logged
 *                                     └─────────────────────────────────┘   (from Running)
 *                                        │ Undo  → Running, the same workout and weights
 *                                        │ Start → Running, a new workout (the old one is forgotten)
 *
 * Running has a derived [Stage]: Fresh (nothing logged), Underway, Complete (every set logged).
 * Any event a state does not list is ignored: the session, the state and the effects stay as they are.
 * [WorkoutEvent.SetWorkingWeight] is the one event every state takes, because the Settings tab can
 * change a working weight at any time.
 *
 * Only Running and the two confirmations are saved, as `AppState.active`. A confirmation is a
 * question asked on top of a running workout, so after the process dies it is Running again.
 * Discarded lives only in memory: after the process dies the discarded workout is gone.
 */

/** Everything about the running workout. Only [workout] is saved; the rest lives while the app runs. */
data class Run(
    val workout: Workout,
    /** Working weights when the workout started. Discarding puts them back. */
    val baseline: Progress,
    /** Exercises with sets logged, most recently worked on first. The screen shows them on top. */
    val ranking: List<String> = emptyList(),
    /**
     * True once the lifter moved an exercise by hand. From then on the open exercises keep the
     * lifter's order and the most recent one no longer rises to the top. Finished ones still sink.
     */
    val arranged: Boolean = false,
    /** The last tap on a set, so a second one right after it (a bounce of a sweaty thumb) does not count it down. */
    val lastTap: SetTap? = null,
    /**
     * The reps in reserve said last in this workout (a chip, or what a set was filled in with), null when the last thing
     * was a rating taken away. The first set of the next exercise starts with it, see [prefilledRir].
     */
    val lastRir: Int? = null,
)

/** A tap on set [set] of the exercise [exerciseId] at [at], the model's clock. */
data class SetTap(val exerciseId: String, val set: Int, val at: Long)

/**
 * A second tap on the same set within this time is the thumb bouncing, not a missed rep: it is ignored.
 * Taps further apart count a logged set down, as always. The interval timer's "+1 round" has its own guard.
 */
const val SET_TAP_GUARD_MILLIS = 500L

/** The run with its workout changed. */
internal inline fun Run.workout(change: (Workout) -> Workout): Run = copy(workout = change(workout))

enum class FinishReason {
    /** Some sets are open. Finishing saves what was logged. */
    EARLY,

    /** Not one set is logged. Finishing discards instead of saving. */
    NOTHING_LOGGED,
}

enum class Stage { FRESH, UNDERWAY, COMPLETE }

/** The kinds of haptic feedback the workout asks for. The screen maps them to the phone's effects. */
enum class Feel { TAP, WARNING, SUCCESS, DONE }

sealed interface Session {
    data object Idle : Session

    /** Every state that holds a workout. */
    sealed interface WithRun : Session {
        val run: Run
        val workout: Workout get() = run.workout
    }

    data class Running(override val run: Run) : WithRun
    data class ConfirmingFinish(override val run: Run, val reason: FinishReason) : WithRun
    data class ConfirmingDiscard(override val run: Run) : WithRun

    /**
     * Just discarded. [undo] holds the working weights the discard put back, to restore them on Undo.
     * [cleared] are the entries the workout had removed (an added weight set back to none): the
     * discard brought them back, so Undo removes them again.
     */
    data class Discarded(override val run: Run, val undo: Progress, val cleared: Set<String> = emptySet()) : WithRun

    companion object {
        /** The session for a saved state: its workout running again, or nothing. */
        fun restore(state: AppState): Session {
            val workout = state.active ?: return Idle
            // The weights at the start are not saved. The ones on disk are the best guess there is.
            val ranking = workout.exercises.filter { isStarted(it) && !isDone(it) }.map { it.id }
            // Which rating was said last is not saved either: the last one in the order of the exercises stands in.
            val lastRir = workout.exercises.flatMap { log -> log.sets.indices.mapNotNull { rirOf(log, it) } }.lastOrNull()
            return Running(Run(workout, baseline = state.progress, ranking = ranking, lastRir = lastRir))
        }
    }
}

/** The workout saved as `AppState.active`. A discarded workout is not saved. */
val Session.active: Workout?
    get() = when (this) {
        Session.Idle, is Session.Discarded -> null
        is Session.Running -> run.workout
        is Session.ConfirmingFinish -> run.workout
        is Session.ConfirmingDiscard -> run.workout
    }

sealed interface WorkoutEvent {
    /** Starts the routine the home screen offers next. */
    data object Start : WorkoutEvent

    /**
     * One tap on a set button. A max-reps set logs last time's count, or asks for it, see [Effect.AskReps].
     * An open set of a timed exercise opens the hold timer, see [Effect.OpenHold]; a logged one is cleared.
     */
    data class TapSet(val exercise: Int, val set: Int) : WorkoutEvent

    /**
     * Logs a set with a chosen count. Null clears it. Not for timed sets, whose count only the hold timer logs.
     * - A max-reps set: the answer to the reps question, see [Effect.AskReps].
     * - A set with a target: a number picked on the set (0 to MAX_LOGGED_REPS). An open set gets in one step what
     *   tapping down to [reps] would give: the same feel, the rest for done or missed reps, no rest after
     *   the last set of the exercise. A logged one is corrected like [CorrectReps]: only the count changes,
     *   and a running rest stays as it is.
     */
    data class LogReps(val exercise: Int, val set: Int, val reps: Int?) : WorkoutEvent

    /**
     * A long press on a max-reps set: the reps question opens, starting at the count logged, last time's
     * or [FIRST_MAX_REPS]. Unlike a tap it never logs last time's count by itself.
     */
    data class EnterReps(val exercise: Int, val set: Int) : WorkoutEvent

    /** The hold timer logs a set of a timed exercise: [seconds] held, at least 1. */
    data class LogHold(val exercise: Int, val set: Int, val seconds: Int) : WorkoutEvent

    /**
     * Corrects the count of a logged set, from the rest screen's reps wheel. Unlike a tap it never
     * clears the set (0 is a set with no reps), asks nothing, and leaves the running rest as it is.
     * Not for timed sets, whose count only the hold timer logs.
     */
    data class CorrectReps(val exercise: Int, val set: Int, val reps: Int) : WorkoutEvent

    /**
     * The reps in reserve of a logged set, from the rest screen: 0 to [MAX_RIR], null takes the rating
     * away. Only for a set that [canRate], and only while the lifter tracks them. Leaves the rest alone.
     */
    data class RateSet(val exercise: Int, val set: Int, val rir: Int?) : WorkoutEvent

    /**
     * A non-null set edits just that logged set. Otherwise this changes the working weight.
     * Focus keeps earlier loads when changing the plan. The overview edits the common weight.
     * For a bodyweight exercise it is the weight added on top, 0 for none.
     */
    data class SetWeight(val exercise: Int, val weight: Double, val set: Int? = null, val keepLogged: Boolean = false) : WorkoutEvent

    /** A working weight set from Settings. A running workout follows it; any state takes it. */
    data class SetWorkingWeight(val id: String, val weight: Double) : WorkoutEvent

    /** Additions belong to the running workout only. */
    data class AddSet(val id: String) : WorkoutEvent
    data class AddExercise(val id: String, val replaceId: String? = null) : WorkoutEvent

    /** The last exercise stays: a workout without exercises has nothing to finish. */
    data class RemoveExercise(val exercise: Int) : WorkoutEvent

    /** Moves an exercise behind the others, for when its machine or rack is taken. */
    data class Defer(val exercise: Int) : WorkoutEvent

    /** Moves an open exercise in the order the screen shows the open ones ([order] with nothing settling). */
    data class Move(val from: Int, val to: Int, val inWorkoutOrder: Boolean = false) : WorkoutEvent

    /** The exercise tapped last has settled: when it is started and not finished, it rises to the top. */
    data class Rise(val id: String) : WorkoutEvent

    /** The focused review already shows skipped lifts and the empty-session warning. */
    data object FinishReviewed : WorkoutEvent
    data object RequestFinish : WorkoutEvent
    data object RequestDiscard : WorkoutEvent
    data object Confirm : WorkoutEvent
    data object Cancel : WorkoutEvent
    data object Undo : WorkoutEvent
    data object Forget : WorkoutEvent
}

sealed interface Effect {
    /** A rest after set [set] of the exercise at [exercise], the set that started it. */
    data class StartRest(val seconds: Int, val note: String, val exercise: Int, val set: Int) : Effect
    data object StopRest : Effect

    /** Set [set] was the last open one of the exercise at [exercise]. No rest follows it. */
    data class LastSet(val exercise: Int, val set: Int) : Effect
    data class Haptic(val kind: Feel) : Effect

    /** A max-reps set was tapped: ask for the count, starting at [reps]. */
    data class AskReps(val exercise: Int, val set: Int, val reps: Int) : Effect

    /** An open set of a timed exercise was tapped: the hold timer opens for it. */
    data class OpenHold(val exercise: Int, val set: Int) : Effect

    /** A new workout started. `update` forgets the last summary and the ticked warmups. */
    data class Started(val workout: Workout) : Effect

    /** A workout was finished and saved to the history with these weight changes. */
    data class Saved(val workout: Workout, val changes: List<Change>) : Effect

    /** A workout was discarded. It can still be undone until [WorkoutEvent.Forget] or a new start. */
    data class DiscardedWorkout(val workout: Workout) : Effect
}

/** The new session, the state that goes with it and what `update` has to do about it. */
data class Transition(val session: Session, val state: AppState, val effects: List<Effect> = emptyList())

/**
 * What `update` and a transition need from outside: the clock, new ids and random seeds. Elm would ask
 * for them with a Cmd and get the answer back as a Msg. Here the runtime passes them in with every Msg:
 * one value instead of a round trip, and `update` stays pure because a test passes its own.
 * [newSeed] gives a number from 0 to [Int.MAX_VALUE]; a test that does not pass one gets one made of the clock.
 * [zone] is the phone's time zone, which decides the day food is logged for; a test that does not pass one is in UTC.
 */
class Env(val now: Long, val newSeed: () -> Int = { (now xor (now ushr 29)).toInt() and Int.MAX_VALUE }, val zone: java.time.ZoneId = java.time.ZoneOffset.UTC, val epoch: io.github.alexanderop.eisen.core.TimerEpoch? = null, val newId: () -> String)

fun transition(session: Session, state: AppState, event: WorkoutEvent, env: Env, planned: Routine? = null): Transition {
    val next = when {
        event is WorkoutEvent.SetWorkingWeight -> setWorkingWeight(session, state, event)
        event == WorkoutEvent.Start && planned != null && (session is Session.Idle || session is Session.Discarded) ->
            start(state, env, planned)
        // Adding a state is a compile error here until it says which events it takes.
        else -> when (session) {
            Session.Idle -> idle(state, event, env)
            is Session.Running -> running(session.run, state, event, env)
            is Session.ConfirmingFinish -> confirmingFinish(session, state, event, env)
            is Session.ConfirmingDiscard -> confirmingDiscard(session, state, event)
            is Session.Discarded -> discarded(session, state, event, env)
        }
    } ?: Transition(session, state)
    // However a set was logged (a tap, the wheel, the hold timer), the workout keeps when: its pulse is found by that.
    val before = (session as? Session.Running)?.run?.workout
    val after = next.session
    val stamped = if (before != null && after is Session.Running) after.copy(run = after.run.workout { stampSets(before, it, env.now) }) else after
    // Keeps the saved workout and the session in step whatever the branch above did.
    return next.copy(session = stamped, state = next.state.copy(active = stamped.active))
}

// Each state lists the events it ignores, so a new event does not compile until every state says what it does.
// SetWorkingWeight never reaches them: [transition] takes it in every state.

private fun idle(state: AppState, event: WorkoutEvent, env: Env): Transition? = when (event) {
    WorkoutEvent.Start -> start(state, env)
    is WorkoutEvent.TapSet, is WorkoutEvent.LogReps, is WorkoutEvent.EnterReps, is WorkoutEvent.LogHold, is WorkoutEvent.CorrectReps,
    is WorkoutEvent.RateSet, is WorkoutEvent.SetWeight, is WorkoutEvent.SetWorkingWeight, is WorkoutEvent.AddSet, is WorkoutEvent.AddExercise, is WorkoutEvent.RemoveExercise,
    is WorkoutEvent.Defer, is WorkoutEvent.Move,
    is WorkoutEvent.Rise, WorkoutEvent.FinishReviewed, WorkoutEvent.RequestFinish, WorkoutEvent.RequestDiscard, WorkoutEvent.Confirm,
    WorkoutEvent.Cancel, WorkoutEvent.Undo, WorkoutEvent.Forget,
    -> null
}

private fun running(run: Run, state: AppState, event: WorkoutEvent, env: Env): Transition? {
    val workout = run.workout
    return when (event) {
        is WorkoutEvent.TapSet -> tapSet(run, state, event, env)
        is WorkoutEvent.LogReps -> logReps(run, state, event)
        is WorkoutEvent.EnterReps -> enterReps(run, state, event)
        is WorkoutEvent.LogHold -> logHold(run, state, event)
        is WorkoutEvent.CorrectReps -> correctReps(run, state, event)
        is WorkoutEvent.RateSet -> rateSet(run, state, event)
        is WorkoutEvent.SetWeight -> {
            val log = workout.exercises.getOrNull(event.exercise) ?: return null
            if (!event.weight.isFinite()) return null
            val weight = event.weight.coerceIn(0.0, MAX_WEIGHT)
            if (event.set != null) {
                if (log.sets.getOrNull(event.set) == null) return null
                val edited = workout.editLog(event.exercise) { it.withSetWeight(event.set, weight) }
                return Transition(Session.Running(run.copy(workout = edited)), state)
            }
            Transition(
                Session.Running(run.copy(workout = workout.editLog(event.exercise) { it.withWorkingWeight(weight, event.keepLogged) })),
                if (log.trial || log.light || log.comeback || state.slot(workout.routineId, log.id)?.plan != null) state
                else state.editProgress(log.id) { if (it.weight == weight) it else it.copy(weight = weight, fails = 0, wins = 0) },
            )
        }
        is WorkoutEvent.AddSet -> {
            val index = workout.exercises.indexOfFirst { it.id == event.id }
            val log = workout.exercises.getOrNull(index) ?: return null
            if (log.sets.size >= io.github.alexanderop.eisen.feature.workout.MAX_SETS) return null
            Transition(Session.Running(run.workout { w -> w.editLog(index) { it.copy(sets = it.sets + listOf(null)) } }), state)
        }
        is WorkoutEvent.AddExercise -> {
            val exercise = state.findExercise(event.id) ?: return null
            if (workout.exercises.any { it.id == event.id }) return null
            val ready = state.ensureProgress(event.id)
            val routine = state.routines.firstOrNull { it.id == workout.routineId }
            // One of the routine's own comes back the way the routine has it: its sets, and the weight it is at there.
            val own = routine?.slots?.firstOrNull { it.exerciseId == event.id }
            val slot = own ?: defaultSlot(exercise)
            val added = if (workout.routineId != FREE_WORKOUT) slot else slot.copy(sets = 1, reps = slot.reps.takeIf { exercise.timed })
            val fresh = createLog(exercise, added, ready.progress, ready.settings.unit)
            val log = if (own != null) fresh.planned(own, routine, ready.settings.unit, ready.settings.bar) else fresh
            val replaced = event.replaceId
            if (replaced == null) {
                Transition(Session.Running(run.workout { it.copy(exercises = it.exercises + log) }), ready)
            } else {
                val original = workout.exercises.firstOrNull { it.id == replaced } ?: return null
                if (isStarted(original)) return null
                val changed = run.workout { w -> w.copy(exercises = w.exercises.map { if (it.id == replaced) log else it }) }
                Transition(Session.Running(changed.copy(ranking = run.ranking - replaced)), ready)
            }
        }
        is WorkoutEvent.RemoveExercise -> {
            val log = workout.exercises.getOrNull(event.exercise) ?: return null
            if (workout.exercises.size <= 1) return null
            val exercises = workout.exercises.filterIndexed { index, _ -> index != event.exercise }
            Transition(Session.Running(run.workout { it.copy(exercises = exercises) }.copy(ranking = run.ranking - log.id)), state)
        }
        is WorkoutEvent.Defer -> {
            val log = workout.exercises.getOrNull(event.exercise) ?: return null
            val exercises = workout.exercises.filterIndexed { index, _ -> index != event.exercise } + log
            Transition(Session.Running(run.workout { it.copy(exercises = exercises) }.copy(ranking = run.ranking - log.id)), state)
        }
        is WorkoutEvent.Move -> move(run, event)?.let { Transition(Session.Running(it), state) }
        is WorkoutEvent.Rise -> {
            // A manual order wins: the exercise worked on no longer jumps to the top.
            if (run.arranged) return null
            val log = workout.exercises.firstOrNull { it.id == event.id }
            val rises = log != null && isStarted(log) && !isDone(log)
            val ranking = (if (rises) listOf(event.id) else emptyList()) + (run.ranking - event.id)
            Transition(Session.Running(run.copy(ranking = ranking)), state)
        }
        WorkoutEvent.FinishReviewed -> finish(run, state, env)
        WorkoutEvent.RequestFinish -> when (stageOf(workout)) {
            Stage.COMPLETE -> finish(run, state, env)
            Stage.FRESH -> Transition(Session.ConfirmingFinish(run, FinishReason.NOTHING_LOGGED), state)
            Stage.UNDERWAY -> Transition(Session.ConfirmingFinish(run, FinishReason.EARLY), state)
        }
        WorkoutEvent.RequestDiscard ->
            // Nothing logged means nothing is lost, so there is nothing to confirm.
            if (stageOf(workout) == Stage.FRESH) discard(run, state)
            else Transition(Session.ConfirmingDiscard(run), state, listOf(Effect.Haptic(Feel.WARNING)))
        WorkoutEvent.Start, is WorkoutEvent.SetWorkingWeight, WorkoutEvent.Confirm, WorkoutEvent.Cancel,
        WorkoutEvent.Undo, WorkoutEvent.Forget,
        -> null
    }
}

private fun confirmingFinish(session: Session.ConfirmingFinish, state: AppState, event: WorkoutEvent, env: Env): Transition? =
    when (event) {
        // With nothing logged, finishing discards: see [finish].
        WorkoutEvent.Confirm -> finish(session.run, state, env)
        WorkoutEvent.Cancel -> Transition(Session.Running(session.run), state)
        WorkoutEvent.Start, is WorkoutEvent.TapSet, is WorkoutEvent.LogReps, is WorkoutEvent.EnterReps, is WorkoutEvent.LogHold, is WorkoutEvent.CorrectReps,
        is WorkoutEvent.RateSet, is WorkoutEvent.SetWeight, is WorkoutEvent.SetWorkingWeight, is WorkoutEvent.AddSet, is WorkoutEvent.AddExercise, is WorkoutEvent.RemoveExercise,
        is WorkoutEvent.Defer, is WorkoutEvent.Move, is WorkoutEvent.Rise, WorkoutEvent.FinishReviewed, WorkoutEvent.RequestFinish,
        WorkoutEvent.RequestDiscard, WorkoutEvent.Undo, WorkoutEvent.Forget,
        -> null
    }

private fun confirmingDiscard(session: Session.ConfirmingDiscard, state: AppState, event: WorkoutEvent): Transition? =
    when (event) {
        WorkoutEvent.Confirm -> discard(session.run, state)
        WorkoutEvent.Cancel -> Transition(Session.Running(session.run), state)
        WorkoutEvent.Start, is WorkoutEvent.TapSet, is WorkoutEvent.LogReps, is WorkoutEvent.EnterReps, is WorkoutEvent.LogHold, is WorkoutEvent.CorrectReps,
        is WorkoutEvent.RateSet, is WorkoutEvent.SetWeight, is WorkoutEvent.SetWorkingWeight, is WorkoutEvent.AddSet, is WorkoutEvent.AddExercise, is WorkoutEvent.RemoveExercise,
        is WorkoutEvent.Defer, is WorkoutEvent.Move, is WorkoutEvent.Rise, WorkoutEvent.FinishReviewed, WorkoutEvent.RequestFinish,
        WorkoutEvent.RequestDiscard, WorkoutEvent.Undo, WorkoutEvent.Forget,
        -> null
    }

private fun discarded(session: Session.Discarded, state: AppState, event: WorkoutEvent, env: Env): Transition? =
    when (event) {
        // The rest timer is not restored: the rest it showed is long over or no longer true.
        WorkoutEvent.Undo -> Transition(Session.Running(session.run), state.copy(progress = state.progress + session.undo - session.cleared))
        WorkoutEvent.Forget -> Transition(Session.Idle, state)
        WorkoutEvent.Start -> start(state, env)
        is WorkoutEvent.TapSet, is WorkoutEvent.LogReps, is WorkoutEvent.EnterReps, is WorkoutEvent.LogHold, is WorkoutEvent.CorrectReps,
        is WorkoutEvent.RateSet, is WorkoutEvent.SetWeight, is WorkoutEvent.SetWorkingWeight, is WorkoutEvent.AddSet, is WorkoutEvent.AddExercise, is WorkoutEvent.RemoveExercise, is WorkoutEvent.Defer,
        is WorkoutEvent.Move, is WorkoutEvent.Rise, WorkoutEvent.FinishReviewed, WorkoutEvent.RequestFinish, WorkoutEvent.RequestDiscard, WorkoutEvent.Confirm,
        WorkoutEvent.Cancel,
        -> null
    }

internal const val FREE_WORKOUT = "@free"

private fun start(state: AppState, env: Env, planned: Routine? = null): Transition? {
    val routine = planned ?: state.routines.firstOrNull { it.id == state.nextRoutineId } ?: state.routines.firstOrNull() ?: return null
    val prepared = state.separateGoals(state.routines.firstOrNull { it.id == routine.id } ?: routine)
    val original = prepared.atLoads(routine)
    val adjusted = prepared.upcoming(original)
    val edit = prepared.nextEdits[routine.id]?.takeIf { adjusted != original }
    val ready = adjusted.slots.fold(prepared) { current, slot -> current.ensureProgress(slot.exerciseId) }
    val created = createWorkout(adjusted, ready::findExercise, ready.progress, ready.settings.unit, env.now, env.newId(), ready.settings.bar)
    // A one-time replacement must not move its shared weight in other routines.
    val workout = if (edit?.replacement == null) created else created.copy(exercises = created.exercises.map { log ->
        if (log.id == edit.replacement) log.copy(trial = true) else log
    })
    val updated = if (edit == null) ready else ready.copy(nextEdits = ready.nextEdits - routine.id)
    // A routine whose exercises were all deleted has nothing to do.
    if (workout.exercises.isEmpty()) return null
    return Transition(Session.Running(Run(workout, baseline = ready.progress)), updated, listOf(Effect.Started(workout)))
}

private fun tapSet(run: Run, state: AppState, event: WorkoutEvent.TapSet, env: Env): Transition? {
    val log = run.workout.exercises.getOrNull(event.exercise) ?: return null
    if (event.set !in log.sets.indices) return null
    val last = run.lastTap
    // A logged set tapped again right after the tap before on it: a bounce, not a missed rep.
    if (log.sets[event.set] != null && last != null && last.exerciseId == log.id && last.set == event.set && env.now - last.at in 0 until SET_TAP_GUARD_MILLIS) return null
    val target = log.targetReps
    val tapped = when {
        log.timed -> tapHold(run, state, event)
        target == null -> tapMaxSet(run, state, event, log)
        else -> logCount(run, state, event.exercise, event.set, nextReps(log.sets[event.set], target))
    } ?: return null
    // Only a tap that changed the set is remembered: one that opened a question or the hold timer changed nothing to bounce on.
    val after = tapped.session as? Session.Running ?: return tapped
    if (after.run.workout == run.workout) return tapped
    return tapped.copy(session = Session.Running(after.run.copy(lastTap = SetTap(log.id, event.set, env.now))))
}

/**
 * Set [set] of an exercise with a target logged as [reps], or cleared with null: what a tap does, and
 * what a number picked on an open set does in one step. Missed reps warn and rest longer, the set that
 * finishes the exercise with all reps feels like a success, and no rest follows the last set.
 */
private fun logCount(run: Run, state: AppState, exercise: Int, set: Int, reps: Int?): Transition {
    // An open set that is logged starts with the rating of the set before; a logged one counted down keeps its own.
    val before = run.workout.exercises[exercise]
    val filled = if (reps != null && before.sets[set] == null && state.settings.trackRir) prefilledRir(before, set, run.lastRir) else null
    val workout = run.workout.editLog(exercise) { log -> withReps(log, set, reps).let { if (filled != null) withRir(it, set, filled) else it } }
    val rated = if (filled != null) run.copy(lastRir = filled) else run
    val feel = when {
        reps != null && reps < before.minimumReps -> Feel.WARNING
        outcome(workout.exercises[exercise]) == Outcome.SUCCESS -> Feel.SUCCESS
        else -> Feel.TAP
    }
    val rest = when {
        reps == null || lastSetLogged(workout, exercise) -> Effect.StopRest
        reps >= before.minimumReps -> Effect.StartRest(state.settings.restDone, "All reps done.", exercise, set)
        else -> Effect.StartRest(state.settings.restMissed, "Missed reps. Rest longer.", exercise, set)
    }
    return Transition(Session.Running(rated.copy(workout = workout)), state, listOf(Effect.Haptic(feel), rest) + lastSet(workout, exercise, set, reps))
}

/**
 * An open max-reps set takes last time's count with one tap: most days it is the same again.
 * A logged one, or one with no last time, asks for the count.
 */
private fun tapMaxSet(run: Run, state: AppState, event: WorkoutEvent.TapSet, log: ExerciseLog): Transition? {
    val logged = log.sets[event.set]
    val last = lastReps(state.history, log.id, event.set)?.coerceAtMost(MAX_LOGGED_REPS)
    if (logged == null && last != null) return logReps(run, state, WorkoutEvent.LogReps(event.exercise, event.set, last))
    return Transition(Session.Running(run), state, listOf(Effect.AskReps(event.exercise, event.set, (logged ?: FIRST_MAX_REPS).coerceAtMost(MAX_LOGGED_REPS))))
}

/**
 * A timed set is not counted down by taps. An open one opens the hold timer, which takes the place
 * of a running rest; a logged one is cleared.
 */
private fun tapHold(run: Run, state: AppState, event: WorkoutEvent.TapSet): Transition {
    if (run.workout.exercises[event.exercise].sets[event.set] == null) {
        return Transition(Session.Running(run), state, listOf(Effect.Haptic(Feel.TAP), Effect.StopRest, Effect.OpenHold(event.exercise, event.set)))
    }
    val workout = run.workout.editLog(event.exercise) { withReps(it, event.set, null) }
    return Transition(Session.Running(run.copy(workout = workout)), state, listOf(Effect.Haptic(Feel.TAP), Effect.StopRest))
}

/**
 * True when the exercise has no open set left. No rest follows its last set: the lifter
 * moves on to the next exercise, and a timer for the old one would only be in the way.
 */
private fun lastSetLogged(workout: Workout, exercise: Int): Boolean =
    workout.exercises[exercise].sets.all { it != null }

/** [Effect.LastSet] when logging [reps] on set [set] left the exercise without an open set. */
private fun lastSet(workout: Workout, exercise: Int, set: Int, reps: Int?): List<Effect> =
    if (reps != null && lastSetLogged(workout, exercise)) listOf(Effect.LastSet(exercise, set)) else emptyList()

private fun logReps(run: Run, state: AppState, event: WorkoutEvent.LogReps): Transition? {
    val log = run.workout.exercises.getOrNull(event.exercise) ?: return null
    if (event.set !in log.sets.indices || log.timed) return null
    val target = log.targetReps
    if (target != null && event.reps != null) {
        if (event.reps !in 0..MAX_LOGGED_REPS) return null
        // A logged set keeps its rest: the picker corrects it like the rest screen does.
        if (log.sets[event.set] != null) return correctReps(run, state, WorkoutEvent.CorrectReps(event.exercise, event.set, event.reps))
        return logCount(run, state, event.exercise, event.set, event.reps)
    }
    if (target != null) return logCount(run, state, event.exercise, event.set, null)
    // A max-reps set holds 0 to MAX_LOGGED_REPS: what is above it was never counted.
    if (event.reps != null && event.reps !in 0..MAX_LOGGED_REPS) return null
    // A logged one is corrected like a set with a target: its rest runs on (the same count twice changes nothing).
    if (event.reps != null && log.sets[event.set] != null) return correctReps(run, state, WorkoutEvent.CorrectReps(event.exercise, event.set, event.reps))
    val workout = run.workout.editLog(event.exercise) { withReps(it, event.set, event.reps) }
    val rest = if (event.reps == null || lastSetLogged(workout, event.exercise)) Effect.StopRest
    else Effect.StartRest(state.settings.restDone, "Max set logged.", event.exercise, event.set)
    return Transition(Session.Running(run.copy(workout = workout)), state, listOf(Effect.Haptic(Feel.TAP), rest) + lastSet(workout, event.exercise, event.set, event.reps))
}

/** The reps question for a max-reps set, from a long press: it starts at what is logged, last time's count or [FIRST_MAX_REPS]. */
private fun enterReps(run: Run, state: AppState, event: WorkoutEvent.EnterReps): Transition? {
    val log = run.workout.exercises.getOrNull(event.exercise) ?: return null
    if (event.set !in log.sets.indices || log.timed || log.targetReps != null) return null
    val start = (log.sets[event.set] ?: lastReps(state.history, log.id, event.set) ?: FIRST_MAX_REPS).coerceAtMost(MAX_LOGGED_REPS)
    return Transition(Session.Running(run), state, listOf(Effect.AskReps(event.exercise, event.set, start)))
}

/** A logged count corrected after the fact. Only the count changes: no rest, no haptic, no question. */
private fun correctReps(run: Run, state: AppState, event: WorkoutEvent.CorrectReps): Transition? {
    val log = run.workout.exercises.getOrNull(event.exercise) ?: return null
    val logged = log.sets.getOrNull(event.set) ?: return null
    if (log.timed || event.reps == logged || event.reps !in 0..MAX_LOGGED_REPS) return null
    val workout = run.workout.editLog(event.exercise) { withReps(it, event.set, event.reps) }
    return Transition(Session.Running(run.copy(workout = workout)), state)
}

/** A rating given, changed or taken away. Like a correction: no rest, no haptic, no question. */
private fun rateSet(run: Run, state: AppState, event: WorkoutEvent.RateSet): Transition? {
    val log = run.workout.exercises.getOrNull(event.exercise) ?: return null
    if (!state.settings.trackRir || !canRate(log, event.set) || event.rir == rirOf(log, event.set)) return null
    if (event.rir != null && event.rir !in 0..MAX_RIR) return null
    val workout = run.workout.editLog(event.exercise) { withRir(it, event.set, event.rir) }
    return Transition(Session.Running(run.copy(workout = workout, lastRir = event.rir)), state)
}

/**
 * A hold that lasted its time, or one as long as possible, rests as long as a set with all reps.
 * One cut short rests as long as one with missed reps.
 */
private fun logHold(run: Run, state: AppState, event: WorkoutEvent.LogHold): Transition? {
    val log = run.workout.exercises.getOrNull(event.exercise) ?: return null
    if (!log.timed || event.set !in log.sets.indices || event.seconds !in 1..MAX_HELD_SECONDS) return null
    val workout = run.workout.editLog(event.exercise) { withReps(it, event.set, event.seconds) }
    val target = log.targetReps
    val short = target != null && event.seconds < target
    val feel = when {
        short -> Feel.WARNING
        outcome(workout.exercises[event.exercise]) == Outcome.SUCCESS && lastSetLogged(workout, event.exercise) -> Feel.SUCCESS
        else -> Feel.TAP
    }
    val rest = when {
        lastSetLogged(workout, event.exercise) -> Effect.StopRest
        short -> Effect.StartRest(state.settings.restMissed, "Hold cut short. Rest longer.", event.exercise, event.set)
        else -> Effect.StartRest(state.settings.restDone, "Held ${holdText(event.seconds)}.", event.exercise, event.set)
    }
    return Transition(Session.Running(run.copy(workout = workout)), state, listOf(Effect.Haptic(feel), rest) + lastSet(workout, event.exercise, event.set, event.seconds))
}

/** Saves the workout, moves the weights on and offers the next routine. Nothing logged discards instead. */
private fun finish(run: Run, state: AppState, env: Env): Transition {
    val workout = run.workout
    if (workout.exercises.all { outcome(it) == Outcome.SKIPPED }) return discard(run, state)
    val result = applyProgression(state.forRoutine(workout.routineId), workout, state.settings.bar, state.settings.trackRir)
    val planned = result.changes.fold(state) { acc, change ->
        val entry = result.progress[change.id]
        if (entry == null) acc else acc.storePlan(workout.routineId, change.id, entry)
    }
    val offered = (state.routines.firstOrNull { it.id == state.nextRoutineId } ?: state.routines.firstOrNull())?.id ?: state.nextRoutineId
    val finished = workout.copy(finishedAt = env.now)
    return Transition(
        Session.Idle,
        planned.copy(
            routines = planned.routines.map { if (it.id == workout.routineId) it.copy(lightNext = false) else it },
            history = listOf(finished) + state.history,
            nextRoutineId = nextRoutineId(state.routines, workout.routineId, offered),
        ),
        listOf(Effect.Haptic(Feel.DONE), Effect.StopRest, Effect.Saved(finished, result.changes)),
    )
}

/**
 * Throws the workout away and puts every working weight back to what it was when the workout
 * started, increments included. What it puts back is kept, so Undo can restore it.
 * An entry made during the workout (an added weight on a bodyweight exercise) is removed, and one
 * removed during it comes back. An entry whose custom exercise was deleted stays gone.
 */
private fun discard(run: Run, state: AppState): Transition {
    val changed = state.progress.filter { (id, entry) -> run.baseline[id] != entry }
    val cleared = run.baseline.filterKeys { it !in state.progress && state.findExercise(it) != null }
    val restored = buildMap {
        for ((id, entry) in state.progress) {
            if (id !in changed) put(id, entry) else run.baseline[id]?.let { put(id, it) }
        }
        putAll(cleared)
    }
    return Transition(
        Session.Discarded(run, undo = changed, cleared = cleared.keys),
        state.copy(progress = restored),
        listOf(Effect.StopRest, Effect.DiscardedWorkout(run.workout)),
    )
}

internal inline fun Session.mapActiveRun(change: (Run) -> Run): Session = when (this) {
    Session.Idle, is Session.Discarded -> this
    is Session.Running -> copy(run = change(run))
    is Session.ConfirmingFinish -> copy(run = change(run))
    is Session.ConfirmingDiscard -> copy(run = change(run))
}

private fun setWorkingWeight(session: Session, state: AppState, event: WorkoutEvent.SetWorkingWeight): Transition {
    val weight = event.weight.coerceIn(0.0, MAX_WEIGHT)
    val next = state.editProgress(event.id) { it.copy(weight = weight, fails = 0, wins = 0) }
    // The sets still to do follow, where the workout uses this weight: not a routine's own, and not a lighter session.
    fun follow(run: Run) = run.workout { workout ->
        val shared = state.slot(workout.routineId, event.id)?.plan == null
        workout.copy(exercises = workout.exercises.map { if (it.id == event.id && shared && !it.light && !it.trial && !it.comeback) it.withWorkingWeight(weight, keepLogged = true) else it })
    }
    val following = session.mapActiveRun(::follow)
    return Transition(following, next)
}

/** Moves an open exercise among the open ones. The finished ones keep their places in the log. */
private fun move(run: Run, event: WorkoutEvent.Move): Run? {
    val open = order(if (event.inWorkoutOrder) run.copy(arranged = true) else run, settling = null).filterNot { it.done }
    if (event.from !in open.indices || event.to !in open.indices || event.from == event.to) return null
    val moved = open.toMutableList().apply { add(event.to, removeAt(event.from)) }
    // The open exercises fill the places open exercises had, in the new order.
    val places = open.map { it.index }.sorted()
    val exercises = run.workout.exercises.toMutableList()
    places.forEachIndexed { k, place -> exercises[place] = moved[k].log }
    return run.workout { it.copy(exercises = exercises) }.copy(arranged = true)
}

fun isStarted(log: ExerciseLog): Boolean = log.sets.any { it != null }

fun isDone(log: ExerciseLog): Boolean = log.sets.all { it != null }

fun stageOf(workout: Workout): Stage = when {
    isComplete(workout) -> Stage.COMPLETE
    workout.exercises.all { outcome(it) == Outcome.SKIPPED } -> Stage.FRESH
    else -> Stage.UNDERWAY
}

/** An exercise of the running workout, where it sits in the log and whether it shows as finished. */
data class OrderedExercise(val log: ExerciseLog, val index: Int, val done: Boolean)

/**
 * The order the workout screen shows: the open exercises first, then the finished ones, which
 * fold up at the bottom. The open ones are sorted by [Run.ranking] (most recently worked on
 * first, the untouched ones after them in log order) until the lifter moves one by hand; then
 * they keep the log order, which is the lifter's order.
 * [settling] is the exercise tapped last. It counts as open for a moment even when finished,
 * so the card does not jump away under the thumb.
 */
fun order(run: Run, settling: String?): List<OrderedExercise> {
    val items = run.workout.exercises.mapIndexed { index, log -> OrderedExercise(log, index, done = log.id != settling && isDone(log)) }
    val open = items.filterNot { it.done }
    val sorted = if (run.arranged) {
        open
    } else {
        val (ranked, rest) = open.partition { it.log.id in run.ranking }
        ranked.sortedBy { run.ranking.indexOf(it.log.id) } + rest
    }
    return sorted + items.filter { it.done }
}

/** "Do later" needs another open exercise to go behind, and makes no sense for a finished one. */
fun canDefer(ordered: List<OrderedExercise>, item: OrderedExercise): Boolean =
    ordered.count { !it.done } > 1 && !isDone(item.log)

/** What this set of the exercise got the last time it was logged. Null when it never was. */
fun lastReps(history: List<Workout>, id: String, setIndex: Int): Int? {
    for (workout in history) {
        workout.exercises.firstOrNull { it.id == id }?.sets?.getOrNull(setIndex)?.let { return it }
    }
    return null
}

/** Starting point for a max-reps entry when there is no last time to go by. */
const val FIRST_MAX_REPS = 8

/** The built-in exercise or the lifter's own with this id. */
fun AppState.findExercise(id: String): Exercise? = catalogExercise(id) ?: customExercises.firstOrNull { it.id == id }

/**
 * The state with a working weight for the exercise. Unchanged when it has or needs none.
 * A bodyweight exercise needs none: it gets an entry only when the lifter adds weight, see [editProgress].
 */
fun AppState.ensureProgress(id: String): AppState {
    if (id in progress) return this
    val exercise = findExercise(id)
    if (exercise == null || exercise.equipment == Equipment.BODYWEIGHT) return this
    return copy(progress = progress + (id to startProgress(exercise, settings.unit)))
}

private val NO_ADDED_WEIGHT = ExerciseProgress(weight = 0.0, fails = 0, increment = 0.0)

/**
 * Changes the working weight of an exercise. For a bodyweight exercise that is the weight added on
 * top: it keeps an entry only while that is above 0, so an untouched and a reset install look the same.
 * It never progresses by itself, so fails and increment stay 0.
 */
fun AppState.editProgress(id: String, change: (ExerciseProgress) -> ExerciseProgress): AppState {
    if (findExercise(id)?.equipment == Equipment.BODYWEIGHT) {
        val weight = change(progress[id] ?: NO_ADDED_WEIGHT).weight
        return copy(progress = if (weight > 0) progress + (id to NO_ADDED_WEIGHT.copy(weight = weight)) else progress - id)
    }
    val ready = ensureProgress(id)
    val entry = ready.progress[id] ?: return this
    return ready.copy(progress = ready.progress + (id to change(entry)))
}

private fun Workout.editLog(index: Int, change: (ExerciseLog) -> ExerciseLog): Workout =
    if (index !in exercises.indices) this
    else copy(exercises = exercises.mapIndexed { at, log -> if (at == index) change(log) else log })
