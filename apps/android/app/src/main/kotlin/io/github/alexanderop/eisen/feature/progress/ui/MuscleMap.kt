package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathHitTester
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import io.github.alexanderop.eisen.core.Muscle
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.grownFraction

/** The groups the figures can show. Conditioning and Other are not a place on the body, so they light nothing. */
internal val MAPPED_GROUPS = listOf("Legs", "Chest", "Back", "Shoulders", "Arms", "Core")

/** A figure is drawn on a 100 × 210 grid, the left half of a pair given once and mirrored. */
private const val FIGURE_WIDTH = 100f
private const val FIGURE_HEIGHT = 210f
private const val FIGURE_GAP = 22f

private class Region(val group: String?, val path: Path)
private class Figure(val regions: List<Region>, val lines: Path)

private fun nodes(data: String): List<PathNode> = PathParser().parsePathString(data).toNodes()

/** Only absolute commands are used below, so a mirror is x → width − x on each of them. */
private fun mirror(node: PathNode): PathNode = when (node) {
    is PathNode.MoveTo -> PathNode.MoveTo(FIGURE_WIDTH - node.x, node.y)
    is PathNode.LineTo -> PathNode.LineTo(FIGURE_WIDTH - node.x, node.y)
    is PathNode.HorizontalTo -> PathNode.HorizontalTo(FIGURE_WIDTH - node.x)
    is PathNode.CurveTo -> PathNode.CurveTo(FIGURE_WIDTH - node.x1, node.y1, FIGURE_WIDTH - node.x2, node.y2, FIGURE_WIDTH - node.x3, node.y3)
    else -> node
}

/** One shape, or a left one and its mirror when [pair]. */
private fun shape(data: String, pair: Boolean = true): Path {
    val left = nodes(data)
    return (if (pair) left + left.map(::mirror) else left).toPath()
}

/** The seams between muscles: [paired] ones on both sides, [single] ones down the middle. */
private fun lines(paired: String, single: String = ""): Path {
    val left = nodes(paired)
    return (left + left.map(::mirror) + (if (single.isEmpty()) emptyList() else nodes(single))).toPath()
}

private fun region(group: String?, data: String, pair: Boolean = true) = Region(group, shape(data, pair))

private const val HEAD = "M50 4C56.5 4 60 9 60 15.5C60 22.5 56 28 50 28C44 28 40 22.5 40 15.5C40 9 43.5 4 50 4Z"
private const val NECK = "M44.5 25.5C46 28 48 29 50 29C52 29 54 28 55.5 25.5L56.5 33H43.5Z"
private const val DELT = "M29.5 37.5C27 40 26.5 45 27 49C29.5 47 32 45.5 34 44.5C34.5 41 32.5 38.5 29.5 37.5Z"
private const val SIDE_DELT = "M27.5 38C23 40 20.5 44 20.5 50.5C20.5 53 21 55 22 56.5C23 54 24 52 26 50C25.5 46 25.5 41 27.5 38Z"
private const val UPPER_ARM = "M22.5 58.5C25.5 53.5 29.5 49.5 33.5 47.5C34 53.5 32.5 61 30.5 68C28.5 71 24.5 71.5 22 69.5C20.5 66 20.8 62 22.5 58.5Z"
private const val FOREARM = "M21.5 72.5C24.5 73.5 28 73.5 30.5 71.5C31 80 29 90 26.5 99.5C24.5 100.5 21.5 100.5 19.5 99.5C18.3 90 19 80 21.5 72.5Z"
private const val HAND = "M19.5 101.5C21.5 102.3 24.5 102.3 26.5 101.5C27.5 105.5 26.8 109.5 24 111.5C21.5 112 19.5 109.5 19 106.5Z"
private const val KNEE = "M36.5 144C39 145.5 43 145.5 45.5 144L45.8 150.5C43 151.8 39 151.8 36.2 150.5Z"
private const val FOOT = "M38 191C40 192 42.5 192 44 191L45 196C44.5 198 40 199 36.5 198C36 196 37 193 38 191Z"

private fun frame(vararg extra: Region) = listOf(
    region(null, HEAD, pair = false), region(null, NECK, pair = false),
    region(null, HAND), region(null, KNEE), region(null, FOOT),
) + extra

