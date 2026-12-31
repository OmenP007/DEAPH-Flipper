package com.deaph.flipper.firmware

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

enum class FirmwareMenuStyle(val label: String) {
    LIST("Liste Classique"),
    GRID("Grille Icônes")
}

data class UpdateManifestInfo(
    val version: String,
    val target: String,
    val firmwareFile: String,
    val radioFile: String,
    val resourcesFile: String,
    val splashFile: String,
    val rawFileType: String
)

data class InstalledFirmware(
    val id: String,
    val name: String,
    val version: String,
    val target: String,
    val sourceFile: String,
    val hasStm32Dfu: Boolean,
    val resourcesCount: Int,
    val dolphinCount: Int,
    val badUsbCount: Int,
    val jsCount: Int,
    val irCount: Int,
    val menuStyle: FirmwareMenuStyle,
    val rootDirPath: String,
    val isBuiltIn: Boolean = false,
    val installedAtMs: Long = System.currentTimeMillis()
)

data class FirmwareInstallProgress(
    val active: Boolean = false,
    val stage: String = "",
    val percent: Int = 0,
    val error: String = ""
)

object FirmwarePackageManager {

    private const val PREFS_NAME = "deaph_firmware_prefs"
    private const val KEY_ACTIVE_FW = "active_firmware_id"
    private const val KEY_MENU_STYLE = "menu_style"
    private const val MAX_ENTRY_BYTES = 48L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 256L * 1024L * 1024L
    private const val IO_BUFFER_SIZE = 8192

