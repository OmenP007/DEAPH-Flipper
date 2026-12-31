package com.deaph.flipper.storage

data class IrParsedSignal(
    val name: String,
    val type: String,
    val protocol: String,
    val addressHex: String,
    val commandHex: String,
    val frequencyHz: Int,
    val dutyCycle: Double,
    val rawTimingsCount: Int
)

object IrFileBuilder {

    val SUPPORTED_PROTOCOLS = listOf("NEC", "NECext", "Samsung32", "RC5", "RC6", "SIRC", "SIRC15", "SIRC20", "Kaseikyo")

    fun parseSignals(content: String): List<IrParsedSignal> {
        val signals = mutableListOf<IrParsedSignal>()
        var current = linkedMapOf<String, String>()

        fun flush() {
            val name = current["name"] ?: return
            val type = current["type"] ?: "parsed"
            val rawCount = current["data"]?.split(Regex("\\s+"))?.count { it.toIntOrNull() != null } ?: 0
            signals += IrParsedSignal(
                name = name,
                type = type,
                protocol = current["protocol"].orEmpty(),
                addressHex = current["address"].orEmpty(),
                commandHex = current["command"].orEmpty(),
                frequencyHz = current["frequency"]?.toIntOrNull() ?: 38000,
                dutyCycle = current["duty_cycle"]?.toDoubleOrNull() ?: 0.33,
                rawTimingsCount = rawCount
            )
            current = linkedMapOf()
        }

        for (rawLine in content.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#")) {
                flush()
                continue
            }
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            val k = line.substring(0, idx).trim().lowercase()
            val v = line.substring(idx + 1).trim()
            if (k == "filetype" || k == "version") continue
            if (k == "name" && current.containsKey("name")) flush()
            current[k] = v
        }
        flush()
        return signals
    }

    fun buildParsedSignalFile(
        signalName: String,
        protocol: String,
        addressHex: String,
        commandHex: String
    ): String {
        val cleanName = signalName.trim().ifBlank { "Custom_IR" }
        val cleanAddr = normalizeFourByteHex(addressHex)
        val cleanCmd = normalizeFourByteHex(commandHex)
        return buildString {
            appendLine("Filetype: IR signals file")
            appendLine("Version: 1")
            appendLine("#")
            appendLine("name: $cleanName")
            appendLine("type: parsed")
            appendLine("protocol: $protocol")
            appendLine("address: $cleanAddr")
            appendLine("command: $cleanCmd")
        }
    }

    private fun normalizeFourByteHex(input: String): String {
        val hexOnly = input.replace(Regex("[^A-Fa-f0-9]"), "").uppercase()
            .padEnd(8, '0').take(8)
        return hexOnly.chunked(2).joinToString(" ")
    }
}
