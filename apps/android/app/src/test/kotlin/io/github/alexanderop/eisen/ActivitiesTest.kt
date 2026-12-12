package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.elm.Msg.Activities
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.feature.workout.*
import io.github.alexanderop.eisen.feature.timer.Activity
import io.github.alexanderop.eisen.feature.timer.DEFAULT_TIMERS
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.TimerSession
import org.junit.Assert.*
import org.junit.Test

class ActivitiesTest {
    private val mix = listOf(ActivityBlock("Cross trainer", 30), ActivityBlock("Boxing", 30), ActivityBlock("Jump rope", 15))

    private fun logged(): Step {
        var step = stepOf().send(Activities.Open)
        mix.forEachIndexed { index, block -> step = step.send(Activities.Put(index, block)) }
        return step.send(Activities.Save("Boxing mix"), id = "first")
    }

    @Test fun `one save per visit, independent copies, no strength or timer changes`() {
        val first = logged()
        assertTrue(Cmd.Save(first.state) in first.cmds)
        assertFalse(first.cmds.any { it is Cmd.Health })
        assertIgnored(first, Activities.Save())
        val restored = requireNotNull(decodeState(encodeState(first.state)))
        assertEquals(first.state, restored)
        val second = stepOf(restored).send(Activities.Repeat("first"))
            .send(Activities.Put(2, ActivityBlock("Jump rope", 10))).send(Activities.Save())
        assertEquals(listOf(70, 75), second.state.activitySessions.map { it.routine.minutes })
        assertEquals(mix, second.state.activityRoutines.single().blocks)
        assertEquals(2, trainingStats(second.state, LATER)?.lastWeek)
        assertEquals(1, trainingDays(second.model).count { it.trained })
        assertEquals(mapOf("Cross trainer" to 3600L, "Boxing" to 3600L, "Jump rope" to 1500L), trainingSeconds(second.state, LATER))
        assertTrue(trainingSeconds(second.state, LATER + WEEK_MILLIS).isEmpty())
        assertEquals(first.state.copy(activitySessions = second.state.activitySessions), second.state)
        val deleted = second.send(Activities.Delete("first"))
        assertEquals(1, trainingStats(deleted.state, LATER)?.lastWeek)
        val used = deleted.send(Activities.Open).send(Activities.Use("Boxing mix"))
        assertEquals(mix, used.model.activityDraft?.blocks)
        assertIgnored(used, Activities.Save("boxing MIX"))
        assertEquals(deleted.state.activitySessions, used.send(Activities.Forget("Boxing mix")).state.activitySessions)
    }

    @Test fun `replacing the sports in a repeat cannot mislabel the new session`() {
        val repeated = logged().send(Activities.Repeat("first"))
        val cleared = (1..3).fold(repeated) { step, _ -> step.send(Activities.Remove(0)) }
        val changed = cleared.send(Activities.Put(0, ActivityBlock("Swimming", 20))).send(Activities.Save())
        assertEquals("Swimming", changed.state.activitySessions.first().routine.name)
    }

    @Test fun `strength, short timers and manually logged activities share a single weekly breakdown`() {
        val lift = started().workout.copy(startedAt = LATER - 45 * 60_000, finishedAt = LATER)
        val timer = TimerSession("timer", "Intervals", DEFAULT_TIMERS.getValue(TimerMode.EMOM), 0, LATER, 35, 1, true, activity = Activity.BOXING)
        val state = logged().state.copy(history = listOf(lift), timerSessions = listOf(timer, timer.copy(id = "another")))
        assertEquals(4, trainingStats(state, LATER)?.lastWeek)
        val seconds = trainingSeconds(state, LATER)
        assertEquals(2700L, seconds["Strength"])
        assertEquals(1870L, seconds["Boxing"])
        assertEquals(7270L, seconds.values.sum())
    }

    @Test fun `invalid drafts and backups cannot inject extra sessions or unbounded durations`() {
        val open = stepOf().send(Activities.Open)
        assertIgnored(open, Activities.Save())
        assertIgnored(open, Activities.Put(-1, mix.first()))
        assertIgnored(open, Activities.Put(0, ActivityBlock(" ", 10)))
        for (minutes in listOf(0, -1, Int.MAX_VALUE)) assertIgnored(open, Activities.Put(0, ActivityBlock("Run", minutes)))
        val full = open.send(Activities.Put(0, ActivityBlock("Run", MAX_ACTIVITY_MINUTES)))
        assertIgnored(full, Activities.Put(1, mix.first()))
        assertIgnored(full.send(Activities.Remove(0)), Activities.Save())
        val saved = logged().state
        val invalid = ActivityRoutine("Bad", listOf(ActivityBlock("Run", Int.MAX_VALUE)))
        val dirty = saved.copy(
            activitySessions = saved.activitySessions + saved.activitySessions + ActivitySession("bad", LATER, invalid),
            activityRoutines = saved.activityRoutines + invalid,
        )
        assertEquals(saved, decodeState(encodeState(dirty)))
    }
}
