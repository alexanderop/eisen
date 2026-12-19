package io.github.alexanderop.eisen

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.TodayLayout
import io.github.alexanderop.eisen.feature.home.ui.Grab
import io.github.alexanderop.eisen.feature.home.ui.Handle
import io.github.alexanderop.eisen.feature.home.ui.targetAt
import org.junit.Assert.*
import org.junit.Test

class TodayTargetsTest {
    private val grid = TodayLayout(listOf(listOf("steps"), listOf("protein")))
    private val grab = Grab(TodaySlot(1, 0), Handle.CARD)
    private val card = Rect(10f, 20f, 310f, 140f)

    @Test fun centersSwapSidesInsertAndVerticalEdgesSplit() {
        val first = TodaySlot(0, 0)
        fun hit(x: Float, y: Float) = grid.targetAt(grab, Offset(x, y), mapOf(first to card), 24f)
        assertEquals(TodayDrop.Swap(first), hit(160f, 80f))
        assertEquals(TodayDrop.Beside(first), hit(18f, 80f))
        assertEquals(TodayDrop.Beside(TodaySlot(0, 1)), hit(302f, 80f))
        assertEquals(TodayDrop.NewRow(0), hit(160f, 30f))
        assertEquals(TodayDrop.NewRow(1), hit(160f, 135f))
        assertNull(hit(160f, 260f))
    }

    @Test fun aPreviewOnlySlotIsNeverADestinationWhenScrollingResumes() {
        for (slot in listOf(TodaySlot(2, 0), TodaySlot(0, 1))) {
            for (point in listOf(Offset(12f, 80f), card.center, Offset(160f, 21f))) {
                assertNull(grid.targetAt(grab, point, mapOf(slot to card), 24f))
            }
        }
    }
}
