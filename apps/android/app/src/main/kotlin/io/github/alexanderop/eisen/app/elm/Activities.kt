package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.feature.timer.ACTIVITIES
import io.github.alexanderop.eisen.feature.workout.ActivityBlock
import io.github.alexanderop.eisen.feature.workout.ActivityRoutine
import io.github.alexanderop.eisen.feature.workout.ActivitySession
import io.github.alexanderop.eisen.feature.workout.durationMinutes
import io.github.alexanderop.eisen.feature.workout.minutes
import io.github.alexanderop.eisen.feature.workout.valid
import io.github.alexanderop.eisen.feature.workout.validBlocks

data class ActivityDraft(val blocks: List<ActivityBlock> = emptyList(), val title: String? = null)

data class ActivityChoices(val recent: List<ActivityBlock>, val other: List<ActivityBlock>)

fun activityChoices(state: AppState): ActivityChoices {
    val recent = state.activitySessions.asSequence().flatMap { it.routine.blocks }.distinctBy { it.sport.lowercase() }.take(8).toList()
    val sports = ACTIVITIES.map { it.label } + listOf("Swimming", "Walking", "Strength")
    val other = sports.filterNot { sport -> recent.any { it.sport.equals(sport, ignoreCase = true) } }
    return ActivityChoices(recent, other.map { ActivityBlock(it, 30) })
}

internal fun activities(msg: Msg.Activities, model: Model, env: Env): Next {
    val state = model.state
    val draft = model.activityDraft
    fun edit(blocks: List<ActivityBlock>): Next {
        if (draft == null || (blocks.isNotEmpty() && !validBlocks(blocks))) return model.only()
        // Changing minutes keeps the name. Changing sports may make the name misleading.
        val title = draft.title?.takeIf { blocks.map { it.sport } == draft.blocks.map { it.sport } }
        return model.copy(activityDraft = ActivityDraft(blocks, title)).only()
    }

    return when (msg) {
        Msg.Activities.Open -> if (draft != null) model.only() else model.copy(activityDraft = ActivityDraft()).only()
        Msg.Activities.Close -> model.copy(activityDraft = null).only()
        is Msg.Activities.Repeat -> {
            val routine = state.activitySessions.find { it.id == msg.id }?.routine ?: return model.only()
            if (draft != null) return model.only()
            model.copy(activityDraft = ActivityDraft(routine.blocks, routine.name)).only()
        }
        is Msg.Activities.Use -> {
            val routine = state.activityRoutines.find { it.name == msg.name } ?: return model.only()
            if (draft == null || draft.blocks.isNotEmpty()) return model.only()
            model.copy(activityDraft = ActivityDraft(routine.blocks, routine.name)).only()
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
            val session = ActivitySession(env.newId(), env.now, routine)
            if (state.activitySessions.any { it.id == session.id }) return model.only()
            model.copy(activityDraft = null, now = env.now).withState {
                it.copy(
                    activitySessions = listOf(session) + it.activitySessions,
                    activityRoutines = if (name == null) it.activityRoutines else listOf(routine) + it.activityRoutines,
                )
            } and Cmd.Ui(UiEvent.Snackbar("Session saved · ${routine.minutes} min", "History", Msg.Nav.OpenTrainingLog))
        }
        is Msg.Activities.Delete -> model.withState { it.copy(activitySessions = it.activitySessions.filterNot { s -> s.id == msg.id }) }.only()
        is Msg.Activities.Forget -> model.withState { it.copy(activityRoutines = it.activityRoutines.filterNot { r -> r.name == msg.name }) }.only()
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
        it.routine.blocks.forEach { block -> add(block.sport, block.minutes * 60L) }
    }
    return totals
}
