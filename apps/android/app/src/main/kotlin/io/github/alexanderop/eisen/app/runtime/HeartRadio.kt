package io.github.alexanderop.eisen.app.runtime

import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.BLUETOOTH_SCAN
import android.annotation.SuppressLint
import android.app.*
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import androidx.core.content.edit
import io.github.alexanderop.eisen.MainActivity
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.elm.Msg.HeartRate
import io.github.alexanderop.eisen.core.heartBpm
import java.util.UUID

private fun assigned(id: String) = UUID.fromString("0000$id-0000-1000-8000-00805f9b34fb")
private val serviceId = assigned("180d")
private val measurement = assigned("2a37")
private val configuration = assigned("2902")
private const val PERMISSION = "Allow Nearby devices in Android settings."

/** The address belongs to this phone, never to the user's portable workout backup. */
@SuppressLint("MissingPermission") // Checked before each operation. Revocation can race a callback.
internal class HeartRadio(private val app: Context, private val send: (Msg) -> Unit) {
    private val prefs = app.getSharedPreferences("heart-monitor", Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())
    private val adapter get() = app.getSystemService(BluetoothManager::class.java)?.adapter
    private var scan: ScanCallback? = null
    private var selected: Monitor? = null
    private var gatt: BluetoothGatt? = null
    private val service = Intent(app, HeartService::class.java)
    private var started = false
    private val timeout = Runnable { retry() }
    private val reconnect = Runnable { connect() }
    private val scanEnd = Runnable {
        stopScan()
        send(HeartRate.Status(null))
    }

    fun saved() = Heart(
        monitor = prefs.getString("address", null)?.let { Monitor(it, prefs.getString("name", null) ?: "Heart monitor") },
        maximum = prefs.getInt("maximum", 0).takeIf { it in 100..250 },
    )
    private var previous = saved()

    fun sync(model: Model) {
        val h = model.heart
        if (previous.monitor != h.monitor || previous.maximum != h.maximum) prefs.edit {
            putString("address", h.monitor?.address)
            putString("name", h.monitor?.name)
            putInt("maximum", h.maximum ?: 0)
        }
        val foreground = model.visible && !wasVisible
        wasVisible = model.visible
        previous = h
        if (!h.scanning) stopScan() else if (scan == null) search()
        val wanted = h.monitor.takeIf { model.recordHeart }
        if (selected == wanted && !(foreground && wanted != null && !started)) return
        disconnect()
        selected = wanted
        if (wanted != null) connect()
    }
    private var wasVisible = false

    private fun search() {
        if (app.checkSelfPermission(BLUETOOTH_SCAN) != PERMISSION_GRANTED || !allowed()) {
            send(HeartRate.Status(PERMISSION))
            return
        }
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (scan !== this) return
                val address = result.device.address
                val name = result.scanRecord?.deviceName?.take(48) ?: "Heart monitor"
                send(HeartRate.Found(Monitor(address, name)))
            }
            override fun onScanFailed(errorCode: Int) {
                if (scan === this) send(HeartRate.Status("Scan failed. Try again."))
            }
        }
        scan = callback
        try {
            val scanner = adapter?.bluetoothLeScanner
            if (scanner == null) {
                send(HeartRate.Status("Turn on Bluetooth and try again."))
                return
            }
            val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(serviceId)).build()
            scanner.startScan(listOf(filter), ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), callback)
            handler.postDelayed(scanEnd, 12000)
        } catch (_: RuntimeException) {
            send(HeartRate.Status("Check Bluetooth and Nearby devices."))
        }
    }

    private fun stopScan() {
        val old = scan ?: return
        scan = null
        handler.removeCallbacks(scanEnd)
        runCatching { adapter?.bluetoothLeScanner?.stopScan(old) }
    }

    private fun allowed() = app.checkSelfPermission(BLUETOOTH_CONNECT) == PERMISSION_GRANTED

    private fun connect() {
        val device = selected ?: return
        if (!allowed()) {
            send(HeartRate.Status(PERMISSION))
            return
        }
        try {
            if (!started) {
                app.startForegroundService(service)
                started = true
            }
            val radio = adapter
            if (radio == null || !radio.isEnabled) return retry("Turn on Bluetooth")
            send(HeartRate.Status("Connecting…"))
            gatt = radio.getRemoteDevice(device.address).connectGatt(app, false, callbacks, BluetoothDevice.TRANSPORT_LE)
            handler.postDelayed(timeout, 15000)
        } catch (_: RuntimeException) {
            retry("Monitor unavailable")
        }
    }

    private fun closeGatt() {
        handler.removeCallbacks(timeout)
        handler.removeCallbacks(reconnect)
        val old = gatt
        gatt = null
        runCatching { old?.close() }
    }

    private fun retry(reason: String = "Signal lost") {
        closeGatt()
        if (selected == null) return
        send(HeartRate.Status("$reason · Retrying…"))
        handler.postDelayed(reconnect, 4000)
    }

    private fun disconnect() {
        selected = null
        closeGatt()
        if (started) app.stopService(service)
        started = false
    }

    fun close() {
        stopScan()
        disconnect()
    }

    // Serialize callbacks with workout actions. A callback from a replaced connection is inert.
    private fun current(client: BluetoothGatt, action: () -> Unit) {
        handler.post {
            if (client === gatt) {
                try { action() } catch (_: RuntimeException) { retry() }
            }
        }
    }

    private val callbacks = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(client: BluetoothGatt, status: Int, newState: Int) = current(client) {
            if (status != BluetoothGatt.GATT_SUCCESS || newState != BluetoothProfile.STATE_CONNECTED || !client.discoverServices()) retry()
        }

        override fun onServicesDiscovered(client: BluetoothGatt, status: Int) = current(client) {
            val value = client.getService(serviceId)?.getCharacteristic(measurement)
            val descriptor = value?.getDescriptor(configuration)
            if (status != BluetoothGatt.GATT_SUCCESS || value == null || descriptor == null ||
                !client.setCharacteristicNotification(value, true) ||
                client.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) != BluetoothStatusCodes.SUCCESS
            ) retry("Cannot read monitor")
        }

        override fun onDescriptorWrite(client: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) = current(client) {
            if (status != BluetoothGatt.GATT_SUCCESS) retry()
        }

        override fun onCharacteristicChanged(client: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) = current(client) {
            if (characteristic.uuid != measurement) return@current
            handler.removeCallbacks(timeout)
            handler.postDelayed(timeout, 6000)
            val bpm = heartBpm(value)
            send(if (bpm == null) HeartRate.Status("Check sensor contact") else HeartRate.Reading(bpm))
        }
    }
}

class HeartService : Service() {
    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channel = "heart-monitor"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, "Heart rate", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notice = Notification.Builder(this, channel).setSmallIcon(R.drawable.ic_stat_eisen)
            .setContentTitle("Workout heart rate").setContentText("Monitoring during training")
            .setOngoing(true).setContentIntent(open).build()
        try {
            startForeground(7814, notice)
            if (!Eisen.model.recordHeart || Eisen.model.heart.monitor == null) stopSelf()
        } catch (_: RuntimeException) {
            stopSelf()
        }
        return START_NOT_STICKY
    }
}
