package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
    Eyebrow(stringResource(R.string.ui_quick_add), Modifier.padding(start = 16.dp, top = 24.dp, bottom = 10.dp))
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

@Composable
internal fun CardPicker(cards: ProgressCards, draft: List<String>, back: () -> Unit, add: (String) -> Unit) {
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
    val suggestions = remember(cards, draft) {
        cards.suggestions(draft)
    }
    val (home, groups) = remember(cards, query, shelf, family) { cards.catalog(query, shelf, true, family) }
    Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        ActionIcon(Icons.Back, if (family == null) "Back to layout" else "Back to cards", onClick = ::goBack)
        Text(family?.title ?: stringResource(R.string.shared_add_a_card), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold)
    }
    OutlinedTextField(query, ::updateQuery, Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true,
        label = { Text(stringResource(R.string.ui_search_cards_and_exercises)) },
        leadingIcon = { Icon(Icons.Search, null) },
        trailingIcon = if (query.isEmpty()) null else ({ ActionIcon(Icons.Close, stringResource(R.string.shared_clear_search), onClick = { updateQuery("") }) }))
    if (family == null) {
        val shelves = CardShelf.entries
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
            if (home.isNotEmpty()) item { Eyebrow(stringResource(R.string.shared_today)) }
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
                Text(stringResource(R.string.ui_no_matching_cards_to_add))
                TextButton(onClick = { updateQuery(""); shelf = CardShelf.ALL; choosing = null }) { Text("Browse all cards") }
            }
            for ((group, choices) in groups) {
                item {
                    val label = when {
                        family == null -> group.label
                        family.insight is GradeInsight -> "Choose a grade and period"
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
