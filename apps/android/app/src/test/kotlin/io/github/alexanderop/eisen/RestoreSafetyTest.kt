package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.freshState
import org.junit.Assert.*
import org.junit.Test

class RestoreSafetyTest {
    @Test fun `a slow backup cannot overwrite a workout started while reading or undo an erase`() {
        val pending = stepOf().send(Msg.Data.Restore("content://slow"))
        val result = Msg.Data.BackupRead(encodeState(stepOf().send(Msg.Routines.Add()).state), "w2")
        assertIgnored(pending.send(WorkoutEvent.Start), result)
        assertIgnored(pending.send(Msg.Data.Reset), result)
    }

    @Test fun `only the newest restore can finish and only once`() {
        val first = stepOf().send(Msg.Data.Restore("content://a"), id = "first")
        val second = first.send(Msg.Data.Restore("content://b"), id = "second")
        val text = encodeState(freshState())
        assertIgnored(second, Msg.Data.BackupRead(text, "first"))
        val result = Msg.Data.BackupRead(text, "second")
        val restored = second.send(result)
        assertEquals(BACKUP_RESTORED, restored.model.dataNotice)
        assertIgnored(restored, result)
    }

    @Test fun `duplicate list keys in a backup cannot replace the current workout`() {
        val state = freshState()
        val routine = state.routines.first()
        val workout = started().workout
        val before = started()
        for (invalid in listOf(
            state.copy(routines = listOf(routine, routine)),
            state.copy(routines = listOf(routine.copy(slots = routine.slots + routine.slots.first()))),
            state.copy(history = listOf(workout, workout)),
            state.copy(active = workout.copy(exercises = workout.exercises + workout.exercises.first())),
        )) {
            val after = before.send(Msg.Data.Import(encodeState(invalid)))
            assertSame(before.state, after.state)
            assertTrue(after.cmds.isEmpty())
            assertNotEquals(BACKUP_RESTORED, after.model.dataNotice)
        }
    }
}
