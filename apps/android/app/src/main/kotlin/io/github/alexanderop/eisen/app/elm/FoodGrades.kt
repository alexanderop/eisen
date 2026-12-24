package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.feature.food.*
import java.time.LocalDate

enum class GradePeriod(val key: String, val title: String) {
    WEEK("7d", "7 days"), MONTH("30d", "30 days"), YEAR("12m", "12 months");

    fun start(end: LocalDate): LocalDate = when (this) {
        WEEK -> end.minusDays(6)
        MONTH -> end.minusDays(29)
        YEAR -> end.minusYears(1).plusDays(1)
    }
}

const val UNGRADED = "Ungraded"
val foodGrades = listOf("A", "B", "C", "D", "E", UNGRADED)

data class GradedFood(
    val key: String, val name: String, val food: Food?, val label: FoodLabel?,
    val days: Int, val lastDay: String, val kcal: Long, val icon: FoodIcon,
) {
    val grade = label?.grade ?: UNGRADED
    val frequency get() = "$name · ${counted(days, "day")}"
}

class GradeReport(val start: LocalDate, val end: LocalDate, val days: Int, val foods: List<GradedFood>) {
    val energy = foodGrades.associateWith { grade -> foods.sumOf { if (it.grade == grade) it.kcal else 0L } }
    val missingGrades = foods.mapNotNull { row -> row.food?.takeIf { row.label.needsGrade() } }
    val total = energy.values.sum()
    val ungraded = energy.getValue(UNGRADED)
    fun share(kcal: Long): String {
        if (total == 0L) return "—"
        val percent = kcal * 100.0 / total
        return when {
            kcal > 0 && percent < .1 -> "<0.1%"
            kcal < total && percent > 99.9 -> ">99.9%"
            else -> "${formatNumber(round1(percent))}%"
        }
    }

    fun ranked(grade: String?, calories: Boolean): List<GradedFood> {
        val matches = if (grade == null) foods else foods.filter { it.grade == grade }
        return if (calories) matches.sortedByDescending { it.kcal } else matches
    }
}

/** Diary dates and saved calories are historical. The label is the one currently available on this phone. */
internal fun gradeReport(model: Model, end: LocalDate, period: GradePeriod): GradeReport {
    val start = period.start(end)
    val range = start.toString()..end.toString()
    val log = model.state.foodLog.filter { it.day in range }
    val recent = compareBy<FoodEntry> { it.day }.thenBy { it.at }
    val rows = log.groupBy { entry ->
        entry.foodId?.takeIf { it.isNotBlank() }?.let { "food:$it" } ?: "entry:${entry.id}"
    }.map { (key, entries) ->
        val last = entries.maxWith(recent)
        val food = last.foodId?.let { knownFood(model, it) }
        val label = food?.let { labelFor(it, model.foodLabels, null) }
        GradedFood(key, last.name, food, label, entries.distinctBy { it.day }.size, last.day,
            entries.sumOf { it.kcal.toLong() }, iconOfEntry(last, food))
    }.sortedWith(compareByDescending<GradedFood> { it.days }.thenByDescending { it.lastDay }
        .thenBy { it.name.lowercase() }.thenBy { it.key })
    return GradeReport(start, end, log.distinctBy { it.day }.size, rows)
}

const val GRADE_OVERVIEW = "food-grades"
fun frequentGradeKey(grade: String, period: GradePeriod) = "frequent-grade:$grade:${period.key}"

class GradeInsight(val grade: String?, val period: GradePeriod, source: Lazy<GradeReport>) : TrainingInsight {
    val report by source
    override val subject = grade?.let { "Grade $it · ${period.title}" }
    val matches by lazy { report.ranked(grade, false) }
    override val headline get() = when {
        report.days == 0 -> "Log food"
        grade != null -> matches.firstOrNull()?.frequency ?: "No grade $grade foods"
        report.total == 0L -> "No calories logged"
        report.total == report.ungraded -> "All calories ungraded"
        else -> "${report.share(report.energy.getValue("A") + report.energy.getValue("B"))} of kcal from A or B"
    }
}

internal fun gradeCards(model: Model, today: LocalDate): List<ProgressCard> = buildList {
    // All five variants share a period. Avoid reading a year of labels until someone opens it.
    val reports = GradePeriod.entries.associateWith { lazy { gradeReport(model, today, it) } }
    val month = GradePeriod.MONTH
    add(ProgressCard(GRADE_OVERVIEW, "Food grades", CardGroup.FOOD, "",
        "Share of logged calories by Eisen grade over 30 days", emptyList(),
        insight = GradeInsight(null, month, reports.getValue(month))))
    for (period in listOf(month, GradePeriod.WEEK, GradePeriod.YEAR)) {
        for (grade in foodGrades.filterNot { it == UNGRADED }) {
            add(ProgressCard(frequentGradeKey(grade, period), "Frequent foods", CardGroup.FOOD, "",
                "Most days logged for a food grade and period", emptyList(),
                insight = GradeInsight(grade, period, reports.getValue(period))))
        }
    }
}
