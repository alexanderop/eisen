package io.github.alexanderop.eisen.feature.home.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.TodayLayout
import io.github.alexanderop.eisen.core.ui.*

internal fun ProgressCards.cardName(key: String): String {
    val card = byKey[key]
    return when {
        key.isEmpty() -> "Empty slot"
        card == null -> TodaySection.of(key)?.title ?: "Unavailable"
        else -> listOfNotNull(card.title, card.insight?.subject).joinToString(" · ")
    }
}

@Composable
internal fun EditorCard(title: String, summary: String, compact: Boolean) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = EisenColors.Card) {
        Column(Modifier.padding(start = if (compact) 10.dp else 48.dp, end = 16.dp,
            top = if (compact) 44.dp else 13.dp, bottom = 13.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
            Text(summary, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private enum class Placement(val label: String) {
    ABOVE("Above"), BELOW("Below"), BESIDE("Beside"), SWAP("Swap")
}

@Composable
internal fun MoveCard(layout: TodayLayout, from: TodaySlot, cards: ProgressCards,
    cancel: () -> Unit, apply: (TodayChange, TodayDrop) -> Unit) {
    var mode by remember {
        mutableStateOf(if (from.row == 0 && layout.rows.first().size == 1) Placement.BELOW else Placement.ABOVE)
    }
    val name = cards.cardName(layout[from])
    val options = remember(layout, from, mode) {
        buildList {
            layout.rows.forEachIndexed { index, row ->
                when (mode) {
                    Placement.ABOVE, Placement.BELOW -> {
                        val boundary = if (mode == Placement.ABOVE) index else index + 1
                        val others = row.filterIndexed { column, _ -> TodaySlot(index, column) != from }
                        if (others.isNotEmpty()) add(TodayDrop.NewRow(boundary) to others.joinToString(" + ") { cards.cardName(it) })
                    }
                    Placement.SWAP, Placement.BESIDE -> row.forEachIndexed { column, key ->
                        val slot = TodaySlot(index, column)
                        if (slot != from) {
                            if (key.isEmpty() || mode == Placement.SWAP) add(TodayDrop.Swap(slot) to cards.cardName(key))
                            else if (row.size < 3 || from.row == index) {
                                add(TodayDrop.Beside(TodaySlot(index, column + 1)) to cards.cardName(key))
                            }
                        }
                    }
                }
            }
        }.filter { (target, _) -> layout.drop(from, target) != null }
    }
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Move $name", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = cancel) { Text(stringResource(R.string.ui_cancel_move)) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (option in Placement.entries) FilterChip(selected = mode == option,
                onClick = { mode = option }, label = { Text(option.label) })
        }
        if (options.isEmpty()) Text(stringResource(R.string.ui_no_destinations_here_choose_another_position), Modifier.padding(vertical = 12.dp))
        key(mode) {
            LazyColumn {
                items(options) { (target, label) ->
                    val row = when (target) {
                        is TodayDrop.NewRow -> target.boundary - if (mode == Placement.BELOW) 1 else 0
                        is TodayDrop.Swap -> target.slot.row
                        is TodayDrop.Beside -> target.gap.row
                        else -> return@items
                    }
                    val verb = when {
                        target is TodayDrop.Swap && layout[target.slot].isEmpty() -> "Move to"
                        mode == Placement.SWAP -> "Swap with"
                        else -> mode.label
                    }
                    TextButton(onClick = { layout.drop(from, target)?.let { apply(it, target) } },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text("$verb $label", Modifier.weight(1f))
                        Text("Row ${row + 1}", color = EisenColors.MutedForeground)
                    }
                }
            }
        }
    }
}

@Composable
internal fun Layouts(presets: Map<String, TodayLayout>, back: () -> Unit, save: () -> Unit, delete: (String) -> Unit,
    preview: (String, TodayLayout) -> Unit) {
    val choices = presets.toList() + TodayPreset.entries.map { it.label to it.layout() }
    Column(Modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ActionIcon(Icons.Back, stringResource(R.string.ui_back_to_layout), onClick = back)
            Text(stringResource(R.string.shared_my_templates), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        }
        TextButton(onClick = save) { Text(stringResource(R.string.shared_save_as_template)) }
        Text(stringResource(R.string.ui_preview_a_template_then_use_it_and_save_your_layout), color = EisenColors.MutedForeground)
        LazyColumn(contentPadding = PaddingValues(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(choices) { (name, layout) ->
                EisenCard(Modifier.fillMaxWidth(), onClick = { preview(name, layout) }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.Bold)
                            Text(if (layout.rows.isEmpty()) stringResource(R.string.ui_start_with_an_empty_dashboard) else
                                "${layout.rows.sumOf { it.size }} cards · ${layout.rows.size} rows",
                                color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (name in presets) {
                            ActionIcon(Icons.Trash, "Delete template $name", onClick = { delete(name) })
                        }
                        Icon(Icons.ChevronRight, "Preview $name", tint = EisenColors.Primary)
                    }
                }
            }
        }
    }
}
