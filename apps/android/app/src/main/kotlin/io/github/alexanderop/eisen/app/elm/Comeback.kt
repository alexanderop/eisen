package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.feature.workout.*

private const val DAY_MILLIS = 86_400_000L

data class ComebackOffer(val days: Long, val percent: Int, val fewerSets: Boolean)

/** Only logged strength matters. A recent cardio session does not hide a comeback.
 * Use the last real session, including manually logged strength, not the next scheduled date.
 */
fun comebackOffer(state: AppState, workout: Workout): ComebackOffer? {
    if (workout.comebackPercent != null || stageOf(workout) != Stage.FRESH ||
        workout.exercises.none { !it.timed && !it.light && !it.trial }) return null
    val lastLifts = state.history.asSequence().filter { it.id != workout.id && it.exercises.any { log -> log.sets.any { n -> n != null && n > 0 } } }
        .mapNotNull { it.finishedAt }
    val otherStrength = state.activitySessions.asSequence()
        .filter { it.routine.blocks.any { block -> resolvedMode(block) == TrainingMode.STRENGTH } }
        .map { it.finishedAt ?: it.startedAt ?: it.loggedAt }
    val last = (lastLifts + otherStrength).filter { it in 0..workout.startedAt }.maxOrNull() ?: return null
    val days = (workout.startedAt - last) / DAY_MILLIS
    val percent = comebackReduction(days) ?: return null
    return ComebackOffer(days, percent, days >= 14)
}

internal fun chooseComeback(msg: Msg.WorkoutScreen.Comeback, model: Model): Next {
    val running = model.session as? Session.Running ?: return model.only()
    val workout = running.workout
    if (workout.id != msg.workoutId || comebackOffer(model.state, workout) == null) return model.only()
    val percent = msg.percent
    if (percent != null && percent !in comebackPercentages) return model.only()
    val next = workout.copy(comebackPercent = percent ?: 0, exercises = if (percent == null) workout.exercises else
        workout.exercises.map { it.forComeback(percent, msg.fewerSets, workout.unit, model.settings.bar) })
    return model.copy(session = Session.Running(running.run.copy(workout = next)), warmupDone = emptySet()).only()
}
