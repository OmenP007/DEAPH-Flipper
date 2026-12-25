package com.deaph.flipper.firmware

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

/**
 * Decodes Flipper Zero compiled 1-bit monochrome .bm sprites (raw or Heatshrink w=8, l=4).
 */
object BmSpriteDecoder {

    data class DecodedPixels(
        val width: Int,
        val height: Int,
        val argb: IntArray
    )

    fun decodeXbmPayload(bmBytes: ByteArray): ByteArray {
        require(bmBytes.isNotEmpty()) { "Fichier .bm vide" }
        val mode = bmBytes[0].toInt() and 0xFF
        return when {
            mode == 0x00 -> bmBytes.copyOfRange(1, bmBytes.size)
            mode == 0x01 && bmBytes.size >= 4 && (bmBytes[1].toInt() and 0xFF) == 0x00 -> {
                val encLen = (bmBytes[2].toInt() and 0xFF) or ((bmBytes[3].toInt() and 0xFF) shl 8)
                val end = minOf(bmBytes.size, 4 + encLen)
                HeatshrinkDecoder.decodeRaw(
                    input = bmBytes,
                    offset = 4,
                    length = end - 4,
                    windowSz2 = 8,
                    lookaheadSz2 = 4,
                    maxOutputBytes = 256 * 1024
                )
            }
            else -> bmBytes
        }
    }

    fun decodeToPixels(bmBytes: ByteArray, width: Int, height: Int): DecodedPixels {
        val xbm = decodeXbmPayload(bmBytes)
        val rowBytes = (width + 7) / 8
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val rowOffset = y * rowBytes
            for (x in 0 until width) {
                val byteIdx = rowOffset + (x ushr 3)
                if (byteIdx >= xbm.size) continue
                val bit = (xbm[byteIdx].toInt() ushr (x and 7)) and 1
                pixels[y * width + x] = if (bit == 1) 0xFF000000.toInt() else 0x00000000
            }
        }
        return DecodedPixels(width, height, pixels)
    }

    fun decodeFileToImageBitmap(file: File, width: Int, height: Int): ImageBitmap? {
        if (!file.exists() || width <= 0 || height <= 0) return null
        return runCatching {
            val decoded = decodeToPixels(file.readBytes(), width, height)
            val bmp = Bitmap.createBitmap(decoded.width, decoded.height, Bitmap.Config.ARGB_8888)
            bmp.setPixels(decoded.argb, 0, decoded.width, 0, 0, decoded.width, decoded.height)
            bmp.asImageBitmap()
        }.getOrNull()
    }
}
