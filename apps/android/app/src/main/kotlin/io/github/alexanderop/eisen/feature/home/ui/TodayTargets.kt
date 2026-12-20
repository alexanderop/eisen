package io.github.alexanderop.eisen.feature.home.ui

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.TodayLayout
import io.github.alexanderop.eisen.core.ui.Haptic
import io.github.alexanderop.eisen.core.ui.Haptics
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class Handle { CARD, ROW, WIDTH }
internal data class Grab(val slot: TodaySlot, val handle: Handle)

private fun TodayLayout.containsSlot(slot: TodaySlot) = rows.getOrNull(slot.row)?.getOrNull(slot.column) != null

/** A gap belongs to the nearest visible card. Wrapped and hidden cards keep their logical addresses. */
internal fun TodayLayout.targetAt(
    grab: Grab, point: Offset, bounds: Map<TodaySlot, Rect>, edge: Float,
): TodayDrop? {
    val (slot, rect) = bounds.entries.minByOrNull { (_, box) ->
        val dx = point.x - point.x.coerceIn(box.left, box.right)
        val dy = point.y - point.y.coerceIn(box.top, box.bottom)
        dx * dx + dy * dy
    } ?: return null
    // An inserted preview row can still be placed for one frame when edge scrolling resumes.
    if (!containsSlot(slot)) return null
    if (point.y !in (rect.top - edge * 2)..(rect.bottom + edge * 2)) return null
    val before = point.y < rect.center.y
    val boundary = slot.row + if (before) 0 else 1
    if (grab.handle == Handle.ROW) return TodayDrop.Row(boundary)
    if (abs(point.y - rect.center.y) >= rect.height / 2 - minOf(edge, rect.height * .22f)) {
        return TodayDrop.NewRow(boundary)
    }
    val beside = abs(point.x - rect.center.x) >= rect.width / 2 - minOf(edge * 1.4f, rect.width * .26f)
    if (beside && this[slot].isNotEmpty()) {
        // A full row has no insertion target. Never turn a failed insertion into a swap.
        if (rows[slot.row].size == 3 && grab.slot.row != slot.row) return null
        return TodayDrop.Beside(slot.copy(column = slot.column + if (point.x < rect.center.x) 0 else 1))
    }
    return TodayDrop.Swap(slot)
}

internal class TodayDrag(val layout: TodayLayout, private val haptics: Haptics, val dp: Float) {
    var viewport: LayoutCoordinates? = null
    var trash: LayoutCoordinates? = null
    val slots = mutableMapOf<TodaySlot, LayoutCoordinates>()
    val handles = mutableMapOf<Grab, LayoutCoordinates>()
    // Only the original grid can supply drop targets, even during the first frame after scrolling.
    var showingOriginal = true
    private var scrolled = false
    private var anchors = emptyMap<TodaySlot, Rect>()
    var grab by mutableStateOf<Grab?>(null)
    var target by mutableStateOf<TodayDrop?>(null)
    var change by mutableStateOf<TodayChange?>(null)
    var finger by mutableStateOf(Offset.Zero)
    var start = Offset.Zero
    var moved by mutableStateOf(false)
    val removing get() = target == TodayDrop.Remove
    val preview get() = if (removing) null else change

    fun onHandle(item: Grab, at: Offset): Boolean {
        val point = viewport?.takeIf { it.isAttached }?.localToRoot(at) ?: return false
        return handles[item]?.takeIf { it.isAttached }?.boundsInRoot()?.contains(point) == true
    }

    fun hit(at: Offset): Grab? {
        val point = viewport?.takeIf { it.isAttached }?.localToRoot(at) ?: return null
        handles.entries.firstOrNull { (item, coords) ->
            layout.containsSlot(item.slot) && coords.isAttached && coords.boundsInRoot().contains(point)
        }?.let { return it.key }
        val slot = slots.entries.firstOrNull { (slot, coords) ->
            layout.containsSlot(slot) && coords.isAttached && coords.boundsInRoot().contains(point)
        }?.key
        return slot?.let { Grab(it, Handle.CARD) }
    }

    private fun capture() {
        anchors = slots.mapNotNull { (slot, coords) ->
            if (!coords.isAttached) return@mapNotNull null
            val rect = coords.boundsInRoot()
            if (rect.height > 0 && rect.width > 0) slot to rect else null
        }.toMap()
    }

    /** Repeated cards are interchangeable visually. Keep a stationary copy in its own place. */
    fun origin(slot: TodaySlot): Rect? {
        val result = preview ?: return null
        val key = result.layout.rows.getOrNull(slot.row)?.getOrNull(slot.column) ?: return null
        if (result.landing == slot && grab?.handle == Handle.CARD) return grab?.let { anchors[it.slot] }
        if (layout.rows.getOrNull(slot.row)?.getOrNull(slot.column) == key) return anchors[slot]
        return anchors.entries.firstOrNull { (old, _) -> layout.rows.getOrNull(old.row)?.getOrNull(old.column) == key }?.value
    }

    fun begin(item: Grab, at: Offset) {
        grab = item
        start = at
        finger = at
        capture()
    }

    // Hit the original rectangles while the preview reflows. Moving cards must never chase the finger.
    fun retarget(scrolling: Boolean = false) {
        val item = grab ?: return
        val point = viewport?.takeIf { it.isAttached }?.localToRoot(finger) ?: return
        // Layout coordinates are placed after scrollBy returns. Read them on the next input,
        // once the original rows have been placed again, including at the end of the list.
        if (scrolling) scrolled = true
        else if (scrolled && showingOriginal) {
            capture()
            scrolled = false
        }
        val next = when {
            item.handle == Handle.WIDTH -> {
                val steps = ((start.x - finger.x) / (52 * dp)).roundToInt()
                val count = layout.rows[item.slot.row].size
                TodayDrop.Resize((count + steps).coerceIn(1, 3)).takeUnless { it.columns == count }
            }
            item.handle == Handle.CARD && trash?.takeIf { it.isAttached }?.boundsInRoot()?.contains(point) == true ->
                TodayDrop.Remove
            scrolling || finger.x !in 0f..(viewport?.size?.width ?: 0).toFloat() ||
                finger.y !in 0f..(viewport?.size?.height ?: 0).toFloat() -> null
            else -> layout.targetAt(item, point, anchors, 24 * dp)
        }
        if (target == next) return
        change = next?.let { layout.drop(item.slot, it) }
        if (change != null) haptics.perform(if (next == TodayDrop.Remove) Haptic.WARNING else Haptic.STEP)
        target = next.takeIf { change != null }
    }

    fun clear() {
        scrolled = false
        grab = null
        target = null
        change = null
        moved = false
        anchors = emptyMap()
    }
}
