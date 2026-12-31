package com.deaph.flipper.nativecore

import java.io.File

/**
 * JNI bridge into libflipper_core.so compiled directly from flipperzero-firmware C sources
 * (FlipperFormat, Infrared codecs, LF RFID 125 kHz protocols, and mJS JavaScript engine).
 */
object FlipperNativeBridge {
    private val loadError: Throwable? = try {
        System.loadLibrary("flipper_core")
        null
    } catch (t: Throwable) {
        t
    }

    fun isLoaded(): Boolean = loadError == null

    fun loadFailureReason(): String? = loadError?.message

    external fun nativeGetCoreInfo(): String
    external fun nativeSetStorageRoot(rootPath: String)
    external fun nativeInspectFlipperFile(rawContent: String): String
    external fun nativeBuildNfcFlipperFile(
        uidHex: String,
        atqaHex: String,
        sakHex: String,
        deviceType: String,
        extraNote: String
    ): String

    external fun nativeParseInfraredFile(rawContent: String): String
    external fun nativeEncodeInfraredTimings(
        protocolName: String,
        address: Long,
        command: Long
    ): IntArray

    external fun nativeCrc32Hex(hexData: String): String
    external fun nativeListRfidProtocols(): Array<String>
    external fun nativeBuildRfidFile(protocolName: String, hexData: String): String
    external fun nativeDecodeRfidData(protocolName: String, hexData: String): String
    external fun nativeEvalJs(scriptSource: String): String

    fun initStorage(rootDir: File) {
        if (!rootDir.exists()) {
            rootDir.mkdirs()
        }
        if (isLoaded()) {
            nativeSetStorageRoot(rootDir.absolutePath)
        }
    }

    fun safeCoreInfo(): String =
        if (isLoaded()) nativeGetCoreInfo() else "Core natif indisponible: ${loadFailureReason()}"

    fun safeRfidProtocols(): List<Triple<String, String, Int>> {
        if (!isLoaded()) return emptyList()
        return runCatching {
            nativeListRfidProtocols().map { row ->
                val p = row.split('|')
                Triple(
                    p.getOrNull(0).orEmpty(),
                    p.getOrNull(1).orEmpty(),
                    p.getOrNull(2)?.toIntOrNull() ?: 0
                )
            }
        }.getOrDefault(emptyList())
    }
}
