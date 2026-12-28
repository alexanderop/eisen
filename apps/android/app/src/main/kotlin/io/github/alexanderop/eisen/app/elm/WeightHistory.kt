package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.food.bodyIn
import io.github.alexanderop.eisen.feature.food.bodyValue
import io.github.alexanderop.eisen.feature.food.round1
import java.time.LocalDate

/** The three numbers a weigh-in day has, in the unit of the settings. Every weight view names the one it shows. */
data class WeightReading(val scale: Double, val average: Double, val trend: Double)

enum class WeightSeries(val label: String, val short: String) {
    SCALE("Scale", "Scale"), AVERAGE("7-day average", "7-day avg"), TREND("Smoothed trend", "Trend");

    fun of(reading: WeightReading): Double = when (this) {
        SCALE -> reading.scale
        AVERAGE -> reading.average
        TREND -> reading.trend
    }
}

/** The series a weight card is about. The other two are its context. */
val ProgressCard.weightSeries: WeightSeries get() = if (key == "weight-trend") WeightSeries.TREND else WeightSeries.SCALE

/** At least the last [count] weigh-in days, or the selected history window. Six preceding readings preserve the first average. */
internal fun weightPoints(model: Model, count: Int, historyStart: LocalDate? = null): List<CardPoint> {
    val unit = model.settings.unit
    val all = trendToday(model).mapNotNull { day -> day.weight?.let { day to it } }
    val inRange = historyStart?.let { start -> all.count { it.first.day >= start.toString() } } ?: 0
    val shownCount = maxOf(count, inRange)
    val days = all.takeLast(shownCount + 6)
    val scale = days.map { (day, kg) -> CardPoint(LocalDate.parse(day.day), bodyValue(bodyIn(kg, unit))) }
    val averages = rollingWeights(scale)
    return days.mapIndexed { i, (day, kg) ->
        scale[i].copy(weight = WeightReading(bodyValue(bodyIn(kg, unit)), round1(averages[i]), round1(bodyIn(day.trend, unit))))
    }.takeLast(shownCount)
}

/** "Scale · −1.5 kg since Nov 3": one series against itself, never the scale against an average. */
fun ProgressCard.weightChange(from: CardPoint, to: CardPoint): String? {
    if (from.date == to.date) return null
    return change(from, to)?.let { "${weightSeries.short} · $it since ${from.label}" }
}
