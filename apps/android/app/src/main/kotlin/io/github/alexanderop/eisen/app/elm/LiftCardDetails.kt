package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.workout.*
import java.util.Locale
import kotlin.math.round

/**
 * One logged set of a lift card's session, in the lifter's unit. [number] is its place in the workout, so a
 * skipped set leaves a gap. [load] is null without any weight: bodyweight, or a manual set logged without one.
 */
data class LiftSet(val number: Int, val count: Int, val load: Double?, val timed: Boolean = false)

/**
 * The sets behind one point of a lift card. [equipment] is null for a manual set whose name matches no
 * exercise: nothing about it says barbell. [volume] uses the unrounded loads, like the weekly recap.
 */
data class LiftSession(
    val measure: Measure, val equipment: Equipment?, val sets: List<LiftSet>, val unit: WeightUnit, val volume: Double,
) {
    val timed get() = sets.any { it.timed }
    val reps get() = sets.filterNot { it.timed }.sumOf { it.count }
    private val loads get() = sets.map { it.load }.distinct()
    val mixed get() = loads.size > 1

    fun loadText(load: Double?): String = when {
        load == null -> "Bodyweight"
        equipment == Equipment.BODYWEIGHT -> "BW + ${weightText(load, unit)}"
        else -> weightText(load, unit)
    }

    /** "15 reps × 92.5 kg · 1,387.5 kg total volume", one line under the sets. */
    val caption: String get() {
        if (sets.isEmpty()) return "No logged sets"
        val same = loads.singleOrNull().takeIf { !mixed }
        if (timed) {
            val held = counted(sets.size, "hold") + (same?.let { " at ${loadText(it)}" }.orEmpty())
            return "$held · longest ${holdText(sets.maxOf { it.count })}"
        }
        val count = counted(reps, "rep")
        val head = when {
            mixed -> count
            same == null -> "$count · Bodyweight"
            else -> "$count × ${loadText(same)}"
        }
        return if (volume > 0) "$head · ${volumeText(volume, unit)} total volume" else head
    }
}

/** How one set reads on its tile: "5 reps", or "1:30" for a hold. */
internal fun LiftSet.countText(): String = if (timed) holdText(count) else counted(count, "rep")

internal fun weightText(value: Double, unit: WeightUnit) = "${formatNumber(value)} ${unit.label}"

/** "1,387.5 kg": grouped thousands, at most one decimal. */
internal fun volumeText(value: Double, unit: WeightUnit): String {
    val tenths = round(value * 10) / 10
    val number = if (tenths % 1.0 == 0.0) String.format(Locale.US, "%,d", tenths.toLong())
        else String.format(Locale.US, "%,.1f", tenths)
    return "$number ${unit.label}"
}

/** Logged sets only, each at its own corrected weight. Holds add no volume and added weight is all a bodyweight set lifts. */
internal fun liftSession(log: ExerciseLog, from: WeightUnit, unit: WeightUnit): LiftSession {
    val logged = log.sets.indices.mapNotNull { i -> log.sets[i]?.let { i to it } }
    val sets = logged.map { (i, count) ->
        val weight = log.weightAt(i)
        val load = if (log.equipment == Equipment.BODYWEIGHT && weight == 0.0) null else liftIn(convert(weight, from, WeightUnit.KG), unit)
        LiftSet(i + 1, count, load, log.timed)
    }
    val volume = if (log.timed) 0.0 else logged.sumOf { (i, count) -> convert(log.weightAt(i), from, unit) * count }
    return LiftSession(liftMeasure(log.equipment, log.timed), log.equipment, sets, unit, volume)
}

/** The same measure as [manualReading]. A weight logged on a bodyweight exercise is added weight, as in the recap. */
internal fun manualLiftSession(sets: List<StrengthSet>, match: Exercise?, unit: WeightUnit): LiftSession {
    val loaded = sets.any { it.grams > 0 } && match?.equipment != Equipment.BODYWEIGHT
    val rows = sets.mapIndexed { i, set ->
        LiftSet(i + 1, set.reps, if (set.grams == 0) null else liftIn(set.grams / 1000.0, unit))
    }
    val volume = convert(sets.sumOf { it.grams / 1000.0 * it.reps }, WeightUnit.KG, unit)
    return LiftSession(if (loaded) Measure.LOAD else Measure.REPS, match?.equipment, rows, unit, volume)
}

/**
 * One way to load [load] from the standard plates of the unit, heaviest first. [onBar] is false on a plate
 * machine, which has no bar. [remainder] is what those plates cannot make up on each side.
 */
data class LiftLoadout(
    val load: Double, val onBar: Boolean, val bar: Double, val perSide: List<Double>, val remainder: Double, val unit: WeightUnit,
) {
    val plates get() = perSide.sum()

    /** "20 + 15 + 1.25 kg" or "Empty bar". */
    val perSideText: String get() = when {
        perSide.isEmpty() -> if (onBar) "Empty bar" else "No plates"
        else -> perSide.joinToString(" + ") { formatNumber(it) } + " " + unit.label
    }

    val explanation: String get() {
        val total = bar + 2 * plates
        val sum = when {
            onBar && perSide.isEmpty() -> "The ${weightText(bar, unit)} bar alone"
            onBar -> "${weightText(bar, unit)} bar + 2 × ${weightText(plates, unit)} of plates = ${weightText(total, unit)}."
            else -> "2 × ${weightText(plates, unit)} of plates = ${weightText(total, unit)} on the machine."
        }
        val short = if (remainder > 0) " Standard plates come up ${weightText(round(2 * remainder * 100) / 100, unit)} short of ${weightText(load, unit)}." else ""
        return when {
            onBar && perSide.isEmpty() -> "$sum.$short"
            else -> "$sum One possible setup for this session.$short"
        }
    }
}

/**
 * Plates only for a weight on a barbell or a plate machine. Dumbbells, weight stacks, bodyweight and a
 * manual set of unknown equipment get none. [bar] is the lifter's bar in [LiftSession.unit].
 */
internal fun liftLoadout(session: LiftSession, load: Double, bar: Double): LiftLoadout? {
    if (session.measure != Measure.LOAD) return null
    val onBar = when (session.equipment) {
        Equipment.BARBELL -> true
        Equipment.MACHINE -> false
        else -> return null
    }
    val empty = if (onBar) bar else 0.0
    if (load <= 0 || load < empty - 1e-9) return null
    val side = platesPerSide(load, empty, unitDefaults(session.unit).plates)
    return LiftLoadout(load, onBar, empty, side.plates, side.remainder, session.unit)
}

/** What the big number of a lift card's point is. */
internal fun liftLabel(measure: Measure): String = when (measure) {
    Measure.LOAD -> "Working weight"
    Measure.REPS -> "Total reps"
    Measure.HOLD -> "Longest hold"
    else -> "Result"
}

/** The measure a lift card's key ends with: `lift:bench:LOAD`. */
internal fun liftMeasureOf(key: String): Measure? = Measure.entries.firstOrNull { it.name == key.substringAfterLast(':') }

/** The big number and its unit: "92.5" "kg", "42" "reps", "1:30" "". */
internal fun liftHeadline(measure: Measure, value: Double, unit: String): Pair<String, String> = when (measure) {
    Measure.HOLD -> holdText(value.toInt()) to ""
    Measure.REPS -> value.toInt().toString() to (if (value.toInt() == 1) "rep" else "reps")
    else -> formatNumber(value) to unit
}
