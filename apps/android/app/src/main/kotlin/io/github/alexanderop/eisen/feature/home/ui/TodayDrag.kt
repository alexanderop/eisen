package io.github.alexanderop.eisen.feature.home.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.TodayLayout
import io.github.alexanderop.eisen.core.ui.*

internal class TodayEditing(
    val scroll: LazyListState,
    val selected: TodaySlot?,
    val showRows: Boolean,
    val reveal: Int?,
    val revealed: () -> Unit,
    val tap: (TodaySlot) -> Unit,
    val move: (TodaySlot) -> Unit,
    val rowTools: (Int) -> Unit,
    val drag: TodayDrag,
    val insert: (TodayDrop) -> Unit,
    val apply: (TodayChange, TodayDrop) -> Unit,
)

@Composable
internal fun rememberTodayDrag(layout: TodayLayout): TodayDrag {
    val haptics = rememberHaptics()
    val density = LocalDensity.current.density
    return remember(layout, haptics, density) { TodayDrag(layout, haptics, density) }
}

private val CardGrip = pathIcon("Card grip", "M9 5h.5M15 5h.5M9 12h.5M15 12h.5M9 19h.5M15 19h.5")

/** The card opens its actions. The grip offers the same moves with a tap or drag. */
@Composable
internal fun TodayTile(
    modifier: Modifier, drag: TodayDrag, editing: TodayEditing?, slot: TodaySlot, title: String, preview: Boolean,
    content: @Composable () -> Unit,
) {
    DisposableEffect(drag, slot) { onDispose { drag.slots.remove(slot) } }
    val tracked = modifier.onGloballyPositioned { drag.slots[slot] = it }
    if (editing == null) {
        Box(tracked) { FixedTodayItem(preview, content) }
        return
    }
    val landing = drag.preview?.landing
    val selected = if (drag.grab == null) slot == editing.selected else
        slot == landing || (drag.target is TodayDrop.Row && slot.row == landing?.row)
    val border = if (selected) EisenColors.Primary else EisenColors.Border
    val action = if (title.isEmpty()) "Add card" else "Edit $title"
    val origin = remember(drag, drag.preview, slot) { drag.origin(slot) }
    val motion = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val remaining = remember(origin, slot) { Animatable(if (origin == null) 0f else 1f) }
    LaunchedEffect(remaining) { if (origin != null) remaining.animateTo(0f, motion) }
    var center by remember { mutableStateOf(Offset.Zero) }
    val tile = if (origin == null) tracked else tracked.onGloballyPositioned {
        center = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f)
    }
    Box(tile.graphicsLayer {
        alpha = if (drag.preview == null && drag.grab?.slot == slot) 0.55f else 1f
        if (origin != null && center != Offset.Zero && size.width > 0) {
            val t = remaining.value
            translationX = (origin.center.x - center.x) * t
            translationY = (origin.center.y - center.y) * t
            scaleX = 1f + (origin.width / size.width - 1f) * t
        }
    }) {
        Box(Modifier.clearAndSetSemantics {}) { content() }
        Box(Modifier.matchParentSize().border(if (selected) 3.dp else 1.dp, border, MaterialTheme.shapes.large)
            .clickable(role = Role.Button) { editing.tap(slot) }
            .semantics {
                this.selected = selected
                contentDescription = "$action in row ${slot.row + 1}, position ${slot.column + 1}"
            })
        if (title.isNotEmpty()) {
            val grip = Grab(slot, Handle.CARD)
            DisposableEffect(drag, grip) { onDispose { drag.handles.remove(grip) } }
            IconButton(onClick = { editing.move(slot) },
                modifier = Modifier.align(Alignment.TopStart).onGloballyPositioned { drag.handles[grip] = it }) {
                Icon(CardGrip, "Move $title in row ${slot.row + 1}, position ${slot.column + 1}",
                    tint = EisenColors.MutedForeground)
            }
        }
    }
}

/** Fixed controls in the preview are decorative, including the shortcut back to an active session. */
@Composable
internal fun FixedTodayItem(preview: Boolean, content: @Composable () -> Unit) {
    if (!preview) content() else Box {
        Box(Modifier.clearAndSetSemantics {}) { content() }
        // Block taps on live controls while allowing the surrounding list to scroll.
        Box(Modifier.matchParentSize().pointerInput(Unit) {
            awaitEachGesture { awaitFirstDown(requireUnconsumed = false) }
        })
    }
}

