package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.timer.*
import io.github.alexanderop.eisen.feature.timer.boxing.MAX_BOXING_ROUNDS
import io.github.alexanderop.eisen.feature.timer.boxing.boxingView
import io.github.alexanderop.eisen.feature.workout.*

private const val LEAD = TIMER_LEAD_IN_SECONDS * 1000L

/** Fit whole rounds into the chosen duration. The last round has no trailing rest. */
internal fun liveConfig(model: Model, live: LiveTraining): TimerConfig {
    live.current.guide?.let { guide ->
        val mode = TIMER_MODES.find { it.title == guide.format }
        if (mode != null) return TimerConfig(mode, guide.work, guide.rest, guide.rounds,
            if (mode == TimerMode.BOXING) lastTimerConfig(model, mode).boxing else null)
    }
    live.current.tabata?.let { return it.config() }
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
    calls = sessionCalls(model),
    startedAt = live.anchor - LEAD,
    pausedAt = live.pausedAt,
    seed = live.seed,
)

data class LivePhase(
    val label: String, val call: String?, val left: Int?,
    val progress: Float? = null, val detail: String? = null, val interval: Int? = null,
)

/** The view caches this object for a single activity. Generating every boxing cue on each tick is expensive. */
class LiveGuide(model: Model, live: LiveTraining) {
    private val guide = live.current.guide
    private val timer = liveTimer(model, live)
    private val intervals = live.current.tabata?.let { SessionIntervals(model, live, it) }
    private val cues = if (timer.config.mode == TimerMode.BOXING) runCues(timer) else emptyList()

