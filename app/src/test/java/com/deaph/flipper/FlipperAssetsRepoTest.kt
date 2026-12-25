package com.deaph.flipper

import com.deaph.flipper.storage.FlipperAssetsRepo
import org.junit.Assert.assertEquals
import org.junit.Test

class FlipperAssetsRepoTest {
    @Test
    fun parseIrLibraryButtons_groupsVariantsAndDecodesLittleEndianAddress() {
        val raw = """
            Filetype: IR library file
            Version: 1
            #
            name: Power
            type: parsed
            protocol: NECext
            address: 00 DF 00 00
            command: 1C 00 00 00
            #
            name: Power
            type: parsed
            protocol: SIRC
            address: 01 00 00 00
            command: 15 00 00 00
        """.trimIndent()
        val buttons = FlipperAssetsRepo.parseIrLibraryButtons(raw)
        assertEquals(1, buttons.size)
        assertEquals(2, buttons[0].variants.size)
        assertEquals(0xDF00L, buttons[0].address)
        assertEquals(0x1CL, buttons[0].command)
    }
}
