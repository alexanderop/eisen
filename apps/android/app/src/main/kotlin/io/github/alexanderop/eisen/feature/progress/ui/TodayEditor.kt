package io.github.alexanderop.eisen.feature.progress.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.StateJson
import io.github.alexanderop.eisen.app.state.TodayLayout
import io.github.alexanderop.eisen.core.ui.*

private val DraftSaver = Saver<TodayLayout, String>(
    save = { StateJson.encodeToString(TodayLayout.serializer(), it) },
    restore = { StateJson.decodeFromString(TodayLayout.serializer(), it) },
)
private val UndoIcon = pathIcon("Undo", "M9 5 4 10l5 5M4 10h10a6 6 0 0 1 0 12h-3")
private val SwapIcon = pathIcon("Move", "M3 8h17l-4-4M21 16H4l4 4")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TodayEditor(
    model: Model, cards: ProgressCards, focus: String, dispatch: (Msg) -> Unit, close: () -> Unit,
    preview: @Composable (TodayLayout) -> Unit,
) {
    val initial = remember { model.state.todayLayout ?: originalToday(cards.keys, model.state.morningWeighIn) }
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(initial) }
    var undo by remember { mutableStateOf(emptyList<TodayLayout>()) }
    var showing by rememberSaveable { mutableStateOf(false) }
    var picker by remember { mutableStateOf<TodaySlot?>(null) }
    var actions by remember { mutableStateOf<TodaySlot?>(null) }
    var moving by remember { mutableStateOf<TodaySlot?>(null) }
    var notice by remember { mutableStateOf("") }
    val start = remember { initial.rows.indexOfFirst { focus in it } }
    val scroll = rememberLazyListState(if (start < 0) 0 else start + 1)
    val drag = remember { CardDrag() }
    val view = remember(model.state, model.now, model.zone) { todayView(model) }
    fun change(next: TodayLayout, message: String = "") {
        if (next != draft) undo = (undo + draft).takeLast(25)
        draft = next
        notice = message
        moving = null
        actions = null
        picker = null
    }
    fun goBack() {
        when {
            picker != null -> picker = null
            moving != null -> moving = null
            showing -> showing = false
            else -> close()
        }
    }
    fun swap(from: TodaySlot, to: TodaySlot) = change(draft.swap(from, to), "Cards moved")
    ModalBottomSheet(onDismissRequest = ::goBack, containerColor = EisenColors.Background,
        contentColor = EisenColors.Foreground, sheetState = rememberFullSheetState()) {
        BackHandler(onBack = ::goBack)
        Column(Modifier.fillMaxSize()) {
            val adding = picker
            if (adding != null) {
                CardPicker(cards, draft.rows.flatten(), { picker = null }, sections = true) { key ->
                    change(draft.place(adding, key))
                }
                return@Column
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = ::goBack) { Icon(if (showing) Icons.Back else Icons.Close, if (showing) "Back to editor" else "Cancel editing") }
                Text(if (showing) "Preview" else "Edit Today", Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (!showing) {
                    IconButton(enabled = undo.isNotEmpty(), onClick = {
                        draft = undo.last()
                        undo = undo.dropLast(1)
                        moving = null
                        notice = "Change undone"
                    }) { Icon(UndoIcon, "Undo layout change") }
                    TextButton(onClick = { change(initial, "Saved layout restored"); scroll.requestScrollToItem(0) }) { Text("Reset") }
                }
            }
            if (showing) {
                Box(Modifier.weight(1f)) { preview(draft.cleaned()) }
            } else {
                val move = moving
                if (move != null) {
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Tap another card to swap, or an empty slot to move.", Modifier.weight(1f), color = EisenColors.Primary)
                        TextButton(onClick = { moving = null }) { Text("Cancel move") }
                    }
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = scroll, contentPadding = PaddingValues(bottom = 14.dp)) {
                    item {
                        Text("Start with a layout", Modifier.padding(horizontal = 16.dp), color = EisenColors.MutedForeground)
                        ChipRow {
                            items(TodayPreset.entries) { preset ->
                                FilterChip(selected = draft.rows == preset.layout().rows, label = { Text(preset.label) },
                                    onClick = { change(preset.layout(), "${preset.label} layout") })
                            }
                        }
                        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = draft.artwork, onClick = { change(draft.copy(artwork = !draft.artwork)) },
                                label = { Text("Greeting art") }, leadingIcon = if (draft.artwork) ({ Icon(Icons.Check, null) }) else null)
                            FilterChip(selected = draft.level, onClick = { change(draft.copy(level = !draft.level)) },
                                label = { Text("Level") }, leadingIcon = if (draft.level) ({ Icon(Icons.Check, null) }) else null)
                        }
                        Text(if (draft.rows.isEmpty()) "Add a row, then choose the cards you want."
                            else "Tap a card to change it. Hold and drag to swap.",
                            Modifier.padding(horizontal = 16.dp, vertical = 6.dp), style = MaterialTheme.typography.bodyMedium,
                            color = EisenColors.MutedForeground)
                    }
                    items(draft.rows.size) { r ->
                        val row = draft.rows[r]
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            RowTools(r, row.size, draft.rows.size,
                                resize = { size ->
                                    val next = draft.resizeRow(r, size)
                                    change(next, if (next.rows.size > draft.rows.size) "Extra cards moved to the row below" else "")
                                },
                                move = { to ->
                                    change(draft.moveRow(r, to))
                                    scroll.requestScrollToItem(to + 1)
                                },
                                remove = { change(draft.copy(rows = draft.rows.filterIndexed { i, _ -> i != r }), "Row removed") })
                            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEachIndexed { c, key ->
                                    val slot = TodaySlot(r, c)
                                    val section = TodaySection.of(key)
                                    val card = cards.byKey[key]
                                    val title = section?.title ?: card?.title ?: if (key.isEmpty()) "Add" else "Unavailable"
                                    val value = if (section != null) sectionSummary(model, view, section) else card?.caption
                                    val selected = if (drag.source != null) slot == drag.source || slot == drag.over
                                        else slot == move || (undo.isEmpty() && key == focus && focus.isNotEmpty())
                                    val name = if (key.isEmpty()) "Add card" else "Edit $title"
                                    EditTile(Modifier.weight(1f).fillMaxHeight(), slot, title, value,
                                        "$name in row ${r + 1}, position ${c + 1}", selected, drag, ::swap) {
                                        when {
                                            move != null -> swap(move, slot)
                                            key.isEmpty() -> picker = slot
                                            else -> actions = slot
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = EisenColors.Border)
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!showing) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(notice.ifEmpty { "Empty slots disappear when you save." }, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { moving = null; showing = true }) { Text("Preview") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val button = Modifier.weight(1f).heightIn(min = ButtonHeight)
                    OutlinedButton(onClick = {
                        if (showing) showing = false
                        else {
                            val source = moving
                            change(draft.copy(rows = draft.rows + listOf(listOf(""))))
                            moving = source
                            scroll.requestScrollToItem(draft.rows.size)
                        }
                    }, modifier = button, contentPadding = PaddingValues(8.dp)) {
                        if (!showing) Icon(Icons.Plus, null, Modifier.size(18.dp))
                        Text(if (showing) "Keep editing" else "Add row")
                    }
                    Button(onClick = { dispatch(Msg.Home.SetLayout(draft)); close() }, modifier = button, contentPadding = PaddingValues(8.dp)) {
                        Text("Save layout")
                    }
                }
            }
        }
        actions?.let { slot ->
            val key = draft.rows[slot.row][slot.column]
            val section = TodaySection.of(key)
            ModalBottomSheet(onDismissRequest = { actions = null }, containerColor = EisenColors.Card, sheetState = rememberFullSheetState()) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Text(section?.title ?: cards.byKey[key]?.title ?: "Unavailable", style = MaterialTheme.typography.titleLarge)
                    Text(section?.detail ?: cards.byKey[key]?.caption.orEmpty(), color = EisenColors.MutedForeground)
                    TextButton(onClick = { actions = null; picker = slot }) { Icon(Icons.Pencil, null); Text("Replace card", Modifier.padding(start = 8.dp)) }
                    TextButton(onClick = { actions = null; moving = slot }) { Icon(SwapIcon, null); Text("Move or swap", Modifier.padding(start = 8.dp)) }
                    TextButton(onClick = { change(draft.place(slot, ""), "Card removed") }) {
                        Icon(Icons.Trash, null, tint = EisenColors.Destructive)
                        Text("Remove card", Modifier.padding(start = 8.dp), color = EisenColors.Destructive)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowTools(index: Int, size: Int, count: Int, resize: (Int) -> Unit, move: (Int) -> Unit, remove: () -> Unit) {
    val n = index + 1
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        Text("Row $n", style = MaterialTheme.typography.labelLarge, color = EisenColors.MutedForeground)
        Row(Modifier.clip(MaterialTheme.shapes.medium).background(EisenColors.Muted)) {
            for (width in 1..3) {
                val on = width == size
                val color = if (on) EisenColors.OnPrimary else EisenColors.Foreground
                Row(Modifier.size(48.dp).clip(MaterialTheme.shapes.medium)
                    .background(if (on) EisenColors.Primary else EisenColors.Muted)
                    .clickable(role = Role.RadioButton) { resize(width) }.semantics {
                        selected = on
                        contentDescription = if (width == 1) "1 card in row $n" else "$width cards in row $n"
                    }.padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(width) { Box(Modifier.weight(1f).height(18.dp).border(1.5.dp, color, RoundedCornerShape(2.dp))) }
                }
            }
        }
        Row {
            IconButton(onClick = { move(index - 1) }, enabled = index > 0) { Icon(Icons.ChevronUp, "Move row $n up") }
            IconButton(onClick = { move(index + 1) }, enabled = index + 1 < count) { Icon(Icons.ChevronDown, "Move row $n down") }
            IconButton(onClick = remove) { Icon(Icons.Trash, "Remove row $n") }
        }
    }
}

private class CardDrag {
    val positions = mutableMapOf<TodaySlot, LayoutCoordinates>()
    var source by mutableStateOf<TodaySlot?>(null)
    var over by mutableStateOf<TodaySlot?>(null)
}

@Composable
private fun EditTile(
    modifier: Modifier, slot: TodaySlot, title: String, value: String?, label: String, selected: Boolean,
    drag: CardDrag, swap: (TodaySlot, TodaySlot) -> Unit, click: () -> Unit,
) {
    val haptics = rememberHaptics()
    val onSwap by rememberUpdatedState(swap)
    DisposableEffect(slot) { onDispose { drag.positions.remove(slot) } }
    val outline = if (selected) EisenColors.Primary else EisenColors.Border
    Column(modifier.heightIn(min = 78.dp).clip(MaterialTheme.shapes.medium).background(EisenColors.Card)
        .border(if (selected) 2.dp else 1.dp, outline, MaterialTheme.shapes.medium)
        .onGloballyPositioned { drag.positions[slot] = it }
        .pointerInput(slot, value != null) {
            if (value == null) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                press.consume()
                haptics.perform(Haptic.THRESHOLD)
                drag.source = slot
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val touch = event.changes.firstOrNull { it.id == down.id } ?: break
                        event.changes.forEach { it.consume() }
                        val point = drag.positions[slot]?.takeIf { it.isAttached }?.localToRoot(touch.position) ?: break
                        val target = drag.positions.entries.firstOrNull { it.value.isAttached && it.value.boundsInRoot().contains(point) }?.key
                        if (drag.over != target && target != null) haptics.perform(Haptic.STEP)
                        drag.over = target
                        if (!touch.pressed) {
                            if (target != null && target != slot) onSwap(slot, target)
                            break
                        }
                    }
                } finally {
                    drag.source = null
                    drag.over = null
                }
            }
        }
        .clickable(role = Role.Button, onClick = click)
        .semantics { contentDescription = label }
        .padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)) {
        if (value == null) Icon(Icons.Plus, null, tint = EisenColors.Primary)
        Text(title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium)
        if (value != null) Text(value, color = EisenColors.MutedForeground, maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall)
    }
}
