package io.github.alexanderop.eisen.feature.food.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.FoodDiscovery
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.rememberReducedMotion

/** Only the discovery folds away. The original confirmation and its Undo stay in place. */
@Composable
internal fun DiscoverySnackbar(discovery: FoodDiscovery, data: SnackbarData, expanded: Boolean) {
    val still = rememberReducedMotion()
    Surface(
        modifier = Modifier.padding(12.dp).widthIn(max = 480.dp).fillMaxWidth(),
        shape = RoundedCornerShape(20.dp), color = EisenColors.Card,
        border = BorderStroke(1.dp, EisenColors.Border), shadowElevation = 6.dp,
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp)) {
            AnimatedVisibility(visible = expanded, exit = fadeOut(tween(if (still) 0 else 150)) +
                shrinkVertically(tween(if (still) 0 else 220))) {
                Row(Modifier.padding(top = 14.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rowIconSize()?.let { size ->
                        DiscoveryPictures(discovery, still, Modifier.height(size + 8.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(if (discovery.count == 1) "First time · Food #${discovery.total}" else "${discovery.count} new foods",
                            color = EisenColors.Primary, style = MaterialTheme.typography.labelLarge)
                        Text(if (discovery.count == 1) discovery.name else "${discovery.total} different foods so far",
                            color = EisenColors.Foreground, fontWeight = FontWeight.Bold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(data.visuals.message, Modifier.weight(1f), color = EisenColors.MutedForeground,
                    style = MaterialTheme.typography.bodyMedium)
                data.visuals.actionLabel?.let { label -> TextButton(onClick = data::performAction) { Text(label) } }
            }
        }
    }
}

@Composable
private fun DiscoveryPictures(discovery: FoodDiscovery, still: Boolean, modifier: Modifier) {
    val scale = remember { Animatable(if (still) 1f else .55f) }
    val burst = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(still) { if (!still) scale.animateTo(1f, spring(dampingRatio = .48f, stiffness = 320f)) }
    LaunchedEffect(still) { if (!still) burst.animateTo(1f, tween(650)) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy((-12).dp),
            modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }) {
            discovery.icons.forEach { FoodIconImage(it, size = if (discovery.count == 1) 48.dp else 36.dp) }
        }
        val accent = EisenColors.Primary
        if (!still) Canvas(Modifier.matchParentSize()) {
            val t = burst.value
            for (direction in listOf(Offset(-1f, -.8f), Offset(.8f, -1f), Offset(1f, .65f), Offset(-.7f, 1f))) {
                val point = center + direction * (size.height * (.32f + .3f * t))
                val ray = 4.dp.toPx() * (1f - t)
                drawLine(accent, point - Offset(ray, 0f), point + Offset(ray, 0f), 1.6.dp.toPx(), alpha = 1f - t)
                drawLine(accent, point - Offset(0f, ray), point + Offset(0f, ray), 1.6.dp.toPx(), alpha = 1f - t)
            }
        }
    }
}
