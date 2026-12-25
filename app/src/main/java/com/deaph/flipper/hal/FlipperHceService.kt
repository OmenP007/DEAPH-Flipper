package com.deaph.flipper.hal

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FlipperHceService : HostApduService() {

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        val hex = commandApdu?.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) } ?: "EMPTY"
        appendLog("RX: $hex")

        if (commandApdu == null || commandApdu.size < 4) return STATUS_WRONG_LENGTH

        val isSelect = commandApdu[0] == 0x00.toByte() &&
            commandApdu[1] == 0xA4.toByte() &&
            commandApdu[2] == 0x04.toByte()

        if (isSelect) {
            val response = activeLabel.encodeToByteArray() + STATUS_OK
            appendLog("TX SELECT OK ($activeLabel)")
            return response
        }

        appendLog("TX OK")
        return STATUS_OK
    }

    override fun onDeactivated(reason: Int) {
        appendLog(if (reason == DEACTIVATION_LINK_LOSS) "Lien NFC perdu" else "Désélectionné")
    }

    companion object {
        private val STATUS_OK = byteArrayOf(0x90.toByte(), 0x00.toByte())
        private val STATUS_WRONG_LENGTH = byteArrayOf(0x67.toByte(), 0x00.toByte())

        @Volatile var activeLabel: String = "DEAPH-FLIPPER-HCE"

        private val _logs = MutableStateFlow<List<String>>(emptyList())
        val logs: StateFlow<List<String>> = _logs.asStateFlow()

        fun clearLogs() { _logs.value = emptyList() }

        private fun appendLog(entry: String) {
            _logs.value = (_logs.value + entry).takeLast(40)
        }
    }
}
