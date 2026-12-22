package io.github.alexanderop.eisen.feature.settings.ui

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
        onDispose { if (latest.scanning) dispatch(HeartRate.Select(null)) }
    }
    Section {
        val monitor = heart.monitor
        if (monitor == null) {
            Text("Wear your strap or turn on heart rate broadcasting on your watch.")
            Text("Choose a Bluetooth monitor to automatically record heart rate during workouts and timers. Readings are saved in History and included in backups.")
            Button(onClick = { permissions.launch(arrayOf(BLUETOOTH_SCAN, BLUETOOTH_CONNECT)) }, enabled = !heart.scanning) {
                Text("Find monitor")
            }
            heart.nearby.forEach { device ->
                TextButton(onClick = { dispatch(HeartRate.Select(device)) }) {
                    Text("${device.name} · ${device.address.takeLast(5)}")
                }
            }
        } else {
            Text("${monitor.name} · ${monitor.address.takeLast(5)}")
            Text("Connects when training starts. Forgetting the monitor keeps past recordings.")
            TextButton(onClick = { dispatch(HeartRate.Select(null)) }) { Text("Forget monitor") }
        }
        heart.status?.let { Text(it) }
    }
    Section("Heart rate zones") {
        val maximum = heart.maximum
        if (maximum == null) {
            Text("Optional. Set your maximum heart rate to see zones from your next recording.")
            TextButton(onClick = { dispatch(HeartRate.Maximum(180)) }) { Text("Enable zones at 180 bpm") }
        } else {
            Text("Maximum heart rate · bpm")
            IntStepper(maximum, { dispatch(HeartRate.Maximum(it)) }, "Maximum heart rate", min = 100, max = 250)
            Text("Zones 2, 3, 4 and 5 begin at 60%, 70%, 80% and 90% of maximum. Lower readings are Zone 1.")
            TextButton(onClick = { dispatch(HeartRate.Maximum(null)) }) { Text("Turn off zones") }
        }
    }
}
