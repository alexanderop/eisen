package io.github.alexanderop.eisen.feature.workout

import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.MAX_WEIGHT

/** Unlogged sets always take the current working weight, including after clearing a correction. */
fun ExerciseLog.weightAt(set: Int): Double =
    setWeights.getOrNull(set)?.takeIf { sets.getOrNull(set) != null && it in 0.0..MAX_WEIGHT } ?: weight

/** The greatest load reached on every logged set, for records and comparisons. */
fun ExerciseLog.completedLoad(): Double =
    if (setWeights.isEmpty()) weight else sets.indices.filter { sets[it] != null }.minOfOrNull { weightAt(it) } ?: weight

internal fun ExerciseLog.normalizedLoads(): ExerciseLog {
    if (setWeights.isEmpty()) return this
    val loads = sets.indices.map { weightAt(it).takeUnless { w -> w == weight } }.dropLastWhile { it == null }
    return copy(setWeights = loads)
}

fun ExerciseLog.withSetWeight(set: Int, value: Double): ExerciseLog =
    copy(setWeights = sets.indices.map { if (it == set) value else weightAt(it) }).normalizedLoads()

fun ExerciseLog.withWorkingWeight(value: Double, keepLogged: Boolean): ExerciseLog {
    val loads = if (keepLogged) sets.indices.map { weightAt(it) } else setWeights
    return copy(weight = value, setWeights = loads).normalizedLoads()
}

/** Link, image and notes formats have one weight per row. Preserve order and ratings across changes. */
fun ExerciseLog.loadRuns(): List<ExerciseLog> {
    if (setWeights.isEmpty()) return listOf(this)
    return buildList {
        var start = 0
        while (start < sets.size) {
            val load = weightAt(start)
            var end = start + 1
            while (end < sets.size && weightAt(end) == load) end++
            add(copy(weight = load, sets = sets.subList(start, end), rir = rir.drop(start).take(end - start), setWeights = emptyList(), loggedAt = loggedAt.drop(start).take(end - start)))
            start = end
        }
    }
}

/** A record belongs to the whole exercise. Mark it once, alongside the load that earned it. */
fun ExerciseLog.loadRows(record: Boolean): List<Pair<ExerciseLog, Boolean>> {
    val rows = loadRuns()
    val load = completedLoad()
    val badge = if (!record) -1 else rows.indexOfFirst { row ->
        row.sets.any { it != null } && (equipment == Equipment.BODYWEIGHT || row.weight == load)
    }
    return rows.mapIndexed { index, row -> row to (index == badge) }
}
