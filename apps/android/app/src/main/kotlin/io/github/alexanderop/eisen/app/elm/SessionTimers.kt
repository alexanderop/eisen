package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.timer.*
import io.github.alexanderop.eisen.feature.timer.boxing.*
import io.github.alexanderop.eisen.feature.workout.*

data class SessionPreset(val name: String, val timer: SessionTabata)

/** Copy a preset into the plan. Renaming or deleting the preset cannot change a running timer. */
fun sessionPresets(model: Model): List<SessionPreset> = model.state.timerPresets.mapNotNull { preset ->
    if (preset.config.mode != TimerMode.TABATA) return@mapNotNull null
    val c = preset.config
    val timer = SessionTabata(c.work, c.rest, c.rounds)
    if (timer.valid()) SessionPreset(preset.name, timer) else null
}

fun sessionVoice(model: Model): Boolean =
    model.state.liveTraining?.voice ?: model.activityDraft?.voice ?: with(model.settings.timerCalls) {
        phases || final || halfway || minutes > 0
    }

internal fun sessionCalls(model: Model): TimerCalls {
    val calls = model.settings.timerCalls
    return when {
        !sessionVoice(model) -> calls.copy(minutes = 0, halfway = false, final = false, phases = false)
        !calls.phases && !calls.final && !calls.halfway && calls.minutes == 0 -> calls.copy(phases = true)
        else -> calls
    }
}

internal fun SessionTabata.config() = TimerConfig(TimerMode.TABATA, work, rest, intervals)

private data class Call(val at: Long, val combo: BoxingCombo)

/** One time line drives both the words on screen and the sounds, including after a pause or restart. */
internal class SessionIntervals(private val model: Model, private val live: LiveTraining, private val plan: SessionTabata) {
    private val config = plan.config()
    private val period = plan.roundSeconds * 1000L
    private val calls = sessionCalls(model)
    private val boxing = model.state.knownCombos.forSession(lastTimerConfig(model, TimerMode.BOXING)).boxing
    private val style = boxing?.style ?: BoxingStyle.NAMES
    private val combinations: List<Call> = if (plan.coach && boxing != null) buildList {
        val spoken = timerCues(config, calls).filterNot { it.sound.startsWith("beep") }
        var pick = live.seed.toLong()
        repeat(plan.rounds) { round ->
            val lesson = boxing.rounds.getOrNull(round) ?: boxing.rounds.lastOrNull() ?: return@repeat
            val choices = roundCombos(lesson, boxing.own)
            if (choices.isEmpty()) return@repeat
            for (index in 0 until plan.intervals) {
                val start = (TIMER_LEAD_IN_SECONDS + index * (plan.work + plan.rest)) * 1000L
                val end = start + plan.work * 1000L
                var at = start + 4000L
                while (at < end - 3000L) {
                    val combo = choices[(pick++).mod(choices.size)]
                    val length = comboLength(combo, style)
                    if (at + length <= end - 3000L && spoken.none { it.at > at - 2500 && it.at < at + length + 500 }) {
                        add(Call(round * period + at, combo))
                    }
                    at += maxOf(6000L, length + 500)
                }
            }
        }
    } else emptyList()

    fun phase(elapsed: Long): LivePhase {
        val within = elapsed % period
        val view = timerView(config, within)
        val start = elapsed - view.phaseElapsed
        val call = if (view.phase == TimerPhase.WORK) combinations.lastOrNull { it.at in start..elapsed } else null
        return LivePhase(
            phaseName(view.phase), call?.let { shownCombo(it.combo, style) },
            view.phaseLeft?.let { ((it + 999) / 1000).toInt() }, view.progress.toFloat(),
            "Round ${elapsed / period + 1} of ${plan.rounds} · Interval ${view.round} of ${plan.intervals}", view.round,
        )
    }

    fun metrics(elapsed: Long): SportMetrics {
        val rounds = (elapsed / period).toInt()
        val intervals = rounds * plan.intervals + timerView(config, elapsed % period).roundsDone
        val spoken = combinations.takeWhile { it.at <= elapsed }
        return SportMetrics(
            rounds = rounds.takeIf { plan.rounds > 1 && it > 0 },
            intervals = intervals.takeIf { it > 0 },
            combinations = spoken.size.takeIf { it > 0 },
            punches = spoken.sumOf { comboPunches(it.combo) }.takeIf { it > 0 },
        )
    }

    fun schedule(timer: TimerRun): Cmd.ScheduleTimer {
        val sounds = mutableListOf<TimerSound>()
        val buzz = mutableListOf<TimerVibration>()
        val end = live.anchor + live.limit
        for (i in 0 until plan.rounds) {
            val start = live.anchor + period * i
            if (start >= end || start + period + VOICE_AFTER_BEEP < model.now) continue
            val part = schedule(model, timer.copy(startedAt = start), model.now)
            for (cue in part.sounds) {
                if (cue.at > end + VOICE_AFTER_BEEP) continue
                if (cue.sound == "complete" && i < plan.rounds - 1) continue
                if (cue.sound == "get-ready" && i > 0) {
                    sounds += cue.copy(at = cue.at + VOICE_AFTER_BEEP)
                    continue
                }
                // The Tabata intervals are inside each named round. Only the first one announces the round.
                val sound = if (plan.rounds == 1) cue.sound else when {
                    cue.sound == "round-1" -> if (i == plan.rounds - 1) "last-round" else "round-${i + 1}"
                    cue.sound.startsWith("round-") || cue.sound == "last-round" -> "go"
                    else -> cue.sound
                }
                sounds += cue.copy(sound = sound)
            }
            buzz += part.vibrations.filter { it.at <= end }
        }
        if (sessionVoice(model)) for (call in combinations) {
            val at = live.anchor + call.at
            if (at < model.now || at + comboLength(call.combo, style) > end) continue
            for ((offset, id) in comboSounds(call.combo, style)) sounds += TimerSound(at + offset, id)
        }
        return Cmd.ScheduleTimer(sounds.sortedBy { it.at }, buzz, end + TIMER_TAIL_MILLIS)
    }
}
