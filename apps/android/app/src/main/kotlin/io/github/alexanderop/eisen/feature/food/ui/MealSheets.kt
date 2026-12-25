package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.app.elm.mealItemIcon
import io.github.alexanderop.eisen.app.elm.mealLook
import io.github.alexanderop.eisen.app.elm.afterMeal
import io.github.alexanderop.eisen.feature.food.mealItemOf
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.alexanderop.eisen.app.elm.entryIcon
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.feature.food.MAX_MEAL_ITEMS
import io.github.alexanderop.eisen.feature.food.Totals
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.MealSheet
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.openFoodDay
import io.github.alexanderop.eisen.app.elm.suggestedMealName
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.ActionIcon
import io.github.alexanderop.eisen.core.ui.ConfirmButton
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.Stepper
import io.github.alexanderop.eisen.feature.food.MAX_AMOUNT
import io.github.alexanderop.eisen.feature.food.MAX_MEAL_NAME
import io.github.alexanderop.eisen.feature.food.MIN_AMOUNT
import io.github.alexanderop.eisen.feature.food.Meal
import io.github.alexanderop.eisen.feature.food.amountText
import io.github.alexanderop.eisen.feature.food.gramsText
import io.github.alexanderop.eisen.app.elm.items
import io.github.alexanderop.eisen.feature.food.MAX_DAILIES
import io.github.alexanderop.eisen.feature.food.MAX_MEALS
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.mealTotals
import io.github.alexanderop.eisen.feature.food.totalsOf

/** The sheet of the meals, as the model says. */
@Composable
internal fun MealSheets(model: Model, sheet: MealSheet, dispatch: (Msg) -> Unit, close: () -> Unit) {
    when (sheet) {
        is MealSheet.Pick -> PickSheet(model, sheet, dispatch, close)
        MealSheet.All -> AllMealsSheet(model, dispatch, close)
        is MealSheet.Edit -> (sheet.usual?.meal ?: model.state.meals.firstOrNull { it.id == sheet.id })?.let {
            EditMealSheet(model, it, sheet, dispatch, close)
        }
    }
}

@Composable
internal fun NameField(name: String, onName: (String) -> Unit) {
    OutlinedTextField(
        value = name,
        onValueChange = { onName(it.take(MAX_MEAL_NAME)) },
        label = { Text(stringResource(R.string.ui_name_of_the_meal)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * A new meal from the day: a preview of the meal it makes (its picture, its name, its calories and the
 * share of each macro), the foods in it, each to take out, and the other foods of the day to add. The default name follows the recognized dish or the time of day.
 */
@Composable
private fun PickSheet(model: Model, sheet: MealSheet.Pick, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val entries = openFoodDay(model)?.entries.orEmpty()
    val picked = entries.filter { it.id in sheet.picked }
    val others = entries.filter { it.id !in sheet.picked }
    var typedName by rememberSaveable { mutableStateOf<String?>(null) }
    val name = typedName ?: suggestedMealName(model, picked)
    var picture by rememberSaveable { mutableStateOf(picked.map { it.diary?.picture }.distinct().singleOrNull()) }
    val totals = totalsOf(picked)
    FoodSheet("New meal", close) {
        ChooseMealPicture(mealLook(model, picked.map(::mealItemOf), null), picture) { picture = it }
        NameField(name) { typedName = it }
        MealTotals(totals, "${counted(picked.size, "food")} · ${kcalText(totals.kcal)} kcal · ${gramsText(totals.protein)} protein")
        if (picked.isEmpty()) {
            Text(stringResource(R.string.ui_nothing_in_this_meal_yet_add_a_food_of_this_day_below), color = EisenColors.MutedForeground)
        } else {
            Eyebrow(stringResource(R.string.ui_in_this_meal))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (entry in picked) {
                    PickRow(entry, entryIcon(model, entry), Icons.Close, "Take ${entry.name} out", EisenColors.MutedForeground) { dispatch(Msg.Food.TogglePick(entry.id)) }
                }
            }
        }
        PrimaryButton(stringResource(R.string.ui_save_meal), enabled = name.isNotBlank() && picked.isNotEmpty()) { dispatch(Msg.Food.SaveNewMeal(name, picture)) }
        var showOthers by rememberSaveable { mutableStateOf(false) }
        if (others.isNotEmpty() && picked.size < MAX_MEAL_ITEMS) {
            TextButton(onClick = { showOthers = !showOthers }) {
                Text(stringResource(R.string.ui_more_from_this_day))
                Icon(if (showOthers) Icons.ChevronUp else Icons.ChevronDown, null)
            }
        }
        if (showOthers && others.isNotEmpty() && picked.size < MAX_MEAL_ITEMS) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (entry in others) {
                    PickRow(entry, entryIcon(model, entry), Icons.Plus, "Add ${entry.name}", EisenColors.Primary, dim = true) { dispatch(Msg.Food.TogglePick(entry.id)) }
                }
            }
        }
    }
}

/**
 * What a meal adds up to: its calories large, one bar split by where they come from (protein, carbs, fat), and the grams
 * of each under it. TalkBack reads [summary], then the carbs and the fat.
 */
@Composable
private fun MealTotals(totals: Totals, summary: String) {
    val parts = listOf(
        Triple("protein", totals.protein, EisenColors.Primary),
        Triple("carbs", totals.carbs, EisenColors.Rest),
        Triple("fat", totals.fat, EisenColors.Warn),
    )
    // The share of the calories, as each gram gives them: 4 kcal protein and carbs, 9 fat.
    val shares = parts.map { (label, grams, _) -> (if (label == "fat") 9 else 4) * grams.coerceAtLeast(0.0) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(EisenColors.Muted)
            .clearAndSetSemantics { contentDescription = "$summary, ${gramsText(totals.carbs)} carbs, ${gramsText(totals.fat)} fat" }.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(kcalText(totals.kcal), fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = EisenColors.Foreground)
            Text("kcal", fontWeight = FontWeight.Bold, color = EisenColors.MutedForeground, modifier = Modifier.padding(bottom = 5.dp))
        }
        MacroBar(shares, parts.map { it.third })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for ((label, grams, color) in parts) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                    Text("${gramsText(grams)} $label", fontSize = 14.sp, color = EisenColors.Foreground)
                }
            }
        }
    }
}