private val Front by lazy {
    Figure(
        frame(
            region(null, "M36.2 83C38.5 88 43 95 50 101C57 95 61.5 88 63.8 83L65 97C60 101 55 104 50 104.5C45 104 40 101 35 97Z", pair = false),
            region("Upper back", "M43.5 31.5C40 34 35 35.5 30.5 36.5C36 37 42 37.5 48.8 38.5L48.8 33.5C46.5 33.3 44.8 32.6 43.5 31.5Z"),
            region("Front delts", DELT), region("Side delts", SIDE_DELT),
            region("Chest", "M48.8 40V55.5C44 58 38.5 57.5 35 54.5C33.2 52.5 33.3 48 35.3 45.5C38.5 41.5 43.5 39.8 48.8 40Z"),
            region("Biceps", UPPER_ARM),
            region("Forearms", FOREARM),
            region("Core", "M43.5 58.5C46.5 59.5 53.5 59.5 56.5 58.5L56.5 86C55 93 52.5 97.5 50 99C47.5 97.5 45 93 43.5 86Z", pair = false),
            region("Core", "M34.5 57C37 59 39.5 60 42 60V87C40 85 37.5 83 36.2 80.5C35.5 73 35.2 65 34.5 57Z"),
            region("Quads", "M35.5 99.5C40 102 45 105 48.8 107C49 119 47.5 132 45.5 141.5C42.5 144 38.5 144 36 141.5C33.5 128 33.5 113 35.5 99.5Z"),
            region(null, "M36.3 152.5C39 153.8 43 153.8 45.8 152.5C47 163 45.5 177 43.5 188.5C41.8 190.2 39.8 190.2 38.3 188.5C36 177 35 163 36.3 152.5Z"),
        ),
        lines("M41.5 110C42.5 121 42.6 132 40.8 143M41 156C41.5 166 41.3 177 40.8 187",
            single = "M43.5 66.5H56.5M43.5 74.5H56.5M43.5 82H56.5M50 59.5V97"),
    )
}

private val Back by lazy {
    Figure(
        frame(
            region(null, "M39 182H43L43.5 189H38.5Z"),
            region("Upper back", "M50 27C47.5 30.5 44 33.5 31 36C37 39.5 44 46 50 64C56 46 63 39.5 69 36C56 33.5 52.5 30.5 50 27Z", pair = false),
            region("Rear delts", DELT), region("Side delts", SIDE_DELT),
            region("Lats", "M34.5 45C39.5 48.5 45 55 47.5 64C46 70 44 75 41.5 79C39.5 81 38 82.5 37 83.5C35.3 76 34.5 66 34 56C34 51.5 34 48 34.5 45Z"),
            region("Lower back", "M49.2 66.5V93H43.5C43.3 88 43.6 83 44.8 78C46 73.5 47.6 69.5 49.2 66.5Z"),
            region("Core", "M37 84C39.8 82.6 42 81.3 43.6 80.2C43 84.5 42.7 88.6 42.9 93H37.2C36.6 89.8 36.6 86.8 37 84Z"),
            region("Triceps", UPPER_ARM),
            region("Forearms", FOREARM),
            region("Glutes", "M36 95C40 92.5 45 93.5 48.8 96.5V111C45.5 115.5 39.5 115.5 35.8 111.5C34.8 106 35 100 36 95Z"),
            region("Hamstrings", "M35.8 114.5C39.5 117.5 45.5 117.5 48.8 114.5C48.8 126 47.5 134 45.5 141.5C42.5 144 38.5 144 36 141.5C34.3 132 34.5 123 35.8 114.5Z"),
            region("Calves", "M36.3 152.5C40 151.5 44 152 45.8 153.5C47.5 161 46.5 170 44 180C42 183 39.5 183 38 180C35.5 170 35 161 36.3 152.5Z"),
        ),
        lines("M42.3 118V142M41 154.5C41.3 162 41.2 172 41 181"),
    )
}

/** A muscle that carries no work this period: told apart from the joints, still unlit. */
private val Unlit = Color(0xFF363B45)

/** The colour of a group at [heat] 0 to 1: unlit at 0, the accent at 1, never as faint as unlit when above 0. */
@Composable
internal fun heatColor(heat: Float): Color =
    if (heat <= 0f) Unlit else lerp(Unlit, EisenColors.Primary, .3f + .7f * heat.coerceIn(0f, 1f))

/**
 * The body from the front and from the back, every group coloured by its [heat] (0 to 1). The [selected] group is
 * outlined and the others step back; a tap on a muscle picks its group. TalkBack reads [description] and picks with
 * the rows below the map, so the drawing itself has no actions.
 */
