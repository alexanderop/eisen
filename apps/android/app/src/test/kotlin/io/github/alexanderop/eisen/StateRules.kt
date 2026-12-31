package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.StateJson
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.MAX_WEIGHT
import io.github.alexanderop.eisen.feature.habits.*
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.workout.*
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * Rules about who owns a fact and what follows a change, checked by [checkRules] after every Msg of every walk.
 * Each one stands for a kind of bug the app had, not for one case of it.
 */
val STATE_RULES: Map<String, (Step, Msg, Step) -> Unit> = mapOf(
    "habits never duplicate rows or own automatic measurements" to { before, msg, after ->
        val habits = after.state.habits
        assertEquals(habits.size, habits.distinctBy { it.id }.size)
        for (habit in habits) assertEquals(habit, habit.validated())
        if (msg !is Msg.Habits && msg !is Msg.Data) assertEquals(before.state.habits, habits)
        if (msg is Msg.Habits) {
            assertEquals(before.state.foodLog, after.state.foodLog)
            assertEquals(before.state.dailySteps, after.state.dailySteps)
            assertEquals(before.state.history, after.state.history)
        }
    },
    "finding a workout leaves the builder and saved library alone until save" to { before, msg, after ->
        if (msg is Msg.Wods.Ideas) {
            assertEquals(before.model.wods.builder, after.model.wods.builder)
            if (msg.action !is IdeaAction.Save) assertEquals(before.state.wods, after.state.wods)
            val ideas = after.model.wods.ideas
            if (ideas.page == IdeaPage.PREVIEW) assertTrue(ideas.current != null)
            // A new idea or a swap is one step back away: it never rewrites the ideas before it.
            val earlier = before.model.wods.ideas.history
            if (msg.action is IdeaAction.Swap && ideas.history != earlier) assertEquals(earlier.takeLast(29), ideas.history.dropLast(1))
        }
    },
    "rounds belong to the current guided step" to { before, _, after ->
        val live = after.state.liveTraining
        if (live != null) {
            if (live.exerciseSplits.isNotEmpty()) {
                val plan = requireNotNull(benchmark(live.current))
                assertEquals(live.exerciseSplits.size / plan.moves.size, live.completedRounds)
                assertTrue(validSplits(live.exerciseSplits, live.current.guide))
            }
            if (live.current.guide?.countRounds != true) assertEquals(0, live.completedRounds)
            if (before.state.liveTraining?.index != live.index && before.state.liveTraining != null) assertEquals(0, live.completedRounds)
        }
    },
    "a live reading needs training or a visible monitor preview" to { _, _, after ->
        val model = after.model
        if (!model.listenHeart || model.heart.monitor == null) assertEquals(null, model.heart.bpm)
        if (model.state.active == null) assertEquals(null, model.heart.lift)
        if (model.state.liveTraining == null) assertEquals(null, model.heart.activity)
    },
    // A lift's next weight is what its routine or the shared progress says. A copy in a plan went stale: a planned
    // workout started at the same weight every week.
    "a workout starts at the weight the lifter is at" to { before, msg, after ->
        val workout = after.state.active
        if (workout != null && workout.id != before.state.active?.id && msg !is Msg.Data && before.session !is Session.Discarded) {
            for (log in workout.exercises) assertLoad(after, workout, log)
        }
    },
    "an exercise put into a workout comes at the weight the lifter is at" to { before, msg, after ->
        val workout = after.state.active
        val old = before.state.active
        if (workout != null && workout.id == old?.id && (msg as? Msg.Workout)?.event is WorkoutEvent.AddExercise) {
            for (log in workout.exercises) if (old.exercises.none { it.id == log.id }) assertLoad(after, workout, log)
        }
    },
    // What was lifted stays what was lifted, unless the lifter changes that exercise's weight in the workout itself.
    "a logged set keeps its weight" to { before, msg, after ->
        val old = before.state.active
        val new = after.state.active
        val event = (msg as? Msg.Workout)?.event
        val edits = event is WorkoutEvent.SetWeight || msg is Msg.WorkoutScreen.LogSet || msg is Msg.WorkoutScreen.RestoreSet || msg is Msg.Data
        if (old != null && new != null && old.id == new.id && !edits) for (log in new.exercises) {
            val was = old.exercises.firstOrNull { it.id == log.id } ?: continue
            for (set in log.sets.indices) if (was.sets.getOrNull(set) != null && log.sets[set] != null) {
                assertEquals("set $set of ${log.id}", was.weightAt(set), log.weightAt(set), 0.0)
            }
        }
    },
    // Whether a usual meal was eaten or passed over is read from the diary. A log, an undo or an edit that also wrote it
    // here would be a second owner.
    "only seeing a usual meal notes it" to { before, msg, after ->
        if (msg !is Msg.Food.UsualSeen && msg !is Msg.Data) assertEquals(before.state.mealOffers, after.state.mealOffers)
    },
    // The goal that was set stays the lifter's: more or less to eat touches today only, and the days after it work it out.
    "more or less to eat is today's alone" to { before, msg, after ->
        val old = before.state.goalExtras
        val new = after.state.goalExtras
        if (msg !is Msg.Food.SetExtra && msg !is Msg.Data) assertEquals(old, new)
        if (msg is Msg.Food.SetExtra) {
            assertEquals(old - today(after.model), new - today(after.model))
            assertEquals(before.state.copy(goalExtras = new), after.state)
        }
        for ((day, _) in new) assertTrue(goalOfDay(after.state, day).first?.let { it > 0 } ?: true)
    },
    "only dismissing a product remembers the choice" to { before, msg, after ->
        if (msg !is Msg.Data && msg !is Msg.Food.DismissPattern) assertEquals(before.state.dismissedFoodPatterns, after.state.dismissedFoodPatterns)
        if (msg is Msg.Food.DismissPattern) {
            assertTrue(after.state.dismissedFoodPatterns.containsAll(before.state.dismissedFoodPatterns))
            assertTrue((after.state.dismissedFoodPatterns - before.state.dismissedFoodPatterns).all { it == msg.foodId })
            assertEquals(before.state.foodLog, after.state.foodLog)
            assertEquals(before.state.dailies, after.state.dailies)
        }
    },
    // Light ones round up to the smallest plate, which is 2.5 in both units, and the heaviest stop at the limit.
    // Read from the JSON, so a new place that keeps a weight is found without being listed here.
    "a unit change reaches every weight to lift" to { before, msg, after ->
        if (msg is Msg.Settings.SetUnit && before.state.settings.unit != after.state.settings.unit) {
            val old = loads(before)
            val new = loads(after)
            assertEquals(old.size, new.size)
            old.zip(new).forEach { (was, now) -> if (was > 10 && was < MAX_WEIGHT / 3) assertTrue("a weight stayed at $was", was != now) }
        }
    },
    // The service, its notification and the voice go with the session, whatever ended it.
    "no live session, no timer service" to { before, _, after ->
        if (before.live && !after.live && after.model.timer == null) assertTrue(Cmd.HideTimer in after.cmds)
    },
    "notifications allowed show the session that runs" to { before, _, after ->
        if (!before.model.notifications.granted && after.model.notifications.granted && after.live) assertTrue(after.cmds.any { it is Cmd.ShowTimer })
    },
    "a run waits only for an answer that is still to come" to { _, msg, after ->
        if (msg is Msg.Rest.NotificationPermission) assertEquals(null, after.model.pendingStart)
    },
    // Combinations of the lifter's own go only where the lifter deletes them.
    "own combinations stay" to { before, msg, after ->
        fun own(step: Step) = step.state.timerConfigs[TimerMode.BOXING]?.boxing?.own.orEmpty().map { it.id }
        if (msg !is Msg.Data && msg !is Msg.Timer.DeleteOwn && msg != Msg.Timer.UndoDeleteOwn) assertEquals(emptyList<String>(), own(before) - own(after).toSet())
    },
    "a record has a rep" to { before, _, after ->
        if (after.state.history !== before.state.history) for (log in after.state.history.flatMap { it.exercises }) {
            if (log.sets.all { (it ?: 0) == 0 }) assertEquals(null, recordValue(log, after.state.settings.unit))
        }
    },
)

