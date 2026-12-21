package io.github.alexanderop.eisen.feature.food.ui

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
        for (usual in meals) {
            val meal = usual.meal
            val totals = mealTotals(meal)
            val ids = usual.preference.ids
            if (usual != first) HorizontalDivider(color = EisenColors.Border)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Adjust") {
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
                        Text("Adjust", color = EisenColors.Primary, style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (usual == first && !largeText()) {
                    FilledTonalButton(onClick = { dispatch(Msg.Food.Usual(ids, UsualAction.LOG)) },
                        contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Log meal")
                    }
                } else if (usual != first) {
                    TextButton(onClick = { dispatch(Msg.Food.Usual(ids, UsualAction.LOG)) },
                        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Log ${meal.name}" }) {
                        Text("Log")
                    }
                    UsualOptions(usual, dispatch)
                }
            }
            if (usual == first && largeText()) SecondaryButton("Log meal") { dispatch(Msg.Food.Usual(ids, UsualAction.LOG)) }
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
        IconButton(onClick = { menu = true }) { Icon(More, "Options for ${usual.meal.name}", tint = EisenColors.MutedForeground) }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Why this meal?") }, onClick = { menu = false; why = true })
            DropdownMenuItem(text = { Text(if (pref.preferred) "Remove priority" else "I eat this regularly") }, onClick = { act(UsualAction.PREFER) })
            DropdownMenuItem(text = { Text("Change usual portions") }, onClick = { act(UsualAction.ADJUST) })
            DropdownMenuItem(text = { Text("Don't suggest again") }, onClick = { act(UsualAction.HIDE) })
        }
    }
    if (why) AlertDialog(
        onDismissRequest = { why = false },
        title = { Text("Why this meal?") },
        text = { Text("You logged this or a similar meal on ${explanation(usual)} in the past four weeks. Recent meals and your training times help decide what comes first. This stays on your phone.") },
        confirmButton = { TextButton(onClick = { why = false }) { Text("Got it") } },
    )
}
