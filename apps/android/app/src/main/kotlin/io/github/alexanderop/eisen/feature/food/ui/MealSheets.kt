package io.github.alexanderop.eisen.feature.food.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.zIndex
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import io.github.alexanderop.eisen.core.ui.ConfirmButton
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.Stepper
import io.github.alexanderop.eisen.feature.food.MAX_AMOUNT
import io.github.alexanderop.eisen.feature.food.MAX_MEAL_NAME
import io.github.alexanderop.eisen.feature.food.MIN_AMOUNT
import io.github.alexanderop.eisen.feature.food.Meal
import io.github.alexanderop.eisen.feature.food.MealItem
import io.github.alexanderop.eisen.feature.food.amountText
import io.github.alexanderop.eisen.feature.food.gramsText
import io.github.alexanderop.eisen.feature.food.itemWithAmount
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.mealTotals
import io.github.alexanderop.eisen.feature.food.totalsOf

/** "Breakfast · 646 kcal". */
private fun mealText(meal: Meal): String = "${meal.name} · ${kcalText(mealTotals(meal).kcal)} kcal"

/** The meals as chips: one tap logs every food of one, with Undo. [onEdit] adds "Edit meals" after them. */
@Composable
internal fun MealChips(meals: List<Meal>, modifier: Modifier = Modifier, onEdit: (() -> Unit)? = null, onAdd: (Meal) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Eyebrow("Meals · one tap adds")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (meal in meals) {
                SuggestionChip(
                    onClick = { onAdd(meal) },
                    label = { Text(mealText(meal), fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Add meal ${meal.name}, ${kcalText(mealTotals(meal).kcal)} kcal" },
                    colors = SuggestionChipDefaults.suggestionChipColors(containerColor = EisenColors.Muted, labelColor = EisenColors.Foreground),
                    border = BorderStroke(1.dp, EisenColors.Border),
                )
            }
            if (onEdit != null) {
                SuggestionChip(
                    onClick = onEdit,
                    label = { Text("Edit meals", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = SuggestionChipDefaults.suggestionChipColors(labelColor = EisenColors.Primary),
                    border = null,
                )
            }
        }
    }
}

/** The sheet of the meals, as the model says. */
@Composable
internal fun MealSheets(model: Model, sheet: MealSheet, dispatch: (Msg) -> Unit, close: () -> Unit) {
    when (sheet) {
        is MealSheet.Pick -> PickSheet(model, sheet, dispatch, close)
        MealSheet.All -> AllMealsSheet(model.state.meals, dispatch, close)
        is MealSheet.Edit -> model.state.meals.firstOrNull { it.id == sheet.id }?.let { EditMealSheet(it, sheet, dispatch, close) }
    }
}

@Composable
private fun NameField(name: String, onName: (String) -> Unit) {
    OutlinedTextField(
        value = name,
        onValueChange = { onName(it.take(MAX_MEAL_NAME)) },
        label = { Text("Name of the meal") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * A new meal from the day: a preview of the meal it makes (the pictures of its foods, its name, its calories and the
 * share of each macro), the foods in it, each to take out, and the other foods of the day to add. The name follows the
 * time the foods were eaten.
 */
@Composable
private fun PickSheet(model: Model, sheet: MealSheet.Pick, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val entries = openFoodDay(model)?.entries.orEmpty()
    val picked = entries.filter { it.id in sheet.picked }
    val others = entries.filter { it.id !in sheet.picked }
    var name by rememberSaveable { mutableStateOf(suggestedMealName(model, picked)) }
    val totals = totalsOf(picked)
    FoodSheet("New meal", close) {
        PictureStack(picked.map { entryIcon(model, it) }, Modifier.align(Alignment.CenterHorizontally))
        NameField(name) { name = it }
        MealTotals(totals, "${counted(picked.size, "food")} · ${kcalText(totals.kcal)} kcal · ${gramsText(totals.protein)} protein")
        if (picked.isEmpty()) {
            Text("Nothing in this meal yet. Add a food of this day below.", color = EisenColors.MutedForeground)
        } else {
            Eyebrow("In this meal")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (entry in picked) {
                    PickRow(entry, entryIcon(model, entry), Icons.Close, "Take ${entry.name} out", EisenColors.MutedForeground) { dispatch(Msg.Food.TogglePick(entry.id)) }
                }
            }
        }
        if (others.isNotEmpty() && picked.size < MAX_MEAL_ITEMS) {
            Eyebrow("More from this day")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (entry in others) {
                    PickRow(entry, entryIcon(model, entry), Icons.Plus, "Add ${entry.name}", EisenColors.Primary, dim = true) { dispatch(Msg.Food.TogglePick(entry.id)) }
                }
            }
        }
        PrimaryButton("Save meal", enabled = name.isNotBlank() && picked.isNotEmpty()) { dispatch(Msg.Food.SaveNewMeal(name)) }
    }
}

/** The pictures of a meal's foods, overlapping like plates on a table: at most [MAX_STACK], then "+2". Decoration. */
@Composable
private fun PictureStack(icons: List<FoodIcon>, modifier: Modifier = Modifier) {
    if (icons.isEmpty()) return
    val shown = icons.take(MAX_STACK)
    val more = icons.size - shown.size
    Row(modifier.clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy((-14).dp), verticalAlignment = Alignment.CenterVertically) {
        shown.forEachIndexed { index, icon ->
            Box(
                Modifier.zIndex((shown.size - index).toFloat()).size(64.dp).clip(CircleShape).background(EisenColors.Muted).border(3.dp, EisenColors.Card, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                FoodIconImage(icon, size = 44.dp)
            }
        }
        if (more > 0) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(EisenColors.Muted).border(3.dp, EisenColors.Card, CircleShape), contentAlignment = Alignment.Center) {
                Text("+$more", fontWeight = FontWeight.Bold, color = EisenColors.MutedForeground)
            }
        }
    }
}

private const val MAX_STACK = 4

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
    val sum = shares.sum()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(EisenColors.Muted)
            .clearAndSetSemantics { contentDescription = "$summary, ${gramsText(totals.carbs)} carbs, ${gramsText(totals.fat)} fat" }.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(kcalText(totals.kcal), fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = EisenColors.Foreground)
            Text("kcal", fontWeight = FontWeight.Bold, color = EisenColors.MutedForeground, modifier = Modifier.padding(bottom = 5.dp))
        }
        Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(EisenColors.Border), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (sum > 0) {
                parts.forEachIndexed { index, (_, _, color) ->
                    val share = (shares[index] / sum).toFloat()
                    if (share > 0f) Box(Modifier.weight(share).fillMaxHeight().background(color))
                }
            }
        }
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
        IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) { Icon(glyph, contentDescription = action, tint = tint) }
    }
}

