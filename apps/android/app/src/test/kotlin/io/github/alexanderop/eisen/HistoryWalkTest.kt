package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.feature.timer.Activity
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Tab
import io.github.alexanderop.eisen.app.elm.HistoryView
import io.github.alexanderop.eisen.app.elm.TimerState
import org.junit.Assert.assertTrue
import org.junit.Test
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.elm.WorkoutEvent
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.TimerSession
import io.github.alexanderop.eisen.feature.timer.DEFAULT_TIMERS
import io.github.alexanderop.eisen.feature.timer.wod.WOD_LIBRARY

/**
 * Now and then a Msg of "What was it?": a chip on the result, the history's sheet opened, closed or a chip in it,
 * for a timer that is filed or one that is gone. Null most of the time: the walk's own Msg comes then.
 */
internal fun activityMsg(model: Model, side: java.util.Random): Msg? {
    val timers = model.state.timerSessions
    val any = timers.getOrNull(side.nextInt(timers.size + 1))?.id ?: "gone"
    val activity = (Activity.entries + null)[side.nextInt(Activity.entries.size + 1)]
    val shown = (model.timer as? TimerState.Finished)?.session
    return when {
        shown != null && side.nextInt(3) == 0 -> Msg.Timer.SetActivity(if (side.nextInt(5) == 0) any else shown.id, activity)
        model.nav.tab == Tab.HISTORY && side.nextInt(3) == 0 -> when (side.nextInt(4)) {
            // Progress opens on Overview. A timer can only be classified from the training log.
            0 -> if (model.nav.history == HistoryView.LOG) Msg.History.OpenActivity(any) else Msg.Nav.OpenTrainingLog
            1 -> Msg.History.OpenActivity(any)
            2 -> Msg.History.CloseActivity
            else -> Msg.Timer.SetActivity(any, activity)
        }
        side.nextInt(40) == 0 -> Msg.Timer.SetActivity(any, activity)
        else -> null
    }
}

/**
 * The History tab, from the history walk's own dice: the tab and its views (Progress opens on Overview, the training
 * log is a route of its own), Back, a workout of the log corrected, deleted and put back, and now and then an interval
 * timer run to its result, so the result's chips have a timer to name.
 */
private fun historyMsg(model: Model, dice: java.util.Random): Msg {
    fun <T> pick(items: List<T>): T = items[dice.nextInt(items.size)]
    if (model.pendingStart != null) return Msg.Rest.NotificationPermission(dice.nextBoolean())
    if (model.timer != null) {
        return pick(listOf(Msg.Timer.Tick, Msg.Timer.Finish, Msg.Timer.End, Msg.Timer.SaveAndEnd, Msg.Timer.Done, Msg.Timer.DontCount, Msg.Nav.Back))
    }
    val history = model.state.history
    val workoutId = history.getOrNull(dice.nextInt(history.size + 1))?.id ?: "gone"
    val choices: List<() -> Msg> = listOf(
        { Msg.Nav.SelectTab(Tab.HISTORY) }, { Msg.Nav.SelectTab(Tab.HISTORY) }, { Msg.Nav.SelectTab(pick(Tab.entries)) },
        { Msg.Nav.ShowHistory(pick(HistoryView.entries)) }, { Msg.Nav.OpenTrainingLog }, { Msg.Nav.Back },
        { Msg.History.Edit(workoutId, history.firstOrNull { it.id == workoutId }?.exercises.orEmpty().reversed()) },
        { Msg.History.Delete(workoutId, dice.nextBoolean()) }, { Msg.History.UndoDelete },
        { model.undo.deletedWorkout?.let { Msg.History.Restore(it.workout, dice.nextInt(history.size + 2) - 1) } ?: Msg.History.UndoDelete },
        { Msg.Timer.Open(pick(listOf(TimerMode.FOR_TIME, TimerMode.TABATA, TimerMode.EMOM))) }, { Msg.Timer.Start },
    )
    return pick(choices)()
}

/** An hour apart, three workouts in the log, then four timers filed, one of them a WOD's; the walk starts after them. */
private val logged: AppState = (1..3).fold(stepOf()) { step, i ->
    val at = i * HOUR
    step.send(Msg.Workout(WorkoutEvent.Start), now = at, id = "w$i").send(Msg.Workout(WorkoutEvent.TapSet(0, 0)), now = at + 60_000)
        .send(Msg.Workout(WorkoutEvent.RequestFinish), now = at + 120_000).send(Msg.Workout(WorkoutEvent.Confirm), now = at + 120_000)
}.state.copy(
    timerSessions = listOf(TimerMode.TABATA, TimerMode.EMOM, TimerMode.AMRAP).mapIndexed { i, mode ->
        TimerSession("t$i", mode.title, DEFAULT_TIMERS.getValue(mode), 4 * HOUR + i * 600_000, 4 * HOUR + i * 600_000 + 60_000, 60, 1, true)
    } + TimerSession("t9", WOD_LIBRARY.first().name, DEFAULT_TIMERS.getValue(TimerMode.FOR_TIME), 5 * HOUR, 5 * HOUR + 60_000, 60, 1, true, wodId = WOD_LIBRARY.first().id),
)

/**
 * The History tab on a walk of its own: "What was it?" on a timer's result and in the log, and the log of workouts
 * corrected, deleted and put back. [activityMsg] has the dice it has in the app's walk; the rest comes from [historyMsg].
 * No food or weight Msg comes, so a change there moves none of these counts; UpdateTest's walk mixes them with the rest.
 */
class HistoryWalkTest {
    @Test fun `the history reaches every flow on a walk of its own`() {
        val reached = Reached()
        for (seed in 1L..HISTORY_SEEDS) {
            val side = java.util.Random(seed * 7_919)
            val dice = java.util.Random(seed)
            val walker = Walker(logged, reached)
            var now = 6 * HOUR
            repeat(HISTORY_TURNS) { turn ->
                now += dice.nextInt(120_000).toLong()
                walker.go(Sent(activityMsg(walker.model, side) ?: historyMsg(walker.model, dice), now, "h$seed-$turn"))
            }
        }
        with(reached) {
            assertTrue("only $activitiesSet activities were set", activitiesSet >= 100)
            assertTrue("only $sheets sheets opened in the history", sheets >= 5)
            assertTrue("only $historyEdited workouts of the log were corrected", historyEdited >= 50)
            assertTrue("only $historyDeleted workouts were deleted", historyDeleted >= 50)
            assertTrue("only $historyRestored workouts were put back", historyRestored >= 20)
        }
    }
}

private const val HOUR = 3_600_000L
private const val HISTORY_SEEDS = 60L
private const val HISTORY_TURNS = 300
