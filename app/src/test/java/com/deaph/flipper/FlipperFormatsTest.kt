package com.deaph.flipper

import com.deaph.flipper.hal.NdefPayloadBuilder
import com.deaph.flipper.storage.IrFileBuilder
import com.deaph.flipper.storage.RfidFileAnalyzer
import com.deaph.flipper.storage.SubGhzAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlipperFormatsTest {

    @Test
    fun subGhzAnalyzer_parsesKeyFile() {
        val raw = """
            Filetype: Flipper SubGhz Key File
            Version: 1
            Frequency: 433920000
            Preset: FuriHalSubGhzPresetOok650Async
            Protocol: Princeton
            Bit: 24
            Key: 00 00 00 00 00 54 12 AB
            TE: 350
        """.trimIndent()

        val info = SubGhzAnalyzer.parse(raw)
        assertNotNull(info)
        assertEquals("433.92 MHz", info!!.frequencyMhzLabel)
        assertEquals("Princeton", info.protocol)
        assertEquals(24, info.bitLength)
        assertEquals(350, info.teUs)
        assertTrue(!info.isRaw)
    }

    @Test
    fun subGhzAnalyzer_parsesRawTimingsAndStats() {
        val raw = """
            Filetype: Flipper SubGhz RAW File
            Version: 1
            Frequency: 868350000
            Preset: FuriHalSubGhzPresetOok650Async
            Protocol: RAW
            RAW_Data: 500 -500 1000 -250
            RAW_Data: 750 -1000
        """.trimIndent()

        val info = SubGhzAnalyzer.parse(raw)
        assertNotNull(info)
        assertTrue(info!!.isRaw)
        assertEquals(6, info.rawTimingsUs.size)
        assertEquals(250, info.shortestPulseUs)
        assertEquals(1000, info.longestPulseUs)
        assertEquals(4.0, info.totalDurationMs, 0.01)
    }

    @Test
    fun subGhzAnalyzer_rejectsNonSubFile() {
        assertNull(SubGhzAnalyzer.parse("Filetype: Flipper NFC device\nVersion: 4"))
    }

    @Test
    fun rfidFileAnalyzer_parsesValidKey() {
        val rfid = """
            Filetype: Flipper RFID key
            Version: 1
            Key type: EM4100
            Data: 12 34 56 78 9A
        """.trimIndent()
        val parsed = RfidFileAnalyzer.parse(rfid)
        assertNotNull(parsed)
        assertEquals("EM4100", parsed!!.keyType)
        assertEquals("12 34 56 78 9A", parsed.hexData)
    }

    @Test
    fun irFileBuilder_roundTripsParsedSignal() {
        val built = IrFileBuilder.buildParsedSignalFile("Power", "NEC", "04", "08")
        val signals = IrFileBuilder.parseSignals(built)
        assertEquals(1, signals.size)
        assertEquals("Power", signals[0].name)
        assertEquals("NEC", signals[0].protocol)
        assertEquals("04 00 00 00", signals[0].addressHex)
        assertEquals("08 00 00 00", signals[0].commandHex)
    }

    @Test
    fun ndefPayloadBuilder_encodesUriTextAndWifi() {
        val uri = NdefPayloadBuilder.buildUriPayload("https://github.com/OmenP007/DEAPH-Flipper")
        assertEquals(0x04, uri[0].toInt() and 0xFF)
        assertEquals("github.com/OmenP007/DEAPH-Flipper", uri.copyOfRange(1, uri.size).decodeToString())

        val text = NdefPayloadBuilder.buildTextPayload("Hello", "en")
        assertEquals(2, text[0].toInt() and 0xFF)
        assertEquals("enHello", text.copyOfRange(1, text.size).decodeToString())

        val wifi = NdefPayloadBuilder.buildWifiWscPayload("LabNet", "TestPass123", wpa2 = true)
        assertEquals(0x10, wifi[0].toInt() and 0xFF)
        assertEquals(0x0E, wifi[1].toInt() and 0xFF)
        assertTrue(wifi.decodeToString().contains("LabNet"))
    }
}
