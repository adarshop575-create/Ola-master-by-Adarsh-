package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket

enum class AddressFormat(val label: String) {
    IPV4("IPv4"),
    IPV6("IPv6"),
    MAC("MAC"),
    INVALID("INVALID"),
    EMPTY("EMPTY"),
}

enum class NetworkLinkState(val label: String) {
    IDLE("DISCONNECTED"),
    CHECKING("CHECKING..."),
    REACHABLE("CONNECTED"),
    UNREACHABLE("UNREACHABLE"),
    INVALID("INVALID ADDRESS"),
}

data class NetworkLinkSnapshot(
    val state: NetworkLinkState = NetworkLinkState.IDLE,
    val inputAddress: String = "",
    val format: AddressFormat = AddressFormat.EMPTY,
    val resolvedIp: String = "",
    val interfaceName: String = "",
    val latencyMs: Long = -1L,
    val adbPortOpen: Boolean = false,
    val statusDetail: String = "Enter scooter IPv4, IPv6 (e.g. fe80::...%wlan2), or MAC address.",
    val localInterfaces: List<String> = emptyList(),
)

/**
 * Safe, read-only local Wi-Fi / Hotspot reachability checker for Ola S1.
 *
 * - Parses IPv4, IPv6 (including link-local zone IDs like `fe80::...%wlan2`), and MAC addresses.
 * - Resolves MAC -> IP locally from `/proc/net/arp` when readable on the device.
 * - Checks reachability non-destructively (ICMP/TCP ping only).
 * - NEVER sends ADB commands, CAN frames, firmware writes, or analytics telemetry.
 */
object NetworkScooterLink {

    private val ipv4Regex = Regex(
        "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$"
    )
    private val macRegex = Regex(
        "^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$"
    )

    fun detectFormat(raw: String): AddressFormat {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return AddressFormat.EMPTY
        if (macRegex.matches(trimmed)) return AddressFormat.MAC
        if (ipv4Regex.matches(trimmed)) return AddressFormat.IPV4

        val hostOnly = trimmed.substringBefore('%')
        if (hostOnly.contains(':')) {
            val looksHexColon = hostOnly.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' || it == ':' }
            if (looksHexColon) return AddressFormat.IPV6
        }
        return AddressFormat.INVALID
    }

