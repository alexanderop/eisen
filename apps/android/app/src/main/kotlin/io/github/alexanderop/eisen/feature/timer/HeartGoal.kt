package io.github.alexanderop.eisen.feature.timer

import io.github.alexanderop.eisen.core.HeartTrace
import io.github.alexanderop.eisen.core.bpm
import io.github.alexanderop.eisen.core.resting
import io.github.alexanderop.eisen.core.second
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * What the pulse should do: reach [work] and hold it. [top]: the pulse not to go over, null for no limit. [rest]: the pulse not to fall under in a break,
 * null when only the work counts.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class HeartGoal(val work: Int, @EncodeDefault(EncodeDefault.Mode.NEVER) val top: Int? = null, @EncodeDefault(EncodeDefault.Mode.NEVER) val rest: Int? = null)

const val DEFAULT_HEART_GOAL = 160
const val DEFAULT_HEART_TOP = 180
const val MIN_WORK_HEART = 80
const val MAX_WORK_HEART = 220
const val MAX_HEART_TOP = 230
const val MIN_REST_HEART = 60

/** The least a range is wide: a pulse moves a few beats by itself. */
const val HEART_RANGE_GAP = 5

/** The rest goal stays this far under the work goal, so the two never ask for the same pulse. */
const val HEART_GOAL_GAP = 10

/** A shorter work block ends before the pulse has caught up with it. */
private const val HEART_ROUND_SECONDS = 120

/** A shorter break ends before the pulse has fallen. */
private const val HEART_REST_SECONDS = 60

/** Room a spoken line needs on both sides, so it neither cuts off the coach nor is cut off by it. */
private const val HEART_VOICE_GAP = 2_500L

internal fun heartGoal(goal: HeartGoal?): HeartGoal? = goal?.let {
    val work = it.work.coerceIn(MIN_WORK_HEART, MAX_WORK_HEART)
    HeartGoal(work, it.top?.coerceIn(work + HEART_RANGE_GAP, MAX_HEART_TOP), it.rest?.coerceIn(MIN_REST_HEART, work - HEART_GOAL_GAP))
}

/** The rows of a goal's wheel: every fifth beat, and [value] itself where it lies between two. */
fun heartStops(from: Int, to: Int, value: Int?): List<Int> {
    val last = to.coerceAtMost(MAX_HEART_TOP)
    return ((from..last step 5) + listOfNotNull(value?.takeIf { it in from..last })).distinct().sorted()
}

/** True when each round is long enough to reach the goal in it. Otherwise the goal counts over the whole timer. */
fun heartByRound(config: TimerConfig): Boolean =
    config.mode == TimerMode.NORWEGIAN || config.rounds > 1 && config.work >= HEART_ROUND_SECONDS && !countsRoundsByTap(config.mode)

/** True when the breaks are long enough for a rest goal to mean something. */
fun hasHeartRest(config: TimerConfig): Boolean =
    config.mode == TimerMode.TABATA && config.rounds > 1 && config.rest >= HEART_REST_SECONDS

/** The rest goal in force. One set for longer breaks is kept, and waits, while they are short. */
fun restHeartGoal(config: TimerConfig): Int? = config.heart?.rest?.takeIf { hasHeartRest(config) }

/** "160–180", or "160+" without a limit. */
fun heartGoalText(goal: HeartGoal): String = goal.top?.let { "${goal.work}–$it" } ?: "${goal.work}+"

private fun HeartGoal.holds(bpm: Int): Boolean = bpm >= work && (top == null || bpm <= top)

enum class PulseState { NO_GOAL, READY, CLIMBING, AT_GOAL, OVER, RECOVERING, ABOVE_REST, UNDER_REST }

/** The pulse against its goal. [gap]: beats between the two. [held]: seconds at the goal, this round or in total. */
data class PulseView(val state: PulseState, val gap: Int = 0, val held: Int = 0)

