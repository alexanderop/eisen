package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import org.junit.Assert.*
import org.junit.Test

class TodayLayoutTest {
    @Test fun bonusNeverChartsFoodIntake() {
        val model = stepOf().model
        val tile = sectionTile(model, todayView(model), TodaySection.BONUS) { "" }
        assertNull(tile.fraction)
        assertEquals("No bonus yet", tile.value)
    }

    @Test fun changingWidthsPreservesCardOrderAndEveryCopy() {
        val original = TodayLayout(listOf(listOf("steps", "protein", "steps"), listOf("@food")))
        val smaller = original.resizeRow(0, 1)
        assertEquals(listOf(listOf("steps"), listOf("protein", "steps"), listOf("@food")), smaller.rows)
        assertEquals(listOf("steps", "", ""), smaller.resizeRow(0, 3).rows.first())
        for (size in 1..3) {
            val changed = original.resizeRow(0, size).cleaned()
            assertEquals(original.rows.flatten(), changed.rows.flatten())
            assertTrue(changed.rows.all { it.size in 1..3 })
        }
        val swapped = smaller.swap(TodaySlot(0, 0), TodaySlot(2, 0))
        assertEquals(listOf("@food"), swapped.rows.first())
        assertEquals(swapped, swapped.moveRow(2, 0).moveRow(0, 2))
        assertEquals(smaller, smaller.swap(TodaySlot(1, 0), TodaySlot(5, 0)))
    }

    @Test fun customizedRowsOwnPinsIncludingDuplicatesWithoutChangingOtherRows() {
        val initial = stepOf().send(Msg.Home.SetCards(listOf("sessions", "weight", "sessions")))
        val layout = originalToday(initial.state.pinnedToday, weigh = false)
        val edited = initial.send(Msg.Home.SetLayout(layout))
        assertEquals(initial.state.todayCards, edited.state.pinnedToday)
        assertNull(edited.state.todayCards)
        val cards = progressCards(edited.model)
        val replaced = edited.send(cards.editPin(2, "steps"))
        assertEquals(listOf("sessions", "weight", "steps"), replaced.state.pinnedToday)
        assertEquals(listOf("weight", "steps"), replaced.state.todayLayout?.rows?.get(3))
        val one = edited.send(cards.editPin(0, null))
        assertEquals(listOf("weight", "sessions"), one.state.pinnedToday)
        val unpinned = edited.send(cards.toggle("sessions"))
        assertEquals(listOf("weight"), unpinned.state.pinnedToday)
        val pinned = unpinned.send(progressCards(unpinned.model).toggle("steps"))
        assertEquals(listOf("steps"), pinned.state.todayLayout?.rows?.last())
        assertEquals(unpinned.state.todayLayout?.rows, pinned.state.todayLayout?.rows?.dropLast(1))
        assertEquals(pinned.state.todayLayout, decodeState(backupJson(pinned.state))?.todayLayout)
    }

    @Test fun weighInPreferencesRespectTheRestOfTheLayout() {
        val initial = stepOf().send(Msg.Home.SetLayout(TodayPreset.FOOD.layout()))
        val hidden = initial.send(Msg.Home.Preferences("Ada", false))
        assertEquals(listOf("@bonus", "steps"), hidden.state.todayLayout?.rows?.get(2))
        val added = hidden.send(Msg.Home.Preferences("Ada", true))
        assertEquals(listOf("@weigh"), added.state.todayLayout?.rows?.last())
        val renamed = added.send(Msg.Home.Preferences("Alice", true))
        assertEquals(added.state.todayLayout, renamed.state.todayLayout)
        assertFalse(initial.send(Msg.Home.SetLayout(TodayPreset.BLANK.layout())).state.morningWeighIn)
    }

    @Test fun presetsOnlyUseAvailableCardsAndBlankSurvivesRestore() {
        val before = stepOf()
        val cards = progressCards(before.model)
        assertNull(decodeState(backupJson(before.state))?.todayLayout)
        for (preset in TodayPreset.entries) {
            val layout = preset.layout()
            assertTrue(layout.rows.all { it.size in 1..3 })
            for (key in layout.rows.flatten()) assertTrue(key, key in cards.byKey || TodaySection.of(key) != null)
            val state = before.send(Msg.Home.SetLayout(layout)).state
            assertEquals(layout, decodeState(backupJson(state))?.todayLayout)
        }
        val malformed = TodayLayout(listOf(listOf("", " ", "a".repeat(257)), listOf("steps", "time", "weight", "energy")))
        assertEquals(listOf(listOf("steps", "time", "weight"), listOf("energy")),
            decodeState(backupJson(before.state.copy(todayLayout = malformed)))?.todayLayout?.rows)
    }

    @Test fun changingOneSlotPreservesUnrelatedHolesAndRejectsAnOversizedRow() {
        val grid = TodayLayout(listOf(listOf("weight", ""), listOf("fat", "steps")))
        val added = grid.addOrReplace(TodaySlot(1, 2), "protein")
        assertEquals(added, added.addOrReplace(TodaySlot(1, 3), "time"))
        assertEquals(grid, added.removeCard(TodaySlot(1, 2)))
        assertEquals(grid, grid.addOrReplace(TodaySlot(2, 0), "steps").removeCard(TodaySlot(2, 0)))
    }
}
