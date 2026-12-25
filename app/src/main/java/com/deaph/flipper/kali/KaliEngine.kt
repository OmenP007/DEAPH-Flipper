package com.deaph.flipper.kali

import android.content.Context
import android.content.Intent
import com.deaph.flipper.hal.HardwareProfile
import com.deaph.flipper.nativecore.FlipperNativeBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URL
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection

data class OpenPortFinding(
    val port: Int,
    val service: String,
    val latencyMs: Long
)

object KaliEngine {

    private const val MAX_SCAN_SPAN = 256

    private val COMMON_PORTS = mapOf(
        21 to "FTP", 22 to "SSH", 23 to "TELNET", 25 to "SMTP", 53 to "DNS",
        80 to "HTTP", 110 to "POP3", 143 to "IMAP", 443 to "HTTPS", 445 to "SMB",
        554 to "RTSP", 1883 to "MQTT", 3306 to "MySQL", 3389 to "RDP",
        5432 to "PostgreSQL", 5555 to "ADB", 6379 to "Redis",
        8000 to "HTTP-DEV", 8080 to "HTTP-ALT", 8443 to "HTTPS-ALT"
    )

    fun parsePortRange(spec: String): IntRange? {
        val trimmed = spec.trim()
        if (trimmed.isEmpty()) return null
        val single = trimmed.toIntOrNull()
        if (single != null) return if (single in 1..65535) single..single else null
        val parts = trimmed.split("-", limit = 2)
        if (parts.size != 2) return null
        val start = parts[0].trim().toIntOrNull() ?: return null
        val end = parts[1].trim().toIntOrNull() ?: return null
        if (start !in 1..65535 || end !in 1..65535 || start > end) return null
        if ((end - start + 1) > MAX_SCAN_SPAN) return start..(start + MAX_SCAN_SPAN - 1)
        return start..end
    }

    fun serviceNameForPort(port: Int): String = COMMON_PORTS[port] ?: "TCP/$port"

    suspend fun executeTerminalCommand(context: Context, rawCommand: String): String {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) return ""
        val tokens = cmd.split(Regex("\\s+"))
        val head = tokens.first().lowercase()

