package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.feature.timer.ACTIVITIES
import io.github.alexanderop.eisen.feature.workout.boxingTabata
import io.github.alexanderop.eisen.feature.workout.withTabata
import io.github.alexanderop.eisen.feature.food.localDay
import io.github.alexanderop.eisen.feature.workout.WorkoutCalories
import io.github.alexanderop.eisen.feature.workout.SportMetrics
import io.github.alexanderop.eisen.feature.workout.ActivityBlock
import io.github.alexanderop.eisen.feature.workout.ActivityRoutine
import io.github.alexanderop.eisen.feature.workout.ActivitySession
import io.github.alexanderop.eisen.feature.workout.durationMinutes
import io.github.alexanderop.eisen.feature.workout.forRepeat
import io.github.alexanderop.eisen.feature.workout.activityDuration
import io.github.alexanderop.eisen.feature.workout.durationSeconds
import io.github.alexanderop.eisen.feature.workout.valid
import io.github.alexanderop.eisen.feature.workout.validBlocks

data class DeletedActivity(val session: ActivitySession, val index: Int)

data class ActivityDraft(
    val blocks: List<ActivityBlock> = emptyList(),
    val title: String? = null,
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val routineSource: String? = null,
    val voice: Boolean? = null,
    val planning: Boolean = false,
    val calories: WorkoutCalories? = null,
)

data class ActivityChoices(val recent: List<ActivityBlock>, val other: List<ActivityBlock>)

fun activityChoices(state: AppState): ActivityChoices {
    val recent = state.activitySessions.asSequence().flatMap { it.routine.blocks }.distinctBy { it.sport.lowercase() }.take(8).map { it.forRepeat() }.toList()
    val sports = ACTIVITIES.map { it.label } + listOf("Indoor cycling", "Swimming", "Walking", "Strength")
    val other = sports.filterNot { sport -> recent.any { it.sport.equals(sport, ignoreCase = true) } }
    return ActivityChoices(recent, other.map { ActivityBlock(it, 30) })
}

