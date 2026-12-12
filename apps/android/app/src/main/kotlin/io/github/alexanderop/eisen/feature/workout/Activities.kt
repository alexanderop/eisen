package io.github.alexanderop.eisen.feature.workout

import kotlinx.serialization.Serializable

const val MAX_ACTIVITY_NAME = 48
const val MAX_ACTIVITY_MINUTES = 1440

@Serializable
data class ActivityBlock(val sport: String, val minutes: Int)

@Serializable
data class ActivityRoutine(val name: String, val blocks: List<ActivityBlock>)

/** A manual entry belongs to the day it was logged, even after a late night session. */
@Serializable
data class ActivitySession(val id: String, val loggedAt: Long, val routine: ActivityRoutine)

fun validActivityName(name: String): Boolean =
    name.isNotBlank() && name.length <= MAX_ACTIVITY_NAME && name == name.trim() && name.none { it.isISOControl() }

fun validBlocks(blocks: List<ActivityBlock>): Boolean =
    blocks.size in 1..MAX_ACTIVITY_MINUTES &&
        blocks.all { validActivityName(it.sport) && it.minutes in 1..MAX_ACTIVITY_MINUTES } &&
        blocks.sumOf { it.minutes } <= MAX_ACTIVITY_MINUTES

fun ActivityRoutine.valid(): Boolean = validActivityName(name) && validBlocks(blocks)

val ActivityRoutine.minutes: Int get() = blocks.sumOf { it.minutes }
