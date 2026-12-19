package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditCards(cards: ProgressCards, dispatch: (Msg) -> Unit, editPage: () -> Unit, close: () -> Unit) {
    var draft by rememberSaveable { mutableStateOf(cards.keys) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberLazyListState()
    val columns = minOf(gridColumnLimit(), 2)
    val preview = remember(cards, draft) { draft.mapNotNull(cards.byKey::get) }
    val suggestions = remember(cards, draft) { cards.suggestions(draft) }
    fun change(list: List<String>, index: Int) {
        draft = list
        selected = index.coerceIn(0, maxOf(list.lastIndex, 0))
        val row = cardRow(selected, columns)
        val info = scroll.layoutInfo
        if (adding || info.visibleItemsInfo.none { it.index == row && it.offset >= 0 && it.offset + it.size <= info.viewportEndOffset }) {
            scroll.requestScrollToItem(row)
        }
        adding = false
    }
    fun move(to: Int) {
        change(draft.toMutableList().apply { add(to, removeAt(selected)) }, to)
    }

    ModalBottomSheet(onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Background) {
        Column(Modifier.fillMaxSize()) {
            if (adding) {
                CardPicker(cards, draft, back = { adding = false }) { change(draft + it, draft.size) }
            } else {
                Row(Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Progress cards", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold)
                        if (preview.isNotEmpty()) Text("Tap a card to move or remove it.", color = EisenColors.MutedForeground,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    if (draft == cards.keys) TextButton(onClick = editPage) { Text("Edit whole page") }
                    IconButton(onClick = close) { Icon(Icons.Close, "Close") }
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = scroll, contentPadding = PaddingValues(vertical = 10.dp)) {
                    if (preview.isEmpty()) item {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Progress, null, tint = EisenColors.Primary)
                            Text("What do you want to track?", style = MaterialTheme.typography.titleMedium)
                            Text("Add a card to preview it here. Your workout and planner stay on Today.",
                                color = EisenColors.MutedForeground)
                        }
                    }
                    progressRows(preview, columns, selected) { selected = it }
                    if (suggestions.isNotEmpty()) item {
                        QuickAdd(suggestions) { change(draft + it.key, draft.size) }
                    }
                }
                HorizontalDivider(color = EisenColors.Border)
                Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp, top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    preview.getOrNull(selected)?.let { card ->
                        CardActions(card, selected, draft.size, ::move) {
                            change(draft.toMutableList().apply { removeAt(selected) }, selected)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val button = Modifier.weight(1f).heightIn(min = ButtonHeight)
                        OutlinedButton(onClick = { adding = true }, modifier = button, contentPadding = PaddingValues(8.dp),
                            shape = MaterialTheme.shapes.medium) {
                            Icon(Icons.Plus, null, Modifier.size(20.dp))
                            Text("Add card", Modifier.padding(start = 6.dp))
                        }
                        Button(onClick = { dispatch(Msg.Home.SetCards(draft)); close() }, modifier = button,
                            contentPadding = PaddingValues(8.dp), shape = MaterialTheme.shapes.medium) { Text("Save layout") }
                    }
                }
            }
        }
    }
}

private fun ProgressCards.suggestions(draft: List<String>): List<ProgressCard> {
    val pinned = draft.toSet()
    return options.filter { card ->
        card.key !in pinned && variants(card).size == 1 &&
            ((card.insight is TopFoods && card.insight.foods.isNotEmpty()) ||
                (card.insight is BigThree && card.insight.logged > 0) ||
                (card.mix?.total ?: 0.0) > 0 || card.points.any { (it.value ?: 0.0) > 0 })
    }.sortedByDescending { it.mix != null || it.insight is TopFoods || it.insight is BigThree }
}

@Composable
private fun QuickAdd(suggestions: List<ProgressCard>, add: (ProgressCard) -> Unit) {
    Eyebrow("Quick add", Modifier.padding(start = 16.dp, top = 24.dp, bottom = 10.dp))
    ChipRow {
        items(suggestions) { card ->
            EisenCard(Modifier.width(if (largeText()) 240.dp else 164.dp), onClick = { add(card) }) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(card.title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium)
                        Icon(Icons.Plus, "Quick add ${card.title}", Modifier.size(18.dp), tint = EisenColors.Primary)
                    }
                    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(card.insight?.headline ?: card.reading(card.latest), Modifier.weight(1f), color = EisenColors.MutedForeground,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall)
                        CardMiniature(card)
                    }
                }
            }
        }
    }
}

private val MoveToTop = pathIcon("MoveToTop", "M5 4h14M6 14l6-6 6 6M12 8v13")