/** A food of the day in the new meal's sheet: its picture, name, amount and calories, and one button: [action]. */
@Composable
private fun PickRow(entry: FoodEntry, icon: FoodIcon, glyph: ImageVector, action: String, tint: Color, dim: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp))
            .then(if (dim) Modifier.border(1.dp, EisenColors.Border, RoundedCornerShape(14.dp)) else Modifier.background(EisenColors.Muted))
            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RowIcon(icon)
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { }) {
            Text(entry.name, fontWeight = FontWeight.SemiBold, color = if (dim) EisenColors.MutedForeground else EisenColors.Foreground)
            Text(listOfNotNull(entry.amount?.let { amountText(it, entry.unit) }, "${kcalText(entry.kcal)} kcal").joinToString(" · "), color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
        ActionIcon(glyph, action, onClick = onClick, button = Modifier.size(48.dp), tint = tint)
    }
}

/** Every meal, each to change or delete. */
@Composable
private fun AllMealsSheet(model: Model, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val meals = model.state.meals
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val meal = meals.firstOrNull { it.id == selected }
    if (meal != null) {
        FoodSheet(meal.name, close) {
            MealPicture(mealLook(model, meal.items, meal))
            Text(meal.items.joinToString(" + ") { item ->
                item.amount?.let { "${amountText(it, item.unit)} ${item.name}" } ?: item.name
            }, color = EisenColors.MutedForeground)
            PrimaryButton("Log ${kcalText(mealTotals(meal).kcal)} kcal") { dispatch(Msg.Food.AddMeal(meal.id)) }
            if (model.state.dailies.size < MAX_DAILIES) SecondaryButton(stringResource(R.string.shared_schedule_meal)) { dispatch(Msg.Food.ScheduleMeal(meal.id)) }
            SecondaryButton(stringResource(R.string.ui_edit_meal)) { dispatch(Msg.Food.EditMeal(meal.id)) }
            ConfirmButton("Remove saved meal", "Tap again to delete", onConfirm = {
                selected = null
                dispatch(Msg.Food.DeleteMeal(meal.id))
            }, modifier = Modifier.fillMaxWidth())
        }
        return
    }
    FoodSheet("Saved meals", close) {
        if (meals.isEmpty()) Text("No meals yet. Log what you eat together, then \"Save as meal\" under it.", color = EisenColors.MutedForeground)
        Column {
            meals.forEachIndexed { index, meal ->
                if (index > 0) HorizontalDivider(color = EisenColors.Border)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClickLabel = "Open saved meal") { selected = meal.id }.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    MealPicture(mealLook(model, meal.items, meal))
                    Column(Modifier.weight(1f)) {
                        Text(meal.name, fontWeight = FontWeight.SemiBold)
                        Text("${counted(meal.items.size, "food")} · ${kcalText(mealTotals(meal).kcal)} kcal", color = EisenColors.MutedForeground, fontSize = 13.sp)
                    }
                    Icon(Icons.ChevronRight, null)
                }
            }
        }
    }
}

