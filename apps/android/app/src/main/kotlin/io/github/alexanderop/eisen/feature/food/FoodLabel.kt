package io.github.alexanderop.eisen.feature.food

import java.math.BigDecimal
import java.math.RoundingMode

enum class LabelSource { USDA, OFF, REVIEWED, EXCLUDED }

data class FoodLabel(
    val unit: FoodUnit,
    val sugars: Double?,
    val saturates: Double?,
    val salt: Double?,
    val source: LabelSource,
    val ingredients: Int? = null,
    val additives: Int? = null,
    val ingredientText: String? = null,
    val processing: Int? = null,
) {
    val bands get() = if (unit == FoodUnit.ML) drinkBands else foodBands
    val values get() = listOf(sugars, saturates, salt)
    val points: Int? get() {
        if (source == LabelSource.EXCLUDED) return null
        var total = 0
        for ((band, value) in bands.zip(values)) total += band.points(value ?: return null)
        return total
    }

    val grade: String? get() = when (points) {
        null -> null
        0 -> "A"
        1 -> "B"
        2, 3 -> "C"
        4, 5 -> "D"
        else -> "E"
    }
}

data class LabelBand(val name: String, val low: Double, val high: Double) {
    fun points(value: Double) = when {
        value <= low -> 0
        value > high -> 4
        else -> 1
    }
}

// UK front-of-pack concentration thresholds. The weights and letters are Eisen's.
private val foodBands = listOf(LabelBand("Sugars", 5.0, 22.5), LabelBand("Saturated fat", 1.5, 5.0), LabelBand("Salt", 0.3, 1.5))
private val drinkBands = listOf(LabelBand("Sugars", 2.5, 11.25), LabelBand("Saturated fat", 0.75, 2.5), LabelBand("Salt", 0.3, 0.75))

internal fun labelNumber(value: Double): String {
    val exact = BigDecimal.valueOf(value)
    val rounded = exact.setScale(3, RoundingMode.HALF_UP).stripTrailingZeros()
    val shown = rounded.toPlainString()
    return if (rounded.compareTo(exact) == 0) shown else "≈$shown"
}

internal fun parseLabels(text: String): Map<String, FoodLabel> = buildMap {
    for (line in text.lineSequence()) {
        val fields = line.split('\t')
        if (fields.size != 8 || line.startsWith('#')) continue
        val source = LabelSource.entries.firstOrNull { it.name.equals(fields[7], ignoreCase = true) } ?: continue
        val unit = FoodUnit.entries.firstOrNull { it.label == fields[1] } ?: continue
        fun grams(i: Int) = fields[i].toDoubleOrNull()?.takeIf { it in 0.0..100.0 }
        fun count(i: Int) = fields[i].toIntOrNull()?.takeIf { it >= 0 }
        put(fields[0], FoodLabel(unit, grams(2), grams(3), grams(4), source, count(5), count(6)))
    }
}

internal fun labelFor(food: Food, labels: Map<String, FoodLabel>, details: String?): FoodLabel? {
    if (food.source == FoodSource.PLAIN) return labels[food.id]
    if (food.source != FoodSource.SCANNED) return null
    val code = food.barcode ?: return null
    val stored = labels[code]
    val current = productLabel(food, details ?: food.offProductJson, stored?.unit ?: food.unit) ?: return stored
    // Keep a single source for the three values. Never combine partial labels from different recipes.
    val base = when {
        stored == null -> current
        stored.source == LabelSource.REVIEWED || stored.source == LabelSource.EXCLUDED -> stored
        current.source == LabelSource.EXCLUDED -> current
        current.values.all { it == null } -> stored
        else -> current
    }
    return base.copy(
        ingredients = current.ingredients ?: base.ingredients,
        additives = current.additives ?: base.additives,
        ingredientText = current.ingredientText,
        processing = current.processing,
    )
}

internal fun FoodLabel?.needsGrade() = this?.grade == null && this?.source != LabelSource.EXCLUDED

internal fun gradeRequests(foods: List<Food>, barcode: Boolean, note: String): List<String> =
    requestPages("Eisen missing grade requests · v1", foods) { food ->
        scoreDetails(food, null, barcode, if (foods.size == 1) note else "")
    }

internal fun scoreRequest(food: Food, label: FoodLabel?, barcode: Boolean, note: String): String =
    "Eisen label review · v1\n" + scoreDetails(food, label, barcode, note)

private fun scoreDetails(food: Food, label: FoodLabel?, barcode: Boolean, note: String): String {
    val text = buildString {
        appendLine(listOf(food.brand, food.name).filter { it.isNotBlank() }.joinToString(" · "))
        if (food.source == FoodSource.PLAIN) appendLine("FoodData Central ID: ${food.id.removePrefix("fdc:")}")
        if (barcode && food.barcode != null) appendLine("Barcode: ${food.barcode}")
        appendLine("Three-nutrient grade: ${label?.grade ?: "unavailable"}")
        if (note.isNotBlank()) appendLine(note.trim().take(160))
    }.trim()
    return if (!barcode && !food.barcode.isNullOrBlank()) text.replace(food.barcode, "") else text
}

internal fun macroShares(food: Food, knownProtein: Boolean): List<Double>? {
    if (!knownProtein) return null
    val calories = listOf(food.protein * 4, (food.carbs ?: return null) * 4, (food.fat ?: return null) * 9)
    val sum = calories.sum()
    return if (sum > 0) calories.map { it / sum } else null
}
