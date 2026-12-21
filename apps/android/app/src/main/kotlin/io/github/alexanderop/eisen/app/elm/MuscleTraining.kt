package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.*

enum class MusclePeriod(val label: String, val days: Long, val title: String) {
    WEEK("7 days", 7, "Last 7 days"),
    MONTH("30 days", 30, "Last 30 days"),
    YEAR("1 year", 365, "Last year");

    // Compare the selected window with the four full weeks immediately before it.
    val baselineDays = days until days + 28
}

data class MuscleTraining(
    private val period: MusclePeriod,
    val muscle: Muscle, val direct: Int, val assisting: Int, val rated: Int, val hard: Int,
    val ago: Long?, val usual: Double?, val target: Int?, val sources: List<String>,
    val lifts: List<LiftTrend>, val next: String?, val observation: String?,
) {
    val sets get() = direct + assisting * .5
    val weeklySets get() = sets * 7 / period.days
    private fun setAmount(value: Double) = if (value == 1.0) "1 set" else formatNumber(value) + " sets"
    val amount get() = setAmount(sets)
    val weeklyAmount get() = setAmount(weeklySets) + "/week"
    val reference get() = target?.toDouble() ?: usual
    val recency get() = MuscleWork(muscle.label, direct, ago).recency
    val effort get() = if (rated == 0) "No ratings" else "$hard of $rated rated at 0–2 RIR"
    val baseline get() = when {
        target != null -> "Target · $target/week"
        usual != null -> "Usual · ${formatNumber(usual)}/week"
        else -> "No baseline yet"
    }
    val ratio get() = reference?.let { (weeklySets / it).toFloat() }
}

enum class MapMode(val label: String) {
    USUAL("Vs usual"), EFFORT("Effort"), RECENT("Last trained"), SETS("Sets");

    fun heat(row: MuscleTraining, report: MuscleReport): Float? = when (this) {
        USUAL -> row.ratio
        EFFORT -> if (row.rated == 0) null else row.hard.toFloat() / report.hardScale
        RECENT -> row.ago?.let { (1f - it.toFloat() / report.period.days).coerceAtLeast(0f) }
        SETS -> (row.sets / report.largest.coerceAtLeast(1.0)).toFloat()
    }?.coerceIn(0f, 1f)
}

data class MuscleReport(val period: MusclePeriod, val rows: List<MuscleTraining>, private val today: Long) {
    /** "Sun, Nov 22" for a gap in days. Null when the muscle was never trained. */
    fun date(daysAgo: Long?): String? = daysAgo?.let { planDayLabel(today - it) }

    val defaultMode = if (rows.any { it.reference != null }) MapMode.USUAL else MapMode.SETS
    val largest = rows.maxOfOrNull { it.sets } ?: 0.0
    // Longer periods can put every trained muscle past the original six-set scale.
    val hardScale = maxOf(6, rows.maxOfOrNull { it.hard } ?: 0)
    fun heat(mode: MapMode) = rows.associate { it.muscle.label to mode.heat(it, this) }
    val gap = rows.filter { (it.ratio ?: 1f) < 1 }.minByOrNull { it.ratio ?: 1f }
    val note get() = gap?.let { "${it.muscle.label} · ${it.weeklyAmount} · ${it.baseline}" }
        ?: rows.firstNotNullOfOrNull { it.observation }
}

internal class MuscleHistory(private val today: Long, private val period: MusclePeriod) {
    private class Work {
        var direct = 0
        var assisting = 0
        var prior = 0.0
        var rated = 0
        var hard = 0
        var ago: Long? = null
        var month = 0
        var previousMonth = 0
        val sources = mutableMapOf<String, Int>()
    }
    private val rows = Muscle.entries.associateWith { Work() }
    private var oldest = 0L

    fun record(exercise: Exercise?, day: Long, sets: Int, ratings: List<Int> = emptyList()) {
        val use = exercise?.let { muscleUse(it.id) } ?: return
        val ago = today - day
        if (sets == 0 || ago < 0) return
        oldest = maxOf(oldest, ago)
        fun credit(muscle: Muscle, direct: Boolean) {
            val row = rows.getValue(muscle)
            row.ago = minOf(row.ago ?: ago, ago)
            if (direct) when (ago) {
                in 0L..27L -> row.month += sets
                in 28L..55L -> row.previousMonth += sets
            }
            if (ago in period.baselineDays) row.prior += sets * (if (direct) 1.0 else .5)
            if (ago >= period.days) return
            val key = exercise.name + if (direct) "" else " (assisting)"
            row.sources[key] = (row.sources[key] ?: 0) + sets
            if (direct) {
                row.direct += sets
                row.rated += ratings.size
                row.hard += ratings.count { it <= 2 }
            } else row.assisting += sets
        }
        credit(use.primary, true)
        use.assisting.forEach { credit(it, false) }
    }

    fun report(model: Model, profile: StrengthProfile): MuscleReport {
        val next = mutableMapOf<Muscle, String>()
        if (model.state.plan.isNotEmpty()) for (week in 0L..3L) {
            for (day in plannedWeek(model, today + week * 7)) for (visit in day.visits) {
                if (!visit.pending()) continue
                val routine = visit.option?.target?.lifting(model) ?: continue
                for (slot in routine.slots) {
                    val use = muscleUse(slot.exerciseId) ?: continue
                    for (muscle in use.assisting + use.primary) next.putIfAbsent(muscle, "${day.label} · ${routine.name}")
                }
            }
        }
        return MuscleReport(period, rows.map { (muscle, row) ->
            val lifts = profile.lifts.filter { muscleUse(it.exercise.id)?.primary == muscle }
            val observation = lifts.firstNotNullOfOrNull { it.observation(row.month, row.previousMonth) }
                ?: if (row.month == 0 && row.previousMonth > 0) "No direct sets in the last four weeks." else null
            MuscleTraining(period, muscle, row.direct, row.assisting, row.rated, row.hard, row.ago,
                (row.prior / 4).takeIf { oldest >= period.baselineDays.last && it > 0 }, model.state.muscleTargets[muscle.name],
                row.sources.map { (name, count) -> "$name · ${counted(count, "set")}" }, lifts, next[muscle], observation)
        }, today)
    }
}
