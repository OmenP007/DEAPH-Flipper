package com.deaph.flipper

import com.deaph.flipper.firmware.BmSpriteDecoder
import com.deaph.flipper.firmware.FirmwarePackageManager
import com.deaph.flipper.firmware.HeatshrinkDecoder
import com.deaph.flipper.game.SnakeDir
import com.deaph.flipper.game.SnakeGameEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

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
    fun parseUpdateManifest_rejectsInvalidFiletypeAndHandlesMissingKeys() {
        assertNull(FirmwarePackageManager.parseUpdateManifest("Filetype: Random file\nInfo: test"))
        val minimal = FirmwarePackageManager.parseUpdateManifest(
            "# comment\nFiletype: Flipper firmware upgrade configuration\n"
        )
        assertNotNull(minimal)
        assertEquals("Custom", minimal!!.version)
        assertEquals("7", minimal.target)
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

    @Test(expected = IllegalArgumentException::class)
    fun heatshrinkDecoder_rejectsInvalidSdshHeader() {
        HeatshrinkDecoder.decodeResourceStream(byteArrayOf(0x00, 0x01, 0x02))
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
    fun bmSpriteDecoder_decodesCompressedHeatshrinkXbm() {
        // Mode 0x01 0x00 + LE16 len + Heatshrink (w=8, l=4) encoding single literal byte 0x05
        val bits = "1000001010000000" // literal 0x05 + padding
        val payload = byteArrayOf(
            bits.substring(0, 8).toInt(2).toByte(),
            bits.substring(8, 16).toInt(2).toByte()
        )
        val bm = byteArrayOf(0x01, 0x00, payload.size.toByte(), 0x00) + payload
        val decoded = BmSpriteDecoder.decodeToPixels(bm, 8, 1)
        assertEquals(0xFF000000.toInt(), decoded.argb[0])
        assertEquals(0x00000000, decoded.argb[1])
        assertEquals(0xFF000000.toInt(), decoded.argb[2])
    }

    @Test
    fun extractTarStream_readsEntriesSafely() {
        val tar = buildTar(listOf("../badusb/hello.txt" to "STRING hi"))
        val found = mutableMapOf<String, String>()
        FirmwarePackageManager.extractTarStream(ByteArrayInputStream(tar)) { path, isDir, data ->
            if (!isDir) found[path] = data.decodeToString()
        }
        assertEquals("STRING hi", found["badusb/hello.txt"])
    }

    @Test
    fun installFromStream_streamsMultiFileTgzSafely() {
        val extRoot = Files.createTempDirectory("deaph_tgz_test").toFile()
        try {
            val tar = buildTar(
                listOf(
                    "f7-update/update.fuf" to "Filetype: Flipper firmware upgrade configuration\nInfo: mntm-test\nTarget: 7\n",
                    "f7-update/badusb/ping.txt" to "STRING ping",
                    "f7-update/apps/Scripts/hi.js" to "print(42);",
                    "../../infrared/tv.ir" to "Filetype: IR signals file\n"
                )
            )
            val gzOut = ByteArrayOutputStream()
            GZIPOutputStream(gzOut).use { it.write(tar) }

            val result = FirmwarePackageManager.installFromStream(
                input = ByteArrayInputStream(gzOut.toByteArray()),
                displayName = "mntm-test.tgz",
                extRoot = extRoot
            ) { _, _ -> }

            assertTrue(result.isSuccess)
            val profile = result.getOrThrow()
            assertEquals("mntm-test", profile.name)
            assertEquals(1, profile.badUsbCount)
            assertEquals(1, profile.jsCount)
            assertEquals(1, profile.irCount)
            assertTrue(File(extRoot, "badusb/ping.txt").exists())
            assertTrue(File(extRoot, "apps/Scripts/hi.js").exists())
            assertTrue(File(extRoot, "infrared/tv.ir").exists())
            assertTrue(File(profile.rootDirPath, "profile.txt").exists())
        } finally {
            extRoot.deleteRecursively()
        }
    }

    @Test
    fun installFromStream_streamsZipArchiveSafely() {
        val extRoot = Files.createTempDirectory("deaph_zip_test").toFile()
        try {
            val zipOut = ByteArrayOutputStream()
            ZipOutputStream(zipOut).use { zos ->
                zos.putNextEntry(ZipEntry("badusb/note.txt"))
                zos.write("STRING ok".encodeToByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("../apps/Scripts/calc.js"))
                zos.write("print(1+1);".encodeToByteArray())
                zos.closeEntry()
            }

            val result = FirmwarePackageManager.installFromStream(
                input = ByteArrayInputStream(zipOut.toByteArray()),
                displayName = "pack.zip",
                extRoot = extRoot
            ) { _, _ -> }

            assertTrue(result.isSuccess)
            val profile = result.getOrThrow()
            assertEquals(1, profile.badUsbCount)
            assertEquals(1, profile.jsCount)
            assertTrue(File(extRoot, "badusb/note.txt").exists())
            assertTrue(File(extRoot, "apps/Scripts/calc.js").exists())
        } finally {
            extRoot.deleteRecursively()
        }
    }

    @Test
    fun snakeEngine_movesAndPreventsReverse() {
        val s0 = SnakeGameEngine.reset(0)
        val s1 = SnakeGameEngine.changeDirection(s0, SnakeDir.LEFT) // blocked opposite
        assertEquals(SnakeDir.RIGHT, s1.dir)
        val s2 = SnakeGameEngine.step(s1)
        assertEquals(s0.snake.first().x + 1, s2.snake.first().x)
    }

    private fun buildTar(entries: List<Pair<String, String>>): ByteArray {
        val tar = ByteArrayOutputStream()
        for ((name, body) in entries) {
            val header = ByteArray(512)
            name.encodeToByteArray().copyInto(header, 0)
            val payload = body.encodeToByteArray()
            payload.size.toString(8).padStart(11, '0').encodeToByteArray().copyInto(header, 124)
            header[156] = '0'.code.toByte()
            tar.write(header)
            tar.write(payload)
            val pad = (512 - (payload.size % 512)) % 512
            if (pad > 0) tar.write(ByteArray(pad))
        }
        tar.write(ByteArray(1024))
        return tar.toByteArray()
    }
}
