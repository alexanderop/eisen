package io.github.alexanderop.eisen.feature.timer.ui

import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.BLUETOOTH_SCAN
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.Heart
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Msg.HeartRate
import io.github.alexanderop.eisen.core.suggestedMaximum
import io.github.alexanderop.eisen.core.ui.IntStepper
import io.github.alexanderop.eisen.core.ui.LabeledControl

/** Finds a heart rate monitor and selects it, for Settings and for a timer's setup. Leaving it stops the search. */
@Composable
fun MonitorPicker(heart: Heart, dispatch: (Msg) -> Unit) {
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        dispatch(if (it[BLUETOOTH_CONNECT] == true && it[BLUETOOTH_SCAN] == true) HeartRate.Scan
            else HeartRate.Status("Allow Nearby devices in Android settings. You can still train without a monitor."))
    }
    val latest by rememberUpdatedState(heart)
    DisposableEffect(Unit) {
        onDispose { if (latest.scanning && latest.monitor == null) dispatch(HeartRate.Select(null)) }
    }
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
    heart.status?.let { Text(it) }
}

/**
 * The maximum heart rate and where each zone begins, for Settings and for a timer's goal. The age suggests a maximum and
 * is not kept. The maximum suggests the zones, and each start can be moved between its neighbours.
 */
@Composable
fun ZoneSetup(heart: Heart, dispatch: (Msg) -> Unit) {
    val maximum = heart.maximum
    val zones = heart.zones
    if (maximum == null || zones == null) {
        var age by rememberSaveable { mutableIntStateOf(30) }
        val label = stringResource(R.string.heart_goal_age)
        val suggested = suggestedMaximum(age)
        Text(stringResource(R.string.heart_goal_age_hint))
        LabeledControl(label) { IntStepper(age, { age = it }, label, min = 14, max = 99) }
        TextButton(onClick = { dispatch(HeartRate.Maximum(suggested)) }) { Text(stringResource(R.string.heart_goal_use_maximum, suggested)) }
        return
    }
    val label = stringResource(R.string.ui_maximum_heart_rate_bpm)
    LabeledControl(label) { IntStepper(maximum, { dispatch(HeartRate.Maximum(it)) }, label, min = 100, max = 250) }
    zones.forEachIndexed { index, start ->
        val name = stringResource(R.string.heart_goal_zone_from, index + 2)
        LabeledControl(name) {
            IntStepper(
                start, { value -> dispatch(HeartRate.Zones(zones.mapIndexed { at, old -> if (at == index) value else old })) }, name,
                min = zones.getOrNull(index - 1)?.plus(1) ?: 41, max = zones.getOrNull(index + 1)?.minus(1) ?: maximum,
            )
        }
    }
    if (heart.ownZones == null) Text(stringResource(R.string.ui_zones_2_3_4_and_5_begin_at_60_70_80_and_90_of_maximum_lower_readi))
    else TextButton(onClick = { dispatch(HeartRate.Zones(null)) }) { Text(stringResource(R.string.heart_goal_suggested_zones)) }
    TextButton(onClick = { dispatch(HeartRate.Maximum(null)) }) { Text(stringResource(R.string.ui_turn_off_zones)) }
}
