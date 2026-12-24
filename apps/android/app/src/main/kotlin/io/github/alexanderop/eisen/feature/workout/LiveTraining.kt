package io.github.alexanderop.eisen.feature.workout

import io.github.alexanderop.eisen.core.PaceTarget
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class TrainingMode(val label: String) {
    @SerialName("auto") AUTO("Automatic"),
    @SerialName("countdown") COUNTDOWN("Countdown"),
    @SerialName("stopwatch") STOPWATCH("Stopwatch"),
    @SerialName("intervals") INTERVALS("Intervals"),
    @SerialName("boxing") BOXING("Boxing coach"),
    @SerialName("strength") STRENGTH("Strength"),
}

fun resolvedMode(block: ActivityBlock): TrainingMode = when {
    block.mode != TrainingMode.AUTO -> block.mode
    else -> when (block.sport.lowercase()) {
        "boxing" -> TrainingMode.BOXING
        "jump rope", "battle rope" -> TrainingMode.INTERVALS
        "running", "walking", "swimming", "bike", "cycling", "indoor cycling" -> TrainingMode.STOPWATCH
        "strength" -> TrainingMode.STRENGTH
        else -> TrainingMode.COUNTDOWN
    }
}

/**
 * New activities can be inserted after the current activity. Actual time and observations are separate. [anchor] is
 * shifted by each pause so a process restart or a sleeping screen never loses elapsed time.
 */
@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
@Serializable
data class LiveTraining(
    val plan: List<ActivityBlock>,
    val title: String?,
    val startedAt: Long,
    val seed: Int,
    val index: Int = 0,
    val anchor: Long = startedAt,
    val pausedAt: Long? = null,
    val done: List<ActivityBlock> = emptyList(),
    val sets: List<StrengthSet> = emptyList(),
    val finishedAt: Long? = null,
    val routineSource: String? = null,
    val voice: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val completedRounds: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val exerciseSplits: List<Double> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val paceTarget: PaceTarget = PaceTarget.LAST,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val heart: io.github.alexanderop.eisen.core.HeartTrace? = null,
) {
    val reviewing: Boolean get() = finishedAt != null
    val current: ActivityBlock get() = plan[index]
    val mode: TrainingMode get() = resolvedMode(current)
    val countsUp: Boolean get() = mode == TrainingMode.STOPWATCH || mode == TrainingMode.STRENGTH
    val budget: Int get() = MAX_ACTIVITY_MINUTES * 60 - done.sumOf { it.durationSeconds }
    val limit: Long get() = (if (countsUp) budget else minOf(current.durationSeconds, budget)) * 1000L
    fun elapsed(now: Long): Long = ((pausedAt ?: now) - anchor).coerceIn(0L, limit)
    fun over(now: Long): Boolean = elapsed(now) == limit
    fun last(now: Long): Boolean = index == plan.lastIndex || elapsed(now) >= budget * 1000L

    fun valid(): Boolean = validBlocks(plan) && index in plan.indices &&
        (routineSource == null || validActivityName(routineSource)) &&
        (title == null || validActivityName(title)) && startedAt >= 0 && anchor >= startedAt &&
        (pausedAt == null || pausedAt >= anchor) && (finishedAt == null || finishedAt >= startedAt) &&
        (done.isEmpty() || validBlocks(done)) && done.size <= index + (if (reviewing) 1 else 0) &&
        (if (reviewing) done.isNotEmpty() else budget > 0) &&
        validSplits(exerciseSplits, current.guide) && completedRounds in 0..10000 &&
        (completedRounds == 0 || current.guide?.countRounds == true &&
            (current.guide?.format != "For Time" || completedRounds <= (current.guide?.rounds ?: 0))) &&
        validBlocks(listOf(current.copy(metrics = SportMetrics(sets = sets))))
}
