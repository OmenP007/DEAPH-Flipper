package com.deaph.flipper.hal

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager

data class UsbSerialDeviceInfo(
    val deviceName: String,
    val vendorId: Int,
    val productId: Int,
    val productName: String,
    val hardwareClassHint: String,
    val hasPermission: Boolean
)

class UsbOtgBridge(private val context: Context) {

    companion object {
        const val ACTION_USB_PERMISSION = "com.deaph.flipper.USB_PERMISSION"
        val SUPPORTED_BAUD_RATES = listOf(9600, 38400, 57600, 115200, 921600)

        private val KNOWN_VENDORS = mapOf(
            0x0483 to "Flipper Zero / STM32",
            0x10C4 to "CP210x (ESP32 / RF Bridge)",
            0x1A86 to "CH340/CH341 (Serial / IR / RF)",
            0x0403 to "FTDI Serial Adapter",
            0x303A to "ESP32-S2/S3/C3 Native USB"
        )
    }

    private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager

    fun listAttachedDevices(): List<UsbSerialDeviceInfo> {
        val manager = usbManager ?: return emptyList()
        return manager.deviceList.values.map { dev ->
            UsbSerialDeviceInfo(
                deviceName = dev.deviceName,
                vendorId = dev.vendorId,
                productId = dev.productId,
                productName = dev.productName ?: "Module USB",
                hardwareClassHint = KNOWN_VENDORS[dev.vendorId]
                    ?: "USB (0x%04X:0x%04X)".format(dev.vendorId, dev.productId),
                hasPermission = manager.hasPermission(dev)
            )
        }
    }

    fun requestPermission(deviceName: String): Boolean {
        val manager = usbManager ?: return false
        val device = manager.deviceList[deviceName] ?: return false
        val intent = Intent(ACTION_USB_PERMISSION).setPackage(context.packageName)
        val pending = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_MUTABLE)
        manager.requestPermission(device, pending)
        return true
    }

    fun sendSerialCommand(deviceName: String, payload: String, baudRate: Int = 115200): Result<String> {
        val manager = usbManager ?: return Result.failure(IllegalStateException("UsbManager absent"))
        val device = manager.deviceList[deviceName]
            ?: return Result.failure(IllegalArgumentException("Module introuvable"))

        if (!manager.hasPermission(device)) {
            requestPermission(deviceName)
            return Result.failure(SecurityException("Permission USB demandée."))
        }

        val endpoints = findBulkDataEndpoints(device)
            ?: return Result.failure(IllegalStateException("Aucun endpoint série trouvé"))

        var connection: UsbDeviceConnection? = null
        return try {
            connection = manager.openDevice(device)
                ?: return Result.failure(IllegalStateException("Impossible d'ouvrir le port USB"))
            if (!connection.claimInterface(endpoints.usbInterface, true)) {
                return Result.failure(IllegalStateException("Interface USB occupée"))
            }

            // CDC-ACM SetLineCoding (baudRate 8N1) + DTR/RTS
            val lineCoding = byteArrayOf(
                (baudRate and 0xFF).toByte(),
                ((baudRate shr 8) and 0xFF).toByte(),
                ((baudRate shr 16) and 0xFF).toByte(),
                ((baudRate shr 24) and 0xFF).toByte(),
                0x00, 0x00, 0x08
            )
            connection.controlTransfer(0x21, 0x20, 0, endpoints.usbInterface.id, lineCoding, lineCoding.size, 300)
            connection.controlTransfer(0x21, 0x22, 0x03, endpoints.usbInterface.id, null, 0, 300)

            val txBytes = payload.encodeToByteArray()
            val sent = connection.bulkTransfer(endpoints.outEndpoint, txBytes, txBytes.size, 500)

            val rxBuffer = ByteArray(2048)
            val received = connection.bulkTransfer(endpoints.inEndpoint, rxBuffer, rxBuffer.size, 900)
            val rxText = if (received > 0) {
                rxBuffer.copyOf(received).decodeToString()
            } else {
                "(aucune réponse immédiate, envoyé=$sent o à $baudRate bauds)"
            }
            Result.success(rxText)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching {
                connection?.releaseInterface(endpoints.usbInterface)
                connection?.close()
            }
        }
    }

    private data class BulkEndpointPair(
        val usbInterface: UsbInterface,
        val inEndpoint: UsbEndpoint,
        val outEndpoint: UsbEndpoint
    )

    private fun findBulkDataEndpoints(device: UsbDevice): BulkEndpointPair? {
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            var epIn: UsbEndpoint? = null
            var epOut: UsbEndpoint? = null
            for (e in 0 until iface.endpointCount) {
                val ep = iface.getEndpoint(e)
                if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if (ep.direction == UsbConstants.USB_DIR_IN) epIn = ep
                    else epOut = ep
                }
            }
            if (epIn != null && epOut != null) return BulkEndpointPair(iface, epIn, epOut)
        }
        return null
    }
}
