package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ScrollState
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.food.ui.GradeSheet
import io.github.alexanderop.eisen.feature.food.ui.SourceDetail

/** Snapshot taken on click, before a lazy row can scroll off screen. */
internal class CardOrigin {
    var bounds: Rect? = null
}

internal fun Modifier.trackCard(origin: CardOrigin) = onGloballyPositioned { origin.bounds = it.boundsInRoot() }

@Composable
private fun Modifier.expansion(origin: CardOrigin?): Modifier {
    val start = remember { origin?.bounds } ?: return this
    if (rememberReducedMotion()) return this
    val expansion = remember { Animatable(0f) }
    val motion = MaterialTheme.motionScheme
    LaunchedEffect(Unit) { expansion.animateTo(1f, motion.defaultSpatialSpec()) }
    // Material owns vertical travel and dismissal. Expand the sheet from the source column.
    return graphicsLayer {
        val remaining = 1f - expansion.value
        scaleX = 1f - remaining * (1f - start.width / size.width.coerceAtLeast(1f)).coerceIn(.08f, .72f)
        scaleY = 1f - remaining * .16f
        translationX = remaining * (start.center.x - size.width / 2)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CardSheet(
    title: String, action: String?, onAction: () -> Unit, close: () -> Unit,
    enabled: Boolean = true, card: ProgressCard? = null, origin: CardOrigin? = null,
    scroll: ScrollState = rememberScrollState(),
    headerAction: @Composable () -> Unit = {}, body: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(modifier = Modifier.expansion(origin), onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (card != null) Icon(cardIcon(card), null, Modifier.padding(end = 8.dp), tint = card.tint())
                Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                headerAction()
                ActionIcon(Icons.Close, stringResource(R.string.shared_close), onClick = close)
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(12.dp), content = body)
            if (action != null) Button(onClick = onAction, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.medium) { Text(action) }
        }
    }
}

@Composable
internal fun CardDetail(model: Model, initial: ProgressCard, cards: ProgressCards, dispatch: (Msg) -> Unit,
                        index: Int? = null, origin: CardOrigin? = null, close: () -> Unit) {
    var choice by rememberSaveable(initial.family) { mutableStateOf(initial.key) }
    val summary = cards.byKey[choice] ?: initial
    // Only the history sheet needs a full calendar year; do not make every Today card do that work.
    val card = if (summary.mix == null && summary.insight == null) {
        rememberProgressCards(model, expandedHistory = true).byKey[summary.key] ?: summary
    } else summary
    val variants = cards.variants(summary)
    var editGoal by rememberSaveable { mutableStateOf(false) }
    var entryDay by rememberSaveable { mutableStateOf<String?>(null) }
    if (card.key == "steps") {
        entryDay?.let { day ->
            StepEntry(model, day, dispatch, removed = close) { entryDay = null }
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
            else cards.editPin(index, card.key.takeIf { replace }))
        close()
    }
    val pinAction = @Composable {
        if (!replace) ActionIcon(
            if (copies > 0) PinFilled else PinOutline,
            action,
            onClick = pin,
            glyph = Modifier.size(21.dp).rotate(32f),
            tint = if (copies > 0) EisenColors.Primary else EisenColors.MutedForeground,
        )
    }
    if (card.insight is GradeInsight) {
        val updatePin: ((String) -> Unit)? = if (index != null && card.insight.grade != null) {
            { key -> dispatch(cards.editPin(index, key)); close() }
        } else null
        GradeSheet(model, today(model), dispatch, card.insight, pinAction, updatePin, close)
        return
    }
    val steps = card.key == "steps"
    val firstWeight = card.group == CardGroup.WEIGHT && card.points.isEmpty()
    val primary = when {
        steps -> if (today(model) in model.state.dailySteps) "Edit steps" else "Log steps"
        replace -> action
        firstWeight -> stringResource(R.string.shared_log_weight)
        goal != null -> if (goal.target == null) "Set lift goal" else "Edit lift goal"
        else -> null
    }
    val scroll = rememberScrollState()
    CardSheet(card.title, primary, {
        when {
            steps -> entryDay = today(model)
            replace -> pin()
            firstWeight -> {
                close()
                dispatch(Msg.Weight.Open())
            }
            goal != null -> editGoal = true
        }
    }, close, card = card, origin = origin, scroll = scroll, headerAction = pinAction) {
        if (variants.size > 1) {
            ChipRow(selected = variants.indexOf(summary), contentPadding = PaddingValues(0.dp)) {
                items(variants) { option ->
                    FilterChip(selected = card.key == option.key, onClick = { choice = option.key },
                        label = { Text(option.insight?.subject.orEmpty(), Modifier.widthIn(max = ChipLabelMax)) })
                }
            }
        }
        val sources = card.sources
        if (sources != null) {
            SourceDetail(model, sources.mix.daily.last().first.toString(), sources.nutrient) { choice = it.key }
            Text(stringResource(R.string.ui_today_cards_always_show_the_last_7_days), color = EisenColors.MutedForeground)
        } else key(card.key) {
            when {
                steps -> StepHistory(model, card, dispatch, log = { entryDay = it }, goal = { editGoal = true })
                card.mix != null -> MixDetail(card, card.mix)
                card.insight != null -> InsightDetail(model, card, card.insight, scroll, dispatch, close) { id ->
                    close()
                    dispatch(Msg.Food.OpenAdd)
                    if (id != null) dispatch(Msg.Food.Pick(id))
                }
                else -> TrendDetail(model, card, scroll) {
                    close()
                    dispatch(Msg.Food.OpenAdd)
                }
            }
        }
        if (replace && goal != null) OutlinedButton(onClick = { editGoal = true }, modifier = Modifier.fillMaxWidth()) {
            Text(if (goal.target == null) stringResource(R.string.ui_set_lift_goal) else stringResource(R.string.ui_edit_lift_goal))
        }
    }
}