@Composable
internal fun MuscleMap(
    heat: Map<String, Float?>, selected: String?, onSelect: ((String) -> Unit)?, description: String,
    modifier: Modifier = Modifier, ground: Color = EisenColors.Card,
) {
    val grow = grownFraction(1f)
    val spec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val muscles = Muscle.entries.map { it.label }
    val highlighted = Muscle.entries.filter { it.label == selected || it.group == selected }.map { it.label }
    val emphasis = muscles.associateWith { group ->
        animateFloatAsState(if (highlighted.isEmpty() || group in highlighted) 1f else .3f, spec, label = "muscle emphasis").value
    }
    val outline = muscles.associateWith { group ->
        animateFloatAsState(if (group in highlighted) 1f else 0f, spec, label = "muscle outline").value
    }
    val colors = muscles.associateWith { name -> heat[name]?.let { heatColor(it * grow) } }
    val select by rememberUpdatedState(onSelect)
    val testers = remember { HashMap<Path, PathHitTester>() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            Modifier.fillMaxWidth().height(if (onSelect == null) 158.dp else 260.dp)
                .semantics { contentDescription = description }
                .pointerInput(onSelect != null) {
                    if (onSelect == null) return@pointerInput
                    detectTapGestures { at ->
                        val layout = layoutOf(size.width.toFloat(), size.height.toFloat())
                        for ((i, figure) in listOf(Front, Back).withIndex()) {
                            val point = (at - layout.origin(i)) / layout.scale
                            if (point.x !in 0f..FIGURE_WIDTH || point.y !in 0f..FIGURE_HEIGHT) continue
                            // Built on the first tap: a hit tester walks its path, which the drawing never needs.
                            val hit = figure.regions.lastOrNull { r ->
                                r.group != null && testers.getOrPut(r.path) { PathHitTester(r.path) }.contains(point)
                            }
                            hit?.group?.let { select?.invoke(it) }
                        }
                    }
                },
        ) {
            val layout = layoutOf(size.width, size.height)
            for ((i, figure) in listOf(Front, Back).withIndex()) {
                val origin = layout.origin(i)
                translate(origin.x, origin.y) {
                    scale(layout.scale, Offset.Zero) { drawFigure(figure, colors, emphasis, outline, ground) }
                }
            }
        }
        if (onSelect != null) Row(Modifier.fillMaxWidth()) {
            for (side in listOf("Front", "Back")) {
                Text(side, Modifier.weight(1f), color = EisenColors.MutedForeground, textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private class MapLayout(val scale: Float, val left: Float, val top: Float) {
    fun origin(figure: Int) = Offset(left + figure * (FIGURE_WIDTH + FIGURE_GAP) * scale, top)
}

/** Both figures side by side, as large as fits and centred, so a label under each half sits under its figure. */
private fun layoutOf(width: Float, height: Float): MapLayout {
    val units = FIGURE_WIDTH * 2 + FIGURE_GAP
    val scale = minOf(width / units, height / FIGURE_HEIGHT)
    return MapLayout(scale, (width - units * scale) / 2, (height - FIGURE_HEIGHT * scale) / 2)
}

private val Joint = Color(0xFF2B2F37)

private fun DrawScope.drawFigure(
    figure: Figure, colors: Map<String, Color?>, emphasis: Map<String, Float>, outline: Map<String, Float>, ground: Color,
) {
    for (region in figure.regions) {
        val group = region.group
        if (group == null) drawPath(region.path, Joint)
        else {
            val color = colors[group]
            val alpha = emphasis.getValue(group)
            drawPath(region.path, (color ?: Unlit).copy(alpha = alpha))
            if (color == null) clipPath(region.path) {
                val bounds = region.path.getBounds()
                var x = bounds.left
                while (x <= bounds.right + bounds.height) {
                    drawLine(Color(0xFFA4ABB7).copy(alpha = .7f * alpha),
                        Offset(x, bounds.top), Offset(x - bounds.height, bounds.bottom), .85f)
                    x += 4f
                }
            }
        }
    }
    drawPath(figure.lines, ground, style = Stroke(.9f))
    for (region in figure.regions) {
        val alpha = region.group?.let(outline::getValue) ?: 0f
        if (alpha > 0f) drawPath(region.path, EisenColors.Foreground.copy(alpha = alpha), style = Stroke(.9f))
    }
}
