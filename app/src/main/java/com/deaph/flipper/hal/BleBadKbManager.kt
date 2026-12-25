package com.deaph.flipper.hal

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.deaph.flipper.badusb.HidSink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors

data class PairedBtHost(
    val name: String,
    val address: String
)

data class BadKbConnectionState(
    val bluetoothEnabled: Boolean = false,
    val hasPermission: Boolean = false,
    val appRegistered: Boolean = false,
    val connectedHostName: String? = null,
    val connectedHostAddress: String? = null,
    val pairedHosts: List<PairedBtHost> = emptyList(),
    val statusText: String = "Non connecté"
) {
    val isConnected: Boolean get() = connectedHostAddress != null
}

class BleBadKbManager(private val context: Context) {

    companion object {
        const val REPORT_ID_KEYBOARD = 1
        const val REPORT_ID_MOUSE = 2
        const val REPORT_ID_CONSUMER = 3

        private val HID_REPORT_DESC = byteArrayOf(
            // Keyboard
            0x05, 0x01, 0x09, 0x06, 0xA1.toByte(), 0x01,
            0x85.toByte(), 0x01,
            0x05, 0x07, 0x19, 0xE0.toByte(), 0x29, 0xE7.toByte(),
            0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95.toByte(), 0x08, 0x81.toByte(), 0x02,
            0x95.toByte(), 0x01, 0x75, 0x08, 0x81.toByte(), 0x01,
            0x95.toByte(), 0x06, 0x75, 0x08, 0x15, 0x00, 0x26, 0xFF.toByte(), 0x00,
            0x19, 0x00, 0x2A, 0xFF.toByte(), 0x00, 0x81.toByte(), 0x00,
            0xC0.toByte(),
            // Mouse
            0x05, 0x01, 0x09, 0x02, 0xA1.toByte(), 0x01, 0x09, 0x01, 0xA1.toByte(), 0x00,
            0x85.toByte(), 0x02,
            0x05, 0x09, 0x19, 0x01, 0x29, 0x03, 0x15, 0x00, 0x25, 0x01, 0x95.toByte(), 0x03, 0x75, 0x01, 0x81.toByte(), 0x02,
            0x95.toByte(), 0x01, 0x75, 0x05, 0x81.toByte(), 0x01,
            0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x38,
            0x15, 0x81.toByte(), 0x25, 0x7F, 0x75, 0x08, 0x95.toByte(), 0x03, 0x81.toByte(), 0x06,
            0xC0.toByte(), 0xC0.toByte(),
            // Consumer Control
            0x05, 0x0C, 0x09, 0x01, 0xA1.toByte(), 0x01,
            0x85.toByte(), 0x03,
            0x15, 0x00, 0x26, 0xFF.toByte(), 0x03, 0x19, 0x00, 0x2A, 0xFF.toByte(), 0x03,
            0x75, 0x10, 0x95.toByte(), 0x01, 0x81.toByte(), 0x00,
            0xC0.toByte()
        )
    }

    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = btManager?.adapter
    private val executor = Executors.newSingleThreadExecutor()

    private var hidDevice: BluetoothHidDevice? = null
    private var connectedDevice: BluetoothDevice? = null
    private var activeButtonsMask: Int = 0

