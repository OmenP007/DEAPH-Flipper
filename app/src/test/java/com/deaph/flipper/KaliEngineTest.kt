package com.deaph.flipper

import com.deaph.flipper.kali.KaliEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KaliEngineTest {
    @Test
    fun parsePortRange_handlesSingleAndBoundedRanges() {
        assertEquals(443..443, KaliEngine.parsePortRange("443"))
        assertEquals(20..80, KaliEngine.parsePortRange("20-80"))
        assertEquals(1..256, KaliEngine.parsePortRange("1-1024"))
    }

    @Test
    fun parsePortRange_rejectsInvalidInputs() {
        assertNull(KaliEngine.parsePortRange(""))
        assertNull(KaliEngine.parsePortRange("0"))
        assertNull(KaliEngine.parsePortRange("100-50"))
    }

    @Test
    fun serviceNameForPort_mapsKnownServices() {
        assertEquals("SSH", KaliEngine.serviceNameForPort(22))
        assertEquals("HTTPS", KaliEngine.serviceNameForPort(443))
        assertEquals("TCP/12345", KaliEngine.serviceNameForPort(12345))
    }
}
