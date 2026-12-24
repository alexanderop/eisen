package io.github.alexanderop.eisen.feature.workout

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

const val MAX_ACTIVITY_NAME = 48
const val MAX_ACTIVITY_MINUTES = 1440

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class ActivityBlock(
    val sport: String,
    val minutes: Int,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val metrics: SportMetrics = SportMetrics(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val mode: TrainingMode = TrainingMode.AUTO,
    /** Live and imported sessions can be more precise than the minute picker. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val seconds: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val tabata: SessionTabata? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val fields: Set<SportField>? = null,
    /** Boxing can be planned as cardio without reclassifying earlier boxing logs. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val cardioBoxing: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val guide: SessionGuide? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val exerciseSplits: List<Double> = emptyList(),
)

@Serializable
data class ActivityRoutine(val name: String, val blocks: List<ActivityBlock>)

/** A manual entry belongs to the day it was logged, even after a late night session. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class ActivitySession(
    val id: String,
    val loggedAt: Long,
    val routine: ActivityRoutine,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val origin: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val startedAt: Long? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val finishedAt: Long? = null,
    /** Explicit provenance. A matching display name by itself does not complete a planned routine. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val routineSource: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val calories: WorkoutCalories? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val heart: io.github.alexanderop.eisen.core.HeartTrace? = null,
)

fun validActivityName(name: String): Boolean =
    name.isNotBlank() && name.length <= MAX_ACTIVITY_NAME && name == name.trim() && name.none { it.isISOControl() }

fun validSplits(splits: List<Double>, guide: SessionGuide?): Boolean =
    splits.isEmpty() || (guide?.format == "For Time" && splits.size <= guide.rounds * guide.lines.size &&
        splits.all { it in 0.0..86400.0 } && splits.zipWithNext().all { (a, b) -> b > a })

fun validBlocks(blocks: List<ActivityBlock>): Boolean =
    blocks.size in 1..MAX_ACTIVITY_MINUTES &&
        blocks.all {
            validActivityName(it.sport) && it.minutes in 1..MAX_ACTIVITY_MINUTES &&
                (it.seconds == null || it.seconds in 1..86400 && (it.seconds + 59) / 60 == it.minutes) &&
                (it.tabata == null || (it.mode == TrainingMode.INTERVALS && it.tabata.valid())) &&
                (it.guide == null || it.guide.valid() && it.tabata == null && it.mode == guidedBlock(it.sport, it.guide).mode) &&
                validSplits(it.exerciseSplits, it.guide) && it.metrics.valid()
        } && blocks.sumOf { it.durationSeconds } <= MAX_ACTIVITY_MINUTES * 60

fun ActivityRoutine.valid(): Boolean = validActivityName(name) && validBlocks(blocks)

val ActivityBlock.durationSeconds: Int get() = seconds ?: minutes * 60
val ActivityRoutine.minutes: Int get() = (blocks.sumOf { it.durationSeconds } + 59) / 60

/** A new visit inherits the tracking setup, never observations from the previous visit. */
fun ActivityBlock.forRepeat(): ActivityBlock {
    if (guide != null) return guidedBlock(sport, guide)
    val fresh = copy(metrics = SportMetrics(), seconds = null)
    return if (tabata != null) fresh.withTabata(tabata) else fresh
}

fun ActivityRoutine.forRepeat(): ActivityRoutine = copy(blocks = blocks.map { it.forRepeat() })

fun activityDuration(seconds: Int): String = when {
    seconds < 60 -> "$seconds s"
    seconds % 60 == 0 -> "${seconds / 60} min"
    else -> "${seconds / 60} min ${seconds % 60} s"
}