/** Every meal, each to change or delete. */
@Composable
private fun AllMealsSheet(meals: List<Meal>, dispatch: (Msg) -> Unit, close: () -> Unit) {
    FoodSheet("Meals", close) {
        if (meals.isEmpty()) Text("No meals yet. Log what you eat together, then \"Save as meal\" under it.", color = EisenColors.MutedForeground)
        Column {
            meals.forEachIndexed { index, meal ->
                if (index > 0) HorizontalDivider(color = EisenColors.Border)
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClickLabel = "Change") { dispatch(Msg.Food.EditMeal(meal.id)) }.padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(meal.name, fontWeight = FontWeight.SemiBold)
                    Text("${counted(meal.items.size, "food")} · ${kcalText(mealTotals(meal).kcal)} kcal", color = EisenColors.MutedForeground, fontSize = 13.sp)
                }
            }
        }
    }
}

/** A meal changed: its name, the amount of each food, a food taken out; or the meal deleted. */
@Composable
private fun EditMealSheet(meal: Meal, sheet: MealSheet.Edit, dispatch: (Msg) -> Unit, close: () -> Unit) {
    var name by rememberSaveable(meal.id) { mutableStateOf(meal.name) }
    val items: List<MealItem> = sheet.rows.map { row -> row.amount?.let { itemWithAmount(row.saved, it) } ?: row.saved }
    FoodSheet("Change meal", close) {
        NameField(name) { name = it }
        sheet.rows.forEachIndexed { index, row ->
            val item = items[index]
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.name, fontWeight = FontWeight.SemiBold)
                        Text("${kcalText(item.kcal)} kcal · ${gramsText(item.protein)} protein", color = EisenColors.MutedForeground, fontSize = 13.sp)
                    }
                    IconButton(onClick = { dispatch(Msg.Food.RemoveMealItem(index)) }) {
                        Icon(Icons.Trash, contentDescription = "Remove ${item.name}")
                    }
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
        if (sheet.rows.isEmpty()) Text("No food left. Delete the meal, or close to keep it as it was.", color = EisenColors.MutedForeground)
        val total = mealTotals(Meal(meal.id, name, items))
        Text("${counted(items.size, "food")} · ${kcalText(total.kcal)} kcal · ${gramsText(total.protein)} protein", color = EisenColors.MutedForeground)
        PrimaryButton("Save meal", enabled = name.isNotBlank() && sheet.rows.isNotEmpty()) { dispatch(Msg.Food.SaveMeal(name)) }
        ConfirmButton("Delete meal", "Tap again to delete", onConfirm = { dispatch(Msg.Food.DeleteMeal(meal.id)) }, modifier = Modifier.fillMaxWidth())
        Text("What you logged of it keeps its numbers.", color = EisenColors.MutedForeground, fontSize = 13.sp)
    }
}