fun checkStateRules(before: Step, msg: Msg, after: Step, where: String) {
    for ((name, rule) in STATE_RULES) runCatching { rule(before, msg, after) }.onFailure { throw AssertionError("$where broke \"$name\": ${it.message}", it) }
}

private val Step.live: Boolean get() = state.liveTraining?.reviewing == false

private fun assertLoad(after: Step, workout: Workout, log: ExerciseLog) {
    val plan = after.state.planFor(workout.routineId, log.id)
    val target = log.targetReps
    if (log.equipment == Equipment.BODYWEIGHT || target == null) {
        val added = if (log.equipment == Equipment.BODYWEIGHT) after.state.slot(workout.routineId, log.id)?.plan?.weight ?: after.state.progress[log.id]?.weight ?: 0.0 else plan.weight
        assertEquals(log.id, added, log.weight, 0.0)
        return
    }
    // A lighter session is the routine's: an exercise it does not have comes at its full weight.
    val routine = after.state.routines.firstOrNull { it.id == workout.routineId && it.slots.any { slot -> slot.exerciseId == log.id } }
    val light = routine != null && (routine.lightNext || plan.lightNext)
    assertEquals("${log.id} is a lighter one", light, log.light)
    val settings = after.state.settings
    assertEquals(log.id, if (light) deloadWeight(plan.weight, log.equipment, settings.unit, settings.bar, plan.rules.reduction) else plan.weight, log.weight, 0.0)
}

/** Every weight a next workout could start at: whatever has a weight and an increment, wherever it is kept. */
private fun loads(step: Step): List<Double> {
    val found = mutableListOf<Double>()
    fun walk(element: JsonElement) {
        when (element) {
            is JsonObject -> {
                if ("weight" in element && "increment" in element) found += element.getValue("weight").jsonPrimitive.double
                // An entry is made for an exercise when it is first needed; the order of the keys must not matter.
                element.toSortedMap().values.forEach(::walk)
            }
            is JsonArray -> element.forEach(::walk)
            else -> Unit
        }
    }
    walk(StateJson.parseToJsonElement(encodeState(step.state)))
    step.model.nav.draftRoutine?.let { walk(StateJson.encodeToJsonElement(Routine.serializer(), it)) }
    step.model.undo.removedSlot?.let { walk(StateJson.encodeToJsonElement(Slot.serializer(), it.slot)) }
    return found
}
