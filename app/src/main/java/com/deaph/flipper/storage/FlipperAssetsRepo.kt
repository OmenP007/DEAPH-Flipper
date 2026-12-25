package com.deaph.flipper.storage

import android.content.Context
import com.deaph.flipper.badusb.KeymapLayout
import java.io.File

data class BadUsbPayload(
    val id: String,
    val fileName: String,
    val title: String,
    val targetOs: String,
    val description: String,
    val script: String,
    val isUserCreated: Boolean = false
)

data class JsFlipperScript(
    val id: String,
    val fileName: String,
    val title: String,
    val code: String,
    val isUserCreated: Boolean = false
)

data class IrButtonPreset(
    val label: String,
    val signalName: String,
    val protocol: String,
    val address: Long,
    val command: Long,
    val variants: List<IrSignalVariant>
)

data class IrSignalVariant(
    val protocol: String,
    val address: Long,
    val command: Long
)

data class IrCategoryBundle(
    val id: String,
    val title: String,
    val subtitle: String,
    val fileName: String,
    val buttons: List<IrButtonPreset>
)

object FlipperAssetsRepo {

    private data class PayloadMeta(val title: String, val targetOs: String, val description: String)

    private val KNOWN_PAYLOADS = mapOf(
        "Test_Clavier_Rapide.txt" to PayloadMeta("Test Clavier Sans Fil", "Tout OS", "Tape un message de test pour vérifier la liaison Bluetooth HID."),
        "Windows_Infos_Reseau.txt" to PayloadMeta("Infos Réseau PC", "Windows", "Ouvre PowerShell et affiche IP, Wi-Fi et serveurs DNS."),
        "Windows_Audit_Systeme.txt" to PayloadMeta("Audit Système Windows", "Windows", "Affiche la version Windows, le nom d'hôte et les ports actifs."),
        "Linux_Infos_Reseau.txt" to PayloadMeta("Infos Réseau Linux", "Linux", "Ouvre un terminal et affiche noyau, IP et ports."),
        "Mac_Infos_Reseau.txt" to PayloadMeta("Infos Réseau Mac", "macOS", "Ouvre le Terminal via Spotlight et affiche la version et l'IP."),
        "Mouse_AntiSleep.txt" to PayloadMeta("Souris Anti-Veille", "Souris", "Déplace le curseur pour éviter le verrouillage automatique."),
        "demo_windows.txt" to PayloadMeta("Flipper Windows ASCII", "Windows", "Ouvre Bloc-notes et dessine le dauphin Flipper."),
        "demo_macos.txt" to PayloadMeta("Flipper macOS ASCII", "macOS", "Ouvre TextEdit et dessine le dauphin Flipper."),
        "demo_gnome.txt" to PayloadMeta("Flipper Linux GNOME", "Linux", "Script officiel Flipper pour bureau GNOME."),
        "demo_chromeos.txt" to PayloadMeta("Flipper ChromeOS", "ChromeOS", "Script officiel Flipper pour Chromebook."),
        "test_mouse.txt" to PayloadMeta("Test Souris & Clics", "Souris", "Teste mouvements, molette et clics souris."),
        "Install_qFlipper_windows.txt" to PayloadMeta("Installer qFlipper (Win)", "Windows", "Ouvre le téléchargement qFlipper sous Windows."),
        "Install_qFlipper_macOS.txt" to PayloadMeta("Installer qFlipper (Mac)", "macOS", "Ouvre le téléchargement qFlipper sous macOS."),
        "Install_qFlipper_gnome.txt" to PayloadMeta("Installer qFlipper (Linux)", "Linux", "Installe qFlipper sous Linux GNOME.")
    )

    val SUPPORTED_LAYOUTS = listOf("fr-FR", "en-US", "fr-BE", "fr-CH", "fr-CA", "de-DE", "es-ES", "en-UK")

