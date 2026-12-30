package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.zonesWithin
import io.github.alexanderop.eisen.core.suggestedZones
import io.github.alexanderop.eisen.core.HeartTrace
import io.github.alexanderop.eisen.feature.timer.*
import io.github.alexanderop.eisen.feature.workout.TrainingMode

data class Monitor(val address: String, val name: String)
data class Heart(
    val monitor: Monitor? = null,
    val maximum: Int? = null,
    /** The lifter's own zones. Null follows [maximum]. */
    val ownZones: List<Int>? = null,
    val scanning: Boolean = false,
    val nearby: List<Monitor> = emptyList(),
    val status: String? = null,
    val bpm: Int? = null,
    val preview: Boolean = false,
    val reconnect: Int = 0,
    val lastFailure: String? = null,
    val trainingFailure: String? = null,
    val events: List<String> = emptyList(),
    val lift: HeartTrace? = null,
    val activity: HeartTrace? = null,
) {
    /** Where zones 2 to 5 begin. Null while no maximum is set. */
    val zones: List<Int>? get() = ownZones ?: maximum?.let(::suggestedZones)
}

val Model.recordHeart get() = timerRun != null || state.active != null || state.liveTraining?.reviewing == false

val Model.listenHeart get() = recordHeart || (visible && heart.preview)

// Only controlled radio messages go into the report. Never include a device name, address or pulse.
private fun Heart.log(now: Long, event: String) =
    copy(events = (events + "${now / 1000} $event").takeLast(24))

fun Heart.diagnostics() = buildString {
    appendLine("Eisen · Bluetooth LE heart rate (180D / 2A37)")
    appendLine("Monitor selected=${monitor != null}, receiving=${bpm != null}")
    trainingFailure?.let { appendLine("Last training issue: $it") }
    lastFailure?.let { appendLine("Last issue: $it") }
    appendLine("Recent events (Unix seconds)")
    append(events.joinToString("\n"))
}

internal fun Model.heartUpdate(event: Msg.HeartRate, now: Long): Next {
    val h = heart
    fun show(value: Heart) = copy(heart = value).only()
    return when (event) {
        is Msg.HeartRate.Preview -> show(h.copy(preview = event.open))
        Msg.HeartRate.Reconnect -> if (h.monitor == null) only() else
            show(h.copy(reconnect = h.reconnect + 1, bpm = null, status = null).log(now, "Manual reconnect"))
        Msg.HeartRate.CopyDiagnostics -> this and Cmd.Ui(UiEvent.CopyText(h.diagnostics()))
        Msg.HeartRate.Scan -> show(h.log(now, "Scan started").copy(scanning = true, nearby = emptyList(), status = "Looking for monitors…"))
        is Msg.HeartRate.Found -> if (!h.scanning) only() else show(h.copy(nearby = (h.nearby + event.device).distinctBy { it.address }))
        is Msg.HeartRate.Select -> show(h.copy(
            monitor = event.device, scanning = false, nearby = emptyList(), status = null, bpm = null,
            lastFailure = null, trainingFailure = null, events = if (event.device == null) emptyList() else h.log(now, "Monitor selected").events,
        ))
        is Msg.HeartRate.Status -> {
            val text = if (h.scanning && event.text == null && h.nearby.isEmpty()) "No monitors found. Check broadcasting and try again." else event.text
            val detail = event.failure ?: text ?: "Scan complete"
            val context = if (recordHeart && h.monitor != null) "Training" else "Settings"
            show(h.copy(
                status = text, scanning = false, bpm = null,
                lastFailure = event.failure ?: h.lastFailure,
                trainingFailure = event.failure?.takeIf { recordHeart && h.monitor != null } ?: h.trainingFailure,
            ).log(now, "$context · $detail"))
        }
        is Msg.HeartRate.Maximum -> {
            val maximum = event.value?.coerceIn(100, 250)
            show(h.copy(maximum = maximum, ownZones = maximum?.let { zonesWithin(h.ownZones, it) }))
        }
        is Msg.HeartRate.Zones -> show(h.copy(ownZones = h.maximum?.let { zonesWithin(event.starts, it) }))
        is Msg.HeartRate.Reading -> {
            if (!listenHeart || h.monitor == null || event.bpm !in 1..300) return only()
            val receiving = if (h.bpm == null) h.log(now, if (recordHeart) "Training readings started" else "Preview readings started") else h
            var next = receiving.copy(status = null, bpm = event.bpm)
            if (!recordHeart) return show(next)
            fun sample(trace: HeartTrace?, millis: Long, rest: Boolean) =
                (trace ?: HeartTrace(h.maximum, zones = h.ownZones)).append(millis / 1000, event.bpm, rest)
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
            val call = heartCall(changed, activeTime(changed, now), event.bpm)?.takeIf { it !in running.heartCalls }
            updated = updated.copy(timer = running.copy(run = changed, heartCalls = running.heartCalls + setOfNotNull(call)))
            updated and listOfNotNull(
                Cmd.SaveTimer(changed).takeIf { trace.points.size % 15 == 0 },
                call?.let { Cmd.PlayTimerSound(it.sound) },
            )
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
