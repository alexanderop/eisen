package io.github.alexanderop.eisen.feature.settings.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.*
import androidx.compose.runtime.*
import io.github.alexanderop.eisen.app.elm.Heart
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Msg.HeartRate
import io.github.alexanderop.eisen.feature.timer.ui.MonitorPicker
import io.github.alexanderop.eisen.feature.timer.ui.ZoneSetup

@Composable
internal fun HeartSettings(heart: Heart, dispatch: (Msg) -> Unit) {
    DisposableEffect(Unit) {
        dispatch(HeartRate.Preview(true))
        onDispose {
            dispatch(HeartRate.Preview(false))
        }
    }
    Section {
        val monitor = heart.monitor
        if (monitor == null) {
            MonitorPicker(heart, dispatch)
        } else {
            Text("${monitor.name} · ${monitor.address.takeLast(5)}")
            Text(heart.bpm?.let { "Connected · $it bpm" } ?: heart.status ?: "Connecting…",
                style = MaterialTheme.typography.titleLarge)
            if (heart.bpm == null) {
                Text(stringResource(R.string.ui_wear_the_sensor_snugly_keep_it_nearby_and_close_other_apps_using))
                TextButton(onClick = { dispatch(HeartRate.Reconnect) }) { Text(stringResource(R.string.shared_reconnect)) }
            }
            Text(stringResource(R.string.ui_eisen_checks_the_signal_here_and_reconnects_when_training_starts))
            TextButton(onClick = { dispatch(HeartRate.Select(null)) }) { Text(stringResource(R.string.ui_forget_monitor)) }
        }
    }
    if (heart.events.isNotEmpty()) Section(stringResource(R.string.ui_connection_details)) {
        heart.trainingFailure?.takeIf { it != heart.lastFailure }?.let { Text("Last training issue · $it") }
        heart.lastFailure?.let { Text("Last issue · $it") }
        Text(stringResource(R.string.ui_the_report_includes_recent_bluetooth_steps_and_errors_it_leaves_o))
        TextButton(onClick = { dispatch(HeartRate.CopyDiagnostics) }) { Text(stringResource(R.string.ui_copy_diagnostics)) }
    }
    Section(stringResource(R.string.ui_heart_rate_zones)) { ZoneSetup(heart, dispatch) }
}
