package io.github.alexanderop.eisen.feature.home.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextAlign
import kotlinx.serialization.Serializable
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.StateJson
import io.github.alexanderop.eisen.app.state.TodayLayout
import io.github.alexanderop.eisen.core.ui.*

@Serializable
private data class EditorDraft(val layout: TodayLayout)

private val DraftSaver = Saver<EditorDraft, String>(
    save = { StateJson.encodeToString(EditorDraft.serializer(), it) },
    restore = { StateJson.decodeFromString(EditorDraft.serializer(), it) },
)
private val RedoIcon = pathIcon("Redo", "M15 5l5 5-5 5M20 10H10a6 6 0 0 0 0 12h3")
private val SwapIcon = pathIcon("Move", "M3 8h17l-4-4M21 16H4l4 4")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TodayEditor(
    model: Model, cards: ProgressCards, focus: TodaySlot?, dispatch: (Msg) -> Unit, selectedExercise: String?, startAdding: Boolean, close: () -> Unit,
    picker: @Composable (List<String>, () -> Unit, (String) -> Unit) -> Unit,
    stat: @Composable (ProgressCard, Int, Int) -> Unit,
) {
    val morning = rememberSaveable { localMinute(model) < 720 && todayView(model).moment == TodayMoment.PLAN }
    fun adaptiveLayout(pins: List<String>) = model.adaptiveToday(pins, morning)
    val initial = remember { model.state.todayLayout ?: adaptiveLayout(model.state.todayCards.orEmpty()) }
    var page by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(EditorDraft(initial)) }
    val draft = page.layout
    val dirty = draft != initial
    val adaptive = model.state.todayLayout == null && draft == adaptiveLayout(draft.pins)
    val drag = rememberTodayDrag(draft)
    var undo by remember { mutableStateOf(emptyList<EditorDraft>()) }
    var redo by remember { mutableStateOf(emptyList<EditorDraft>()) }
    var naming by remember { mutableStateOf(false) }
    var quickAdd by rememberSaveable { mutableStateOf(startAdding) }
    var adding by remember { mutableStateOf<TodayDrop?>(null) }
    var showRows by rememberSaveable { mutableStateOf(false) }
    var tools by remember { mutableStateOf<Int?>(null) }
    var layouts by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<TodayLayout?>(null) }
    var preset by remember { mutableStateOf<String?>(null) }
    var discarding by remember { mutableStateOf(false) }
    var actions by remember { mutableStateOf<TodaySlot?>(null) }
    var moving by remember { mutableStateOf<TodaySlot?>(null) }
    var appearance by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val scroll = rememberLazyListState()
    var selected by remember { mutableStateOf(focus) }
    var reveal by remember { mutableStateOf(selected?.row) }
    fun save() {
        if (dirty) {
            if (adaptive) dispatch(Msg.Home.SetCards(draft.pins))
            else dispatch(Msg.Home.SetLayout(draft))
        }
        close()
    }
    fun change(
        next: TodayLayout, message: String = "", highlight: TodaySlot? = null, jump: Int? = null,
    ) {
        val updated = EditorDraft(next)
        if (updated != page) {
            undo = (undo + page).takeLast(25)
            redo = emptyList()
        }
        page = updated
        notice = message
        selected = highlight
        reveal = jump
        moving = null
        tools = null
        actions = null
        adding = null
        quickAdd = false
    }
    fun pinIndex(slot: TodaySlot): Int? {
        if (!adaptive || draft[slot] !in cards.byKey) return null
        return draft.rows.take(slot.row).sumOf { row -> row.count { !it.startsWith("@") } } + slot.column
    }
    fun changePins(pins: List<String>, index: Int, message: String) {
        val next = adaptiveLayout(pins)
        val slot = next.rows.flatMapIndexed { row, keys ->
            keys.indices.filter { !keys[it].startsWith("@") }.map { TodaySlot(row, it) }
        }.getOrNull(index)
        change(next, message, slot, slot?.row)
    }
    fun remove(slot: TodaySlot) {
        val pin = pinIndex(slot)
        val message = "${cards.cardName(draft[slot])} removed from Today"
        if (pin == null) change(draft.removeCard(slot), message)
        else changePins(draft.pins.filterIndexed { i, _ -> i != pin }, pin - 1, message)
    }
    fun undoChange() {
        redo = redo + page
        page = undo.last()
        undo = undo.dropLast(1)
        selected = null
        notice = "Change undone"
    }
    fun goBack() {
        when {
            preview != null -> { preview = null; preset = null }
            naming -> naming = false
            layouts -> layouts = false
            adding != null || quickAdd -> { adding = null; quickAdd = false }
            dirty -> discarding = true
            else -> close()
        }
    }
    fun applyDrop(result: TodayChange, target: TodayDrop) {
        val landing = result.landing
        val name = landing?.let { cards.cardName(result.layout[it]) }.orEmpty()
        val message = when (target) {
            is TodayDrop.Row -> "Row moved"
            is TodayDrop.Resize -> "Row resized"
            TodayDrop.Remove -> return remove(drag.grab?.slot ?: return)
            else -> "$name moved to row ${(landing?.row ?: 0) + 1}"
        }
        change(result.layout, message, landing, landing?.row.takeIf { drag.grab == null })
    }
    fun tap(slot: TodaySlot) {
        if (draft[slot].isEmpty()) adding = TodayDrop.Swap(slot) else actions = slot
    }
    // A swipe must follow the same exit path as Back, including while a child page is open.
    val back by rememberUpdatedState(::goBack)
    val sheet = rememberBottomSheetState(initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        confirmValueChange = { value ->
            if (value == SheetValue.Hidden) { back(); false } else true
        })
    ModalBottomSheet(onDismissRequest = ::goBack, containerColor = EisenColors.Background,
        contentColor = EisenColors.Foreground, sheetState = sheet, dragHandle = null) {
        BackHandler(onBack = ::goBack)
        if (discarding) AlertDialog(
            onDismissRequest = { discarding = false },
            title = { Text(stringResource(R.string.ui_discard_your_changes)) },
            text = { Text(stringResource(R.string.ui_your_saved_dashboard_will_stay_as_it_was)) },
            confirmButton = { TextButton(onClick = close) { Text(stringResource(R.string.shared_discard_changes), color = EisenColors.Destructive) } },
            dismissButton = { TextButton(onClick = { discarding = false }) { Text(stringResource(R.string.shared_keep_editing)) } },
        )
        Column(Modifier.fillMaxSize()) {
            val sample = preview
            if (sample != null) {
                val name = preset
                Text(name?.let { "$it layout" } ?: stringResource(R.string.shared_preview), Modifier.padding(16.dp),
                    style = MaterialTheme.typography.titleLarge)
                Box(Modifier.weight(1f)) {
                    if (sample.rows.isEmpty() && model.state.active == null)
                        Text(stringResource(R.string.ui_no_cards_on_today), Modifier.align(Alignment.Center))
                    else HomeScreen(model, {}, selectedExercise, cards, sample, null, {},
                        adaptiveDashboard = name == null && adaptive, stat = stat)
                }
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = ::goBack, modifier = Modifier.weight(1f)) {
                        Text(if (name == null) stringResource(R.string.shared_keep_editing) else stringResource(R.string.ui_back_to_layouts))
                    }
                    Button(onClick = {
                        if (name == null) save() else {
                            change(sample, "$name layout applied", jump = 0)
                            preset = null
                            preview = null
                            layouts = false
                        }
                    }, modifier = Modifier.weight(1f)) { Text(if (name == null) stringResource(R.string.ui_save_layout) else stringResource(R.string.ui_use_layout)) }
                }
                return@Column
            }
            if (layouts && !naming) {
                deleting?.let { name ->
                    AlertDialog(
                        onDismissRequest = { deleting = null },
                        title = { Text("Delete “$name”?") },
                        text = { Text(stringResource(R.string.ui_your_current_cards_and_workouts_stay_the_same)) },
                        confirmButton = {
                            TextButton(onClick = {
                                dispatch(Msg.Home.Template(name, null))
                                deleting = null
                            }) { Text(stringResource(R.string.ui_delete_template)) }
                        },
                        dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.shared_cancel)) } },
                    )
                }
                Layouts(model.state.todayPresets, { layouts = false }, { naming = true }, { deleting = it }) { name, layout ->
                    preset = name
                    preview = layout
                }
                return@Column
            }
            if (naming) {
                PresetEditor(model.state.todayPresets, { naming = false }) { name ->
                    dispatch(Msg.Home.Template(name, draft))
                    notice = "Saved “$name” · Today is unchanged"
                    naming = false
                    layouts = false
                    appearance = false
                }
                return@Column
            }
            val destination = if (quickAdd) TodayDrop.NewRow(draft.rows.size) else adding
            if (destination != null) {
                picker(draft.rows.flatten(), ::goBack) { key ->
                    val name = cards.cardName(key)
                    if (quickAdd && adaptive && key in cards.byKey) {
                        changePins(draft.pins + key, draft.pins.size, "$name added")
                    } else if (destination is TodayDrop.Swap) {
                        val slot = destination.slot
                        val previous = draft.rows.getOrNull(slot.row)?.getOrNull(slot.column)
                        change(draft.addOrReplace(slot, key), if (previous.isNullOrEmpty()) "$name added" else "$name replaced ${cards.cardName(previous)}", slot, slot.row)
                    } else draft.insertCard(destination, key)?.let {
                        change(it.layout, "$name added", it.landing, it.landing?.row)
                    }
                }
                return@Column
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ActionIcon(Icons.Close, stringResource(R.string.ui_cancel_editing), onClick = ::goBack)
                Text(stringResource(R.string.shared_edit_cards), Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                ActionIcon(Icons.Undo, stringResource(R.string.ui_undo_layout_change), onClick = ::undoChange, enabled = undo.isNotEmpty())
                ActionIcon(
                    RedoIcon,
                    "Redo layout change",
                    onClick = {
                        undo = undo + page
                        page = redo.last()
                        redo = redo.dropLast(1)
                        moving = null
                        selected = null
                        notice = "Change redone"
                    },
                    enabled = redo.isNotEmpty(),
                )
                ActionIcon(Icons.Gear, stringResource(R.string.ui_appearance_and_reset), onClick = { appearance = !appearance })
            }
            if (appearance) {
                FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = draft.artwork, onClick = { change(draft.copy(artwork = !draft.artwork)) },
                        label = { Text(stringResource(R.string.ui_greeting_art)) }, leadingIcon = if (draft.artwork) ({ Icon(Icons.Check, null) }) else null)
                    FilterChip(selected = draft.level, onClick = { change(draft.copy(level = !draft.level)) },
                        label = { Text(stringResource(R.string.ui_level)) }, leadingIcon = if (draft.level) ({ Icon(Icons.Check, null) }) else null)
                    TextButton(onClick = { naming = true }) { Text(stringResource(R.string.shared_save_as_template)) }
                    TextButton(onClick = { change(initial, "Saved layout restored", jump = 0); appearance = false }) { Text(stringResource(R.string.ui_revert_to_saved)) }
                }
            } else {
                FlowRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { layouts = true }) { Text(stringResource(R.string.shared_my_templates)) }
                    TextButton(onClick = { naming = true }) { Text(stringResource(R.string.shared_save_as_template)) }
                    FilterChip(selected = showRows, onClick = { showRows = !showRows }, label = { Text(stringResource(R.string.ui_row_tools)) })
                    TextButton(onClick = { preset = null; preview = draft.cleaned() }) { Text(stringResource(R.string.shared_preview)) }
                }
            }
            Text(if (draft.rows.isEmpty()) stringResource(R.string.ui_choose_a_layout_or_add_your_first_card)
                else if (showRows) "Move a row, insert one or change its width."
                else "Tap a card for options. Tap or drag the dots to move it.",
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = EisenColors.MutedForeground,
                style = MaterialTheme.typography.bodyMedium)
            Box(Modifier.weight(1f)) {
                val editor = TodayEditing(scroll, selected, showRows, reveal, { reveal = null }, ::tap,
                    { moving = it }, { tools = it }, drag, { adding = it }, ::applyDrop)
                HomeScreen(model, {}, selectedExercise, cards, draft, null, {}, editor, stat = stat)
            }
            HorizontalDivider(color = EisenColors.Border)
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val empty = draft.rows.any { "" in it }
                if (empty || notice.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (empty) stringResource(R.string.ui_empty_slots_disappear_when_you_save) else notice,
                        Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, color = EisenColors.MutedForeground,
                        style = MaterialTheme.typography.bodySmall)
                    if (undo.isNotEmpty()) TextButton(onClick = ::undoChange) { Text(stringResource(R.string.shared_undo)) }
                }
                if (drag.grab?.handle == Handle.CARD) {
                    Box(Modifier.fillMaxWidth().heightIn(min = ButtonHeight)
                        .onGloballyPositioned { drag.trash = it }
                        .background(EisenColors.Destructive.copy(alpha = if (drag.removing) .32f else .12f), CircleShape),
                        contentAlignment = Alignment.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Trash, null, tint = EisenColors.Destructive)
                            Text(if (drag.removing) stringResource(R.string.ui_release_to_remove) else stringResource(R.string.ui_remove_card), Modifier.padding(start = 8.dp),
                                color = EisenColors.Destructive)
                        }
                    }
                } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val button = Modifier.weight(1f).heightIn(min = ButtonHeight)
                    OutlinedButton(onClick = {
                        quickAdd = true
                    }, modifier = button, contentPadding = PaddingValues(8.dp)) {
                        Icon(Icons.Plus, null, Modifier.size(18.dp))
                        Text(stringResource(R.string.ui_add_card), Modifier.padding(start = 6.dp), textAlign = TextAlign.Center)
                    }
                    Button(onClick = ::save, modifier = button, contentPadding = PaddingValues(8.dp)) { Text(stringResource(R.string.ui_save_layout), textAlign = TextAlign.Center) }
                }
            }
        }
        moving?.let { from ->
            ModalBottomSheet(onDismissRequest = { moving = null }, containerColor = EisenColors.Card, sheetState = rememberFullSheetState()) {
                MoveCard(draft, from, cards, { moving = null }, ::applyDrop)
            }
        }
        val row = tools ?: actions?.row
        if (row != null) {
            val width = draft.rows[row].size
            ModalBottomSheet(onDismissRequest = { actions = null; tools = null },
                containerColor = EisenColors.Card, sheetState = rememberFullSheetState()) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    actions?.let { slot ->
                        val key = draft[slot]
                        val name = cards.cardName(key)
                        val pin = pinIndex(slot)
                        Text(name, style = MaterialTheme.typography.titleLarge)
                        Text(TodaySection.of(key)?.detail ?: cards.byKey[key]?.caption.orEmpty(), color = EisenColors.MutedForeground)
                        TextButton(onClick = { actions = null; moving = slot }) {
                            Icon(SwapIcon, null); Text(stringResource(R.string.ui_move_card), Modifier.padding(start = 8.dp))
                        }
                        if (pin != null && pin > 0) TextButton(onClick = {
                            changePins(draft.pins.toMutableList().apply { add(0, removeAt(pin)) }, 0, "$name featured")
                        }) { Text("Feature $name") }
                        val beside = draft.rows[row].indexOf("").takeIf { it >= 0 } ?: width
                        if (beside < 3) TextButton(onClick = { actions = null; adding = TodayDrop.Swap(TodaySlot(row, beside)) }) {
                            Icon(Icons.Plus, null); Text(stringResource(R.string.ui_add_beside), Modifier.padding(start = 8.dp))
                        }
                        TextButton(onClick = { actions = null; adding = TodayDrop.Swap(slot) }) {
                            Icon(Icons.Pencil, null); Text(stringResource(R.string.ui_replace_card), Modifier.padding(start = 8.dp))
                        }
                        TextButton(onClick = { remove(slot) }) {
                            Icon(Icons.Trash, null, tint = EisenColors.Destructive)
                            Text(stringResource(R.string.ui_remove_from_today), Modifier.padding(start = 8.dp), color = EisenColors.Destructive)
                        }
                        Text(stringResource(R.string.ui_your_history_stays_intact), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider(Modifier.padding(top = 12.dp), color = EisenColors.Border)
                    }
                    Text(stringResource(R.string.ui_cards_per_row), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(R.string.ui_more_columns_pull_cards_from_below_fewer_move_them_down),
                        color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                    RowTools(row, width, draft.rows.size,
                        resize = { size ->
                            val target = TodayDrop.Resize(size)
                            draft.drop(TodaySlot(row, 0), target)?.let { applyDrop(it, target) }
                        },
                        move = { to -> change(draft.moveRow(row, to), "Row moved", TodaySlot(to, 0), to) },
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
        Text(stringResource(R.string.shared_add), color = EisenColors.Primary)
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
            ActionIcon(Icons.ChevronUp, "Move row $n up", onClick = { move(index - 1) }, enabled = index > 0)
            ActionIcon(Icons.ChevronDown, "Move row $n down", onClick = { move(index + 1) }, enabled = index + 1 < count)
            ActionIcon(Icons.Trash, "Remove row $n", onClick = remove)
        }
    }
}

@Composable
private fun PresetEditor(presets: Map<String, TodayLayout>, dismiss: () -> Unit, save: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val label = name.trim()
    val reserved = TodayPreset.entries.any { it.label.equals(label, ignoreCase = true) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.shared_save_as_template), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.ui_this_copy_is_saved_immediately_use_save_layout_to_change_today), color = EisenColors.MutedForeground)
        OutlinedTextField(name, { name = it.take(32) }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(stringResource(R.string.ui_template_name)) }, isError = reserved)
        if (reserved) Text(stringResource(R.string.ui_choose_a_different_name))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = dismiss) { Text(stringResource(R.string.shared_cancel)) }
            Button(enabled = label.isNotEmpty() && !reserved, onClick = { save(label) }) {
                Text(if (label in presets) stringResource(R.string.ui_replace_template) else stringResource(R.string.ui_save_template))
            }
        }
        for (existing in presets.keys) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { name = existing }, modifier = Modifier.weight(1f)) { Text(existing) }
            }
        }
    }
}
