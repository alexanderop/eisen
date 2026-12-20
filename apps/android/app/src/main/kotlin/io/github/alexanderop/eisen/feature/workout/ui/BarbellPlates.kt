package io.github.alexanderop.eisen.feature.workout.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import io.github.alexanderop.eisen.core.ui.rememberReducedMotion
import io.github.alexanderop.eisen.feature.workout.sharedPlates
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.TextStyle
import io.github.alexanderop.eisen.core.Accent
import io.github.alexanderop.eisen.core.WeightUnit
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.isPlateLoaded
import io.github.alexanderop.eisen.feature.workout.PlateLoad
import io.github.alexanderop.eisen.app.state.Settings
import io.github.alexanderop.eisen.feature.workout.emptyWeight
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.feature.workout.platesPerSide
import io.github.alexanderop.eisen.core.unitDefaults
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.fmt
import kotlin.math.max
import kotlin.math.sqrt

// Keep each denomination recognizable across themes, including the text-only layout.
internal fun plateColor(plate: Double, unit: WeightUnit): Color =
    when (unitDefaults(unit).plates.indexOf(plate)) {
        0 -> EisenColors.Rest          // 20 kg / 45 lb
        1 -> Color(Accent.LIME.color)  // 15 kg / 35 lb
        2 -> Color(Accent.MINT.color)  // 10 kg / 25 lb
        3 -> Color(Accent.CHALK.color) // 5 kg / 10 lb
        4 -> Color(Accent.VIOLET.color)
        5 -> Color(Accent.PINK.color)
        else -> EisenColors.Foreground
    }

/**
 * One side of the bar with its plates, so the lifter sees what to load at a glance.
 * Bigger plates are taller and thicker; heights grow with the square root so small plates stay visible.
 * Each plate carries its weight, like the print on a real plate.
 */
@Composable
fun BarbellPlates(plates: List<Double>, weightUnit: WeightUnit, modifier: Modifier = Modifier) {
    val still = rememberReducedMotion()
    var last by remember { mutableStateOf(plates) }
    val from = remember(plates) { last }
    val slide = remember(plates) { Animatable(if (still || from == plates) 1f else 0f) }
    LaunchedEffect(plates) {
        last = plates
        if (slide.value < 1f) slide.animateTo(1f, tween(280))
    }
    val measurer = rememberTextMeasurer()
    val largest = unitDefaults(weightUnit).plates.first()
    // In dp, not sp: the label has to fit the plate, which does not grow with the font size setting.
    val labelStyle = TextStyle(
        color = EisenColors.Background,
        fontSize = with(LocalDensity.current) { 12.dp.toSp() },
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
    )
    Canvas(modifier.fillMaxWidth().height(88.dp)) {
        val unit = 1.dp.toPx()
        val kept = sharedPlates(from, plates)
        val removing = kept < from.size
        val adding = kept < plates.size
        val split = if (removing && adding) .5f else if (removing) 1f else 0f
        val leaving = slide.value < split
        val stack = if (leaving) from else plates
        val offset = when {
            leaving -> slide.value / split
            slide.value == 1f -> 0f
            else -> (1f - slide.value) / (1f - split)
        }
        val sized = stack.map { plate ->
            val ratio = plate / largest
            Size((if (ratio > 0.3) 22 else 18) * unit, (24 + sqrt(ratio) * (size.height / unit - 32)).toFloat() * unit)
        }
        val gap = 2 * unit
        val shaftWidth = 96 * unit
        val collarWidth = 8 * unit
        val platesWidth = sized.sumOf { it.width.toDouble() }.toFloat() + gap * sized.size
        val sleeveWidth = max(96 * unit, platesWidth + gap)
        val left = (size.width - shaftWidth - collarWidth - sleeveWidth) / 2
        val middle = size.height / 2

        roundRect(EisenColors.MutedForeground, left, middle, shaftWidth, 8 * unit, leftRadius = 4 * unit, rightRadius = 0f)
        roundRect(EisenColors.MutedForeground, left + shaftWidth, middle, collarWidth, 22 * unit, leftRadius = 2 * unit, rightRadius = 2 * unit)
        val sleeveLeft = left + shaftWidth + collarWidth
        roundRect(EisenColors.Border, sleeveLeft, middle, sleeveWidth, 12 * unit, leftRadius = 0f, rightRadius = 4 * unit)

        var x = sleeveLeft + gap
        sized.forEachIndexed { index, plate ->
            val moving = index >= kept && offset > 0f
            val tint = when {
                !moving -> plateColor(stack[index], weightUnit)
                leaving -> EisenColors.Destructive
                else -> Color(0xFF68E09B)
            }
            val leftEdge = x + if (moving) offset * size.width else 0f
            val outline = roundRect(tint, leftEdge, middle, plate.width, plate.height, leftRadius = 4 * unit, rightRadius = 4 * unit)
            val label = measurer.measure(formatNumber(stack[index]), labelStyle)
            val centre = Offset(leftEdge + plate.width / 2, middle)
            // Reads bottom to top, like the print on a real plate seen from the side. A label too long for its plate is cut off.
            clipPath(outline) {
                rotate(-90f, pivot = centre) {
                    drawText(label, topLeft = Offset(centre.x - label.size.width / 2f, centre.y - label.size.height / 2f))
                }
            }
            x += plate.width + gap
        }
    }
}

