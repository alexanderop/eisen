package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.feature.food.ui.MacroBar
import io.github.alexanderop.eisen.feature.food.ui.gradeColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.GradedFood
import io.github.alexanderop.eisen.app.elm.GradeInsight
import io.github.alexanderop.eisen.app.elm.NutrientSources
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.food.ui.FoodIconImage
import io.github.alexanderop.eisen.feature.food.ui.RowIcon
import io.github.alexanderop.eisen.feature.food.ui.SourceRow
import io.github.alexanderop.eisen.feature.food.ui.tint

@Composable
internal fun SourceCard(sources: NutrientSources, columns: Int) {
    val nutrient = sources.nutrient
    val parts = sources.mix.parts
    val third = columns == 3
    val caption = if (sources.missing > 0) "7 days · Partial data" else "Last 7 days"
    CompactTile(nutrient.title, third, nutrient.tint()) {
        val top = parts.firstOrNull()
        if (top == null) {
            TileNote("No ${nutrient.label.lowercase()} logged")
            TileNote(caption)
        } else if (third) {
            FoodIconImage(sources.icon(top), size = 36.dp)
            TileValue(sources.share(0), true)
            TileNote(top.label)
            TileNote(caption)
        } else {
            TileValue(nutrient.amount(sources.mix.total), false)
            TileNote(caption)
            if (columns == 1) {
                for (i in 0 until minOf(3, parts.size)) SourceRow(sources, i)
            } else {
                parts.take(2).forEachIndexed { index, part ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FoodIconImage(sources.icon(part), size = 28.dp)
                        Column(Modifier.weight(1f)) {
                            TileNote(part.label)
                            Text(sources.share(index), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun GradeReading(insight: GradeInsight, columns: Int) {
    val report = insight.report
    val third = columns == 3
    if (insight.grade == null) {
        TileValue(insight.headline, third)
        TileNote(stringResource(R.string.ui_last_30_days))
        if (!third && report.total > 0) {
            TileNote("${report.share(report.ungraded)} ungraded")
            if (columns == 1) {
                MacroBar(report.energy.values.map { it.toDouble() }, gradeColors)
                Text(report.energy.entries.joinToString(" · ") { "${it.key} ${report.share(it.value)}" })
                report.foods.firstOrNull { it.grade == "A" }?.let { GradeFoodNote(it, "Most frequent A · ${it.frequency}") }
            }
        }
    } else {
        val first = insight.matches.firstOrNull()
        if (first == null) TileNote(insight.headline) else {
            FoodIconImage(first.icon, size = 36.dp)
            TileValue(first.name, third)
            TileNote(if (third) counted(first.days, "day") else "${first.days} of ${counted(report.days, "day")} logged")
            if (columns == 1) for (other in insight.matches.drop(1).take(2)) GradeFoodNote(other)
        }
    }
}

@Composable
private fun GradeFoodNote(food: GradedFood, text: String = food.frequency) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        RowIcon(food.icon)
        TileNote(text)
    }
}
