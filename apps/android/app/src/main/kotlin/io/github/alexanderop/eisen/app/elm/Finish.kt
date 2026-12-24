package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.food.*
import io.github.alexanderop.eisen.feature.workout.*
import java.time.Instant

data class FinishState(val recap: VisitRecap, val loggedMeal: MealLook? = null, val added: List<String> = emptyList())

internal fun Model.showFinish(recap: VisitRecap, env: Env): Model {
    // A finish covers the current screen. Back can still return to an unfinished food entry.
    return nav { it.copy(workoutOpen = false) }.copy(
        finish = FinishState(recap), now = env.now, zone = env.zone, lastChanges = null, lastAwards = null,
    )
}

internal fun Model.closeFinish() = copy(finish = null, lastChanges = null, lastAwards = null)

enum class FinishStyle { RECORD, INTERVALS, QUIET, STANDARD }

data class FinishHighlight(
    val style: FinishStyle, val label: String, val value: String, val unit: String,
    val detail: String, val image: String? = null, val sport: String = "Strength",
)

/** Use the same qualification and mixed-unit comparison as the medal case. */
private fun strengthHighlight(model: Model, workout: Workout): FinishHighlight? {
    val history = model.state.history
    val index = history.indexOfFirst { it.id == workout.id }
    val records = recordIds(history, index)
    val log = workout.exercises.firstOrNull { it.id in records } ?: return null
    val previous = recordOf(history.drop(index + 1), log.id) ?: return null
    val image = findExercise(model, log.id)?.image
    fun best(value: String, unit: String, gain: String, label: String = log.name) =
        FinishHighlight(FinishStyle.RECORD, "Personal best", value, unit, "$label · +$gain vs previous best", image)
    if (log.equipment == Equipment.BODYWEIGHT) {
        if (log.timed) {
            val held = longestHold(log)
            return best(holdText(held), "", holdText(held - longestHold(previous.log)))
        }
        val reps = totalReps(log)
        return best(reps.toString(), if (reps == 1) "rep" else "reps", counted(reps - totalReps(previous.log), "rep"))
    }
    val load = log.completedLoad()
    val old = convert(previous.log.completedLoad(), previous.workout.unit, workout.unit)
    val reps = log.sets.filterNotNull().distinct().singleOrNull()
    val suffix = if (reps == null || log.timed) "" else " × $reps"
    return best(formatNumber(load), workout.unit.label, formatWeight(load - old, workout.unit), log.name + suffix)
}

private fun ActivityBlock.roundCount(): Int {
    val timer = tabata ?: return metrics.rounds ?: 0
    // A one-round Tabata only stores intervals. Never award the preset's planned rounds.
    return (metrics.rounds ?: ((metrics.intervals ?: 0) / timer.intervals)).coerceAtMost(durationSeconds / timer.roundSeconds)
}

fun finishHighlight(model: Model, recap: VisitRecap): FinishHighlight {
    val workout = recap.workout
    if (workout != null) strengthHighlight(model, workout)?.let { return it }
    val block = recap.blocks.filter { it.roundCount() > 0 || (it.metrics.intervals ?: 0) > 0 }
        .maxByOrNull { it.durationSeconds }
    if (block != null) {
        val rounds = block.roundCount()
        val intervals = block.metrics.intervals ?: 0
        val label = if (block.tabata == null) block.sport else "${block.sport} Tabata"
        val previous = recap.previousBlocks.firstOrNull { old ->
            old.sport == block.sport && old.tabata?.copy(rounds = 1, coach = false) == block.tabata?.copy(rounds = 1, coach = false)
        }
        val extra = rounds - (previous?.roundCount() ?: 0)
        val detail = buildList {
            if (rounds > 0 && intervals > 0) add(counted(intervals, "interval"))
            if (previous != null && previous.roundCount() > 0 && extra > 0) {
                add("$extra more ${if (extra == 1) "round" else "rounds"} than last time")
            } else add(activityDuration(block.durationSeconds))
        }.joinToString(" · ")
        val amount = if (rounds > 0) counted(rounds, "round") else counted(intervals, "interval")
        return FinishHighlight(FinishStyle.INTERVALS, label, amount.substringBefore(' '), amount.substringAfter(' '), detail, sport = block.sport)
    }
    val duration = activityDuration(recap.seconds)
    val sport = recap.blocks.maxByOrNull { it.durationSeconds }?.sport ?: "Strength"
    val quiet = recap.short
    val sets = workout?.exercises?.flatMap { it.sets }?.count { it != null }
    val more = recap.previousSeconds?.let { recap.seconds - it }
    val detail = when {
        quiet -> "You made time for yourself today."
        sets != null -> "${counted(sets, "set")} completed"
        more != null && more > 0 -> "${activityDuration(more)} longer than last time"
        else -> "Training complete"
    }
    val label = if (recap.blocks.size == 1) sport else if (workout != null) "Strength training" else "Total training time"
    return FinishHighlight(if (quiet) FinishStyle.QUIET else FinishStyle.STANDARD, label,
        duration.substringBefore(' '), duration.substringAfter(' '), detail, sport = sport)
}

