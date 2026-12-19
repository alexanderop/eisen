package io.github.alexanderop.eisen.core

import kotlinx.serialization.Serializable

/** Wall time at elapsedRealtime zero. A new boot invalidates the monotonic reference. */
@Serializable
data class TimerEpoch(val boot: Int, val origin: Long) {
    /** Null keeps the previous sample. Zero adopts this boot without shifting wall timestamps. */
    fun correctionSince(previous: TimerEpoch?): Long? {
        if (previous == null || previous.boot != boot) return 0L
        return (origin - previous.origin).takeUnless { it in -50L..50L }
    }

    fun deadline(wall: WallTime) = ElapsedTime(wall.millis - origin)

    companion object {
        fun sample(boot: Int, wall: WallTime, uptime: ElapsedTime) = TimerEpoch(boot, wall.millis - uptime.millis)
    }
}

@JvmInline value class WallTime(val millis: Long)
@JvmInline value class ElapsedTime(val millis: Long)
