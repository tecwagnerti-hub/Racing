package com.example.combatroad.lan

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

object LanSecurity {
    const val UDP_DISCOVERY_PORT = 45455
    const val TCP_GAME_PORT = 45456
    const val UDP_GAME_PORT = 45457
    const val MAX_PLAYERS = 4
    const val MAX_JSON_LINE_BYTES = 65536
    private const val MAX_AUTH_FAILS = 5
    private const val AUTH_WINDOW_MS = 10_000L

    private val random = SecureRandom()
    private val failedAttemptsByIp = ConcurrentHashMap<String, MutableList<Long>>()

    fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun generateRoomId(): String {
        val bytes = ByteArray(6)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(4) {
            repeat(4) { append(chars[random.nextInt(chars.length)]) }
        }
    }

    private const val PREFS_NAME = "combatroad_lan_prefs"
    private const val KEY_PLAYER_NAME = "lan_player_name"

    private val BR_NICKNAMES = listOf(
        "RelâmpagoBR", "TubarãoSP", "FúriaRJ", "TurboMG", "ÁguiaPR",
        "CobraBR", "DriftSul", "AsfaltoBR", "CometaPE", "TrovãoRS",
        "VentoCE", "FeraGO", "RaioDF", "PéNoPorão", "AceleraBR",
        "ZéNitro", "SombraGT", "FumaçaV8", "PilotoSC", "ChamaBA",
        "LigeiroBR", "RastroSP", "CoriscoRN", "FalcãoAM", "TornadoRJ",
        "GaviãoBR", "PistãoMG", "BólidoPR", "RodaQuente", "VelozSul"
    )

    private val GENERIC_DEVICE_TOKENS = listOf(
        "android", "galaxy", "sm-", "sm ", "redmi", "poco", "xiaomi", "moto ",
        "motorola", "pixel", "sdk", "emulator", "generic", "unknown", "phone",
        "device", "samsung", "asus", "nokia", "oppo", "realme", "vivo", "rmx",
        "infinix", "tecno", "oneplus", "huawei", "honor", "lenovo", "lg-", "gphone"
    )

    fun generateBrazilianNickname(): String {
        val base = BR_NICKNAMES[random.nextInt(BR_NICKNAMES.size)]
        val num = 10 + random.nextInt(89)
        return "$base$num".take(18)
    }

    private fun extractHumanOwnerName(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        val low = trimmed.lowercase()
        // Extract from localized patterns like "Celular de Wagner", "A54 de Ana", "Wagner's Phone"
        val deMatch = Regex("""(?:celular|telefone|aparelho|tablet|galaxy|iphone|moto|redmi|a\d+|s\d+)\s+(?:de|da|do)\s+(.+)$""", RegexOption.IGNORE_CASE)
            .find(trimmed)
        val apostropheMatch = Regex("""^(.+?)'s\s+(?:phone|device|galaxy|android|pixel|tablet)""", RegexOption.IGNORE_CASE)
            .find(trimmed)
        val candidate = when {
            deMatch != null -> deMatch.groupValues[1].trim()
            apostropheMatch != null -> apostropheMatch.groupValues[1].trim()
            else -> {
                if (GENERIC_DEVICE_TOKENS.any { low.contains(it) }) return null
                if (low == Build.MODEL.lowercase() || low == Build.DEVICE.lowercase() || low == Build.PRODUCT.lowercase()) {
                    return null
                }
                if (trimmed.any { it.isDigit() } && trimmed.length > 6) return null
                trimmed
            }
        }
        val clean = sanitizeName(candidate, "", 18)
        if (clean.length < 2 || clean.equals("Piloto", ignoreCase = true)) return null
        return clean
    }

