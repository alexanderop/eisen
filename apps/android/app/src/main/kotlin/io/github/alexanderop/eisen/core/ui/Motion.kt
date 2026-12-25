package io.github.alexanderop.eisen.core.ui

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.view.View
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import io.github.alexanderop.eisen.core.REST_EXERCISE
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.alexanderop.eisen.core.Exercise
import io.github.alexanderop.eisen.core.MOTION_BACKGROUND
import io.github.alexanderop.eisen.core.motionOf
import kotlinx.coroutines.currentCoroutineContext

private val stills = android.util.LruCache<String, ImageBitmap>(24)

private val MotionShape = RoundedCornerShape(10.dp)

/** Use the same figure in lists and during training. Missing figures fall back to a still tile. */
@Composable
fun ExerciseMotion(exercise: Exercise?, size: Dp, modifier: Modifier = Modifier, playing: Boolean = true) {
    if (exercise?.id == REST_EXERCISE) {
        RestTile(size, modifier)
        return
    }
    val figure = exercise?.id?.let(::motionOf)
    if (figure != null && figureStill(figure) != null) {
        ExerciseFigure(figure, playing, modifier.size(size))
    } else {
        ExerciseTile(exercise?.image, exercise?.name ?: "?", modifier, size)
    }
}

private fun figureSource(context: Context, name: String) = ImageDecoder.createSource(context.assets, "figures/$name.webp")

/** The still picture of a figure, the first frame of its loop. Null when its file is not there. */
@Composable
internal fun figureStill(name: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(name) {
        stills.get(name) ?: runCatching {
            ImageDecoder.decodeBitmap(figureSource(context, name)) { decoder, _, _ -> decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE }
        }.getOrNull()?.apply { setHasMipMap(true) }?.asImageBitmap()?.also { stills.put(name, it) }
    }
}

/**
 * The modelled figure of this name doing its exercise, with the working muscles lit: a looping picture
 * from the shared `figures` assets (made by the exercise-figures skill). The platform decodes it frame
 * by frame, so a long loop costs no more memory than a still. Its first frame is the still one, shown
 * when not [playing], off screen and while the system's animations are off. Decorative.
 */
@Composable
internal fun ExerciseFigure(name: String, playing: Boolean, modifier: Modifier = Modifier) {
    val still = figureStill(name)
    var visible by remember { mutableStateOf(false) }
    val moving by animationsOn(playing && visible)
    Box(modifier.onVisibilityChanged(minFractionVisible = 0.01f) { visible = it }.background(Color(MOTION_BACKGROUND))) {
        if (still != null) Image(still, contentDescription = null, modifier = Modifier.fillMaxSize(), filterQuality = FilterQuality.Medium)
        if (moving) {
            val context = LocalContext.current
            val loop = remember(name) { runCatching { ImageDecoder.decodeDrawable(figureSource(context, name)) }.getOrNull() as? AnimatedImageDrawable }
            if (loop != null) {
                AndroidView(
                    factory = { ImageView(it).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO } },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = { (it.drawable as? AnimatedImageDrawable)?.stop() },
                    update = {
                        if (it.drawable !== loop) {
                            (it.drawable as? AnimatedImageDrawable)?.stop()
                            it.setImageDrawable(loop)
                            loop.start()
                        }
                    },
                )
            }
        }
    }
}

/** Whether to move: [wanted], and the system's animations are not off. */
@Composable
private fun animationsOn(wanted: Boolean): State<Boolean> = produceState(false, wanted) {
    if (!wanted) {
        value = false
        return@produceState
    }
    val scale = currentCoroutineContext()[MotionDurationScale]
    snapshotFlow { scale?.scaleFactor != 0f }.collect { value = it }
}

/** A rest in a WOD: an hourglass on the figures' dark ground, not a photo. Decorative: the line says "Rest". */
@Composable
fun RestTile(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(MotionShape).background(Color(MOTION_BACKGROUND)).border(1.dp, EisenColors.Border, MotionShape),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Hourglass, contentDescription = null, tint = EisenColors.Rest, modifier = Modifier.size(size * 0.5f)) }
}
