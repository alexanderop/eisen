package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.timer.*
import io.github.alexanderop.eisen.feature.timer.boxing.MAX_BOXING_ROUNDS
import io.github.alexanderop.eisen.feature.timer.boxing.boxingView
import io.github.alexanderop.eisen.feature.workout.*

private const val LEAD = TIMER_LEAD_IN_SECONDS * 1000L

/** Fit whole rounds into the chosen duration. The last round has no trailing rest. */
internal fun liveConfig(model: Model, live: LiveTraining): TimerConfig {
    val total = (live.limit / 1000).toInt()
    val boxing = live.mode == TrainingMode.BOXING
    if (boxing || live.mode == TrainingMode.INTERVALS) {
        val mode = if (boxing) TimerMode.BOXING else TimerMode.TABATA
        val target = if (boxing) 240 else 60
        val counts = if (boxing) 1..MAX_BOXING_ROUNDS else 2..MAX_TIMER_ROUNDS
        val preferred = if (boxing) 60 else 15
        val plan = if (boxing) lastTimerConfig(model, mode).boxing else null
        // total + rest must divide into count equal work/rest pairs. Near the upper
        // round limit the nearest pair can have zero rest, so try nearby counts too.
        val ideal = (total + target - 1) / target
        for (count in counts.sortedBy { kotlin.math.abs(ideal - it) }) {
            val pair = (total + preferred + count / 2) / count
            for (seconds in listOf(pair, pair + 1, pair - 1)) {
                val rest = seconds * count - total
                val config = timerConfig(TimerConfig(mode, seconds - rest, rest, count, plan))
                if (timerSeconds(config) == total) return config
            }
        }
    }
    // Outside the coach's supported length, keep the full duration instead of truncating it.
    return TimerConfig(TimerMode.AMRAP, total, 0, 1)
}

/** Reuse the same recorded calls and vibration schedule without starting or filing a standalone timer. */
private fun liveTimer(model: Model, live: LiveTraining) = TimerRun(
    id = "mixed:${live.startedAt}:${live.index}",
    name = live.current.sport,
    config = liveConfig(model, live),
    calls = model.settings.timerCalls,
    startedAt = live.anchor - LEAD,
    pausedAt = live.pausedAt,
    seed = live.seed,
)

data class LivePhase(val label: String, val call: String?, val left: Int?)

/** The view caches this object for a single activity. Generating every boxing cue on each tick is expensive. */
class LiveGuide(model: Model, live: LiveTraining) {
    private val timer = liveTimer(model, live)
    private val cues = if (timer.config.mode == TimerMode.BOXING) runCues(timer) else emptyList()

    fun phase(elapsed: Long): LivePhase {
        val config = timer.config
        if (config.mode == TimerMode.AMRAP) return LivePhase("Countdown", null, null)
        val active = elapsed + LEAD
        val view = timerView(config, active)
        val box = if (config.mode == TimerMode.BOXING) boxingView(config, cues, active) else null
        val label = "${phaseName(view.phase)} · Round ${view.round} of ${config.rounds}"
        val call = box?.combo?.names ?: box?.say ?: box?.round?.theme?.title
        return LivePhase(label, call, view.phaseLeft?.let { ((it + 999) / 1000).toInt() })
    }
}

internal fun liveNotice(live: LiveTraining, now: Long): Cmd.ShowTimer {
    val paused = live.pausedAt != null
    val over = live.over(now)
    val next = live.plan.getOrNull(live.index + 1)
    val text = when {
        over -> if (next == null) "Ready to review" else "Up next · ${next.sport}"
        paused -> "Paused"
        else -> "Activity ${live.index + 1} of ${live.plan.size}"
    }
    return Cmd.ShowTimer(TimerNotice(
        title = live.current.sport, text = text,
        base = when {
            paused || over -> null
            live.countsUp -> live.anchor
            else -> live.anchor + live.limit
        },
        countDown = !live.countsUp, paused = paused,
        toggleLabel = if (over) "" else if (paused) "Resume" else "Pause",
        endLabel = if (live.last(now)) "Review" else "Next activity",
        live = true,
    ))
}

private fun liveCommands(model: Model, live: LiveTraining): List<Cmd> {
    val schedule = when {
        live.pausedAt != null || live.over(model.now) -> Cmd.ScheduleTimer(emptyList(), emptyList(), null)
        live.countsUp -> {
            // A stopwatch has no final call or deadline, and needs no wake lock.
            val start = if (live.anchor == model.now && model.settings.timerCalls.phases) listOf(TimerSound(live.anchor, "go")) else emptyList()
            Cmd.ScheduleTimer(start, emptyList(), null)
        }
        else -> schedule(model, liveTimer(model, live), model.now)
    }
    return listOf(schedule, liveNotice(live, model.now))
}

private fun LiveTraining.review() = ActivityDraft(done, title, startedAt = startedAt, finishedAt = finishedAt, routineSource = routineSource)

internal fun restoreLive(model: Model): Next {
    val live = model.state.liveTraining ?: return model.only()
    if (live.reviewing) return model.copy(activityDraft = live.review()).only()
    if (model.timer != null) return model.only()
    return model and liveCommands(model, live)
}

