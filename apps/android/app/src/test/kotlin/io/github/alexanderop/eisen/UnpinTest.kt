package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import org.junit.Assert.*
import org.junit.Test

class UnpinTest {
    private val grid = TodayLayout(
        listOf(listOf("@workout"), listOf("steps", "weight", "steps"), listOf("steps"), listOf("@food", "protein")),
        artwork = false, level = false,
    )
    private val dismiss = UiEvent.DismissSnackbar(TODAY_SNACKBAR)

    private fun Step.offer() = uiEvents.filterIsInstance<UiEvent.Snackbar>().singleOrNull()
    private fun Step.toggle(key: String) = send(progressCards(model).toggle(key))
    private fun Step.unpin(index: Int) = send(progressCards(model).editPin(index, null))

    private fun assertUndone(before: Step, unpinned: Step) {
        val offer = requireNotNull(unpinned.offer())
        assertEquals("Undo", offer.actionLabel)
        val back = unpinned.send(requireNotNull(offer.onAction))
        assertEquals(before.state, back.state)
        assertTrue(Cmd.Save(before.state) in back.cmds)
        assertIgnored(back, Msg.Home.UndoUnpin)
    }

    @Test fun undoRestoresPinsOfTheAdaptivePageInOrder() {
        val pins = stepOf().send(Msg.Home.SetCards(listOf("sessions", "weight", "sessions", "steps")))
        assertNull(pins.offer())
        val one = pins.unpin(2)
        assertEquals(listOf("sessions", "weight", "steps"), one.state.todayCards)
        assertEquals("Weekly goal removed from Today", one.offer()?.text)
        assertUndone(pins, one)
        val all = pins.toggle("sessions")
        assertEquals("2 copies of Weekly goal removed from Today", all.offer()?.text)
        assertUndone(pins, all)
    }

    @Test fun undoRestoresRowsWidthsAndCopiesOfACustomGrid() {
        val saved = stepOf().send(Msg.Home.SetLayout(grid))
        assertNull(saved.offer())
        // The copy in the middle of a full row, the row of its own and every copy at once.
        for (index in 0..4) assertUndone(saved, saved.unpin(index))
        val all = saved.toggle("steps")
        assertEquals(listOf(listOf("@workout"), listOf("weight"), listOf("@food", "protein")), all.state.todayLayout?.rows)
        assertUndone(saved, all)
    }

    @Test fun undoAlsoRestoresAPinWhoseExerciseIsGone() {
        val pins = stepOf().send(Msg.Home.SetCards(listOf("lift:deleted:LOAD", "steps", "weight")))
        val one = pins.toggle("steps")
        assertEquals("Steps removed from Today", one.offer()?.text)
        assertUndone(pins, one)
    }

    @Test fun aLaterEditOfTodayEndsTheOffer() {
        val saved = stepOf().send(Msg.Home.SetLayout(grid))
        val unpinned = saved.toggle("steps")
        val edits = listOf(
            progressCards(unpinned.model).toggle("volume"),
            Msg.Home.SetLayout(TodayPreset.BLANK.layout()),
            Msg.Home.Preferences("", weighIn = true),
            Msg.Data.Reset,
        )
        for (edit in edits) {
            val changed = unpinned.send(edit)
            assertTrue("$edit", dismiss in changed.uiEvents)
            assertIgnored(changed, Msg.Home.UndoUnpin)
        }
        // Other data may change meanwhile. It stays when the pins come back.
        val renamed = unpinned.send(Msg.Home.Preferences("Ada", weighIn = false))
        assertFalse(dismiss in renamed.uiEvents)
        val back = renamed.send(Msg.Home.UndoUnpin)
        assertEquals(grid, back.state.todayLayout)
        assertEquals("Ada", back.state.greetingName)
    }

    @Test fun onlyTheNewestUnpinComesBack() {
        val saved = stepOf().send(Msg.Home.SetLayout(grid))
        val first = saved.toggle("weight")
        val second = first.toggle("protein")
        assertFalse(dismiss in second.uiEvents)
        assertUndone(first, second)
    }

    @Test fun movingReplacingOrResizingIsNoUnpin() {
        val saved = stepOf().send(Msg.Home.SetLayout(grid))
        val edits = listOf(
            grid.moveRow(1, 2), grid.place(TodaySlot(1, 1), "volume"), grid.resizeRow(1, 1),
            grid.removeCard(TodaySlot(0, 0)), grid.removeCard(TodaySlot(1, 1)).copy(artwork = true),
        )
        for (edit in edits) {
            val changed = saved.send(Msg.Home.SetLayout(edit))
            assertNull("$edit", changed.offer())
            assertIgnored(changed, Msg.Home.UndoUnpin)
        }
    }
}