internal fun activities(msg: Msg.Activities, model: Model, env: Env): Next {
    val state = model.state
    if (state.liveTraining?.reviewing == false) return model.only()
    val draft = model.activityDraft
    fun edit(blocks: List<ActivityBlock>): Next {
        if (draft == null || (blocks.isNotEmpty() && !validBlocks(blocks))) return model.only()
        // Changing minutes keeps the name. Changing sports may make the name misleading.
        val title = draft.title?.takeIf { blocks.map { it.sport } == draft.blocks.map { it.sport } }
        val review = state.liveTraining?.takeIf { it.reviewing }
        if (review != null) {
            // Review edits belong to the unfinished visit until Save or Discard.
            if (blocks.isEmpty() || blocks.size > draft.blocks.size) return model.only()
            return model.copy(activityDraft = draft.copy(blocks = blocks))
                .withState { it.copy(liveTraining = review.copy(done = blocks)) }.only()
        }
        val updated = draft.copy(blocks = blocks, title = title, routineSource = draft.routineSource?.takeIf { title != null })
        return model.copy(activityDraft = updated).only()
    }

    return when (msg) {
        is Msg.Activities.SetCalories -> setWorkoutCalories(model, msg).only()
        Msg.Activities.Plan -> if (draft != null || state.active != null || state.liveTraining != null) model.only()
            else model.copy(activityDraft = ActivityDraft(planning = true)).only()
        Msg.Activities.CardioBoxing -> {
            if (draft == null || draft.blocks.isNotEmpty()) return model.only()
            val blocks = listOf(ActivityBlock("Cross trainer", 30), ActivityBlock("Boxing", 30).withTabata(boxingTabata))
            model.copy(activityDraft = draft.copy(blocks = blocks, title = "Cardio + boxing")).only()
        }
        is Msg.Activities.Move -> {
            if (draft == null || state.liveTraining != null || msg.from !in draft.blocks.indices ||
                msg.to !in draft.blocks.indices || msg.from == msg.to) return model.only()
            edit(draft.blocks.toMutableList().apply { add(msg.to, removeAt(msg.from)) })
        }
        Msg.Activities.Open -> if (draft != null) model.only() else model.copy(activityDraft = ActivityDraft()).only()
        Msg.Activities.Close -> model.copy(activityDraft = null).only()
        is Msg.Activities.Repeat -> {
            val previous = state.activitySessions.find { it.id == msg.id } ?: return model.only()
            val routine = previous.routine
            if (draft != null) return model.only()
            model.copy(activityDraft = ActivityDraft(routine.forRepeat().blocks, routine.name, routineSource = previous.routineSource, planning = msg.planning)).only()
        }
        is Msg.Activities.Use -> {
            val routine = state.activityRoutines.find { it.name == msg.name } ?: return model.only()
            if (draft == null || draft.blocks.isNotEmpty()) return model.only()
            model.copy(activityDraft = draft.copy(blocks = routine.forRepeat().blocks, title = routine.name, routineSource = routine.name)).only()
        }
        is Msg.Activities.Insert -> {
            if (draft == null || state.liveTraining != null || msg.index !in 0..draft.blocks.size ||
                msg.steps.isEmpty() || msg.steps.any { it.metrics != SportMetrics() }) return model.only()
            edit(draft.blocks.toMutableList().apply { addAll(msg.index, msg.steps) })
        }
        is Msg.Activities.Put -> {
            if (draft == null || msg.index !in 0..draft.blocks.size) return model.only()
            edit(draft.blocks.toMutableList().apply {
                if (msg.index == size) add(msg.block) else set(msg.index, msg.block)
            })
        }
        is Msg.Activities.Remove -> {
            if (draft == null || msg.index !in draft.blocks.indices) return model.only()
            edit(draft.blocks.filterIndexed { index, _ -> index != msg.index })
        }
        is Msg.Activities.Save -> {
            if (draft == null || !validBlocks(draft.blocks)) return model.only()
            val name = msg.routineName?.trim()
            if (name != null && state.activityRoutines.any { it.name.equals(name, ignoreCase = true) }) return model.only()
            val routine = ActivityRoutine(name ?: draft.title ?: draft.blocks.singleOrNull()?.sport ?: "Mixed session", draft.blocks)
            if (!routine.valid()) return model.only()
            val live = state.liveTraining?.takeIf { it.reviewing }
            val template = routine.copy(blocks = live?.plan ?: routine.blocks).forRepeat()
            if (name != null && !template.valid()) return model.only()
            val routines = if (name == null) state.activityRoutines else listOf(template) + state.activityRoutines
            if (msg.routineOnly) {
                if (name == null || live != null) return model.only()
                return model.copy(activityDraft = null).withState { it.copy(activityRoutines = routines) } and
                    Cmd.Ui(UiEvent.Snackbar("Routine saved · $name"))
            }
            val session = ActivitySession(
                env.newId(), draft.startedAt ?: env.now, routine,
                startedAt = draft.startedAt, finishedAt = draft.finishedAt, routineSource = draft.routineSource ?: name,
                heart = live?.heart,
                calories = draft.calories?.copy(day = localDay(env.now, env.zone)),
            )
            if (state.activitySessions.any { it.id == session.id }) return model.only()
            val saved = model.copy(activityDraft = null, now = env.now).withState {
                it.copy(
                    activitySessions = listOf(session) + it.activitySessions,
                    activityRoutines = routines,
                )
            }
            if (live != null) {
                val early = routine.blocks.sumOf { it.durationSeconds } < live.plan.sumOf { it.durationSeconds }
                return saved.showFinish(activityRecap(model, session, early), env).only()
            }
            saved and Cmd.Ui(UiEvent.Snackbar("Session saved · ${activityDuration(routine.blocks.sumOf { it.durationSeconds })}", "History", Msg.Nav.OpenTrainingLog, afterSave = true))
        }
        is Msg.Activities.Delete -> {
            val sessions = model.state.activitySessions
            val index = sessions.indexOfFirst { it.id == msg.id }
            val session = sessions.getOrNull(index) ?: return model.only()
            model.withState { it.copy(activitySessions = sessions.filterNot { s -> s.id == msg.id }) }
                .undo { it.copy(deletedActivity = DeletedActivity(session, index)) } and
                recordDeleted("Activity deleted", Msg.Activities.UndoDelete, HISTORY_SNACKBAR)
        }
        Msg.Activities.UndoDelete -> {
            val (session, index) = model.undo.deletedActivity ?: return model.only()
            val cleared = model.undo { it.copy(deletedActivity = null) }
            if (model.state.activitySessions.any { it.id == session.id }) return cleared.only()
            cleared.withState { state ->
                state.copy(activitySessions = state.activitySessions.toMutableList().apply { add(index.coerceAtMost(size), session) })
            }.only()
        }
        is Msg.Activities.Forget -> model.withState {
            it.copy(activityRoutines = it.activityRoutines.filterNot { r -> r.name == msg.name }).forgetPlannedActivity(msg.name)
        }.only()
    }
}

fun trainingTimes(state: AppState): List<Long> = state.history.map { it.startedAt } +
    state.timerSessions.map { it.startedAt } + state.activitySessions.map { it.loggedAt }

/** Group seconds first, so several short timers don't each round up to a minute. */
fun trainingSeconds(state: AppState, now: Long): Map<String, Long> {
    val totals = linkedMapOf<String, Long>()
    fun add(name: String, seconds: Long) {
        if (seconds <= 0) return
        val key = totals.keys.firstOrNull { it.equals(name, ignoreCase = true) } ?: name
        totals[key] = (totals[key] ?: 0L) + seconds
    }
    state.history.filter { now - it.startedAt in 0 until WEEK_MILLIS }.forEach { add("Strength", (durationMinutes(it) ?: 0) * 60) }
    state.timerSessions.filter { now - it.startedAt in 0 until WEEK_MILLIS }.forEach {
        add(it.activity?.label ?: "Intervals", it.seconds.toLong())
    }
    state.activitySessions.filter { now - it.loggedAt in 0 until WEEK_MILLIS }.forEach {
        it.routine.blocks.forEach { block -> add(block.sport, block.durationSeconds.toLong()) }
    }
    return totals
}