fun pulseView(config: TimerConfig, view: TimerView, trace: HeartTrace?, bpm: Int): PulseView {
    val goal = config.heart ?: return PulseView(PulseState.NO_GOAL)
    if (view.phase == TimerPhase.READY) return PulseView(PulseState.READY)
    val rest = restHeartGoal(config)
    if (view.phase == TimerPhase.REST && rest != null) {
        return PulseView(if (bpm < rest) PulseState.UNDER_REST else PulseState.ABOVE_REST, abs(bpm - rest))
    }
    if (view.phase == TimerPhase.REST && heartByRound(config)) {
        val before = trace?.points?.lastOrNull { !it.resting }?.bpm ?: bpm
        return PulseView(PulseState.RECOVERING, maxOf(0, before - bpm))
    }
    val from = if (heartByRound(config)) ((view.elapsed - view.phaseElapsed) / 1000).toInt() else 0
    val held = trace?.points.orEmpty().count { it.second >= from && goal.holds(it.bpm) }
    if (goal.top != null && bpm > goal.top) return PulseView(PulseState.OVER, bpm - goal.top, held)
    return PulseView(if (bpm >= goal.work) PulseState.AT_GOAL else PulseState.CLIMBING, abs(goal.work - bpm), held)
}

/**
 * Seconds at the work goal in each round, or over the whole timer as one entry. Only seconds with a reading count.
 * A run of [seconds] that ended early has the rounds it began.
 */
fun secondsAtGoal(config: TimerConfig, seconds: Int, trace: HeartTrace): List<Int> {
    val goal = config.heart ?: return emptyList()
    if (!heartByRound(config)) return listOf(trace.points.count { goal.holds(it.bpm) })
    val round = config.work + config.rest
    val held = trace.points.filter { !it.resting && goal.holds(it.bpm) }.groupingBy { (it.second - config.warmup) / round }.eachCount()
    return List(((seconds - config.warmup) / round + 1).coerceIn(1, config.rounds)) { held[it] ?: 0 }
}

/** Seconds of the breaks at the rest goal or above it, of those with a reading. */
fun secondsAboveRest(config: TimerConfig, trace: HeartTrace): Pair<Int, Int>? {
    val goal = restHeartGoal(config) ?: return null
    val rests = trace.points.filter { it.resting }
    return rests.count { it.bpm >= goal } to rests.size
}

/** A line about the pulse, said once per work block and once per break. [block] is 0 where the goal counts over the whole timer. */
data class HeartCall(val sound: String, val block: Int, val resting: Boolean)

const val HEART_GOAL_SOUND = "heart-goal"
const val HEART_HIGH_SOUND = "heart-high"
const val HEART_LOW_SOUND = "heart-low"
val HEART_SOUNDS = listOf(HEART_GOAL_SOUND, HEART_HIGH_SOUND, HEART_LOW_SOUND)

/**
 * What the voice says about a pulse of [bpm] at [active] milliseconds after Start. Null when there is nothing to say,
 * when it is in [said] already, or when the coach talks around this moment: the next reading asks again.
 */
fun heartCall(run: TimerRun, active: Long, bpm: Int, said: Set<HeartCall> = emptySet()): HeartCall? {
    if (!run.calls.phases || run.config.heart == null) return null
    val view = timerView(run.config, active)
    val block = if (heartByRound(run.config)) view.round else 0
    val call = if (run.config.mode == TimerMode.NORWEGIAN) fourCall(run, view, bpm, said) else when (pulseView(run.config, view, null, bpm).state) {
        PulseState.AT_GOAL -> HeartCall(HEART_GOAL_SOUND, block, resting = false)
        PulseState.OVER -> HeartCall(HEART_HIGH_SOUND, block, resting = false)
        PulseState.UNDER_REST -> HeartCall(HEART_LOW_SOUND, view.round, resting = true)
        else -> null
    }
    if (call == null || call in said) return null
    val busy = timerCues(run.config, run.calls, run.seed ?: 1).any { abs(it.at - active) < HEART_VOICE_GAP }
    return call.takeUnless { busy }
}