    fun loadKeymap(context: Context, layoutName: String): KeymapLayout {
        return runCatching {
            context.assets.open("flipper/badusb/layouts/$layoutName.kl").use { s ->
                KeymapLayout.fromKlBytes(layoutName, s.readBytes())
            }
        }.getOrElse { KeymapLayout.defaultUs() }
    }

    fun loadBadUsbPayloads(context: Context, userBadUsbDir: File): List<BadUsbPayload> {
        val result = mutableListOf<BadUsbPayload>()
        if (userBadUsbDir.exists()) {
            userBadUsbDir.listFiles()
                ?.filter { it.isFile && it.extension.equals("txt", true) }
                ?.sortedByDescending { it.lastModified() }
                ?.forEach { f ->
                    result += BadUsbPayload(
                        id = "ext:${f.name}",
                        fileName = f.name,
                        title = f.nameWithoutExtension.replace('_', ' '),
                        targetOs = "SD /ext",
                        description = "Script dans /ext/badusb/${f.name}",
                        script = runCatching { f.readText() }.getOrDefault(""),
                        isUserCreated = true
                    )
                }
        }

        val assetFiles = runCatching { context.assets.list("flipper/badusb/scripts")?.toList().orEmpty() }.getOrDefault(emptyList())
        val ordered = assetFiles.sortedWith(compareBy({ !KNOWN_PAYLOADS.containsKey(it) }, { it.startsWith("Install_") }, { it.lowercase() }))
        for (fileName in ordered) {
            if (!fileName.endsWith(".txt", true)) continue
            val content = runCatching { context.assets.open("flipper/badusb/scripts/$fileName").bufferedReader().use { it.readText() } }.getOrDefault("")
            val meta = KNOWN_PAYLOADS[fileName]
            result += BadUsbPayload(
                id = "asset:$fileName",
                fileName = fileName,
                title = meta?.title ?: fileName.removeSuffix(".txt").replace('_', ' '),
                targetOs = meta?.targetOs ?: "Script",
                description = meta?.description ?: "Payload DuckyScript.",
                script = content,
                isUserCreated = false
            )
        }
        return result
    }

    fun loadJsScripts(context: Context, userScriptsDir: File): List<JsFlipperScript> {
        val result = mutableListOf<JsFlipperScript>()
        if (userScriptsDir.exists()) {
            userScriptsDir.listFiles()
                ?.filter { it.isFile && it.extension.equals("js", true) }
                ?.sortedByDescending { it.lastModified() }
                ?.forEach { f ->
                    result += JsFlipperScript(
                        id = "ext:${f.name}",
                        fileName = f.name,
                        title = f.nameWithoutExtension.replace('_', ' '),
                        code = runCatching { f.readText() }.getOrDefault(""),
                        isUserCreated = true
                    )
                }
        }
        val assetFiles = runCatching { context.assets.list("flipper/scripts")?.toList().orEmpty() }.getOrDefault(emptyList())
        for (fileName in assetFiles.sorted()) {
            if (!fileName.endsWith(".js", true)) continue
            val code = runCatching { context.assets.open("flipper/scripts/$fileName").bufferedReader().use { it.readText() } }.getOrDefault("")
            result += JsFlipperScript(
                id = "asset:$fileName",
                fileName = fileName,
                title = fileName.removeSuffix(".js").replace('_', ' '),
                code = code,
                isUserCreated = false
            )
        }
        return result
    }

    fun loadEmvAidDictionary(context: Context): Map<String, String> = runCatching {
        context.assets.open("flipper/nfc/aid.nfc").bufferedReader().useLines { lines ->
            buildMap {
                for (line in lines) {
                    val t = line.trim()
                    if (t.isEmpty() || t.startsWith("#") || t.startsWith("Filetype:") || t.startsWith("Version:")) continue
                    val idx = t.indexOf(':')
                    if (idx > 0) {
                        val aid = t.substring(0, idx).trim().uppercase()
                        val label = t.substring(idx + 1).trim()
                        if (aid.isNotEmpty() && label.isNotEmpty()) put(aid, label)
                    }
                }
            }
        }
    }.getOrDefault(emptyMap())

