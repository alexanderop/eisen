package io.github.alexanderop.eisen.feature.progress

import kotlin.math.roundToInt

val competitionAges = listOf("18–24", "25–34", "35–44", "45–54", "55+")
val competitionWeights = listOf("<55", "55–<65", "65–<75", "75–<85", "85–<95", "95–<105", "105+")
fun competitionBand(kg: Double) = listOf(55, 65, 75, 85, 95, 105).count { kg >= it }

data class SquatRange(val benchKg: Double, val size: Int, val lower: Double, val upper: Double)

/** Offline, aggregate-only OpenIPF data. Each comparison uses the same lifters for all three lifts. */
class CompetitionSample internal constructor(
    val size: Int, private val bench: String, private val squat: String, private val deadlift: String,
    private val pairs: String,
) {
    // Count half the ties. Avoid treating tiny unit-conversion errors as a different performance.
    fun percentile(id: String, kg: Double): Int? {
        if (!kg.isFinite() || kg <= 0) return null
        val data = when (id) {
            "bench" -> bench
            "squat" -> squat
            "deadlift" -> deadlift
            else -> return null
        }
        var below = 0.0
        for (pair in data.split(' ')) {
            val value = pair.substringBefore(':').toDouble()
            if (value > kg + .005) break
            below += pair.substringAfter(':').toInt() * if (value < kg - .005) 1.0 else .5
        }
        return (100 * below / size).roundToInt()
    }

    fun squatRange(benchKg: Double): SquatRange? {
        if (!benchKg.isFinite() || benchKg <= 0) return null
        val step = (benchKg / 2.5).roundToInt()
        val match = pairs.split(' ').firstOrNull { it.startsWith("$step:") } ?: return null
        val fields = match.split(':')
        return SquatRange(step * 2.5, fields[1].toInt(), fields[2].toDouble(), fields[3].toDouble())
    }
}

fun competitionSample(key: String) = openIpf[key]
