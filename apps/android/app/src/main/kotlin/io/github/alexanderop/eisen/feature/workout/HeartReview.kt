package io.github.alexanderop.eisen.feature.workout

import io.github.alexanderop.eisen.core.HeartTrace
import io.github.alexanderop.eisen.core.bpm
import io.github.alexanderop.eisen.core.second

/*
 * Which exercise and which set moved the pulse, and how long it took to calm down again. Worked out from the trace and
 * from the second each set was logged ([ExerciseLog.loggedAt]), and never saved: a corrected log answers at once.
 */

/** The latest second a set can be logged at, the same as the last one a [HeartTrace] takes. */
const val MAX_LOGGED_SECOND = 2_000_000

/** A pulse under this counts as recovered, until the lifter picks another. */
const val DEFAULT_RECOVERED_UNDER = 120
val RECOVERED_UNDER = 80..180

/** A set is logged when it ends, and its beginning is not known: the pulse of a set is looked for in this many seconds before. */
const val SET_SECONDS = 45

/** The pulse still climbs after the last rep. What comes later belongs to the rest. */
private const val PEAK_DELAY = 20

/** Two sets logged this close together were ticked off in one go: only the last one has a time worth reading. */
private const val TICKED_TOGETHER = 10

/** A monitor may skip a beat or two. A longer silence is a lost signal, and nothing is read across it. */
const val SIGNAL_GAP = 5

/** [low] null: the pulse was under the limit after [seconds]. Else it never was: [low] is the calmest it got, after [seconds]. */
data class Recovery(val seconds: Int, val low: Int? = null)

/** What the pulse did for set [set] of [exercise], logged at second [at]. Null is what was not recorded. */
data class SetPulse(val exercise: String, val set: Int, val at: Int, val peak: Int?, val peakAt: Int, val recovery: Recovery?)

/** A stretch of the workout spent on one exercise. Supersets give an exercise more than one. */
data class ExerciseSpan(val exercise: String, val from: Int, val to: Int)

data class HeartReview(val trace: HeartTrace, val sets: List<SetPulse>, val spans: List<ExerciseSpan>, val end: Int, val under: Int) {
    val hardest: SetPulse? = sets.filter { it.peak != null }.maxByOrNull { it.peak ?: 0 }
    val slowest: SetPulse? = sets.filter { it.recovery != null }.maxByOrNull { it.recovery?.seconds ?: 0 }

    fun of(exercise: String): List<SetPulse> = sets.filter { it.exercise == exercise }
    fun peakOf(exercise: String): SetPulse? = of(exercise).filter { it.peak != null }.maxByOrNull { it.peak ?: 0 }
    fun slowestOf(exercise: String): SetPulse? = of(exercise).filter { it.recovery != null }.maxByOrNull { it.recovery?.seconds ?: 0 }

    /** The seconds the chart shows: the whole workout, or from the first to the last stretch of [exercise]. */
    fun range(exercise: String?): IntRange {
        val own = spans.filter { it.exercise == exercise }
        return if (own.isEmpty()) 0..end else own.first().from..own.last().to
    }

    /** The exercise at [second]. */
    fun exerciseAt(second: Int): String? = (spans.firstOrNull { second < it.to } ?: spans.lastOrNull())?.exercise
}

/** The log with set [set] logged at [second] of the workout, or with that time forgotten. */
internal fun ExerciseLog.withLoggedAt(set: Int, second: Int?): ExerciseLog {
    val times = List(maxOf(loggedAt.size, set + 1)) { at -> if (at == set) second else loggedAt.getOrNull(at) }
    return copy(loggedAt = if (times.all { it == null }) emptyList() else times)
}

/** The second set [set] was logged at, null when it is open or its time is not known. */
fun ExerciseLog.loggedSecond(set: Int): Int? =
    loggedAt.getOrNull(set)?.takeIf { sets.getOrNull(set) != null && it in 0..MAX_LOGGED_SECOND }

/** [now] with the time of every set that was logged since [before]. Sets already logged keep theirs. */
fun stampSets(before: Workout, now: Workout, at: Long): Workout {
    if (before.id != now.id || before.exercises === now.exercises) return now
    val second = ((at - now.startedAt) / 1000).coerceIn(0L, MAX_LOGGED_SECOND.toLong()).toInt()
    val exercises = now.exercises.map { log ->
        val old = before.exercises.firstOrNull { it.id == log.id }
        log.sets.indices.filter { log.sets[it] != null && old?.sets?.getOrNull(it) == null }
            .fold(log) { stamped, set -> stamped.withLoggedAt(set, second) }
    }
    return if (exercises == now.exercises) now else now.copy(exercises = exercises)
}

