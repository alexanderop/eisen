package io.github.alexanderop.eisen.feature.food.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.CheckIn
import io.github.alexanderop.eisen.app.elm.Direction
import io.github.alexanderop.eisen.app.elm.LOGGED_DAY_NOTE
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.WeightCard
import io.github.alexanderop.eisen.app.elm.longDay
import io.github.alexanderop.eisen.app.elm.noteText
import io.github.alexanderop.eisen.app.elm.targetNote
import io.github.alexanderop.eisen.app.elm.targetSheetView
import io.github.alexanderop.eisen.app.elm.weightSheetView
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.EisenCard
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.Stepper
import io.github.alexanderop.eisen.core.ui.pathIcon
import io.github.alexanderop.eisen.feature.food.bodyText
import io.github.alexanderop.eisen.feature.food.changeText
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.numberText

private val ChevronLeft = pathIcon("ChevronLeft", "m15 18-6-6 6-6")

private fun arrow(direction: Direction?): String = when (direction) {
    Direction.DOWN -> "↓"
    Direction.UP -> "↑"
    Direction.STEADY -> "→"
    null -> ""
}

/**
 * The weight of the Food tab, in a line: the trend, its arrow and its change a week, the change since the first weight,
 * and "Log" at its end. Before the first weight it says what to do.
 */
@Composable
internal fun WeightCardRow(card: WeightCard?, onLog: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(EisenColors.Card).padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Weight", fontWeight = FontWeight.SemiBold, color = EisenColors.Foreground)
            if (card == null) {
                Text("Log your weight on a few mornings to see your trend.", color = EisenColors.MutedForeground, fontSize = 14.sp)
            } else {
                Column(Modifier.clearAndSetSemantics { contentDescription = card.label }) {
                    val change = card.change
                    Text(
                        "Trend ${card.trend} · " + if (change == null) "a week of weights shows the change" else "${arrow(card.direction)} $change / week",
                        color = EisenColors.MutedForeground,
                        fontSize = 14.sp,
                    )
                    card.total?.let { Text(it, color = EisenColors.MutedForeground, fontSize = 14.sp) }
                    card.goal?.let { Text(it, color = EisenColors.MutedForeground, fontSize = 14.sp) }
                }
            }
        }
        val today = card?.loggedToday == true
        TextButton(onClick = onLog, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = if (today) "Change today's weight" else "Log weight" }) {
            Text(if (today) "Change" else "Log", fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * The weekly check-in: last week's numbers, what the lifter burns and the new target against the goal of now, with Take
 * and Keep. Adherence neutral: it says what the numbers were, never whether a plan was kept, and nothing is red.
 */
@Composable
internal fun CheckInCard(checkIn: CheckIn.Shown, unit: WeightUnit, dispatch: (Msg) -> Unit) {
    val offer = checkIn.offer
    EisenCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Eyebrow("Weekly check-in")
            Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val intake = offer.intake
                Text(
                    if (intake == null) "No food logged last week." else "Last week: ${kcalText(intake)} kcal a day, ${counted(offer.loggedDays, "day")} logged.",
                    color = EisenColors.Foreground,
                )
                val from = offer.trendFrom
                val to = offer.trendTo
                if (from != null && to != null) Text("Trend ${changeText(to - from, unit)}: ${bodyText(from, unit)} to ${bodyText(to, unit)}.", color = EisenColors.Foreground)
                Text("You burn about ${kcalText(offer.expenditure)} kcal.", color = EisenColors.Foreground)
                noteText(offer.note)?.let { Text(it, color = EisenColors.MutedForeground, fontSize = 13.sp) }
                Text(
                    "New target: ${kcalText(offer.target)} kcal (${offer.was?.let { "was ${kcalText(it)}" } ?: "no goal yet"})",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = EisenColors.Foreground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(LOGGED_DAY_NOTE, color = EisenColors.MutedForeground, fontSize = 13.sp)
            }
            PrimaryButton("Take ${kcalText(offer.target)} kcal") { dispatch(Msg.Weight.TakeCheckIn) }
            SecondaryButton(offer.was?.let { "Keep ${kcalText(it)} kcal" } ?: "Keep no goal") { dispatch(Msg.Weight.KeepCheckIn) }
        }
    }
}

