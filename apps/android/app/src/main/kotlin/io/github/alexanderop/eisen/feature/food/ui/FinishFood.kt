package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.feature.food.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FinishFood(model: Model, finish: FinishState, dispatch: (Msg) -> Unit) {
    val usual = remember(model.state, model.now, model.zone) { finishSuggestion(model) }
    val logged = finish.loggedMeal
    val shake = usual != null && logged == null && recognizeMeal(usual.meal.items) in shakePictures
    var editing by rememberSaveable(usual?.preference?.ids) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 70.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val picture = logged ?: usual?.meal?.let { mealLook(model, it.items, it) }
        if (picture != null) MealPicture(picture)
        else Icon(Icons.Food, null, Modifier.size(36.dp), tint = EisenColors.MutedForeground)
        Column(Modifier.weight(1f)) {
            Text(logged?.let { "Logged · ${it.title}" } ?: usual?.meal?.name ?: "Protein today", fontWeight = FontWeight.Bold)
            val label = if (usual == null || logged != null) todayProtein(model).label else {
                val reason = if (usual.afterTraining) "After training" else "Your usual"
                "$reason · ${gramsText(mealTotals(usual.meal).protein)} protein"
            }
            Text(label, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
            if (shake) TextButton(onClick = { editing = true }, contentPadding = PaddingValues(0.dp)) {
                Text(stringResource(R.string.shared_adjust))
            }
        }
        FilledTonalButton(
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = EisenColors.Primary.copy(.1f), contentColor = EisenColors.Primary),
            contentPadding = PaddingValues(horizontal = 12.dp), onClick = {
                when {
                    logged != null -> dispatch(Msg.Home.UndoFinishMeal)
                    shake && usual != null -> dispatch(Msg.Home.LogFinishMeal(usual.preference.ids, 2))
                    usual != null -> editing = true
                    else -> dispatch(Msg.Food.OpenAdd)
                }
            },
        ) { Text(if (logged != null) stringResource(R.string.shared_undo) else if (shake) stringResource(R.string.ui_log_shake) else stringResource(R.string.shared_log_food)) }
    }
    if (!editing || usual == null || logged != null) return
    var halves by rememberSaveable(usual.preference.ids) { mutableIntStateOf(2) }
    val meal = finishPortion(usual, halves) ?: return
    val totals = mealTotals(meal)
    ModalBottomSheet(onDismissRequest = { editing = false }, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card, contentColor = EisenColors.Foreground) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Eyebrow(if (usual.afterTraining) "Your usual after training" else "Usually around now")
            Text(meal.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            meal.items.forEach { item ->
                Text("${item.name} · ${item.amount?.let { amountText(it, item.unit) }.orEmpty()}", color = EisenColors.MutedForeground)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                ActionIcon(Icons.Minus, stringResource(R.string.ui_smaller_portion), onClick = { halves-- }, enabled = finishPortion(usual, halves - 1) != null)
                Text("${formatNumber(halves / 2.0)} × usual", fontWeight = FontWeight.Bold)
                ActionIcon(Icons.Plus, stringResource(R.string.ui_larger_portion), onClick = { halves++ }, enabled = finishPortion(usual, halves + 1) != null)
            }
            Text("${kcalText(totals.kcal)} kcal · ${gramsText(totals.protein)} protein")
            Text(afterMeal(foodToday(model), totals), color = EisenColors.MutedForeground)
            Button(onClick = {
                editing = false
                dispatch(Msg.Home.LogFinishMeal(usual.preference.ids, halves))
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.shared_log_meal)) }
        }
    }
}
