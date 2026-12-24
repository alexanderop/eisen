package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.feature.workout.ExerciseLog
import io.github.alexanderop.eisen.feature.workout.weightAt
import java.time.LocalDate

data class FrequentFood(val id: String, val name: String, val days: Int, val logs: Int, val lastDay: String,
    val kcal: Long, val protein: Double, val icon: FoodIcon = FoodIcon.PLATE) {
    /** The diary retains the original name even after a rename or deletion. */
    fun currentName(model: Model): String? = knownFood(model, id)?.name
}

data class TopFoods(val foods: List<FrequentFood>) : TrainingInsight {
    override val headline = foods.firstOrNull()?.let { "${it.name} · ${counted(it.days, "day")}" } ?: "No foods logged"
}

/** A second portion adds to the totals, but a food still counts just once that day. Quick calories have no food id. */
internal fun topFoods(log: List<FoodEntry>, today: LocalDate, icon: (FoodEntry) -> FoodIcon = { FoodIcon.PLATE }): TopFoods =
    TopFoods(rankedFoods(log, today, icon).take(5))

fun foodRotation(model: Model): List<FrequentFood> =
    rankedFoods(model.state.foodLog, LocalDate.ofEpochDay(planningToday(model))).take(10)

private fun rankedFoods(log: List<FoodEntry>, today: LocalDate, icon: (FoodEntry) -> FoodIcon = { FoodIcon.PLATE }): List<FrequentFood> {
    val window = today.minusDays(27).toString()..today.toString()
    val recency = compareBy<FoodEntry> { it.day }.thenBy { it.at }
    return log.filter { it.day in window && !it.foodId.isNullOrBlank() }
        .groupBy { it.foodId }.mapNotNull { (id, entries) ->
            val last = entries.maxWith(recency)
            FrequentFood(id ?: return@mapNotNull null, last.name, entries.distinctBy { it.day }.size, entries.size,
                last.day, entries.sumOf { it.kcal.toLong() }, entries.sumOf { it.protein }, icon(last))
        }.sortedWith(compareByDescending<FrequentFood> { it.days }.thenByDescending { it.lastDay }
            .thenBy { it.name.lowercase() }.thenBy { it.id })
}

/** Object identity keeps separate sessions distinct even when they have the same timestamp and name. */
class StrengthSession(val time: Long, val date: LocalDate, val name: String)

data class BestSet(val session: StrengthSession, val load: Double, val reps: Int, val unit: WeightUnit) {
    val date get() = session.date
    val workout get() = session.name
    val weight get() = weightText(load, unit)
    val set get() = "$weight × $reps"
    internal val projected get() = if (reps == 1) load else load * (1 + reps / 30.0)
    val estimate get() = if (reps == 1) roundTo(load, .01) else roundTo(projected, .1)
    val estimatedWeight get() = weightText(estimate, unit)
}

data class MaxHistory(override val subject: String, val sessions: List<BestSet>, val best: BestSet?) : TrainingInsight {
    override val headline = sessions.lastOrNull()?.estimatedWeight ?: "Log 1–10 reps with weight"
}

data class RepRecords(override val subject: String, val records: List<BestSet>) : TrainingInsight {
    override val headline = records.maxByOrNull { it.load }?.set ?: "No weighted sets yet"
}

data class Benchmark(val name: String, val heaviest: BestSet?, val bestEstimate: BestSet?)
data class BigThree(val lifts: List<Benchmark>) : TrainingInsight {
    val logged = lifts.count { it.heaviest != null }
    override val headline = "$logged of 3 lifts logged"
}

/** Compare unrounded loads, even across a unit change. Keep one estimate per exercise per workout. */
internal class StrengthRecords(private val unit: WeightUnit) {
    private class Performances {
        val byReps = mutableMapOf<Int, BestSet>()
        val peaks = mutableMapOf<StrengthSession, BestSet>()
        val best get() = peaks.values.maxByOrNull { it.projected }
    }

    private val results = mutableMapOf<String, Performances>()

    fun record(session: StrengthSession, log: ExerciseLog, from: WeightUnit) {
        if (log.timed || log.equipment == Equipment.BODYWEIGHT) return
        for ((i, reps) in log.sets.withIndex()) {
            record(session, log.id, log.weightAt(i), from, reps ?: continue)
        }
    }

    fun record(session: StrengthSession, id: String, weight: Double, from: WeightUnit, reps: Int) {
        if (weight <= 0 || reps <= 0) return
        val lift = results.getOrPut(id) { Performances() }
        val set = BestSet(session, convert(weight, from, unit), reps, unit)
        val old = lift.byReps[reps]
        if (old == null || set.load > old.load || (set.load == old.load && session.time >= old.session.time)) {
            lift.byReps[reps] = set
        }
        if (reps <= 10 && set.projected > (lift.peaks[session]?.projected ?: 0.0)) lift.peaks[session] = set
    }

    fun peaks(id: String): Collection<BestSet> = results[id]?.peaks?.values.orEmpty()

    fun cards(lifts: List<Exercise>): List<ProgressCard> {
        val bigThree = listOf("squat" to "Squat", "bench" to "Bench Press", "deadlift" to "Deadlift").map { (id, name) ->
            val lift = results[id]
            Benchmark(name, lift?.byReps?.values?.maxWithOrNull(compareBy<BestSet> { it.load }.thenBy { it.reps }),
                lift?.best)
        }
        return buildList {
            add(ProgressCard("big-three", "Big three", CardGroup.TRAINING, unit.label,
                "Heaviest sets for Squat, Bench Press and Deadlift across all workouts. Variations count separately.",
                emptyList(), insight = BigThree(bigThree)))
            for (exercise in lifts.sortedByDescending { results[it.id]?.peaks?.isNotEmpty() == true }) {
                val lift = results[exercise.id] ?: Performances()
                val recent = lift.peaks.values.sortedBy { it.session.time }.takeLast(8)
                add(ProgressCard("1rm:${exercise.id}", "Estimated 1RM", CardGroup.TRAINING, unit.label,
                    "Best one-rep max estimate in each of your last 8 eligible workouts. Singles use the logged load. For 2–10 reps, Epley adds 1/30 of the load per rep.",
                    recent.map { CardPoint(it.date, it.estimate) },
                    insight = MaxHistory(exercise.name, recent, lift.best)))
                add(ProgressCard("rep-records:${exercise.id}", "Rep records", CardGroup.TRAINING, unit.label,
                    "Heaviest set at each exact rep count across all workouts. Ties show the latest set.",
                    emptyList(), insight = RepRecords(exercise.name, lift.byReps.values.sortedBy { it.reps })))
            }
        }
    }
}
