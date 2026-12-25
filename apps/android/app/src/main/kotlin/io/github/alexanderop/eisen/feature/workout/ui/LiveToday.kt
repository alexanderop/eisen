package io.github.alexanderop.eisen.feature.workout.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

/** A second view of the same running clock. Entering Today never pauses or schedules audio. */
@Composable
internal fun LiveToday(model: Model, live: LiveTraining, dispatch: (Msg) -> Unit, header: @Composable () -> Unit) {
    var queue by rememberSaveable(live.index) { mutableStateOf<QueueSheet?>(null) }
    val elapsed = live.elapsed(model.now)
    val over = live.over(model.now)
    val paused = live.pausedAt != null
    val guide = remember(live.startedAt, live.index, live.voice, live.seed) { LiveGuide(model, live) }
    val phase = if (live.countsUp || over) null else guide.phase(elapsed)
    val color = if (phase?.label?.startsWith("Rest") == true) EisenColors.Rest else EisenColors.Primary
    val seconds = if (live.countsUp) elapsed / 1000 else (live.limit - elapsed + 999) / 1000
    val trained = live.done.sumOf { it.durationSeconds } + (elapsed / 1000).toInt()
    val next = live.plan.getOrNull(live.index + 1)?.takeUnless { live.last(model.now) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val page = maxHeight.coerceAtMost(780.dp)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = page).padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            header()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(when { over -> "Activity complete"; paused -> stringResource(R.string.shared_paused); else -> stringResource(R.string.shared_in_progress) },
                    Modifier.weight(1f), color = color, fontWeight = FontWeight.Bold)
                Text(formatClock(trained), fontWeight = FontWeight.Bold)
            }
            ProgressTrack((live.index + elapsed.toFloat() / live.limit) / live.plan.size, color, Modifier.fillMaxWidth(), animate = false)
            Spacer(Modifier.height(6.dp))
            ProgressRing(phase?.progress?.let { 1f - it } ?: (1f - elapsed.toFloat() / live.limit),
                color, 212.dp, 6.dp, animate = false) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    SessionArt(listOf(live.current.sport), Modifier.size(66.dp))
                    Text(formatClock(phase?.left ?: seconds.toInt()), Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                        autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 48.sp),
                        maxLines = 1, fontWeight = FontWeight.ExtraBold)
                    Text(if (over) stringResource(R.string.shared_done) else phase?.label?.substringBefore(" · ") ?: live.mode.label,
                        color = color, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Text(sportLabel(live.current.sport), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text(phase?.detail ?: phase?.label?.substringAfter(" · ", "")?.takeIf { it.isNotBlank() }
                ?: "Activity ${live.index + 1} of ${live.plan.size}", color = EisenColors.MutedForeground)
            next?.let { Text("Up next · ${it.sport} · ${activityDuration(it.durationSeconds)}", color = color) }
            Button(onClick = { dispatch(Msg.Live.Return) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(if (paused && !over) stringResource(R.string.shared_resume_session) else stringResource(R.string.ui_return_to_session), fontWeight = FontWeight.Bold)
            }
            if (roomForActivity(live, model.now) >= 60) TextButton(onClick = { queue = QueueSheet.ADD }) {
                Icon(Icons.Plus, null)
                Text(stringResource(R.string.shared_add_activity))
            }
        }
    }
    queue?.let { SessionQueue(it, live, model, dispatch) { value -> queue = value } }
}
