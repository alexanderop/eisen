package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shortDate = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)

@Composable
internal fun Nutrient.tint(): Color = when (this) {
    Nutrient.CALORIES -> Color(0xFF76DCC0)
    Nutrient.PROTEIN -> Color(0xFF84CAFF)
    Nutrient.CARBS -> Color(0xFFFFC171)
    Nutrient.FAT -> Color(0xFFEDA4CA)
}

@Composable
internal fun SourceDetail(model: Model, end: String, nutrient: Nutrient, onSelect: (Nutrient) -> Unit) {
    var days by rememberSaveable(end) { mutableIntStateOf(7) }
    var selected by rememberSaveable(end, nutrient, days) { mutableStateOf<String?>(null) }
    val window = remember(end, days, model.state.foodLog, model.state.foods, model.state.plainIcons, model.plainFoods) {
        SourceWindow(model, LocalDate.parse(end), days)
    }
    val sources = remember(window, nutrient) { window.sources(nutrient) }
    val mix = sources.mix
    val date = mix.daily.last().first
    val first = mix.daily.first().first
    val range = if (days == 1) "" else "${first.format(shortDate)} – "
    val oneDay = if (end == today(model)) stringResource(R.string.shared_today) else "1 day"
    if (largeText() || gridColumnLimit() < 3) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (option in Nutrient.entries) {
                FilterChip(selected = option == nutrient, onClick = { onSelect(option) }, label = { Text(option.label) })
            }
        }
    } else ChoiceGroup(Nutrient.entries, nutrient, { it.label }, onSelect)
    ChoiceGroup(listOf(1, 7, 30), days, { if (it == 1) oneDay else "$it days" }, { days = it })
    val coverage = if (days == 1) "" else " · ${sources.logged} of $days days logged"
    Text("$range${date.format(shortDate)}, ${date.year}$coverage", color = EisenColors.MutedForeground)
    val label = nutrient.label.lowercase()
    if (sources.missing > 0) {
        Text("Partial data · ${counted(sources.missing, "entry", "entries")} without $label. Shares use known amounts only.",
            color = EisenColors.MutedForeground)
    }
    val top = mix.parts.firstOrNull()
    if (top == null) {
        EmptyPanel("No $label logged", "Log a food with $label or choose a different period.")
        return
    }
    val color = nutrient.tint()
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        ProgressRing((top.value / mix.total).toFloat(), color, 88.dp, 8.dp) {
            FoodIconImage(sources.icon(top), size = 56.dp)
        }
        Column(if (largeText()) Modifier.fillMaxWidth() else Modifier.weight(1f)) {
            Text(nutrient.amount(mix.total), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("${top.label} supplied ${sources.share(0)} of your logged $label.")
        }
    }
    Text(stringResource(R.string.ui_share_of_total), style = MaterialTheme.typography.titleMedium)
    mix.parts.forEachIndexed { index, part ->
        val open = selected == part.label
        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClickLabel = if (open) "Hide days" else "Show days") {
                selected = if (open) null else part.label
            }.semantics { stateDescription = if (open) "Expanded" else "Collapsed" }) {
            SourceRow(sources, index, open)
        }
        if (open) {
            Text("${part.label} by day", fontWeight = FontWeight.Bold)
            for ((day, value) in sources.breakdown(part)) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(day.format(shortDate))
                    Text(nutrient.amount(value))
                }
            }
            TextButton(onClick = { selected = null }) { Text(stringResource(R.string.ui_close_breakdown)) }
        }
        HorizontalDivider(color = EisenColors.Border)
    }
}

@Composable
internal fun SourceRow(sources: NutrientSources, index: Int, expanded: Boolean? = null) {
    val part = sources.mix.parts[index]
    val nutrient = sources.nutrient
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        rowIconSize()?.let { FoodIconImage(sources.icon(part), size = minOf(it, 36.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(part.label, fontWeight = FontWeight.SemiBold)
                Text("${nutrient.amount(part.value)} · ${sources.share(index)}", color = EisenColors.MutedForeground)
            }
            ProgressTrack((part.value / sources.mix.total).toFloat(), nutrient.tint(), Modifier.fillMaxWidth())
        }
        if (expanded != null) Icon(if (expanded) Icons.ChevronUp else Icons.ChevronDown, null)
    }
}
