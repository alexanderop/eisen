package io.github.alexanderop.eisen.feature.settings.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.BLUETOOTH_SCAN
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import io.github.alexanderop.eisen.app.elm.Heart
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Msg.HeartRate
import io.github.alexanderop.eisen.core.ui.IntStepper

@Composable
internal fun HeartSettings(heart: Heart, dispatch: (Msg) -> Unit) {
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        dispatch(if (it[BLUETOOTH_CONNECT] == true && it[BLUETOOTH_SCAN] == true) HeartRate.Scan
            else HeartRate.Status("Allow Nearby devices in Android settings. You can still train without a monitor."))
    }
    val latest by rememberUpdatedState(heart)
    DisposableEffect(Unit) {
        dispatch(HeartRate.Preview(true))
        onDispose {
            if (latest.scanning) dispatch(HeartRate.Select(null))
            dispatch(HeartRate.Preview(false))
        }
    }
    Section {
        val monitor = heart.monitor
        if (monitor == null) {
            Text(stringResource(R.string.ui_wear_your_strap_or_turn_on_heart_rate_broadcasting_on_your_watch))
            Text(stringResource(R.string.ui_choose_a_bluetooth_monitor_to_automatically_record_heart_rate_dur))
            Button(onClick = { permissions.launch(arrayOf(BLUETOOTH_SCAN, BLUETOOTH_CONNECT)) }, enabled = !heart.scanning) {
                Text(stringResource(R.string.ui_find_monitor))
            }
            heart.nearby.forEach { device ->
                TextButton(onClick = { dispatch(HeartRate.Select(device)) }) {
                    Text("${device.name} · ${device.address.takeLast(5)}")
                }
            }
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
        if (monitor == null) heart.status?.let { Text(it) }
    }
    if (heart.events.isNotEmpty()) Section(stringResource(R.string.ui_connection_details)) {
        heart.trainingFailure?.takeIf { it != heart.lastFailure }?.let { Text("Last training issue · $it") }
        heart.lastFailure?.let { Text("Last issue · $it") }
        Text(stringResource(R.string.ui_the_report_includes_recent_bluetooth_steps_and_errors_it_leaves_o))
        TextButton(onClick = { dispatch(HeartRate.CopyDiagnostics) }) { Text(stringResource(R.string.ui_copy_diagnostics)) }
    }
    Section(stringResource(R.string.ui_heart_rate_zones)) {
        val maximum = heart.maximum
        if (maximum == null) {
            Text(stringResource(R.string.ui_optional_set_your_maximum_heart_rate_to_see_zones_from_your_next))
            TextButton(onClick = { dispatch(HeartRate.Maximum(180)) }) { Text(stringResource(R.string.ui_enable_zones_at_180_bpm)) }
        } else {
            Text(stringResource(R.string.ui_maximum_heart_rate_bpm))
            IntStepper(maximum, { dispatch(HeartRate.Maximum(it)) }, "Maximum heart rate", min = 100, max = 250)
            Text(stringResource(R.string.ui_zones_2_3_4_and_5_begin_at_60_70_80_and_90_of_maximum_lower_readi))
            TextButton(onClick = { dispatch(HeartRate.Maximum(null)) }) { Text(stringResource(R.string.ui_turn_off_zones)) }
        }
    }
}
