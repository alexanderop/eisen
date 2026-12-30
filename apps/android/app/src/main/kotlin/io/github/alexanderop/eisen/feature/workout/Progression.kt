package io.github.alexanderop.eisen.feature.workout

import io.github.alexanderop.eisen.core.*
import kotlinx.serialization.Serializable

@Serializable
enum class LiftMode { LINEAR, RANGE, MANUAL }

@Serializable
data class LiftRules(
    val mode: LiftMode = LiftMode.LINEAR,
    val low: Int = 8,
    val high: Int = 12,
    val successes: Int = 1,
    val extra: Boolean = true,
    val resetAfter: Int = DELOAD_AFTER_FAILS,
    val reduction: Int = 10,
    val confirm: Boolean = false,
) {
    fun valid() = low in 1 until high && high <= MAX_REPS && successes in 1..3 &&
        resetAfter in setOf(0, 3, 4, 5) && reduction in setOf(5, 10, 15)
}

fun ExerciseProgress.validPlan() = rules.valid() && weight in 0.0..MAX_WEIGHT &&
    increment in 0.0..MAX_INCREMENT && fails >= 0 && wins in 0..3

val ExerciseLog.minimumReps get() = repFloor ?: targetReps ?: 0
fun ExerciseLog.goalText() = if (repFloor == null) targetText(targetReps, timed) else "$repFloor–$targetReps"

internal fun ExerciseLog.planned(slot: Slot, routine: Routine, unit: WeightUnit, bar: Double): ExerciseLog {
    val plan = slot.plan
    if (equipment == Equipment.BODYWEIGHT || targetReps == null) return plan?.let { copy(weight = it.weight) } ?: this
    val range = plan?.rules?.takeIf { it.mode == LiftMode.RANGE && !timed }
    val load = plan?.weight ?: weight
    val easy = routine.lightNext || plan?.lightNext == true
    return copy(
        weight = if (easy) deloadWeight(load, equipment, unit, bar, plan?.rules?.reduction ?: 10) else load,
        repFloor = range?.low, targetReps = range?.high ?: targetReps, light = easy,
        sets = if (easy) List((sets.size + 1) / 2) { null } else sets,
    )
}

enum class PlanReason { MANUAL, OPEN, LIGHTER, MISSED, RESET, RANGE, BUILD, UP, EXTRA, ASK, LIMIT, RECOVERY, COMEBACK, EDITED }

class Progression(val progress: Progress, val changes: List<Change>)

/** Use paired plates relative to the actual bar, even for a non-standard bar. */
fun plannedLoad(value: Double, equipment: Equipment, unit: WeightUnit, bar: Double): Double {
    val step = stepFor(equipment, unit)
    val base = emptyWeight(equipment, bar)
    val floor = if (base > 0) base else step
    val rounded = base + roundTo(value - base, step)
    return maxOf(floor, if (rounded > MAX_WEIGHT) rounded - step else rounded).coerceAtMost(MAX_WEIGHT)
}

fun deloadWeight(weight: Double, equipment: Equipment, unit: WeightUnit, bar: Double, percent: Int = 10) =
    plannedLoad(weight * (100 - percent) / 100, equipment, unit, bar)

fun applyProgression(progress: Progress, workout: Workout, bar: Double, trackRir: Boolean = true): Progression {
    val next = progress.toMutableMap()
    val changes = mutableListOf<Change>()
    for (log in workout.exercises) {
        val entry = progress[log.id] ?: continue
        val target = log.targetReps ?: continue
        if (log.trial || log.equipment == Equipment.BODYWEIGHT || log.sets.all { it == null }) continue
        val rules = entry.rules
        val base = if (entry.weight == log.weight) entry else entry.copy(weight = log.weight, wins = 0, fails = 0)
        fun record(reason: PlanReason, result: ExerciseProgress = base, offer: Double? = null) {
            next[log.id] = result
            val kind = if (result.weight > log.weight) ChangeKind.UP else ChangeKind.REPEAT
            changes += Change(log.id, log.name, kind, log.weight, result.weight, reason, offer)
        }
        when {
            log.light -> record(PlanReason.RECOVERY, entry.copy(lightNext = false))
            log.comeback -> record(PlanReason.COMEBACK, comebackNext(entry, log, workout.unit, bar, trackRir))
            rules.mode == LiftMode.MANUAL -> record(PlanReason.MANUAL)
            log.sets.any { it != null && it < log.minimumReps } -> {
                val missed = base.copy(fails = base.fails.coerceIn(0, 999) + 1, wins = 0)
                val lower = deloadWeight(log.weight, log.equipment, workout.unit, bar, rules.reduction)
                if (rules.resetAfter > 0 && missed.fails >= rules.resetAfter && lower < log.weight)
                    record(PlanReason.RESET, missed, lower)
                else record(PlanReason.MISSED, missed)
            }
            null in log.sets -> record(PlanReason.OPEN)
            log.completedLoad() < log.weight -> record(PlanReason.LIGHTER)
            log.sets.any { it != null && it < target } -> record(PlanReason.RANGE, base.copy(fails = 0, wins = 0))
            base.wins + 1 < rules.successes -> record(PlanReason.BUILD, base.copy(fails = 0, wins = base.wins + 1))
            else -> {
                val earned = base.copy(fails = 0, wins = 0)
                fun raised(factor: Int): Double {
                    val raw = log.weight + factor * entry.increment
                    return if (isPlateLoaded(log.equipment)) plannedLoad(raw, log.equipment, workout.unit, bar)
                        else raw.coerceAtMost(MAX_WEIGHT)
                }
                val normal = raised(1)
                val extra = raised(RIR_BOOST_FACTOR)
                when {
                    entry.increment <= 0 || normal <= log.weight -> record(PlanReason.LIMIT, earned)
                    rules.confirm || normal > log.weight * 1.10 -> record(PlanReason.ASK, earned, normal)
                    trackRir && rules.extra && log.repFloor == null && boosts(log) &&
                        extra > normal && extra <= log.weight * 1.10 ->
                        record(PlanReason.EXTRA, earned.copy(weight = normal), extra)
                    else -> record(PlanReason.UP, earned.copy(weight = normal))
                }
            }
        }
    }
    return Progression(next, changes)
}

fun Slot.goalText(timed: Boolean): String {
    val range = plan?.rules?.takeIf { reps != null && !timed && it.mode == LiftMode.RANGE }
    return if (range == null) targetText(reps, timed) else "${range.low}–${range.high}"
}
