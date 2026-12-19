package io.github.alexanderop.eisen.feature.food.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.CheckIn
import io.github.alexanderop.eisen.app.elm.burnTryStart
import io.github.alexanderop.eisen.app.elm.checkInView
import io.github.alexanderop.eisen.feature.food.Estimate
import io.github.alexanderop.eisen.app.elm.Direction
import io.github.alexanderop.eisen.app.elm.LOGGED_DAY_NOTE
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.WeightCard
import io.github.alexanderop.eisen.app.elm.longDay
import io.github.alexanderop.eisen.app.elm.noteText
import io.github.alexanderop.eisen.app.elm.GoalPlan
import io.github.alexanderop.eisen.app.elm.goalPlan
import io.github.alexanderop.eisen.feature.food.PaceZone
import io.github.alexanderop.eisen.app.elm.targetSheetView
import io.github.alexanderop.eisen.app.elm.weightSheetView
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.ui.DayPickerDialog
import io.github.alexanderop.eisen.core.ui.EisenCard
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.Stepper
import io.github.alexanderop.eisen.core.ui.pathIcon
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.numberText
import io.github.alexanderop.eisen.feature.food.entryNumberText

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
 * The weekly check-in: what the lifter burns now against last week and why it moved (the first time, the sum it is), and
 * the new target for the goal's pace against the goal of now, with Take and Keep. Adherence neutral: it says what the
 * numbers were, never whether a plan was kept, and nothing is red.
 */
@Composable
internal fun CheckInCard(checkIn: CheckIn.Shown, unit: WeightUnit, dispatch: (Msg) -> Unit) {
    val offer = checkIn.offer
    val view = checkInView(offer, unit)
    val start = burnTryStart(offer.burn ?: Estimate.Learning(0), unit)
    EisenCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Eyebrow("Weekly check-in", color = EisenColors.Primary)
            CheckInBody(view, start, unit)
            noteText(offer.note)?.let { Text(it, color = EisenColors.MutedForeground, fontSize = 13.sp) }
            Text(LOGGED_DAY_NOTE, color = EisenColors.MutedForeground, fontSize = 13.sp)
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
            snap = 0.01,
            min = view.min,
            max = view.max,
            label = "weight",
            format = { "${entryNumberText(it)} ${unit.label}" },
            large = true,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        view.logged?.let { Text("Logged $it on this day. Save replaces it.", color = EisenColors.MutedForeground) }
        Text("One weight a day. The same time each morning reads best.", color = EisenColors.MutedForeground, fontSize = 13.sp)
        PrimaryButton("Save ${entryNumberText(sheet.value)} ${unit.label}") { dispatch(Msg.Weight.Save) }
        if (view.logged != null) SecondaryButton("Delete") { dispatch(Msg.Weight.Delete) }
    }
}

/** The quick days of the target sheet: months from today. */
private val TargetMonths = listOf(3L, 6L, 12L)

/**
 * The sheet that sets the weight to reach: the number in the unit of the settings, the day to reach it by (two weeks
 * earlier or later, three, six or twelve months out, or any day from the date picker), and under them the verdict of
 * [goalPlan]: the pace, its zone and the calories a day. A pace too fast offers the first day that is not, in place of
 * Save. "Save goal" sets the target, the pace and the calorie goal together; with a goal set, "Remove weight goal".
 * What is being chosen lives here until Save sends it. Over History › Progress.
 */
