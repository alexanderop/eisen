package io.github.alexanderop.eisen.feature.food.ui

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.UsualAction
import io.github.alexanderop.eisen.app.elm.entryIcon
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.food.*

private fun explanation(usual: UsualMeal): String {
    val days = when {
        !usual.weekdayPattern -> "days"
        usual.weekend -> "weekend days"
        else -> "weekdays"
    }
    val timing = if (usual.afterTraining) "after training" else "around ${clockText(usual.minute)}"
    return "${usual.days} $days $timing"
}

@Composable
internal fun UsualMeals(model: Model, meals: List<UsualMeal>, dispatch: (Msg) -> Unit) {
    val first = meals.firstOrNull() ?: return
    val shape = RoundedCornerShape(22.dp)
    val wash = Brush.linearGradient(listOf(EisenColors.Primary.copy(alpha = 0.10f), EisenColors.Card))
    Column(
        Modifier.fillMaxWidth().clip(shape).background(EisenColors.Card).background(wash)
            .border(1.dp, EisenColors.Primary.copy(alpha = 0.18f), shape).padding(horizontal = 16.dp).padding(bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Eyebrow(if (first.afterTraining) "After training" else "Usually around now", Modifier.weight(1f), EisenColors.Primary)
            UsualOptions(first, dispatch)
        }
        val meal = first.meal
        val totals = mealTotals(meal)
        val icons = meal.items.map { entryIcon(model, entryOfItem(it, "", 0, "")) }.distinct()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(meal.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = EisenColors.Foreground)
                Text("${kcalText(totals.kcal)} kcal · ${gramsText(totals.protein)} protein", color = EisenColors.Foreground)
            }
            if (!largeText()) {
                Row(horizontalArrangement = Arrangement.spacedBy((-18).dp)) {
                    for (icon in icons.take(2)) FoodIconImage(icon, size = 56.dp)
                }
            }
        }
        Text(meal.items.joinToString(" · ") { item ->
            val amount = item.amount?.let { amountText(it, item.unit) }.orEmpty()
            "$amount ${item.name}"
        }, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground, modifier = Modifier.padding(top = 8.dp))
        Text(explanation(first), style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
        fun act(action: UsualAction) = dispatch(Msg.Food.Usual(first.preference.ids, action))
        if (largeText()) {
            PrimaryButton("Log meal") { act(UsualAction.LOG) }
            Spacer(Modifier.height(8.dp))
            SecondaryButton("Adjust") { act(UsualAction.ADJUST) }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1.25f)) { PrimaryButton("Log meal") { act(UsualAction.LOG) } }
                Box(Modifier.weight(1f)) { SecondaryButton("Adjust") { act(UsualAction.ADJUST) } }
            }
        }
        for (other in meals.drop(1)) {
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = EisenColors.Border)
            val ids = other.preference.ids
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Adjust") {
                    dispatch(Msg.Food.Usual(ids, UsualAction.ADJUST))
                }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RowIcon(entryIcon(model, entryOfItem(other.meal.items.first(), "", 0, "")))
                    Column {
                        Text(other.meal.name, fontWeight = FontWeight.SemiBold, color = EisenColors.Foreground)
                        Text("${kcalText(mealTotals(other.meal).kcal)} kcal", color = EisenColors.MutedForeground)
                    }
                }
                IconButton(onClick = { dispatch(Msg.Food.Usual(ids, UsualAction.LOG)) }) {
                    Icon(Icons.Plus, "Log ${other.meal.name}", tint = EisenColors.Primary)
                }
                UsualOptions(other, dispatch)
            }
        }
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
