package io.github.alexanderop.eisen.feature.workout

import io.github.alexanderop.eisen.core.counted
import kotlinx.serialization.Serializable

/** A session owns its instructions. Editing the source routine later cannot change a past visit. */
@Serializable
data class SessionGuide(
    val format: String,
    val seconds: Int,
    val lines: List<String> = emptyList(),
    val rounds: Int = 1,
    val work: Int = 0,
    val rest: Int = 0,
    val scheme: List<Int> = emptyList(),
    val warmup: Int = 0,
    val cooldown: Int = 0,
) {
    val countRounds: Boolean get() = format == "For Time" || format == "AMRAP"
    val open: Boolean get() = format == "Strength" || (format == "For Time" && work == 0)

    fun valid(): Boolean = seconds in 1..86400 && rounds in 1..100 &&
        lines.size <= 100 && lines.all { it.isNotBlank() && it.length <= 240 && it.none(Char::isISOControl) } &&
        (scheme.isEmpty() || scheme.size == rounds && scheme.all { it in 1..9999 }) &&
        warmup in 0..86400 && cooldown in 0..86400 &&
        (format == "Tabata" || warmup == 0 && cooldown == 0) &&
        work in 0..86400 && rest in 0..600 && when (format) {
            "Strength" -> lines.isNotEmpty()
            "For Time" -> work == 0 || seconds == work
            "AMRAP" -> seconds == work
            "EMOM" -> rounds <= 60 && work in 5..3600 && seconds == rounds * work
            "Tabata", "Boxing" -> rounds <= 60 && work in 5..3600 && rest >= 5 &&
                seconds == warmup + rounds * work + (rounds - 1) * rest + cooldown
            else -> false
        }

    fun summary(): String = when {
        warmup + cooldown > 0 -> listOfNotNull(
            if (warmup > 0) "${activityDuration(warmup)} warm-up" else null,
            "$rounds × ${activityDuration(work)} / ${activityDuration(rest)}",
            if (cooldown > 0) "${activityDuration(cooldown)} cooldown" else null,
        ).joinToString(" · ")
        format == "Strength" -> "Strength · ${counted(lines.size, "exercise")}"
        scheme.isNotEmpty() -> "${scheme.joinToString("-")} · $format"
        format == "For Time" && lines.isNotEmpty() -> "${counted(rounds, "round")} · For time"
        format == "Tabata" || format == "Boxing" -> "$rounds × ${activityDuration(work)} / ${activityDuration(rest)}"
        else -> format
    }
}

fun guidedBlock(name: String, guide: SessionGuide): ActivityBlock =
    ActivityBlock(name.take(MAX_ACTIVITY_NAME).trim(), (guide.seconds + 59) / 60,
        mode = when {
            guide.format == "Strength" -> TrainingMode.STRENGTH
            guide.open -> TrainingMode.STOPWATCH
            else -> TrainingMode.COUNTDOWN
        }, seconds = guide.seconds, guide = guide)

/** Accept only descriptions we can account for in full. Unknown exercises stay in the preview. */
fun describeCircuit(text: String): SessionGuide? {
    val input = text.trim().trimEnd('.').lowercase()
    val venus = Regex("""(?:like )?venus(?:,? (?:but )?(?:with )?(\d+) rounds?)?(?:,? (?:but )?replace (push-ups|sit-ups|air squats) with ([a-z -]+))?""").matchEntire(input)
    if (venus != null) {
        val (rounds, old, replacement) = venus.destructured
        val moves = listOf("50 push-ups", "20 sit-ups", "50 air squats").map {
            if (old.isNotEmpty() && it.substringAfter(' ') == old) it.substringBefore(' ') + " " + replacement else it
        }
        return SessionGuide("For Time", 2400, moves, (rounds.ifEmpty { "4" }).toIntOrNull() ?: return null, 2400).takeIf { it.valid() }
    }
    val match = Regex("""(\d+)\s+(rounds?(?: for time)?(?: of)?|min(?:utes?)? amrap)[: ]+(.+)""", RegexOption.DOT_MATCHES_ALL)
        .matchEntire(input) ?: return null
    val (count, kind, movements) = match.destructured
    val n = count.toIntOrNull()?.takeIf { it in 1..60 } ?: return null
    val lines = movements.split(Regex(""",|\n|\s+and\s+""")).map { it.trim() }
    if (lines.size !in 1..12 || lines.any { !it.matches(Regex("""[1-9]\d{0,3} [\p{L}][\p{L} -]*""")) }) return null
    return (if (kind.startsWith("min")) SessionGuide("AMRAP", n * 60, lines, work = n * 60)
        else SessionGuide("For Time", 1200, lines, n, 1200)).takeIf { it.valid() }
}