    fun readLocalHotspotInterfaces(): List<String> {
        return runCatching {
            val result = mutableListOf<String>()
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            for (ni in interfaces) {
                if (!ni.isUp || ni.isLoopback) continue
                val addrs = ni.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    val text = addr.hostAddress?.substringBefore('%') ?: continue
                    if (addr is Inet4Address) {
                        result.add("${ni.name}: $text (IPv4)")
                    } else if (addr is Inet6Address && addr.isLinkLocalAddress) {
                        result.add("${ni.name}: $text%${ni.name} (IPv6)")
                    }
                }
            }
            result.sortedBy {
                when {
                    it.startsWith("wlan") || it.startsWith("ap") || it.startsWith("swlan") -> 0
                    else -> 1
                }
            }.take(8)
        }.getOrDefault(emptyList())
    }

    suspend fun probeScooter(rawInput: String): NetworkLinkSnapshot = withContext(Dispatchers.IO) {
        val trimmed = rawInput.trim()
        val format = detectFormat(trimmed)
        val localIfaces = readLocalHotspotInterfaces()

        if (format == AddressFormat.EMPTY || format == AddressFormat.INVALID) {
            return@withContext NetworkLinkSnapshot(
                state = NetworkLinkState.INVALID,
                inputAddress = trimmed,
                format = format,
                statusDetail = "Enter a valid IPv4 (192.168.x.x), IPv6 (fe80::...%wlan2), or MAC (aa:bb:cc:dd:ee:ff).",
                localInterfaces = localIfaces,
            )
        }

        val zoneName = if (format == AddressFormat.IPV6 && trimmed.contains('%')) {
            trimmed.substringAfter('%')
        } else {
            ""
        }

        val targetIp = when (format) {
            AddressFormat.MAC -> resolveMacToIp(trimmed)
            AddressFormat.IPV4, AddressFormat.IPV6 -> trimmed
            else -> null
        }

        if (targetIp == null) {
            return@withContext NetworkLinkSnapshot(
                state = NetworkLinkState.UNREACHABLE,
                inputAddress = trimmed,
                format = format,
                statusDetail = "MAC format valid, but Android blocked automatic MAC→IP lookup. " +
                    "Please enter the scooter's IPv4 or IPv6 address from Settings → Wi-Fi on the scooter.",
                localInterfaces = localIfaces,
            )
        }

        val startMs = System.currentTimeMillis()
        val reachable: Boolean
        val adbPortOpen: Boolean
        val resolvedHost: String
        var errorMsg = ""

        try {
            val inet = resolveInetAddress(targetIp)
            resolvedHost = inet.hostAddress ?: targetIp

            // Safe non-destructive TCP handshake check on common local scooter service ports (no payloads sent).
            val pingOk = runCatching { inet.isReachable(1500) }.getOrDefault(false)
            val port5555 = checkTcpPort(inet, 5555, 1200)
            val port80 = if (!port5555 && !pingOk) checkTcpPort(inet, 80, 900) else false

            adbPortOpen = port5555
            reachable = pingOk || port5555 || port80
        } catch (e: Exception) {
            return@withContext NetworkLinkSnapshot(
                state = NetworkLinkState.UNREACHABLE,
                inputAddress = trimmed,
                format = format,
                interfaceName = zoneName,
                statusDetail = "Could not reach address: ${e.message ?: e.javaClass.simpleName}",
                localInterfaces = localIfaces,
            )
        }

        val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

        if (reachable) {
            val detail = buildString {
                append("Scooter reachable (${latency} ms).")
                if (adbPortOpen) {
                    append(" Local port 5555 detected (read-only check only; no commands sent).")
                } else {
                    append(" For live BMS/motor telemetry, install this APK directly on the Ola S1 head unit.")
                }
            }
            NetworkLinkSnapshot(
                state = NetworkLinkState.REACHABLE,
                inputAddress = trimmed,
                format = format,
                resolvedIp = resolvedHost,
                interfaceName = zoneName,
                latencyMs = latency,
                adbPortOpen = adbPortOpen,
                statusDetail = detail,
                localInterfaces = localIfaces,
            )
        } else {
            NetworkLinkSnapshot(
                state = NetworkLinkState.UNREACHABLE,
                inputAddress = trimmed,
                format = format,
                resolvedIp = resolvedHost,
                interfaceName = zoneName,
                latencyMs = latency,
                adbPortOpen = false,
                statusDetail = "No reply from $trimmed. Confirm your phone Hotspot is ON, the scooter is connected to it, " +
                    "and the IPv4/IPv6 zone (like %wlan2) matches your active hotspot interface.",
                localInterfaces = localIfaces,
            )
        }
    }

    private fun resolveInetAddress(raw: String): InetAddress {
        val zone = raw.substringAfter('%', "")
        val bare = raw.substringBefore('%')
        val base = InetAddress.getByName(bare)
        if (base is Inet6Address && base.isLinkLocalAddress && zone.isNotEmpty()) {
            val ni = NetworkInterface.getByName(zone)
            if (ni != null) {
                return Inet6Address.getByAddress(null, base.address, ni)
            }
        }
        return base
    }

    private fun checkTcpPort(addr: InetAddress, port: Int, timeoutMs: Int): Boolean {
        return runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(addr, port), timeoutMs)
                true
            }
        }.getOrDefault(false)
    }

    private fun resolveMacToIp(macInput: String): String? {
        val normalized = macInput.replace('-', ':').lowercase()
        return runCatching {
            val arpFile = File("/proc/net/arp")
            if (!arpFile.exists() || !arpFile.canRead()) return null
            arpFile.useLines { lines ->
                lines.drop(1).firstNotNullOfOrNull { line ->
                    val parts = line.trim().split(Regex("\\s+"))
                    if (parts.size >= 4 && parts[3].equals(normalized, ignoreCase = true)) {
                        parts[0]
                    } else null
                }
            }
        }.getOrNull()
    }
}
