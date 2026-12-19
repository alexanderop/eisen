package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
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
internal fun CardSheet(
    title: String, action: String, onAction: () -> Unit, close: () -> Unit,
    enabled: Boolean = true, body: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = close) { Icon(Icons.Close, "Close") }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp), content = body)
            Button(onClick = onAction, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.medium) { Text(action) }
        }
    }
}

@Composable
internal fun CardDetail(model: Model, initial: ProgressCard, cards: ProgressCards, dispatch: (Msg) -> Unit,
                        index: Int? = null, close: () -> Unit) {
    var choice by rememberSaveable(initial.family) { mutableStateOf(initial.key) }
    val card = cards.byKey[choice] ?: initial
    val variants = cards.variants(card)
    var editGoal by rememberSaveable { mutableStateOf(false) }
    var entryDay by rememberSaveable { mutableStateOf<String?>(null) }
    if (card.key == "steps") {
        entryDay?.let { day ->
            StepEntry(model, day, dispatch) { entryDay = null }
            return
        }
        if (editGoal) {
            StepGoalSheet(model, dispatch) { editGoal = false }
            return
        }
    }
    val goal = card.insight as? LiftTarget
    if (editGoal && goal != null) {
        LiftGoalSheet(model, goal.id, dispatch) { editGoal = false }
        return
    }
    var count by rememberSaveable(card.key) { mutableIntStateOf(8) }
    val copies = cards.copies(card.key)
    val replace = index != null && card.key != initial.key
    val action = when {
        replace -> "Update card"
        copies == 0 -> "Pin to Today"
        index == null && copies > 1 -> "Remove all $copies from Today"
        else -> "Remove from Today"
    }
    val pin = {
        dispatch(if (index == null) cards.toggle(card.key)
            else Msg.Home.SetCards(cards.keys.toMutableList().apply {
                if (replace) set(index, card.key) else removeAt(index)
            }))
        close()
    }
    if (card.key == "steps") {
        val today = today(model)
        CardSheet(card.title, if (today in model.state.dailySteps) "Edit steps" else "Log steps",
            { entryDay = today }, close) {
            StepHistory(model, card, dispatch, action, pin, log = { entryDay = it }, goal = { editGoal = true })
        }
        return
    }
    CardSheet(card.title, action, pin, close) {
        if (variants.size > 1) {
            ChipRow(selected = variants.indexOf(card), contentPadding = PaddingValues(0.dp)) {
                items(variants) { option ->
                    FilterChip(selected = card.key == option.key, onClick = { choice = option.key },
                        label = { Text(option.insight?.subject.orEmpty(), Modifier.widthIn(max = ChipLabelMax)) })
                }
            }
        }
        Text(card.description, color = EisenColors.MutedForeground)
        if (card.insight != null) {
            EisenCard { InsightCard(card, card.insight, detail = true) }
            if (goal != null) OutlinedButton(onClick = { editGoal = true }, modifier = Modifier.fillMaxWidth()) {
                Text(if (goal.target == null) "Set lift goal" else "Edit lift goal")
            }
        } else if (card.mix != null) {
            EisenCard { MixCard(card, card.mix, detail = true) }
        } else if (card.points.isEmpty()) {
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
