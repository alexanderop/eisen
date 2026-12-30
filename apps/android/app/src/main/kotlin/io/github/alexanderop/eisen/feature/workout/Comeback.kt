package io.github.alexanderop.eisen.feature.workout

import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.roundTo
import io.github.alexanderop.eisen.core.stepFor

/** Conservative, editable starting suggestions, not estimates of strength loss.
 * See NSCA/CSCCa 2019 transition guidelines and Ogasawara et al. (2011, PMID 21771261).
 * A short break need not cost strength; reducing both load and volume eases the return.
 */
val comebackPercentages = listOf(5, 10, 15, 20, 25, 30)
const val COMEBACK_RIR = 3

fun comebackReduction(days: Long): Int? = when {
    days < 7 -> null
    days < 14 -> 5
    days < 28 -> 10
    days < 56 -> 15
    else -> 25
}

/** Never increase a low or non-standard load by rounding; leave timed holds and existing deloads alone. */
fun ExerciseLog.forComeback(percent: Int, fewerSets: Boolean, unit: WeightUnit, bar: Double): ExerciseLog {
    if (percent !in comebackPercentages || timed || light || trial || sets.any { it != null }) return this
    val load = when {
        weight <= 0.0 -> weight
        equipment == Equipment.BODYWEIGHT -> roundTo(weight * (100 - percent) / 100, stepFor(equipment, unit)).coerceIn(0.0, weight)
        else -> minOf(weight, deloadWeight(weight, equipment, unit, bar, percent))
    }
    val count = if (fewerSets) (sets.size * 2 / 3).coerceAtLeast(1) else sets.size
    return copy(weight = load, sets = List(count) { null }, comeback = true)
}

/** Start normal progression from the performed load, not a fictional loss of the old PR.
 * No increase without a fully completed prescription and a rated, comfortable last set.
 * Keep the old ceiling for the initial return step; regular progression continues afterwards.
 */
fun comebackNext(entry: ExerciseProgress, log: ExerciseLog, unit: WeightUnit, bar: Double, trackRir: Boolean): ExerciseProgress {
    val performed = minOf(log.weight, log.completedLoad())
    val comfortable = outcome(log) == Outcome.SUCCESS && trackRir &&
        (rirOf(log, log.sets.lastIndex) ?: 0) >= COMEBACK_RIR &&
        log.sets.all { it != null && it >= (log.targetReps ?: Int.MAX_VALUE) } &&
        log.completedLoad() >= log.weight && entry.rules.mode != LiftMode.MANUAL &&
        entry.rules.successes == 1 && !entry.rules.confirm
    val higher = if (comfortable && entry.increment > 0) {
        val raw = performed + entry.increment
        val next = if (io.github.alexanderop.eisen.core.isPlateLoaded(log.equipment)) plannedLoad(raw, log.equipment, unit, bar) else raw
        maxOf(performed, minOf(entry.weight, next))
    } else performed
    return entry.copy(weight = higher, fails = 0, wins = 0, lightNext = false)
}
