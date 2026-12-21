package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.workout.*
import java.time.LocalDate
import kotlin.math.abs

/** A headline for the picker and a typed breakdown for the actual card. */
sealed interface TrainingInsight {
    val headline: String
    val subject: String? get() = null
}

data class MuscleWork(val name: String, val sets: Int, val daysAgo: Long?) {
    val recency get() = daysAgo?.let { daysAgoText(it) } ?: "Never"
}

internal fun daysAgoText(days: Long): String = when (days) {
    0L -> "Today"
    1L -> "Yesterday"
    else -> "$days days ago"
}

data class MuscleSets(val groups: List<MuscleWork>, val report: MuscleReport) : TrainingInsight {
    override val headline = counted(groups.sumOf { it.sets }, "set") + " · ${report.period.label}"
}

data class LastTrained(val groups: List<MuscleWork>, val report: MuscleReport) : TrainingInsight {
    override val headline = groups.firstOrNull { it.daysAgo != null }?.let { "${it.name} · ${it.recency}" } ?: "No sets logged"
    val trained = groups.filter { it.daysAgo != null }
    val never = groups.filter { it.daysAgo == null }
}

data class SetEffort(val counts: List<Int>, val total: Int) : TrainingInsight {
    val rated = counts.sum()
    override val headline = "$rated of ${counted(total, "set")} rated"
}

data class RatedLift(val day: String, val rir: Int)
data class LoadMatch(val work: String, val previous: RatedLift, val recent: RatedLift)
data class SameLoad(override val subject: String, val match: LoadMatch?) : TrainingInsight {
    override val headline = match?.let { "${rirText(it.previous.rir)} → ${rirText(it.recent.rir)} RIR" } ?: "No matching pair yet"
}

data class LiftTarget(val id: String, override val subject: String, val target: TargetCard?,
    private val goal: LiftGoal?, private val unit: WeightUnit,
) : TrainingInsight {
    fun milestone(fraction: Float): String? = goal?.let {
        val kg = it.from + (it.kg - it.from) * fraction
        weightText(liftIn(kg, unit), unit)
    }

    override val headline = target?.let { "${it.percent} · ${it.title}" } ?: "Set a goal"
}

/**
 * Four calendar weeks up to today. [previous] holds the same weekdays of the four weeks before, or null until the log
 * covers them, because days before the first session would read as rest. [unlocks] says when it will.
 */
data class ActiveDays(val days: List<RecapDay>, val previous: List<RecapDay>? = null, val unlocks: LocalDate? = null) : TrainingInsight {
    val active = days.count { it.sessions > 0 }
    val before = previous?.count { it.sessions > 0 }
    val change = before?.let { active - it }
    val comparison get() = when {
        change == null -> unlocks?.let { "Comparison starts ${planDayLabel(it.toEpochDay())}" }
        change == 0 -> "Same as the 4 weeks before"
        else -> (if (change > 0) "+" else "−") + counted(abs(change), "day") + " vs the 4 weeks before"
    }
    override val headline = counted(active, "active day") + " · 4 weeks"
}

private fun activeDays(model: Model, days: List<RecapDay>): ActiveDays {
    val today = planningToday(model)
    val start = firstOfWeek(model) - 21
    fun during(span: LongRange) = days.filter { it.date.toEpochDay() in span }
    val first = trainingTimes(model.state).filter { it <= model.now }.minOrNull()?.let(model::epochDay)
    val current = during(start..today)
    // The current weeks end mid-week, so the earlier ones stop on the same weekday.
    if (first == null || first <= start - 28) return ActiveDays(current, first?.let { during(start - 28..today - 28) })
    val monday = first + (8 - LocalDate.ofEpochDay(first).dayOfWeek.value) % 7
    return ActiveDays(current, unlocks = LocalDate.ofEpochDay(monday + 49))
}

private data class Work(val id: String, val kg: Double, val reps: List<Int>)

