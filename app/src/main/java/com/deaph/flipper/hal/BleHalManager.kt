package com.deaph.flipper.hal

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context

data class BleDeviceEntry(
    val address: String,
    val name: String,
    val rssi: Int,
    val serviceUuids: List<String>,
    val isConnectable: Boolean,
    val lastSeenMs: Long
)

class BleHalManager(private val context: Context) {

    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = btManager?.adapter
    private val scanner: BluetoothLeScanner? get() = adapter?.bluetoothLeScanner

    private var activeCallback: ScanCallback? = null
    private var activeGatt: BluetoothGatt? = null

    @SuppressLint("MissingPermission")
    fun startScan(onDevice: (BleDeviceEntry) -> Unit, onError: (String) -> Unit): Boolean {
        val leScanner = scanner
        if (adapter?.isEnabled != true || leScanner == null) {
            onError("Bluetooth désactivé.")
            return false
        }
        stopScan()

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device
                val record = result.scanRecord
                val uuids = record?.serviceUuids?.map { it.uuid.toString() }.orEmpty()
                val name = record?.deviceName ?: safeDeviceName(device) ?: "Appareil BLE"
                onDevice(
                    BleDeviceEntry(
                        address = device.address,
                        name = name,
                        rssi = result.rssi,
                        serviceUuids = uuids,
                        isConnectable = result.isConnectable,
                        lastSeenMs = System.currentTimeMillis()
                    )
                )
            }

            override fun onScanFailed(errorCode: Int) {
                onError("Échec scan BLE ($errorCode)")
            }
        }

        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        return try {
            leScanner.startScan(null, settings, callback)
            activeCallback = callback
            true
        } catch (se: SecurityException) {
            onError("Permission Bluetooth requise.")
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        val cb = activeCallback ?: return
        runCatching { scanner?.stopScan(cb) }
        activeCallback = null
    }

    @SuppressLint("MissingPermission")
    fun inspectGattServices(address: String, onResult: (List<String>) -> Unit, onError: (String) -> Unit) {
        val device = runCatching { adapter?.getRemoteDevice(address) }.getOrNull()
        if (device == null) {
            onError("Adresse invalide : $address")
            return
        }
        closeGatt()
        try {
            activeGatt = device.connectGatt(
                context,
                false,
                object : BluetoothGattCallback() {
                    override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                        if (newState == BluetoothProfile.STATE_CONNECTED) gatt.discoverServices()
                        else if (newState == BluetoothProfile.STATE_DISCONNECTED && status != BluetoothGatt.GATT_SUCCESS) {
                            onError("Déconnexion ($status)")
                        }
                    }
                    override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                        if (status == BluetoothGatt.GATT_SUCCESS) {
                            val summary = gatt.services.map { svc ->
                                val chars = svc.characteristics.joinToString(", ") {
                                    it.uuid.toString().substring(4, 8).uppercase()
                                }
                                "SVC ${svc.uuid.toString().substring(4, 8).uppercase()} -> [$chars]"
                            }
                            onResult(summary.ifEmpty { listOf("Aucun service GATT") })
                        } else onError("Échec découverte ($status)")
                        closeGatt()
                    }
                },
                BluetoothDevice.TRANSPORT_LE
            )
        } catch (_: SecurityException) {
            onError("Permission BLUETOOTH_CONNECT requise.")
        }
    }

    @SuppressLint("MissingPermission")
    fun closeGatt() {
        runCatching { activeGatt?.disconnect(); activeGatt?.close() }
        activeGatt = null
    }

    @SuppressLint("MissingPermission")
    private fun safeDeviceName(device: BluetoothDevice): String? = try { device.name } catch (_: SecurityException) { null }
}
