package io.github.alexanderop.eisen.feature.food.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.core.counted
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
import io.github.alexanderop.eisen.feature.food.clockText
import io.github.alexanderop.eisen.feature.food.dailyTotals
import io.github.alexanderop.eisen.feature.food.daysText
import io.github.alexanderop.eisen.feature.food.gramsText
import io.github.alexanderop.eisen.feature.food.itemWithAmount
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.minuteOfDay

/** "07:30 · Every day · logs itself". */
internal fun dailyLine(daily: Daily): String = "${clockText(daily.minute)} · ${daysText(daily.days)} · ${if (daily.auto) "logs itself" else "asks first"}"

/** The sheet of the dailies, as the model says. */
@Composable
internal fun DailySheets(model: Model, sheet: DailySheet, dispatch: (Msg) -> Unit, close: () -> Unit) {
    when (sheet) {
        DailySheet.All -> AllDailiesSheet(model.state.dailies, dispatch, close)
        is DailySheet.Edit -> EditDailySheet(model, sheet, dispatch, close)
    }
}

/** Every daily with its switch; a tap on one changes it. */
@Composable
private fun AllDailiesSheet(dailies: List<Daily>, dispatch: (Msg) -> Unit, close: () -> Unit) {
    FoodSheet("Daily foods", close) {
        if (dailies.isEmpty()) Text("No daily foods yet. Open something you eat every day in the log, then \"Log every day\".", color = EisenColors.MutedForeground)
        Column {
            dailies.forEachIndexed { index, daily ->
                if (index > 0) HorizontalDivider(color = EisenColors.Border)
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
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
    FoodSheet(if (sheet.id == null) "Log every day" else "Change daily", close) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(MAX_MEAL_NAME) },
            label = { Text("Name") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        sheet.rows.forEachIndexed { index, row ->
            val item = items[index]
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.name, fontWeight = FontWeight.SemiBold)
                        Text("${kcalText(item.kcal)} kcal · ${gramsText(item.protein)} protein", color = EisenColors.MutedForeground, fontSize = 13.sp)
                    }
                    if (sheet.rows.size > 1) {
                        IconButton(onClick = { dispatch(Msg.Food.RemoveDailyItem(index)) }) { Icon(Icons.Trash, contentDescription = "Remove ${item.name}") }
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
        TimeField(sheet.minute, minuteOfDay(model.now, model.zone)) { dispatch(Msg.Food.SetDailyTime(it)) }
        Field("Days") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DAY_NAMES.forEachIndexed { index, day ->
                    val on = index + 1 in sheet.days
                    FilterChip(
                        selected = on,
                        onClick = { dispatch(Msg.Food.ToggleDailyDay(index + 1)) },
                        label = { Text(day, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = EisenColors.Muted,
                            labelColor = EisenColors.Foreground,
                            selectedContainerColor = EisenColors.Primary,
                            selectedLabelColor = EisenColors.OnPrimary,
                        ),
                        border = null,
                    )
                }
            }
        }
        Field("Logging") {
            ChoiceGroup(listOf(true, false), sheet.auto, label = { if (it) "Automatically" else "Ask me" }, onSelect = { dispatch(Msg.Food.SetDailyAuto(it)) })
        }
        Text(
            if (sheet.auto) "Logs itself at ${clockText(sheet.minute)}. Until then it shows as planned on the day, to log early or skip."
            else "Shows as planned from the morning. It only counts once you tick it.",
            color = EisenColors.MutedForeground,
            fontSize = 13.sp,
        )
        val total = io.github.alexanderop.eisen.feature.food.totalsOf(items.map { io.github.alexanderop.eisen.feature.food.entryOfItem(it, "", 0, "") })
        Text("${counted(items.size, "food")} · ${kcalText(total.kcal)} kcal · ${gramsText(total.protein)} protein each day", color = EisenColors.MutedForeground)
        PrimaryButton("Save daily", enabled = name.isNotBlank() && sheet.rows.isNotEmpty() && sheet.days.isNotEmpty()) { dispatch(Msg.Food.SaveDaily(name)) }
        if (sheet.id != null) {
            ConfirmButton("Delete daily", "Tap again to delete", onConfirm = { dispatch(Msg.Food.DeleteDaily(sheet.id)) }, modifier = Modifier.fillMaxWidth())
            Text("What it logged keeps its numbers.", color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
    }
}
