package com.deaph.flipper.hal

import java.io.ByteArrayOutputStream

enum class NdefWriteType(val label: String) {
    URI("Lien URL"),
    TEXT("Texte"),
    WIFI("Wi-Fi")
}

data class NdefWriteRequest(
    val type: NdefWriteType,
    val primaryValue: String,
    val secondaryValue: String = "",
    val wifiAuthWpa2: Boolean = true
)

/**
 * Pure Kotlin encoders for standard NDEF URI, Text, and Wi-Fi Simple Config (WSC TLV) records.
 */
object NdefPayloadBuilder {

    fun buildUriPayload(rawUrl: String): ByteArray {
        val url = rawUrl.trim()
        val prefixes = listOf(
            "https://www." to 0x02,
            "http://www." to 0x01,
            "https://" to 0x04,
            "http://" to 0x03,
            "tel:" to 0x05,
            "mailto:" to 0x06
        )
        for ((prefix, code) in prefixes) {
            if (url.startsWith(prefix, ignoreCase = true)) {
                val rest = url.substring(prefix.length).encodeToByteArray()
                return byteArrayOf(code.toByte()) + rest
            }
        }
        return byteArrayOf(0x00) + url.encodeToByteArray()
    }

    fun buildTextPayload(text: String, lang: String = "fr"): ByteArray {
        val langBytes = lang.encodeToByteArray().take(63).toByteArray()
        val bodyBytes = text.encodeToByteArray()
        return byteArrayOf(langBytes.size.toByte()) + langBytes + bodyBytes
    }

    /**
     * Builds an NFC Forum Wi-Fi Simple Config (application/vnd.wfa.wsc) TLV credential payload.
     */
    fun buildWifiWscPayload(ssid: String, password: String, wpa2: Boolean = true): ByteArray {
        val cred = ByteArrayOutputStream()
        // Credential index (0x1026) = 1
        writeTlv(cred, 0x1026, byteArrayOf(0x01))
        // SSID (0x1045)
        writeTlv(cred, 0x1045, ssid.encodeToByteArray())
        // Authentication Type (0x1003): 0x0020 = WPA2-Personal, 0x0001 = Open
        val auth = if (wpa2 && password.isNotEmpty()) byteArrayOf(0x00, 0x20) else byteArrayOf(0x00, 0x01)
        writeTlv(cred, 0x1003, auth)
        // Encryption Type (0x100F): 0x0008 = AES, 0x0001 = None
        val enc = if (wpa2 && password.isNotEmpty()) byteArrayOf(0x00, 0x08) else byteArrayOf(0x00, 0x01)
        writeTlv(cred, 0x100F, enc)
        // Network Key (0x1027)
        if (wpa2 && password.isNotEmpty()) {
            writeTlv(cred, 0x1027, password.encodeToByteArray())
        }
        // MAC Address (0x1020): FF:FF:FF:FF:FF:FF
        writeTlv(cred, 0x1020, byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()))

        val outer = ByteArrayOutputStream()
        // Credential container (0x100E)
        writeTlv(outer, 0x100E, cred.toByteArray())
        return outer.toByteArray()
    }

    private fun writeTlv(out: ByteArrayOutputStream, type: Int, value: ByteArray) {
        out.write((type ushr 8) and 0xFF)
        out.write(type and 0xFF)
        out.write((value.size ushr 8) and 0xFF)
        out.write(value.size and 0xFF)
        out.write(value)
    }
}