    fun phase(elapsed: Long): LivePhase {
        intervals?.let { return it.phase(elapsed) }
        val config = timer.config
        if (config.mode == TimerMode.FOR_TIME) return LivePhase("For time", null, null)
        if (config.mode == TimerMode.AMRAP) return LivePhase("Countdown", null, null)
        val warm = (guide?.warmup ?: 0) * 1000L
        val cool = (guide?.cooldown ?: 0) * 1000L
        fun steady(label: String, spent: Long, length: Long) =
            LivePhase(label, null, ((length - spent + 999) / 1000).toInt(), spent.toFloat() / length)
        if (elapsed < warm) return steady("Warm-up", elapsed, warm)
        if (guide != null && cool > 0 && elapsed >= guide.seconds * 1000L - cool)
            return steady("Cooldown", elapsed - guide.seconds * 1000L + cool, cool)
        val active = elapsed - warm + LEAD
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

/** Keep the interval countdown inside warm-up and reserve the completion call for the end of cooldown. */
private fun cardioSchedule(model: Model, live: LiveTraining): Cmd.ScheduleTimer {
    val guide = requireNotNull(live.current.guide)
    val timer = liveTimer(model, live)
    val work = schedule(model, timer.copy(startedAt = timer.startedAt + guide.warmup * 1000L), model.now)
    val finish = live.anchor + live.limit
    val sounds = work.sounds.filterNot { it.sound == "complete" && guide.cooldown > 0 }.toMutableList()
    if (guide.cooldown > 0) {
        val transition = finish - guide.cooldown * 1000L
        if (timer.calls.phases) {
            sounds += TimerSound(transition + VOICE_AFTER_BEEP, "rest")
            sounds += TimerSound(finish + VOICE_AFTER_BEEP, "complete")
        }
        if (timer.calls.beeps) sounds += TimerSound(finish, "beep-long")
    }
    return work.copy(sounds = sounds.filter { it.at >= model.now && (sessionVoice(model) || it.sound.startsWith("beep")) }
        .sortedBy { it.at }, awakeUntil = finish + TIMER_TAIL_MILLIS)
}

private fun liveCommands(model: Model, live: LiveTraining): List<Cmd> {
    val tabata = live.current.tabata
    val schedule = when {
        live.pausedAt != null || live.over(model.now) -> Cmd.ScheduleTimer(emptyList(), emptyList(), null)
        live.countsUp -> {
            // A stopwatch has no final call or deadline, and needs no wake lock.
            val start = if (live.anchor == model.now && sessionCalls(model).phases) listOf(TimerSound(live.anchor, "go")) else emptyList()
            Cmd.ScheduleTimer(start, emptyList(), null)
        }
        live.current.guide?.let { it.warmup + it.cooldown > 0 } == true -> cardioSchedule(model, live)
        tabata != null -> SessionIntervals(model, live, tabata).schedule(liveTimer(model, live))
        else -> {
            val scheduled = schedule(model, liveTimer(model, live), model.now)
            if (sessionVoice(model)) scheduled else scheduled.copy(sounds = scheduled.sounds.filter { it.sound.startsWith("beep") })
        }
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
    val intervalTime = live.elapsed(now) - (live.current.guide?.warmup ?: 0) * 1000L
    val rounds = timerView(timer.config, intervalTime + LEAD).roundsDone.takeIf { it > 0 }
    val calls = boxingTotalsOf(timer, now)
    val metrics = when (timer.config.mode) {
        TimerMode.BOXING -> SportMetrics(
            rounds = rounds, combinations = calls?.first?.takeIf { it > 0 }, punches = calls?.second?.takeIf { it > 0 },
        )
        TimerMode.TABATA -> live.current.tabata?.let { SessionIntervals(model, live, it).metrics(live.elapsed(now)) }
            ?: SportMetrics(intervals = rounds)
        else -> SportMetrics(sets = live.sets, rounds = live.completedRounds.takeIf { it > 0 })
    }
    return live.current.copy(minutes = (seconds + 59) / 60, seconds = seconds, metrics = metrics, exerciseSplits = live.exerciseSplits)
}

internal fun liveUpdate(msg: Msg.Live, model: Model, env: Env): Next {
    val now = env.now
    val live = model.state.liveTraining
    if (msg is Msg.Live.Voice && live == null) {
        val draft = model.activityDraft ?: return model.only()
        return model.copy(activityDraft = draft.copy(voice = msg.enabled)).only()
    }
    if (msg is Msg.Live.Start) {
        val draft = model.activityDraft ?: return model.only()
        if (live != null || model.state.active != null || model.timer != null || model.pendingStart != null ||
            draft.calories != null || !validBlocks(draft.blocks) ||
            draft.blocks.any { it.metrics != SportMetrics() }) return model.only()
        val run = LiveTraining(draft.blocks, draft.title, now, env.newSeed(), routineSource = draft.routineSource, voice = draft.voice, paceTarget = msg.target)
        val (stopped, stop) = stopRest(model)
        val started = stopped.copy(now = now, activityDraft = null).withState { it.copy(liveTraining = run) }
        val commands = stop + liveCommands(started, run)
        if (!model.notifications.granted && !model.notifications.asked) {
            return started.notifications { it.copy(asked = true) } and commands +
                listOf(Cmd.MarkNotificationsAsked, Cmd.Ui(UiEvent.RequestNotificationPermission))
        }
        return started and commands
    }
    if (live == null || model.timer != null) return model.only()
    val benchmark = liveBenchmark(live)
    if (live.reviewing) {
        if (msg != Msg.Live.Round(-1) || benchmark == null || !canUndoBenchmark(live)) return model.only()
        val back = live.copy(done = live.done.dropLast(1), finishedAt = null, exerciseSplits = live.exerciseSplits.dropLast(1),
            completedRounds = benchmark.rounds - 1)
        val restored = model.copy(now = now, activityDraft = null).withState { it.copy(liveTraining = back) }
        return restored and liveCommands(restored, back)
    }
    fun change(updated: LiveTraining): Model = model.copy(now = now).withState { it.copy(liveTraining = updated) }
    fun run(updated: LiveTraining): Next {
        val next = change(updated)
        return next and liveCommands(next, updated)
    }
    return when (msg) {
        is Msg.Live.Start -> model.only()
        Msg.Live.Minimise -> nav(Msg.Nav.SelectTab(Tab.HOME), model.copy(liveMinimised = true), env)
        Msg.Live.Inspect -> model.copy(liveMinimised = false, now = now).only()
        Msg.Live.Return -> {
            val open = model.copy(liveMinimised = false, now = now)
            if (live.pausedAt != null) liveUpdate(Msg.Live.Resume, open, env) else open.only()
        }
        is Msg.Live.Voice -> run(live.copy(voice = msg.enabled))
        is Msg.Live.Add, is Msg.Live.ChangeNext -> {
            val next = live.index + 1
            val plan = live.plan.toMutableList()
            val block = when (msg) {
                is Msg.Live.Add -> msg.block.also {
                    val additions = listOf(it) + msg.more
                    if (additions.any { part -> part.metrics != SportMetrics() } || !validBlocks(additions) ||
                        additions.sumOf { part -> part.durationSeconds } > live.budget - live.elapsed(now) / 1000) return model.only()
                    plan.addAll(next, additions)
                }
                is Msg.Live.ChangeNext -> {
                    if (next !in plan.indices || plan[next].sport != msg.block.sport) return model.only()
                    msg.block.also { plan[next] = it }
                }
                else -> return model.only()
            }
            if (block.metrics != SportMetrics() || !validBlocks(plan) ||
                block.durationSeconds > live.budget - live.elapsed(now) / 1000) return model.only()
            val updated = live.copy(plan = plan)
            val added = change(updated)
            // Appending never moves the current clock or replaces the audio already queued.
            if (msg is Msg.Live.Add && msg.start && live.over(now)) liveUpdate(Msg.Live.Next, added, env)
            else added and liveNotice(updated, now)
        }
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
            if (benchmark != null && live.exerciseSplits.size == benchmark.steps) return model.only()
            // Shift both timestamps on a backward correction so the clock resumes
            // immediately with the time already trained, even after a restart.
            val shift = now - pause
            run(live.copy(
                startedAt = (live.startedAt + minOf(0L, shift)).coerceAtLeast(0),
                anchor = (live.anchor + shift).coerceAtLeast(0),
                pausedAt = null,
            ))
        }
        is Msg.Live.Round -> {
            val guide = live.current.guide ?: return model.only()
            if (benchmark != null) {
                val splits = live.exerciseSplits
                val elapsed = live.elapsed(now)
                if (msg.delta == -1 && splits.isNotEmpty()) {
                    val back = live.copy(exerciseSplits = splits.dropLast(1), completedRounds = (splits.size - 1) / benchmark.moves.size)
                    return if (splits.size == benchmark.steps) run(back.copy(pausedAt = null)) else change(back).only()
                }
                if (msg.delta != 1 || elapsed < 1000 || live.over(now) || live.pausedAt != null ||
                    splits.size >= benchmark.steps || elapsed - (splits.lastOrNull() ?: 0.0) * 1000 < TAP_GUARD_MILLIS) return model.only()
                val updated = live.copy(exerciseSplits = splits + elapsed / 1000.0, completedRounds = (splits.size + 1) / benchmark.moves.size)
                if (updated.exerciseSplits.size < benchmark.steps) return change(updated).only()
                // Stop on the last rep. Let the athlete undo before starting the next activity.
                return if (live.last(now)) liveUpdate(Msg.Live.Next, change(updated), env)
                    else run(updated.copy(pausedAt = now))
            }
            val count = live.completedRounds + msg.delta
            if (live.elapsed(now) < 1000 || !guide.countRounds || msg.delta !in listOf(-1, 1) || live.pausedAt != null || live.over(now) ||
                count !in 0..10000 || (guide.format == "For Time" && count > guide.rounds)) return model.only()
            val updated = change(live.copy(completedRounds = count))
            if (guide.format == "For Time" && count == guide.rounds)
                liveUpdate(Msg.Live.Next, updated, env)
            else updated.only()
        }
        is Msg.Live.Sets -> {
            if (live.mode != TrainingMode.STRENGTH || !SportMetrics(sets = msg.sets).valid()) return model.only()
            change(live.copy(sets = msg.sets)).only()
        }
        Msg.Live.Discard -> model.withState { it.copy(liveTraining = null) }.only()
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
                change(finished).copy(activityDraft = finished.review()).only()
            } else {
                val latestStart = (now - done.sumOf { it.durationSeconds } * 1000L).coerceAtLeast(0)
                run(live.copy(
                    index = live.index + 1, done = done, sets = emptyList(), completedRounds = 0, exerciseSplits = emptyList(),
                    startedAt = minOf(live.startedAt, latestStart), anchor = now, pausedAt = null, seed = env.newSeed(),
                ))
            }
        }
    }
}