    private val _state = MutableStateFlow(BadKbConnectionState())
    val state: StateFlow<BadKbConnectionState> = _state.asStateFlow()

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        @SuppressLint("MissingPermission")
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            _state.update {
                it.copy(
                    appRegistered = registered,
                    statusText = when {
                        registered && it.isConnected -> "Connecté à ${it.connectedHostName}"
                        registered -> "Prêt : associe un PC en Bluetooth"
                        else -> "Clavier HID arrêté"
                    }
                )
            }
            if (registered && pluggedDevice != null) {
                connectedDevice = pluggedDevice
                val name = safeName(pluggedDevice)
                _state.update {
                    it.copy(
                        connectedHostName = name,
                        connectedHostAddress = pluggedDevice.address,
                        statusText = "Connecté à $name"
                    )
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChanged(device: BluetoothDevice?, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedDevice = device
                    val name = device?.let { safeName(it) } ?: "Hôte Bluetooth"
                    _state.update {
                        it.copy(
                            connectedHostName = name,
                            connectedHostAddress = device?.address,
                            statusText = "Connecté à $name"
                        )
                    }
                }
                BluetoothProfile.STATE_CONNECTING -> {
                    _state.update { it.copy(statusText = "Connexion...") }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (connectedDevice?.address == device?.address) connectedDevice = null
                    _state.update {
                        it.copy(
                            connectedHostName = null,
                            connectedHostAddress = null,
                            statusText = if (it.appRegistered) "Déconnecté" else "Hors ligne"
                        )
                    }
                }
            }
        }
    }

    private val serviceListener = object : BluetoothProfile.ServiceListener {
        @SuppressLint("MissingPermission")
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            val hid = proxy as? BluetoothHidDevice ?: return
            hidDevice = hid
            if (!hasConnectPermission()) return

            val sdp = BluetoothHidDeviceAppSdpSettings(
                "DEAPH-Flipper",
                "DEAPH-Flipper HID Keyboard & Mouse",
                "DEAPH-Flipper",
                BluetoothHidDevice.SUBCLASS1_COMBO,
                HID_REPORT_DESC
            )
            runCatching {
                hid.registerApp(sdp, null, null, executor, hidCallback)
            }.onFailure { err ->
                _state.update { it.copy(statusText = "Erreur HID: ${err.message}") }
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = null
                connectedDevice = null
                _state.update {
                    it.copy(
                        appRegistered = false,
                        connectedHostName = null,
                        connectedHostAddress = null,
                        statusText = "Service HID déconnecté"
                    )
                }
            }
        }
    }

    fun hasConnectPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
    } else true

    @SuppressLint("MissingPermission")
    fun refreshStatus() {
        val btOn = adapter?.isEnabled == true
        val perm = hasConnectPermission()
        val paired = if (btOn && perm) {
            adapter?.bondedDevices
                ?.map { PairedBtHost(safeName(it), it.address) }
                ?.sortedBy { it.name.lowercase() }
                .orEmpty()
        } else emptyList()

        _state.update { current ->
            val status = when {
                !perm -> "Autorisation Bluetooth requise"
                !btOn -> "Active le Bluetooth"
                current.isConnected -> "Connecté à ${current.connectedHostName}"
                current.appRegistered -> "Prêt : choisis un appareil"
                else -> "Initialisation HID..."
            }
            current.copy(bluetoothEnabled = btOn, hasPermission = perm, pairedHosts = paired, statusText = status)
        }

        if (btOn && perm && hidDevice == null) {
            runCatching { adapter?.getProfileProxy(context, serviceListener, BluetoothProfile.HID_DEVICE) }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectHost(address: String): Boolean {
        val hid = hidDevice ?: return false
        if (!hasConnectPermission()) return false
        val device = adapter?.bondedDevices?.firstOrNull { it.address == address } ?: return false
        _state.update { it.copy(statusText = "Connexion à ${safeName(device)}...") }
        return runCatching { hid.connect(device) }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun disconnectHost() {
        val hid = hidDevice ?: return
        val dev = connectedDevice ?: return
        if (!hasConnectPermission()) return
        runCatching { releaseAll(); hid.disconnect(dev) }
    }

    @SuppressLint("MissingPermission")
    fun sendKeyboardReport(modifierMask: Int, keycodes: IntArray): Boolean {
        val hid = hidDevice ?: return false
        val dev = connectedDevice ?: return false
        if (!hasConnectPermission()) return false
        val report = ByteArray(8)
        report[0] = (modifierMask and 0xFF).toByte()
        for (i in 0 until minOf(6, keycodes.size)) {
            report[2 + i] = (keycodes[i] and 0xFF).toByte()
        }
        return runCatching { hid.sendReport(dev, REPORT_ID_KEYBOARD, report) }.getOrDefault(false)
    }

    fun tapKey(modifierMask: Int, keycode: Int) {
        sendKeyboardReport(modifierMask, if (keycode == 0) intArrayOf() else intArrayOf(keycode))
        runCatching { Thread.sleep(14) }
        sendKeyboardReport(0, intArrayOf())
    }

    fun tapConsumer(usage: Int) {
        sendConsumerReport(usage)
        runCatching { Thread.sleep(16) }
        sendConsumerReport(0)
    }

    fun clickMouse(buttonMask: Int) {
        mousePress(buttonMask)
        runCatching { Thread.sleep(28) }
        mouseRelease(buttonMask)
    }

    fun releaseAll(): Boolean {
        activeButtonsMask = 0
        sendMouseReport(0, 0, 0, 0)
        sendConsumerReport(0)
        return sendKeyboardReport(0, intArrayOf())
    }

    @SuppressLint("MissingPermission")
    fun sendMouseReport(buttons: Int, dx: Int, dy: Int, wheel: Int): Boolean {
        val hid = hidDevice ?: return false
        val dev = connectedDevice ?: return false
        if (!hasConnectPermission()) return false
        activeButtonsMask = buttons and 0x07
        val report = byteArrayOf(
            activeButtonsMask.toByte(),
            dx.coerceIn(-127, 127).toByte(),
            dy.coerceIn(-127, 127).toByte(),
            wheel.coerceIn(-127, 127).toByte()
        )
        return runCatching { hid.sendReport(dev, REPORT_ID_MOUSE, report) }.getOrDefault(false)
    }

    fun mousePress(buttonMask: Int): Boolean = sendMouseReport(activeButtonsMask or buttonMask, 0, 0, 0)
    fun mouseRelease(buttonMask: Int): Boolean = sendMouseReport(activeButtonsMask and buttonMask.inv(), 0, 0, 0)

    @SuppressLint("MissingPermission")
    fun sendConsumerReport(usage: Int): Boolean {
        val hid = hidDevice ?: return false
        val dev = connectedDevice ?: return false
        if (!hasConnectPermission()) return false
        val report = byteArrayOf((usage and 0xFF).toByte(), ((usage shr 8) and 0xFF).toByte())
        return runCatching { hid.sendReport(dev, REPORT_ID_CONSUMER, report) }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun shutdown() {
        val hid = hidDevice ?: return
        runCatching {
            releaseAll()
            if (hasConnectPermission()) hid.unregisterApp()
            adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid)
        }
        hidDevice = null
        connectedDevice = null
        executor.shutdownNow()
    }

    fun createHidSink(): HidSink = object : HidSink {
        private var heldMods = 0
        private val heldKeys = mutableListOf<Int>()

        override fun isConnected(): Boolean = state.value.isConnected
        override fun pressKey(modifierMask: Int, keycode: Int) {
            val combinedMods = heldMods or modifierMask
            val keys = (heldKeys + if (keycode != 0) listOf(keycode) else emptyList()).distinct().take(6).toIntArray()
            sendKeyboardReport(combinedMods, keys)
            runCatching { Thread.sleep(10) }
            sendKeyboardReport(heldMods, heldKeys.take(6).toIntArray())
        }
        override fun holdKey(modifierMask: Int, keycode: Int) {
            heldMods = heldMods or modifierMask
            if (keycode != 0 && keycode !in heldKeys && heldKeys.size < 6) heldKeys.add(keycode)
            sendKeyboardReport(heldMods, heldKeys.toIntArray())
        }
        override fun releaseKey(modifierMask: Int, keycode: Int) {
            heldMods = heldMods and modifierMask.inv()
            if (keycode != 0) heldKeys.remove(keycode)
            sendKeyboardReport(heldMods, heldKeys.toIntArray())
        }
        override fun releaseAll() {
            heldMods = 0
            heldKeys.clear()
            this@BleBadKbManager.releaseAll()
        }
        override fun pressMouse(buttonMask: Int) { mousePress(buttonMask) }
        override fun releaseMouse(buttonMask: Int) { mouseRelease(buttonMask) }
        override fun moveMouse(dx: Int, dy: Int) { sendMouseReport(activeButtonsMask, dx, dy, 0) }
        override fun scrollMouse(delta: Int) { sendMouseReport(activeButtonsMask, 0, 0, delta) }
        override fun pressMedia(usage: Int) { tapConsumer(usage) }
    }

    @SuppressLint("MissingPermission")
    private fun safeName(device: BluetoothDevice): String = try {
        device.name ?: device.address
    } catch (_: SecurityException) {
        device.address
    }
}
