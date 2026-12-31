package io.github.alexanderop.eisen.feature.habits

import java.time.LocalDate
import kotlinx.serialization.Serializable

@Serializable
enum class HabitSource { MANUAL, PROTEIN, CALORIES, STEPS, STRENGTH, WORKOUT }
@Serializable
enum class HabitKind { CHECK, COUNT, MEASURE }
@Serializable
enum class HabitDirection { BUILD, AVOID }
@Serializable
enum class HabitColor { PURPLE, BLUE, GREEN, ORANGE, RED, TEAL, YELLOW, PINK }
/** How the Habits screen lists the day. The lifter picks one there. */
@Serializable
enum class HabitLayout { ROWS, TILES, HISTORY }

const val MAX_HABITS = 100
const val MAX_HABIT_VALUE = 1_000_000.0

/** A change takes effect on its date, rather than rewriting the target or weekdays of past days.
 * A flexible weekly goal counts successful days, once per date, not multiple taps on a checkbox. */
@Serializable
data class HabitRule(
    val from: String,
    val source: HabitSource = HabitSource.MANUAL,
    val kind: HabitKind = HabitKind.CHECK,
    val direction: HabitDirection = HabitDirection.BUILD,
    val target: Double = 1.0,
    val unit: String = "",
    val weekdays: Set<Int> = (1..7).toSet(),
    val weeklyDays: Int? = null,
    val paused: Boolean = false,
)

@Serializable
data class Habit(
    val id: String,
    val name: String,
    val rules: List<HabitRule>,
    val description: String = "",
    val color: HabitColor = HabitColor.PURPLE,
    val icon: HabitIcon = HabitIcon.CHECK,
    val reminderMinute: Int? = null,
    /** Explicit observations only. An absent observation is not a zero or an avoided behaviour. */
    val entries: Map<String, Double> = emptyMap(),
)

fun habitDate(day: String): LocalDate? = if (day.length == 10 && day >= "1900-01-01")
    runCatching { LocalDate.parse(day) }.getOrNull() else null

fun Habit.ruleOn(day: String): HabitRule? = rules.lastOrNull { it.from <= day }

fun HabitRule.due(day: LocalDate): Boolean = !paused && (weeklyDays != null || day.dayOfWeek.value in weekdays)

fun HabitRule.validValue(value: Double): Boolean = value.isFinite() && value in 0.0..MAX_HABIT_VALUE &&
    when (kind) {
        HabitKind.CHECK -> value == 0.0 || value == 1.0
        HabitKind.COUNT -> value % 1.0 == 0.0
        HabitKind.MEASURE -> true
    }

/** What one tap on a counter adds. Bigger goals move faster; the day in the habit's page takes any number. */
fun HabitRule.step(): Double = when {
    target >= 1_000 -> 500.0
    target >= 200 -> 50.0
    target >= 100 -> 10.0
    target >= 10 && target % 5.0 == 0.0 -> 5.0
    else -> 1.0
}

fun HabitRule.validated(): HabitRule? {
    if (habitDate(from) == null || !target.isFinite() || target !in 0.0..MAX_HABIT_VALUE ||
        weekdays.isEmpty() || weekdays.any { it !in 1..7 } || (weeklyDays != null && weeklyDays !in 1..7)) return null
    if (kind == HabitKind.COUNT && target % 1.0 != 0.0) return null
    if (kind != HabitKind.CHECK && direction == HabitDirection.BUILD && target <= 0.0) return null
    if (source != HabitSource.MANUAL && (kind != HabitKind.MEASURE ||
        direction != (if (source == HabitSource.CALORIES) HabitDirection.AVOID else HabitDirection.BUILD))) return null
    return copy(target = if (kind == HabitKind.CHECK) 1.0 else target, unit = unit.trim().take(24))
}

fun Habit.validated(): Habit? {
    val label = name.trim().take(80)
    if (id.isBlank() || id.length > 128 || label.isBlank()) return null
    val versions = rules.mapNotNull { it.validated() }.distinctBy { it.from }.sortedBy { it.from }
    if (versions.isEmpty()) return null
    val result = copy(name = label, description = description.trim().take(240), rules = versions,
        reminderMinute = reminderMinute?.takeIf { it in 0..1439 })
    return result.copy(entries = entries.filter { (day, value) ->
        val rule = result.ruleOn(day)
        habitDate(day) != null && rule?.source == HabitSource.MANUAL && rule.validValue(value)
    })
}

enum class HabitStatus { NOT_DUE, OPEN, COMPLETE, MISSED, IN_PROGRESS }
data class HabitDay(val status: HabitStatus, val value: Double? = null)

/** Check values represent whether the named behaviour happened. Avoid means explicit "no". */
fun habitDay(rule: HabitRule?, day: LocalDate, today: LocalDate, value: Double?): HabitDay {
    if (rule == null || !rule.due(day) || day > today) return HabitDay(HabitStatus.NOT_DUE)
    if (value == null) return HabitDay(HabitStatus.OPEN)
    // An under-budget total is only provisional today; future food can still change it.
    if (rule.source == HabitSource.CALORIES && day == today) return HabitDay(HabitStatus.IN_PROGRESS, value)
    val hit = when (rule.kind) {
        HabitKind.CHECK -> if (rule.direction == HabitDirection.BUILD) value == 1.0 else value == 0.0
        else -> if (rule.direction == HabitDirection.BUILD) value >= rule.target else value <= rule.target
    }
    return HabitDay(if (hit) HabitStatus.COMPLETE else if (day == today && rule.kind != HabitKind.CHECK)
        HabitStatus.IN_PROGRESS else HabitStatus.MISSED, value)
}
