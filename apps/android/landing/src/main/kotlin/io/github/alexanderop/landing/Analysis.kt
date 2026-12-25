package io.github.alexanderop.landing

import kotlin.math.*

const val RATE = 16000
const val LIMIT = 60
private const val FRAME = RATE / 50

data class Word(val text: String, val ms: Int)
data class Transcript(val text: String = "", val words: List<Word> = emptyList()) {
    val fillers get() = Regex("""(?i)\b(um+|uh+|erm+|you know|ähm*|äh+)\b""").findAll(text).map { it.value }.toList()
}

data class Analysis(
    val duration: Int,
    val levels: List<Float>,
    val pitches: List<Float?>,
    val start: Int,
    val end: Int,
    val boundary: Int?,
    val gap: Int?,
    val trend: String?,
    val range: Int?,
    val wpm: Int?,
    val transcript: Transcript,
    val warning: String?,
) {
    fun advice(skill: Skill): String {
        if (warning != null) return warning
        return when (skill) {
            Skill.Pace -> if (wpm == null) "Listen for a rush at the end. Repeat at a pace you could follow." else
                "You spoke about $wpm words per minute. Replay the ending and check for a change in speed."
            Skill.Fillers -> when {
                transcript.text.isBlank() -> "Listen for a hesitation. Try replacing it with silence."
                transcript.fillers.isEmpty() -> "No common fillers in the transcript. Listen back for any it missed."
                else -> "Try leaving a pause instead of “${transcript.fillers.first()}”."
            }
            Skill.Emphasis -> "Replay the take. Which word stood out? Repeat it with the emphasis on a different word."
            Skill.Variety -> if (range == null) "Follow the change in tone by ear." else
                "Your middle pitch range spans about $range semitones. Try changing tone on the second idea."
            Skill.Spontaneity -> "Did your first sentence answer the question? Try moving your main point to the beginning."
            Skill.Pauses -> if (gap == null) "No clear gap detected. Try leaving a little room between ideas." else
                "Listen to the ${gap} ms gap. Did it give the listener time to follow?"
            Skill.Landing -> when (trend) {
                "Falling" -> "Your pitch fell before the pause. Try the same ending without reading."
                "Rising" -> "Your pitch rose before the pause. Try letting it settle a little lower."
                "Level" -> "Your pitch stayed fairly level. Try a gentle fall on the last stressed syllable."
                else -> "The ending was unclear. Listen back and judge the pitch yourself."
            }
        }
    }
}

// Normalized autocorrelation on a 40 ms window, decimated to 8 kHz.
// Use the first strong local peak to reduce octave errors on periodic vowels.
private fun pitch(pcm: ShortArray, offset: Int): Float? {
    if (offset + FRAME * 2 > pcm.size) return null
    val x = DoubleArray(FRAME) { (pcm[offset + it * 2] + pcm[offset + it * 2 + 1]).toDouble() }
    val mean = x.average()
    for (i in x.indices) x[i] -= mean
    val corr = DoubleArray(118)
    for (lag in 17..117) {
        var energy = 0.0
        var shifted = 0.0
        var cross = 0.0
        for (i in lag until x.size) {
            val a = x[i]
            val b = x[i - lag]
            cross += a * b
            energy += a * a
            shifted += b * b
        }
        corr[lag] = cross / sqrt(energy * shifted + 1.0)
    }
    val threshold = max(.65, corr.max() * .92)
    val lag = (18..116).firstOrNull { corr[it] >= threshold && corr[it] >= corr[it-1] && corr[it] > corr[it+1] }
    return lag?.let {
        val curvature = 2*corr[it] - corr[it-1] - corr[it+1]
        val shift = .5 * (corr[it+1] - corr[it-1]) / curvature
        (8000.0 / (it + shift)).toFloat()
    }
}

fun analyze(pcm: ShortArray, transcript: Transcript = Transcript(), target: String = ""): Analysis {
    val levels = List(pcm.size / FRAME) { i ->
        var sum = 0.0
        for (j in i * FRAME until (i + 1) * FRAME) sum += pcm[j].toDouble().pow(2)
        sqrt(sum / FRAME).toFloat()
    }
    val sorted = levels.sorted()
    val peak = sorted.getOrNull((sorted.size * .96).toInt()) ?: 0f
    val floor = sorted.getOrNull(sorted.size / 12) ?: 0f
    val threshold = maxOf(45f, peak * .055f, floor * 2.4f)
    val voiced = levels.mapIndexed { i, v -> if (v >= threshold) pitch(pcm, i * FRAME) else null }
    val tones = voiced.filterNotNull().sorted()
    val start = levels.indexOfFirst { it >= threshold }.coerceAtLeast(0)
    val end = levels.indexOfLast { it >= threshold } + 1
    val warning = when {
        pcm.count { abs(it.toInt()) > 32700 } > pcm.size / 65 -> "The recording clipped. Move farther from the microphone and try again."
        peak < 80 -> "Too quiet to measure. Check your microphone or practise by ear."
        floor * 3 > peak || tones.size < 10 -> "I couldn’t isolate your voice. Try a quieter space or review by ear."
        else -> null
    }
    // Only measure internal gaps between stretches of voiced speech. Never count the stop tap.
    val gaps = mutableListOf<IntRange>()
    var last = start
    for (i in start until end) if (levels[i] >= threshold) {
        if (i - last >= 7 && (max(start, last-24)..last).count { voiced[it] != null } >= 4 &&
            (i until min(i+25, end)).count { voiced[it] != null } >= 4) gaps += last+1 until i
        last = i
    }
    val targetWord = target.trim().substringAfterLast(' ').trim { !it.isLetterOrDigit() }
    val stamp = transcript.words.firstOrNull { it.text.trim { c -> !c.isLetterOrDigit() }.equals(targetWord, true) }?.ms
    val gap = if (warning != null) null else if (stamp != null) {
        gaps.firstOrNull { it.first * 20 - stamp in 40..1100 }
    } else gaps.maxByOrNull { it.last - it.first }
    val ending = gap?.let { voiced.subList(max(0,it.first - 21), it.first).filterNotNull() }.orEmpty()
    val trend = if (ending.size >= 6) {
        val delta = 12 * log2(ending.takeLast(3).sorted()[1] / ending.take(3).sorted()[1])
        when {
            abs(delta) > 10 -> null
            delta < -1.25 -> "Falling"
            delta > 1.25 -> "Rising"
            else -> "Level"
        }
    } else null
    val range = if (warning == null) (12 * log2(tones[tones.size*9/10] / tones[tones.size/10])).roundToInt() else null
    val words = Regex("""[\p{L}\p{N}’']+""").findAll(transcript.text).count()
    val speed = if (words >= 3 && end-start >= 50 && warning == null) (words*3000.0/(end-start)).roundToInt() else null
    return Analysis(pcm.size / 16, levels, voiced,start*20,end*20,gap?.first?.times(20),gap?.count()?.times(20),
        trend,range,speed,transcript,warning)
}
