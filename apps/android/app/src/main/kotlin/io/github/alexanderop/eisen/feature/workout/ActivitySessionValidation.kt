package io.github.alexanderop.eisen.feature.workout

private const val LAST_MILLIS = 253_402_300_799_999L // end of year 9999
private val packagePart = Regex("[a-zA-Z][a-zA-Z0-9_]*")

/**
 * V1 manual visits have neither timestamp. A timed visit belongs to its start day and may
 * include pauses. Only an imported record has a source, and its duration spans that record.
 * The source in a backup is a display label. It cannot grant access to Health Connect.
 */
fun ActivitySession.valid(): Boolean {
    if (id.isBlank() || id.length > 512 || id.any { it.isISOControl() } ||
        loggedAt !in 0L..LAST_MILLIS || !routine.valid()
    ) return false
    if (routineSource != null && (origin != null || !validActivityName(routineSource))) return false
    if (startedAt == null && finishedAt == null) return origin == null && !id.startsWith("hc:")
    if (startedAt != loggedAt || finishedAt == null || finishedAt !in (loggedAt + 1)..LAST_MILLIS) return false
    if (origin == null) return !id.startsWith("hc:")
    if (origin.length !in 1..255 || !origin.split('.').all { packagePart.matches(it) }) return false
    val prefix = "hc:$origin:"
    return id.startsWith(prefix) && id.removePrefix(prefix).isNotBlank() &&
        (finishedAt - loggedAt) / 1000 == routine.blocks.sumOf { it.durationSeconds }.toLong()
}
