package io.github.alexanderop.eisen.app.elm

/** The same filters and search for the full page and for the smaller progress-only picker. */
internal enum class CardShelf(val label: String) {
    ALL("All"), TODAY("Today"), CHARTS("Charts"), TRAINING("Strength"), LIFTS("Exercises"),
    ACTIVITY("Activity"), BODY("Body"), FOOD("Nutrition");

    fun includes(card: ProgressCard) = when (this) {
        ALL -> true
        TODAY -> false
        CHARTS -> card.insight == null || card.insight is WorkoutDuration || card.insight is MaxHistory
        TRAINING -> card.group == CardGroup.TRAINING || card.group == CardGroup.VOLUME
        LIFTS -> card.group == CardGroup.LIFTS
        ACTIVITY -> card.group == CardGroup.ACTIVITY
        BODY -> card.group == CardGroup.WEIGHT
        FOOD -> card.group == CardGroup.FOOD
    }
}

internal data class CardChoice(val card: ProgressCard, val chooseSubject: Boolean = false)
internal data class CardCatalog(val sections: List<TodaySection>, val groups: Map<CardGroup, List<CardChoice>>)

internal fun ProgressCards.catalog(
    search: String, shelf: CardShelf, includeSections: Boolean, family: ProgressCard? = null,
): CardCatalog {
    val words = search.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter(String::isNotEmpty)
    fun matches(text: String): Boolean {
        val lower = text.lowercase()
        return words.all { it in lower }
    }
    val sections = if (includeSections && family == null && (shelf == CardShelf.ALL || shelf == CardShelf.TODAY)) {
        TodaySection.entries.filter { matches("${it.title} ${it.detail}") }
    } else emptyList()
    val choices = buildList {
        for (card in if (family == null) options else listOf(family)) {
            if (!shelf.includes(card)) continue
            val aliases = when (card.family) {
                "weight", "weight-trend" -> "scale weigh in"
                "protein", "carbs", "fat" -> "nutrition macros"
                "energy" -> "nutrition kcal"
                "calorie-sources", "protein-sources", "carb-sources", "fat-sources" -> "nutrient sources foods"
                "top-foods" -> "top five favorites favourites frequent"
                "strength-profile" -> "progress comparison balance percentile standards powerlifting"
                "muscle-sets" -> "heat map heatmap anatomy effort target weekly"
                "big-three" -> "benchmarks big 3 personal bests"
                "1rm" -> "1 rm one rep maximum e1rm"
                "rep-records" -> "personal bests pr"
                "rir" -> "rir effort"
                "sessions" -> "workouts"
                "duration", "time" -> "minutes"
                "steps" -> "walking"
                "norwegian" -> "cardio intervals vo2max heart rate zone 4x4"
                else -> ""
            }
            val description = "${card.title} ${card.group.label} ${card.description} $aliases"
            val variants = variants(card)
            if (family == null && matches(description)) {
                add(CardChoice(card, variants.size > 1))
            } else {
                // A query such as "bench goal" goes straight to the matching exercise.
                for (variant in variants) {
                    val subject = variant.insight?.subject ?: continue
                    if (matches("$description $subject")) add(CardChoice(variant))
                }
            }
        }
    }
    return CardCatalog(sections, choices.groupBy { it.card.group })
}
