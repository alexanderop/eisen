package io.github.alexanderop.eisen.feature.food.ui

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
        EmptyPanel("No foods logged in this period", "Log food or choose another period to see grades for sugars, saturated fat and salt.")
        return
    }
    Text("Share of logged calories", style = MaterialTheme.typography.titleMedium)
    Text("Current labels applied to past entries. Grades cover only total sugars, saturated fat and salt per 100 g or 100 ml.",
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
                if (report.ungraded == report.total) Text("No graded calories. Missing or excluded labels stay ungraded.")
            }
        }
    } else Text("No calories logged. Foods still count towards days.")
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
        if (grade != null) TextButton(onClick = { onGrade(null) }) { Text("Show all") }
    }
    if (grade != null) Text("${report.energy.getValue(grade)} kcal · ${counted(ranked.size, "food")}")
    if (grade == UNGRADED) Text("Includes quick calories and entries without a complete, eligible label.")
    if ((grade == null || grade == UNGRADED) && report.missingGrades.isNotEmpty()) {
        var preview by rememberSaveable(end, period, grade) { mutableStateOf(false) }
        SecondaryButton("Request missing grades (${report.missingGrades.size})") { preview = true }
        if (preview) GradeRequestPreview(report.missingGrades, dispatch) { preview = false }
    }
    if (ranked.isEmpty()) {
        Text("No matching foods. Choose another period or show all.")
        return
    }
    ChoiceGroup(listOf(false, true), calories, { if (it) "Most calories" else "Most days" }, onSort)
    Text("Multiple portions on one day count once for frequency. All portions count towards calories.",
        style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
    if (grade != UNGRADED) {
        val key = if (grade == null) GRADE_OVERVIEW else frequentGradeKey(grade, period)
        val name = if (grade == null) "Food grades · 30 days" else "Frequent $grade foods · ${period.title}"
        when {
            !sameCard && updatePin != null && grade != null ->
                Button(onClick = { updatePin(key) }) { Text("Update card") }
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
                    if (label.grade != null && high.isNotEmpty()) Text("High in " + high.joinToString { it.first.name.lowercase() },
                        style = MaterialTheme.typography.bodySmall)
                }
                val days = "${row.days} of ${counted(report.days, "day")}"
                Text(if (calories) "${row.kcal} kcal · $days" else "$days · ${row.kcal} kcal")
            }
            if (row.food != null) Icon(Icons.ChevronRight, null)
        }
    }
    if (limit < ranked.size) TextButton(onClick = { limit += 20 }) { Text("Show more foods") }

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
    TextButton(onClick = { open = !open }) { Text(if (open) "Close comparison" else "Compare with another logged food") }
    if (!open) return
    val other = choices.firstOrNull { it.key == comparison }
    val second = other?.label
    if (second == null) {
        Text("Pick a similar food from the same period.")
        for (food in choices.take(limit)) {
            TextButton(onClick = { comparison = food.key }) { Text("${food.name} · ${food.grade}") }
        }
        if (limit < choices.size) TextButton(onClick = { limit += 10 }) { Text("Show more foods") }
    } else {
        Text("Per 100 ${label.unit.label} · ${row.name} (${row.grade}) vs ${other.name} (${other.grade})",
            fontWeight = FontWeight.Bold)
        for ((i, band) in label.bands.withIndex()) {
            val left = label.values[i] ?: continue
            val right = second.values[i] ?: continue
            Text("${band.name} · ${labelNumber(left)} g vs ${labelNumber(right)} g")
        }
        TextButton(onClick = { comparison = null }) { Text("Choose another food") }
    }
}
