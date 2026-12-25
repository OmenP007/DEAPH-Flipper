package com.deaph.flipper.firmware

import java.io.ByteArrayOutputStream

/**
 * Pure Kotlin Heatshrink LZSS decoder matching Flipper Zero's
 * HeatshrinkDataStreamHeader (resources.ths) and .bm icon format.
 */
object HeatshrinkDecoder {

    const val SDSH_MAGIC = 0x53445348 // "HSDS" little-endian

    data class StreamHeader(
        val version: Int,
        val windowSz2: Int,
        val lookaheadSz2: Int
    )

    fun parseSdshHeader(data: ByteArray): StreamHeader? {
        if (data.size < 7) return null
        val magic = (data[0].toInt() and 0xFF) or
            ((data[1].toInt() and 0xFF) shl 8) or
            ((data[2].toInt() and 0xFF) shl 16) or
            ((data[3].toInt() and 0xFF) shl 24)
        if (magic != SDSH_MAGIC) return null
        val version = data[4].toInt() and 0xFF
        val windowSz2 = data[5].toInt() and 0xFF
        val lookaheadSz2 = data[6].toInt() and 0xFF
        if (version != 1 || windowSz2 !in 4..15 || lookaheadSz2 !in 3 until windowSz2) return null
        return StreamHeader(version, windowSz2, lookaheadSz2)
    }

    /**
     * Decodes a Heatshrink stream that starts with the 7-byte Flipper SDSH header.
     */
    fun decodeResourceStream(data: ByteArray, maxOutputBytes: Int = 64 * 1024 * 1024): ByteArray {
        val header = parseSdshHeader(data)
            ?: throw IllegalArgumentException("En-tête Heatshrink SDSH invalide")
        return decodeRaw(
            input = data,
            offset = 7,
            length = data.size - 7,
            windowSz2 = header.windowSz2,
            lookaheadSz2 = header.lookaheadSz2,
            maxOutputBytes = maxOutputBytes
        )
    }

    /**
     * Decodes a raw Heatshrink LZSS bitstream (MSB-first bit order).
     */
    fun decodeRaw(
        input: ByteArray,
        offset: Int = 0,
        length: Int = input.size - offset,
        windowSz2: Int,
        lookaheadSz2: Int,
        maxOutputBytes: Int = 32 * 1024 * 1024
    ): ByteArray {
        require(windowSz2 in 4..15) { "windowSz2 invalide: $windowSz2" }
        require(lookaheadSz2 in 3 until windowSz2) { "lookaheadSz2 invalide: $lookaheadSz2" }

        val windowSize = 1 shl windowSz2
        val window = ByteArray(windowSize)
        var head = 0
        var produced = 0

        val out = ByteArrayOutputStream(minOf(maxOutputBytes, maxOf(256, length * 2)))
        var bitPos = offset * 8
        val endBit = (offset + length) * 8

        fun readBits(count: Int): Int {
            if (bitPos + count > endBit) return -1
            var acc = 0
            var rem = count
            while (rem > 0) {
                val byteIdx = bitPos ushr 3
                val bitOff = bitPos and 7
                val avail = 8 - bitOff
                val take = minOf(rem, avail)
                val shift = avail - take
                val mask = (1 shl take) - 1
                val chunk = ((input[byteIdx].toInt() and 0xFF) ushr shift) and mask
                acc = (acc shl take) or chunk
                bitPos += take
                rem -= take
            }
            return acc
        }

        while (bitPos < endBit && produced < maxOutputBytes) {
            val tag = readBits(1)
            if (tag < 0) break

            if (tag == 1) {
                // Literal byte
                val lit = readBits(8)
                if (lit < 0) break
                val b = lit.toByte()
                window[head] = b
                head = (head + 1) and (windowSize - 1)
                out.write(lit)
                produced++
            } else {
                // Backreference
                val rawIdx = readBits(windowSz2)
                if (rawIdx < 0) break
                val rawCount = readBits(lookaheadSz2)
                if (rawCount < 0) break

                val negIndex = rawIdx + 1
                val count = rawCount + 1
                if (negIndex > produced) break

                for (i in 0 until count) {
                    if (produced >= maxOutputBytes) break
                    val srcPos = (head - negIndex) and (windowSize - 1)
                    val b = window[srcPos]
                    window[head] = b
                    head = (head + 1) and (windowSize - 1)
                    out.write(b.toInt() and 0xFF)
                    produced++
                }
            }
        }
        return out.toByteArray()
    }
}
