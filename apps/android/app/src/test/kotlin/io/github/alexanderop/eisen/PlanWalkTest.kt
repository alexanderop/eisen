package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DAY = 86_400_000L

/** The week plan: built, moved, started, taken back, with targets of every kind. */
internal fun planMsg(model: Model, dice: java.util.Random): Msg {
    fun <T> pick(items: List<T>): T = items[dice.nextInt(items.size)]
    val today = planningToday(model)
    val visits = plannedWeek(model, today).flatMap { it.visits }.map { it.occurrence }
    val due = visits.filter { it.entry.day == today }
    val targets = planOptions(model).map { it.target } + recentPlans(model) + PlanTarget(DRAFT_KEY, false, cardio = CardioPlan(chosen = "Running")) + PlanTarget("gone", true)
    val target = pick(targets)
    val day = today + dice.nextInt(5) - 1
    if (due.isNotEmpty() && dice.nextInt(3) > 0) return Msg.Planning.Start(pick(due), dice.nextBoolean())
    return when (dice.nextInt(12)) {
        0, 1, 2 -> Msg.Planning.Build(List(1 + dice.nextInt(3)) { PlanChange(day + it, pick(targets), minute = pick(listOf(null, 600))) }.distinctBy { it.day }, pick(listOf(null, null, 1, 4, 99)))
        3 -> Msg.Planning.Schedule(day, target.fitMinutes(model, pick(listOf(null, 20))), pick(listOf(0, 1, 2)))
        4, 5 -> visits.ifEmpty { null }?.let { pick(it) }?.let { Msg.Planning.Change(it, it.entry.copy(day = day, target = pick(listOf(it.entry.target, target)))) } ?: Msg.Planning.Undo
        6 -> Msg.Planning.Remove(pick(model.state.plan.map { it.id } + "gone"))
        7 -> Msg.Planning.RemoveGroup(pick(model.state.plan.mapNotNull { it.group } + "gone"))
        8 -> Msg.Planning.Rest(day, dice.nextBoolean())
        9 -> Msg.Planning.Goals(WeeklyGoals(workouts = dice.nextInt(8), sports = listOf(SportGoal("Boxing", 2))))
        else -> Msg.Planning.Undo
    }
}

private val blocks = listOf(
    ActivityBlock("Running", 30), ActivityBlock("Boxing", 5), ActivityBlock("Strength", 20), ActivityBlock("Cross trainer", 5),
    guidedBlock("Circuit", SessionGuide("For Time", 1200, listOf("10 squats"), rounds = 3, work = 1200)),
)

/** An activity put together, trained live from any screen, and kept, repeated or thrown away. */
internal fun liveMsg(model: Model, dice: java.util.Random): Msg {
    fun <T> pick(items: List<T>): T = items[dice.nextInt(items.size)]
    if (model.state.liveTraining?.reviewing == false) {
        return pick(listOf(
            Msg.Live.Round(pick(listOf(-1, 1))), Msg.Live.Tick, Msg.Live.Tick, Msg.Live.Pause, Msg.Live.Resume, Msg.Live.Next, Msg.Live.Skip, Msg.Live.Minimise, Msg.Live.Inspect, Msg.Live.Return,
            Msg.Live.Finish, Msg.Live.Discard, Msg.Live.Voice(dice.nextBoolean()), Msg.Live.Add(pick(blocks), dice.nextBoolean()), Msg.Live.ChangeNext(pick(blocks)),
            Msg.Live.Sets(listOf(StrengthSet("Bench Press", 8, 60_000))), Msg.App.Foreground(dice.nextBoolean()), Msg.App.Background,
        ))
    }
    val draft = model.activityDraft
    if (draft != null) {
        val at = dice.nextInt(draft.blocks.size + 1)
        return pick(listOf(
            Msg.Activities.Insert(at, listOf(pick(blocks))), Msg.Activities.Put(at, pick(blocks)), Msg.Activities.Remove(at), Msg.Activities.Move(at, 0), Msg.Activities.CardioBoxing,
            Msg.Live.Start(), Msg.Live.Start(), Msg.Live.Start(), Msg.Activities.Save(), Msg.Activities.Save("Mix ${dice.nextInt(3)}", dice.nextBoolean()), Msg.Activities.Close,
            Msg.Activities.Use(model.state.activityRoutines.firstOrNull()?.name ?: "gone"),
        ))
    }
    val session = pick(model.state.activitySessions.map { it.id } + "gone")
    return pick(listOf(
        Msg.Activities.Open, Msg.Activities.Open, Msg.Activities.Open, Msg.Activities.Plan, Msg.Activities.Repeat(session), Msg.Activities.Delete(session), Msg.Activities.UndoDelete,
        Msg.Activities.Forget(model.state.activityRoutines.firstOrNull()?.name ?: "gone"),
    ))
}

