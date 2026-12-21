package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.food.knownProtein
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.feature.food.round1
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodIcon
import java.time.LocalDate

enum class Nutrient(val key: String, val label: String, val title: String, val unit: String) {
    CALORIES("calorie-sources", "Calories", "Calorie sources", "kcal"),
    PROTEIN("protein-sources", "Protein", "Protein sources", "g"),
    CARBS("carb-sources", "Carbs", "Carb sources", "g"),
    FAT("fat-sources", "Fat", "Fat sources", "g");

    fun value(entry: FoodEntry): Double? = when (this) {
        CALORIES -> entry.kcal.toDouble()
        PROTEIN -> entry.knownProtein
        CARBS -> entry.carbs
        FAT -> entry.fat
    }

    fun amount(value: Double) = if (value > 0 && value < .05) "<0.1 $unit" else "${formatNumber(round1(value))} $unit"
}

class NutrientSources(
    val nutrient: Nutrient, val mix: CardMix, val logged: Int, val missing: Int,
    private val icons: Map<String, FoodIcon>,
) {
    val percentages = mix.percentagesFor(mix.parts)
    fun share(index: Int) = if (percentages[index] == 0) "<1%" else "${percentages[index]}%"
    fun icon(part: Slice) = icons.getValue(part.label.trim().lowercase())

    fun breakdown(part: Slice) = mix.daily.mapNotNull { (date, items) ->
        val amount = items.filter { it.label.trim().lowercase() == part.label.trim().lowercase() }.sumOf { it.value }
        if (amount > 0) date to amount else null
    }
}

/** Filter once for all four cards. The diary date, including backdated entries, owns the window. */
class SourceWindow(model: Model, end: LocalDate, days: Int) {
    private val dates = List(days) { end.minusDays(days - 1L - it) }
    private val range = dates.first().toString()..end.toString()
    private val entries = model.state.foodLog.filter { it.day in range }.groupBy { it.day }
    private val icons = entries.values.flatten().associateBy { it.name.trim().lowercase() }
        .mapValues { entryIcon(model, it.value) }

    fun sources(nutrient: Nutrient): NutrientSources {
        var missing = 0
        val daily = dates.map { date ->
            date to entries[date.toString()].orEmpty().mapNotNull { entry ->
                val value = nutrient.value(entry)
                if (value == null) missing++
                value?.let { Slice(entry.name, it) }
            }
        }
        val mix = CardMix(dates.size, daily.flatMap { it.second }, daily)
        return NutrientSources(nutrient, mix, entries.size, missing, icons)
    }
}
