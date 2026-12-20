package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

enum class RegionProfile(
    val key: String,
    val badgeCode: String,
    val label: String,
    val subtitle: String,
    val defaultTimeZoneId: String,
    val shortTzLabel: String,
    val localeTag: String,
    val acceptLanguage: String,
    val latitude: Double,
    val longitude: Double,
    val accentHex: Long,
) {
    DEFAULT(
        key = "DEFAULT",
        badgeCode = "ID",
        label = "Default (Indonesia)",
        subtitle = "Ikuti perangkat / WIB",
        defaultTimeZoneId = "Asia/Jakarta",
        shortTzLabel = "WIB",
        localeTag = "id-ID",
        acceptLanguage = "id-ID,id;q=0.9,en-US;q=0.8",
        latitude = -6.2088,
        longitude = 106.8456,
        accentHex = 0xFF64748B,
    ),
    SINGAPORE(
        key = "SG",
        badgeCode = "SG",
        label = "Singapura",
        subtitle = "Asia/Singapore • SGT (UTC+8)",
        defaultTimeZoneId = "Asia/Singapore",
        shortTzLabel = "SGT",
        localeTag = "en-SG",
        acceptLanguage = "en-SG,en;q=0.9",
        latitude = 1.3521,
        longitude = 103.8198,
        accentHex = 0xFF059669,
    ),
    US_EAST(
        key = "US_EAST",
        badgeCode = "US-E",
        label = "Amerika (New York)",
        subtitle = "America/New_York • EST/EDT",
        defaultTimeZoneId = "America/New_York",
        shortTzLabel = "EST/EDT",
        localeTag = "en-US",
        acceptLanguage = "en-US,en;q=0.9",
        latitude = 40.7128,
        longitude = -74.0060,
        accentHex = 0xFF2563EB,
    ),
    US_WEST(
        key = "US_WEST",
        badgeCode = "US-W",
        label = "Amerika (Los Angeles)",
        subtitle = "America/Los_Angeles • PST/PDT",
        defaultTimeZoneId = "America/Los_Angeles",
        shortTzLabel = "PST/PDT",
        localeTag = "en-US",
        acceptLanguage = "en-US,en;q=0.9",
        latitude = 34.0522,
        longitude = -118.2437,
        accentHex = 0xFF4F46E5,
    ),
    CUSTOM(
        key = "CUSTOM",
        badgeCode = "TZ",
        label = "Kustom",
        subtitle = "Pilih Time Zone & Proxy sendiri",
        defaultTimeZoneId = "UTC",
        shortTzLabel = "CUSTOM",
        localeTag = "en-US",
        acceptLanguage = "en-US,en;q=0.9",
        latitude = 0.0,
        longitude = 0.0,
        accentHex = 0xFF7C3AED,
    );

    companion object {
        fun fromKey(key: String?): RegionProfile =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: DEFAULT
    }
}

enum class ProxyProtocol(val label: String, val scheme: String) {
    HTTP("HTTP / HTTPS", "http"),
    SOCKS5("SOCKS5", "socks5");

    companion object {
        fun fromName(raw: String?): ProxyProtocol =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: HTTP
    }
}

data class ProxyServerProfile(
    val regionKey: String,
    val host: String = "",
    val portText: String = "",
    val username: String = "",
    val password: String = "",
    val protocol: ProxyProtocol = ProxyProtocol.HTTP,
) {
    val cleanHost: String
        get() = host.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .removePrefix("socks5://")
            .removePrefix("socks4://")
            .trimEnd('/')

    val port: Int? get() = portText.trim().toIntOrNull()?.takeIf { it in 1..65535 }
    val isValid: Boolean get() = cleanHost.isNotEmpty() && port != null

    fun proxyRuleString(): String? {
        val h = cleanHost
        val p = port ?: return null
        if (h.isEmpty()) return null
        return "${protocol.scheme}://$h:$p"
    }
}

data class NetworkProxyConfig(
    val selectedRegion: RegionProfile = RegionProfile.DEFAULT,
    val lockTimeZone: Boolean = false,
    val customTimeZoneId: String = "America/New_York",
    val spoofLocale: Boolean = true,
    val spoofGeolocation: Boolean = true,
    val proxyEnabled: Boolean = false,
    val bypassLocal: Boolean = true,
    val autoFailoverEnabled: Boolean = true,
    val isAutoProxyActive: Boolean = false,
    val lastAutoNodeLabel: String = "",
    val profiles: Map<String, ProxyServerProfile> = defaultProfiles(),
    val updatedAtMs: Long = 0L,
) {
    val activeTimeZoneId: String
        get() = when {
            selectedRegion == RegionProfile.CUSTOM -> {
                val tz = customTimeZoneId.trim()
                if (tz.isNotEmpty() && tz in TimeZone.getAvailableIDs()) tz else "UTC"
            }
            else -> selectedRegion.defaultTimeZoneId
        }

    val activeProxyProfile: ProxyServerProfile
        get() = profiles[selectedRegion.key] ?: ProxyServerProfile(selectedRegion.key)

    val isProxyActive: Boolean
        get() = proxyEnabled && activeProxyProfile.isValid

    val isTimeZoneLockActive: Boolean
        get() = lockTimeZone && (selectedRegion != RegionProfile.DEFAULT || customTimeZoneId.isNotBlank())

    fun formattedLiveClock(nowMs: Long = System.currentTimeMillis()): String {
        val tz = TimeZone.getTimeZone(activeTimeZoneId)
        val fmt = SimpleDateFormat("HH:mm:ss z", Locale.US)
        fmt.timeZone = tz
        return fmt.format(Date(nowMs))
    }

    fun compactHudBadge(): String? = when {
        isProxyActive -> "${selectedRegion.badgeCode} • Proxy"
        isTimeZoneLockActive -> "${selectedRegion.badgeCode} • TZ"
        else -> null
    }

    companion object {
        fun defaultProfiles(): Map<String, ProxyServerProfile> = mapOf(
            RegionProfile.SINGAPORE.key to ProxyServerProfile(RegionProfile.SINGAPORE.key),
            RegionProfile.US_EAST.key to ProxyServerProfile(RegionProfile.US_EAST.key),
            RegionProfile.US_WEST.key to ProxyServerProfile(RegionProfile.US_WEST.key),
            RegionProfile.CUSTOM.key to ProxyServerProfile(RegionProfile.CUSTOM.key),
        )
    }
}

data class IpCheckResult(
    val isSuccess: Boolean,
    val ip: String = "",
    val country: String = "",
    val countryCode: String = "",
    val city: String = "",
    val timeZone: String = "",
    val isp: String = "",
    val latencyMs: Long = 0L,
    val usedProxy: Boolean = false,
    val museReachable: Boolean = false,
    val googleReachable: Boolean = false,
    val errorMessage: String = "",
)

