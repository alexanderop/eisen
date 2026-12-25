package io.github.alexanderop.eisen.feature.share.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.Recap
import io.github.alexanderop.eisen.app.elm.forSharing
import io.github.alexanderop.eisen.app.elm.recapMarkdown
import io.github.alexanderop.eisen.app.elm.recapTime
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.ActionIcon
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.LocalAccent
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareRecapSheet(source: Recap, picker: @Composable () -> Unit, onDismiss: () -> Unit) {
    var weight by rememberSaveable { mutableStateOf(true) }
    var nutrition by rememberSaveable { mutableStateOf(true) }
    val report = remember(source, weight, nutrition) { source.forSharing(weight, nutrition) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = LocalAccent.current
    var failure by remember(report) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    fun send(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        failure = false
        scope.launch {
            failure = runCatching { action() }.isFailure
            busy = false
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberFullSheetState()) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.shared_share_recap), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                ActionIcon(Icons.Close, stringResource(R.string.shared_close), onClick = onDismiss)
            }
            Column(Modifier.padding(horizontal = 16.dp)) { picker() }
            val inset = Modifier.padding(horizontal = 16.dp)
            if (source.measured.isNotEmpty() || source.food != null) {
                FlowRow(inset, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (source.measured.isNotEmpty()) {
                        FilterChip(selected = weight, onClick = { weight = !weight }, enabled = !busy,
                            modifier = Modifier.heightIn(min = 48.dp), label = { Text(if (weight) "✓ Weight" else stringResource(R.string.ui_include_weight)) })
                    }
                    if (source.food != null) {
                        FilterChip(selected = nutrition, onClick = { nutrition = !nutrition }, enabled = !busy,
                            modifier = Modifier.heightIn(min = 48.dp), label = { Text(if (nutrition) "✓ Nutrition" else stringResource(R.string.ui_include_nutrition)) })
                    }
                }
            }
            if (report.empty) {
                Text(if (source.empty) stringResource(R.string.ui_nothing_logged_in_this_period_try_an_earlier_date_or_a_longer_ran)
                    else "Choose what to include in your recap.", inset)
                return@Column
            }
            var picture by remember(report, accent) { mutableStateOf<Picture?>(null) }
            LaunchedEffect(report, accent) {
                picture = withContext(Dispatchers.Default) {
                    runCatching { Picture.Ready(drawRecapImage(report, accent)) }.getOrElse { Picture.Failed }
                }
            }
            val description = listOfNotNull(counted(report.sessions, "session"), recapTime(report.seconds),
                report.change?.let { "Weight change $it" })
            Text(description.joinToString(" · "), inset.align(Alignment.CenterHorizontally),
                color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            val imageLabel = buildList {
                add(report.range.title)
                addAll(report.summary)
                addAll(listOfNotNull(report.lifting, report.distance, report.food))
                report.sports.forEach { (name, seconds) -> add("$name ${recapTime(seconds)}") }
                report.rows.forEach { row ->
                    add(listOfNotNull(row.label, row.weight, row.change, counted(row.sessions, "session"),
                        recapTime(row.seconds)).joinToString(" "))
                }
            }
            Preview(picture, imageLabel.joinToString(", "), inset.align(Alignment.CenterHorizontally))
            val title = "Eisen · ${report.range.title}"
            val stem = report.range.fileStem
            val ready = picture as? Picture.Ready
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                if (failure) Text(stringResource(R.string.shared_couldn_t_share_this_file_try_again), inset)
                val status = when (picture) {
                    null -> "Preparing image…"
                    Picture.Failed -> "Couldn’t draw the image"
                    is Picture.Ready -> "PNG · See preview above"
                }
                ShareRow(ImageIcon, "Share image", status, enabled = ready != null && !busy) {
                    if (ready != null) send { shareFile(context, "$stem.png", title, "image/png") { ready.bitmap.writePng(it) } }
                }
                ShareRow(TextIcon, "Share Markdown", "Daily breakdown · .md", enabled = !busy) {
                    send { shareFile(context, "$stem.md", title, "text/markdown") { it.writeText(recapMarkdown(report)) } }
                }
            }
        }
    }
}
