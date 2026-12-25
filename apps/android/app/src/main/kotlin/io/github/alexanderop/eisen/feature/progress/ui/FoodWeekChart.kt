package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.FoodWeek
import io.github.alexanderop.eisen.app.elm.Recap
import io.github.alexanderop.eisen.app.elm.RecapPeriod
import io.github.alexanderop.eisen.app.elm.WeekDay
import io.github.alexanderop.eisen.app.elm.foodGroups
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.scrollFade
import io.github.alexanderop.eisen.feature.progress.niceTicks
import java.util.Locale

private val BAR_AREA = 132.dp
private val BarShape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)

private fun kcal(value: Int): String = "%,d".format(Locale.US, value)

/** Use the same weeks and months as the training chart. Open a group to inspect its diary days. */
@Composable
internal fun FoodWeekBars(week: FoodWeek, report: Recap, onOpen: (String) -> Unit) {
    if (report.range.period == RecapPeriod.WEEK) {
        DailyBars(week.days, onOpen)
        return
    }
    var selected by rememberSaveable(report.range.fileStem) { mutableStateOf<Int?>(null) }
    val groups = remember(week, report) { foodGroups(week, report) }
    Text(if (report.range.period == RecapPeriod.YEAR) stringResource(R.string.ui_monthly_averages_per_logged_day) else stringResource(R.string.ui_weekly_averages_per_logged_day),
        color = EisenColors.MutedForeground, fontSize = 12.sp)
    Bars(groups.map { it.average }, "Show days") { i -> selected = if (selected == i) null else i }
    selected?.takeIf { it in groups.indices }?.let { i ->
        Text(report.rows[i].label, fontWeight = FontWeight.Bold)
        DailyBars(groups[i].days.map { it.copy(name = it.day.takeLast(2)) }, onOpen)
    }
}

@Composable
private fun DailyBars(days: List<WeekDay>, onOpen: (String) -> Unit) {
    val goal = days.first().goal
    if (days.any { it.goal != goal }) Text(stringResource(R.string.ui_daily_calorie_goals), color = EisenColors.MutedForeground, fontSize = 12.sp)
    else goal?.let { Text("Goal ${kcal(it)} kcal", color = EisenColors.MutedForeground, fontSize = 12.sp) }
    Bars(days, "Open the day") { onOpen(days[it].day) }
}

@Composable
private fun Bars(days: List<WeekDay>, action: String, onPick: (Int) -> Unit) {
    val most = days.maxOf { maxOf(it.kcal, it.goal ?: 0) }.coerceAtLeast(1)
    // The top of the scale is a round number above the highest bar and the goal, as the other charts do it.
    val top = niceTicks(0.0, most * 1.05, target = 3).last().coerceAtLeast(1.0)
    val scroll = rememberScrollState()
    val width = if (days.size > 7) Modifier.scrollFade(scroll).horizontalScroll(scroll).width(48.dp * days.size) else Modifier.fillMaxWidth()
    Row(width) {
        days.forEachIndexed { index, day -> Bar(day, top, Modifier.weight(1f), action) { onPick(index) } }
    }
}

@Composable
private fun Bar(day: WeekDay, top: Double, modifier: Modifier, action: String, onOpen: () -> Unit) {
    val goal = day.goal
    val primary = EisenColors.Primary
    val over = goal != null && day.kcal > goal
    val said = if (day.logged) "${kcal(day.kcal)} kcal, ${Math.round(day.protein)} g protein" else "nothing logged"
    Column(
        modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClickLabel = action) { onOpen() }
            .semantics(mergeDescendants = true) { contentDescription = "${day.name}, $said" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(BAR_AREA).drawWithContent {
            drawContent()
            if (goal != null) {
                val y = size.height * (1f - (goal / top).toFloat())
                drawLine(primary, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())))
            }
        }.padding(horizontal = 5.dp), contentAlignment = Alignment.BottomCenter) {
            val fraction = (day.kcal / top).toFloat().coerceIn(0f, 1f)
            if (fraction > 0f) {
                Box(
                    Modifier.fillMaxWidth().fillMaxHeight(fraction).clip(BarShape)
                        .background(if (over) EisenColors.Warn else EisenColors.Primary),
                )
            } else {
                // An empty day still shows where its bar would stand.
                Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(EisenColors.Muted))
            }
        }
        Text(
            day.name,
            // A little room on each side, so a large font makes the names smaller instead of running them together.
            Modifier.padding(start = 3.dp, end = 3.dp, top = 6.dp, bottom = 4.dp),
            color = EisenColors.MutedForeground,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp),
        )
    }
}