data class PublicProxyCandidate(
    val host: String,
    val port: Int,
    val countryCode: String,
    val protocol: ProxyProtocol = ProxyProtocol.HTTP,
    val source: String = "Auto",
    val latencyMs: Long = 0L,
    val verifiedIp: String = "",
    val verifiedCity: String = "",
    val verifiedTimeZone: String = "",
    val isp: String = "",
    val museVerified: Boolean = false,
) {
    val key: String get() = "$host:$port"

    val label: String
        get() = listOf(
            verifiedCity.takeIf { it.isNotBlank() },
            countryCode.takeIf { it.isNotBlank() },
            if (latencyMs > 0) "${latencyMs}ms" else null,
        ).filterNotNull().joinToString(" • ").ifBlank { "$host:$port" }

    fun toServerProfile(regionKey: String): ProxyServerProfile = ProxyServerProfile(
        regionKey = regionKey,
        host = host,
        portText = port.toString(),
        username = "",
        password = "",
        protocol = protocol,
    )
}

data class AutoProxyScanResult(
    val targetCountry: String,
    val verifiedNodes: List<PublicProxyCandidate>,
    val testedCount: Int,
    val errorMessage: String = "",
) {
    val bestNode: PublicProxyCandidate? get() = verifiedNodes.firstOrNull()
}

/**
 * Lightweight local loopback HTTP/CONNECT proxy relay on 127.0.0.1.
 * Translates Chromium WebView's standard HTTP CONNECT requests into upstream SOCKS5
 * (RFC 1928 + RFC 1929 auth + local DNS fallback) or authenticated HTTP CONNECT tunnels.
 * Eliminates Chromium WebView SOCKS5 remote-DNS failures and 407 proxy auth stalls.
 */
class LocalProxyRelay(private val upstream: ProxyServerProfile) {
    private val running = AtomicBoolean(true)
    private val serverSocket = ServerSocket(0, 64, InetAddress.getLoopbackAddress())
    private val executor: ExecutorService = Executors.newCachedThreadPool()

    val localPort: Int get() = serverSocket.localPort
    val localProxyRule: String get() = "http://127.0.0.1:$localPort"