/** Match whole workouts, never two rows of the same exercise inside one workout. */
private fun comparisons(model: Model, history: List<Workout>): Map<String, LoadMatch> {
    val last = mutableMapOf<Work, RatedLift>()
    val matches = mutableMapOf<String, LoadMatch>()
    val unit = model.settings.unit
    for (workout in history) {
        for ((id, logs) in workout.exercises.groupBy { it.id }) {
            val sets = logs.flatMap { log -> log.sets.indices.filter { log.sets[it] != null }.map { log to it } }
            val (final, index) = sets.lastOrNull() ?: continue
            if (!canRate(final, index) || final.equipment == Equipment.BODYWEIGHT) continue
            val rating = rirOf(final, index) ?: continue
            val weight = sets.map { (log, i) -> log.weightAt(i) }.distinct().singleOrNull() ?: continue
            val reps = sets.mapNotNull { (log, i) -> log.sets[i] }
            val kg = roundTo(convert(weight, workout.unit, WeightUnit.KG), .001)
            val work = Work(id, kg, reps)
            val current = RatedLift(planDayLabel(model.epochDay(workout.startedAt)), rating)
            val previous = last.put(work, current) ?: continue
            val volume = if (reps.distinct().size == 1) "${reps.size} × ${reps.first()}" else reps.joinToString(", ") + " reps"
            val load = "${formatNumber(convert(weight, workout.unit, unit))} ${unit.label}"
            matches[id] = LoadMatch("$load · $volume", previous, current)
        }
    }
    return matches
}

