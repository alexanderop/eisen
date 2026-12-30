package io.github.alexanderop.eisen.feature.workout.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.core.HeartTrace
import io.github.alexanderop.eisen.core.second
import io.github.alexanderop.eisen.core.zone
import io.github.alexanderop.eisen.core.ui.*

private val heartPath = "M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78L12 21.23l8.84-8.84a5.5 5.5 0 0 0 0-7.78z"
internal val filledHeart = pathIcon("Heart filled", heartPath, filled = true)
internal val outlineHeart = pathIcon("Heart outline", heartPath)
private enum class Signal(val label: Int) {
    LIVE(R.string.strength_heart_live),
    CONNECTING(R.string.strength_heart_connecting),
    LOST(R.string.strength_heart_lost),
}

private val connectingSteps = setOf("Connecting…", "Finding heart rate service…", "Enabling readings…", "Waiting for first reading…")
private val Model.liftHeart: HeartTrace? get() = heart.lift ?: state.active?.heart

/** Radio readings time out after ten seconds. An old saved point must never look live. */
private fun Model.signal(): Signal {
    if (heart.monitor == null) return Signal.LOST
    val workout = state.active ?: return Signal.LOST
    val last = liftHeart?.points?.lastOrNull()
    if (heart.bpm != null && last != null && now - workout.startedAt - last.second * 1000L < 10_000) return Signal.LIVE
    return if (heart.bpm == null && (heart.status == null || heart.status in connectingSteps)) Signal.CONNECTING else Signal.LOST
}

/** A real reading triggers a short heartbeat; the outline remains distinct with animation disabled. */
@Composable
internal fun StrengthHeartIcon(model: Model, open: () -> Unit) {
    if (model.heart.monitor == null) return
    val signal = model.signal()
    val point = model.liftHeart?.points?.lastOrNull()
    val beat = remember { Animatable(1f) }
    LaunchedEffect(signal, point) {
        beat.snapTo(1f)
        if (signal == Signal.LIVE) {
            beat.animateTo(1.18f, tween(120))
            beat.animateTo(1f, tween(220))
        }
    }
    val connectingAlpha by animateFloatAsState(
        if (signal == Signal.CONNECTING && model.now / 1000 % 2 == 0L) .65f else 1f,
        animationSpec = tween(350), label = "connecting heart",
    )
    val label = stringResource(R.string.strength_heart_action, stringResource(signal.label))
    ActionIcon(
        if (signal == Signal.LIVE) filledHeart else outlineHeart, label, open,
        button = Modifier.size(48.dp),
        glyph = Modifier.size(22.dp).graphicsLayer {
            scaleX = if (signal == Signal.LIVE) beat.value else 1f
            scaleY = scaleX
            alpha = if (signal == Signal.CONNECTING) connectingAlpha else 1f
        },
        tint = when (signal) {
            Signal.LIVE -> EisenColors.Destructive
            Signal.CONNECTING -> EisenColors.Primary
            Signal.LOST -> EisenColors.MutedForeground
        },
    )
}

/** Rest gives live data space without competing with the set logger or the countdown. */
@Composable
internal fun RestHeartCard(model: Model, open: () -> Unit) {
    if (model.heart.monitor == null) return
    val signal = model.signal()
    val bpm = model.heart.bpm?.takeIf { signal == Signal.LIVE }
    val trace = model.liftHeart?.takeIf { bpm != null && it.points.isNotEmpty() }
    Surface(
        onClick = open,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        shape = MaterialTheme.shapes.medium,
        color = EisenColors.Card,
        contentColor = EisenColors.Foreground,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.strength_heart_title), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                Text(
                    bpm?.let { stringResource(R.string.strength_heart_bpm, it) } ?: stringResource(signal.label),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                )
            }
            if (trace != null && !largeText()) {
                Column(Modifier.weight(1f)) {
                    HeartTrend(trace, Modifier.fillMaxWidth().height(36.dp))
                    Text(stringResource(R.string.strength_heart_last_minute), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                }
            }
            androidx.compose.material3.Icon(Icons.ChevronRight, null, Modifier.size(18.dp), tint = EisenColors.MutedForeground)
        }
    }
}

@Composable
internal fun StrengthHeartSheet(model: Model, dispatch: (Msg) -> Unit, close: () -> Unit) {
    BackHandler(onBack = close)
    val signal = model.signal()
    val trace = model.liftHeart?.takeIf { it.points.isNotEmpty() }
    val bpm = model.heart.bpm?.takeIf { signal == Signal.LIVE }
    WorkoutSheet(stringResource(R.string.strength_heart_title), close) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(signal.label), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            Text(
                bpm?.let { stringResource(R.string.strength_heart_bpm, it) } ?: "—",
                style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
            )
            if (bpm != null) model.heart.zones?.let {
                Text(stringResource(R.string.strength_heart_zone, zone(bpm, it)), color = EisenColors.MutedForeground)
            }
        }
        if (signal != Signal.LIVE) {
            model.heart.status?.let { Text(it, color = EisenColors.MutedForeground) }
            if (model.heart.monitor != null) SecondaryButton(stringResource(R.string.shared_reconnect)) {
                dispatch(Msg.HeartRate.Reconnect)
            }
        }
        if (trace != null) {
            Text(stringResource(R.string.strength_heart_recent), fontWeight = FontWeight.Bold)
            HeartTrend(trace, Modifier.fillMaxWidth().height(100.dp))
            Text(stringResource(R.string.strength_heart_summary, trace.average, trace.peak), color = EisenColors.MutedForeground)
        } else {
            Text(stringResource(R.string.strength_heart_no_readings), color = EisenColors.MutedForeground)
        }
    }
}
