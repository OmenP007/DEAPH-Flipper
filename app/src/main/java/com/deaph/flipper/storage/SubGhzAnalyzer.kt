package com.deaph.flipper.storage

import java.util.Locale
import kotlin.math.abs

data class SubGhzInfo(
    val fileType: String,
    val frequencyHz: Long,
    val preset: String,
    val protocol: String,
    val bitLength: Int,
    val keyHex: String,
    val teUs: Int,
    val rawTimingsUs: List<Int>
) {
    val frequencyMhzLabel: String
        get() = if (frequencyHz > 0) "%.2f MHz".format(Locale.US, frequencyHz / 1_000_000.0) else "Inconnue"

    val isRaw: Boolean
        get() = protocol.equals("RAW", ignoreCase = true) || rawTimingsUs.isNotEmpty()

    val totalDurationMs: Double
        get() = rawTimingsUs.sumOf { abs(it.toLong()) } / 1000.0

    val shortestPulseUs: Int
        get() = rawTimingsUs.minOfOrNull { abs(it) } ?: 0

    val longestPulseUs: Int
        get() = rawTimingsUs.maxOfOrNull { abs(it) } ?: 0

    val summaryLines: List<String>
        get() = buildList {
            add("Fréquence : $frequencyMhzLabel • Preset : ${preset.ifBlank { "N/A" }}")
            add("Protocole : ${protocol.ifBlank { "Inconnu" }}${if (bitLength > 0) " ($bitLength bits)" else ""}")
            if (keyHex.isNotBlank()) add("Clé : $keyHex")
            if (teUs > 0) add("TE : $teUs µs")
            if (rawTimingsUs.isNotEmpty()) {
                add("RAW : ${rawTimingsUs.size} impulsions • %.1f ms (min %d µs / max %d µs)".format(Locale.US, totalDurationMs, shortestPulseUs, longestPulseUs))
            }
        }
}

object SubGhzAnalyzer {

    fun parse(content: String): SubGhzInfo? {
        val map = linkedMapOf<String, String>()
        val rawTimings = mutableListOf<Int>()

        for (rawLine in content.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            val key = line.substring(0, idx).trim()
            val value = line.substring(idx + 1).trim()
            if (key.equals("RAW_Data", ignoreCase = true)) {
                value.split(Regex("\\s+")).forEach { tok ->
                    tok.toIntOrNull()?.let { rawTimings += it }
                }
            } else {
                map[key] = value
            }
        }

        val filetype = map["Filetype"].orEmpty()
        if (!filetype.contains("SubGhz", ignoreCase = true)) return null

        return SubGhzInfo(
            fileType = filetype,
            frequencyHz = map["Frequency"]?.toLongOrNull() ?: 0L,
            preset = map["Preset"].orEmpty(),
            protocol = map["Protocol"].orEmpty(),
            bitLength = map["Bit"]?.toIntOrNull() ?: 0,
            keyHex = map["Key"].orEmpty(),
            teUs = map["TE"]?.toIntOrNull() ?: 0,
            rawTimingsUs = rawTimings
        )
    }

    /**
     * Builds a clean Flipper SubGhz RAW/Key file ready to save into /ext/subghz/.
     */
    fun buildKeyFile(
        frequencyHz: Long = 433920000L,
        preset: String = "FuriHalSubGhzPresetOok650Async",
        protocol: String = "Princeton",
        bitLength: Int = 24,
        keyHex: String,
        teUs: Int = 350
    ): String = buildString {
        appendLine("Filetype: Flipper SubGhz Key File")
        appendLine("Version: 1")
        appendLine("Frequency: $frequencyHz")
        appendLine("Preset: $preset")
        appendLine("Protocol: $protocol")
        appendLine("Bit: $bitLength")
        appendLine("Key: ${keyHex.trim().uppercase()}")
        if (teUs > 0) appendLine("TE: $teUs")
    }
}
