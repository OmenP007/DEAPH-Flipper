package com.deaph.flipper

import com.deaph.flipper.firmware.BmSpriteDecoder
import com.deaph.flipper.firmware.FirmwarePackageManager
import com.deaph.flipper.firmware.HeatshrinkDecoder
import com.deaph.flipper.game.SnakeDir
import com.deaph.flipper.game.SnakeGameEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class FirmwarePackageTest {

    @Test
    fun parseUpdateManifest_parsesFlipperFuf() {
        val fuf = """
            Filetype: Flipper firmware upgrade configuration
            Version: 2
            Info: mntm-009
            Target: 7
            Loader: updater.bin
            Firmware: firmware.dfu
            Resources: resources.ths
            Splashscreen: splash.bin
        """.trimIndent()
        val info = FirmwarePackageManager.parseUpdateManifest(fuf)
        assertNotNull(info)
        assertEquals("mntm-009", info!!.version)
        assertEquals("7", info.target)
        assertEquals("resources.ths", info.resourcesFile)
        assertEquals("firmware.dfu", info.firmwareFile)
    }

    @Test
    fun heatshrinkDecoder_decodesLiteralsAndBackreferences() {
        // Construct an MSB-first bitstream with w=8, l=4 representing "ABABA":
        // 1 'A' (0x41), 1 'B' (0x42), 0 index=1 (2-1=1 -> 0x01), count=2 (3-1=2 -> 0x2)
        val bits = StringBuilder()
        bits.append('1').append("01000001") // 'A'
        bits.append('1').append("01000010") // 'B'
        bits.append('0').append("00000001").append("0010") // backref idx=2, count=3 -> "ABA"
        while (bits.length % 8 != 0) bits.append('0')
        val encoded = ByteArray(bits.length / 8) { i ->
            bits.substring(i * 8, i * 8 + 8).toInt(2).toByte()
        }

        // Prepend SDSH header (magic 0x53445348 LE, ver=1, w=8, l=4)
        val sdsh = byteArrayOf(0x48, 0x53, 0x44, 0x53, 0x01, 0x08, 0x04) + encoded
        val decoded = HeatshrinkDecoder.decodeResourceStream(sdsh)
        assertArrayEquals("ABABA".encodeToByteArray(), decoded)
    }

    @Test
    fun bmSpriteDecoder_decodesRawXbmPixels() {
        // 8x1 raw .bm: mode 0x00, byte 0b00000101 -> x=0 ink, x=2 ink
        val bm = byteArrayOf(0x00, 0x05)
        val decoded = BmSpriteDecoder.decodeToPixels(bm, 8, 1)
        assertEquals(0xFF000000.toInt(), decoded.argb[0])
        assertEquals(0x00000000, decoded.argb[1])
        assertEquals(0xFF000000.toInt(), decoded.argb[2])
    }

    @Test
    fun extractTarStream_readsEntriesSafely() {
        val tar = ByteArrayOutputStream()
        val header = ByteArray(512)
        val nameBytes = "../badusb/hello.txt".encodeToByteArray()
        nameBytes.copyInto(header, 0)
        val payload = "STRING hi".encodeToByteArray()
        val sizeOctal = payload.size.toString(8).padStart(11, '0').encodeToByteArray()
        sizeOctal.copyInto(header, 124)
        header[156] = '0'.code.toByte()
        tar.write(header)
        tar.write(payload)
        tar.write(ByteArray(512 - payload.size))
        tar.write(ByteArray(1024)) // EOF blocks

        val found = mutableMapOf<String, String>()
        FirmwarePackageManager.extractTarStream(ByteArrayInputStream(tar.toByteArray())) { path, isDir, data ->
            if (!isDir) found[path] = data.decodeToString()
        }
        assertEquals("STRING hi", found["badusb/hello.txt"])
    }

    @Test
    fun snakeEngine_movesAndPreventsReverse() {
        val s0 = SnakeGameEngine.reset(0)
        val s1 = SnakeGameEngine.changeDirection(s0, SnakeDir.LEFT) // blocked opposite
        assertEquals(SnakeDir.RIGHT, s1.dir)
        val s2 = SnakeGameEngine.step(s1)
        assertEquals(s0.snake.first().x + 1, s2.snake.first().x)
    }
}
