package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.pinnedToday
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.food.labelNumber
import java.time.LocalDate

internal val gradeColors = listOf(Color(0xFF58DFA1), Color(0xFFB6DD66), Color(0xFFFFCF54),
    Color(0xFFFF9D55), Color(0xFFFF7979), EisenColors.MutedForeground)

@Composable
internal fun GradeSheet(
    model: Model, end: String, dispatch: (Msg) -> Unit, initial: GradeInsight? = null,
    actions: @Composable () -> Unit = {}, updatePin: ((String) -> Unit)? = null, close: () -> Unit,
) {
    var period by rememberSaveable(end) { mutableStateOf(initial?.period ?: GradePeriod.MONTH) }
    var grade by rememberSaveable(end) { mutableStateOf(initial?.grade) }
    var calories by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable(period, grade) { mutableStateOf<String?>(null) }
    val report = remember(end, period, model.state.foodLog, model.state.foods, model.foodLabels, model.plainFoods, model.state.plainIcons) {
        if (initial != null && initial.period == period) initial.report else gradeReport(model, LocalDate.parse(end), period)
    }
    BackHandler(onBack = close)
    val sameCard = initial != null && grade == initial.grade && (grade == null || initial.period == period)
    FoodSheet(if (initial?.grade == null) "Food grades" else "Frequent foods", close, { if (sameCard) actions() }) {
        GradeDetail(model, report, period, grade, calories, sameCard, updatePin, dispatch,
            onPeriod = { period = it }, onGrade = { grade = it }, onSort = { calories = it }, onFood = { selected = it })
    }
    val row = selected?.let { key -> report.foods.firstOrNull { it.key == key } }
    if (row?.food != null) LabelSheet(row.food, row.label, dispatch, comparison = {
        Text("${row.frequency} · ${row.kcal} kcal · ${period.title}")
        if (row.label?.grade != null) CompareLabels(row, report)
    }) { selected = null }
}

@Composable
private fun GradeDetail(
    model: Model, report: GradeReport, period: GradePeriod, grade: String?, calories: Boolean,
    sameCard: Boolean, updatePin: ((String) -> Unit)?, dispatch: (Msg) -> Unit, onPeriod: (GradePeriod) -> Unit,
    onGrade: (String?) -> Unit, onSort: (Boolean) -> Unit, onFood: (String) -> Unit,
) {
    val end = report.end.toString()
    var limit by rememberSaveable(period, grade, calories) { mutableIntStateOf(20) }
    val ranked = remember(report, grade, calories) { report.ranked(grade, calories) }
    ChoiceGroup(GradePeriod.entries, period, { it.title }, onPeriod)
    Text("${report.start} – $end · ${counted(report.days, "day")} logged", color = EisenColors.MutedForeground)
    if (report.days == 0) {
        EmptyPanel(stringResource(R.string.ui_no_foods_logged_in_this_period), stringResource(R.string.ui_log_food_or_choose_another_period_to_see_grades_for_sugars_satura))
        return
    }
    Text(stringResource(R.string.ui_share_of_logged_calories), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.ui_current_labels_applied_to_past_entries_grades_cover_only_total_su),
        color = EisenColors.MutedForeground)
    if (report.total > 0) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp),
            itemVerticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(100.dp)) {
                var angle = -90f
                report.energy.values.forEachIndexed { index, kcal ->
                    val sweep = (360.0 * kcal / report.total).toFloat()
                    if (sweep > 0) drawArc(gradeColors[index], angle, sweep, true)
                    angle += sweep
                }
                drawCircle(EisenColors.Card, radius = size.minDimension * .34f)
            }
            Column(if (largeText()) Modifier.fillMaxWidth() else Modifier.weight(1f)) {
                Text("${report.total} kcal", style = MaterialTheme.typography.titleLarge)
                Text("${report.share(report.total - report.ungraded)} graded")
                if (report.ungraded == report.total) Text(stringResource(R.string.ui_no_graded_calories_missing_or_excluded_labels_stay_ungraded))
            }
        }
    } else Text(stringResource(R.string.ui_no_calories_logged_foods_still_count_towards_days))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        foodGrades.forEachIndexed { index, option ->
            val kcal = report.energy.getValue(option)
            FilterChip(selected = grade == option, onClick = { onGrade(option.takeUnless { grade == it }) },
                leadingIcon = { Canvas(Modifier.size(12.dp)) { drawCircle(gradeColors[index]) } },
                label = { Text(if (report.total > 0) "$option · ${report.share(kcal)}" else option) })
        }
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically) {
        Text(when (grade) {
            null -> "All foods"
            UNGRADED -> "Ungraded foods"
            else -> "Grade $grade foods"
        }, style = MaterialTheme.typography.titleMedium)
        if (grade != null) TextButton(onClick = { onGrade(null) }) { Text(stringResource(R.string.shared_show_all)) }
    }
    if (grade != null) Text("${report.energy.getValue(grade)} kcal · ${counted(ranked.size, "food")}")
    if (grade == UNGRADED) Text(stringResource(R.string.ui_includes_quick_calories_and_entries_without_a_complete_eligible_l))
    if ((grade == null || grade == UNGRADED) && report.missingGrades.isNotEmpty()) {
        var preview by rememberSaveable(end, period, grade) { mutableStateOf(false) }
        SecondaryButton("Request missing grades (${report.missingGrades.size})") { preview = true }
        if (preview) GradeRequestPreview(report.missingGrades, dispatch) { preview = false }
    }
    if (ranked.isEmpty()) {
        Text(stringResource(R.string.ui_no_matching_foods_choose_another_period_or_show_all))
        return
    }
    ChoiceGroup(listOf(false, true), calories, { if (it) "Most calories" else "Most days" }, onSort)
    Text(stringResource(R.string.ui_multiple_portions_on_one_day_count_once_for_frequency_all_portion),
        style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
    if (grade != UNGRADED) {
        val key = if (grade == null) GRADE_OVERVIEW else frequentGradeKey(grade, period)
        val name = if (grade == null) "Food grades · 30 days" else "Frequent $grade foods · ${period.title}"
        when {
            !sameCard && updatePin != null && grade != null ->
                Button(onClick = { updatePin(key) }) { Text(stringResource(R.string.ui_update_card)) }
            key in model.state.pinnedToday -> Text("On Today · $name", color = EisenColors.MutedForeground)
            end == today(model) && !sameCard ->
                OutlinedButton(onClick = { dispatch(progressCards(model).toggle(key)) }) { Text("Pin $name to Today") }
        }
    }
    for (row in ranked.take(limit)) {
        HorizontalDivider(color = EisenColors.Border)
        val open = if (row.food == null) Modifier else Modifier.clickable(role = Role.Button,
            onClickLabel = if (row.label?.grade == null) "Why no grade?" else "How we got this grade") { onFood(row.key) }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).then(open), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FoodIconImage(row.icon, size = 40.dp)
            Column(Modifier.weight(1f)) {
                Text(row.name, fontWeight = FontWeight.Bold)
                Text(if (row.grade == UNGRADED) UNGRADED else "Grade ${row.grade}", color = EisenColors.MutedForeground)
                row.label?.let { label ->
                    val high = label.bands.zip(label.values).filter { (band, value) -> value != null && value > band.high }
                    if (label.grade != null && high.isNotEmpty()) Text(stringResource(R.string.ui_high_in) + high.joinToString { it.first.name.lowercase() },
                        style = MaterialTheme.typography.bodySmall)
                    if (label.grade != null) label.context.filter { it.minimumPoints > 0 }.forEach {
                        Text(contextName(it), style = MaterialTheme.typography.bodySmall)
                    }
                }
                val days = "${row.days} of ${counted(report.days, "day")}"
                Text(if (calories) "${row.kcal} kcal · $days" else "$days · ${row.kcal} kcal")
            }
            if (row.food != null) Icon(Icons.ChevronRight, null)
        }
    }
    if (limit < ranked.size) TextButton(onClick = { limit += 20 }) { Text(stringResource(R.string.shared_show_more_foods)) }

}

