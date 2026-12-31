package com.deaph.flipper.storage

import com.deaph.flipper.nativecore.FlipperNativeBridge

data class RfidParsedFile(
    val keyType: String,
    val hexData: String,
    val decodedDetails: String = ""
)

object RfidFileAnalyzer {

    fun parse(content: String): RfidParsedFile? {
        val map = linkedMapOf<String, String>()
        for (rawLine in content.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val idx = line.indexOf(':')
            if (idx > 0) {
                map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
            }
        }
        val fileType = map["Filetype"].orEmpty()
        if (!fileType.contains("RFID", ignoreCase = true)) return null
        val keyType = map["Key type"].orEmpty()
        val data = map["Data"].orEmpty()
        if (keyType.isBlank() || data.isBlank()) return null
        return RfidParsedFile(keyType = keyType, hexData = data)
    }

    fun decodeWithNative(protocolName: String, hexData: String): String {
        if (!FlipperNativeBridge.isLoaded()) {
            return "Protocole : $protocolName\nDonnées : $hexData\n(Décodeur natif C indisponible)"
        }
        val res = FlipperNativeBridge.nativeDecodeRfidData(protocolName, hexData)
        return if (res.startsWith("ERROR|")) res.removePrefix("ERROR|") else res
    }
}