internal fun trainingCards(model: Model, days: List<RecapDay>): List<ProgressCard> {
    val today = planningToday(model)
    val exercises = exercises(model)
    val byId = exercises.associateBy { it.id }
    val byName = exercises.groupBy { it.name.trim().lowercase() }
    val history = model.state.history.filter { it.startedAt <= model.now }.sortedBy { it.startedAt }
    val records = StrengthRecords(model.settings.unit)
    val period = model.musclePeriod
    val muscles = MuscleHistory(today, period)
    val groups = GROUPS.associateWith { MuscleWork(it, 0, null) }.toMutableMap()
    val ratings = MutableList(MAX_RIR + 1) { 0 }
    var total = 0
    fun record(exercise: Exercise?, day: Long, sets: Int) {
        if (sets == 0) return
        val group = exercise?.group?.takeIf { it in GROUPS } ?: "Other"
        val current = groups[group] ?: MuscleWork(group, 0, null)
        val ago = today - day
        groups[group] = MuscleWork(group, current.sets + if (ago < period.days) sets else 0, minOf(current.daysAgo ?: ago, ago))
    }
    for (workout in history) {
        val day = model.epochDay(workout.startedAt)
        val session = StrengthSession(workout.startedAt, LocalDate.ofEpochDay(day), workout.name)
        for (log in workout.exercises) {
            records.record(session, log, workout.unit)
            val sets = log.sets.count { it != null }
            record(byId[log.id], day, sets)
            muscles.record(byId[log.id], day, sets, if (today - day >= period.days) emptyList() else
                log.sets.indices.mapNotNull { if (canRate(log, it)) rirOf(log, it) else null })
            if (today - day < 28) for (i in log.sets.indices) {
                if (!canRate(log, i)) continue
                total++
                rirOf(log, i)?.let { ratings[it]++ }
            }
        }
    }
    for (session in model.state.activitySessions) {
        if (session.loggedAt > model.now) continue
        val day = model.epochDay(session.loggedAt)
        val activity = StrengthSession(session.loggedAt, LocalDate.ofEpochDay(day), session.routine.name)
        for (block in session.routine.blocks) for (set in block.metrics.sets) {
            val exercise = byName[set.exercise.trim().lowercase()]?.singleOrNull()
            record(exercise, day, 1)
            muscles.record(exercise, day, 1)
            if (exercise != null && canHaveLiftGoal(exercise)) {
                records.record(activity, exercise.id, set.grams / 1000.0, WeightUnit.KG, set.reps)
            }
        }
    }

    val matches = comparisons(model, history)
    val used = buildSet {
        for (workout in history) for (log in workout.exercises) add(log.id)
        for (routine in model.state.routines) for (slot in routine.slots) add(slot.exerciseId)
    }
    val lifts = exercises.filter(::canHaveLiftGoal).sortedBy { when {
        it.id in model.state.liftGoals -> 0
        it.id == "bench" -> 1
        it.id in used -> 2
        else -> 3
    } }
    val timed = history.filter { it.finishedAt != null && it.finishedAt > it.startedAt && it.finishedAt <= model.now }
    val routines = (model.state.routines.map { it.id to it.name } + history.map { it.routineId to it.name }).distinctBy { it.first }
    val byRoutine = timed.groupBy { it.routineId }
    return buildList {
        fun addCard(key: String, title: String, description: String, insight: TrainingInsight, group: CardGroup = CardGroup.TRAINING) {
            val points = (insight as? WorkoutDuration)?.sessions.orEmpty()
            add(ProgressCard(key, title, group, if (insight is WorkoutDuration) "min" else "", description, points, insight = insight))
        }
        val profile = records.profile(model, lifts, matches)
        val report = muscles.report(model, profile)
        addCard("strength-profile", "Strength profile", "Your best estimated maximum in the last 28 days versus the previous 28. Compare the same equipment and technique. Only weighted sets of 1–10 reps qualify.", profile)
        addAll(records.cards(lifts))
        addCard("muscle-sets", "Sets by muscle group", "Muscle map · Working sets over ${period.label}. The group totals count each set once. Other includes unmatched exercises.",
            MuscleSets(groups.values.sortedByDescending { it.sets }, report))
        addCard("last-trained", "Last trained", "Days since each group’s last working set, longest gap first. Never means no set has been logged.",
            LastTrained(groups.values.sortedByDescending { it.daysAgo }, report))
        addCard("rir", "Reps in reserve", "Effort ratings on eligible sets over 28 days. Zero means no reps left. Unrated sets stay out of the bar.",
            SetEffort(ratings, total))
        for (exercise in lifts.sortedByDescending { it.id in matches }) {
            addCard("compare:${exercise.id}", "Same lift, same load", "Final-set effort in the latest two matching workouts. More reps in reserve means the set felt easier.",
                SameLoad(exercise.name, matches[exercise.id]))
        }
        for (exercise in lifts) {
            addCard("goal:${exercise.id}", "Lift goal", "Share of the gap closed from your starting weight to your goal, based on your best completed lift.",
                LiftTarget(exercise.id, exercise.name, liftGoalCard(model, exercise.id),
                    model.state.liftGoals[exercise.id], model.settings.unit))
        }
        fun recent(workouts: List<Workout>?) = workouts.orEmpty().takeLast(8)
        val compared = routines.mapNotNull { (id, name) ->
            val minutes = recent(byRoutine[id]).mapNotNull(::durationMinutes)
            if (minutes.isEmpty()) null else RoutineDuration(id, name, DurationStats(minutes))
        }.sortedByDescending { it.stats.median }
        fun duration(key: String, label: String, id: String?, workouts: List<Workout>?) {
            val points = recent(workouts).map { CardPoint(LocalDate.ofEpochDay(model.epochDay(it.startedAt)), durationMinutes(it)?.toDouble()) }
            addCard(key, "Workout duration", "Up to 8 recent completed strength workouts with a recorded duration. The typical range is the middle half of them and needs 4.",
                WorkoutDuration(label, points, id, compared), CardGroup.ACTIVITY)
        }
        duration("duration", "All routines", null, timed)
        for ((id, name) in routines) duration("duration:$id", name, id, byRoutine[id])
        addCard("active-days", "Active days", "Monday to Sunday, including this week. Multiple sessions on a day count once. The comparison stops on the same weekday four weeks earlier.",
            activeDays(model, days), CardGroup.ACTIVITY)
        addCard("plan-follow", "Plan follow-through", "Planned visits due in the last 28 days. Flexible visits count at day’s end or on completion. Skipped and future visits are excluded. Extra sessions never raise the score.",
            followThrough(model), CardGroup.ACTIVITY)
    }
}
