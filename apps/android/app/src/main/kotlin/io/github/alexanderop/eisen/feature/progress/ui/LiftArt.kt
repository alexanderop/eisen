package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.LiftLoadout
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.unitDefaults
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val Steel = arrayOf(
    0f to Color(0xff656c78), .18f to Color(0xfff7fafb), .42f to Color(0xff8f99a5),
    .68f to Color(0xff373d45), .94f to Color(0xffa0a9b5), 1f to Color(0xff39404a),
)
private val Edge = arrayOf(
    0f to Color(0xff8b909a), .08f to Color(0xff525860), .25f to Color(0xff30343d),
    .53f to Color(0xff13161c), .86f to Color(0xff343943), 1f to Color(0xff06080a),
)
private val Rubber = arrayOf(0f to Color(0xff494f59), .56f to Color(0xff22262d), 1f to Color(0xff111317))
private val Rim = Color(0xff868b97)

/** Face radius and thickness of each standard plate, heaviest first, in the art's own units. */
private val Radii = listOf(65f, 51f, 43f, 34f, 28f, 23f)
private val Widths = listOf(19f, 19f, 13f, 13f, 9f, 9f)

/** The art is drawn on a 168 × 150 grid, wider when many plates push the sleeve out. */
private const val GRID_HEIGHT = 150f
private const val FIRST_PLATE = 43f
private const val SLEEVE_END = 151f
private const val MARGIN = 17f

private class Disc(val x: Float, val radius: Float, val width: Float, val kind: Int, val plate: Double)

/**
 * One end of the bar in perspective, loaded with [loadout]'s plates for one side. Decorative: the
 * per-side row next to it says the same in words. It slides in whenever the load changes.
 */
@Composable
internal fun BarbellArt(loadout: LiftLoadout, modifier: Modifier = Modifier) {
    val accent = EisenColors.Primary
    val measurer = rememberTextMeasurer()
    val catalogue = unitDefaults(loadout.unit).plates
    val arrive = remember { Animatable(0f) }
    val spec = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    LaunchedEffect(loadout.load) {
        arrive.snapTo(0f)
        arrive.animateTo(1f, spec)
    }
    Canvas(modifier.graphicsLayer {
        translationX = (1 - arrive.value) * 13.dp.toPx()
        alpha = .5f + .5f * arrive.value
    }) { drawBarbell(loadout.perSide, catalogue, accent, measurer) }
}

private fun DrawScope.drawBarbell(plates: List<Double>, catalogue: List<Double>, accent: Color, measurer: TextMeasurer) {
    var x = FIRST_PLATE
    val discs = plates.map { plate ->
        val kind = catalogue.indexOfFirst { abs(it - plate) < 1e-6 }.takeIf { it >= 0 } ?: Radii.lastIndex
        val index = kind.coerceAtMost(Radii.lastIndex)
        Disc(x, Radii[index], Widths[index], index, plate).also { x += it.width + 2 }
    }
    val sleeve = x - 2
    val end = maxOf(SLEEVE_END, sleeve + 34f)
    val width = end + MARGIN
    val fit = minOf(size.width / width, size.height / GRID_HEIGHT)
    withTransform({
        translate(size.width - width * fit, 0f)
        scale(fit, fit, Offset.Zero)
        translate(0f, 61f)
        rotate(11f, Offset.Zero)
    }) {
        drawRect(Brush.verticalGradient(*Steel, startY = -5f, endY = 5f), Offset(0f, -5f), Size(56f, 10f))
        drawRect(Brush.horizontalGradient(listOf(EisenColors.Card, EisenColors.Card.copy(alpha = 0f)), 0f, 26f),
            Offset(0f, -6f), Size(26f, 12f))
        discs.forEachIndexed { i, disc ->
            val rim = if (i == 0 || disc.kind == catalogue.lastIndex) accent else Rim
            drawDisc(disc, rim, bright = i == 0, measurer)
        }
        val body = Path().apply {
            moveTo(sleeve, -10f)
            lineTo(end, -10f)
            lineTo(end, 10f)
            lineTo(sleeve, 10f)
            arcTo(Rect(sleeve - 6f, -10f, sleeve + 6f, 10f), 90f, 180f, false)
            close()
        }
        drawPath(body, Brush.verticalGradient(*Steel, startY = -10f, endY = 10f))
        repeat(12) { i ->
            val knurl = end - 37f + 3f * i
            drawArc(Color(0xff181d27), 270f, -180f, false, Offset(knurl - 5.8f, -9f), Size(11.6f, 18f),
                alpha = .45f, style = Stroke(.65f))
        }
        drawOval(Color(0xff25292f), Offset(end - 6f, -10f), Size(12f, 20f))
        drawOval(Color(0xffa2aab6), Offset(end - 6f, -10f), Size(12f, 20f), style = Stroke(1.5f))
        drawOval(accent, Offset(end - 3.3f, -6.4f), Size(6.6f, 12.8f))
    }
}