@Composable
fun TargetSheet(model: Model, dispatch: (Msg) -> Unit) {
    val view = targetSheetView(model)
    val unit = view.unit
    var value by rememberSaveable { mutableDoubleStateOf(view.value) }
    var day by rememberSaveable { mutableStateOf(view.day) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val today = io.github.alexanderop.eisen.feature.food.plusDays(view.firstDay, -1)
    fun within(next: String): String = if (next < view.firstDay) view.firstDay else if (next > view.lastDay) view.lastDay else next
    val plan = goalPlan(model, value, day)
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DayStep("−", "Two weeks earlier", day > view.firstDay) { day = within(io.github.alexanderop.eisen.feature.food.plusDays(day, -14)) }
                    Box(Modifier.weight(1f)) { SecondaryButton(longDay(day)) { picking = true } }
                    DayStep("+", "Two weeks later", day < view.lastDay) { day = within(io.github.alexanderop.eisen.feature.food.plusDays(day, 14)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (months in TargetMonths) {
                        val at = within(java.time.LocalDate.parse(today).plusMonths(months).toString())
                        val chosen = at == day
                        OutlinedButton(
                            onClick = { day = at },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { selected = chosen },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EisenColors.Border),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (chosen) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                contentColor = if (chosen) MaterialTheme.colorScheme.onPrimaryContainer else EisenColors.Foreground,
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) { Text("$months months", fontSize = 14.sp, maxLines = 1) }
                    }
                }
            }
        }
        val note = plan.note
        if (note != null) {
            EisenCard(Modifier.fillMaxWidth()) { Text(note, Modifier.padding(18.dp), fontSize = 16.sp) }
        } else {
            Verdict(plan)
        }
        val move = plan.move
        val earliest = plan.earliest
        val save = plan.save
        if (save != null) PrimaryButton(save) { dispatch(Msg.Weight.SetTarget(value, day)) }
        else if (move != null && earliest != null) PrimaryButton(move) { day = earliest }
        if (view.hasTarget) SecondaryButton("Remove weight goal") {
            dispatch(Msg.Weight.ClearTarget)
        }
        Text("The Monday check-in keeps the calories right as your burn changes.", Modifier.fillMaxWidth(), color = EisenColors.MutedForeground, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
    if (picking) DayPickerDialog(day, view.firstDay, view.lastDay, onPick = { day = it }, onDismiss = { picking = false })
}

@Composable
private fun DayStep(sign: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(52.dp).semantics { contentDescription = label },
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = EisenColors.Muted, contentColor = EisenColors.Foreground),
    ) { Text(sign, fontSize = 24.sp) }
}

/** The colour of a zone: the accent, amber, red. */
@Composable
private fun zoneColor(zone: PaceZone): Color = when (zone) {
    PaceZone.EASY -> EisenColors.Primary
    PaceZone.FIRM -> EisenColors.Warn
    PaceZone.TOO_FAST -> EisenColors.Destructive
}

/** The verdict card of the target sheet: the pace, the bar of three zones with a marker, the zone and the calories. */
@Composable
private fun Verdict(plan: GoalPlan) {
    val zone = plan.zone ?: return
    EisenCard(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = plan.label; liveRegion = LiveRegionMode.Polite }) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.Bottom) {
                Text(plan.pace.orEmpty(), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(plan.share.orEmpty(), color = EisenColors.MutedForeground, fontSize = 14.sp)
            }
            ZoneBar(plan.marker, plan.zones)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(plan.verdict.orEmpty(), color = zoneColor(zone), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                plan.why?.let { Text(it, color = EisenColors.MutedForeground, fontSize = 14.sp) }
            }
            if (plan.burn != null) {
                HorizontalDivider(color = EisenColors.Border)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(plan.burn, color = EisenColors.MutedForeground, fontSize = 14.sp)
                    plan.eat?.let { Text(it, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                    plan.gap?.let { Text(it, color = EisenColors.MutedForeground, fontSize = 14.sp) }
                }
            }
        }
    }
}

/** Three zones side by side, a triangle over the share of the pace, and the names under them. */
@Composable
private fun ZoneBar(marker: Float, names: List<String>) {
    val colors = listOf(EisenColors.Primary, EisenColors.Warn, EisenColors.Destructive)
    val tip = EisenColors.Foreground
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(24.dp)) {
            val gap = 4.dp.toPx()
            val bar = 10.dp.toPx()
            val width = (size.width - gap * 2) / 3
            for (i in 0..2) {
                drawRoundRect(colors[i], topLeft = Offset(i * (width + gap), size.height - bar), size = Size(width, bar), cornerRadius = CornerRadius(bar / 2))
            }
            val x = (marker * size.width).coerceIn(7.dp.toPx(), size.width - 7.dp.toPx())
            val half = 7.dp.toPx()
            drawPath(Path().apply { moveTo(x - half, 0f); lineTo(x + half, 0f); lineTo(x, 10.dp.toPx()); close() }, tip)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            names.forEachIndexed { i, name ->
                Text(name, Modifier.weight(1f), color = EisenColors.MutedForeground, fontSize = 12.sp, textAlign = when (i) { 0 -> TextAlign.Start; 1 -> TextAlign.Center; else -> TextAlign.End })
            }
        }
    }
}