        return when (head) {
            "help" -> buildString {
                appendLine("=== DEAPH-Flipper Shell ===")
                appendLine("Commandes intégrées :")
                appendLine("  hw-info                Diagnostic matériel")
                appendLine("  flipper-core           Infos moteur C / mJS / RFID")
                appendLine("  js <code>              Exécuter du JavaScript (mJS)")
                appendLine("  crc32 <hex>            Calcul CRC32 natif")
                appendLine("  net-ifaces             Interfaces IP actives")
                appendLine("  dns <host>             Résolution DNS")
                appendLine("  portscan <host> [a-b]  Scan TCP (max 256 ports)")
                appendLine("  http-head <url>        En-têtes HTTP & TLS")
                appendLine("  linux-status           État Terminal Linux / PRoot")
                appendLine("  clear                  Effacer la console")
            }.trimEnd()

            "hw-info", "device-info" -> {
                val rep = HardwareProfile.inspect(context)
                buildString {
                    appendLine("${rep.manufacturer} ${rep.model} | Android ${rep.androidVersion}")
                    appendLine("ABIs: ${rep.abis.joinToString(", ")} | Batterie: ${rep.batteryPercent}% (${rep.batteryTempC}°C)")
                    rep.capabilities.forEach { c ->
                        appendLine(" - [${c.statusBadge}] ${c.title}: ${c.detail}")
                    }
                }.trimEnd()
            }

            "flipper-core" -> FlipperNativeBridge.safeCoreInfo()

            "js" -> {
                val code = cmd.substringAfter(' ', "").trim()
                if (code.isBlank()) "Usage: js print(1 + 2);"
                else if (FlipperNativeBridge.isLoaded()) FlipperNativeBridge.nativeEvalJs(code).trimEnd()
                else "Moteur JS natif indisponible"
            }

            "crc32" -> {
                val hexArg = tokens.drop(1).joinToString("")
                if (hexArg.isBlank()) "Usage: crc32 DE AD BE EF"
                else if (FlipperNativeBridge.isLoaded()) "CRC32 = 0x${FlipperNativeBridge.nativeCrc32Hex(hexArg)}"
                else "Core natif indisponible"
            }

            "net-ifaces" -> listNetworkInterfaces()
            "dns" -> tokens.getOrNull(1)?.let { resolveDns(it) } ?: "Usage: dns <host>"
            "portscan" -> {
                val host = tokens.getOrNull(1) ?: return "Usage: portscan <host> [start-end]"
                val rangeArg = tokens.getOrNull(2)
                val ports = if (rangeArg == null) COMMON_PORTS.keys.sorted()
                else parsePortRange(rangeArg)?.toList() ?: return "Plage invalide (ex: 22-100 ou 443)"
                val open = scanTcpPorts(host, ports)
                if (open.isEmpty()) "Aucun port ouvert sur $host (${ports.size} ports testés)"
                else buildString {
                    appendLine("Ports ouverts sur $host :")
                    open.forEach { f -> appendLine("  ${f.port}/tcp  OPEN  ${f.service} (${f.latencyMs} ms)") }
                }.trimEnd()
            }
            "http-head" -> tokens.getOrNull(1)?.let { inspectHttpsHeaders(it) } ?: "Usage: http-head https://example.com"
            "linux-status", "kali-status" -> inspectLinuxEnvironment(context)
            else -> runAndroidUserShell(cmd)
        }
    }

    suspend fun listNetworkInterfaces(): String = withContext(Dispatchers.IO) {
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val lines = ifaces.filter { it.isUp }.mapNotNull { iface ->
                val addrs = iface.inetAddresses.toList()
                    .filterIsInstance<Inet4Address>()
                    .mapNotNull { it.hostAddress }
                if (addrs.isEmpty()) null else "${iface.name}: ${addrs.joinToString(", ")}"
            }
            if (lines.isEmpty()) "Aucune interface IPv4 active" else lines.joinToString("\n")
        } catch (e: Exception) {
            "Erreur interfaces: ${e.message}"
        }
    }

    suspend fun resolveDns(host: String): String = withContext(Dispatchers.IO) {
        try {
            InetAddress.getAllByName(host).joinToString("\n") { "${it.hostName} -> ${it.hostAddress}" }
        } catch (e: Exception) {
            "DNS erreur ($host): ${e.message}"
        }
    }

    suspend fun scanTcpPorts(host: String, ports: List<Int>): List<OpenPortFinding> =
        withContext(Dispatchers.IO) {
            val limited = ports.take(MAX_SCAN_SPAN)
            coroutineScope {
                limited.chunked(24).flatMap { batch ->
                    batch.map { port ->
                        async {
                            val t0 = System.currentTimeMillis()
                            try {
                                Socket().use { sock -> sock.connect(InetSocketAddress(host, port), 350) }
                                OpenPortFinding(port, serviceNameForPort(port), System.currentTimeMillis() - t0)
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }.awaitAll().filterNotNull()
                }
            }.sortedBy { it.port }
        }

    suspend fun inspectHttpsHeaders(rawUrl: String): String = withContext(Dispatchers.IO) {
        val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) rawUrl else "https://$rawUrl"
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(normalized).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 3000
                readTimeout = 3000
                instanceFollowRedirects = false
            }
            val code = conn.responseCode
            val sb = StringBuilder()
            sb.appendLine("HTTP $code ${conn.responseMessage} ($normalized)")
            conn.headerFields.forEach { (k, vals) -> if (k != null) sb.appendLine("  $k: ${vals.joinToString(", ")}") }
            if (conn is HttpsURLConnection) {
                val leaf = runCatching { conn.serverCertificates }.getOrNull()?.firstOrNull() as? X509Certificate
                if (leaf != null) {
                    sb.appendLine("TLS Subject: ${leaf.subjectX500Principal.name}")
                    sb.appendLine("TLS Issuer:  ${leaf.issuerX500Principal.name}")
                    sb.appendLine("TLS Expire:  ${leaf.notAfter}")
                }
            }
            sb.toString().trimEnd()
        } catch (e: Exception) {
            "Erreur HTTP/TLS: ${e.message}"
        } finally {
            conn?.disconnect()
        }
    }

    fun inspectLinuxEnvironment(context: Context): String {
        val rep = HardwareProfile.inspect(context)
        val rootfsDir = File(context.filesDir, "linux-rootfs")
        val prootReady = rootfsDir.exists() && File(rootfsDir, "bin/sh").exists()
        val launchIntent = context.packageManager.getLaunchIntentForPackage("com.android.virtualization.terminal")
        return buildString {
            appendLine("Terminal Linux Android : ${if (rep.linuxTerminalInstalled) "Présent" else "Absent"}${if (launchIntent != null) " (activé)" else " (désactivé dans Options développeur)"}")
            appendLine("Rootfs Linux local     : ${if (prootReady) "Installé" else "Non installé"}")
        }.trimEnd()
    }

    fun launchAndroidLinuxTerminal(context: Context): Result<Unit> {
        val intent = context.packageManager.getLaunchIntentForPackage("com.android.virtualization.terminal")
            ?: return Result.failure(
                IllegalStateException("Terminal Linux Android présent mais désactivé dans les Options pour les développeurs.")
            )
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }
    }

    private suspend fun runAndroidUserShell(command: String): String = withContext(Dispatchers.IO) {
        try {
            val pb = ProcessBuilder("/system/bin/sh", "-c", command)
            pb.redirectErrorStream(true)
            val proc = pb.start()
            if (!proc.waitFor(5, TimeUnit.SECONDS)) {
                proc.destroyForcibly()
                return@withContext "Timeout (5s) pour: $command"
            }
            val output = proc.inputStream.bufferedReader().readText().trimEnd()
            if (output.isEmpty()) "(exit=${proc.exitValue()})" else output
        } catch (e: Exception) {
            "Erreur shell: ${e.message}"
        }
    }
}
