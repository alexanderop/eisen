package io.github.alexanderop.eisen.feature.workout

import io.github.alexanderop.eisen.core.holdText
import kotlinx.serialization.Serializable

/** Each round contains a complete Tabata timer, including its lead-in and no final rest. */
@Serializable
data class SessionTabata(
    val work: Int = 20,
    val rest: Int = 10,
    val intervals: Int = 8,
    val rounds: Int = 1,
    val coach: Boolean = false,
) {
    val roundSeconds: Int get() = 10 + intervals * work + (intervals - 1) * rest
    val seconds: Int get() = rounds * roundSeconds
    fun valid(): Boolean = work in 5..3600 && rest in 5..600 && intervals in 1..60 &&
        rounds in 1..6 && seconds <= MAX_ACTIVITY_MINUTES * 60

    fun summary(): String = if (rounds > 1) "Tabata · $rounds × ${holdText(roundSeconds)}"
        else "Tabata · $intervals × ${holdText(work)} / ${holdText(rest)}"
}

val boxingTabata = SessionTabata(intervals = 20, rounds = 3, coach = true)

fun ActivityBlock.withTabata(timer: SessionTabata): ActivityBlock = copy(
    mode = TrainingMode.INTERVALS, tabata = timer, minutes = (timer.seconds + 59) / 60, seconds = timer.seconds,
)

fun ActivityBlock.countdown(length: Int): ActivityBlock = copy(
    minutes = length, seconds = null, mode = TrainingMode.COUNTDOWN, tabata = null,
)
