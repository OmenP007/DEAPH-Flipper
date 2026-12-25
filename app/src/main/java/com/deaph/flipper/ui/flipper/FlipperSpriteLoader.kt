package com.deaph.flipper.ui.flipper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.deaph.flipper.firmware.BmSpriteDecoder
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object FlipperSpriteLoader {

    private val cache = ConcurrentHashMap<String, ImageBitmap>()

    fun loadMonochromeSprite(context: Context, assetRelativePath: String): ImageBitmap? {
        cache[assetRelativePath]?.let { return it }
        val loaded = runCatching {
            context.assets.open(assetRelativePath).use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: return null
                val w = raw.width
                val h = raw.height
                val pixels = IntArray(w * h)
                raw.getPixels(pixels, 0, w, 0, 0, w, h)
                for (i in pixels.indices) {
                    val argb = pixels[i]
                    val a = (argb ushr 24) and 0xFF
                    val r = (argb ushr 16) and 0xFF
                    val g = (argb ushr 8) and 0xFF
                    val b = argb and 0xFF
                    val lum = (r + g + b) / 3
                    pixels[i] = if (a > 96 && lum < 140) 0xFF000000.toInt() else 0x00000000
                }
                val clean = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                clean.setPixels(pixels, 0, w, 0, 0, w, h)
                raw.recycle()
                clean.asImageBitmap()
            }
        }.getOrNull() ?: return null

        cache[assetRelativePath] = loaded
        return loaded
    }

    /**
     * Loads a Flipper .bm frame from an installed custom firmware directory if present.
     */
    fun loadCustomBmFrame(fwRootDir: String, frameIndex: Int): ImageBitmap? {
        if (fwRootDir.isBlank()) return null
        val key = "bm:$fwRootDir:$frameIndex"
        cache[key]?.let { return it }

        val resDir = File(fwRootDir, "resources")
        if (!resDir.exists()) return null

        val dolphinAnimDir = resDir.walkTopDown()
            .firstOrNull { it.isDirectory && File(it, "meta.txt").exists() && it.path.contains("dolphin", true) }
            ?: return null

        val meta = runCatching {
            File(dolphinAnimDir, "meta.txt").readLines().mapNotNull { line ->
                val idx = line.indexOf(':')
                if (idx > 0) line.substring(0, idx).trim() to line.substring(idx + 1).trim() else null
            }.toMap()
        }.getOrDefault(emptyMap())

        val w = meta["Width"]?.toIntOrNull() ?: 128
        val h = meta["Height"]?.toIntOrNull() ?: 64
        val bmFiles = dolphinAnimDir.listFiles { f -> f.isFile && f.extension.equals("bm", true) }
            ?.sortedBy { it.name } ?: return null
        if (bmFiles.isEmpty()) return null

        val target = bmFiles[frameIndex % bmFiles.size]
        val bmp = BmSpriteDecoder.decodeFileToImageBitmap(target, w, h) ?: return null
        cache[key] = bmp
        return bmp
    }

    fun clearCustomCache() {
        cache.keys.filter { it.startsWith("bm:") }.forEach { cache.remove(it) }
    }
}