    fun getOrCreateDefaultPlayerName(context: Context): String {
        val prefs = runCatching {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }.getOrNull()
        val saved = prefs?.getString(KEY_PLAYER_NAME, null)?.trim()
        if (!saved.isNullOrEmpty() && !saved.equals("Piloto", ignoreCase = true)) {
            return sanitizeName(saved, generateBrazilianNickname(), 18)
        }
        val cr = context.applicationContext.contentResolver
        val deviceCandidates = listOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                runCatching { Settings.Global.getString(cr, Settings.Global.DEVICE_NAME) }.getOrNull()
            } else null,
            runCatching { Settings.Secure.getString(cr, "bluetooth_name") }.getOrNull()
        )
        val resolved = deviceCandidates.firstNotNullOfOrNull { extractHumanOwnerName(it) }
            ?: generateBrazilianNickname()
        runCatching {
            prefs?.edit()?.putString(KEY_PLAYER_NAME, resolved)?.apply()
        }
        return resolved
    }

    fun savePlayerName(context: Context, name: String) {
        val clean = sanitizeName(name, "", 18)
        if (clean.isEmpty() || clean.equals("Piloto", ignoreCase = true)) return
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PLAYER_NAME, clean)
                .apply()
        }
    }

    fun generateReconnectTokenHex(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyToken(expectedHex: String, candidateHex: String): Boolean {
        if (expectedHex.isEmpty() || candidateHex.isEmpty()) return false
        return MessageDigest.isEqual(
            expectedHex.toByteArray(Charsets.UTF_8),
            candidateHex.toByteArray(Charsets.UTF_8)
        )
    }

    fun hashPassword(saltHex: String, password: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(saltHex.toByteArray(Charsets.UTF_8))
        md.update(password.toByteArray(Charsets.UTF_8))
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifyPassword(saltHex: String, storedHashHex: String, candidate: String): Boolean {
        if (storedHashHex.isEmpty()) return true
        val candidateHash = hashPassword(saltHex, candidate).toByteArray(Charsets.UTF_8)
        val expected = storedHashHex.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(candidateHash, expected)
    }

    fun isRateLimited(ip: String): Boolean {
        val now = System.currentTimeMillis()
        val list = failedAttemptsByIp[ip] ?: return false
        synchronized(list) {
            list.removeAll { now - it > AUTH_WINDOW_MS }
            return list.size >= MAX_AUTH_FAILS
        }
    }

    fun recordAuthFailure(ip: String) {
        val now = System.currentTimeMillis()
        val list = failedAttemptsByIp.getOrPut(ip) { mutableListOf() }
        synchronized(list) {
            list.removeAll { now - it > AUTH_WINDOW_MS }
            list.add(now)
        }
    }

    fun clearAuthFailures(ip: String) {
        failedAttemptsByIp.remove(ip)
    }

    fun resetRateLimits() {
        failedAttemptsByIp.clear()
    }

    fun sanitizeName(raw: String, fallback: String, maxLen: Int = 18): String {
        val cleaned = raw
            .filter { it.code in 32..126 || it.isLetterOrDigit() || it == ' ' }
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(maxLen)
        return cleaned.ifEmpty { fallback }
    }

    fun isPrivateIpv4(address: String): Boolean {
        val parts = address.split(".")
        if (parts.size != 4) return false
        val a = parts[0].toIntOrNull() ?: return false
        val b = parts[1].toIntOrNull() ?: return false
        val c = parts[2].toIntOrNull() ?: return false
        val d = parts[3].toIntOrNull() ?: return false
        if (a !in 0..255 || b !in 0..255 || c !in 0..255 || d !in 0..255) return false
        return a == 10 || (a == 172 && b in 16..31) || (a == 192 && b == 168)
    }

    fun getLocalWifiIp(context: Context): String {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            var fallbackSiteLocal: String? = null
            while (interfaces != null && interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addresses = iface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (iface.name.startsWith("wlan", ignoreCase = true) ||
                            iface.name.startsWith("ap", ignoreCase = true)
                        ) {
                            return ip
                        }
                        if (fallbackSiteLocal == null) fallbackSiteLocal = ip
                    }
                }
            }
            if (fallbackSiteLocal != null) return fallbackSiteLocal
        } catch (_: Exception) {
            // Fall through to WifiManager
        }
        return try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION")
            val ipInt = wm?.connectionInfo?.ipAddress ?: 0
            if (ipInt != 0) {
                "%d.%d.%d.%d".format(
                    ipInt and 0xFF,
                    (ipInt shr 8) and 0xFF,
                    (ipInt shr 16) and 0xFF,
                    (ipInt shr 24) and 0xFF
                )
            } else "127.0.0.1"
        } catch (_: Exception) {
            "127.0.0.1"
        }
    }

    const val MULTICAST_GROUP = "239.255.45.55"

    fun getActiveWifiNetworkInterface(): NetworkInterface? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            var fallback: NetworkInterface? = null
            while (interfaces != null && interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || !iface.supportsMulticast()) continue
                val hasSiteLocalV4 = iface.inetAddresses.asSequence()
                    .any { it is Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress }
                if (!hasSiteLocalV4) continue
                if (iface.name.startsWith("wlan", ignoreCase = true) ||
                    iface.name.startsWith("ap", ignoreCase = true) ||
                    iface.name.startsWith("eth", ignoreCase = true)
                ) {
                    return iface
                }
                if (fallback == null) fallback = iface
            }
            fallback
        } catch (_: Exception) {
            null
        }
    }

    private fun ipv4FromOctets(a: Int, b: Int, c: Int, d: Int): InetAddress =
        InetAddress.getByAddress(byteArrayOf(a.toByte(), b.toByte(), c.toByte(), d.toByte()))

    fun parseIpv4Address(ip: String): InetAddress? {
        val parts = ip.split(".")
        if (parts.size != 4) return null
        val a = parts[0].toIntOrNull() ?: return null
        val b = parts[1].toIntOrNull() ?: return null
        val c = parts[2].toIntOrNull() ?: return null
        val d = parts[3].toIntOrNull() ?: return null
        if (a !in 0..255 || b !in 0..255 || c !in 0..255 || d !in 0..255) return null
        return runCatching { ipv4FromOctets(a, b, c, d) }.getOrNull()
    }

    fun getBroadcastAddresses(): List<InetAddress> {
        val result = mutableListOf<InetAddress>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces != null && interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                iface.interfaceAddresses.forEach { ia ->
                    val bcast = ia.broadcast
                    if (bcast is Inet4Address) {
                        result.add(bcast)
                    } else if (ia.address is Inet4Address && !ia.address.isLoopbackAddress) {
                        val ip = ia.address.hostAddress ?: return@forEach
                        if (isPrivateIpv4(ip)) {
                            val parts = ip.split(".")
                            if (parts.size == 4) {
                                parseIpv4Address("${parts[0]}.${parts[1]}.${parts[2]}.255")?.let(result::add)
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Fallback below
        }
        parseIpv4Address(MULTICAST_GROUP)?.let(result::add)
        parseIpv4Address("255.255.255.255")?.let(result::add)
        return result.distinctBy { it.hostAddress }
    }

    /**
     * Generates unicast IPv4 targets across the device's local /24 subnet plus common
     * Android/iOS/Windows hotspot gateways using zero-DNS byte construction.
     * Bypasses Wi-Fi routers that silently drop UDP broadcast and multicast packets.
     */
    fun getSubnetProbeTargets(context: Context): List<InetAddress> {
        val selfIp = getLocalWifiIp(context)
        val prefixes = LinkedHashSet<Triple<Int, Int, Int>>()
        val targets = LinkedHashMap<String, InetAddress>()

        fun addPrefixFromIp(ip: String) {
            if (!isPrivateIpv4(ip)) return
            val p = ip.split(".")
            if (p.size != 4) return
            val a = p[0].toIntOrNull() ?: return
            val b = p[1].toIntOrNull() ?: return
            val c = p[2].toIntOrNull() ?: return
            prefixes.add(Triple(a, b, c))
        }

        addPrefixFromIp(selfIp)
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces != null && interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        addPrefixFromIp(addr.hostAddress ?: continue)
                    }
                }
            }
        } catch (_: Exception) {
            // Ignore interface enumeration failure
        }

        // Common mobile/PC hotspot gateways first for instant response
        listOf("192.168.43.1", "192.168.137.1", "172.20.10.1").forEach { gw ->
            if (gw != selfIp) {
                parseIpv4Address(gw)?.let { targets.putIfAbsent(gw, it) }
            }
        }

        // Primary active private /24 subnet (plus up to 1 extra interface), zero DNS overhead
        prefixes.take(2).forEach { (a, b, c) ->
            for (host in 1..254) {
                val ip = "$a.$b.$c.$host"
                if (ip == selfIp) continue
                targets.putIfAbsent(ip, ipv4FromOctets(a, b, c, host))
            }
        }
        return targets.values.toList()
    }
}
