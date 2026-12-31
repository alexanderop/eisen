package io.github.alexanderop.eisen.feature.habits.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.habits.*

@get:StringRes
internal val HabitIdea.label: Int get() = when (this) {
    HabitIdea.STRENGTH -> R.string.habit_idea_strength
    HabitIdea.PROTEIN -> R.string.habit_idea_protein
    HabitIdea.STEPS -> R.string.habit_idea_steps
    HabitIdea.WORKOUT -> R.string.habit_idea_workout
    HabitIdea.CALORIES -> R.string.habit_idea_calories
    HabitIdea.WATER -> R.string.habit_idea_water
    HabitIdea.BEDTIME -> R.string.habit_idea_bedtime
    HabitIdea.STRETCH -> R.string.habit_idea_stretch
    HabitIdea.CREATINE -> R.string.habit_idea_creatine
    HabitIdea.VITAMINS -> R.string.habit_idea_vitamins
    HabitIdea.COLD_SHOWER -> R.string.habit_idea_cold_shower
    HabitIdea.READ -> R.string.habit_idea_read
    HabitIdea.MEDITATE -> R.string.habit_idea_meditate
    HabitIdea.JOURNAL -> R.string.habit_idea_journal
    HabitIdea.LANGUAGE -> R.string.habit_idea_language
    HabitIdea.NO_ALCOHOL -> R.string.habit_idea_no_alcohol
    HabitIdea.NO_SMOKING -> R.string.habit_idea_no_smoking
    HabitIdea.NO_SWEETS -> R.string.habit_idea_no_sweets
    HabitIdea.LESS_COFFEE -> R.string.habit_idea_less_coffee
    HabitIdea.TIDY -> R.string.habit_idea_tidy
    HabitIdea.CALL_FAMILY -> R.string.habit_idea_call_family
}

@get:StringRes
private val HabitIdeaGroup.label: Int get() = when (this) {
    HabitIdeaGroup.AUTOMATIC -> R.string.habit_ideas_automatic
    HabitIdeaGroup.HEALTH -> R.string.habit_ideas_health
    HabitIdeaGroup.MIND -> R.string.habit_ideas_mind
    HabitIdeaGroup.CUT_DOWN -> R.string.habit_ideas_cut_down
    HabitIdeaGroup.HOME -> R.string.habit_ideas_home
}

@Composable
internal fun SearchField(value: String, onValue: (String) -> Unit, hint: String, onDone: () -> Unit = {}) {
    OutlinedTextField(value, { onValue(it.take(80)) }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(hint) },
        leadingIcon = { Icon(Icons.Search, null) }, shape = RoundedCornerShape(16.dp),
        trailingIcon = if (value.isEmpty()) null else { { ActionIcon(Icons.Close, stringResource(R.string.shared_clear_search), onClick = { onValue("") }) } },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }))
}

/** Start from an idea or a name of your own. */
@Composable
internal fun HabitIdeas(model: Model, back: () -> Unit, start: (HabitIdea?, String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val name = query.trim()
    val words = rememberIconWords()
    BackHandler(onBack = back)
    Column(Modifier.fillMaxSize().imePadding()) {
        DetailHeader(stringResource(R.string.habit_new), back)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenInset).padding(bottom = ScreenBottom),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchField(query, { query = it }, stringResource(R.string.habit_own_name)) { if (name.isNotEmpty()) start(null, name) }
            if (name.isNotEmpty()) Surface(onClick = { start(null, name) }, color = EisenColors.Muted, contentColor = EisenColors.Foreground, shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HabitMark(remember(name, words) { words.guess(name) }, freeColor(model), size = 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.habit_create), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                        Text(name, style = MaterialTheme.typography.titleMedium)
                    }
                    Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
                }
            }
            for (group in HabitIdeaGroup.entries) IdeaGrid(model, stringResource(group.label), HabitIdea.entries.filter { it.group == group }, name,
                stringResource(R.string.habit_ideas_automatic_hint).takeIf { group == HabitIdeaGroup.AUTOMATIC }) { start(it, "") }
        }
    }
}

/** A colour no other habit has yet, while there is one. */
internal fun freeColor(model: Model): HabitColor {
    val used = model.state.habits.groupingBy { it.color }.eachCount()
    return listOf(HabitColor.BLUE, HabitColor.TEAL, HabitColor.PINK, HabitColor.GREEN, HabitColor.PURPLE, HabitColor.YELLOW, HabitColor.ORANGE, HabitColor.RED)
        .minBy { used[it] ?: 0 }
}

@Composable
private fun IdeaGrid(model: Model, title: String, ideas: List<HabitIdea>, query: String, hint: String?, start: (HabitIdea) -> Unit) {
    val named = ideas.map { it to stringResource(it.label) }.filter { (_, name) -> query.isEmpty() || name.contains(query, ignoreCase = true) }
    if (named.isEmpty()) return
    Column(Modifier.padding(top = 12.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        if (hint != null) Text(hint, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
    }
    for (row in named.chunked(if (largeText()) 1 else 2)) Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((idea, name) in row) {
            val added = model.state.habits.any {
                if (idea.source == HabitSource.MANUAL) it.name.equals(name, ignoreCase = true) else it.rules.last().source == idea.source
            }
            Surface(onClick = { start(idea) }, enabled = !added, color = EisenColors.Card, contentColor = EisenColors.Foreground, shape = RoundedCornerShape(18.dp),
                modifier = Modifier.weight(1f).fillMaxHeight().alpha(if (added) .5f else 1f)) {
                Row(Modifier.heightIn(min = 60.dp).padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HabitMark(idea.icon, idea.color, size = 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.labelLarge)
                        if (added) Text(stringResource(R.string.habit_added), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (row.size == 1 && !largeText()) Spacer(Modifier.weight(1f))
    }
}

@Composable
internal fun FirstHabit(model: Model, ideas: () -> Unit, start: (HabitIdea?, String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenInset).padding(bottom = ScreenBottom),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            for (idea in listOf(HabitIdea.WATER, HabitIdea.READ, HabitIdea.STRENGTH, HabitIdea.VITAMINS)) HabitMark(idea.icon, idea.color, size = 60.dp)
        }
        Text(stringResource(R.string.habit_empty_title), Modifier.fillMaxWidth().semantics { heading() }, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.habit_empty_hint), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = EisenColors.MutedForeground)
        IdeaGrid(model, stringResource(R.string.habit_ideas_automatic), listOf(HabitIdea.STRENGTH, HabitIdea.PROTEIN, HabitIdea.STEPS, HabitIdea.WORKOUT), "", null) { start(it, "") }
        IdeaGrid(model, stringResource(R.string.habit_ideas_popular), listOf(HabitIdea.WATER, HabitIdea.READ, HabitIdea.BEDTIME, HabitIdea.NO_ALCOHOL), "", null) { start(it, "") }
        Button(onClick = ideas, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = ButtonHeight)) {
            Text(stringResource(R.string.habit_see_all), fontWeight = FontWeight.Bold)
        }
    }
}
