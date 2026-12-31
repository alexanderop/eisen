package io.github.alexanderop.eisen.feature.timer

import io.github.alexanderop.eisen.core.HeartTrace
import io.github.alexanderop.eisen.core.bpm
import io.github.alexanderop.eisen.core.second
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * The Norwegian 4×4: a warm-up, four rounds of four minutes at 85 to 95% of the maximum pulse with three easy minutes at
 * about 70% between them, and a cool-down. To hold the pulse the effort has to fall from round to round, so the run steers
 * the effort and not only shows the pulse. The numbers and their studies are in docs/brainstorm/norwegian-4x4-ux.md.
 */

const val FOUR_ROUNDS = 4
const val FOUR_COOLDOWN_SECONDS = 300
const val MAX_WARMUP_SECONDS = 1200
val FOUR_WARMUPS: List<Int> = listOf(600, 300, 0)

/** In the zone per round. A pulse climbs for the first minute or so: people in a lab held about 3:15 of the 4:00. */
const val FOUR_TARGET_SECONDS = 180

/** Reaching the zone may take this long before the timer asks for more. */
private const val CLIMB_SECONDS = 90

/** The pulse needs this long to fall in an easy part. */
private const val FALL_SECONDS = 75

/** Over how long a pulse is read as rising or falling. */
private const val TREND_SECONDS = 15

/** A pulse this close under the limit and still rising goes over it. */
private const val NEAR_TOP = 4

/** An easy part may be this far from its pulse, each way. */
private const val EASY_ROOM = 14

/** The same line is not said again before this many seconds, and no two lines come closer than [FOUR_LINE_GAP]. */
private const val FOUR_REPEAT_SECONDS = 45
private const val FOUR_LINE_GAP = 20

/** The ranges of a lifter with this [maximum]: work, its limit, and in [HeartGoal.rest] the pulse of the easy parts. */
fun fourByFourGoal(maximum: Int?): HeartGoal? = maximum?.let {
    heartGoal(HeartGoal((it * 0.85).roundToInt(), (it * 0.95).roundToInt(), (it * 0.7).roundToInt()))
}

/** Could the lifter have done one more round? It should be [JUST]: then the effort was right. */
@Serializable
enum class Spare {
    @SerialName("none") NONE,
    @SerialName("just") JUST,
    @SerialName("easy") EASY,
}

/** What the pulse asks of the effort. [acts]: something has to change. */
enum class Steer(val acts: Boolean = false) {
    WARM_UP, BUILD, HOLD, MORE(true), LESS(true), FALL, EASY, SLOWER(true), KEEP_MOVING(true), COOL_DOWN
}

/** The effort to go for at [view] with a pulse of [bpm], which is also the last point of [trace]. Null outside the blocks or without ranges. */
fun steer(config: TimerConfig, view: TimerView, trace: HeartTrace?, bpm: Int): Steer? {
    val goal = config.heart ?: return null
    val top = goal.top ?: return null
    val easy = goal.rest ?: return null
    val into = (view.phaseElapsed / 1000).toInt()
    val now = (view.elapsed / 1000).toInt()
    val before = trace?.points?.lastOrNull { it.second <= now - TREND_SECONDS }
        ?.takeIf { it.second >= now - into && it.second >= now - 2 * TREND_SECONDS }?.bpm ?: bpm
    val trend = bpm - before
    return when (view.phase) {
        TimerPhase.WARMUP -> if (bpm > easy + 2) Steer.SLOWER else Steer.WARM_UP
        TimerPhase.COOLDOWN -> Steer.COOL_DOWN
        TimerPhase.REST -> when {
            into < FALL_SECONDS -> Steer.FALL
            bpm > easy + EASY_ROOM -> Steer.SLOWER
            bpm < easy - EASY_ROOM -> Steer.KEEP_MOVING
            else -> Steer.EASY
        }
        TimerPhase.WORK -> when {
            bpm > top || (bpm >= top - NEAR_TOP && trend >= 2) -> Steer.LESS
            bpm < goal.work -> if (into < CLIMB_SECONDS) Steer.BUILD else Steer.MORE
            trend <= -2 && bpm < goal.work + 6 -> Steer.MORE
            else -> Steer.HOLD
        }
        else -> null
    }
}

const val FOUR_HOLD_SOUND = "four-hold"
const val FOUR_EASE_SOUND = "four-ease"
const val FOUR_PUSH_SOUND = "four-push"

/** Every recording only this timer uses. */
val FOUR_SOUNDS: List<String> = listOf(
    "four-warm-up", "four-round-1", "four-round-2", "four-round-3", "four-last-round", "four-easy", "four-cool-down",
    FOUR_HOLD_SOUND, FOUR_EASE_SOUND, FOUR_PUSH_SOUND,
)

