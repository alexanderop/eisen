package io.github.alexanderop.eisen.feature.home.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.TodayLayout
import io.github.alexanderop.eisen.core.ui.*

internal class TodayDrag(private val haptics: Haptics) {
    var viewport: LayoutCoordinates? = null
    val slots = mutableMapOf<TodaySlot, LayoutCoordinates>()
    var source by mutableStateOf<TodaySlot?>(null)
    var target by mutableStateOf<TodaySlot?>(null)
    var finger by mutableStateOf(Offset.Zero)
    var moved by mutableStateOf(false)

    fun hit(at: Offset): TodaySlot? {
        val point = viewport?.takeIf { it.isAttached }?.localToRoot(at) ?: return null
        return slots.entries.firstOrNull { (_, bounds) -> bounds.isAttached && bounds.boundsInRoot().contains(point) }?.key
    }

    fun retarget() {
        val next = hit(finger)?.takeUnless { it == source }
        if (next != null && target != next) haptics.perform(Haptic.STEP)
        target = next
    }
}

@Composable
internal fun Modifier.todaySlot(drag: TodayDrag?, slot: TodaySlot): Modifier {
    if (drag == null) return this
    DisposableEffect(drag, slot) { onDispose { drag.slots.remove(slot) } }
    val tracked = onGloballyPositioned { drag.slots[slot] = it }
    return when (slot) {
        drag.source -> tracked.graphicsLayer { alpha = 0.55f }
        drag.target -> tracked.border(3.dp, EisenColors.Primary, MaterialTheme.shapes.large)
        else -> tracked
    }
}

/** The list owns the gesture so that scrolling the original card off screen cannot interrupt a drag. */
@Composable
internal fun TodayList(
    scroll: LazyListState, layout: TodayLayout, cards: ProgressCards, edit: ((String) -> Unit)?,
    onSwap: (TodaySlot, TodaySlot) -> Unit, content: LazyListScope.(TodayDrag?) -> Unit,
) {
    val haptics = rememberHaptics()
    val drag = remember(scroll, layout, haptics) { TodayDrag(haptics) }
    val open by rememberUpdatedState(edit)
    val swap by rememberUpdatedState(onSwap)
    val input = if (edit == null) Modifier else Modifier
        .onGloballyPositioned { drag.viewport = it }
        .pointerInput(drag) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val from = drag.hit(down.position) ?: return@awaitEachGesture
                val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                if (drag.hit(press.position) != from) return@awaitEachGesture
                press.consume()
                haptics.perform(Haptic.THRESHOLD)
                drag.finger = press.position
                drag.source = from
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val touch = event.changes.singleOrNull { it.id == press.id } ?: break
                        if (touch.isConsumed || event.changes.size > 1) break
                        touch.consume()
                        drag.finger = touch.position
                        if ((touch.position - press.position).getDistance() > viewConfiguration.touchSlop) drag.moved = true
                        if (drag.moved) drag.retarget()
                        if (!touch.pressed) {
                            if (!drag.moved) open?.invoke(layout[from])
                            else drag.target?.let { swap(from, it) }
                            break
                        }
                    }
                } finally {
                    drag.source = null
                    drag.target = null
                    drag.moved = false
                }
            }
        }
    Box(Modifier.fillMaxSize().then(input)) {
        LazyColumn(Modifier.fillMaxSize(), state = scroll, contentPadding = PaddingValues(bottom = ScreenBottom)) {
            content(if (edit == null) null else drag)
        }
        drag.source?.let { from ->
            fun title(slot: TodaySlot): String {
                val key = layout[slot]
                return TodaySection.of(key)?.title ?: cards.byKey[key]?.title.orEmpty()
            }
            val label = drag.target?.let { "${title(from)}  ↔  ${title(it)}" } ?: title(from)
            DragLabel(drag, label)
            if (drag.moved) ScrollAtEdges(drag, scroll)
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
        val edge = with(density) { 72.dp.toPx() }
        val step = with(density) { 14.dp.toPx() }
        while (drag.moved) {
            withFrameNanos { }
            val height = drag.viewport?.size?.height ?: break
            val y = drag.finger.y
            val fraction = when {
                y < edge -> (y - edge) / edge
                y > height - edge -> (y - height + edge) / edge
                else -> continue
            }
            if (scroll.scrollBy(step * fraction.coerceIn(-1f, 1f)) != 0f) drag.retarget()
        }
    }
}