/** A plate seen from the side: its rubber edge, then its face squeezed into an ellipse, as on the prototype. */
private fun DrawScope.drawDisc(disc: Disc, rim: Color, bright: Boolean, measurer: TextMeasurer) {
    val r = disc.radius
    val left = disc.x
    val front = left + disc.width
    val rx = r * .61f
    val edge = Path().apply {
        moveTo(left, -r)
        lineTo(front, -r)
        arcTo(Rect(front - rx, -r, front + rx, r), -90f, 180f, false)
        lineTo(left, r)
        arcTo(Rect(left - rx, -r, left + rx, r), 90f, 180f, false)
        close()
    }
    drawPath(edge, Brush.verticalGradient(*Edge, startY = -r, endY = r))
    drawPath(edge, Color(0xff0a0c0e), style = Stroke(1.5f))
    drawLine(Color(0xffcdd4db).copy(alpha = .6f), Offset(left + 2f, 1f - r), Offset(front, 1f - r), strokeWidth = 1f)
    withTransform({
        translate(front, 0f)
        scale(.61f, 1f, Offset.Zero)
    }) {
        drawCircle(Brush.linearGradient(*Rubber, start = Offset(-r, -r), end = Offset(.2f * r, r)), r, Offset.Zero)
        drawCircle(Color(0xff656975), r, Offset.Zero, style = Stroke(1.3f))
        drawCircle(rim, r - 3f, Offset.Zero, style = Stroke(if (bright) 3f else 1.3f))
        drawCircle(Color(0xff0d0f12), r - 7f, Offset.Zero, style = Stroke(1.7f))
        if (disc.kind <= 2) {
            drawCircle(Color(0xff17191f), r - 18f, Offset.Zero)
            drawCircle(Color(0xff5b6069), r - 18f, Offset.Zero, style = Stroke(1.2f))
            drawBrand(r - 13f, if (bright) 12f else 10f, rim, measurer)
        }
        drawCircle(Brush.verticalGradient(*Steel, startY = -14f, endY = 14f), 14f, Offset.Zero)
        drawCircle(Color(0xff080b10), 14f, Offset.Zero, style = Stroke(1.8f))
        if (disc.kind <= 3) {
            val label = measurer.measure(formatNumber(disc.plate), style(11f, rim))
            drawText(label, topLeft = Offset(-label.size.width / 2f, r - 9f - label.firstBaseline))
        }
    }
}

/** "EISEN" around the top of a big plate's face, one letter at a time along the arc. */
private fun DrawScope.drawBrand(radius: Float, fontSize: Float, color: Color, measurer: TextMeasurer) {
    val word = "EISEN"
    val step = Math.toDegrees(((fontSize * .78f + 2f) / radius).toDouble()).toFloat()
    word.forEachIndexed { i, letter ->
        val angle = -90f + (i - (word.length - 1) / 2f) * step
        val rad = Math.toRadians(angle.toDouble())
        val at = radius + fontSize * .35f
        val centre = Offset((cos(rad) * at).toFloat(), (sin(rad) * at).toFloat())
        val glyph = measurer.measure(letter.toString(), style(fontSize, color, FontWeight.Black))
        rotate(angle + 90f, pivot = centre) {
            drawText(glyph, topLeft = centre - Offset(glyph.size.width / 2f, glyph.size.height / 2f))
        }
    }
}

/** A size in the art's units, whatever the density and font scale: the print belongs to the plate. */
private fun DrawScope.style(units: Float, color: Color, weight: FontWeight = FontWeight.ExtraBold) =
    TextStyle(color = color, fontSize = units.toSp(), fontWeight = weight, fontFeatureSettings = "tnum")
