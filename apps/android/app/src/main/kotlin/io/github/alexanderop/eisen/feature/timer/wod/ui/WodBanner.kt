package io.github.alexanderop.eisen.feature.timer.wod.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.core.Exercise
import io.github.alexanderop.eisen.core.MOTION_BACKGROUND
import io.github.alexanderop.eisen.feature.timer.wod.Wod
import io.github.alexanderop.eisen.app.elm.MAX_BANNER_FIGURES
import io.github.alexanderop.eisen.app.elm.bannerMotions
import io.github.alexanderop.eisen.app.elm.bannerSlots
import io.github.alexanderop.eisen.core.motionOf
import io.github.alexanderop.eisen.core.ui.ExerciseFigure
import io.github.alexanderop.eisen.core.ui.ExerciseTile

/**
 * A WOD's picture: a slot for each of its movements ([bannerSlots]), centred and evenly spaced on the
 * figures' dark ground: the figure, square, as high as [height] or narrower when four do not fit, or
 * for a movement without one its still picture as a small tile. Still in the middle of the movement unless
 * [playing], and then with the figure's own rules. Nothing is drawn for a WOD without a single
 * figure: check [bannerMotions] first. Decorative: the movements are named beside it.
 */
@Composable
fun WodBanner(wod: Wod, height: Dp, find: (String) -> Exercise?, modifier: Modifier = Modifier, playing: Boolean = false, fillSlots: Boolean = false) {
    if (bannerMotions(wod).isEmpty()) return
    val slots = bannerSlots(wod).map { id -> id to motionOf(id) }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(Color(MOTION_BACKGROUND))
            .clearAndSetSemantics { },
    ) {
        val side = minOf(maxHeight, maxWidth / (if (fillSlots) slots.size.coerceAtLeast(1) else MAX_BANNER_FIGURES))
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            for ((id, figure) in slots) {
                if (figure != null) ExerciseFigure(figure, playing, Modifier.size(side))
                else Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                    val exercise = find(id)
                    ExerciseTile(exercise?.image, exercise?.name ?: "?", size = minOf(side, 40.dp))
                }
            }
        }
    }
}
