package io.github.alexanderop.eisen.feature.home.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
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
    model: Model, cards: ProgressCards, focus: String, dispatch: (Msg) -> Unit, selectedExercise: String?, close: () -> Unit,
    picker: @Composable (List<String>, () -> Unit, (String) -> Unit) -> Unit,
    stat: @Composable (ProgressCard, Int, Int) -> Unit,
) {
    val initial = remember {
        val morning = localMinute(model) < 720 && todayView(model).moment == TodayMoment.PLAN
        model.state.todayLayout ?: originalToday(model.state.todayCards.orEmpty(), model.state.morningWeighIn, morning)
    }
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(initial) }
    var undo by remember { mutableStateOf(emptyList<TodayLayout>()) }
    var adding by remember { mutableStateOf<TodaySlot?>(null) }
    var actions by remember { mutableStateOf<TodaySlot?>(null) }
    var moving by remember { mutableStateOf<TodaySlot?>(null) }
    var appearance by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val scroll = rememberLazyListState()
    var selected by remember {
        val row = initial.rows.indexOfFirst { focus in it }
        mutableStateOf(if (row < 0) null else TodaySlot(row, initial.rows[row].indexOf(focus)))
    }
    var reveal by remember { mutableStateOf(selected?.row) }
    fun change(next: TodayLayout, message: String = "", highlight: TodaySlot? = null, jump: Int? = null) {
        if (next != draft) undo = (undo + draft).takeLast(25)
        draft = next
        notice = message
        selected = highlight
        reveal = jump
        moving = null
        actions = null
        adding = null
    }
    fun goBack() {
        when {
            adding != null -> adding = null
            moving != null -> moving = null
            else -> close()
        }
    }
    fun swap(from: TodaySlot, to: TodaySlot) {
        val next = draft.swap(from, to)
        if (next != draft) change(next, if (draft[to].isEmpty()) "Card moved" else "Cards swapped", to)
        else moving = null
    }
    fun tap(slot: TodaySlot) {
        val from = moving
        when {
            from != null -> swap(from, slot)
            draft[slot].isEmpty() -> adding = slot
            else -> actions = slot
        }
    }
    ModalBottomSheet(onDismissRequest = ::goBack, containerColor = EisenColors.Background,
        contentColor = EisenColors.Foreground, sheetState = rememberFullSheetState(), dragHandle = null) {
        BackHandler(onBack = ::goBack)
        Column(Modifier.fillMaxSize()) {
            val destination = adding
            if (destination != null) {
                picker(draft.rows.flatten(), { adding = null }) { key ->
                    val next = draft.addOrReplace(destination, key)
                    val previous = draft.rows.getOrNull(destination.row)?.getOrNull(destination.column)
                    change(next, if (previous.isNullOrEmpty()) "Card added" else "Card replaced", destination, destination.row)
                }
                return@Column
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = close) { Icon(Icons.Close, "Cancel editing") }
                Text("Edit Today", Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(enabled = undo.isNotEmpty(), onClick = {
                    draft = undo.last()
                    undo = undo.dropLast(1)
                    moving = null
                    selected = null
                    notice = "Change undone"
                }) { Icon(UndoIcon, "Undo layout change") }
                IconButton(onClick = { appearance = !appearance }) { Icon(Icons.Gear, "Appearance and reset") }
            }
            if (appearance) {
                FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = draft.artwork, onClick = { change(draft.copy(artwork = !draft.artwork)) },
                        label = { Text("Greeting art") }, leadingIcon = if (draft.artwork) ({ Icon(Icons.Check, null) }) else null)
                    FilterChip(selected = draft.level, onClick = { change(draft.copy(level = !draft.level)) },
                        label = { Text("Level") }, leadingIcon = if (draft.level) ({ Icon(Icons.Check, null) }) else null)
                    TextButton(onClick = { change(initial, "Saved layout restored", jump = 0); appearance = false }) { Text("Reset") }
                }
            } else {
                val presets = TodayPreset.entries
                ChipRow(selected = presets.indexOfFirst { draft.rows == it.layout().rows }) {
                    items(presets) { preset ->
                        FilterChip(selected = draft.rows == preset.layout().rows, label = { Text(preset.label) },
                            onClick = { change(preset.layout(), "${preset.label} layout", jump = 0) })
                    }
                }
            }
            val move = moving
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                val hint = when {
                    move != null -> "Tap a card to swap or an empty slot to move."
                    draft.rows.isEmpty() -> "Choose a layout above or add your first card."
                    else -> "Tap to edit a card or row. Hold and drag to swap."
                }
                Text(hint, Modifier.weight(1f), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                if (move != null) TextButton(onClick = { moving = null }) { Text("Cancel move") }
            }
            Box(Modifier.weight(1f)) {
                val editor = TodayEditing(scroll, move ?: selected, reveal, { reveal = null }, ::tap, ::swap)
                HomeScreen(model, {}, selectedExercise, cards, draft, null, {}, editor, stat)
            }
            HorizontalDivider(color = EisenColors.Border)
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val empty = draft.rows.any { "" in it }
                if (empty || notice.isNotBlank()) Text(if (empty) "Empty slots disappear when you save." else notice,
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = EisenColors.MutedForeground,
                    style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val button = Modifier.weight(1f).heightIn(min = ButtonHeight)
                    OutlinedButton(onClick = {
                        val end = TodaySlot(draft.rows.size, 0)
                        if (move == null) adding = end else {
                            val next = draft.addOrReplace(end, draft[move]).removeCard(move)
                            change(next, "Card moved", jump = next.rows.lastIndex)
                        }
                    }, modifier = button, contentPadding = PaddingValues(8.dp)) {
                        Icon(Icons.Plus, null, Modifier.size(18.dp))
                        Text(if (move == null) "Add card" else "New row", Modifier.padding(start = 6.dp))
                    }
                    Button(onClick = {
                        if (draft != initial) dispatch(Msg.Home.SetLayout(draft))
                        close()
                    }, modifier = button, contentPadding = PaddingValues(8.dp)) { Text("Save layout") }
                }
            }
        }
        actions?.let { slot ->
            val key = draft[slot]
            val section = TodaySection.of(key)
            val row = slot.row
            val width = draft.rows[row].size
            ModalBottomSheet(onDismissRequest = { actions = null }, containerColor = EisenColors.Card, sheetState = rememberFullSheetState()) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Text(section?.title ?: cards.byKey[key]?.title ?: "Unavailable", style = MaterialTheme.typography.titleLarge)
                    Text(section?.detail ?: cards.byKey[key]?.caption.orEmpty(), color = EisenColors.MutedForeground)
                    val beside = draft.rows[row].indexOf("").takeIf { it >= 0 } ?: width
                    if (beside < 3) TextButton(onClick = { actions = null; adding = TodaySlot(row, beside) }) {
                        Icon(Icons.Plus, null); Text("Add beside", Modifier.padding(start = 8.dp))
                    }
                    TextButton(onClick = { actions = null; adding = slot }) { Icon(Icons.Pencil, null); Text("Replace card", Modifier.padding(start = 8.dp)) }
                    TextButton(onClick = { actions = null; moving = slot }) { Icon(SwapIcon, null); Text("Move or swap", Modifier.padding(start = 8.dp)) }
                    TextButton(onClick = { change(draft.removeCard(slot), "Card removed") }) {
                        Icon(Icons.Trash, null, tint = EisenColors.Destructive)
                        Text("Remove card", Modifier.padding(start = 8.dp), color = EisenColors.Destructive)
                    }
                    HorizontalDivider(color = EisenColors.Border)
                    Text("Cards per row", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelLarge)
                    RowTools(row, width, draft.rows.size,
                        resize = { size ->
                            val next = draft.resizeRow(row, size)
                            change(next, if (next.rows.size > draft.rows.size) "Extra cards moved to the row below" else "", jump = row)
                        },
                        move = { to -> change(draft.moveRow(row, to), "Row moved", slot.copy(row = to), to) },
                        remove = { change(draft.copy(rows = draft.rows.filterIndexed { i, _ -> i != row }), "Row removed") })
                }
            }
        }
    }
}

@Composable
internal fun EmptyTodaySlot() {
    Column(Modifier.fillMaxWidth().heightIn(min = 88.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Icon(Icons.Plus, null, tint = EisenColors.Primary)
        Text("Add", color = EisenColors.Primary)
    }
}

@Composable
internal fun HiddenTodaySlot(title: String) {
    FlowRow(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Text(title, fontWeight = FontWeight.SemiBold)
        Text("Hidden today", style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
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
