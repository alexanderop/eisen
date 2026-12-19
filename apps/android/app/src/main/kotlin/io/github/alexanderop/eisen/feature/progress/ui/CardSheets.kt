package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardSheet(title: String, action: String, apply: () -> Unit, close: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = close) { Icon(Icons.Close, "Close") }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp), content = body)
            Button(onClick = { apply(); close() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.medium) { Text(action) }
        }
    }
}

@Composable
internal fun CardDetail(card: ProgressCard, cards: ProgressCards, dispatch: (Msg) -> Unit, close: () -> Unit) {
    var count by rememberSaveable(card.key) { mutableIntStateOf(8) }
    val action = if (card.key in cards.keys) "Remove from Today" else "Pin to Today"
    CardSheet(card.title, action, { dispatch(cards.toggle(card.key)) }, close) {
        Text(card.description, color = EisenColors.MutedForeground)
        if (card.points.isEmpty()) {
            Text(if (card.group == CardGroup.WEIGHT) "Log your first weigh-in to see your progress."
                else "Log a set in a workout to see your progress.")
        } else {
            EisenCard { CardChart(card, count, detail = true) }
            ChoiceGroup(listOf(4, 8, 12), count, { "$it ${card.group.period}" }, { count = it })
            Text("Recent results", style = MaterialTheme.typography.titleMedium)
            if (card.weekly) Text("Week starting Monday", color = EisenColors.MutedForeground)
            for (p in card.points.takeLast(count).asReversed()) {
                HorizontalDivider(color = EisenColors.Border)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(p.label, color = EisenColors.MutedForeground)
                    Text(card.reading(p.value), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun EditCards(cards: ProgressCards, dispatch: (Msg) -> Unit, close: () -> Unit) {
    var draft by rememberSaveable { mutableStateOf(cards.keys) }
    var query by rememberSaveable { mutableStateOf("") }
    fun move(index: Int, by: Int) {
        draft = draft.toMutableList().apply { add(index + by, removeAt(index)) }
    }
    CardSheet("Customize Today", "Save layout", { dispatch(Msg.Home.SetCards(draft)) }, close) {
        Text("The first card gets a full-width chart.", color = EisenColors.MutedForeground)
        if (draft.isEmpty()) Text("No cards selected. Your workout and planner stay on Today.")
        else EisenCard(Modifier.fillMaxWidth()) {
            draft.forEachIndexed { index, key ->
                val title = cards.byKey[key]?.title ?: return@forEachIndexed
                if (index > 0) HorizontalDivider(color = EisenColors.Border)
                Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, fontWeight = FontWeight.SemiBold)
                        if (index == 0) Text("Featured", color = EisenColors.Primary, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { move(index, -1) }, enabled = index > 0) {
                        Icon(Icons.ChevronUp, "Move $title up")
                    }
                    IconButton(onClick = { move(index, 1) }, enabled = index < draft.lastIndex) {
                        Icon(Icons.ChevronDown, "Move $title down")
                    }
                    IconButton(onClick = { draft = draft - key }) {
                        Icon(Icons.Close, "Remove $title", tint = EisenColors.Destructive)
                    }
                }
            }
        }
        Text("Add cards", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Find an exercise or stat") }, leadingIcon = { Icon(Icons.Search, null) })
        val available = cards.options.filter { it.key !in draft &&
            "${it.title} ${it.group.label} ${it.description}".contains(query.trim(), ignoreCase = true) }
        if (available.isEmpty()) Text(if (draft.size == cards.options.size) "All cards selected." else "No matching cards to add.")
        for ((group, choices) in available.groupBy { it.group }) {
            Text(group.label, style = MaterialTheme.typography.titleMedium)
            EisenCard {
                choices.forEachIndexed { index, card ->
                    if (index > 0) HorizontalDivider(color = EisenColors.Border)
                    Row(Modifier.fillMaxWidth().clickable {
                        draft = draft + card.key
                        query = ""
                    }.heightIn(min = 60.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(card.title, fontWeight = FontWeight.SemiBold)
                            Text(card.reading(card.latest), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                        }
                        Icon(Icons.Plus, "Add ${card.title}", tint = EisenColors.Primary)
                    }
                }
            }
        }
    }
}