/** A meal changed: its name, the amount of each food, a food taken out; or the meal deleted. */
@Composable
private fun EditMealSheet(model: Model, meal: Meal, sheet: MealSheet.Edit, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val usual = sheet.usual
    var name by rememberSaveable(meal.id) { mutableStateOf(meal.name.take(MAX_MEAL_NAME)) }
    var naming by rememberSaveable { mutableStateOf(false) }
    val items = sheet.items()
    var picture by rememberSaveable(meal.id) { mutableStateOf(meal.picture) }
    FoodSheet(if (usual == null) "Change meal" else "Adjust meal", close) {
        if (usual == null || naming) ChooseMealPicture(mealLook(model, items, null), picture) { picture = it }
        if (usual == null) NameField(name) { name = it }
        else Text(stringResource(R.string.ui_adjust_today_s_meal_your_saved_meals_stay_the_same), color = EisenColors.MutedForeground)
        sheet.rows.forEachIndexed { index, row ->
            val item = items[index]
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    RowIcon(mealItemIcon(model, item))
                    Column(Modifier.weight(1f)) {
                        Text(item.name, fontWeight = FontWeight.SemiBold)
                        Text("${kcalText(item.kcal)} kcal · ${gramsText(item.protein)} protein", color = EisenColors.MutedForeground, fontSize = 13.sp)
                    }
                    ActionIcon(Icons.Trash, "Remove ${item.name}", onClick = { dispatch(Msg.Food.RemoveMealItem(index)) })
                }
                val amount = row.amount
                if (amount != null) {
                    Stepper(
                        value = amount,
                        onValueChange = { dispatch(Msg.Food.SetMealAmount(index, it)) },
                        step = 10.0,
                        snap = 1.0,
                        min = MIN_AMOUNT,
                        max = MAX_AMOUNT,
                        label = "amount of ${item.name}",
                        format = { amountText(it, item.unit) },
                    )
                }
            }
        }
        if (sheet.rows.isEmpty()) Text(stringResource(R.string.ui_no_food_left_close_to_keep_the_original_meal), color = EisenColors.MutedForeground)
        val total = mealTotals(Meal(meal.id, name, items))
        Text("${counted(items.size, "food")} · ${kcalText(total.kcal)} kcal · ${gramsText(total.protein)} protein", color = EisenColors.MutedForeground)
        if (usual != null) {
            val day = openFoodDay(model) ?: return@FoodSheet
            Eyebrow(stringResource(R.string.ui_after_this_meal))
            Text(afterMeal(day, total), fontWeight = FontWeight.Bold)
            PrimaryButton("Log ${kcalText(total.kcal)} kcal", enabled = items.isNotEmpty()) { dispatch(Msg.Food.LogAdjusted) }
            if (items.size == meal.items.size) SecondaryButton(stringResource(R.string.ui_use_these_portions_next_time)) { dispatch(Msg.Food.RememberPortions) }
            if (model.state.meals.size < MAX_MEALS && items.isNotEmpty()) {
                if (naming) {
                    NameField(name) { name = it }
                    PrimaryButton(stringResource(R.string.ui_save_meal), enabled = name.isNotBlank()) { dispatch(Msg.Food.SaveUsual(name, picture)) }
                } else SecondaryButton(stringResource(R.string.shared_save_as_meal)) { naming = true }
            }
            return@FoodSheet
        }
        PrimaryButton(stringResource(R.string.ui_save_meal), enabled = name.isNotBlank() && sheet.rows.isNotEmpty()) { dispatch(Msg.Food.SaveMeal(name, picture)) }
        ConfirmButton("Delete meal", "Tap again to delete", onConfirm = { dispatch(Msg.Food.DeleteMeal(meal.id)) }, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.shared_what_you_logged_of_it_keeps_its_numbers), color = EisenColors.MutedForeground, fontSize = 13.sp)
    }
}
