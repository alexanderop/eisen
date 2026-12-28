package io.github.alexanderop.eisen.feature.food

/** Santé publique France, updated algorithm (2023), tables 5–10 and p. 32.
 * Numerical facts, not the registered Nutri-Score graphic. All inputs share one basis. */
enum class ScoreCategory { FOOD, CHEESE, RED_MEAT, FAT_NUT_SEED, BEVERAGE, WATER }

data class ScoreInputs(
    val category: ScoreCategory,
    val energyKj: Double?,
    val fat: Double?,
    val protein: Double?,
    val fibre: Double?,
    val fruitVegLegumes: Double?,
    val nonNutritiveSweetener: Boolean? = null,
    // Optional evidence-based upper bound, not an actual fibre measurement.
    val fibreUpperBound: Double? = null,
)

data class NutritionScore(val grade: String, val points: Int?, val fromOff: Boolean = false, val estimated: Boolean = false)

internal fun nutritionGrade(category: ScoreCategory, points: Int): String = when (category) {
    ScoreCategory.WATER -> "A"
    ScoreCategory.BEVERAGE -> when { points <= 2 -> "B"; points <= 6 -> "C"; points <= 9 -> "D"; else -> "E" }
    else -> when {
        points <= (if (category == ScoreCategory.FAT_NUT_SEED) -6 else 0) -> "A"
        points <= 2 -> "B"
        points <= 10 -> "C"
        points <= 18 -> "D"
        else -> "E"
    }
}

private fun Double?.valid(max: Double = 100.0): Double? = this?.takeIf { it.isFinite() && it in 0.0..max }
private fun above(value: Double, vararg thresholds: Double) = thresholds.count { value > it }
private fun rangePoints(value: Double?, cap: Int, points: (Double) -> Int): IntRange =
    value.valid()?.let { points(it)..points(it) } ?: 0..cap

internal fun calculateNutritionScore(label: FoodLabel, inputs: ScoreInputs): NutritionScore? {
    val category = inputs.category
    if (category == ScoreCategory.WATER) return NutritionScore("A", null)
    val sugar = label.sugars.valid() ?: return null
    val saturated = label.saturates.valid() ?: return null
    val salt = label.salt.valid() ?: return null
    val beverage = category == ScoreCategory.BEVERAGE
    val fats = category == ScoreCategory.FAT_NUT_SEED
    val energy = if (fats) saturated * 37 else inputs.energyKj.valid(4000.0) ?: return null
    val energyPoints = when {
        beverage -> above(energy, 30.0, 90.0, 150.0, 210.0, 240.0, 270.0, 300.0, 330.0, 360.0, 390.0)
        fats -> (1..10).count { energy > 120 * it }
        else -> (1..10).count { energy > 335 * it }
    }
    val sugarPoints = if (beverage) above(sugar, 0.5, 2.0, 3.5, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0, 11.0)
        else above(sugar, 3.4, 6.8, 10.0, 14.0, 17.0, 20.0, 24.0, 27.0, 31.0, 34.0, 37.0, 41.0, 44.0, 48.0, 51.0)
    val saturatedPoints = if (fats) {
        val fat = inputs.fat.valid()?.takeIf { it > 0 && it >= saturated } ?: return null
        val ratio = 100 * saturated / fat
        (0..9).count { ratio >= 10 + 6 * it }
    } else (1..10).count { saturated > it }
    val saltPoints = (1..20).count { salt > it / 5.0 }
    val nns = if (beverage) when (inputs.nonNutritiveSweetener) { true -> 4..4; false -> 0..0; null -> 0..4 } else 0..0
    val negative = energyPoints + sugarPoints + saturatedPoints + saltPoints
    val cap = if (category == ScoreCategory.RED_MEAT) 2 else 7
    val proteins = rangePoints(inputs.protein, cap) { p -> minOf(cap, if (beverage)
        above(p, 1.2, 1.5, 1.8, 2.1, 2.4, 2.7, 3.0) else above(p, 2.4, 4.8, 7.2, 9.6, 12.0, 14.0, 17.0)) }
    val fibrePoints = { amount: Double -> above(amount, 3.0, 4.1, 5.2, 6.3, 7.4) }
    val fibre = rangePoints(inputs.fibre, inputs.fibreUpperBound.valid()?.let(fibrePoints) ?: 5, fibrePoints)
    val fvl = rangePoints(inputs.fruitVegLegumes, if (beverage) 6 else 5) {
        when { it > 80 -> if (beverage) 6 else 5; it > 60 -> if (beverage) 4 else 2; it > 40 -> if (beverage) 2 else 1; else -> 0 }
    }
    // Never equate missing positive components with zero. Bound them; a letter is safe only when
    // both worst and best possible scores give the same letter. Exact points require exact inputs.
    val minNegative = negative + nns.first
    val maxNegative = negative + nns.last
    fun proteinAllowed(n: Int) = beverage || category == ScoreCategory.CHEESE || n < (if (fats) 7 else 11)
    val best = minNegative - fibre.last - fvl.last - (if (proteinAllowed(minNegative)) proteins.last else 0)
    val worst = maxNegative - fibre.first - fvl.first - (if (proteinAllowed(maxNegative)) proteins.first else 0)
    val grade = nutritionGrade(category, best)
    if (grade != nutritionGrade(category, worst)) return null
    return NutritionScore(grade, best.takeIf { it == worst })
}