    fun loadIrCategories(context: Context): List<IrCategoryBundle> {
        val specs = listOf(
            Triple("tv", "Téléviseurs (TV)", "tv.ir"),
            Triple("ac", "Climatiseurs", "ac.ir"),
            Triple("audio", "Audio & Barres de son", "audio.ir"),
            Triple("projector", "Vidéoprojecteurs", "projector.ir")
        )
        return specs.map { (id, title, fileName) ->
            val buttons = runCatching {
                context.assets.open("flipper/infrared/$fileName").bufferedReader().use { r ->
                    parseIrLibraryButtons(r.readText())
                }
            }.getOrDefault(emptyList())
            val totalCodes = buttons.sumOf { it.variants.size }
            IrCategoryBundle(id, title, "${buttons.size} boutons • $totalCodes codes", fileName, buttons)
        }
    }

    fun parseIrLibraryButtons(rawContent: String): List<IrButtonPreset> {
        data class Entry(
            var name: String? = null,
            var protocol: String? = null,
            var addressHex: String? = null,
            var commandHex: String? = null
        )

        val entries = mutableListOf<Entry>()
        var current = Entry()

        fun flush() {
            if (!current.name.isNullOrBlank()) entries += current
            current = Entry()
        }

        for (rawLine in rawContent.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) {
                flush()
                continue
            }
            when {
                line.startsWith("name:") -> current.name = line.substringAfter("name:").trim()
                line.startsWith("protocol:") -> current.protocol = line.substringAfter("protocol:").trim()
                line.startsWith("address:") -> current.addressHex = line.substringAfter("address:").trim()
                line.startsWith("command:") -> current.commandHex = line.substringAfter("command:").trim()
            }
        }
        flush()

        val grouped = linkedMapOf<String, MutableList<Entry>>()
        for (e in entries) grouped.getOrPut(e.name ?: continue) { mutableListOf() }.add(e)

        return grouped.entries.map { (sigName, list) ->
            val variants = list.filter { !it.protocol.isNullOrBlank() }.map {
                IrSignalVariant(it.protocol!!, parseFlipperLeHex(it.addressHex), parseFlipperLeHex(it.commandHex))
            }
            val first = variants.firstOrNull() ?: IrSignalVariant("RAW", 0L, 0L)
            IrButtonPreset(
                label = friendlyIrLabel(sigName),
                signalName = sigName,
                protocol = first.protocol,
                address = first.address,
                command = first.command,
                variants = variants.ifEmpty { listOf(first) }
            )
        }
    }

    private fun parseFlipperLeHex(spacedHex: String?): Long {
        if (spacedHex.isNullOrBlank()) return 0L
        val bytes = spacedHex.trim().split(Regex("\\s+")).mapNotNull { it.toIntOrNull(16) }
        var value = 0L
        for (i in bytes.indices) value = value or ((bytes[i].toLong() and 0xFFL) shl (8 * i))
        return value
    }

    private fun friendlyIrLabel(raw: String): String = when (raw.lowercase()) {
        "power" -> "Power ⏻"
        "mute" -> "Muet"
        "vol_up" -> "Volume +"
        "vol_dn" -> "Volume -"
        "ch_next" -> "Chaîne +"
        "ch_prev" -> "Chaîne -"
        "off" -> "Éteindre"
        "cool_hi" -> "Froid Max"
        "cool_lo" -> "Froid Doux"
        "heat_hi" -> "Chaud Max"
        "dh" -> "Déshumidifier"
        "next" -> "Suivant"
        "prev" -> "Précédent"
        "play" -> "Lecture"
        "pause" -> "Pause"
        else -> raw.replace('_', ' ')
    }
}
