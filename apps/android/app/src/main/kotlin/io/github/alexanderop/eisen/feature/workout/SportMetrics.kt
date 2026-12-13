package io.github.alexanderop.eisen.feature.workout

import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.convert
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.formatWeight
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
data class StrengthSet(val exercise: String, val reps: Int, val grams: Int = 0) {
    fun valid(): Boolean = validActivityName(exercise) && reps in 1..9999 && grams in 0..2_000_000

    fun summary(unit: WeightUnit): String {
        val load = if (grams == 0) "bodyweight" else formatWeight(convert(grams / 1000.0, WeightUnit.KG, unit), unit)
        return "$exercise · $reps × $load"
    }
}

@Serializable
data class SportMetrics(
    val distanceMeters: Int? = null,
    val elevationMeters: Int? = null,
    val rounds: Int? = null,
    val punches: Int? = null,
    val combinations: Int? = null,
    val jumps: Int? = null,
    val laps: Int? = null,
    val intervals: Int? = null,
    val heartRate: Int? = null,
    val effort: Int? = null,
    val notes: String = "",
    val sets: List<StrengthSet> = emptyList(),
) {
    fun valid(): Boolean = notes.length <= MAX_SPORT_NOTES && sets.size <= MAX_SPORT_SETS &&
        sets.all { it.valid() } && SportField.entries.all { field -> field.read(this)?.let { it in field.range } ?: true }
}

const val MAX_SPORT_SETS = 500
const val MAX_SPORT_NOTES = 500

@Serializable
enum class SportField(val label: String, val range: IntRange, val read: (SportMetrics) -> Int?) {
    DISTANCE("Distance (m)", 1..2_000_000, SportMetrics::distanceMeters),
    ELEVATION("Elevation gain (m)", 0..100_000, SportMetrics::elevationMeters),
    ROUNDS("Rounds", 1..10000, SportMetrics::rounds),
    PUNCHES("Punches", 1..1_000_000, SportMetrics::punches),
    COMBINATIONS("Combinations", 1..1_000_000, SportMetrics::combinations),
    JUMPS("Jumps", 1..1_000_000, SportMetrics::jumps),
    LAPS("Laps", 1..100_000, SportMetrics::laps),
    INTERVALS("Intervals", 1..100_000, SportMetrics::intervals),
    HEART_RATE("Average heart rate (bpm)", 1..300, SportMetrics::heartRate),
    EFFORT("Effort (1–10)", 1..10, SportMetrics::effort),
}

fun ActivityBlock.sportFields(): Set<SportField> {
    val defaults = when (sport.lowercase()) {
        "running", "bike", "cycling", "indoor cycling", "walking", "hiking" -> setOf(SportField.DISTANCE, SportField.ELEVATION)
        "rowing", "cross trainer" -> setOf(SportField.DISTANCE, SportField.INTERVALS)
        "boxing" -> setOf(SportField.ROUNDS, SportField.PUNCHES, SportField.COMBINATIONS)
        "swimming" -> setOf(SportField.DISTANCE, SportField.LAPS)
        "jump rope" -> setOf(SportField.JUMPS, SportField.INTERVALS)
        else -> emptySet()
    }
    val selected = fields ?: (defaults + SportField.HEART_RATE + SportField.EFFORT)
    return selected + SportField.entries.filter { it.read(metrics) != null }
}

/** Rates are derived from elapsed time so corrections to the duration update them too. */
fun ActivityBlock.rateText(): String? {
    val distance = metrics.distanceMeters ?: return null
    if (distance <= 0) return null
    return when (sport.lowercase()) {
        "running", "walking", "hiking", "swimming" -> {
            val swim = sport.equals("Swimming", ignoreCase = true)
            val pace = (durationSeconds * (if (swim) 100.0 else 1000.0) / distance).roundToInt()
            val unit = if (swim) "100 m" else "km"
            "${pace / 60}:${(pace % 60).toString().padStart(2, '0')} / $unit"
        }
        else -> "${formatNumber(distance * 3.6 / durationSeconds)} km/h"
    }
}

fun ActivityBlock.metricSummary(): String = buildList {
    metrics.distanceMeters?.let { add(if (it < 1000) "$it m" else "${formatNumber(it / 1000.0)} km") }
    rateText()?.let { add(it) }
    metrics.elevationMeters?.let { add("+$it m") }
    metrics.rounds?.let { add(counted(it, "round")) }
    metrics.punches?.let { add(counted(it, "punch", "punches")) }
    metrics.combinations?.let { add(counted(it, "combination")) }
    metrics.jumps?.let { add(counted(it, "jump")) }
    metrics.intervals?.let { add(counted(it, "interval")) }
    metrics.laps?.let { add(counted(it, "lap")) }
    metrics.heartRate?.let { add("$it bpm") }
    metrics.effort?.let { add("Effort $it/10") }
}.joinToString(" · ")
