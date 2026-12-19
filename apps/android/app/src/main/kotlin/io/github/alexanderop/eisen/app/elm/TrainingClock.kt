package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.core.TimerEpoch

/** A workout owns one time reference, shared by its running block, pauses, holds and rests.
 * Align before interpreting any input, even when the first event after a correction is Finish. */
internal fun Model.alignTraining(clock: TimerEpoch?, now: Long): Model {
    val live = state.liveTraining?.takeUnless { it.reviewing }
    if (clock == null || (state.active == null && live == null)) return this
    val shift = clock.correctionSince(state.trainingEpoch) ?: return this
    val aligned = session.mapActiveRun { run ->
        val workout = run.workout.copy(startedAt = (run.workout.startedAt + shift).coerceAtLeast(0))
        run.copy(workout = workout, lastTap = run.lastTap?.let { it.copy(at = it.at + shift) })
    }
    val adjusted = live?.copy(
        startedAt = (live.startedAt + shift).coerceAtLeast(0),
        anchor = (live.anchor + shift).coerceAtLeast(0),
        pausedAt = live.pausedAt?.let { (it + shift).coerceAtLeast(0) },
    )
    return copy(
        now = now, session = aligned,
        state = state.copy(active = aligned.active, liveTraining = adjusted ?: state.liveTraining, trainingEpoch = clock),
        rest = rest?.copy(startedAt = rest.startedAt + shift, endsAt = rest.endsAt + shift),
        overlay = hold?.let { it.copy(startsAt = it.startsAt + shift) } ?: overlay,
    )
}

/** Keep the initial reference through sampling jitter. A completed session no longer follows the clock. */
internal fun AppState.withTrainingClock(clock: TimerEpoch?): AppState {
    val epoch = if (active != null || liveTraining?.reviewing == false) trainingEpoch ?: clock else null
    return if (epoch == trainingEpoch) this else copy(trainingEpoch = epoch)
}
