package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.formatNumber
import kotlin.math.roundToInt

/** Below this a quartile is a single workout, so there is no typical range to speak of. */
private const val TYPICAL_WORKOUTS = 4

data class DurationStats(private val logged: List<Long>) {
    private val minutes = logged.sorted()
    val count get() = minutes.size
    val shortest = minutes.firstOrNull()
    val longest = minutes.lastOrNull()
    private fun quantile(share: Double): Double {
        val at = (minutes.size - 1) * share
        val low = minutes[at.toInt()]
        val high = minutes[(at.toInt() + 1).coerceAtMost(minutes.lastIndex)]
        return low + (high - low) * (at - at.toInt())
    }
    val median = if (minutes.isEmpty()) null else quantile(.5)

    /** The middle half of the workouts. One very long session does not move it. */
    val typical: IntRange? = if (minutes.size < TYPICAL_WORKOUTS) null else quantile(.25).roundToInt()..quantile(.75).roundToInt()
    val typicalText get() = typical?.let { if (it.first == it.last) "${it.first} min" else "${it.first}–${it.last} min" }
    val sample get() = counted(count, "workout")

    /** The typical range once there is one, before that every recorded length. */
    val spread get() = when {
        typicalText != null -> "Typically $typicalText"
        shortest == longest -> null
        else -> "$shortest–$longest min"
    }
}

data class RoutineDuration(val id: String, val name: String, val stats: DurationStats)

/** [routineId] is null for all routines together. [routines] compares every timed routine, longest median first. */
data class WorkoutDuration(
    override val subject: String, val sessions: List<CardPoint>,
    val routineId: String? = null, val routines: List<RoutineDuration> = emptyList(),
) : TrainingInsight {
    val stats = DurationStats(sessions.mapNotNull { it.value?.toLong() })
    val median get() = stats.median
    val range = when {
        stats.count == 0 -> "No timed workouts yet"
        stats.shortest == stats.longest -> stats.sample
        else -> "${stats.shortest}–${stats.longest} min · ${stats.sample}"
    }
    val comparison: String? get() {
        val longest = routines.firstOrNull() ?: return null
        val shortest = routines.last()
        if (longest.id == shortest.id) return null
        val gap = (longest.stats.median ?: return null) - (shortest.stats.median ?: return null)
        return if (gap == 0.0) "Your routines have the same median"
            else "${longest.name} is ${formatNumber(gap)} min longer than ${shortest.name}"
    }
    override val headline = median?.let { "${formatNumber(it)} min median · ${stats.sample}" } ?: range
}