/** The list owns the gesture so that scrolling the original card off screen cannot interrupt a drag. */
@Composable
internal fun TodayList(
    scroll: LazyListState, layout: TodayLayout, cards: ProgressCards, edit: ((TodaySlot?) -> Unit)?,
    editing: TodayEditing?, content: LazyListScope.(TodayDrag) -> Unit,
) {
    val haptics = rememberHaptics()
    val drag = editing?.drag ?: rememberTodayDrag(layout)
    val open by rememberUpdatedState(edit)
    val editor by rememberUpdatedState(editing)
    val input = if (edit == null && editing == null) Modifier else Modifier
        .onGloballyPositioned { drag.viewport = it }
        .pointerInput(drag) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val item = drag.hit(down.position) ?: return@awaitEachGesture
                val from = item.slot
                val card = item.handle == Handle.CARD
                if (card && layout[from].isEmpty()) return@awaitEachGesture
                val grip = drag.onHandle(item, down.position)
                val press = if (grip) down else awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                if (drag.hit(press.position) != item) return@awaitEachGesture
                press.consume()
                haptics.perform(Haptic.THRESHOLD)
                val editingNow = editor != null
                if (editingNow) drag.begin(item, press.position)
                var moved = false
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val touch = event.changes.singleOrNull { it.id == press.id } ?: break
                        if (touch.isConsumed || event.changes.size > 1) break
                        touch.consume()
                        if ((touch.position - press.position).getDistance() > viewConfiguration.touchSlop) moved = true
                        if (editingNow && moved) {
                            drag.finger = touch.position
                            drag.moved = true
                            drag.retarget()
                        }
                        if (!touch.pressed) {
                            when {
                                !editingNow && !moved -> open?.invoke(from)
                                !moved && grip && card -> editor?.move?.invoke(from)
                                !moved && grip -> editor?.rowTools?.invoke(from.row)
                                !moved -> editor?.tap?.invoke(from)
                                else -> drag.change?.let { change ->
                                    drag.target?.let { editor?.apply?.invoke(change, it) }
                                }
                            }
                            break
                        }
                    }
                } finally {
                    drag.clear()
                }
            }
        }
    Box(Modifier.fillMaxSize().then(input)) {
        LazyColumn(Modifier.fillMaxSize(), state = scroll, contentPadding = PaddingValues(bottom = ScreenBottom)) {
            content(drag)
        }
        drag.grab?.let { item ->
            val from = item.slot
            fun title(slot: TodaySlot): String {
                val key = layout[slot]
                return cards.cardName(key)
            }
            val label = when (val target = drag.target) {
                is TodayDrop.Swap -> if (layout[target.slot].isEmpty()) "Move ${title(from)}" else "Swap ${title(from)} with ${title(target.slot)}"
                is TodayDrop.NewRow -> "${title(from)} · Row ${(drag.change?.landing?.row ?: 0) + 1}"
                is TodayDrop.Beside -> "${title(from)} beside ${title(target.gap.copy(column = (target.gap.column - 1).coerceAtLeast(0)))}"
                is TodayDrop.Row -> "Move to row ${(drag.change?.landing?.row ?: 0) + 1}"
                is TodayDrop.Resize -> if (target.columns == 1) "Full width" else "${target.columns} cards per row"
                TodayDrop.Remove -> "Remove ${title(from)}"
                null -> when (item.handle) {
                    Handle.WIDTH -> "Drag left or right to resize"
                    Handle.ROW -> "Move row ${from.row + 1}"
                    Handle.CARD -> title(from)
                }
            }
            if (!drag.removing) DragLabel(drag, label)
            if (drag.moved && item.handle != Handle.WIDTH) ScrollAtEdges(drag, scroll)
        }
    }
}

@Composable
private fun DragLabel(drag: TodayDrag, label: String) {
    Surface(Modifier.widthIn(max = 280.dp).graphicsLayer {
        val width = drag.viewport?.size?.width ?: 0
        translationX = (drag.finger.x - size.width / 2).coerceIn(0f, (width - size.width).coerceAtLeast(0f))
        val above = drag.finger.y - size.height - 32.dp.toPx()
        translationY = if (above >= 0f) above else drag.finger.y + 32.dp.toPx()
    }, shape = MaterialTheme.shapes.large, color = EisenColors.Primary, contentColor = EisenColors.OnPrimary,
        shadowElevation = 8.dp) {
        Text(label, Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.labelLarge,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ScrollAtEdges(drag: TodayDrag, scroll: LazyListState) {
    val density = LocalDensity.current
    LaunchedEffect(drag, density) {
        // Do not scroll under a stationary finger at the centre of a compact card.
        val edge = with(density) { 28.dp.toPx() }
        val step = with(density) { 14.dp.toPx() }
        while (drag.moved) {
            withFrameNanos { }
            val height = drag.viewport?.size?.height ?: break
            val y = drag.finger.y
            if (y !in 0f..height.toFloat() || drag.removing) continue
            val fraction = when {
                y < edge -> (y - edge) / edge
                y > height - edge -> (y - height + edge) / edge
                else -> continue
            }
            if (scroll.scrollBy(step * fraction.coerceIn(-1f, 1f)) != 0f) drag.retarget(scrolling = true)
        }
    }
}