/** What is said as a block of a 4×4 starts. */
internal fun fourSound(phase: TimerPhase, round: Int, rounds: Int): String = when (phase) {
    TimerPhase.WARMUP -> "four-warm-up"
    TimerPhase.COOLDOWN -> "four-cool-down"
    TimerPhase.REST -> "four-easy"
    else -> if (round == rounds && rounds > 1) "four-last-round" else "four-round-$round"
}

/** What the voice says about the effort now, or null. [said]: the lines before, each with its second as [HeartCall.block]. */
internal fun fourCall(run: TimerRun, view: TimerView, bpm: Int, said: Set<HeartCall>): HeartCall? {
    val sound = when (steer(run.config, view, run.heart, bpm)) {
        Steer.HOLD -> FOUR_HOLD_SOUND
        Steer.LESS, Steer.SLOWER -> FOUR_EASE_SOUND
        Steer.MORE -> FOUR_PUSH_SOUND
        Steer.KEEP_MOVING -> HEART_LOW_SOUND
        else -> return null
    }
    val now = (view.elapsed / 1000).toInt()
    val started = now - (view.phaseElapsed / 1000).toInt()
    val again = if (sound == FOUR_HOLD_SOUND) said.any { it.sound == sound && it.block >= started }
    else said.any { it.sound == sound && abs(now - it.block) < FOUR_REPEAT_SECONDS }
    if (again || said.any { abs(now - it.block) < FOUR_LINE_GAP }) return null
    return HeartCall(sound, now, resting = view.phase == TimerPhase.REST)
}

/** A block of the session in seconds after the lead-in. */
data class FourBlock(val phase: TimerPhase, val start: Int, val end: Int)

fun fourBlocks(config: TimerConfig): List<FourBlock> {
    var at = 0
    return timerSpans(config).map { span ->
        val start = at
        at += (span.millis / 1000).toInt()
        FourBlock(span.phase, start, at)
    }
}

/** The lowest and the highest pulse of the lane. */
data class Lane(val low: Float, val high: Float)

/** Where the pulse should be [second] seconds in. It climbs and falls as a pulse does, so being on the way is being on track. */
fun fourLane(blocks: List<FourBlock>, goal: HeartGoal, second: Int): Lane {
    val easy = (goal.rest ?: goal.work).toFloat()
    val work = Lane(goal.work.toFloat(), (goal.top ?: goal.work).toFloat())
    val idle = Lane(easy - 40, easy - 10)
    val warm = Lane(easy * 6 / 7, easy)
    val rest = Lane(easy - 12, easy + 10)
    val index = blocks.indexOfFirst { second < it.end }.let { if (it == -1) blocks.lastIndex else it }
    val block = blocks.getOrNull(index) ?: return idle
    val into = (second - block.start).toFloat()
    fun mix(from: Lane, to: Lane, low: Int, high: Int) = Lane(
        from.low + (to.low - from.low) * (into / low).coerceIn(0f, 1f),
        from.high + (to.high - from.high) * (into / high).coerceIn(0f, 1f),
    )
    val before = when (blocks.getOrNull(index - 1)?.phase) {
        null -> idle
        TimerPhase.WARMUP -> warm
        TimerPhase.REST -> rest
        else -> work
    }
    return when (block.phase) {
        TimerPhase.WARMUP -> mix(before, warm, 180, 180)
        TimerPhase.WORK -> mix(before, work, CLIMB_SECONDS, 60)
        TimerPhase.REST -> mix(before, rest, 90, 100)
        else -> mix(before, idle, 200, 150)
    }
}

/** How a 4×4 went. [held]: seconds in the zone per round begun. [reached]: into round 1 when the pulse got there, null when it did not. */
data class FourReview(val held: List<Int>, val target: Int, val reached: Int?) {
    val total get() = held.sum()
}

/** Null without a pulse or without ranges to hold it against. */
fun fourReview(session: TimerSession): FourReview? {
    if (session.config.mode != TimerMode.NORWEGIAN) return null
    val goal = session.config.heart ?: return null
    val trace = session.heart ?: return null
    val held = secondsAtGoal(session.config, session.seconds, trace)
    val first = fourBlocks(session.config).firstOrNull { it.phase == TimerPhase.WORK } ?: return null
    val reached = trace.points.firstOrNull { it.second in first.start until first.end && it.bpm >= goal.work }?.let { it.second - first.start }
    return FourReview(held, session.config.rounds * FOUR_TARGET_SECONDS, reached)
}

/** The answer after the last whole 4×4, newest first in [sessions]: how to start this one. */
fun lastSpare(sessions: List<TimerSession>): Spare? = sessions.firstOrNull { it.config.mode == TimerMode.NORWEGIAN }?.spare