/** Null when there is no pulse, or no set of it has a time (a workout from before the times were kept). */
fun heartReview(workout: Workout, recoveredUnder: Int): HeartReview? {
    val trace = workout.heart?.takeIf { it.points.isNotEmpty() } ?: return null
    val logged = workout.exercises.flatMap { log -> log.sets.indices.mapNotNull { set -> log.loggedSecond(set)?.let { Triple(log.id, set, it) } } }
        .sortedBy { it.third }
    if (logged.isEmpty()) return null
    val finished = workout.finishedAt?.let { ((it - workout.startedAt) / 1000).coerceIn(0L, MAX_LOGGED_SECOND.toLong()).toInt() } ?: 0
    val end = maxOf(trace.points.last().second, logged.last().third, finished, 1)
    // A set ticked off together with the next one is left without a pulse. The last of them speaks for the bout.
    val alone = logged.filterIndexed { index, set -> index == logged.lastIndex || logged[index + 1].third - set.third >= TICKED_TOGETHER }
    val sets = logged.map { set ->
        val index = alone.indexOf(set)
        if (index == -1) SetPulse(set.first, set.second, set.third, null, set.third, null)
        else setPulse(trace, set, alone.getOrNull(index - 1)?.third, alone.getOrNull(index + 1)?.third ?: end, recoveredUnder)
    }
    return HeartReview(trace, sets, exerciseSpans(logged, end), end, recoveredUnder)
}

private fun setPulse(trace: HeartTrace, set: Triple<String, Int, Int>, before: Int?, until: Int, recoveredUnder: Int): SetPulse {
    val (exercise, number, at) = set
    val from = maxOf(0, at - SET_SECONDS, minOf(at, (before ?: -PEAK_DELAY) + PEAK_DELAY))
    val window = trace.unbroken(from, minOf(at + PEAK_DELAY, until))
    // The last of equal readings: a pulse that holds its peak has not begun to recover.
    val peak = window?.asReversed()?.maxByOrNull { it.bpm } ?: return SetPulse(exercise, number, at, null, at, null)
    return SetPulse(exercise, number, at, peak.bpm, peak.second, recovery(trace, at, peak, until, recoveredUnder))
}

/** The readings from [from] to [to], null when the signal was lost anywhere between. */
private fun HeartTrace.unbroken(from: Int, to: Int): List<Int>? {
    val found = between(from, to)
    val seconds = listOf(from) + found.map { it.second } + to
    return found.takeIf { it.isNotEmpty() && seconds.zipWithNext().all { (a, b) -> b - a <= SIGNAL_GAP } }
}

private fun HeartTrace.between(from: Int, to: Int): List<Int> {
    fun first(second: Int) = points.binarySearchBy(second) { it.second }.let { if (it < 0) -it - 1 else it }
    return points.subList(first(from), first(to + 1).coerceAtLeast(first(from)))
}

/** From the logged set to a pulse under [limit]. The next set, or the end of the workout, ends the wait. */
private fun recovery(trace: HeartTrace, at: Int, peak: Int, until: Int, limit: Int): Recovery? {
    if (peak.bpm < limit) return Recovery(0)
    var last = peak.second
    var low: Int? = null
    for (point in trace.between(peak.second + 1, until)) {
        if (point.second - last > SIGNAL_GAP) return null
        last = point.second
        if (last < at) continue
        if (point.bpm < limit) return Recovery(point.second - at)
        if (low == null || point.bpm < low.bpm) low = point
    }
    if (until - last > SIGNAL_GAP) return null
    return low?.let { Recovery(it.second - at, it.bpm) }
}

/** Where one exercise ends and the next begins is not recorded: a minute before its first set, or half way when the sets are closer. */
private fun exerciseSpans(logged: List<Triple<String, Int, Int>>, end: Int): List<ExerciseSpan> = buildList {
    var from = 0
    logged.forEachIndexed { index, set ->
        val next = logged.getOrNull(index + 1)
        if (next?.first == set.first) return@forEachIndexed
        val to = if (next == null) end else maxOf(next.third - 60, (set.third + next.third) / 2)
        add(ExerciseSpan(set.first, from, to))
        from = to
    }
}
