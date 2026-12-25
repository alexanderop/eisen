package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private val Blue = Color(0xff81c7ff)
private val Purple = Color(0xffc7a6ff)
private val Peach = Color(0xffffb780)
private val Grouped = Color(0xff868b97)

/** The colours of [mix]'s slices: the accent leads, and "Other" stays grey so it never reads as one more sport. */
@Composable
internal fun mixColors(mix: CardMix): List<Color> {
    val colors = listOf(EisenColors.Primary, Blue, Purple, Peach).take(mix.slices.size)
    return if (mix.grouped) colors.dropLast(1) + Grouped else colors
}

/**
 * The body of a mix card's sheet: the dial of the shares, the legend and the bars of the weeks (training) or days
 * (protein). A tap on a slice or a legend row picks it, and the bars show only that slice; a second tap takes it back.
 */
@Composable
internal fun MixDetail(card: ProgressCard, mix: CardMix) {
    val words = mixWords(card, mix)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(card.description, color = EisenColors.MutedForeground)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Last ${mix.days} days", color = EisenColors.MutedForeground)
            mix.range()?.let { Text(it, color = EisenColors.MutedForeground) }
        }
        if (mix.total <= 0) {
            EmptyPanel(
                if (card.group == CardGroup.FOOD) "No protein logged" else "No training time logged",
                if (card.group == CardGroup.FOOD) "Log a food with protein to see which foods it comes from."
                else "Finish a timed activity to see how much time you spend on each sport.",
            )
            return@Column
        }
        var picked by rememberSaveable(card.key) { mutableIntStateOf(-1) }
        val selected = picked.takeIf { it in mix.slices.indices }
        val haptics = rememberHaptics()
        val pick = { index: Int ->
            val off = index == selected
            haptics.toggle(!off)
            picked = if (off) -1 else index
        }
        val colors = mixColors(mix)
        val large = largeText()
        val hub = @Composable { Hub(card, mix, words, selected, colors) }
        Box(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
            Dial(mix, colors, selected, pick, Modifier.widthIn(max = 216.dp).fillMaxWidth().aspectRatio(1f))
            if (!large) hub()
        }
        if (large) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { hub() }
        Legend(card, mix, colors, selected, pick)
        HorizontalDivider(Modifier.padding(top = 4.dp), color = EisenColors.Border)
        Bars(card, mix, words, colors, selected) { haptics.perform(Haptic.TOGGLE_OFF); picked = -1 }
        if (mix.grouped && selected == mix.slices.lastIndex) {
            for (part in mix.others) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(part.label, Modifier.weight(1f))
                    Text(mixAmount(card, part.value), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun Hub(card: ProgressCard, mix: CardMix, words: MixWords, selected: Int?, colors: List<Color>) {
    val slice = selected?.let { mix.slices[it] }
    val amount = mixAmount(card, slice?.value ?: mix.total)
    Column(
        Modifier.widthIn(max = if (largeText()) 320.dp else 120.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(slice?.label ?: words.whole, color = EisenColors.MutedForeground, maxLines = if (largeText()) Int.MAX_VALUE else 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
        Text(amount, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, letterSpacing = (-1).sp,
            fontSize = if (amount.length > 5) 21.sp else 34.sp, lineHeight = if (amount.length > 6) 30.sp else 41.sp)
        Text(if (selected != null) "${mix.percentages[selected]}% of total" else words.count,
            color = if (selected != null) colors[selected] else EisenColors.MutedForeground,
            textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * One tick per percent, the way the prototype draws it, over a thin ring. The slices rise in one after the other
 * when the sheet opens; a picked slice reaches further out and the others fade. The system's animation scale
 * applies, so with animations off it is still.
 */
@Composable
private fun Dial(mix: CardMix, colors: List<Color>, selected: Int?, pick: (Int) -> Unit, modifier: Modifier) {
    val shares = mix.shares()
    val appear = remember { Animatable(0f) }
    val motion = MaterialTheme.motionScheme
    LaunchedEffect(appear) { appear.animateTo(1f, motion.slowEffectsSpec()) }
    val alphas = mix.slices.indices.map { i ->
        animateFloatAsState(if (selected == null || selected == i) 1f else .16f, motion.defaultEffectsSpec(), label = "slice alpha").value
    }
    val reach = mix.slices.indices.map { i ->
        animateFloatAsState(if (selected == i) 113f else 108f, motion.defaultEffectsSpec(), label = "slice reach").value
    }
    val onPick by rememberUpdatedState(pick)
    Canvas(
        modifier
            .clearAndSetSemantics {}
            .pointerInput(shares) {
                detectTapGestures { at ->
                    val unit = size.width / 240f
                    val dx = at.x - size.width / 2f
                    val dy = at.y - size.height / 2f
                    if (hypot(dx, dy) / unit !in 58f..124f) return@detectTapGestures
                    val degrees = Math.toDegrees(atan2(dy, dx).toDouble()) + 90
                    sliceAt(shares, degrees)?.let(onPick)
                }
            },
    ) {
        val unit = size.minDimension / 240f
        val center = Offset(size.width / 2, size.height / 2)
        var position = 0.0
        shares.forEachIndexed { i, share ->
            val start = position * 360
            position += share
            val grown = ((appear.value * APPEAR_MS - i * STAGGER_MS) / SLICE_MS).coerceIn(0f, 1f)
            val scale = .88f + .12f * grown
            val color = colors[i].copy(alpha = alphas[i] * grown)
            val ticks = mix.percentages[i]
            for (j in 0 until ticks) {
                val angle = Math.toRadians(start + (j + .5) * 360 * share / ticks - 90)
                val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                drawLine(color, center + direction * (86f * unit * scale), center + direction * (reach[i] * unit * scale),
                    strokeWidth = (if (j == 0 || j == ticks - 1) 2.3f else 3.3f) * unit)
            }
            val radius = 77f * unit * scale
            val gap = if (shares.size > 1) minOf(2.2f, (share * 90).toFloat()) else 0f
            drawArc(color, (start - 90).toFloat() + gap / 2, (share * 360).toFloat() - gap, false,
                center - Offset(radius, radius), Size(radius * 2, radius * 2), style = Stroke(2.5f * unit))
        }
    }
}

private const val APPEAR_MS = 650
private const val STAGGER_MS = 55f
private const val SLICE_MS = 430f

@Composable
private fun Legend(card: ProgressCard, mix: CardMix, colors: List<Color>, selected: Int?, pick: (Int) -> Unit) {
    val large = largeText()
    Column {
        mix.slices.forEachIndexed { i, slice ->
            val on = selected == i
            val color = colors[i]
            val amount = mixAmount(card, slice.value)
            val share = "${mix.percentages[i]}%"
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) EisenColors.Muted else Color.Transparent)
                    .selectable(on, role = Role.Button) { pick(i) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = .11f)),
                    contentAlignment = Alignment.Center) {
                    if (card.group == CardGroup.FOOD) Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                    else Icon(sportIcon(slice.label), null, Modifier.size(19.dp), tint = color)
                }
                Column(Modifier.weight(1f)) {
                    Text(slice.label, color = if (on) color else EisenColors.Foreground, fontWeight = FontWeight.SemiBold,
                        maxLines = if (large || on) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
                    if (mix.grouped && i == mix.slices.lastIndex) {
                        Text("${mix.parts.size - i} more", color = EisenColors.MutedForeground,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    if (large) Text("$amount · $share", color = EisenColors.MutedForeground)
                }
                if (!large) {
                    Text(amount)
                    Text(share, Modifier.widthIn(min = 40.dp), color = EisenColors.MutedForeground, textAlign = TextAlign.End)
                }
            }
        }
    }
}

/**
 * The weeks or days as stacked bars, scaled to the tallest of what is shown, so a picked sport fills the height.
 * A gap is a dash on the base line. At large text the bars lie down, one row each, so every label keeps its room.
 */
@Composable
private fun Bars(card: ProgressCard, mix: CardMix, words: MixWords, colors: List<Color>, selected: Int?, showAll: () -> Unit) {
    val buckets = remember(mix) { mix.buckets() }
    if (buckets.isEmpty()) return
    val large = largeText()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${selected?.let { mix.slices[it].label } ?: words.all} by ${words.per}", Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium)
            if (selected != null) TextButton(onClick = showAll, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.shared_show_all), color = EisenColors.Primary)
            } else if (words.per == "week") {
                Text(stringResource(R.string.ui_week_starting), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
            }
        }
        val highest = buckets.maxOf { it.total(selected) }.takeIf { it > 0 } ?: 1.0
        val heights = buckets.map { bucket ->
            mix.slices.indices.map { i ->
                val shown = selected == null || selected == i
                animateFloatAsState(if (shown) (bucket.values[i] / highest).toFloat() else 0f,
                    MaterialTheme.motionScheme.defaultEffectsSpec(), label = "bar").value
            }
        }
        val total = { bucket: MixBucket ->
            if (!bucket.logged) "No entries" else mixAmount(card, bucket.total(selected))
        }
        if (large) {
            buckets.forEachIndexed { b, bucket ->
                Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(bucket.label(), color = EisenColors.MutedForeground)
                        Text(total(bucket), fontWeight = FontWeight.SemiBold)
                    }
                    Stack(heights[b], colors, bucket.logged, horizontal = true, modifier = Modifier.fillMaxWidth().height(12.dp))
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (buckets.size > 4) 6.dp else 12.dp)) {
                buckets.forEachIndexed { b, bucket ->
                    Column(
                        Modifier.weight(1f).semantics(mergeDescendants = true) {
                            contentDescription = "${bucket.label()}: ${total(bucket)}"
                        },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(if (bucket.logged) short(card, bucket.total(selected)) else "–",
                            color = EisenColors.MutedForeground, fontSize = 11.5.sp, lineHeight = 14.sp,
                            textAlign = TextAlign.Center, maxLines = 2)
                        Stack(heights[b], colors, bucket.logged, horizontal = false, modifier = Modifier.fillMaxWidth(.68f).height(56.dp))
                        Text(bucket.label(), color = EisenColors.MutedForeground, fontSize = 11.5.sp, maxLines = 1)
                    }
                }
            }
            if (card.unit != "min") Text(stringResource(R.string.ui_grams_of_protein_per_day), color = EisenColors.MutedForeground,
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Above a narrow bar: minutes as the dial says them, whole grams without the unit the note under the bars names. */
private fun short(card: ProgressCard, value: Double): String =
    if (card.unit == "min") mixAmount(card, value) else value.roundToInt().toString()

/** One bar: the slices from the base up (or from the left), each [fractions] of the full length. */
@Composable
private fun Stack(fractions: List<Float>, colors: List<Color>, logged: Boolean, horizontal: Boolean, modifier: Modifier) {
    Canvas(modifier.clearAndSetSemantics {}) {
        val length = if (horizontal) size.width else size.height
        if (!logged) {
            val dash = 4.dp.toPx()
            if (horizontal) drawLine(Grouped, Offset(0f, size.height / 2), Offset(dash * 2, size.height / 2), 2.dp.toPx())
            else drawLine(Grouped, Offset(size.width / 2 - dash, size.height - 1.dp.toPx()),
                Offset(size.width / 2 + dash, size.height - 1.dp.toPx()), 2.dp.toPx())
            return@Canvas
        }
        val corner = CornerRadius(3.dp.toPx())
        var at = 0f
        fractions.forEachIndexed { i, fraction ->
            val extent = fraction * length
            if (extent <= 0f) return@forEachIndexed
            if (horizontal) drawRoundRect(colors[i], Offset(at, 0f), Size(extent, size.height), corner)
            else drawRoundRect(colors[i], Offset(0f, size.height - at - extent), Size(size.width, extent), corner)
            at += extent
        }
    }
}