fun nextAfterFinish(model: Model): PlannedVisit? {
    val today = planningToday(model)
    return plannedWeek(model, today).first().visits.firstOrNull {
        !it.done && it.option != null && !it.occurrence.entry.skipped && (it.occurrence.entry.minute ?: 1440) >= localMinute(model)
    } ?: upcoming(model, today)
}

fun finishTrainingDays(model: Model): Set<Long> {
    val week = firstOfWeek(model)..planningToday(model)
    return trainingTimes(model.state).asSequence().filter { it <= model.now }
        .map { Instant.ofEpochMilli(it).atZone(model.zone).toLocalDate().toEpochDay() }.filter { it in week }.toSet()
}

fun finishDate(model: Model, recap: VisitRecap): String =
    planDayLabel(Instant.ofEpochMilli(recap.endedAt).atZone(model.zone).toLocalDate().toEpochDay())

fun finishSuggestion(model: Model): UsualMeal? {
    val choices = usualMealsToday(model)
    return choices.firstOrNull { it.afterTraining } ?: choices.firstOrNull()
}

fun finishPortion(usual: UsualMeal, halves: Int): Meal? {
    if (halves !in 1..4) return null
    if (halves == 2) return usual.meal
    return usual.meal.copy(items = usual.meal.items.map { item ->
        val amount = round1((item.amount ?: return null) * halves / 2)
        if (amount !in MIN_AMOUNT..MAX_AMOUNT) return null
        itemWithAmount(item, amount)
    })
}

internal fun logFinishMeal(model: Model, msg: Msg.Home.LogFinishMeal, env: Env): Next {
    val finish = model.finish ?: return model.only()
    if (finish.added.isNotEmpty()) return model.only()
    val timed = model.copy(now = env.now, zone = env.zone)
    val usual = finishSuggestion(timed)?.takeIf { it.preference.ids == msg.ids } ?: return timed.only()
    val meal = finishPortion(usual, msg.halves) ?: return model.only()
    val entries = entriesOfMeal(meal, env.newId(), env.now, today(timed))
    val ids = entries.map { it.id }
    if (model.state.foodLog.any { it.id in ids }) return model.only()
    return timed.copy(finish = finish.copy(loggedMeal = mealLook(timed, usual.meal.items, usual.meal), added = ids))
        .withState { it.copy(foodLog = it.foodLog + entries) }.only()
}

internal fun undoFinishMeal(model: Model): Next {
    val finish = model.finish ?: return model.only()
    if (finish.added.isEmpty()) return model.only()
    return model.copy(finish = FinishState(finish.recap))
        .withState { it.copy(foodLog = it.foodLog.filterNot { entry -> entry.id in finish.added }) }.only()
}

fun finishBadge(model: Model): String? = model.lastAwards?.let { awards ->
    val milestone = awards.medals.firstOrNull { it.id == "workouts:${model.state.history.size}" }
    milestone?.name ?: if (awards.medals.isNotEmpty()) counted(awards.medals.size, "new medal") else "+${awards.xp} XP"
}