/** What moves a weight: a routine's own load and rules, lighter sessions, the unit, Settings mid-workout, sets done and workouts finished. */
internal fun loadMsg(model: Model, dice: java.util.Random): Msg {
    fun <T> pick(items: List<T>): T = items[dice.nextInt(items.size)]
    val state = model.state
    val routine = pick(state.routines)
    val lift = pick(listOf("bench", "hackSquat", "row", "deadlift", "dips"))
    val logs = state.active?.exercises.orEmpty()
    val open = logs.flatMapIndexed { at, log -> log.sets.indices.filter { log.sets[it] == null }.map { at to it } }.firstOrNull()
    if (model.finish != null) return pick(listOf(Msg.Home.DismissSummary, Msg.Nav.Back))
    if (open != null && dice.nextInt(3) > 0) return Msg.Workout(WorkoutEvent.LogReps(open.first, open.second, logs[open.first].targetReps ?: dice.nextInt(3)))
    if (logs.isNotEmpty() && dice.nextInt(2) == 0) {
        val at = dice.nextInt(logs.size)
        return pick(listOf(
            Msg.Workout(WorkoutEvent.FinishReviewed), Msg.Workout(WorkoutEvent.SetWorkingWeight(logs[at].id, dice.nextInt(60) * 2.5)),
            Msg.Workout(WorkoutEvent.RemoveExercise(at)), Msg.Workout(WorkoutEvent.AddExercise(lift)), Msg.Workout(WorkoutEvent.AddSet(logs[at].id)),
            Msg.WorkoutScreen.LogSet(logs[at].id, 0, dice.nextInt(8), dice.nextInt(60) * 2.5, dice.nextBoolean()), Msg.WorkoutScreen.ClearSet(logs[at].id, 0),
        ))
    }
    val plan = state.planFor(routine.id, lift)
    return pick(listOf(
        Msg.Routines.SetLoad(routine.id, lift, dice.nextInt(60) * 2.5), Msg.Routines.SetLoad(routine.id, lift, 20.0 + dice.nextInt(60) * 2.5),
        Msg.Settings.LiftPlan(routine.id, lift, plan.copy(lightNext = dice.nextBoolean(), rules = pick(listOf(LiftRules(), LiftRules(LiftMode.RANGE), LiftRules(LiftMode.MANUAL))))),
        Msg.Settings.SetUnit(pick(WeightUnit.entries)), Msg.Workout(WorkoutEvent.Start), Msg.Workout(WorkoutEvent.Forget),
        Msg.Routines.Begin(state.history.firstOrNull()?.id), model.nav.draftRoutine?.let { Msg.Routines.Save(it.id, dice.nextBoolean()) } ?: Msg.Routines.Begin(),
        Msg.Routines.StartEmpty(lift), Msg.Routines.RemoveSlot(routine.id, lift), Msg.Routines.UndoRemoveSlot,
    ))
}

/** Two routines that lift the bench differently, so each has a weight of its own. */
internal val ownLoads: AppState = freshState(WeightUnit.KG).let { fresh ->
    fresh.copy(routines = fresh.routines.mapIndexed { at, routine ->
        routine.copy(slots = listOf(Slot("bench", 2, if (at == 0) 5 else 8), Slot("row", 2, 5), Slot("dips", 1, null)))
    })
}

/**
 * Plans, live sessions and working weights on a walk of their own, days apart, so a repeating plan comes round again
 * after its workout was finished. UpdateTest's walk mixes them with the rest of the app.
 */
class PlanWalkTest {
    @Test fun `plans, live sessions and working weights keep the rules over weeks`() {
        val reached = Reached()
        var plannedStarts = 0
        var repeats = 0
        var lives = 0
        for (seed in 1L..PLAN_SEEDS) {
            val dice = java.util.Random(seed)
            val walker = Walker(ownLoads, reached)
            var now = 100 * DAY
            var started = 0
            repeat(PLAN_TURNS) { turn ->
                if (walker.model.state.active == null && dice.nextInt(12) == 0) {
                    // The next day: Today looks at the clock as it comes on screen.
                    now += DAY
                    walker.go(Sent(Msg.Home.Refresh, now, "p$seed-$turn-day"))
                }
                now += dice.nextInt(120_000).toLong()
                // A day passes only between workouts, so today's visit is often still to be started.
                val due = walker.model.state.active == null && walker.model.activityDraft == null && plannedWeek(walker.model, planningToday(walker.model)).first().visits.any { !it.done }
                val msg = if (due && dice.nextInt(3) == 0) planMsg(walker.model, dice) else when (dice.nextInt(20)) {
                    in 0..5 -> planMsg(walker.model, dice)
                    in 6..9 -> liveMsg(walker.model, dice)
                    10 -> if (dice.nextInt(12) == 0) Msg.Data.Reset else Msg.Rest.NotificationPermission(dice.nextBoolean())
                    else -> loadMsg(walker.model, dice)
                }
                val before = walker.model.state
                walker.go(Sent(msg, now, "p$seed-$turn"))
                val after = walker.model.state
                if (msg is Msg.Planning.Start && after.active != null && before.active == null) { plannedStarts++; if (++started > 1) repeats++ }
                if (before.liveTraining == null && after.liveTraining != null) lives++
            }
        }
        assertTrue("only $plannedStarts planned workouts started", plannedStarts >= 60)
        assertTrue("only $repeats of them after an earlier one", repeats >= 20)
        assertTrue("only $lives live sessions started", lives >= 50)
        assertTrue("only ${reached.finished} workouts finished", reached.finished >= 100)
    }
}

private const val PLAN_SEEDS = 240L
private const val PLAN_TURNS = 400
