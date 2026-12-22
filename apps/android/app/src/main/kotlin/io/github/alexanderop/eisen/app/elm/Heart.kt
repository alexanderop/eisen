package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.HeartTrace
import io.github.alexanderop.eisen.feature.timer.*
import io.github.alexanderop.eisen.feature.workout.TrainingMode

data class Monitor(val address: String, val name: String)
data class Heart(
    val monitor: Monitor? = null,
    val maximum: Int? = null,
    val scanning: Boolean = false,
    val nearby: List<Monitor> = emptyList(),
    val status: String? = null,
    val bpm: Int? = null,
    val lift: HeartTrace? = null,
    val activity: HeartTrace? = null,
)

val Model.recordHeart get() = timerRun != null || state.active != null || state.liveTraining?.reviewing == false

internal fun Model.heartUpdate(event: Msg.HeartRate, now: Long): Next {
    val h = heart
    fun show(value: Heart) = copy(heart = value).only()
    return when (event) {
        Msg.HeartRate.Scan -> show(h.copy(scanning = true, nearby = emptyList(), status = "Looking for monitors…"))
        is Msg.HeartRate.Found -> if (!h.scanning) only() else show(h.copy(nearby = (h.nearby + event.device).distinctBy { it.address }))
        is Msg.HeartRate.Select -> show(h.copy(monitor = event.device, scanning = false, nearby = emptyList(), status = null, bpm = null))
        is Msg.HeartRate.Status -> {
            val text = if (h.scanning && event.text == null && h.nearby.isEmpty()) "No monitors found. Check broadcasting and try again." else event.text
            show(h.copy(status = text, scanning = false, bpm = null))
        }
        is Msg.HeartRate.Maximum -> show(h.copy(maximum = event.value?.coerceIn(100, 250)))
        is Msg.HeartRate.Reading -> {
            if (!recordHeart || h.monitor == null || event.bpm !in 1..300) return only()
            var next = h.copy(status = null, bpm = event.bpm)
            fun sample(trace: HeartTrace?, millis: Long, rest: Boolean) =
                (trace ?: HeartTrace(h.maximum)).append(millis / 1000, event.bpm, rest)
            state.active?.let {
                next = next.copy(lift = sample(h.lift ?: it.heart, now - it.startedAt, (rest?.endsAt ?: 0L) > now))
            }
            state.liveTraining?.takeIf { !it.reviewing && it.pausedAt == null && !it.over(now) }?.let {
                val elapsed = it.elapsed(now)
                val plan = it.current.tabata
                val resting = when {
                    plan != null -> timerView(plan.config(), elapsed % (plan.roundSeconds * 1000L)).phase == TimerPhase.REST
                    it.mode == TrainingMode.INTERVALS || it.mode == TrainingMode.BOXING ->
                        timerView(liveConfig(this, it), elapsed + TIMER_LEAD_IN_SECONDS * 1000L).phase == TimerPhase.REST
                    else -> false
                }
                next = next.copy(activity = sample(h.activity ?: it.heart, now - it.startedAt, resting))
            }
            var updated = copy(heart = next)
            if (listOfNotNull(next.lift, next.activity).any { it.points.size % 15 == 0 }) updated = updated.flushHeart()
            val running = timer as? TimerState.Running ?: return updated.only()
            val run = running.run
            val view = timerView(run.config, activeTime(run, now))
            if (run.pausedAt != null || view.phase !in listOf(TimerPhase.WORK, TimerPhase.REST)) return updated.only()
            val trace = sample(run.heart, view.elapsed, view.phase == TimerPhase.REST)
            if (trace === run.heart) return updated.only()
            val changed = run.copy(heart = trace)
            updated = updated.copy(timer = running.copy(run = changed))
            if (trace.points.size % 15 == 0) updated and Cmd.SaveTimer(changed) else updated.only()
        }
    }
}

/** Batch the main file writes. Flush before any action that can finish or replace the owner. */
internal fun Model.flushHeart(): Model {
    if (heart.lift == null && heart.activity == null) return this
    val updated = heart.lift?.let { trace -> session.mapActiveRun { it.copy(workout = it.workout.copy(heart = trace)) } } ?: session
    val live = state.liveTraining
    return copy(
        session = updated, heart = heart.copy(lift = null, activity = null),
        state = state.copy(active = updated.active, liveTraining = if (heart.activity == null) live else live?.copy(heart = heart.activity)),
    )
}
