package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.app.elm.mealItemIcon
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import io.github.alexanderop.eisen.app.elm.DailySheet
import io.github.alexanderop.eisen.app.elm.knownFoods
import io.github.alexanderop.eisen.app.elm.mealLook
import io.github.alexanderop.eisen.feature.food.MAX_DAILIES
import io.github.alexanderop.eisen.feature.food.iconOf
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.ActionIcon
import io.github.alexanderop.eisen.core.ui.ChoiceGroup
import io.github.alexanderop.eisen.core.ui.ConfirmButton
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.Stepper
import io.github.alexanderop.eisen.feature.food.DAY_NAMES
import io.github.alexanderop.eisen.feature.food.Daily
import io.github.alexanderop.eisen.feature.food.MAX_AMOUNT
import io.github.alexanderop.eisen.feature.food.MAX_MEAL_NAME
import io.github.alexanderop.eisen.feature.food.MIN_AMOUNT
import io.github.alexanderop.eisen.feature.food.amountText
import io.github.alexanderop.eisen.core.ui.TimeButton
import io.github.alexanderop.eisen.core.ui.clockLabel
import io.github.alexanderop.eisen.feature.food.dailyTotals
import io.github.alexanderop.eisen.feature.food.daysText
import io.github.alexanderop.eisen.feature.food.gramsText
import io.github.alexanderop.eisen.feature.food.itemWithAmount
import io.github.alexanderop.eisen.feature.food.kcalText

/** "07:30 · Every day · logs itself". */
@Composable
internal fun dailyLine(daily: Daily): String = "${clockLabel(daily.minute)} · ${daysText(daily.days)} · ${if (daily.auto) "logs itself" else "asks first"}"

/** The sheet of the dailies, as the model says. */
@Composable
internal fun DailySheets(model: Model, sheet: DailySheet, dispatch: (Msg) -> Unit, close: () -> Unit) {
    when (sheet) {
        DailySheet.All -> AllDailiesSheet(model, dispatch, close)
        is DailySheet.Edit -> EditDailySheet(model, sheet, dispatch, close)
    }
}

/** Every daily with its switch; a tap on one changes it. */
@Composable
private fun AllDailiesSheet(model: Model, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val dailies = model.state.dailies
    var choose by rememberSaveable { mutableStateOf(false) }
    if (choose) {
        var query by rememberSaveable { mutableStateOf("") }
        FoodSheet("Choose a food", { choose = false }) {
            OutlinedTextField(value = query, onValueChange = { query = it.take(80) }, singleLine = true,
                label = { Text(stringResource(R.string.shared_search_foods)) }, leadingIcon = { Icon(Icons.Search, null) }, modifier = Modifier.fillMaxWidth())
            val meals = model.state.meals.filter { it.name.contains(query.trim(), ignoreCase = true) }
            val foods = knownFoods(model).filter { it.name.contains(query.trim(), ignoreCase = true) }.take(30)
            if (meals.isEmpty() && foods.isEmpty()) Text(stringResource(R.string.ui_no_matching_foods_on_this_phone))
            for (meal in meals) {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { dispatch(Msg.Food.ScheduleMeal(meal.id)) }
                    .semantics { contentDescription = "Choose meal ${meal.name}" },
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    MealPicture(mealLook(model, meal.items, meal))
                    Text(meal.name)
                }
            }
            for (food in foods) {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { dispatch(Msg.Food.ScheduleFood(food.id)) }
                    .semantics { contentDescription = "Choose ${food.name}" },
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RowIcon(iconOf(food))
                    Text(food.name)
                }
            }
        }
        return
    }
    FoodSheet("Schedules", close) {
        if (dailies.isEmpty()) Text(stringResource(R.string.ui_plan_foods_for_the_days_you_choose_you_decide_when_they_count), color = EisenColors.MutedForeground)
        if (dailies.size < MAX_DAILIES) PrimaryButton(stringResource(R.string.ui_schedule_food)) { choose = true }
        Column {
            dailies.forEachIndexed { index, daily ->
                if (index > 0) HorizontalDivider(color = EisenColors.Border)
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MealPicture(mealLook(model, daily.items))
                    Column(
                        Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Change") { dispatch(Msg.Food.EditDaily(daily.id)) }.padding(vertical = 8.dp),
                    ) {
                        Text(daily.name, fontWeight = FontWeight.SemiBold)
                        Text(dailyLine(daily), color = EisenColors.MutedForeground, fontSize = 13.sp)
                        Text("${kcalText(dailyTotals(daily).kcal)} kcal · ${gramsText(dailyTotals(daily).protein)} protein", color = EisenColors.MutedForeground, fontSize = 13.sp)
                    }
                    Switch(
                        checked = daily.on,
                        onCheckedChange = { dispatch(Msg.Food.SwitchDaily(daily.id, it)) },
                        modifier = Modifier.padding(start = 8.dp).semantics { contentDescription = "${daily.name} on" },
                    )
                }
            }
        }
        val on = dailies.filter { it.on }
        if (on.isNotEmpty()) {
            val kcal = on.sumOf { dailyTotals(it).kcal }
            val protein = on.sumOf { dailyTotals(it).protein }
            Text("Switched on: ${kcalText(kcal)} kcal · ${gramsText(protein)} protein a day at most", color = EisenColors.MutedForeground)
        }
    }
}