/**
 * The sheet that logs a weight: the day (an earlier one by the arrow, never one to come), the number in the unit of the
 * settings, Save, and Delete for a day that has a weight. Over the Food tab or History › Progress.
 */
@Composable
fun WeightSheet(model: Model, dispatch: (Msg) -> Unit) {
    val sheet = model.weight.sheet ?: return
    val view = weightSheetView(model) ?: return
    val unit = view.unit
    FoodSheet("Weight", { dispatch(Msg.Weight.Close) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { dispatch(Msg.Weight.PreviousDay) }) { Icon(ChevronLeft, contentDescription = "Previous day") }
            Text(view.title, Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            IconButton(onClick = { dispatch(Msg.Weight.NextDay) }, enabled = view.canGoForward) { Icon(Icons.ChevronRight, contentDescription = "Next day") }
        }
        Stepper(
            value = sheet.value,
            onValueChange = { dispatch(Msg.Weight.SetValue(it)) },
            step = 0.1,
            snap = 0.1,
            min = view.min,
            max = view.max,
            label = "weight",
            format = { "${numberText(it)} ${unit.label}" },
            large = true,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        view.logged?.let { Text("Logged $it on this day. Save replaces it.", color = EisenColors.MutedForeground) }
        Text("One weight a day. The same time each morning reads best.", color = EisenColors.MutedForeground, fontSize = 13.sp)
        PrimaryButton("Save ${numberText(sheet.value)} ${unit.label}") { dispatch(Msg.Weight.Save) }
        if (view.logged != null) SecondaryButton("Delete") { dispatch(Msg.Weight.Delete) }
    }
}

/** A day (`2027-03-16`) as the date picker counts it: midnight UTC, in milliseconds. */
private fun pickerMillis(day: String): Long? = runCatching { java.time.LocalDate.parse(day).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()

private fun pickerDay(millis: Long): String = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()

/**
 * The sheet that sets the weight to reach: the number in the unit of the settings, the day to reach it by (a day to
 * come, from the date picker), the pace that takes, "Save weight goal" and, with a goal set, "Remove weight goal". What is being
 * chosen lives here until Save sends it. Over History › Progress.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TargetSheet(model: Model, dispatch: (Msg) -> Unit) {
    val view = targetSheetView(model)
    val unit = view.unit
    var value by rememberSaveable { mutableDoubleStateOf(view.value) }
    var day by rememberSaveable { mutableStateOf(view.day) }
    var picking by rememberSaveable { mutableStateOf(false) }
    FoodSheet("Weight goal", { dispatch(Msg.Weight.CloseTarget) }) {
        Field("Weight to reach") {
            Stepper(
                value = value,
                onValueChange = { value = it },
                step = 0.5,
                snap = 0.1,
                min = view.min,
                max = view.max,
                label = "goal weight",
                format = { "${numberText(it)} ${unit.label}" },
                large = true,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        Field("Reach it by") {
            SecondaryButton(longDay(day)) { picking = true }
        }
        Text(targetNote(model, value, day), color = EisenColors.MutedForeground, fontSize = 13.sp)
        PrimaryButton("Save weight goal") {
            dispatch(Msg.Weight.SetTarget(value, day))
        }
        if (view.hasTarget) SecondaryButton("Remove weight goal") {
            dispatch(Msg.Weight.ClearTarget)
        }
    }
    if (picking) {
        val first = pickerMillis(view.firstDay) ?: 0L
        val last = pickerMillis(view.lastDay) ?: Long.MAX_VALUE
        val state = rememberDatePickerState(
            initialSelectedDateMillis = pickerMillis(day),
            yearRange = view.firstDay.take(4).toInt()..view.lastDay.take(4).toInt(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis in first..last
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { day = pickerDay(it) }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) {
            DatePicker(state)
        }
    }
}
