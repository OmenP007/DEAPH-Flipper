package com.deaph.flipper.storage

import android.content.Context
import java.io.File

data class FlipperStoredFile(
    val name: String,
    val folder: String,
    val category: String,
    val extension: String,
    val sizeBytes: Long,
    val absolutePath: String,
    val preview: String
)

/**
 * Virtual Flipper Zero SD Card layout under filesDir/ext/:
 * /ext/subghz, /ext/lfrfid, /ext/nfc, /ext/infrared, /ext/ibutton, /ext/badusb, /ext/apps/Scripts, /ext/update
 */
class FlipperArchiveStore(context: Context) {

    val extRoot: File = File(context.filesDir, "ext").apply { mkdirs() }
    val subGhzDir: File = File(extRoot, "subghz").apply { mkdirs() }
    val lfRfidDir: File = File(extRoot, "lfrfid").apply { mkdirs() }
    val nfcDir: File = File(extRoot, "nfc").apply { mkdirs() }
    val irDir: File = File(extRoot, "infrared").apply { mkdirs() }
    val iButtonDir: File = File(extRoot, "ibutton").apply { mkdirs() }
    val badUsbDir: File = File(extRoot, "badusb").apply { mkdirs() }
    val scriptsDir: File = File(extRoot, "apps/Scripts").apply { mkdirs() }
    val updateDir: File = File(extRoot, "update").apply { mkdirs() }

    private fun folderForExtension(ext: String): File = when (ext.lowercase()) {
        "sub" -> subGhzDir
        "rfid" -> lfRfidDir
        "nfc" -> nfcDir
        "ir" -> irDir
        "ibtn" -> iButtonDir
        "txt" -> badUsbDir
        "js" -> scriptsDir
        "tgz", "zip", "fuf" -> updateDir
        else -> extRoot
    }

    fun listFiles(): List<FlipperStoredFile> {
        val folders = listOf(
            "badusb" to badUsbDir,
            "nfc" to nfcDir,
            "infrared" to irDir,
            "subghz" to subGhzDir,
            "lfrfid" to lfRfidDir,
            "ibutton" to iButtonDir,
            "apps/Scripts" to scriptsDir,
            "update" to updateDir
        )
        return folders.flatMap { (folderName, dir) ->
            dir.listFiles()
                ?.filter { it.isFile }
                ?.map { file ->
                    val ext = file.extension.lowercase()
                    val cat = when (folderName) {
                        "badusb" -> "BadUSB"
                        "nfc" -> "NFC"
                        "infrared" -> "Infrarouge"
                        "subghz" -> "Sub-GHz"
                        "lfrfid" -> "RFID 125kHz"
                        "ibutton" -> "iButton"
                        "apps/Scripts" -> "Scripts JS"
                        "update" -> "Firmwares"
                        else -> "Autre"
                    }
                    val preview = if (ext in listOf("tgz", "zip", "dfu", "ths", "bm")) {
                        "Archive binaire (${file.length()} octets)"
                    } else {
                        runCatching { file.readText() }.getOrDefault("").lineSequence().take(3).joinToString("\n")
                    }
                    FlipperStoredFile(
                        name = file.name,
                        folder = "/ext/$folderName",
                        category = cat,
                        extension = ext,
                        sizeBytes = file.length(),
                        absolutePath = file.absolutePath,
                        preview = preview
                    )
                }.orEmpty()
        }.sortedByDescending { File(it.absolutePath).lastModified() }
    }

    fun saveTextFile(fileName: String, content: String): File {
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val ext = safeName.substringAfterLast('.', "")
        val target = File(folderForExtension(ext), safeName)
        target.parentFile?.mkdirs()
        target.writeText(content)
        return target
    }

    fun readTextFile(fileName: String, absolutePath: String? = null): String {
        if (absolutePath != null) {
            val f = File(absolutePath)
            if (f.exists()) return f.readText()
        }
        val match = listFiles().firstOrNull { it.name == fileName }
        return match?.let { File(it.absolutePath).readText() }.orEmpty()
    }

    fun deleteFile(absolutePath: String): Boolean = File(absolutePath).delete()
}