    init {
        executor.execute {
            while (running.get() && !serverSocket.isClosed) {
                try {
                    val client = serverSocket.accept()
                    executor.execute { handleClient(client) }
                } catch (_: Exception) {
                    if (!running.get()) break
                }
            }
        }
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket.close() }
        runCatching { executor.shutdownNow() }
    }

    private fun handleClient(client: Socket) {
        var remote: Socket? = null
        try {
            client.soTimeout = 20_000
            client.tcpNoDelay = true
            val clientIn = BufferedInputStream(client.getInputStream())
            val clientOut = client.getOutputStream()

            val headerBlock = readHttpHeaderBlock(clientIn) ?: return
            val lines = headerBlock.split("\r\n")
            val requestLine = lines.firstOrNull()?.trim().orEmpty()
            val parts = requestLine.split(' ')
            if (parts.size < 2) return

            val method = parts[0].uppercase(Locale.US)
            val target = parts[1]

            if (method == "CONNECT") {
                val (dstHost, dstPort) = parseHostPort(target, defaultPort = 443) ?: return
                remote = openUpstreamTunnel(dstHost, dstPort)
                clientOut.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
                clientOut.flush()
                client.soTimeout = 0
                remote.soTimeout = 0
                pumpBidirectional(clientIn, clientOut, remote.getInputStream(), remote.getOutputStream())
            } else {
                // Absolute-URI HTTP request (e.g. GET http://example.com/path HTTP/1.1)
                val uri = runCatching { java.net.URI(target) }.getOrNull()
                val hostHeader = lines.firstOrNull { it.startsWith("Host:", ignoreCase = true) }
                    ?.substringAfter(':')?.trim().orEmpty()
                val hostPortRaw = uri?.authority?.takeIf { it.isNotBlank() } ?: hostHeader
                val (dstHost, dstPort) = parseHostPort(hostPortRaw, defaultPort = 80) ?: return

                if (upstream.protocol == ProxyProtocol.HTTP) {
                    remote = connectUpstreamSocket(10_000)
                    val remOut = remote.getOutputStream()
                    val filteredLines = lines.filterNot {
                        it.startsWith("Proxy-Connection:", ignoreCase = true) ||
                            it.startsWith("Proxy-Authorization:", ignoreCase = true)
                    }.toMutableList()
                    if (upstream.username.isNotBlank()) {
                        val token = Base64.getEncoder().encodeToString(
                            "${upstream.username.trim()}:${upstream.password}".toByteArray(StandardCharsets.UTF_8),
                        )
                        filteredLines.add("Proxy-Authorization: Basic $token")
                    }
                    filteredLines.add("Connection: close")
                    val rebuilt = filteredLines.joinToString("\r\n") + "\r\n\r\n"
                    remOut.write(rebuilt.toByteArray(StandardCharsets.US_ASCII))
                    remOut.flush()
                    client.soTimeout = 0
                    remote.soTimeout = 0
                    pumpBidirectional(clientIn, clientOut, remote.getInputStream(), remOut)
                } else {
                    remote = openUpstreamTunnel(dstHost, dstPort)
                    val remOut = remote.getOutputStream()
                    val pathWithQuery = buildString {
                        append(uri?.rawPath?.takeIf { it.isNotEmpty() } ?: "/")
                        uri?.rawQuery?.takeIf { it.isNotEmpty() }?.let { append("?").append(it) }
                    }
                    val ver = parts.getOrElse(2) { "HTTP/1.1" }
                    val rebuiltHeaders = mutableListOf("$method $pathWithQuery $ver")
                    lines.drop(1).forEach { line ->
                        if (line.isNotBlank() && !line.startsWith("Proxy-Connection:", ignoreCase = true)) {
                            rebuiltHeaders.add(line)
                        }
                    }
                    remOut.write((rebuiltHeaders.joinToString("\r\n") + "\r\n\r\n").toByteArray(StandardCharsets.US_ASCII))
                    remOut.flush()
                    client.soTimeout = 0
                    remote.soTimeout = 0
                    pumpBidirectional(clientIn, clientOut, remote.getInputStream(), remOut)
                }
            }
        } catch (_: Exception) {
            runCatching {
                client.getOutputStream().write(
                    "HTTP/1.1 502 Bad Gateway\r\n\r\n".toByteArray(StandardCharsets.US_ASCII),
                )
            }
        } finally {
            runCatching { remote?.close() }
            runCatching { client.close() }
        }
    }

    private fun connectUpstreamSocket(timeoutMs: Int): Socket {
        val upHost = upstream.cleanHost
        val upPort = upstream.port ?: 8080
        return Socket().apply {
            tcpNoDelay = true
            connect(InetSocketAddress(upHost, upPort), timeoutMs)
            soTimeout = 15_000
        }
    }

    private fun openUpstreamTunnel(dstHost: String, dstPort: Int): Socket {
        return if (upstream.protocol == ProxyProtocol.SOCKS5) {
            openSocks5Tunnel(dstHost, dstPort)
        } else {
            openHttpConnectTunnel(dstHost, dstPort)
        }
    }

    private fun openHttpConnectTunnel(dstHost: String, dstPort: Int): Socket {
        val sock = connectUpstreamSocket(10_000)
        try {
            val out = sock.getOutputStream()
            val input = BufferedInputStream(sock.getInputStream())
            val sb = StringBuilder()
            sb.append("CONNECT ").append(dstHost).append(":").append(dstPort).append(" HTTP/1.1\r\n")
            sb.append("Host: ").append(dstHost).append(":").append(dstPort).append("\r\n")
            if (upstream.username.isNotBlank()) {
                val token = Base64.getEncoder().encodeToString(
                    "${upstream.username.trim()}:${upstream.password}".toByteArray(StandardCharsets.UTF_8),
                )
                sb.append("Proxy-Authorization: Basic ").append(token).append("\r\n")
            }
            sb.append("\r\n")
            out.write(sb.toString().toByteArray(StandardCharsets.US_ASCII))
            out.flush()

            val respHeaders = readHttpHeaderBlock(input) ?: throw EOFException("Empty CONNECT response")
            val statusLine = respHeaders.lineSequence().firstOrNull().orEmpty()
            val code = statusLine.split(' ').getOrNull(1)?.toIntOrNull() ?: 0
            if (code !in 200..299) {
                throw IllegalStateException("Upstream proxy CONNECT failed: $statusLine")
            }
            return sock
        } catch (e: Exception) {
            runCatching { sock.close() }
            throw e
        }
    }

    private fun openSocks5Tunnel(dstHost: String, dstPort: Int): Socket {
        val sock = connectUpstreamSocket(10_000)
        try {
            val out = sock.getOutputStream()
            val input = sock.getInputStream()
            val hasAuth = upstream.username.isNotBlank()

            // Greeting: VER=5, NMETHODS, [NO_AUTH, USER_PASS]
            if (hasAuth) {
                out.write(byteArrayOf(0x05, 0x02, 0x00, 0x02))
            } else {
                out.write(byteArrayOf(0x05, 0x01, 0x00))
            }
            out.flush()

            val greet = readExactly(input, 2)
            if (greet[0] != 0x05.toByte()) throw IllegalStateException("Invalid SOCKS5 version")
            when (greet[1].toInt() and 0xFF) {
                0x00 -> Unit // No auth
                0x02 -> {
                    val userBytes = upstream.username.trim().toByteArray(StandardCharsets.UTF_8)
                    val passBytes = upstream.password.toByteArray(StandardCharsets.UTF_8)
                    val authPacket = ByteArray(3 + userBytes.size + passBytes.size)
                    authPacket[0] = 0x01
                    authPacket[1] = userBytes.size.toByte()
                    System.arraycopy(userBytes, 0, authPacket, 2, userBytes.size)
                    authPacket[2 + userBytes.size] = passBytes.size.toByte()
                    System.arraycopy(passBytes, 0, authPacket, 3 + userBytes.size, passBytes.size)
                    out.write(authPacket)
                    out.flush()
                    val authResp = readExactly(input, 2)
                    if (authResp[1] != 0x00.toByte()) throw IllegalStateException("SOCKS5 auth rejected")
                }
                else -> throw IllegalStateException("Unsupported SOCKS5 auth method")
            }

            // CONNECT request: try domain (0x03), or IPv4 (0x01) if literal IPv4
            val ipv4 = runCatching {
                val addr = InetAddress.getByName(dstHost)
                if (dstHost.all { it.isDigit() || it == '.' } && addr is Inet4Address) addr.address else null
            }.getOrNull()

            val reqPacket = if (ipv4 != null) {
                byteArrayOf(
                    0x05, 0x01, 0x00, 0x01,
                    ipv4[0], ipv4[1], ipv4[2], ipv4[3],
                    ((dstPort shr 8) and 0xFF).toByte(),
                    (dstPort and 0xFF).toByte(),
                )
            } else {
                val hostBytes = dstHost.toByteArray(StandardCharsets.US_ASCII)
                ByteArray(7 + hostBytes.size).apply {
                    this[0] = 0x05
                    this[1] = 0x01
                    this[2] = 0x00
                    this[3] = 0x03
                    this[4] = hostBytes.size.toByte()
                    System.arraycopy(hostBytes, 0, this, 5, hostBytes.size)
                    this[5 + hostBytes.size] = ((dstPort shr 8) and 0xFF).toByte()
                    this[6 + hostBytes.size] = (dstPort and 0xFF).toByte()
                }
            }
            out.write(reqPacket)
            out.flush()

            val replyHead = readExactly(input, 4)
            if (replyHead[1] != 0x00.toByte()) {
                throw IllegalStateException("SOCKS5 CONNECT rejected code=${replyHead[1].toInt() and 0xFF}")
            }
            when (replyHead[3].toInt() and 0xFF) {
                0x01 -> readExactly(input, 4 + 2)
                0x04 -> readExactly(input, 16 + 2)
                0x03 -> {
                    val len = input.read()
                    if (len < 0) throw EOFException()
                    readExactly(input, len + 2)
                }
                else -> throw IllegalStateException("Unknown SOCKS5 ATYP")
            }
            return sock
        } catch (e: Exception) {
            runCatching { sock.close() }
            throw e
        }
    }

    private fun readExactly(input: InputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var off = 0
        while (off < count) {
            val n = input.read(buf, off, count - off)
            if (n < 0) throw EOFException("Unexpected EOF")
            off += n
        }
        return buf
    }

    private fun readHttpHeaderBlock(input: BufferedInputStream): String? {
        val bytes = ArrayList<Byte>(512)
        var state = 0
        while (bytes.size < 16384) {
            val b = input.read()
            if (b == -1) return null
            bytes.add(b.toByte())
            state = when (state) {
                0 -> if (b == '\r'.code) 1 else 0
                1 -> if (b == '\n'.code) 2 else if (b == '\r'.code) 1 else 0
                2 -> if (b == '\r'.code) 3 else 0
                3 -> if (b == '\n'.code) {
                    val arr = bytes.toByteArray()
                    return String(arr, 0, arr.size - 4, StandardCharsets.US_ASCII)
                } else if (b == '\r'.code) 1 else 0
                else -> 0
            }
        }
        return null
    }

    private fun parseHostPort(raw: String, defaultPort: Int): Pair<String, Int>? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return if (trimmed.startsWith('[')) {
            val endBracket = trimmed.indexOf(']')
            if (endBracket <= 0) return null
            val host = trimmed.substring(1, endBracket)
            val portPart = trimmed.substring(endBracket + 1).removePrefix(":")
            host to (portPart.toIntOrNull() ?: defaultPort)
        } else {
            val idx = trimmed.lastIndexOf(':')
            if (idx > 0) {
                val host = trimmed.substring(0, idx)
                val port = trimmed.substring(idx + 1).toIntOrNull() ?: defaultPort
                host to port
            } else {
                trimmed to defaultPort
            }
        }
    }

    private fun pumpBidirectional(
        in1: InputStream,
        out1: OutputStream,
        in2: InputStream,
        out2: OutputStream,
    ) {
        val f = executor.submit { copyLoop(in1, out2) }
        copyLoop(in2, out1)
        runCatching { f.get(3, TimeUnit.SECONDS) }
    }

    private fun copyLoop(input: InputStream, output: OutputStream) {
        val buf = ByteArray(16384)
        try {
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                output.write(buf, 0, n)
                output.flush()
            }
        } catch (_: Exception) {
        } finally {
            runCatching { output.flush() }
        }
    }
}