@Composable
private fun CardActions(card: ProgressCard, selected: Int, size: Int, move: (Int) -> Unit, remove: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(card.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            Text(if (selected == 0) "Featured · 1 of $size" else "Card ${selected + 1} of $size",
                color = EisenColors.Primary, style = MaterialTheme.typography.labelMedium)
        }
        if (selected > 1) IconButton(onClick = { move(0) }) {
            Icon(MoveToTop, "Feature ${card.title}")
        }
        IconButton(onClick = { move(selected - 1) }, enabled = selected > 0) {
            Icon(Icons.ChevronUp, "Move ${card.title} up")
        }
        IconButton(onClick = { move(selected + 1) }, enabled = selected < size - 1) {
            Icon(Icons.ChevronDown, "Move ${card.title} down")
        }
        IconButton(onClick = remove) {
            Icon(Icons.Trash, "Remove ${card.title}", tint = EisenColors.Destructive)
        }
    }
}

@Composable
internal fun CardPicker(cards: ProgressCards, draft: List<String>, back: () -> Unit, sections: Boolean = false, add: (String) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }
    val family = choosing?.let(cards.byKey::get)
    var shelf by rememberSaveable { mutableStateOf(CardShelf.ALL) }
    var search by rememberSaveable { mutableStateOf("") }
    var subject by rememberSaveable(choosing) { mutableStateOf("") }
    val query = if (family == null) search else subject
    fun updateQuery(value: String) { if (family == null) search = value else subject = value }
    fun goBack() { if (family == null) back() else choosing = null }
    androidx.activity.compose.BackHandler(onBack = ::goBack)
    val counts = remember(draft) { draft.groupingBy { it }.eachCount() }
    val suggestions = remember(cards, draft, sections) {
        if (sections) cards.suggestions(draft).distinctBy { it.group } else emptyList()
    }
    val (home, groups) = remember(cards, query, shelf, family, sections) { cards.catalog(query, shelf, sections, family) }
    Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = ::goBack) { Icon(Icons.Back, if (family == null) "Back to layout" else "Back to cards") }
        Text(family?.title ?: "Add a card", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold)
    }
    OutlinedTextField(query, ::updateQuery, Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true,
        label = { Text(if (sections) "Search cards and exercises" else "Find an exercise or stat") },
        leadingIcon = { Icon(Icons.Search, null) },
        trailingIcon = if (query.isEmpty()) null else ({ IconButton(onClick = { updateQuery("") }) { Icon(Icons.Close, "Clear search") } }))
    if (family == null) {
        val shelves = CardShelf.entries.filter { sections || it != CardShelf.TODAY }
        ChipRow(selected = shelves.indexOf(shelf)) {
            items(shelves) { option ->
                FilterChip(selected = shelf == option, onClick = { shelf = option }, label = { Text(option.label) })
            }
        }
    }
    key(query, choosing, shelf) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (family == null && shelf == CardShelf.ALL && query.isBlank() && suggestions.isNotEmpty()) item {
                QuickAdd(suggestions) { add(it.key) }
            }
            if (home.isNotEmpty()) item { Eyebrow("Today") }
            items(home) { section ->
                EisenCard(Modifier.fillMaxWidth(), onClick = { add(section.key) }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(section.title, fontWeight = FontWeight.SemiBold)
                            Text(section.detail, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                            counts[section.key]?.let { Text("In layout · $it", style = MaterialTheme.typography.labelMedium, color = EisenColors.Primary) }
                        }
                        Icon(Icons.Plus, "Add ${section.title}", tint = EisenColors.Primary)
                    }
                }
            }
            if (groups.isEmpty() && home.isEmpty()) item {
                Text("No matching cards to add.")
                TextButton(onClick = { updateQuery(""); shelf = CardShelf.ALL; choosing = null }) { Text("Browse all cards") }
            }
            for ((group, choices) in groups) {
                item {
                    val label = when {
                        family == null -> group.label
                        family.insight is WorkoutDuration -> "Choose a routine"
                        else -> "Choose an exercise"
                    }
                    Eyebrow(label, Modifier.padding(top = 8.dp))
                }
                items(choices) { (card, choose) ->
                    val subjectName = card.insight?.subject.takeUnless { choose }
                    EisenCard(Modifier.fillMaxWidth(), onClick = { if (choose) choosing = card.key else add(card.key) }) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                CardTitle(card, small = true)
                                if (subjectName != null) Text(subjectName, color = EisenColors.Primary, fontWeight = FontWeight.SemiBold)
                                Text(if (choose || card.latest == null) card.description else card.summary,
                                    color = EisenColors.MutedForeground, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium)
                                val count = if (choose) cards.variants(card).sumOf { counts[it.key] ?: 0 } else counts[card.key] ?: 0
                                count.takeIf { it > 0 }?.let {
                                    Text("In layout · $it", style = MaterialTheme.typography.labelMedium, color = EisenColors.Primary)
                                }
                            }
                            if (!largeText()) CardMiniature(card)
                            val name = if (subjectName == null) card.title else "${card.title} for $subjectName"
                            Icon(if (choose) Icons.ChevronRight else Icons.Plus, "Add $name", tint = EisenColors.Primary)
                        }
                    }
                }
            }
        }
    }
}
