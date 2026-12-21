package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.NutrientSources
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.food.ui.FoodIconImage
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
