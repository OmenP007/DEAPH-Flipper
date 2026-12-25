package com.deaph.flipper.hal

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.ConsumerIrManager
import android.hardware.usb.UsbManager
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.os.Build

data class HardwareCapability(
    val id: String,
    val title: String,
    val supported: Boolean,
    val enabled: Boolean,
    val detail: String,
    val statusBadge: String
)

data class DeviceHardwareReport(
    val model: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdkInt: Int,
    val abis: List<String>,
    val batteryPercent: Int,
    val batteryTempC: Float,
    val hasIrEmitter: Boolean,
    val linuxTerminalInstalled: Boolean,
    val capabilities: List<HardwareCapability>
)

object HardwareProfile {

    fun inspect(context: Context): DeviceHardwareReport {
        val pm = context.packageManager

        val nfcAdapter = NfcAdapter.getDefaultAdapter(context)
        val hasNfc = pm.hasSystemFeature(PackageManager.FEATURE_NFC) || nfcAdapter != null

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val btAdapter = btManager?.adapter
        val hasBle = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)

        val hasUwb = pm.hasSystemFeature("android.hardware.uwb")
        val hasUsbHost = pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
        val usbCount = usbManager?.deviceList?.size ?: 0

        val irManager = context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
        val hasIr = pm.hasSystemFeature(PackageManager.FEATURE_CONSUMER_IR) &&
            (irManager?.hasIrEmitter() == true)

        val linuxTerminalInstalled = isPackagePresent(pm, "com.android.virtualization.terminal")
        val (batteryPct, batteryTempC) = readBattery(context)

        val caps = listOf(
            HardwareCapability(
                id = "nfc",
                title = "NFC — Badges & Cartes",
                supported = hasNfc,
                enabled = nfcAdapter?.isEnabled == true,
                detail = when {
                    !hasNfc -> "Capteur NFC absent sur cet appareil."
                    nfcAdapter?.isEnabled == true -> "Prêt : lecture NDEF, Ultralight/NTAG, EMV et émulation HCE."
                    else -> "NFC coupé : active-le dans les réglages rapides."
                },
                statusBadge = when {
                    !hasNfc -> "INDISPO"
                    nfcAdapter?.isEnabled == true -> "PRÊT"
                    else -> "COUPÉ"
                }
            ),
            HardwareCapability(
                id = "ble",
                title = "Bluetooth — BadKB, Remote & Radar",
                supported = hasBle,
                enabled = btAdapter?.isEnabled == true,
                detail = when {
                    !hasBle -> "Bluetooth LE non disponible."
                    btAdapter?.isEnabled == true -> "Prêt : BadKB, télécommande souris/média et radar Bluetooth."
                    else -> "Bluetooth coupé : active-le pour utiliser ces outils."
                },
                statusBadge = when {
                    !hasBle -> "INDISPO"
                    btAdapter?.isEnabled == true -> "PRÊT"
                    else -> "COUPÉ"
                }
            ),
            HardwareCapability(
                id = "usb_otg",
                title = "Port USB-C (UART / OTG)",
                supported = hasUsbHost,
                enabled = usbCount > 0,
                detail = when {
                    !hasUsbHost -> "Mode USB Host indisponible."
                    usbCount > 0 -> "$usbCount module(s) connecté(s) en USB-C."
                    else -> "Libre : compatible Flipper Zero, ESP32, CC1101 et dongles série."
                },
                statusBadge = if (usbCount > 0) "CONNECTÉ" else "LIBRE"
            ),
            HardwareCapability(
                id = "ir",
                title = "Infrarouge (Télécommandes)",
                supported = hasIr,
                enabled = hasIr || usbCount > 0,
                detail = if (hasIr) {
                    "Émetteur infrarouge intégré prêt."
                } else {
                    "Pas de LED infrarouge intégrée : bibliothèques prêtes, émission via module USB-C."
                },
                statusBadge = if (hasIr) "PRÊT" else "USB-C REQUIS"
            ),
            HardwareCapability(
                id = "subghz",
                title = "Radio Sub-GHz (300–928 MHz)",
                supported = false,
                enabled = usbCount > 0,
                detail = "Aucune antenne Sub-GHz intégrée : gestionnaire .sub actif, radio via module USB-C.",
                statusBadge = if (usbCount > 0) "VIA USB-C" else "USB-C REQUIS"
            ),
            HardwareCapability(
                id = "rfid",
                title = "RFID 125 kHz (27 protocoles)",
                supported = false,
                enabled = usbCount > 0,
                detail = "Générateur de clés .rfid actif en C natif : lecture/écriture via lecteur USB-C.",
                statusBadge = if (usbCount > 0) "VIA USB-C" else "USB-C REQUIS"
            ),
            HardwareCapability(
                id = "uwb",
                title = "Ultra-Wideband (UWB)",
                supported = hasUwb,
                enabled = hasUwb,
                detail = if (hasUwb) "Puce UWB disponible." else "Non présent sur cet appareil.",
                statusBadge = if (hasUwb) "PRÊT" else "ABSENT"
            )
        )

        return DeviceHardwareReport(
            model = Build.MODEL ?: "Android",
            manufacturer = Build.MANUFACTURER ?: "Device",
            androidVersion = Build.VERSION.RELEASE ?: "16",
            sdkInt = Build.VERSION.SDK_INT,
            abis = Build.SUPPORTED_ABIS.toList(),
            batteryPercent = batteryPct,
            batteryTempC = batteryTempC,
            hasIrEmitter = hasIr,
            linuxTerminalInstalled = linuxTerminalInstalled,
            capabilities = caps
        )
    }

    private fun isPackagePresent(pm: PackageManager, pkg: String): Boolean = try {
        pm.getPackageInfo(pkg, 0)
        true
    } catch (_: Exception) {
        false
    }

    private fun readBattery(context: Context): Pair<Int, Float> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        return pct to (tempTenths / 10f)
    }
}