/** A rectangle centred on [middle], with its own corner radius on each end. Returns its outline. */
private fun DrawScope.roundRect(color: Color, left: Float, middle: Float, width: Float, height: Float, leftRadius: Float, rightRadius: Float): Path {
    val top = middle - height / 2
    val l = CornerRadius(leftRadius)
    val r = CornerRadius(rightRadius)
    val path = Path().apply {
        addRoundRect(RoundRect(left, top, left + width, top + height, topLeftCornerRadius = l, topRightCornerRadius = r, bottomRightCornerRadius = r, bottomLeftCornerRadius = l))
    }
    drawPath(path, color)
    return path
}

fun emptyWeightFor(equipment: Equipment, settings: Settings): Double = emptyWeight(equipment, settings.bar)

fun loadFor(weight: Double, equipment: Equipment, settings: Settings): PlateLoad =
    platesPerSide(weight, emptyWeightFor(equipment, settings), unitDefaults(settings.unit).plates)

fun platesText(weight: Double, equipment: Equipment, settings: Settings): AnnotatedString = buildAnnotatedString {
    if (weight < emptyWeightFor(equipment, settings)) {
        append("Lighter than the bar")
        return@buildAnnotatedString
    }
    val load = loadFor(weight, equipment, settings)
    val unit = settings.unit
    if (load.plates.isEmpty()) {
        append(when {
            load.remainder > 0 -> "No plates fit"
            equipment == Equipment.MACHINE -> "Empty sled"
            else -> "Empty bar"
        })
    } else {
        load.plates.forEachIndexed { index, plate ->
            if (index > 0) append(" + ")
            withStyle(SpanStyle(color = plateColor(plate, unit), fontWeight = FontWeight.Bold)) {
                append(formatNumber(plate))
            }
        }
        append(" ${unit.label} per side")
    }
    if (load.remainder > 0) append(" (${fmt(load.remainder, unit)} short)")
}

internal fun plateChange(before: Double, after: Double, equipment: Equipment, settings: Settings): String? {
    if (!isPlateLoaded(equipment) || before == after ||
        minOf(before, after) < emptyWeightFor(equipment, settings)) return null
    val old = loadFor(before, equipment, settings)
    val new = loadFor(after, equipment, settings)
    if (old.remainder > 0 || new.remainder > 0) return null
    val kept = sharedPlates(old.plates, new.plates)
    val steps = buildList {
        if (old.plates.size > kept) add("Remove " + old.plates.drop(kept).reversed().joinToString(" + ") { formatNumber(it) })
        if (new.plates.size > kept) add("Add " + new.plates.drop(kept).joinToString(" + ") { formatNumber(it) })
    }
    return steps.joinToString(" · ") { "$it ${settings.unit.label}" } + " per side"
}
