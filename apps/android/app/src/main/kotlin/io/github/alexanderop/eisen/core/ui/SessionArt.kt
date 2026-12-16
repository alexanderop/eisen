package io.github.alexanderop.eisen.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*

internal fun sessionPicture(sport: String) = when (sport.lowercase()) {
    "boxing" -> "boxing"
    "cross trainer" -> "cross-trainer"
    "jump rope" -> "double-under"
    "rowing" -> "rower"
    "strength" -> "bench-press"
    "running", "walking" -> "run"
    else -> null
}

@Composable
internal fun SessionArt(sports: List<String>, modifier: Modifier) {
    val items = sports.distinct().filter { sessionPicture(it) != null }.take(3)
    if (items.isEmpty()) return
    val filter = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(1.3f, 1.3f, 1.3f, 1f) }) }
    Box(modifier.background(Brush.radialGradient(listOf(Color(0xff343f27), Color.Transparent)))) {
        items.forEachIndexed { index, sport ->
            val image = exerciseBitmap(sessionPicture(sport)) ?: return@forEachIndexed
            val alignment = when {
                items.size == 1 -> Alignment.Center
                index == 0 -> Alignment.CenterStart
                index == 1 -> Alignment.CenterEnd
                else -> Alignment.BottomCenter
            }
            val width = if (items.size == 1) 1f else if (index == 2) .34f else .54f
            Image(image, null, Modifier.align(alignment).fillMaxWidth(width).fillMaxHeight(if (index == 2) .5f else 1f), colorFilter = filter)
        }
    }
}