    fun parseUpdateManifest(text: String): UpdateManifestInfo? {
        val map = linkedMapOf<String, String>()
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val idx = line.indexOf(':')
            if (idx > 0) {
                map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
            }
        }
        val filetype = map["Filetype"].orEmpty()
        if (!filetype.contains("Flipper firmware upgrade configuration", ignoreCase = true)) {
            return null
        }
        return UpdateManifestInfo(
            version = map["Info"] ?: "Custom",
            target = map["Target"] ?: "7",
            firmwareFile = map["Firmware"].orEmpty(),
            radioFile = map["Radio"].orEmpty(),
            resourcesFile = map["Resources"].orEmpty(),
            splashFile = map["Splashscreen"].orEmpty(),
            rawFileType = filetype
        )
    }

    /**
     * Pure POSIX/ustar TAR stream extractor with path traversal protection.
     */
    fun extractTarStream(
        input: InputStream,
        onEntry: (entryPath: String, isDir: Boolean, bytes: ByteArray) -> Unit
    ) {
        val header = ByteArray(512)
        val bis = BufferedInputStream(input)

        fun readFully(buf: ByteArray, len: Int): Boolean {
            var read = 0
            while (read < len) {
                val n = bis.read(buf, read, len - read)
                if (n <= 0) return false
                read += n
            }
            return true
        }

        fun parseOctal(buf: ByteArray, offset: Int, len: Int): Long {
            var end = offset + len
            var start = offset
            while (start < end && (buf[start].toInt() == 0 || buf[start].toInt() == ' '.code)) start++
            while (end > start && (buf[end - 1].toInt() == 0 || buf[end - 1].toInt() == ' '.code)) end--
            var result = 0L
            for (i in start until end) {
                val c = buf[i].toInt() and 0xFF
                if (c in '0'.code..'7'.code) {
                    result = (result shl 3) or (c - '0'.code).toLong()
                }
            }
            return result
        }

        while (readFully(header, 512)) {
            val allZero = header.all { it.toInt() == 0 }
            if (allZero) break

            val rawName = String(header, 0, 100, Charsets.UTF_8).trimEnd('\u0000', ' ')
            val prefix = String(header, 345, 155, Charsets.UTF_8).trimEnd('\u0000', ' ')
            val fullName = if (prefix.isNotEmpty()) "$prefix/$rawName" else rawName
            val size = parseOctal(header, 124, 12)
            val typeFlag = header[156].toInt().toChar()
            val isDir = typeFlag == '5' || fullName.endsWith("/")

            val data = if (!isDir && size > 0 && size < 48 * 1024 * 1024) {
                val out = ByteArray(size.toInt())
                if (!readFully(out, out.size)) break
                out
            } else {
                // Skip oversized or directory payload safely
                var toSkip = size
                val skipBuf = ByteArray(4096)
                while (toSkip > 0) {
                    val step = minOf(toSkip, skipBuf.size.toLong()).toInt()
                    if (!readFully(skipBuf, step)) break
                    toSkip -= step
                }
                ByteArray(0)
            }

            // Skip 512-byte padding
            val pad = ((512 - (size % 512)) % 512).toInt()
            if (pad > 0) {
                val padBuf = ByteArray(pad)
                readFully(padBuf, pad)
            }

            val sanitized = sanitizeEntryPath(fullName)
            if (sanitized.isNotEmpty()) {
                onEntry(sanitized, isDir, data)
            }
        }
    }

    private fun sanitizeEntryPath(path: String): String {
        val norm = path.replace('\\', '/').trimStart('/')
        val parts = norm.split('/').filter { it.isNotEmpty() && it != "." && it != ".." }
        return parts.joinToString("/")
    }

    /**
     * Streams a POSIX/ustar TAR archive entry-by-entry directly to a writer callback
     * without allocating full entry payloads in RAM.
     */
    private fun streamTarEntries(
        input: InputStream,
        maxTotalBytes: Long = MAX_TOTAL_BYTES,
        onEntry: (entryPath: String, isDir: Boolean, writeTo: (OutputStream) -> Unit) -> Unit
    ) {
        val header = ByteArray(512)
        val bis = BufferedInputStream(input, IO_BUFFER_SIZE)
        var totalWritten = 0L

        fun readFully(buf: ByteArray, len: Int): Boolean {
            var read = 0
            while (read < len) {
                val n = bis.read(buf, read, len - read)
                if (n <= 0) return false
                read += n
            }
            return true
        }

        fun skipExact(count: Long) {
            val skipBuf = ByteArray(IO_BUFFER_SIZE)
            var rem = count
            while (rem > 0) {
                val step = minOf(rem, skipBuf.size.toLong()).toInt()
                if (!readFully(skipBuf, step)) break
                rem -= step
            }
        }

        fun parseOctal(buf: ByteArray, offset: Int, len: Int): Long {
            var end = offset + len
            var start = offset
            while (start < end && (buf[start].toInt() == 0 || buf[start].toInt() == ' '.code)) start++
            while (end > start && (buf[end - 1].toInt() == 0 || buf[end - 1].toInt() == ' '.code)) end--
            var result = 0L
            for (i in start until end) {
                val c = buf[i].toInt() and 0xFF
                if (c in '0'.code..'7'.code) {
                    result = (result shl 3) or (c - '0'.code).toLong()
                }
            }
            return result
        }

        while (readFully(header, 512)) {
            if (header.all { it.toInt() == 0 }) break

            val rawName = String(header, 0, 100, Charsets.UTF_8).trimEnd('\u0000', ' ')
            val prefix = String(header, 345, 155, Charsets.UTF_8).trimEnd('\u0000', ' ')
            val fullName = if (prefix.isNotEmpty()) "$prefix/$rawName" else rawName
            val size = parseOctal(header, 124, 12)
            val typeFlag = header[156].toInt().toChar()
            val isDir = typeFlag == '5' || fullName.endsWith("/")
            val sanitized = sanitizeEntryPath(fullName)

            var consumed = false
            val writer = OutputStreamWriter { out ->
                consumed = true
                if (size > MAX_ENTRY_BYTES || totalWritten + size > maxTotalBytes) {
                    skipExact(size)
                    throw IllegalStateException("Archive trop volumineuse (limite de sécurité dépassée)")
                }
                val buf = ByteArray(IO_BUFFER_SIZE)
                var rem = size
                while (rem > 0) {
                    val step = minOf(rem, buf.size.toLong()).toInt()
                    val n = bis.read(buf, 0, step)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                    rem -= n
                    totalWritten += n
                }
                if (rem > 0) skipExact(rem)
            }

            if (sanitized.isNotEmpty() && !isDir && size > 0 && size <= MAX_ENTRY_BYTES) {
                onEntry(sanitized, false) { target -> writer.writeTo(target) }
                if (!consumed) skipExact(size)
            } else {
                if (sanitized.isNotEmpty() && isDir) {
                    onEntry(sanitized, true) {}
                }
                if (size > 0) skipExact(size)
            }

            val pad = ((512 - (size % 512)) % 512).toInt()
            if (pad > 0) skipExact(pad.toLong())
        }
    }

    private fun interface OutputStreamWriter {
        fun writeTo(out: OutputStream)
    }

    fun builtInFirmware(): InstalledFirmware = InstalledFirmware(
        id = "builtin-deaph",
        name = "DEAPH-Flipper Core",
        version = "2.1.0",
        target = "android",
        sourceFile = "built-in",
        hasStm32Dfu = false,
        resourcesCount = 260,
        dolphinCount = 5,
        badUsbCount = 14,
        jsCount = 4,
        irCount = 4,
        menuStyle = FirmwareMenuStyle.LIST,
        rootDirPath = "",
        isBuiltIn = true
    )

    fun loadInstalledFirmwares(context: Context, updateRoot: File): List<InstalledFirmware> {
        val list = mutableListOf(builtInFirmware())
        if (!updateRoot.exists()) return list

        updateRoot.listFiles()
            ?.filter { it.isDirectory && File(it, "profile.txt").exists() }
            ?.sortedByDescending { it.lastModified() }
            ?.forEach { dir ->
                val map = File(dir, "profile.txt").readLines().mapNotNull { line ->
                    val idx = line.indexOf('=')
                    if (idx > 0) line.substring(0, idx) to line.substring(idx + 1) else null
                }.toMap()
                list += InstalledFirmware(
                    id = dir.name,
                    name = map["name"] ?: dir.name,
                    version = map["version"] ?: "Custom",
                    target = map["target"] ?: "7",
                    sourceFile = map["source"] ?: dir.name,
                    hasStm32Dfu = map["hasDfu"] == "true",
                    resourcesCount = map["resources"]?.toIntOrNull() ?: 0,
                    dolphinCount = map["dolphin"]?.toIntOrNull() ?: 0,
                    badUsbCount = map["badusb"]?.toIntOrNull() ?: 0,
                    jsCount = map["js"]?.toIntOrNull() ?: 0,
                    irCount = map["ir"]?.toIntOrNull() ?: 0,
                    menuStyle = runCatching {
                        FirmwareMenuStyle.valueOf(map["style"] ?: FirmwareMenuStyle.GRID.name)
                    }.getOrDefault(FirmwareMenuStyle.GRID),
                    rootDirPath = dir.absolutePath,
                    isBuiltIn = false,
                    installedAtMs = map["installedAt"]?.toLongOrNull() ?: dir.lastModified()
                )
            }
        return list
    }

    fun getActiveFirmwareId(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_FW, "builtin-deaph") ?: "builtin-deaph"
    }

    fun setActiveFirmwareId(context: Context, id: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_ACTIVE_FW, id).apply()
    }

    fun getPreferredMenuStyle(context: Context): FirmwareMenuStyle {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MENU_STYLE, FirmwareMenuStyle.LIST.name)
        return runCatching { FirmwareMenuStyle.valueOf(raw ?: FirmwareMenuStyle.LIST.name) }
            .getOrDefault(FirmwareMenuStyle.LIST)
    }

    fun setPreferredMenuStyle(context: Context, style: FirmwareMenuStyle) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_MENU_STYLE, style.name).apply()
    }

    fun installFromUri(
        context: Context,
        uri: Uri,
        displayName: String,
        extRoot: File,
        onProgress: (stage: String, pct: Int) -> Unit
    ): Result<InstalledFirmware> {
        return runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Impossible de lire le fichier sélectionné")
            val profile = stream.use { input ->
                installFromStream(input, displayName, extRoot, onProgress).getOrThrow()
            }
            setActiveFirmwareId(context, profile.id)
            setPreferredMenuStyle(context, profile.menuStyle)
            profile
        }
    }

    /**
     * Streams a Flipper firmware update package (.tgz / .tar.gz / .tar) or resource/payload pack (.zip)
     * directly to disk under /ext/update/<id>/ without buffering the whole archive in RAM.
     */
    fun installFromStream(
        input: InputStream,
        displayName: String,
        extRoot: File,
        onProgress: (stage: String, pct: Int) -> Unit
    ): Result<InstalledFirmware> {
        return runCatching {
            onProgress("Ouverture du paquet...", 10)
            val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val id = "fw_${System.currentTimeMillis()}"
            val updateRoot = File(extRoot, "update").apply { mkdirs() }
            val fwDir = File(updateRoot, id).apply { mkdirs() }
            val resDir = File(fwDir, "resources").apply { mkdirs() }

            var manifest: UpdateManifestInfo? = null
            var hasDfu = false
            var resourcesCount = 0
            var totalBytesExtracted = 0L
            var resourcesThsFile: File? = null
            var resourcesTarFile: File? = null
            val lower = safeName.lowercase()

            fun writeStreamedEntry(entryPath: String, writer: (java.io.OutputStream) -> Unit) {
                val base = entryPath.substringAfterLast('/')
                when {
                    base.equals("update.fuf", ignoreCase = true) -> {
                        val outFile = File(fwDir, "update.fuf")
                        FileOutputStream(outFile).use { writer(it) }
                        manifest = parseUpdateManifest(outFile.readText(Charsets.UTF_8))
                    }
                    base.endsWith(".dfu", ignoreCase = true) -> {
                        hasDfu = true
                        val outFile = File(fwDir, base)
                        FileOutputStream(outFile).use { writer(it) }
                    }
                    base.equals("resources.ths", ignoreCase = true) -> {
                        val outFile = File(fwDir, "resources.ths")
                        FileOutputStream(outFile).use { writer(it) }
                        resourcesThsFile = outFile
                    }
                    base.equals("resources.tar", ignoreCase = true) -> {
                        val outFile = File(fwDir, "resources.tar")
                        FileOutputStream(outFile).use { writer(it) }
                        resourcesTarFile = outFile
                    }
                    isUsefulResource(entryPath) -> {
                        val outFile = File(resDir, entryPath)
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { writer(it) }
                        resourcesCount++
                    }
                }
            }

            onProgress("Extraction en streaming...", 25)
            when {
                lower.endsWith(".tgz") || lower.endsWith(".tar.gz") -> {
                    GZIPInputStream(BufferedInputStream(input, IO_BUFFER_SIZE), IO_BUFFER_SIZE).use { gz ->
                        streamTarEntries(gz) { path, isDir, writeTo ->
                            if (!isDir) writeStreamedEntry(path, writeTo)
                        }
                    }
                }
                lower.endsWith(".tar") -> {
                    streamTarEntries(input) { path, isDir, writeTo ->
                        if (!isDir) writeStreamedEntry(path, writeTo)
                    }
                }
                lower.endsWith(".zip") -> {
                    ZipInputStream(BufferedInputStream(input, IO_BUFFER_SIZE)).use { zis ->
                        val buf = ByteArray(IO_BUFFER_SIZE)
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory) {
                                val clean = sanitizeEntryPath(entry.name)
                                if (clean.isNotEmpty()) {
                                    writeStreamedEntry(clean) { out ->
                                        var entryWritten = 0L
                                        var n = zis.read(buf)
                                        while (n > 0) {
                                            entryWritten += n
                                            totalBytesExtracted += n
                                            if (entryWritten > MAX_ENTRY_BYTES || totalBytesExtracted > MAX_TOTAL_BYTES) {
                                                throw IllegalStateException("Archive ZIP trop volumineuse (limite de sécurité dépassée)")
                                            }
                                            out.write(buf, 0, n)
                                            n = zis.read(buf)
                                        }
                                    }
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }
                else -> {
                    throw IllegalArgumentException("Format non supporté : choisis un fichier .tgz, .tar.gz, .tar ou .zip")
                }
            }

            // Decompress Flipper Heatshrink resources.ths from disk if present
            resourcesThsFile?.let { thsFile ->
                onProgress("Décompression resources.ths...", 55)
                val tarData = HeatshrinkDecoder.decodeResourceStream(thsFile.readBytes())
                streamTarEntries(ByteArrayInputStream(tarData)) { path, isDir, writeTo ->
                    if (!isDir && isUsefulResource(path)) {
                        val outFile = File(resDir, path)
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { out -> writeTo(out) }
                        resourcesCount++
                    }
                }
                thsFile.delete()
            }
            resourcesTarFile?.let { tarFile ->
                onProgress("Extraction resources.tar...", 60)
                FileInputStream(tarFile).use { fis ->
                    streamTarEntries(fis) { path, isDir, writeTo ->
                        if (!isDir && isUsefulResource(path)) {
                            val outFile = File(resDir, path)
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { out -> writeTo(out) }
                            resourcesCount++
                        }
                    }
                }
                tarFile.delete()
            }

            onProgress("Synchronisation /ext/...", 80)
            var badUsbCount = 0
            var jsCount = 0
            var irCount = 0
            val dolphinDirs = mutableSetOf<String>()

            resDir.walkTopDown().filter { it.isFile }.forEach { f ->
                val rel = f.relativeTo(resDir).path.replace('\\', '/')
                val low = rel.lowercase()
                when {
                    low.contains("badusb/") && low.endsWith(".txt") -> {
                        badUsbCount++
                        copyToExt(f, File(extRoot, "badusb/${f.name}"))
                    }
                    low.endsWith(".js") -> {
                        jsCount++
                        copyToExt(f, File(extRoot, "apps/Scripts/${f.name}"))
                    }
                    low.endsWith(".ir") -> {
                        irCount++
                        copyToExt(f, File(extRoot, "infrared/${f.name}"))
                    }
                    low.endsWith(".nfc") && !low.contains("assets/") -> {
                        copyToExt(f, File(extRoot, "nfc/${f.name}"))
                    }
                    low.endsWith(".sub") -> {
                        copyToExt(f, File(extRoot, "subghz/${f.name}"))
                    }
                    low.endsWith(".rfid") -> {
                        copyToExt(f, File(extRoot, "lfrfid/${f.name}"))
                    }
                    low.endsWith(".ibtn") -> {
                        copyToExt(f, File(extRoot, "ibutton/${f.name}"))
                    }
                    low.contains("dolphin/") && (low.endsWith(".bm") || low.endsWith("meta.txt")) -> {
                        f.parentFile?.name?.let { dolphinDirs.add(it) }
                    }
                }
            }

            val fwName = manifest?.version?.takeIf { it.isNotBlank() }
                ?: safeName.substringBeforeLast('.')
            val fwVersion = manifest?.version ?: "Pack SD"
            val fwTarget = manifest?.target ?: "7"

            val style = if (fwName.contains("momentum", true) || fwName.contains("xtreme", true) || fwName.contains("unleashed", true)) {
                FirmwareMenuStyle.GRID
            } else {
                FirmwareMenuStyle.LIST
            }

            val profile = InstalledFirmware(
                id = id,
                name = fwName,
                version = fwVersion,
                target = fwTarget,
                sourceFile = safeName,
                hasStm32Dfu = hasDfu,
                resourcesCount = resourcesCount,
                dolphinCount = dolphinDirs.size,
                badUsbCount = badUsbCount,
                jsCount = jsCount,
                irCount = irCount,
                menuStyle = style,
                rootDirPath = fwDir.absolutePath,
                isBuiltIn = false
            )

            File(fwDir, "profile.txt").writeText(
                buildString {
                    appendLine("name=${profile.name}")
                    appendLine("version=${profile.version}")
                    appendLine("target=${profile.target}")
                    appendLine("source=${profile.sourceFile}")
                    appendLine("hasDfu=${profile.hasStm32Dfu}")
                    appendLine("resources=${profile.resourcesCount}")
                    appendLine("dolphin=${profile.dolphinCount}")
                    appendLine("badusb=${profile.badUsbCount}")
                    appendLine("js=${profile.jsCount}")
                    appendLine("ir=${profile.irCount}")
                    appendLine("style=${profile.menuStyle.name}")
                    appendLine("installedAt=${profile.installedAtMs}")
                }
            )

            onProgress("Firmware installé !", 100)
            profile
        }
    }

    private fun isUsefulResource(entryPath: String): Boolean {
        val low = entryPath.lowercase()
        return low.endsWith(".txt") || low.endsWith(".kl") || low.endsWith(".ir") ||
            low.endsWith(".nfc") || low.endsWith(".sub") || low.endsWith(".rfid") ||
            low.endsWith(".ibtn") || low.endsWith(".js") || low.endsWith(".bm") ||
            low.endsWith(".fmf") || low.contains("dolphin/") || low.contains("badusb/")
    }

    private fun copyToExt(src: File, dst: File) {
        dst.parentFile?.mkdirs()
        src.inputStream().use { input ->
            FileOutputStream(dst).use { output -> input.copyTo(output) }
        }
    }
}