object NetworkProxyRepository {
    private const val CONFIG_FILE_NAME = "network_proxy_config.json"
    private const val VERIFIED_NODES_FILE_NAME = "verified_proxy_nodes.json"
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private fun configFile(context: Context): File =
        File(context.applicationContext.filesDir, CONFIG_FILE_NAME)

    private fun verifiedNodesFile(context: Context): File =
        File(context.applicationContext.filesDir, VERIFIED_NODES_FILE_NAME)

    fun load(context: Context): NetworkProxyConfig = runCatching {
        val file = configFile(context)
        if (!file.exists()) return@runCatching NetworkProxyConfig()
        val json = JSONObject(file.readText())
        val profilesMap = NetworkProxyConfig.defaultProfiles().toMutableMap()
        json.optJSONObject("profiles")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val p = obj.optJSONObject(key) ?: continue
                profilesMap[key] = ProxyServerProfile(
                    regionKey = key,
                    host = p.optString("host", ""),
                    portText = p.optString("portText", ""),
                    username = p.optString("username", ""),
                    password = p.optString("password", ""),
                    protocol = ProxyProtocol.fromName(p.optString("protocol", ProxyProtocol.HTTP.name)),
                )
            }
        }
        NetworkProxyConfig(
            selectedRegion = RegionProfile.fromKey(json.optString("selectedRegion", RegionProfile.DEFAULT.key)),
            lockTimeZone = json.optBoolean("lockTimeZone", false),
            customTimeZoneId = json.optString("customTimeZoneId", "America/New_York"),
            spoofLocale = json.optBoolean("spoofLocale", true),
            spoofGeolocation = json.optBoolean("spoofGeolocation", true),
            proxyEnabled = json.optBoolean("proxyEnabled", false),
            bypassLocal = json.optBoolean("bypassLocal", true),
            autoFailoverEnabled = json.optBoolean("autoFailoverEnabled", true),
            isAutoProxyActive = json.optBoolean("isAutoProxyActive", false),
            lastAutoNodeLabel = json.optString("lastAutoNodeLabel", ""),
            profiles = profilesMap,
            updatedAtMs = json.optLong("updatedAtMs", 0L),
        )
    }.getOrDefault(NetworkProxyConfig())

    fun save(context: Context, config: NetworkProxyConfig) {
        val stamp = System.currentTimeMillis()
        val toSave = config.copy(updatedAtMs = stamp)
        runCatching {
            val profilesJson = JSONObject()
            toSave.profiles.forEach { (key, profile) ->
                profilesJson.put(
                    key,
                    JSONObject().apply {
                        put("host", profile.host.trim())
                        put("portText", profile.portText.trim())
                        put("username", profile.username.trim())
                        put("password", profile.password)
                        put("protocol", profile.protocol.name)
                    },
                )
            }
            val root = JSONObject().apply {
                put("selectedRegion", toSave.selectedRegion.key)
                put("lockTimeZone", toSave.lockTimeZone)
                put("customTimeZoneId", toSave.customTimeZoneId.trim())
                put("spoofLocale", toSave.spoofLocale)
                put("spoofGeolocation", toSave.spoofGeolocation)
                put("proxyEnabled", toSave.proxyEnabled)
                put("bypassLocal", toSave.bypassLocal)
                put("autoFailoverEnabled", toSave.autoFailoverEnabled)
                put("isAutoProxyActive", toSave.isAutoProxyActive)
                put("lastAutoNodeLabel", toSave.lastAutoNodeLabel)
                put("updatedAtMs", stamp)
                put("profiles", profilesJson)
            }
            val file = configFile(context)
            val tmp = File(file.parentFile, "$CONFIG_FILE_NAME.tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(file)) {
                file.writeText(root.toString())
                tmp.delete()
            }
        }
    }

    fun loadVerifiedNodes(context: Context): List<PublicProxyCandidate> = runCatching {
        val file = verifiedNodesFile(context)
        if (!file.exists()) return@runCatching emptyList()
        val arr = JSONArray(file.readText())
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val host = obj.optString("host", "").trim()
                val port = obj.optInt("port", -1)
                if (host.isEmpty() || port !in 1..65535) continue
                add(
                    PublicProxyCandidate(
                        host = host,
                        port = port,
                        countryCode = obj.optString("countryCode", "US"),
                        protocol = ProxyProtocol.fromName(obj.optString("protocol", ProxyProtocol.HTTP.name)),
                        source = obj.optString("source", "Auto"),
                        latencyMs = obj.optLong("latencyMs", 0L),
                        verifiedIp = obj.optString("verifiedIp", ""),
                        verifiedCity = obj.optString("verifiedCity", ""),
                        verifiedTimeZone = obj.optString("verifiedTimeZone", ""),
                        isp = obj.optString("isp", ""),
                        museVerified = obj.optBoolean("museVerified", true),
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())

    fun saveVerifiedNodes(context: Context, nodes: List<PublicProxyCandidate>) {
        runCatching {
            val arr = JSONArray()
            nodes.take(15).forEach { node ->
                arr.put(
                    JSONObject().apply {
                        put("host", node.host)
                        put("port", node.port)
                        put("countryCode", node.countryCode)
                        put("protocol", node.protocol.name)
                        put("source", node.source)
                        put("latencyMs", node.latencyMs)
                        put("verifiedIp", node.verifiedIp)
                        put("verifiedCity", node.verifiedCity)
                        put("verifiedTimeZone", node.verifiedTimeZone)
                        put("isp", node.isp)
                        put("museVerified", node.museVerified)
                    },
                )
            }
            val file = verifiedNodesFile(context)
            val tmp = File(file.parentFile, "$VERIFIED_NODES_FILE_NAME.tmp")
            tmp.writeText(arr.toString())
            if (!tmp.renameTo(file)) {
                file.writeText(arr.toString())
                tmp.delete()
            }
        }
    }

    fun isDeviceVpnActive(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching false
        val active = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
        caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }.getOrDefault(false)

    /**
     * Checks public exit IP/location AND verifies actual end-to-end internet connectivity
     * to https://muse.ai/ and Google login endpoints through the exact configured proxy.
     * Note: If SOCKS5 or HTTP auth is used, probes through LocalProxyRelay identically to WebView!
     */
    suspend fun checkPublicIp(proxyProfile: ProxyServerProfile? = null): IpCheckResult =
        withContext(Dispatchers.IO) {
            val useProxy = proxyProfile != null && proxyProfile.isValid
            var relay: LocalProxyRelay? = null
            try {
                val client = if (useProxy && proxyProfile != null) {
                    if (proxyProfile.protocol == ProxyProtocol.SOCKS5 || proxyProfile.username.isNotBlank()) {
                        relay = LocalProxyRelay(proxyProfile)
                        buildLocalRelayClient(relay.localPort, timeoutSec = 10L)
                    } else {
                        buildClient(proxyProfile)
                    }
                } else {
                    buildClient(null)
                }

                val ipBase = fetchIpMetadata(client, useProxy)
                if (!ipBase.isSuccess) {
                    return@withContext ipBase
                }

                val museOk = probeEndpoint(client, "https://muse.ai/", requireHtmlBody = true)
                val googleOk = probeEndpoint(client, "https://www.google.com/generate_204", requireHtmlBody = false) ||
                    probeEndpoint(client, "https://accounts.google.com/", requireHtmlBody = false)

                ipBase.copy(
                    museReachable = museOk,
                    googleReachable = googleOk,
                    errorMessage = if (!museOk) {
                        "Proxy hanya tembus cek IP, namun tidak ada internet/diblokir ke muse.ai. Ganti server lain!"
                    } else {
                        ""
                    },
                )
            } finally {
                relay?.stop()
            }
        }

    private fun fetchIpMetadata(client: OkHttpClient, useProxy: Boolean): IpCheckResult {
        val start = System.currentTimeMillis()
        try {
            val req = Request.Builder()
                .url("https://ipwho.is/")
                .header("Accept", "application/json")
                .header("User-Agent", "MusengNetworkCheck/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                if (!resp.isSuccessful) {
                    return fallbackCloudflareTrace(client, start, useProxy)
                }
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                if (json.has("success") && !json.optBoolean("success", true)) {
                    return fallbackCloudflareTrace(client, start, useProxy)
                }
                val tzObj = json.optJSONObject("timezone")
                val connObj = json.optJSONObject("connection")
                return IpCheckResult(
                    isSuccess = true,
                    ip = json.optString("ip", ""),
                    country = json.optString("country", ""),
                    countryCode = json.optString("country_code", ""),
                    city = json.optString("city", ""),
                    timeZone = tzObj?.optString("id", "").orEmpty(),
                    isp = connObj?.optString("isp", "").orEmpty(),
                    latencyMs = latency,
                    usedProxy = useProxy,
                )
            }
        } catch (_: Exception) {
            return fallbackCloudflareTrace(client, start, useProxy)
        }
    }

    private fun probeEndpoint(
        client: OkHttpClient,
        url: String,
        requireHtmlBody: Boolean,
    ): Boolean = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .build()
        client.newCall(req).execute().use { resp ->
            val code = resp.code
            if (code !in 200..399) return@use false
            if (!requireHtmlBody) return@use true
            val snippet = resp.body?.charStream()?.let { reader ->
                val buf = CharArray(1024)
                val n = reader.read(buf)
                if (n > 0) String(buf, 0, n) else ""
            }.orEmpty()
            // Reject captive/proxy error pages disguised as 200 OK
            val low = snippet.lowercase(Locale.US)
            val looksLikeProxyBlock = low.contains("proxy error") ||
                low.contains("access denied") && low.contains("squid") ||
                low.contains("err_tunnel")
            snippet.isNotBlank() && !looksLikeProxyBlock
        }
    }.getOrDefault(false)

    private fun fallbackCloudflareTrace(client: OkHttpClient, startMs: Long, usedProxy: Boolean): IpCheckResult =
        try {
            val req = Request.Builder()
                .url("https://www.cloudflare.com/cdn-cgi/trace")
                .header("User-Agent", BROWSER_UA)
                .build()
            client.newCall(req).execute().use { resp ->
                val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                if (!resp.isSuccessful) return@use fallbackIpify(client, startMs, usedProxy)
                val map = parseCloudflareTrace(resp.body?.string().orEmpty())
                val ip = map["ip"].orEmpty()
                val cc = map["loc"].orEmpty().uppercase(Locale.US)
                if (ip.isBlank()) {
                    fallbackIpify(client, startMs, usedProxy)
                } else {
                    val region = regionForVerifiedNode(cc, "")
                    IpCheckResult(
                        isSuccess = true,
                        ip = ip,
                        country = when (cc) {
                            "SG" -> "Singapore"
                            "US" -> "United States"
                            "ID" -> "Indonesia"
                            else -> cc
                        },
                        countryCode = cc,
                        timeZone = if (cc == "SG" || cc == "US") region.defaultTimeZoneId else "",
                        latencyMs = latency,
                        usedProxy = usedProxy,
                    )
                }
            }
        } catch (_: Exception) {
            fallbackIpify(client, startMs, usedProxy)
        }

    private fun parseCloudflareTrace(text: String): Map<String, String> =
        text.lineSequence()
            .mapNotNull { line ->
                val idx = line.indexOf('=')
                if (idx <= 0) null else line.substring(0, idx).trim() to line.substring(idx + 1).trim()
            }
            .toMap()

    private fun fallbackIpify(client: OkHttpClient, startMs: Long, usedProxy: Boolean): IpCheckResult =
        try {
            val req = Request.Builder()
                .url("https://api.ipify.org?format=json")
                .build()
            client.newCall(req).execute().use { resp ->
                val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val body = resp.body?.string().orEmpty()
                val ip = JSONObject(body).optString("ip", "")
                if (ip.isBlank()) {
                    IpCheckResult(false, latencyMs = latency, usedProxy = usedProxy, errorMessage = "Gagal membaca alamat IP.")
                } else {
                    IpCheckResult(true, ip = ip, latencyMs = latency, usedProxy = usedProxy)
                }
            }
        } catch (e: Exception) {
            IpCheckResult(
                isSuccess = false,
                latencyMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
                usedProxy = usedProxy,
                errorMessage = e.localizedMessage?.take(120) ?: "Tidak ada koneksi internet.",
            )
        }

    fun regionForVerifiedNode(countryCode: String, tzId: String): RegionProfile {
        val cc = countryCode.uppercase(Locale.US)
        if (cc == "SG") return RegionProfile.SINGAPORE
        if (cc == "US") {
            val lowTz = tzId.lowercase(Locale.US)
            return if (lowTz.contains("los_angeles") || lowTz.contains("pacific") || lowTz.contains("phoenix") || lowTz.contains("denver")) {
                RegionProfile.US_WEST
            } else {
                RegionProfile.US_EAST
            }
        }
        return RegionProfile.CUSTOM
    }

    /**
     * Fetches live public HTTP/HTTPS & SOCKS5 proxies for SG or US from 4 independent sources,
     * filters with a fast TCP probe, then performs strict Stage-2 END-TO-END verification:
     * 1. Cloudflare trace (confirms exit IP & country matches SG/US)
     * 2. Real HTTPS GET to https://muse.ai/ (confirms Muse AI actually loads!)
     * 3. Real HTTPS GET to https://www.google.com/generate_204 (confirms Google Login/internet works!)
     */
    suspend fun fetchAndVerifyBestProxy(
        targetCountry: String,
        excludeKeys: Set<String> = emptySet(),
        maxCandidatesToTest: Int = 140,
        onProgress: (String) -> Unit = {},
    ): AutoProxyScanResult = withContext(Dispatchers.IO) {
        val cc = targetCountry.uppercase(Locale.US).let { if (it == "SG") "SG" else "US" }
        val countryLabel = if (cc == "SG") "Singapura (SG)" else "Amerika (US)"
        onProgress("Mengambil daftar server $countryLabel (4 sumber)...")

        val rawCandidates = fetchCandidatesFromPublicApis(cc)
        if (rawCandidates.isEmpty()) {
            return@withContext AutoProxyScanResult(
                targetCountry = cc,
                verifiedNodes = emptyList(),
                testedCount = 0,
                errorMessage = "Gagal mengunduh daftar server $countryLabel. Periksa koneksi internet lalu coba lagi.",
            )
        }

        val deduped = rawCandidates
            .filterNot { it.key in excludeKeys }
            .distinctBy { "${it.host}:${it.port}:${it.protocol.name}" }
            .sortedBy { if (it.protocol == ProxyProtocol.HTTP) 0 else 1 }
            .take(maxCandidatesToTest)

        if (deduped.isEmpty()) {
            return@withContext AutoProxyScanResult(
                targetCountry = cc,
                verifiedNodes = emptyList(),
                testedCount = 0,
                errorMessage = "Belum ada kandidat server $countryLabel baru. Coba scan lagi sebentar lagi.",
            )
        }

        // Stage 1: ultra-fast parallel TCP port reachability probe
        onProgress("Tes ping cepat ${deduped.size} node $countryLabel...")
        val tcpSemaphore = Semaphore(18)
        val reachable = coroutineScope {
            deduped.map { candidate ->
                async {
                    tcpSemaphore.withPermit {
                        val ms = quickTcpPing(candidate.host, candidate.port, timeoutMs = 1600)
                        if (ms > 0L) candidate.copy(latencyMs = ms) else null
                    }
                }
            }.awaitAll().filterNotNull().sortedWith(
                compareBy<PublicProxyCandidate> { if (it.protocol == ProxyProtocol.HTTP) 0 else 1 }
                    .thenBy { it.latencyMs },
            )
        }

        if (reachable.isEmpty()) {
            return@withContext AutoProxyScanResult(
                targetCountry = cc,
                verifiedNodes = emptyList(),
                testedCount = deduped.size,
                errorMessage = "Dari ${deduped.size} server $countryLabel, tidak ada port yang merespons. Ketuk lagi untuk scan daftar baru.",
            )
        }

        // Stage 2: strict end-to-end tunnel verification (Cloudflare IP + https://muse.ai/ + Google 204)
        val httpsPool = reachable.take(48)
        onProgress("${reachable.size} node hidup • Uji akses Muse AI & Google ($countryLabel)...")
        val httpsSemaphore = Semaphore(10)
        val verified = coroutineScope {
            httpsPool.map { candidate ->
                async {
                    httpsSemaphore.withPermit {
                        verifyProxyEndToEnd(candidate, cc)
                    }
                }
            }.awaitAll().filterNotNull().sortedWith(
                compareBy<PublicProxyCandidate> { if (it.protocol == ProxyProtocol.HTTP) 0 else 1 }
                    .thenBy { it.latencyMs },
            )
        }

        if (verified.isEmpty()) {
            AutoProxyScanResult(
                targetCountry = cc,
                verifiedNodes = emptyList(),
                testedCount = httpsPool.size,
                errorMessage = "${reachable.size} node merespons ping, namun tidak ada yang bisa membuka muse.ai & Google Login saat ini. Coba negara lain ($countryLabel <-> ${if (cc == "SG") "US" else "SG"}) atau pakai proxy pribadi.",
            )
        } else {
            AutoProxyScanResult(
                targetCountry = cc,
                verifiedNodes = verified,
                testedCount = deduped.size,
            )
        }
    }

    private fun quickTcpPing(host: String, port: Int, timeoutMs: Int): Long =
        try {
            val start = System.currentTimeMillis()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            (System.currentTimeMillis() - start).coerceAtLeast(1L)
        } catch (_: Exception) {
            -1L
        }

    private suspend fun fetchCandidatesFromPublicApis(cc: String): List<PublicProxyCandidate> = coroutineScope {
        val ccLow = cc.lowercase(Locale.US)
        val directClient = OkHttpClient.Builder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(9, TimeUnit.SECONDS)
            .build()

        val proxyScrapeV4 = async(Dispatchers.IO) {
            runCatching {
                val url = "https://api.proxyscrape.com/v4/free-proxy-list/get?request=display_proxies&format=json&country=$ccLow"
                val req = Request.Builder().url(url).header("User-Agent", BROWSER_UA).build()
                directClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList<PublicProxyCandidate>()
                    val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("proxies") ?: return@use emptyList()
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            if (obj.has("alive") && !obj.optBoolean("alive", true)) continue
                            val ip = obj.optString("ip", "").trim()
                            val port = obj.optInt("port", -1)
                            if (ip.isEmpty() || port !in 1..65535) continue
                            val protoStr = obj.optString("protocol", "http").lowercase(Locale.US)
                            val proto = when {
                                protoStr.startsWith("socks5") -> ProxyProtocol.SOCKS5
                                protoStr.startsWith("http") -> ProxyProtocol.HTTP
                                else -> continue
                            }
                            val ipData = obj.optJSONObject("ip_data")
                            add(
                                PublicProxyCandidate(
                                    host = ip,
                                    port = port,
                                    countryCode = cc,
                                    protocol = proto,
                                    source = "ProxyScrape",
                                    verifiedCity = ipData?.optString("city", "").orEmpty(),
                                    verifiedTimeZone = ipData?.optString("timezone", "").orEmpty(),
                                    isp = ipData?.optString("isp", "").orEmpty(),
                                ),
                            )
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

        val proxiflyCdn = async(Dispatchers.IO) {
            fetchProxiflyList(
                directClient,
                BROWSER_UA,
                "https://cdn.jsdelivr.net/gh/proxifly/free-proxy-list@main/proxies/countries/$cc/data.json",
                cc,
                "Proxifly",
            )
        }

        val proxiflyRaw = async(Dispatchers.IO) {
            fetchProxiflyList(
                directClient,
                BROWSER_UA,
                "https://raw.githubusercontent.com/proxifly/free-proxy-list/main/proxies/countries/$cc/data.json",
                cc,
                "GitHub",
            )
        }

        val geoNode = async(Dispatchers.IO) {
            runCatching {
                val url = "https://proxylist.geonode.com/api/proxy-list?limit=60&page=1&sort_by=lastChecked&sort_type=desc&country=$cc&protocols=http%2Chttps%2Csocks5"
                val req = Request.Builder().url(url).header("User-Agent", BROWSER_UA).build()
                directClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList<PublicProxyCandidate>()
                    val data = JSONObject(resp.body?.string().orEmpty()).optJSONArray("data") ?: return@use emptyList()
                    buildList {
                        for (i in 0 until data.length()) {
                            val obj = data.optJSONObject(i) ?: continue
                            val ip = obj.optString("ip", "").trim()
                            val port = obj.optString("port", "").toIntOrNull() ?: continue
                            if (ip.isEmpty() || port !in 1..65535) continue
                            val protos = obj.optJSONArray("protocols")
                            val hasHttp = (0 until (protos?.length() ?: 0)).any {
                                protos?.optString(it)?.lowercase(Locale.US)?.startsWith("http") == true
                            }
                            val proto = if (hasHttp) ProxyProtocol.HTTP else ProxyProtocol.SOCKS5
                            add(
                                PublicProxyCandidate(
                                    host = ip,
                                    port = port,
                                    countryCode = cc,
                                    protocol = proto,
                                    source = "GeoNode",
                                    verifiedCity = obj.optString("city", ""),
                                    isp = obj.optString("isp", ""),
                                ),
                            )
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

        listOf(proxyScrapeV4, proxiflyCdn, proxiflyRaw, geoNode)
            .awaitAll()
            .flatten()
    }

    private fun fetchProxiflyList(
        client: OkHttpClient,
        userAgent: String,
        url: String,
        cc: String,
        sourceName: String,
    ): List<PublicProxyCandidate> = runCatching {
        val req = Request.Builder().url(url).header("User-Agent", userAgent).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList()
            val arr = JSONArray(resp.body?.string().orEmpty())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val ip = obj.optString("ip", "").trim()
                    val port = obj.optInt("port", -1)
                    if (ip.isEmpty() || port !in 1..65535) continue
                    val protoStr = obj.optString("protocol", "http").lowercase(Locale.US)
                    val proto = when {
                        protoStr.startsWith("socks5") -> ProxyProtocol.SOCKS5
                        protoStr.startsWith("http") -> ProxyProtocol.HTTP
                        else -> continue
                    }
                    val geo = obj.optJSONObject("geolocation")
                    add(
                        PublicProxyCandidate(
                            host = ip,
                            port = port,
                            countryCode = cc,
                            protocol = proto,
                            source = sourceName,
                            verifiedCity = geo?.optString("city", "").orEmpty(),
                        ),
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

    /**
     * Strict 3-step verification through the exact same relay/proxy stack used by WebView:
     * 1) Cloudflare trace confirms HTTPS CONNECT & exit country matches expectedCountry.
     * 2) Google 204 confirms real internet + Google OAuth routing works.
     * 3) https://muse.ai/ confirms Muse AI actually loads over HTTPS without timeout or proxy block.
     */
    private fun verifyProxyEndToEnd(candidate: PublicProxyCandidate, expectedCountry: String): PublicProxyCandidate? {
        var relay: LocalProxyRelay? = null
        return runCatching {
            val client = if (candidate.protocol == ProxyProtocol.SOCKS5) {
                relay = LocalProxyRelay(candidate.toServerProfile(expectedCountry))
                buildLocalRelayClient(relay.localPort, timeoutSec = 6L)
            } else {
                OkHttpClient.Builder()
                    .connectTimeout(5, TimeUnit.SECONDS)
                    .readTimeout(6, TimeUnit.SECONDS)
                    .writeTimeout(5, TimeUnit.SECONDS)
                    .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress(candidate.host, candidate.port)))
                    .build()
            }

            // Step 1: Verify exit IP & country via Cloudflare trace
            val traceReq = Request.Builder()
                .url("https://www.cloudflare.com/cdn-cgi/trace")
                .header("User-Agent", BROWSER_UA)
                .build()
            var exitIp = ""
            var exitCountry = ""
            client.newCall(traceReq).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val trace = parseCloudflareTrace(resp.body?.string().orEmpty())
                exitIp = trace["ip"].orEmpty().trim()
                exitCountry = trace["loc"].orEmpty().uppercase(Locale.US).trim()
            }
            if (exitIp.isEmpty()) return@runCatching null
            if (exitCountry.isNotEmpty() && exitCountry != expectedCountry) return@runCatching null

            // Step 2: Verify general internet + Google reachability (for Google OAuth login)
            val googleOk = probeEndpoint(client, "https://www.google.com/generate_204", requireHtmlBody = false) ||
                probeEndpoint(client, "https://accounts.google.com/", requireHtmlBody = false)
            if (!googleOk) return@runCatching null

            // Step 3: Verify https://muse.ai/ actually loads over HTTPS through this proxy
            val museStart = System.currentTimeMillis()
            val museOk = probeEndpoint(client, "https://muse.ai/", requireHtmlBody = true)
            if (!museOk) return@runCatching null
            val museLatency = (System.currentTimeMillis() - museStart).coerceAtLeast(1L)

            val defaultTz = regionForVerifiedNode(exitCountry.ifBlank { expectedCountry }, candidate.verifiedTimeZone).defaultTimeZoneId
            candidate.copy(
                countryCode = exitCountry.ifBlank { expectedCountry },
                latencyMs = museLatency,
                verifiedIp = exitIp,
                verifiedTimeZone = candidate.verifiedTimeZone.ifBlank { defaultTz },
                museVerified = true,
            )
        }.also {
            relay?.stop()
        }.getOrNull()
    }

    private fun buildLocalRelayClient(localPort: Int, timeoutSec: Long): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(timeoutSec, TimeUnit.SECONDS)
            .readTimeout(timeoutSec + 2L, TimeUnit.SECONDS)
            .writeTimeout(timeoutSec, TimeUnit.SECONDS)
            .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", localPort)))
            .build()

    private fun buildClient(proxyProfile: ProxyServerProfile?): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(9, TimeUnit.SECONDS)
            .readTimeout(11, TimeUnit.SECONDS)
            .writeTimeout(9, TimeUnit.SECONDS)
        if (proxyProfile != null && proxyProfile.isValid) {
            val cleanHost = proxyProfile.cleanHost
            val port = proxyProfile.port ?: 8080
            val proxyType = if (proxyProfile.protocol == ProxyProtocol.SOCKS5) Proxy.Type.SOCKS else Proxy.Type.HTTP
            builder.proxy(Proxy(proxyType, InetSocketAddress(cleanHost, port)))
            if (proxyProfile.username.isNotBlank() && proxyProfile.protocol == ProxyProtocol.HTTP) {
                builder.proxyAuthenticator { _, response ->
                    val credential = Credentials.basic(proxyProfile.username.trim(), proxyProfile.password)
                    response.request.newBuilder()
                        .header("Proxy-Authorization", credential)
                        .build()
                }
            }
        }
        return builder.build()
    }

    /**
     * Generates a self-contained JavaScript shim that locks the browser's reported Time Zone
     * (DST-accurate via Intl.DateTimeFormat), optional Locale, and optional Geolocation coordinates.
     * Note: This affects client-side JS APIs only; IP address requires an active Proxy or VPN.
     */
    fun buildTimeZoneLockScript(config: NetworkProxyConfig): String {
        if (!config.isTimeZoneLockActive && !config.spoofLocale && !config.spoofGeolocation) return ""
        val tzId = JSONObject.quote(config.activeTimeZoneId)
        val localeTag = JSONObject.quote(config.selectedRegion.localeTag)
        val langShort = config.selectedRegion.localeTag.substringBefore('-')
        val langsJson = JSONArray(listOf(config.selectedRegion.localeTag, langShort, "en")).toString()
        val doTz = config.isTimeZoneLockActive
        val doLocale = config.spoofLocale && config.selectedRegion != RegionProfile.DEFAULT
        val doGeo = config.spoofGeolocation &&
            config.selectedRegion != RegionProfile.DEFAULT &&
            config.selectedRegion != RegionProfile.CUSTOM
        val lat = config.selectedRegion.latitude
        val lng = config.selectedRegion.longitude

        return """
            (function() {
              if (window.__MUSENG_TZ_LOCK_APPLIED__ === $tzId) return;
              window.__MUSENG_TZ_LOCK_APPLIED__ = $tzId;
              try {
                if ($doTz) {
                  var LOCK_TZ = $tzId;
                  var origDTF = Intl.DateTimeFormat;
                  function computeOffsetMinutes(dateObj) {
                    try {
                      var utcStr = dateObj.toLocaleString('en-US', { timeZone: 'UTC' });
                      var tzStr = dateObj.toLocaleString('en-US', { timeZone: LOCK_TZ });
                      var utcDate = new Date(utcStr);
                      var tzDate = new Date(tzStr);
                      return Math.round((utcDate.getTime() - tzDate.getTime()) / 60000);
                    } catch (e) {
                      return 0;
                    }
                  }
                  var PatchedDTF = function(locales, options) {
                    var opts = Object.assign({}, options || {});
                    if (!opts.timeZone) opts.timeZone = LOCK_TZ;
                    return new origDTF(locales || ($doLocale ? $localeTag : undefined), opts);
                  };
                  PatchedDTF.prototype = origDTF.prototype;
                  PatchedDTF.supportedLocalesOf = origDTF.supportedLocalesOf;
                  Intl.DateTimeFormat = PatchedDTF;

                  var origResolved = origDTF.prototype.resolvedOptions;
                  origDTF.prototype.resolvedOptions = function() {
                    var res = origResolved.call(this);
                    res.timeZone = LOCK_TZ;
                    return res;
                  };

                  Date.prototype.getTimezoneOffset = function() {
                    return computeOffsetMinutes(this);
                  };

                  var origToLocaleString = Date.prototype.toLocaleString;
                  Date.prototype.toLocaleString = function(locales, options) {
                    var opts = Object.assign({}, options || {});
                    if (!opts.timeZone) opts.timeZone = LOCK_TZ;
                    return origToLocaleString.call(this, locales || ($doLocale ? $localeTag : undefined), opts);
                  };

                  var origToLocaleDateString = Date.prototype.toLocaleDateString;
                  Date.prototype.toLocaleDateString = function(locales, options) {
                    var opts = Object.assign({}, options || {});
                    if (!opts.timeZone) opts.timeZone = LOCK_TZ;
                    return origToLocaleDateString.call(this, locales || ($doLocale ? $localeTag : undefined), opts);
                  };

                  var origToLocaleTimeString = Date.prototype.toLocaleTimeString;
                  Date.prototype.toLocaleTimeString = function(locales, options) {
                    var opts = Object.assign({}, options || {});
                    if (!opts.timeZone) opts.timeZone = LOCK_TZ;
                    return origToLocaleTimeString.call(this, locales || ($doLocale ? $localeTag : undefined), opts);
                  };
                }
                if ($doLocale) {
                  Object.defineProperty(navigator, 'language', { get: function() { return $localeTag; }, configurable: true });
                  Object.defineProperty(navigator, 'languages', { get: function() { return $langsJson; }, configurable: true });
                }
                if ($doGeo && navigator.geolocation) {
                  var fakePos = function() {
                    return {
                      coords: {
                        latitude: $lat,
                        longitude: $lng,
                        accuracy: 25,
                        altitude: null,
                        altitudeAccuracy: null,
                        heading: null,
                        speed: null
                      },
                      timestamp: Date.now()
                    };
                  };
                  navigator.geolocation.getCurrentPosition = function(success) {
                    if (typeof success === 'function') setTimeout(function() { success(fakePos()); }, 15);
                  };
                  navigator.geolocation.watchPosition = function(success) {
                    if (typeof success === 'function') setTimeout(function() { success(fakePos()); }, 15);
                    return 1;
                  };
                }
              } catch (err) {}
            })();
        """.trimIndent()
    }
}