/** A daily made or changed: its name, its foods and their amounts, its time, its days, and whether it logs itself. */
@Composable
private fun EditDailySheet(model: Model, sheet: DailySheet.Edit, dispatch: (Msg) -> Unit, close: () -> Unit) {
    var name by rememberSaveable(sheet.id) { mutableStateOf(sheet.name) }
    val items = sheet.rows.map { row -> row.amount?.let { itemWithAmount(row.saved, it) } ?: row.saved }
    var editing by rememberSaveable(sheet.id) { mutableStateOf(false) }
    FoodSheet(if (sheet.id == null) "Schedule food" else "Edit schedule", close) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable { editing = !editing },
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            MealPicture(mealLook(model, items), 60.dp)
            Column(Modifier.weight(1f)) {
                Text(name, fontWeight = FontWeight.Bold)
                Text(items.joinToString(" + ") { item ->
                    item.amount?.let { amountText(it, item.unit) }?.let { "$it ${item.name}" } ?: item.name
                }, color = EisenColors.MutedForeground, fontSize = 13.sp, maxLines = 2)
            }
            Text(stringResource(R.string.shared_edit), color = EisenColors.Primary)
        }
        if (editing) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(MAX_MEAL_NAME) },
                label = { Text(stringResource(R.string.shared_name)) },
                singleLine = true,
                shape = SectionShape,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
            Section(if (sheet.rows.size > 1) "Foods" else "Food") {
                sheet.rows.forEachIndexed { index, row ->
                    val item = items[index]
                    if (index > 0) HorizontalDivider(color = EisenColors.Border)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            RowIcon(mealItemIcon(model, item))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                                Text("${kcalText(item.kcal)} kcal · ${gramsText(item.protein)} protein", color = EisenColors.MutedForeground, fontSize = 13.sp)
                            }
                            if (sheet.rows.size > 1) {
                                ActionIcon(Icons.Trash, "Remove ${item.name}", onClick = { dispatch(Msg.Food.RemoveDailyItem(index)) })
                            }
                        }
                        val amount = row.amount
                        if (amount != null) {
                            Stepper(
                                value = amount,
                                onValueChange = { dispatch(Msg.Food.SetDailyAmount(index, it)) },
                                step = 5.0,
                                snap = 1.0,
                                min = MIN_AMOUNT,
                                max = MAX_AMOUNT,
                                label = "amount of ${item.name}",
                                format = { amountText(it, item.unit) },
                            )
                        }
                    }
                }
            }
        }
        Section(stringResource(R.string.shared_repeat)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (sheet.days.isEmpty()) "Pick a day" else daysText(sheet.days),
                    Modifier.weight(1f),
                    color = if (sheet.days.isEmpty()) EisenColors.Warn else EisenColors.Foreground,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                )
                TimeButton(sheet.minute) { dispatch(Msg.Food.SetDailyTime(it)) }
            }
            DayPicker(sheet.days) { dispatch(Msg.Food.ToggleDailyDay(it)) }
            if (sheet.days != (1..5).toList()) TextButton(onClick = {
                for (day in 1..7) if ((day in sheet.days) != (day <= 5)) dispatch(Msg.Food.ToggleDailyDay(day))
            }) { Text(stringResource(R.string.ui_weekdays)) }
        }
        Section(stringResource(R.string.ui_when_should_it_count)) {
            ChoiceGroup(listOf(false, true), sheet.auto, label = { if (it) "Automatically" else "Ask me" }, onSelect = { dispatch(Msg.Food.SetDailyAuto(it)) })
            Text(
                if (sheet.auto) "Logs itself at ${clockLabel(sheet.minute)}. Until then it shows as planned on the day, to log early or skip."
                else "Appears as planned. Only counts when you tap Log.",
                color = EisenColors.MutedForeground,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
        Column(Modifier.fillMaxWidth().clip(SectionShape).background(EisenColors.Muted).padding(14.dp)) {
            Text("${daysText(sheet.days)} · ${clockLabel(sheet.minute)}", fontWeight = FontWeight.Bold)
            val starts = if (sheet.id == null) "From tomorrow · " else ""
            Text(starts + if (sheet.auto) "Logs automatically" else "Confirmation required", color = EisenColors.MutedForeground, fontSize = 14.sp)
        }
        PrimaryButton(stringResource(R.string.ui_save_schedule), enabled = name.isNotBlank() && sheet.rows.isNotEmpty() && sheet.days.isNotEmpty()) { dispatch(Msg.Food.SaveDaily(name)) }
        if (sheet.id != null) {
            ConfirmButton("Remove schedule", "Tap again to delete", onConfirm = { dispatch(Msg.Food.DeleteDaily(sheet.id)) }, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.ui_what_it_logged_keeps_its_numbers), color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
    }
}

private val SectionShape = RoundedCornerShape(20.dp)

/** A group of the sheet: a small heading, and its controls on a raised card. */
@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.padding(start = 4.dp).semantics { heading() }, color = EisenColors.MutedForeground, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Surface(shape = SectionShape, color = EisenColors.Background, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
        }
    }
}

/** The seven days as toggles in one row, Monday first, like an alarm's. */
@Composable
private fun DayPicker(days: List<Int>, onToggle: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DAY_NAMES.forEachIndexed { index, day ->
            val on = index + 1 in days
            val container by animateColorAsState(if (on) EisenColors.Primary.copy(alpha = 0.1f) else EisenColors.Muted, label = "day")
            val content by animateColorAsState(if (on) EisenColors.Primary else EisenColors.MutedForeground, label = "day text")
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .border(1.dp, if (on) EisenColors.Primary.copy(alpha = 0.45f) else EisenColors.Border, RoundedCornerShape(13.dp))
                    .background(container)
                    .toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle(index + 1) })
                    .semantics { contentDescription = day },
                contentAlignment = Alignment.Center,
            ) {
                Text(day.take(1), color = content, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
            }
        }
    }
}
