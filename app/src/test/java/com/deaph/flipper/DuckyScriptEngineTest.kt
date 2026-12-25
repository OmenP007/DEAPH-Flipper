package com.deaph.flipper

import com.deaph.flipper.badusb.DuckyRunPhase
import com.deaph.flipper.badusb.DuckyRunStatus
import com.deaph.flipper.badusb.DuckyScriptEngine
import com.deaph.flipper.badusb.HidSink
import com.deaph.flipper.badusb.KeymapLayout
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuckyScriptEngineTest {

    private class FakeHidSink : HidSink {
        val events = mutableListOf<String>()
        override fun isConnected(): Boolean = true
        override fun pressKey(modifierMask: Int, keycode: Int) { events += "KEY:$modifierMask:$keycode" }
        override fun holdKey(modifierMask: Int, keycode: Int) { events += "HOLD:$modifierMask:$keycode" }
        override fun releaseKey(modifierMask: Int, keycode: Int) { events += "REL:$modifierMask:$keycode" }
        override fun releaseAll() { events += "REL_ALL" }
        override fun pressMouse(buttonMask: Int) { events += "MD:$buttonMask" }
        override fun releaseMouse(buttonMask: Int) { events += "MU:$buttonMask" }
        override fun moveMouse(dx: Int, dy: Int) { events += "MV:$dx:$dy" }
        override fun scrollMouse(delta: Int) { events += "SC:$delta" }
        override fun pressMedia(usage: Int) { events += "MEDIA:$usage" }
    }

    @Test
    fun keymap_decodesFlipperLittleEndianKlTable() {
        val bytes = ByteArray(256)
        bytes[97 * 2] = 0x14; bytes[97 * 2 + 1] = 0x00
        bytes[49 * 2] = 0x1E; bytes[49 * 2 + 1] = 0x02
        val layout = KeymapLayout.fromKlBytes("fr-FR", bytes)
        assertEquals(0x00 to 0x14, layout.lookup('a'))
        assertEquals(0x02 to 0x1E, layout.lookup('1'))
    }

    @Test
    fun parseLine_handlesModifiersAndBleId() {
        val layout = KeymapLayout.defaultUs()
        assertEquals("CustomKB", DuckyScriptEngine.extractBleIdName("BLE_ID 00:11:22:33:44:55 CustomKB\nSTRING hi"))
        val guiR = DuckyScriptEngine.parseLine("GUI r", layout) as DuckyScriptEngine.Action.KeyCombo
        assertEquals(0x08, guiR.modifiers)
        assertEquals(0x15, guiR.keycode)
        val guiMinus = DuckyScriptEngine.parseLine("GUI -", layout) as DuckyScriptEngine.Action.KeyCombo
        assertEquals(0x08, guiMinus.modifiers)
        assertEquals(0x2D, guiMinus.keycode)
    }

    @Test
    fun runScript_executesRepeatHoldAndCompletes() = runBlocking {
        val sink = FakeHidSink()
        var last = DuckyRunStatus()
        DuckyScriptEngine.runScript(
            "Test", "REM c\nSTRING ab\nREPEAT 2\nHOLD LEFTCLICK\nRELEASE LEFTCLICK",
            KeymapLayout.defaultUs(), sink, { false }, { false }, {}, { last = it }
        )
        assertEquals(DuckyRunPhase.DONE, last.phase)
        assertEquals(100, last.progressPercent)
        assertEquals(6, sink.events.count { it.startsWith("KEY:") })
        assertTrue(sink.events.contains("MD:1") && sink.events.contains("MU:1"))
    }
}
