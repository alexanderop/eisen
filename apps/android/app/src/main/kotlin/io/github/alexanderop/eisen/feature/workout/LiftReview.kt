package io.github.alexanderop.eisen.feature.workout

import io.github.alexanderop.eisen.core.*
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

enum class Trend(val title: String) {
    UP("Up every session"), REVIEW("Worth a look"), REPS("Building reps"), OTHER("Other active lifts"), EARLY("Too early to tell")
}

data class LiftReview(
    val id: String, val trend: Trend, val values: List<Double>, val gain: Double,
    val misses: Int, val resets: Int, val repGain: Int, val attempts: Int, val reviewLoad: Double,
) {
    val percent get() = formatNumber((gain * 1000).roundToInt() / 10.0)
}

/** Compare like prescriptions. A light day breaks a perfect run but never counts as a miss. */
fun liftReviews(routines: List<Routine>, history: List<Workout>, unit: WeightUnit, now: Long, weeks: Int): List<LiftReview> {
    val active = routines.flatMap { it.slots }.map { it.exerciseId }.toSet()
    val day = 86_400_000L
    val logs = history.filter { it.startedAt in (now - weeks * 7 * day)..now }.sortedBy { it.startedAt }
        .flatMap { workout -> workout.exercises.filter { it.id in active && !it.timed && it.equipment != Equipment.BODYWEIGHT &&
            it.sets.any { n -> n != null } }.map { workout to it } }
    return logs.groupBy { it.second.id }.mapNotNull { (id, entries) ->
        if (entries.last().first.startedAt < now - 28 * day) return@mapNotNull null
        val latest = entries.lastOrNull { !it.second.light }?.second ?: entries.last().second
        val same = entries.takeLastWhile { (_, log) -> log.light || log.sets.size == latest.sets.size &&
            log.targetReps == latest.targetReps && log.repFloor == latest.repFloor && log.equipment == latest.equipment }
        val comparisons = same.filter { (_, log) -> !log.light && null !in log.sets &&
            log.targetReps != null && log.setWeights.all { it == null || it == log.weight } }
        fun load(pair: Pair<Workout, ExerciseLog>): Double {
            val (workout, log) = pair
            return if (workout.unit == unit) log.weight else roundTo(convert(log.weight, workout.unit, unit), stepFor(log.equipment, unit))
        }
        val values = comparisons.map(::load)
        val start = values.firstOrNull() ?: 0.0
        val end = values.lastOrNull() ?: 0.0
        val gain = if (start > 0) (end - start) / start else 0.0
        val resets = entries.count { it.second.resetAccepted }
        val atLoad = comparisons.filter { load(it) == end }.map { it.second }
        val reps = atLoad.map { totalReps(it) }
        val repGain = (reps.lastOrNull() ?: 0) - (reps.firstOrNull() ?: 0)
        // A better result starts a fresh comparison. A success ends the streak.
        val failed = atLoad.takeLastWhile { outcome(it) == Outcome.FAIL }
        val best = failed.maxOfOrNull { totalReps(it) }
        val misses = if (best == null) 0 else failed.size - failed.indexOfFirst { totalReps(it) == best }
        val trend = when {
            values.size < 4 -> Trend.EARLY
            comparisons.size == entries.size && resets == 0 && start > 0 &&
                comparisons.all { outcome(it.second) == Outcome.SUCCESS } && values.zipWithNext().all { (a,b) -> b > a } -> Trend.UP
            misses >= 3 && comparisons.last().second === latest -> Trend.REVIEW
            repGain > 0 && values.all { it == end } -> Trend.REPS
            else -> Trend.OTHER
        }
        LiftReview(id, trend, if (trend == Trend.REPS) reps.map { it.toDouble() } else same.map(::load),
            gain, misses, resets, repGain, comparisons.size, end)
    }.sortedWith(compareBy<LiftReview> { it.trend }.thenByDescending { if (it.trend == Trend.UP) it.gain else 0.0 }
        .thenByDescending { it.resets }.thenByDescending { it.misses })
}

private val families = listOf(
    listOf("bench", "dumbbellBench", "egymChestPress", "inclineBench", "inclineDumbbellPress", "closeGripBench"),
    listOf("ohp", "dumbbellShoulderPress", "egymShoulderPress"),
    listOf("squat", "hackSquat", "legPress", "frontSquat", "egymSquat", "gobletSquat"),
    listOf("row", "dumbbellRow", "cableRow", "egymSeatedRow", "tBarRow"),
    listOf("latPulldown", "egymLatPulldown"), listOf("lunge", "splitSquat"),
    listOf("barbellCurl", "dumbbellCurl", "hammerCurl"),
    listOf("skullCrusher", "tricepsPushdown", "overheadTricepsExtension"),
)

fun alternatives(routine: Routine, id: String): List<Exercise> =
    families.find { id in it }.orEmpty().filter { alt -> routine.slots.none { it.exerciseId == alt } }
        .mapNotNull(::catalogExercise)

@Serializable
enum class Adjustment { FIRST, RANGE, REPLACE }

/** A one-use instruction, never a second editable copy of the user's workout. */
@Serializable
data class LiftEdit(
    val source: String, val kind: Adjustment, val expected: List<Slot>,
    val replacement: String? = null, val weight: Double? = null, val unit: WeightUnit? = null,
)