private fun completedBlock(model: Model, live: LiveTraining, now: Long): ActivityBlock? {
    // Sets can be logged while paused before the first tick. One second is the smallest saved block.
    val seconds = (live.elapsed(now) / 1000).toInt().coerceAtLeast(if (live.sets.isEmpty()) 0 else 1)
    if (seconds == 0) return null
    val timer = liveTimer(model, live)
    val rounds = timerView(timer.config, live.elapsed(now) + LEAD).roundsDone.takeIf { it > 0 }
    val calls = boxingTotalsOf(timer, now)
    val metrics = when (timer.config.mode) {
        TimerMode.BOXING -> SportMetrics(
            rounds = rounds, combinations = calls?.first?.takeIf { it > 0 }, punches = calls?.second?.takeIf { it > 0 },
        )
        TimerMode.TABATA -> SportMetrics(intervals = rounds)
        else -> SportMetrics(sets = live.sets)
    }
    return live.current.copy(minutes = (seconds + 59) / 60, seconds = seconds, metrics = metrics)
}

internal fun liveUpdate(msg: Msg.Live, model: Model, env: Env): Next {
    val now = env.now
    val live = model.state.liveTraining
    if (msg == Msg.Live.Start) {
        val draft = model.activityDraft ?: return model.only()
        if (live != null || model.state.active != null || model.timer != null || model.pendingStart != null ||
            !validBlocks(draft.blocks) ||
            draft.blocks.any { it.metrics != SportMetrics() }) return model.only()
        val run = LiveTraining(draft.blocks, draft.title, now, env.newSeed(), routineSource = draft.routineSource)
        val (stopped, stop) = stopRest(model)
        val started = stopped.copy(now = now, activityDraft = null).withState { it.copy(liveTraining = run) }
        val commands = stop + liveCommands(started, run)
        if (!model.notifications.granted && !model.notifications.asked) {
            return started.notifications { it.copy(asked = true) } and commands +
                listOf(Cmd.MarkNotificationsAsked, Cmd.Ui(UiEvent.RequestNotificationPermission))
        }
        return started and commands
    }
    if (live == null || live.reviewing || model.timer != null) return model.only()
    fun change(updated: LiveTraining): Model = model.copy(now = now).withState { it.copy(liveTraining = updated) }
    fun run(updated: LiveTraining): Next {
        val next = change(updated)
        return next and liveCommands(next, updated)
    }
    return when (msg) {
        Msg.Live.Start -> model.only()
        Msg.Live.Tick -> {
            if (live.pausedAt != null) return model.only()
            // The clock was set back between two ticks: the time already trained stays, as on Resume.
            val back = now - model.now
            if (back < 0) run(live.copy(startedAt = (live.startedAt + back).coerceAtLeast(0), anchor = (live.anchor + back).coerceAtLeast(0)))
            else model.copy(now = now).only()
        }
        Msg.Live.Pause -> if (live.pausedAt != null || live.over(now)) model.only()
            else run(live.copy(pausedAt = maxOf(now, live.anchor)))
        Msg.Live.Resume -> {
            val pause = live.pausedAt ?: return model.only()
            // Shift both timestamps on a backward correction so the clock resumes
            // immediately with the time already trained, even after a restart.
            val shift = now - pause
            run(live.copy(
                startedAt = (live.startedAt + minOf(0L, shift)).coerceAtLeast(0),
                anchor = (live.anchor + shift).coerceAtLeast(0),
                pausedAt = null,
            ))
        }
        is Msg.Live.Sets -> {
            if (live.mode != TrainingMode.STRENGTH || !SportMetrics(sets = msg.sets).valid()) return model.only()
            change(live.copy(sets = msg.sets)).only()
        }
        Msg.Live.Discard -> model.withState { it.copy(liveTraining = null) } and Cmd.HideTimer
        Msg.Live.Next, Msg.Live.Skip, Msg.Live.Finish -> {
            if (msg == Msg.Live.Skip && live.sets.isNotEmpty()) return model.only()
            val block = if (msg == Msg.Live.Skip) null else completedBlock(model, live, now)
            if (msg == Msg.Live.Next && block == null) return model.only()
            val done = live.done + listOfNotNull(block)
            if (msg == Msg.Live.Finish || live.index == live.plan.lastIndex || done.sumOf { it.durationSeconds } >= MAX_ACTIVITY_MINUTES * 60) {
                if (done.isEmpty()) return model.only()
                // A backwards clock adjustment must not produce an invalid visit that reload drops.
                val end = maxOf(now, live.pausedAt ?: live.anchor, live.startedAt + 1)
                val finished = live.copy(done = done, sets = emptyList(), finishedAt = end)
                change(finished).copy(activityDraft = finished.review()) and Cmd.HideTimer
            } else {
                val latestStart = (now - done.sumOf { it.durationSeconds } * 1000L).coerceAtLeast(0)
                run(live.copy(
                    index = live.index + 1, done = done, sets = emptyList(),
                    startedAt = minOf(live.startedAt, latestStart), anchor = now, pausedAt = null, seed = env.newSeed(),
                ))
            }
        }
    }
}
