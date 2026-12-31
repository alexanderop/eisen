package io.github.alexanderop.eisen.feature.habits

enum class HabitIdeaGroup { AUTOMATIC, HEALTH, MIND, CUT_DOWN, HOME }

enum class HabitUnit { TIMES, MINUTES, GLASSES, PAGES, CUPS, KILOMETRES }

/** A habit to start from. An amount comes with its unit, a source counts itself. Everything can be changed before it is added. */
enum class HabitIdea(
    val group: HabitIdeaGroup, val icon: HabitIcon, val color: HabitColor,
    val source: HabitSource = HabitSource.MANUAL, val avoid: Boolean = false,
    val target: Int? = null, val unit: HabitUnit? = null, val weeklyDays: Int? = null,
) {
    STRENGTH(HabitIdeaGroup.AUTOMATIC, HabitIcon.TRAINING, HabitColor.PURPLE, HabitSource.STRENGTH, weeklyDays = 3),
    PROTEIN(HabitIdeaGroup.AUTOMATIC, HabitIcon.EGG, HabitColor.ORANGE, HabitSource.PROTEIN),
    STEPS(HabitIdeaGroup.AUTOMATIC, HabitIcon.WALK, HabitColor.GREEN, HabitSource.STEPS),
    WORKOUT(HabitIdeaGroup.AUTOMATIC, HabitIcon.HEARTBEAT, HabitColor.RED, HabitSource.WORKOUT, weeklyDays = 4),
    CALORIES(HabitIdeaGroup.AUTOMATIC, HabitIcon.FOOD, HabitColor.TEAL, HabitSource.CALORIES, avoid = true),
    WATER(HabitIdeaGroup.HEALTH, HabitIcon.DROP, HabitColor.BLUE, target = 8, unit = HabitUnit.GLASSES),
    BEDTIME(HabitIdeaGroup.HEALTH, HabitIcon.MOON_STARS, HabitColor.PURPLE),
    STRETCH(HabitIdeaGroup.HEALTH, HabitIcon.PERSON_SIMPLE_TAI_CHI, HabitColor.PINK, target = 10, unit = HabitUnit.MINUTES),
    CREATINE(HabitIdeaGroup.HEALTH, HabitIcon.FLASK, HabitColor.TEAL),
    VITAMINS(HabitIdeaGroup.HEALTH, HabitIcon.PILL, HabitColor.YELLOW),
    COLD_SHOWER(HabitIdeaGroup.HEALTH, HabitIcon.SNOWFLAKE, HabitColor.BLUE),
    READ(HabitIdeaGroup.MIND, HabitIcon.BOOK, HabitColor.ORANGE, target = 10, unit = HabitUnit.PAGES),
    MEDITATE(HabitIdeaGroup.MIND, HabitIcon.FLOWER_LOTUS, HabitColor.PINK, target = 10, unit = HabitUnit.MINUTES),
    JOURNAL(HabitIdeaGroup.MIND, HabitIcon.NOTEBOOK, HabitColor.YELLOW),
    LANGUAGE(HabitIdeaGroup.MIND, HabitIcon.TRANSLATE, HabitColor.TEAL, target = 15, unit = HabitUnit.MINUTES),
    NO_ALCOHOL(HabitIdeaGroup.CUT_DOWN, HabitIcon.WINE, HabitColor.RED, avoid = true),
    NO_SMOKING(HabitIdeaGroup.CUT_DOWN, HabitIcon.CIGARETTE_SLASH, HabitColor.ORANGE, avoid = true),
    NO_SWEETS(HabitIdeaGroup.CUT_DOWN, HabitIcon.COOKIE, HabitColor.YELLOW, avoid = true),
    LESS_COFFEE(HabitIdeaGroup.CUT_DOWN, HabitIcon.COFFEE, HabitColor.ORANGE, avoid = true, target = 2, unit = HabitUnit.CUPS),
    TIDY(HabitIdeaGroup.HOME, HabitIcon.BROOM, HabitColor.GREEN),
    CALL_FAMILY(HabitIdeaGroup.HOME, HabitIcon.PHONE_CALL, HabitColor.PINK, weeklyDays = 1),
}

/** The words of an icon in one language. The first is its name. */
class HabitIconWords(rows: List<String>) {
    private val words: Map<String, List<String>> = rows.associate { row ->
        row.substringBefore(": ") to row.substringAfter(": ").split(", ")
    }

    fun label(icon: HabitIcon): String = words[icon.name]?.firstOrNull() ?: icon.name

    /** Every typed word has to be found somewhere, so "ice b" narrows "ice". */
    fun matches(icon: HabitIcon, query: String): Boolean {
        val all = words[icon.name].orEmpty().joinToString(" ").lowercase()
        return tokens(query).all { it in all }
    }

    /** The picture for a habit the lifter names. A star when no word fits. */
    fun guess(name: String): HabitIcon {
        val typed = tokens(name).filter { it !in FILLERS }
        fun score(icon: HabitIcon): Int {
            val known = words[icon.name].orEmpty().flatMap(::tokens)
            return typed.sumOf { word ->
                when {
                    word in known -> 3
                    word.length >= STEM && known.any { it.length >= STEM && (it.startsWith(word) || word.startsWith(it)) } -> 2
                    else -> 0
                }.toInt()
            }
        }
        return HabitIcon.entries.maxByOrNull(::score)?.takeIf { score(it) > 0 } ?: HabitIcon.STAR
    }

    private companion object {
        const val STEM = 4
        val FILLERS = setOf("a", "the", "my", "no", "not", "to", "in", "on", "at", "by", "of", "and", "for", "less", "more",
            "der", "die", "das", "ein", "eine", "kein", "keine", "nicht", "nichts", "und", "um", "im", "am", "zu", "mit", "mehr", "weniger")

        fun tokens(text: String) = text.lowercase().split(Regex("""[^\p{L}\p{N}]+""")).filter { it.isNotEmpty() }
    }
}