@Composable
private fun CompareLabels(row: GradedFood, report: GradeReport) {
    val label = row.label ?: return
    val choices = remember(row, report) {
        report.foods.filter { it.key != row.key && it.label?.grade != null && it.label.unit == label.unit }
    }
    if (choices.isEmpty()) return
    var open by rememberSaveable(row.key) { mutableStateOf(false) }
    var comparison by rememberSaveable(row.key) { mutableStateOf<String?>(null) }
    var limit by rememberSaveable(row.key) { mutableIntStateOf(10) }
    TextButton(onClick = { open = !open }) { Text(if (open) stringResource(R.string.ui_close_comparison) else stringResource(R.string.ui_compare_with_another_logged_food)) }
    if (!open) return
    val other = choices.firstOrNull { it.key == comparison }
    val second = other?.label
    if (second == null) {
        Text(stringResource(R.string.ui_pick_a_similar_food_from_the_same_period))
        for (food in choices.take(limit)) {
            TextButton(onClick = { comparison = food.key }) { Text("${food.name} · ${food.grade}") }
        }
        if (limit < choices.size) TextButton(onClick = { limit += 10 }) { Text(stringResource(R.string.shared_show_more_foods)) }
    } else {
        Text("Per 100 ${label.unit.label} · ${row.name} (${row.grade}) vs ${other.name} (${other.grade})",
            fontWeight = FontWeight.Bold)
        for ((i, band) in label.bands.withIndex()) {
            val left = label.values[i] ?: continue
            val right = second.values[i] ?: continue
            Text("${band.name} · ${labelNumber(left)} g vs ${labelNumber(right)} g")
        }
        Text(stringResource(R.string.shared_eisen_food_polyols, "${label.polyols?.let { labelNumber(it) + " g" } ?: stringResource(R.string.shared_eisen_food_unknown)} vs ${second.polyols?.let { labelNumber(it) + " g" } ?: stringResource(R.string.shared_eisen_food_unknown)}"))
        Text(stringResource(R.string.ui_eisen_food_comparison_context))
        TextButton(onClick = { comparison = null }) { Text(stringResource(R.string.ui_choose_another_food)) }
    }
}
