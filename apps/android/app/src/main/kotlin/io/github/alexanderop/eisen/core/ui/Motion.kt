package io.github.alexanderop.eisen.core.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.view.View
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.github.alexanderop.eisen.core.REST_EXERCISE
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.alexanderop.eisen.core.Exercise
import io.github.alexanderop.eisen.core.MOTION_BACKGROUND
import io.github.alexanderop.eisen.core.MOTION_FRAMES
import io.github.alexanderop.eisen.core.MOTION_FRAME_MS
import io.github.alexanderop.eisen.core.MOTION_STILL_FRAME
import io.github.alexanderop.eisen.core.motionOf
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

private val strips = HashMap<String, ImageBitmap?>()
private val stills = HashMap<String, ImageBitmap?>()

/** From this size an exercise is the modelled [ExerciseFigure]. Below it the flat strip is easier to read. */
private val FigureFrom = 80.dp

private val MotionShape = RoundedCornerShape(10.dp)

/** The strip of an exercise from the shared assets. Null when it has none or its file is not there. */
@Composable
private fun motionStrip(exerciseId: String?): ImageBitmap? = exerciseId?.let(::motionOf)?.let { stripNamed(it) }

/** The strip of this name from the shared assets, null when its file is not there. */
@Composable
private fun stripNamed(name: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(name) {
        strips.getOrPut(name) {
            runCatching { context.assets.open("motions/$name.webp").use { BitmapFactory.decodeStream(it) } }.getOrNull()
                ?.takeIf { it.width == it.height * MOTION_FRAMES }
                // A tile is far smaller than a frame: mipmaps keep the shrunk figure from flickering.
                ?.apply { setHasMipMap(true) }
                ?.asImageBitmap()
        }
    }
}

/**
 * An exercise moving, looping, for the screens of a WOD: the modelled [ExerciseFigure] where there is
 * room for it, else its strip frame after frame. Without either it is the still [ExerciseTile]. It
 * holds the middle of the movement when not [playing] or when the system's animations are off, and does nothing off screen or in the background. Decorative: the name is next to it.
 */
@Composable
fun ExerciseMotion(exercise: Exercise?, size: Dp, modifier: Modifier = Modifier, playing: Boolean = true) {
    if (exercise?.id == REST_EXERCISE) {
        RestTile(size, modifier)
        return
    }
    val figure = exercise?.id?.let(::motionOf)
    if (figure != null && size >= FigureFrom && figureStill(figure) != null) {
        ExerciseFigure(figure, playing, modifier.size(size).clip(MotionShape).border(1.dp, EisenColors.Border, MotionShape))
        return
    }
    val strip = motionStrip(exercise?.id)
    if (strip == null) {
        ExerciseTile(exercise?.image, exercise?.name ?: "?", modifier, size)
        return
    }
    var visible by remember { mutableStateOf(false) }
    val frame by motionFrame(playing && visible)
    Spacer(
        modifier
            .size(size)
            .onVisibilityChanged(minFractionVisible = 0.01f) { visible = it }
            .clip(MotionShape)
            .background(Color(MOTION_BACKGROUND))
            .border(1.dp, EisenColors.Border, MotionShape)
            .drawBehind { drawFrame(strip, frame) },
    )
}

private fun figureSource(context: Context, name: String) = ImageDecoder.createSource(context.assets, "figures/$name.webp")

/** The still picture of a figure, the first frame of its loop. Null when its file is not there. */
@Composable
private fun figureStill(name: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(name) {
        stills.getOrPut(name) {
            runCatching {
                ImageDecoder.decodeBitmap(figureSource(context, name)) { decoder, _, _ -> decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE }
            }.getOrNull()?.apply { setHasMipMap(true) }?.asImageBitmap()
        }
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

/** A rest in a WOD: an hourglass on the strips' dark ground, not a photo. Decorative: the line says "Rest". */
@Composable
fun RestTile(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(MotionShape).background(Color(MOTION_BACKGROUND)).border(1.dp, EisenColors.Border, MotionShape),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Hourglass, contentDescription = null, tint = EisenColors.Rest, modifier = Modifier.size(size * 0.5f)) }
}

/**
 * The frame to show: the middle one while not [moving] or while the system's animations are off,
 * else one after the other, looping. Every figure that moves at the same time is on the same frame.
 */
@Composable
private fun motionFrame(moving: Boolean): State<Int> {
    val frame = remember { mutableIntStateOf(MOTION_STILL_FRAME) }
    LaunchedEffect(moving) {
        if (!moving) {
            frame.intValue = MOTION_STILL_FRAME
            return@LaunchedEffect
        }
        val scale = currentCoroutineContext()[MotionDurationScale]
        val start = withFrameMillis { it }
        while (true) {
            if (scale != null && scale.scaleFactor == 0f) {
                frame.intValue = MOTION_STILL_FRAME
                snapshotFlow { scale.scaleFactor }.first { it != 0f }
            }
            // The frame clock stops while the app is in the background, and this waits for it.
            val elapsed = withFrameMillis { it } - start
            frame.intValue = ((elapsed / MOTION_FRAME_MS) % MOTION_FRAMES).toInt()
            delay(MOTION_FRAME_MS - elapsed % MOTION_FRAME_MS)
        }
    }
    return frame
}

private fun DrawScope.drawFrame(strip: ImageBitmap, frame: Int) {
    val side = strip.height
    drawImage(
        strip,
        srcOffset = IntOffset(frame * side, 0),
        srcSize = IntSize(side, side),
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        filterQuality = FilterQuality.Medium,
    )
}
