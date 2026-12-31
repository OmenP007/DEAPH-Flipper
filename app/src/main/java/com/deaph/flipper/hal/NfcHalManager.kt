package com.deaph.flipper.hal

import android.app.Activity
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareUltralight
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV
import android.os.Bundle
import com.deaph.flipper.nativecore.FlipperNativeBridge

data class NfcScanResult(
    val uidHex: String,
    val atqaHex: String,
    val sakHex: String,
    val deviceType: String,
    val friendlyLabel: String,
    val techList: List<String>,
    val ndefSummary: String,
    val detectedAids: List<String>,
    val pageDump: List<String>,
    val flipperFileContent: String,
    val timestampMs: Long = System.currentTimeMillis()
)

class NfcHalManager(
    private val emvAidDictionary: Map<String, String> = emptyMap()
) {
    private var activeAdapter: NfcAdapter? = null

    fun startReaderMode(activity: Activity, onTagScanned: (NfcScanResult) -> Unit): Boolean {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return false
        if (!adapter.isEnabled) return false

        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS

        val extras = Bundle().apply {
            putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 250)
        }
        adapter.enableReaderMode(activity, { tag -> onTagScanned(inspectTag(tag)) }, flags, extras)
        activeAdapter = adapter
        return true
    }

    fun stopReaderMode(activity: Activity) {
        runCatching { activeAdapter?.disableReaderMode(activity) }
        activeAdapter = null
    }

    fun startWriteMode(
        activity: Activity,
        request: NdefWriteRequest,
        onResult: (Result<String>) -> Unit
    ): Boolean {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return false
        if (!adapter.isEnabled) return false

        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS

        adapter.enableReaderMode(
            activity,
            { tag ->
                val res = writeNdef(tag, request)
                stopReaderMode(activity)
                onResult(res)
            },
            flags,
            null
        )
        activeAdapter = adapter
        return true
    }

    fun writeNdef(tag: Tag, request: NdefWriteRequest): Result<String> = runCatching {
        val record = when (request.type) {
            NdefWriteType.URI -> NdefRecord(
                NdefRecord.TNF_WELL_KNOWN,
                NdefRecord.RTD_URI,
                ByteArray(0),
                NdefPayloadBuilder.buildUriPayload(request.primaryValue)
            )
            NdefWriteType.TEXT -> NdefRecord(
                NdefRecord.TNF_WELL_KNOWN,
                NdefRecord.RTD_TEXT,
                ByteArray(0),
                NdefPayloadBuilder.buildTextPayload(request.primaryValue)
            )
            NdefWriteType.WIFI -> NdefRecord(
                NdefRecord.TNF_MIME_MEDIA,
                "application/vnd.wfa.wsc".encodeToByteArray(),
                ByteArray(0),
                NdefPayloadBuilder.buildWifiWscPayload(
                    ssid = request.primaryValue,
                    password = request.secondaryValue,
                    wpa2 = request.wifiAuthWpa2
                )
            )
        }
        val msg = NdefMessage(arrayOf(record))
        val msgBytes = msg.toByteArray().size

        val ndef = Ndef.get(tag)
        if (ndef != null) {
            ndef.use {
                it.connect()
                if (!it.isWritable) error("Ce tag NFC est protégé en lecture seule.")
                if (msgBytes > it.maxSize) error("Contenu trop grand (${msgBytes} o > ${it.maxSize} o).")
                it.writeNdefMessage(msg)
                return@runCatching "Tag écrit (${msgBytes} o • UID ${tag.id.toSpacedHex()})"
            }
        }
        val formatable = NdefFormatable.get(tag)
            ?: error("Tag non compatible NDEF (pas formatable).")
        formatable.use {
            it.connect()
            it.format(msg)
            "Tag formaté et écrit (${msgBytes} o • UID ${tag.id.toSpacedHex()})"
        }
    }

    fun inspectTag(tag: Tag): NfcScanResult {
        val uidHex = tag.id.toSpacedHex()
        val techs = tag.techList.map { it.substringAfterLast('.') }

        var atqaHex = ""
        var sakHex = ""
        var deviceType = "ISO14443-3A"

        NfcA.get(tag)?.let { nfcA ->
            atqaHex = nfcA.atqa.toSpacedHex()
            sakHex = "%02X".format(nfcA.sak.toInt() and 0xFF)
            deviceType = when {
                IsoDep.get(tag) != null -> "ISO14443-4A"
                techs.any { it.contains("MifareClassic") } -> "Mifare Classic"
                techs.any { it.contains("MifareUltralight") } -> "Mifare Ultralight"
                else -> "ISO14443-3A"
            }
        }
        if (NfcB.get(tag) != null) deviceType = "ISO14443-3B"
        if (NfcF.get(tag) != null) deviceType = "FeliCa"
        if (NfcV.get(tag) != null) deviceType = "ISO15693"

        val ndefSummary = readNdefText(tag)
        val detectedAids = readIsoDepAidLabels(tag)
        val pageDump = readUltralightPages(tag)

        val friendlyLabel = when {
            detectedAids.isNotEmpty() -> detectedAids.first()
            ndefSummary.isNotBlank() && !ndefSummary.startsWith("Tag vide") -> "Tag NDEF"
            deviceType == "Mifare Classic" -> "Badge Mifare Classic"
            deviceType == "Mifare Ultralight" -> "Tag NTAG / Ultralight"
            deviceType == "ISO15693" -> "Badge ISO15693"
            deviceType == "ISO14443-4A" -> "Carte sans contact"
            else -> "Badge NFC ($deviceType)"
        }

        val note = buildString {
            if (detectedAids.isNotEmpty()) append("EMV: ${detectedAids.joinToString(", ")}")
            if (ndefSummary.isNotBlank()) {
                if (isNotEmpty()) append(" | ")
                append("NDEF: $ndefSummary")
            }
        }

        val baseFlipper = if (FlipperNativeBridge.isLoaded()) {
            FlipperNativeBridge.nativeBuildNfcFlipperFile(uidHex, atqaHex, sakHex, deviceType, note)
        } else {
            buildString {
                appendLine("Filetype: Flipper NFC device")
                appendLine("Version: 4")
                appendLine("Device type: $deviceType")
                if (uidHex.isNotBlank()) appendLine("UID: $uidHex")
                if (atqaHex.isNotBlank()) appendLine("ATQA: $atqaHex")
                if (sakHex.isNotBlank()) appendLine("SAK: $sakHex")
            }
        }

        val flipperContent = if (pageDump.isNotEmpty()) {
            baseFlipper + pageDump.joinToString("\n") + "\n"
        } else baseFlipper

        return NfcScanResult(
            uidHex = uidHex,
            atqaHex = atqaHex,
            sakHex = sakHex,
            deviceType = deviceType,
            friendlyLabel = friendlyLabel,
            techList = techs,
            ndefSummary = ndefSummary,
            detectedAids = detectedAids,
            pageDump = pageDump,
            flipperFileContent = flipperContent
        )
    }

    private fun readUltralightPages(tag: Tag): List<String> {
        val ul = MifareUltralight.get(tag) ?: return emptyList()
        return try {
            ul.timeout = 600
            ul.connect()
            val lines = mutableListOf<String>()
            var pageIdx = 0
            while (pageIdx < 16) {
                val block = runCatching { ul.readPages(pageIdx) }.getOrNull() ?: break
                for (sub in 0 until 4) {
                    val off = sub * 4
                    if (off + 4 <= block.size) {
                        val hex = block.sliceArray(off until off + 4).toSpacedHex()
                        lines += "Page ${pageIdx + sub}: $hex"
                    }
                }
                pageIdx += 4
            }
            lines
        } catch (_: Exception) {
            emptyList()
        } finally {
            runCatching { ul.close() }
        }
    }

    private fun readIsoDepAidLabels(tag: Tag): List<String> {
        val isoDep = IsoDep.get(tag) ?: return emptyList()
        return try {
            isoDep.timeout = 800
            isoDep.connect()
            val selectPpse = byteArrayOf(
                0x00, 0xA4.toByte(), 0x04, 0x00, 0x0E,
                0x32, 0x50, 0x41, 0x59, 0x2E, 0x53, 0x59, 0x53, 0x2E, 0x44, 0x44, 0x46, 0x30, 0x31,
                0x00
            )
            val resp = isoDep.transceive(selectPpse)
            if (resp.size < 2) return emptyList()
            val sw1 = resp[resp.size - 2].toInt() and 0xFF
            val sw2 = resp[resp.size - 1].toInt() and 0xFF
            if (sw1 != 0x90 || sw2 != 0x00) return emptyList()

            val found = mutableListOf<String>()
            var i = 0
            while (i + 2 < resp.size - 2) {
                if ((resp[i].toInt() and 0xFF) == 0x4F) {
                    val len = resp[i + 1].toInt() and 0xFF
                    if (i + 2 + len <= resp.size - 2) {
                        val aidHex = resp.sliceArray((i + 2) until (i + 2 + len))
                            .joinToString("") { "%02X".format(it.toInt() and 0xFF) }
                        val knownName = emvAidDictionary[aidHex]
                            ?: emvAidDictionary.entries.firstOrNull { aidHex.startsWith(it.key) }?.value
                        found += if (knownName != null) "$knownName ($aidHex)" else "AID $aidHex"
                    }
                    i += 2 + len
                } else i++
            }
            found.distinct()
        } catch (_: Exception) {
            emptyList()
        } finally {
            runCatching { isoDep.close() }
        }
    }

    private fun readNdefText(tag: Tag): String {
        val ndef = Ndef.get(tag) ?: return ""
        return try {
            ndef.connect()
            val msg = ndef.ndefMessage ?: return "Tag vide (${ndef.maxSize} octets)"
            msg.records.mapIndexed { idx, rec ->
                val preview = rec.payload.decodeToString().filter { it.code in 32..126 }.take(64)
                if (msg.records.size == 1) preview else "#${idx + 1}: $preview"
            }.joinToString(" | ")
        } catch (_: Exception) {
            ""
        } finally {
            runCatching { ndef.close() }
        }
    }

    private fun ByteArray.toSpacedHex(): String =
        joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
}
