package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.UsualAction
import io.github.alexanderop.eisen.app.elm.mealLook
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.food.*
import kotlinx.coroutines.delay

@Composable
private fun explanation(usual: UsualMeal): String {
    val days = when {
        !usual.weekdayPattern -> "days"
        usual.weekend -> "weekend days"
        else -> "weekdays"
    }
    val timing = if (usual.afterTraining) "after training" else "around ${clockLabel(usual.minute)}"
    return "${usual.days} $days $timing"
}

/** Notes the usual meal of [ids] once most of it has been on screen for a moment, and again on a new [day]. */
@Composable
internal fun Modifier.noteSeen(ids: List<String>, day: String?, dispatch: (Msg) -> Unit): Modifier {
    var visible by remember(ids) { mutableStateOf(false) }
    val send by rememberUpdatedState(dispatch)
    LaunchedEffect(ids, day, visible) {
        if (!visible) return@LaunchedEffect
        delay(500)
        send(Msg.Food.UsualSeen(ids))
    }
    return onVisibilityChanged(minFractionVisible = 0.6f) { visible = it }
}

private fun skipsText(skips: Int): String = when (skips) {
    0 -> ""
    1 -> " It moved down because you ate something else the last time it was offered."
    else -> " It moved down because you ate something else the last $skips times it was offered."
}

private fun portionsLabel(usual: UsualMeal): String {
    val item = usual.meal.items.singleOrNull { it.foodId in usual.changed } ?: return "Use your latest portions next time"
    return "Use ${amountText(usual.changed.getValue(item.foodId.orEmpty()), item.unit)} ${item.name} next time"
}

@Composable
internal fun UsualMeals(model: Model, meals: List<UsualMeal>, dispatch: (Msg) -> Unit) {
    val first = meals.firstOrNull() ?: return
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(EisenColors.Card)
        .border(1.dp, EisenColors.Border, shape).padding(horizontal = 12.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Eyebrow(if (first.afterTraining) "After training" else "Usually around now", Modifier.weight(1f))
            UsualOptions(first, dispatch)
        }
        for (usual in meals) key(usual.preference.ids) {
            val meal = usual.meal
            val totals = mealTotals(meal)
            val ids = usual.preference.ids
            if (usual != first) HorizontalDivider(color = EisenColors.Border)
            Row(Modifier.fillMaxWidth().noteSeen(ids, model.food.day, dispatch), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = stringResource(R.string.shared_adjust)) {
                    dispatch(Msg.Food.Usual(ids, UsualAction.ADJUST))
                }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MealPicture(mealLook(model, meal.items, meal))
                    Column(Modifier.weight(1f)) {
                        Text(meal.name, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${kcalText(totals.kcal)} kcal · ${gramsText(totals.protein)} protein",
                            style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
                        if (usual == first) Text(meal.items.joinToString(" · ") { item ->
                            "${item.amount?.let { amountText(it, item.unit) }.orEmpty()} ${item.name}"
                        }, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                            color = EisenColors.MutedForeground)
                        Text(stringResource(R.string.shared_adjust), color = EisenColors.Primary, style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (usual == first && !largeText()) {
                    FilledTonalButton(onClick = { dispatch(Msg.Food.Usual(ids, UsualAction.LOG)) },
                        contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.shared_log_meal))
                    }
                } else if (usual != first) {
                    TextButton(onClick = { dispatch(Msg.Food.Usual(ids, UsualAction.LOG)) },
                        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Log ${meal.name}" }) {
                        Text(stringResource(R.string.shared_log))
                    }
                    UsualOptions(usual, dispatch)
                }
            }
            if (usual.changed.isNotEmpty()) TextButton(onClick = { dispatch(Msg.Food.Usual(ids, UsualAction.PORTIONS)) },
                modifier = Modifier.heightIn(min = 48.dp)) { Text(portionsLabel(usual)) }
            if (usual == first && largeText()) SecondaryButton(stringResource(R.string.shared_log_meal)) { dispatch(Msg.Food.Usual(ids, UsualAction.LOG)) }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun UsualOptions(usual: UsualMeal, dispatch: (Msg) -> Unit) {
    val pref = usual.preference
    var menu by remember(pref.ids) { mutableStateOf(false) }
    var why by remember(pref.ids) { mutableStateOf(false) }
    fun act(action: UsualAction) {
        menu = false
        dispatch(Msg.Food.Usual(pref.ids, action))
    }
    Box {
        ActionIcon(More, "Options for ${usual.meal.name}", onClick = { menu = true }, tint = EisenColors.MutedForeground)
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.ui_why_this_meal)) }, onClick = { menu = false; why = true })
            DropdownMenuItem(text = { Text(if (pref.preferred) stringResource(R.string.ui_remove_priority) else "I eat this regularly") }, onClick = { act(UsualAction.PREFER) })
            DropdownMenuItem(text = { Text(stringResource(R.string.ui_change_usual_portions)) }, onClick = { act(UsualAction.ADJUST) })
            DropdownMenuItem(text = { Text(stringResource(R.string.ui_don_t_suggest_again)) }, onClick = { act(UsualAction.HIDE) })
        }
    }
    if (why) AlertDialog(
        onDismissRequest = { why = false },
        title = { Text(stringResource(R.string.ui_why_this_meal)) },
        text = { Text("You logged this or a similar meal on ${explanation(usual)} in the past four weeks. Recent meals and your training times help decide what comes first.${skipsText(usual.skips)} This stays on your phone.") },
        confirmButton = { TextButton(onClick = { why = false }) { Text(stringResource(R.string.ui_got_it)) } },
    )
}
