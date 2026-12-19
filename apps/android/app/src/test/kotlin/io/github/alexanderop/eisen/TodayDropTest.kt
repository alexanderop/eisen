package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import org.junit.Assert.*
import org.junit.Test

class TodayDropTest {
    private val grid = TodayLayout(listOf(listOf("steps", "weight"), listOf("protein", "time")))
    private val protein = TodaySlot(1, 0)

    @Test fun splitMergeAndInsertAtEitherEnd() {
        val split = grid.drop(protein, TodayDrop.NewRow(1))?.layout ?: error("No split")
        assertEquals(listOf(listOf("steps", "weight"), listOf("protein"), listOf("time")), split.rows)
        for (index in 0..2) {
            val joined = split.drop(protein, TodayDrop.Beside(TodaySlot(0, index)))
            val expected = mutableListOf("steps", "weight").apply { add(index, "protein") }
            assertEquals(listOf(expected, listOf("time")), joined?.layout?.rows)
            assertEquals(TodaySlot(0, index), joined?.landing)
        }
        assertEquals(grid, split.drop(protein, TodayDrop.Beside(TodaySlot(2, 0)))?.layout)
        assertEquals(listOf("steps", "weight", "protein", "time"),
            split.drop(protein, TodayDrop.Beside(TodaySlot(0, 2)))?.layout?.pins)
        assertEquals(listOf("steps", "time", "weight"), grid.insertCard(TodayDrop.Beside(TodaySlot(0, 1)), "time")?.layout?.rows?.first())
        assertNull(grid.drop(protein, TodayDrop.NewRow(-1)))
    }

    @Test fun movingAndResizingKeepRowsTogetherAndFillFromBelow() {
        assertEquals(grid.rows.reversed(), grid.drop(protein, TodayDrop.Row(0))?.layout?.rows)
        assertEquals(grid.rows.reversed(), grid.drop(TodaySlot(0, 0), TodayDrop.Row(2))?.layout?.rows)
        val first = TodaySlot(0, 0)
        val narrower = grid.drop(first, TodayDrop.Resize(3))?.layout
        assertEquals(listOf(listOf("steps", "weight", "protein"), listOf("time")), narrower?.rows)
        assertNull(narrower?.drop(TodaySlot(1, 0), TodayDrop.Beside(first)))
        assertEquals(listOf(listOf("steps"), listOf("weight", "protein"), listOf("time")),
            narrower?.drop(first, TodayDrop.Resize(1))?.layout?.rows)
        assertEquals(listOf("steps", "weight", "time"), grid.drop(protein, TodayDrop.Remove)?.layout?.pins)
    }

    @Test fun noDropLosesOrDuplicatesCardsEvenWithHolesAndRepeats() {
        val layout = TodayLayout(grid.rows + listOf(listOf("steps", "", "protein"), listOf("weight")))
        val slots = layout.rows.flatMapIndexed { r, row -> row.indices.map { TodaySlot(r, it) } }
        val boundaries = 0..layout.rows.size
        val targets = boundaries.map { TodayDrop.NewRow(it) } + boundaries.map { TodayDrop.Row(it) } +
            (1..3).map { TodayDrop.Resize(it) } + slots.map { TodayDrop.Swap(it) } +
            layout.rows.flatMapIndexed { r, row -> (0..row.size).map { TodayDrop.Beside(TodaySlot(r, it)) } }
        for (slot in slots) for (target in targets) {
            val changed = layout.drop(slot, target) ?: continue
            assertEquals(layout.cleaned().pins.sorted(), changed.layout.cleaned().pins.sorted())
            assertTrue(changed.layout.rows.all { it.size in 1..3 })
            if (target !is TodayDrop.Resize) assertEquals(layout[slot], changed.landing?.let { changed.layout[it] })
        }
    }

    @Test fun namedLayoutsAreIndependentSnapshotsAndSurvivePinEditsAndBackups() {
        val saved = stepOf().send(Msg.Home.SetLayout(grid, mapOf(" Morning " to grid, "" to grid)))
        val edited = saved.send(Msg.Home.SetLayout(TodayLayout()))
        assertEquals(mapOf("Morning" to grid), decodeState(backupJson(edited.state))?.todayPresets)
        assertEquals(emptyMap<String, TodayLayout>(), edited.send(Msg.Home.SetLayout(grid, emptyMap())).state.todayPresets)
    }
}
