package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.food.ui.FoodIconImage

@Composable
internal fun CardMiniature(card: ProgressCard) {
    val mix = card.mix
    when {
        card.sources != null -> card.sources.mix.parts.firstOrNull()?.let {
            FoodIconImage(card.sources.icon(it), size = 36.dp)
        }
        card.insight is WorkoutDuration || card.insight is MaxHistory -> Sparkline(card, Modifier.width(64.dp).height(28.dp))
        card.insight != null -> InsightMiniature(card.insight)
        mix == null -> Sparkline(card, Modifier.width(64.dp).height(28.dp))
        mix.total > 0 -> MixChart(mix, card.group == CardGroup.FOOD, Modifier.size(36.dp))
    }
}

@Composable
private fun MixChart(mix: CardMix, pie: Boolean, modifier: Modifier) {
    val palette = mixColors(mix)
    Canvas(modifier) {
        val width = size.minDimension * .145f
        var start = -90f
        mix.slices.forEachIndexed { index, part ->
            val sweep = (360 * part.value / mix.total).toFloat()
            val gap = if (mix.slices.size == 1) 0f else minOf(3f, sweep / 5)
            val inset = Offset(width / 2, width / 2)
            if (pie) drawArc(palette[index], start + gap / 2, sweep - gap, true)
            else drawArc(palette[index], start + gap / 2, sweep - gap, false, inset,
                Size(size.width - width, size.height - width), style = Stroke(width))
            start += sweep
        }
    }
}

@Composable
internal fun MixCard(card: ProgressCard, mix: CardMix) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CardTitle(card)
        if (mix.total == 0.0) {
            Text(if (card.group == CardGroup.FOOD) stringResource(R.string.ui_no_protein_logged) else stringResource(R.string.ui_no_training_time_logged))
        } else {
            val stacked = largeText()
            val chart = @Composable {
                Box(contentAlignment = Alignment.Center) {
                    val pie = card.group == CardGroup.FOOD
                    MixChart(mix, pie, Modifier.size(112.dp))
                    if (!pie) Text("${mix.days}d", color = EisenColors.MutedForeground, fontWeight = FontWeight.SemiBold)
                }
            }
            val legend = @Composable {
                val palette = mixColors(mix)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(card.reading(card.latest), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    mix.slices.forEachIndexed { index, part ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Canvas(Modifier.size(8.dp)) { drawCircle(palette[index]) }
                            Text(part.label, Modifier.weight(1f), maxLines = 1,
                                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${mix.percentages[index]}%", style = MaterialTheme.typography.labelLarge)
                                Text(card.reading(part.value), style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
                            }
                        }
                    }
                }
            }
            if (stacked) {
                Box(Modifier.align(Alignment.CenterHorizontally)) { chart() }
                legend()
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    chart()
                    Box(Modifier.weight(1f)) { legend() }
                }
            }
        }
        Text("Last ${mix.days} days", color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
    }
}
