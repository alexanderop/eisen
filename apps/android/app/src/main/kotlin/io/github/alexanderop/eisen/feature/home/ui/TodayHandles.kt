package io.github.alexanderop.eisen.feature.home.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*

private val grip = pathIcon("Move row", "M4 9h16M4 15h16")
private val resize = pathIcon("Resize", "M3 12h18M8 7l-5 5 5 5M16 7l5 5-5 5")

/** One set of handles per logical row, even when large text wraps it across lines. */
@Composable
internal fun RowHandles(editor: TodayEditing, row: Int) {
    val drag = editor.drag
    val slot = TodaySlot(row, 0)
    @Composable fun handle(kind: Handle, label: String) {
        val key = Grab(slot, kind)
        DisposableEffect(drag, key) { onDispose { drag.handles.remove(key) } }
        ActionIcon(
            if (kind == Handle.ROW) grip else resize,
            label,
            onClick = { editor.rowTools(row) },
            modifier = Modifier.background(EisenColors.Background).onGloballyPositioned { drag.handles[key] = it },
            glyph = Modifier.size(20.dp),
            tint = EisenColors.MutedForeground,
            tooltip = false,
        )
    }
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(EisenColors.Border))
        // Inset the grips so a thumb can drag right through both width steps.
        Row(Modifier.fillMaxWidth(.7f), horizontalArrangement = Arrangement.SpaceBetween) {
            handle(Handle.ROW, "Move row ${row + 1}")
            ActionIcon(
                Icons.Plus,
                "Insert row before row ${row + 1}",
                onClick = { editor.insert(TodayDrop.NewRow(row)) },
                modifier = Modifier.background(EisenColors.Background),
                glyph = Modifier.size(18.dp),
                tint = EisenColors.Primary,
            )
            handle(Handle.WIDTH, "Resize row ${row + 1}")
        }
    }
}

@Composable
internal fun BoxScope.BesideHandle(editor: TodayEditing, slots: List<TodaySlot>) {
    val row = slots.first().row
    val cards = editor.drag.layout.rows.getOrNull(row) ?: return
    if (cards.size >= 3 || cards.size != slots.size || "" in cards) return
    val gap = TodaySlot(row, 1)
    ActionIcon(
        Icons.Plus,
        if (cards.size == 1) "Add beside row ${row + 1}" else "Insert between cards in row ${row + 1}",
        onClick = { editor.insert(TodayDrop.Beside(gap)) },
        modifier = Modifier.align(if (cards.size == 1) Alignment.CenterEnd else Alignment.Center),
        glyph = Modifier.size(24.dp).background(EisenColors.Muted, CircleShape).padding(3.dp),
        tint = EisenColors.Primary,
    )
}
