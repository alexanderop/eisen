package io.github.alexanderop.eisen.feature.food

import java.math.BigDecimal
import java.math.RoundingMode

enum class LabelSource { USDA, OFF, REVIEWED, EXCLUDED }

// Independent evidence flags; they never override the nutrient score.
enum class LabelContext { HIGH_POLYOLS, SWEETENERS, ULTRA_PROCESSED, COLLAGEN_OR_GELATIN }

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
    val polyols: Double? = null,
    val sweeteners: Boolean? = null,
    val collagenOrGelatin: Boolean? = null,
    val scoreInputs: ScoreInputs? = null,
    val offScore: NutritionScore? = null,
) {
    val nutrientNames get() = listOf("Sugars", "Saturated fat", "Salt")
    val values get() = listOf(sugars, saturates, salt)
    val context: List<LabelContext> get() = buildList {
        if (source != LabelSource.EXCLUDED) {
            if (polyols != null && polyols > 10.0 && polyols <= 100.0) add(LabelContext.HIGH_POLYOLS)
            if (sweeteners == true) add(LabelContext.SWEETENERS)
            if (processing == 4) add(LabelContext.ULTRA_PROCESSED)
            if (collagenOrGelatin == true) add(LabelContext.COLLAGEN_OR_GELATIN)
        }
    }

    val nutritionScore: NutritionScore? get() = if (source == LabelSource.EXCLUDED) null
        else offScore ?: scoreInputs?.let { calculateNutritionScore(this, it) }
    val points: Int? get() = nutritionScore?.points
    val grade: String? get() = nutritionScore?.grade
    val scoreCategory: ScoreCategory? get() = scoreInputs?.category

}

internal fun labelNumber(value: Double): String {
    val exact = BigDecimal.valueOf(value)
    val rounded = exact.setScale(3, RoundingMode.HALF_UP).stripTrailingZeros()
    val shown = rounded.toPlainString()
    return if (rounded.compareTo(exact) == 0) shown else "≈$shown"
}

internal fun parseLabels(text: String): Map<String, FoodLabel> = buildMap {
    for (line in text.lineSequence()) {
        val fields = line.split('\t')
        if (fields.size !in 8..22 || line.startsWith('#')) continue
        val source = LabelSource.entries.firstOrNull { it.name.equals(fields[7], ignoreCase = true) } ?: continue
        val unit = FoodUnit.entries.firstOrNull { it.label == fields[1] } ?: continue
        fun grams(i: Int) = fields.getOrNull(i)?.toDoubleOrNull()?.takeIf { it in 0.0..100.0 }
        fun count(i: Int) = fields.getOrNull(i)?.toIntOrNull()?.takeIf { it >= 0 }
        fun flag(i: Int) = when (fields.getOrNull(i)) { "1" -> true; "0" -> false; else -> null }
        fun number(i: Int, max: Double) = fields.getOrNull(i)?.toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.0..max }
        val category = ScoreCategory.entries.firstOrNull { it.name == fields.getOrNull(12) }
        val scoreInputs = category?.let { ScoreInputs(it, number(13, 4000.0), grams(14), grams(15), grams(16), grams(17), flag(18), grams(21).takeIf { source == LabelSource.REVIEWED }) }
        val offScore = fields.getOrNull(19)?.takeIf { it in listOf("A", "B", "C", "D", "E") }?.let { grade ->
            val points = fields.getOrNull(20)?.toIntOrNull()?.takeIf { it in -17..55 }
            if (source == LabelSource.OFF && category != null && points != null && grade == nutritionGrade(category, points))
                NutritionScore(grade, points, fromOff = true, estimated = true) else null
        }
        put(fields[0], FoodLabel(unit, grams(2), grams(3), grams(4), source, count(5), count(6),
            processing = count(11)?.takeIf { it in 1..4 }, polyols = grams(8),
            sweeteners = flag(9), collagenOrGelatin = flag(10), scoreInputs = scoreInputs, offScore = offScore))
    }
}

internal fun labelFor(food: Food, labels: Map<String, FoodLabel>, details: String?): FoodLabel? {
    if (food.source == FoodSource.PLAIN) return labels[food.id]
    if (food.source != FoodSource.SCANNED) return null
    val code = food.barcode ?: return null
    val stored = labels[code]
    val current = productLabel(food, details ?: food.offProductJson, stored?.unit ?: food.unit) ?: return stored
    // Keep a single source for every scoring input. Never combine partial labels from different recipes.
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
    )
}

internal fun FoodLabel?.needsGrade() = this?.grade == null && this?.source != LabelSource.EXCLUDED

internal fun gradeRequests(foods: List<Food>, barcode: Boolean, note: String): List<String> =
    requestPages("Eisen missing grade requests · v1", foods) { food ->
        scoreDetails(food, null, barcode, if (foods.size == 1) note else "")
    }

internal fun scoreRequest(food: Food, label: FoodLabel?, barcode: Boolean, note: String): String =
    "Eisen label review · v3\n" + scoreDetails(food, label, barcode, note)

private fun scoreDetails(food: Food, label: FoodLabel?, barcode: Boolean, note: String): String {
    val text = buildString {
        appendLine(listOf(food.brand, food.name).filter { it.isNotBlank() }.joinToString(" · "))
        if (food.source == FoodSource.PLAIN) appendLine("FoodData Central ID: ${food.id.removePrefix("fdc:")}")
        if (barcode && food.barcode != null) appendLine("Barcode: ${food.barcode}")
        appendLine("Eisen grade: ${label?.grade ?: "unavailable"}")
        if (label != null && label.source != LabelSource.EXCLUDED) {
            appendLine("Per 100 ${label.unit.label}: sugars ${label.sugars?.let(::labelNumber) ?: "unknown"} g, saturated fat ${label.saturates?.let(::labelNumber) ?: "unknown"} g, salt ${label.salt?.let(::labelNumber) ?: "unknown"} g, polyols ${label.polyols?.let(::labelNumber) ?: "unknown"} g")
            appendLine("Nutri-Score 2023 method: ${label.scoreCategory ?: "unknown category"}; points ${label.points ?: "unknown"}")
            label.scoreInputs?.let { inputs ->
                fun shown(value: Double?) = value?.let(::labelNumber) ?: "unknown"
                val fibre = inputs.fibre?.let { "${labelNumber(it)} g" } ?: inputs.fibreUpperBound?.let { "≤${labelNumber(it)} g (reviewed upper bound)" } ?: "unknown"
                appendLine("Energy ${shown(inputs.energyKj)} kJ; total fat ${shown(inputs.fat)} g; protein ${shown(inputs.protein)} g; fibre $fibre; fruit/vegetable/legume share ${shown(inputs.fruitVegLegumes)}%")
            }
            appendLine("Context: ${label.context.joinToString { it.name.lowercase() }.ifEmpty { "none detected" }}; NOVA ${label.processing ?: "unknown"}")
        }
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
