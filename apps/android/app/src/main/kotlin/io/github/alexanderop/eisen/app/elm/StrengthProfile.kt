package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.progress.SquatRange
import io.github.alexanderop.eisen.feature.progress.competitionSample
import io.github.alexanderop.eisen.feature.progress.competitionBand
import io.github.alexanderop.eisen.feature.workout.rirText
import kotlin.math.abs
import kotlin.math.roundToInt

data class LiftTrend(
    val exercise: Exercise, val recent: BestSet, val previous: BestSet?, val recentCount: Int, val previousCount: Int,
    val effort: LoadMatch?, val percentile: Int?, val sessions: List<BestSet>,
) {
    val movement get() = muscleUse(exercise.id)?.movement ?: "Other lifts"
    val change = previous?.let { ((recent.projected / it.projected - 1) * 100).roundToInt() }
    val delta get() = change?.let { (if (it > 0) "+" else "") + "$it%" } ?: "Building history"
    val estimate get() = if (recent.reps == 1) recent.weight else "≈ ${recent.estimatedWeight}"
    val context get() = when {
        previous == null -> "No earlier comparison"
        minOf(previousCount, recentCount) < 2 -> "Limited history"
        recent.reps != previous.reps -> "Different rep counts"
        else -> "Same rep count"
    }
    val effortNote get() = effort?.let {
        val difference = it.recent.rir - it.previous.rir
        if (difference == 0) null else
            "${it.previous.day} → ${it.recent.day} · ${it.work} · ${rirText(it.previous.rir)} → ${rirText(it.recent.rir)} RIR · " +
                if (difference > 0) "felt easier" else "felt harder"
    }
}

data class StrengthProfile(val lifts: List<LiftTrend>, val sampleSize: Int?, val range: SquatRange?) : TrainingInsight {
    val ranked = lifts.filter { it.percentile != null }.sortedByDescending { it.percentile }
    val comparison: String? get() {
        if (ranked.size < 2) return null
        val first = ranked.first()
        val last = ranked.last()
        return if ((first.percentile ?: 0) - (last.percentile ?: 0) < 5) "Your lifts rank similarly"
            else "${first.exercise.name} ranks higher than ${last.exercise.name}"
    }
    val changing = lifts.filter { it.change != null }.sortedByDescending { it.change }
    val byChange get() = changing + lifts.filter { it.change == null }

    /** The biggest gains, with the last place kept for the biggest drop so a short list never hides one. */
    fun topChanges(count: Int): List<LiftTrend> {
        val worst = changing.lastOrNull()?.takeIf { (it.change ?: 0) < 0 }
        return if (changing.size <= count || worst == null) changing.take(count) else changing.take(count - 1) + worst
    }
    override val headline get() = comparison ?: changing.firstOrNull()?.let { "${it.exercise.name} · ${it.delta}" }
        ?: if (lifts.isEmpty()) "Log a weighted set of 1–10 reps" else counted(lifts.size, "recent lift")
}

internal fun suggestedCompetitionBand(model: Model): Int? {
    val day = today(model)
    return model.state.weights.asSequence().filter { it.day <= day }.maxByOrNull { it.day }?.kg?.let(::competitionBand)
}

internal fun StrengthRecords.profile(
    model: Model, exercises: List<Exercise>, matches: Map<String, LoadMatch>,
): StrengthProfile {
    val today = planningToday(model)
    val sample = model.state.strengthReference?.let(::competitionSample)
    val trends = exercises.mapNotNull { exercise ->
        val recent = peaks(exercise.id).filter { today - it.date.toEpochDay() in 0L..55L }
        val (now, before) = recent.partition { today - it.date.toEpochDay() < 28 }
        val best = now.maxByOrNull { it.projected } ?: return@mapNotNull null
        val previous = before.maxByOrNull { it.projected }
        val rank = if (exercise.equipment == Equipment.BARBELL)
            sample?.percentile(exercise.id, convert(best.projected, best.unit, WeightUnit.KG)) else null
        LiftTrend(exercise, best, previous, now.size, before.size, matches[exercise.id], rank,
            recent.sortedBy { it.session.time })
    }.sortedByDescending { it.recent.session.time }
    val bench = trends.firstOrNull { it.exercise.id == "bench" && it.percentile != null }?.recent
    val range = bench?.let { sample?.squatRange(convert(it.projected, it.unit, WeightUnit.KG)) }
    return StrengthProfile(trends, sample?.size, range)
}

/** A volume observation requires repeated workouts on both sides. Never infer a cause. */
internal fun LiftTrend.observation(sets: Int, prior: Int): String? {
    val growth = change ?: return null
    if (prior <= 0 || minOf(recentCount, previousCount) < 2) return null
    val volume = (100.0 * (sets - prior) / prior).roundToInt()
    return when {
        volume >= 20 && abs(growth) <= 2 -> "$volume% more direct sets for this muscle. ${exercise.name} stayed within 2%."
        volume < 0 && growth > 2 -> "${exercise.name} rose $growth% with ${-volume}% fewer direct sets for this muscle."
        else -> null
    }
}
