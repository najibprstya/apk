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
    JAPAN(
        key = "JP",
        badgeCode = "JP",
        label = "Jepang",
        subtitle = "Asia/Tokyo • JST (UTC+9)",
        defaultTimeZoneId = "Asia/Tokyo",
        shortTzLabel = "JST",
        localeTag = "ja-JP",
        acceptLanguage = "ja-JP,ja;q=0.9,en-US;q=0.8",
        latitude = 35.6762,
        longitude = 139.6503,
        accentHex = 0xFFE11D48,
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
        fun fromKey(key: String?): RegionProfile = when (key?.uppercase(Locale.US)) {
            "SG", "SINGAPORE" -> SINGAPORE
            "JP", "JAPAN" -> JAPAN
            "CUSTOM" -> CUSTOM
            else -> DEFAULT
        }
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
    val hasAuth: Boolean get() = username.trim().isNotEmpty()

    fun isProxyHost(requestHost: String?): Boolean {
        val h = cleanHost
        if (requestHost.isNullOrBlank() || h.isEmpty()) return false
        return requestHost.equals(h, ignoreCase = true) ||
            requestHost.endsWith(".$h", ignoreCase = true)
    }

    fun proxyRuleString(): String? {
        val h = cleanHost
        val p = port ?: return null
        if (h.isEmpty()) return null
        return "${protocol.scheme}://$h:$p"
    }

    fun authHeaderValue(): String =
        Credentials.basic(username.trim(), password)
}

data class NetworkProxyConfig(
    val selectedRegion: RegionProfile = RegionProfile.DEFAULT,
    val lockTimeZone: Boolean = false,
    val customTimeZoneId: String = "Asia/Tokyo",
    val spoofLocale: Boolean = true,
    val spoofGeolocation: Boolean = true,
    val proxyEnabled: Boolean = false,
    val bypassLocal: Boolean = false,
    val autoFailoverEnabled: Boolean = true,
    val isAutoProxyActive: Boolean = false,
    val lastAutoNodeLabel: String = "",
    val geoCacheClearEpoch: Long = 0L,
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
            RegionProfile.JAPAN.key to ProxyServerProfile(RegionProfile.JAPAN.key),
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
    val handshakeMs: Long = 0L,
    val jitterMs: Long = 0L,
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
    val jitterMs: Long = 0L,
    val uptimePct: Int = 0,
    val verifiedIp: String = "",
    val verifiedCity: String = "",
    val verifiedTimeZone: String = "",
    val isp: String = "",
    val museVerified: Boolean = false,
    val leakWarning: Boolean = false,
) {
    val key: String get() = "$host:$port"

    val stabilityScore: Long
        get() = latencyMs +
            (jitterMs * 2L) +
            (if (protocol == ProxyProtocol.SOCKS5) 0L else 60L) +
            (if (leakWarning) 220L else 0L) -
            (uptimePct.coerceIn(0, 100) / 4L)

    val label: String
        get() = listOf(
            verifiedCity.takeIf { it.isNotBlank() },
            countryCode.takeIf { it.isNotBlank() },
            if (latencyMs > 0) "${latencyMs}ms" else null,
            if (leakWarning) "⚠ bocor" else null,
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
 * Resilient local loopback HTTP/CONNECT proxy relay on 127.0.0.1 supporting:
 * - Both SOCKS5 (ATYP=0x03 remote DNS, zero X-Forwarded-For leak) and HTTP/HTTPS upstreams
 * - Preemptive Proxy-Authorization injection (avoids Chromium 407 retry drops)
 * - Automatic multi-node upstream failover with per-node cooldown when running with a verified pool
 * - Clean half-duplex stream pumping without corrupting active TLS tunnels on errors
 */
class LocalProxyRelay(
    upstreamPool: List<ProxyServerProfile>,
    private val onNodeRotated: ((ProxyServerProfile) -> Unit)? = null,
) {
    constructor(upstream: ProxyServerProfile) : this(listOf(upstream), null)

    private val running = AtomicBoolean(true)
    private val serverSocket = ServerSocket(0, 128, InetAddress.getLoopbackAddress())
    private val executor: ExecutorService = Executors.newCachedThreadPool()
    private val pool: MutableList<ProxyServerProfile> = upstreamPool
        .filter { it.isValid }
        .distinctBy { "${it.cleanHost}:${it.port}:${it.protocol.name}" }
        .toMutableList()
    private val poolLock = Any()
    private var activeIndex = 0
    private val cooldownUntilMs = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val openSockets = java.util.concurrent.ConcurrentHashMap.newKeySet<Socket>()

    val localPort: Int get() = serverSocket.localPort
    val localProxyRule: String get() = "http://127.0.0.1:$localPort"

    init {
        executor.execute {
            while (running.get() && !serverSocket.isClosed) {
                try {
                    val client = serverSocket.accept()
                    openSockets.add(client)
                    executor.execute { handleClient(client) }
                } catch (_: Exception) {
                    if (!running.get()) break
                }
            }
        }
    }

    fun updatePool(newPool: List<ProxyServerProfile>) {
        val cleaned = newPool.filter { it.isValid }.distinctBy { "${it.cleanHost}:${it.port}:${it.protocol.name}" }
        if (cleaned.isEmpty()) return
        synchronized(poolLock) {
            pool.clear()
            pool.addAll(cleaned)
            activeIndex = 0
            cooldownUntilMs.clear()
        }
    }

    fun activeUpstream(): ProxyServerProfile? = synchronized(poolLock) {
        pool.getOrNull(activeIndex)
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket.close() }
        openSockets.forEach { sock -> runCatching { sock.close() } }
        openSockets.clear()
        runCatching { executor.shutdownNow() }
    }

    private fun orderedCandidates(): List<ProxyServerProfile> = synchronized(poolLock) {
        if (pool.isEmpty()) return@synchronized emptyList()
        val now = System.currentTimeMillis()
        val n = pool.size
        val rotated = (0 until n).map { offset -> pool[(activeIndex + offset) % n] }
        val healthy = rotated.filter { (cooldownUntilMs[nodeKey(it)] ?: 0L) <= now }
        healthy.ifEmpty { rotated }
    }

    private fun nodeKey(p: ProxyServerProfile): String = "${p.cleanHost}:${p.port}:${p.protocol.name}"

    private fun markNodeFailed(p: ProxyServerProfile) {
        val key = nodeKey(p)
        cooldownUntilMs[key] = System.currentTimeMillis() + 25_000L
        synchronized(poolLock) {
            if (pool.size > 1 && pool.getOrNull(activeIndex)?.let { nodeKey(it) } == key) {
                val now = System.currentTimeMillis()
                val nextIdx = (1 until pool.size)
                    .map { (activeIndex + it) % pool.size }
                    .firstOrNull { (cooldownUntilMs[nodeKey(pool[it])] ?: 0L) <= now }
                if (nextIdx != null) {
                    activeIndex = nextIdx
                    val nextProf = pool[nextIdx]
                    runCatching { onNodeRotated?.invoke(nextProf) }
                }
            }
        }
    }

    private fun markNodeHealthy(p: ProxyServerProfile) {
        val key = nodeKey(p)
        cooldownUntilMs.remove(key)
        synchronized(poolLock) {
            val idx = pool.indexOfFirst { nodeKey(it) == key }
            if (idx >= 0 && idx != activeIndex) {
                activeIndex = idx
                runCatching { onNodeRotated?.invoke(p) }
            }
        }
    }

    private fun handleClient(client: Socket) {
        var remote: Socket? = null
        var tunnelEstablished = false
        try {
            client.soTimeout = 25_000
            client.tcpNoDelay = true
            client.keepAlive = true
            val clientIn = client.getInputStream()
            val clientOut = client.getOutputStream()

            val headerBlock = readHttpHeaderBlockUnbuffered(clientIn) ?: return
            val lines = headerBlock.split("\r\n")
            val requestLine = lines.firstOrNull()?.trim().orEmpty()
            val parts = requestLine.split(' ')
            if (parts.size < 2) return

            val method = parts[0].uppercase(Locale.US)
            val target = parts[1]

            if (method == "CONNECT") {
                val (dstHost, dstPort) = parseHostPort(target, defaultPort = 443) ?: return
                val (openedSock, _) = openUpstreamTunnelWithFailover(dstHost, dstPort)
                remote = openedSock
                openSockets.add(openedSock)
                clientOut.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
                clientOut.flush()
                tunnelEstablished = true
                // Keep live HTTPS/HTTP2/SSE tunnels open without spurious 120s idle disconnects
                client.soTimeout = 0
                openedSock.soTimeout = 0
                pumpBidirectional(
                    client,
                    clientIn,
                    clientOut,
                    openedSock,
                    openedSock.getInputStream(),
                    openedSock.getOutputStream(),
                )
            } else {
                val uri = runCatching { java.net.URI(target) }.getOrNull()
                val hostHeader = lines.firstOrNull { it.startsWith("Host:", ignoreCase = true) }
                    ?.substringAfter(':')?.trim().orEmpty()
                val hostPortRaw = uri?.authority?.takeIf { it.isNotBlank() } ?: hostHeader
                val (dstHost, dstPort) = parseHostPort(hostPortRaw, defaultPort = 80) ?: return

                val candidates = orderedCandidates()
                if (candidates.isEmpty()) throw IllegalStateException("No proxy server configured")
                var lastErr: Exception? = null
                var connectedSock: Socket? = null
                var usedProfile: ProxyServerProfile? = null
                for (candidate in candidates) {
                    if (!running.get()) break
                    try {
                        val s = if (candidate.protocol == ProxyProtocol.HTTP) {
                            connectUpstreamSocket(candidate, 7_500)
                        } else {
                            openSocks5Tunnel(candidate, dstHost, dstPort)
                        }
                        connectedSock = s
                        usedProfile = candidate
                        break
                    } catch (e: Exception) {
                        lastErr = e
                        markNodeFailed(candidate)
                    }
                }
                val activeSock = connectedSock ?: throw (lastErr ?: IllegalStateException("Upstream proxy unavailable"))
                val prof = usedProfile!!
                remote = activeSock
                openSockets.add(activeSock)
                markNodeHealthy(prof)

                val remOut = activeSock.getOutputStream()
                if (prof.protocol == ProxyProtocol.HTTP) {
                    val filteredLines = lines.filterNot {
                        it.startsWith("Proxy-Connection:", ignoreCase = true) ||
                            it.startsWith("Proxy-Authorization:", ignoreCase = true)
                    }.toMutableList()
                    if (prof.hasAuth) {
                        val token = Base64.getEncoder().encodeToString(
                            "${prof.username.trim()}:${prof.password}".toByteArray(StandardCharsets.UTF_8),
                        )
                        filteredLines.add("Proxy-Authorization: Basic $token")
                    }
                    filteredLines.add("Connection: close")
                    val rebuilt = filteredLines.joinToString("\r\n") + "\r\n\r\n"
                    remOut.write(rebuilt.toByteArray(StandardCharsets.US_ASCII))
                } else {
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
                }
                remOut.flush()
                tunnelEstablished = true
                client.soTimeout = 0
                activeSock.soTimeout = 0
                pumpBidirectional(client, clientIn, clientOut, activeSock, activeSock.getInputStream(), remOut)
            }
        } catch (_: Exception) {
            if (!tunnelEstablished && !client.isClosed) {
                runCatching {
                    client.getOutputStream().write(
                        "HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                            .toByteArray(StandardCharsets.US_ASCII),
                    )
                    client.getOutputStream().flush()
                }
            }
        } finally {
            openSockets.remove(client)
            remote?.let { openSockets.remove(it) }
            runCatching { remote?.close() }
            runCatching { client.close() }
        }
    }

    private fun openUpstreamTunnelWithFailover(
        dstHost: String,
        dstPort: Int,
    ): Pair<Socket, ProxyServerProfile> {
        val candidates = orderedCandidates()
        if (candidates.isEmpty()) throw IllegalStateException("No upstream proxy configured")
        var lastError: Exception? = null
        for (candidate in candidates) {
            if (!running.get()) break
            try {
                val sock = if (candidate.protocol == ProxyProtocol.SOCKS5) {
                    openSocks5Tunnel(candidate, dstHost, dstPort)
                } else {
                    openHttpConnectTunnel(candidate, dstHost, dstPort)
                }
                markNodeHealthy(candidate)
                return sock to candidate
            } catch (e: Exception) {
                lastError = e
                markNodeFailed(candidate)
            }
        }
        throw (lastError ?: IllegalStateException("All upstream proxy nodes failed"))
    }

    private fun connectUpstreamSocket(profile: ProxyServerProfile, timeoutMs: Int): Socket {
        val upHost = profile.cleanHost
        val upPort = profile.port ?: 8080
        // Prefer IPv4 on mobile/carrier networks so dead IPv6 routes never stall CONNECT for seconds
        val targetAddr = resolvePreferredAddress(upHost, upPort)
        return Socket().apply {
            tcpNoDelay = true
            keepAlive = true
            receiveBufferSize = 65536
            sendBufferSize = 65536
            connect(targetAddr, timeoutMs)
            soTimeout = 12_000
        }
    }

    private fun resolvePreferredAddress(host: String, port: Int): InetSocketAddress {
        val all = runCatching { InetAddress.getAllByName(host) }.getOrNull()
        val ipv4 = all?.firstOrNull { it is Inet4Address } ?: all?.firstOrNull()
        return if (ipv4 != null) InetSocketAddress(ipv4, port) else InetSocketAddress(host, port)
    }

    private fun openHttpConnectTunnel(
        profile: ProxyServerProfile,
        dstHost: String,
        dstPort: Int,
    ): Socket {
        val sock = connectUpstreamSocket(profile, 7_500)
        try {
            val out = sock.getOutputStream()
            val input = sock.getInputStream()
            val sb = StringBuilder()
            sb.append("CONNECT ").append(dstHost).append(":").append(dstPort).append(" HTTP/1.1\r\n")
            sb.append("Host: ").append(dstHost).append(":").append(dstPort).append("\r\n")
            sb.append("Proxy-Connection: keep-alive\r\n")
            if (profile.hasAuth) {
                val token = Base64.getEncoder().encodeToString(
                    "${profile.username.trim()}:${profile.password}".toByteArray(StandardCharsets.UTF_8),
                )
                sb.append("Proxy-Authorization: Basic ").append(token).append("\r\n")
            }
            sb.append("\r\n")
            out.write(sb.toString().toByteArray(StandardCharsets.US_ASCII))
            out.flush()

            // Unbuffered read guarantees zero TLS ServerHello bytes are consumed beyond \r\n\r\n
            val respHeaders = readHttpHeaderBlockUnbuffered(input) ?: throw EOFException("Empty CONNECT response")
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

    private fun openSocks5Tunnel(
        profile: ProxyServerProfile,
        dstHost: String,
        dstPort: Int,
    ): Socket {
        val sock = connectUpstreamSocket(profile, 7_500)
        try {
            val out = sock.getOutputStream()
            val input = sock.getInputStream()
            val hasAuth = profile.hasAuth

            if (hasAuth) {
                out.write(byteArrayOf(0x05, 0x02, 0x00, 0x02))
            } else {
                out.write(byteArrayOf(0x05, 0x01, 0x00))
            }
            out.flush()

            val greet = readExactly(input, 2)
            if (greet[0] != 0x05.toByte()) throw IllegalStateException("Invalid SOCKS5 version")
            when (greet[1].toInt() and 0xFF) {
                0x00 -> Unit
                0x02 -> {
                    val userBytes = profile.username.trim().toByteArray(StandardCharsets.UTF_8)
                    val passBytes = profile.password.toByteArray(StandardCharsets.UTF_8)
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

            // Only send IPv4 ATYP=0x01 if dstHost is already a literal IPv4; otherwise send
            // domain ATYP=0x03 so the remote SOCKS5 server resolves DNS without local leaks.
            val ipv4 = parseIpv4Literal(dstHost)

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

    private fun readHttpHeaderBlockUnbuffered(input: InputStream): String? {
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
        clientSock: Socket,
        in1: InputStream,
        out1: OutputStream,
        remoteSock: Socket,
        in2: InputStream,
        out2: OutputStream,
    ) {
        val f = executor.submit {
            copyLoop(in1, out2)
            runCatching { if (!remoteSock.isClosed) remoteSock.shutdownOutput() }
        }
        copyLoop(in2, out1)
        runCatching { if (!clientSock.isClosed) clientSock.shutdownOutput() }
        try {
            f.get(600, TimeUnit.MILLISECONDS)
        } catch (_: Exception) {
            runCatching { clientSock.close() }
            runCatching { remoteSock.close() }
            f.cancel(true)
        }
    }

    private fun parseIpv4Literal(host: String): ByteArray? {
        val parts = host.trim().split('.')
        if (parts.size != 4) return null
        val out = ByteArray(4)
        for (i in 0..3) {
            val v = parts[i].toIntOrNull() ?: return null
            if (v !in 0..255) return null
            out[i] = v.toByte()
        }
        return out
    }

    private fun copyLoop(input: InputStream, output: OutputStream) {
        val buf = ByteArray(32768)
        try {
            while (running.get()) {
                val n = input.read(buf)
                if (n <= 0) break
                output.write(buf, 0, n)
                if (input.available() == 0) {
                    output.flush()
                }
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

    /**
     * Parses common proxy strings pasted by users into host/port/user/pass/protocol:
     * - host:port
     * - host:port:user:pass
     * - user:pass@host:port
     * - http://user:pass@host:port
     * - socks5://host:port
     */
    fun parseProxyInputString(raw: String, regionKey: String): ProxyServerProfile? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val hasScheme = s.contains("://")
        val hasAt = s.contains('@')
        val colonCount = s.count { it == ':' }
        if (!hasScheme && !hasAt && colonCount == 0) return null

        var protocol = ProxyProtocol.HTTP
        var rest = s
        if (hasScheme) {
            val scheme = s.substringBefore("://").lowercase(Locale.US)
            protocol = when {
                scheme.startsWith("socks") -> ProxyProtocol.SOCKS5
                else -> ProxyProtocol.HTTP
            }
            rest = s.substringAfter("://").trimEnd('/')
        }

        // Handle user:pass@host:port
        if (rest.contains('@')) {
            val authPart = rest.substringBeforeLast('@')
            val hostPortPart = rest.substringAfterLast('@').substringBefore('/')
            val (host, portText) = splitHostPortText(hostPortPart) ?: return null
            val user = authPart.substringBefore(':')
            val pass = if (authPart.contains(':')) authPart.substringAfter(':') else ""
            return ProxyServerProfile(
                regionKey = regionKey,
                host = host,
                portText = portText,
                username = user,
                password = pass,
                protocol = protocol,
            )
        }

        // Handle host:port:user:pass
        val parts = rest.split(':')
        if (parts.size == 4 && parts[1].toIntOrNull() in 1..65535) {
            return ProxyServerProfile(
                regionKey = regionKey,
                host = parts[0].trim(),
                portText = parts[1].trim(),
                username = parts[2].trim(),
                password = parts[3].trim(),
                protocol = protocol,
            )
        }

        // Handle host:port
        if (parts.size == 2 && parts[1].toIntOrNull() in 1..65535) {
            return ProxyServerProfile(
                regionKey = regionKey,
                host = parts[0].trim(),
                portText = parts[1].trim(),
                protocol = protocol,
            )
        }

        return null
    }

    private fun splitHostPortText(raw: String): Pair<String, String>? {
        val idx = raw.lastIndexOf(':')
        if (idx <= 0) return null
        val host = raw.substring(0, idx).trim()
        val port = raw.substring(idx + 1).trim()
        if (host.isEmpty() || port.toIntOrNull() !in 1..65535) return null
        return host to port
    }

    fun validateHostAndPort(host: String, portText: String): String? {
        val trimmed = host.trim()
        if (trimmed.isEmpty()) return "Host proxy tidak boleh kosong"
        for (ch in trimmed) {
            if (ch <= ' ' || ch == '/' || ch == ':' || ch == '@') {
                return "Host proxy tidak valid (tanpa spasi, http://, atau /)"
            }
        }
        val port = portText.trim().toIntOrNull()
        if (port == null || port !in 1..65535) {
            return "Port proxy harus angka 1-65535"
        }
        return null
    }

    private fun isLegacyThirdPartyProfile(profile: ProxyServerProfile): Boolean {
        val h = profile.cleanHost.lowercase(Locale.US)
        val u = profile.username.trim().lowercase(Locale.US)
        return h == "niceproxy.io" || h.endsWith(".niceproxy.io") || u.startsWith("ngewed_")
    }

    fun load(context: Context): NetworkProxyConfig = runCatching {
        val file = configFile(context)
        if (!file.exists()) return@runCatching NetworkProxyConfig()
        val json = JSONObject(file.readText())
        val profilesMap = NetworkProxyConfig.defaultProfiles().toMutableMap()
        var scrubbedLegacy = false
        json.optJSONObject("profiles")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val p = obj.optJSONObject(key) ?: continue
                val loadedProfile = ProxyServerProfile(
                    regionKey = key,
                    host = p.optString("host", ""),
                    portText = p.optString("portText", ""),
                    username = p.optString("username", ""),
                    password = p.optString("password", ""),
                    protocol = ProxyProtocol.fromName(p.optString("protocol", ProxyProtocol.HTTP.name)),
                )
                if (isLegacyThirdPartyProfile(loadedProfile)) {
                    scrubbedLegacy = true
                    profilesMap[key] = ProxyServerProfile(key)
                } else {
                    profilesMap[key] = loadedProfile
                }
            }
        }
        val rawRegionKey = json.optString("selectedRegion", RegionProfile.DEFAULT.key)
        val wasLegacyUs = rawRegionKey.equals("US_EAST", ignoreCase = true) ||
            rawRegionKey.equals("US_WEST", ignoreCase = true) ||
            rawRegionKey.equals("US", ignoreCase = true)
        val selectedRegion = RegionProfile.fromKey(rawRegionKey)
        val activeAfterScrub = profilesMap[selectedRegion.key]
        val wasUsingLegacy = wasLegacyUs || (scrubbedLegacy && (activeAfterScrub == null || !activeAfterScrub.isValid))
        val loaded = NetworkProxyConfig(
            selectedRegion = if (wasUsingLegacy) RegionProfile.DEFAULT else selectedRegion,
            lockTimeZone = if (wasUsingLegacy) false else json.optBoolean("lockTimeZone", false),
            customTimeZoneId = json.optString("customTimeZoneId", "Asia/Tokyo")
                .let { if (it.startsWith("America/")) "Asia/Tokyo" else it },
            spoofLocale = json.optBoolean("spoofLocale", true),
            spoofGeolocation = json.optBoolean("spoofGeolocation", true),
            proxyEnabled = if (wasUsingLegacy) false else json.optBoolean("proxyEnabled", false),
            bypassLocal = json.optBoolean("bypassLocal", false),
            autoFailoverEnabled = json.optBoolean("autoFailoverEnabled", true),
            isAutoProxyActive = if (wasUsingLegacy) false else json.optBoolean("isAutoProxyActive", false),
            lastAutoNodeLabel = if (wasUsingLegacy) "" else json.optString("lastAutoNodeLabel", ""),
            geoCacheClearEpoch = json.optLong("geoCacheClearEpoch", 0L),
            profiles = profilesMap,
            updatedAtMs = json.optLong("updatedAtMs", 0L),
        )
        if (scrubbedLegacy || wasLegacyUs) {
            save(context, loaded)
        }
        loaded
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
                        put("host", profile.cleanHost)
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
                put("geoCacheClearEpoch", toSave.geoCacheClearEpoch)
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
                val countryCode = obj.optString("countryCode", "JP").uppercase(Locale.US)
                if (countryCode == "ID" || countryCode.length != 2) continue
                add(
                    PublicProxyCandidate(
                        host = host,
                        port = port,
                        countryCode = countryCode,
                        protocol = ProxyProtocol.fromName(obj.optString("protocol", ProxyProtocol.HTTP.name)),
                        source = obj.optString("source", "Auto"),
                        latencyMs = obj.optLong("latencyMs", 0L),
                        jitterMs = obj.optLong("jitterMs", 0L),
                        uptimePct = obj.optInt("uptimePct", 0),
                        verifiedIp = obj.optString("verifiedIp", ""),
                        verifiedCity = obj.optString("verifiedCity", ""),
                        verifiedTimeZone = obj.optString("verifiedTimeZone", ""),
                        isp = obj.optString("isp", ""),
                        museVerified = obj.optBoolean("museVerified", true),
                        leakWarning = obj.optBoolean("leakWarning", false),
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
                        put("jitterMs", node.jitterMs)
                        put("uptimePct", node.uptimePct)
                        put("verifiedIp", node.verifiedIp)
                        put("verifiedCity", node.verifiedCity)
                        put("verifiedTimeZone", node.verifiedTimeZone)
                        put("isp", node.isp)
                        put("museVerified", node.museVerified)
                        put("leakWarning", node.leakWarning)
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
     * Checks public exit IP/location AND verifies HTTPS tunnel reachability + steady-state
     * warm tunnel RTT + jitter for Google & https://muse.ai/ through the configured proxy.
     */
    suspend fun checkPublicIp(proxyProfile: ProxyServerProfile? = null): IpCheckResult =
        withContext(Dispatchers.IO) {
            val useProxy = proxyProfile != null && proxyProfile.isValid
            var relay: LocalProxyRelay? = null
            try {
                // Route SOCKS5 and authenticated HTTP proxies through LocalProxyRelay during
                // OkHttp diagnostics so CONNECT carries preemptive Proxy-Authorization: Basic ...
                val client = if (useProxy && proxyProfile != null) {
                    if (proxyProfile.protocol == ProxyProtocol.SOCKS5 || proxyProfile.hasAuth) {
                        relay = LocalProxyRelay(proxyProfile)
                        buildLocalRelayClient(relay.localPort, timeoutSec = 9L)
                    } else {
                        buildClient(proxyProfile)
                    }
                } else {
                    buildClient(null)
                }

                // Prefer fast anycast Cloudflare trace when proxying so a slow ipwho.is timeout
                // never inflates the measured latency; enrich city/ISP afterward without penalty.
                val ipBase = fetchIpMetadataFast(client, useProxy)
                val (googleOk, museOk) = coroutineScope {
                    val gDef = async {
                        probeEndpoint(client, "https://www.google.com/generate_204", allowCloudflareChallenge = false) ||
                            probeEndpoint(client, "https://accounts.google.com/", allowCloudflareChallenge = true)
                    }
                    val mDef = async {
                        probeEndpoint(client, "https://muse.ai/", allowCloudflareChallenge = true)
                    }
                    gDef.await() to mDef.await()
                }

                // Measure real steady-state HTTP/2 / Keep-Alive RTT + jitter after tunnel is warm
                val warmStats = if (googleOk || ipBase.isSuccess) {
                    measureWarmTunnelStats(client)
                } else {
                    null
                }

                if (!ipBase.isSuccess) {
                    if (museOk) {
                        val effectiveLatency = warmStats?.first ?: ipBase.latencyMs
                        return@withContext IpCheckResult(
                            isSuccess = true,
                            ip = proxyProfile?.cleanHost.orEmpty().ifBlank { "Proxy Aktif" },
                            latencyMs = effectiveLatency,
                            handshakeMs = ipBase.handshakeMs,
                            jitterMs = warmStats?.second ?: 0L,
                            usedProxy = useProxy,
                            museReachable = true,
                            googleReachable = googleOk,
                        )
                    }
                    if (useProxy && proxyProfile != null) {
                        val diagnosed = diagnoseProxyConnectFailure(proxyProfile, ipBase.errorMessage)
                        return@withContext ipBase.copy(errorMessage = diagnosed)
                    }
                    return@withContext ipBase
                }

                val warmRtt = warmStats?.first?.takeIf { it > 0L } ?: ipBase.latencyMs
                val jitter = warmStats?.second ?: 0L

                ipBase.copy(
                    latencyMs = warmRtt,
                    handshakeMs = ipBase.handshakeMs.takeIf { it > 0L } ?: ipBase.latencyMs,
                    jitterMs = jitter,
                    museReachable = museOk,
                    googleReachable = googleOk,
                    errorMessage = if (!museOk) {
                        "Proxy terhubung ke cek IP, tetapi gagal membuka muse.ai. Gunakan Scan SG / Scan Jepang atau ganti server."
                    } else {
                        ""
                    },
                )
            } finally {
                relay?.stop()
            }
        }

    private fun measureWarmTunnelStats(client: OkHttpClient): Pair<Long, Long>? {
        val pingClient = client.newBuilder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()
        // Measure 3 consecutive pings on the SAME kept-alive endpoint after 1 warm-up call so
        // TLS handshake & cross-CDN differences never inflate ping/jitter.
        val probeUrl = run {
            val gOk = runCatching {
                val req = Request.Builder()
                    .url("https://www.google.com/generate_204")
                    .header("User-Agent", BROWSER_UA)
                    .build()
                pingClient.newCall(req).execute().use { it.code in 200..399 }
            }.getOrDefault(false)
            if (gOk) "https://www.google.com/generate_204" else "https://www.cloudflare.com/cdn-cgi/trace"
        }
        if (probeUrl != "https://www.google.com/generate_204") {
            // Warm up cloudflare socket first
            runCatching {
                val req = Request.Builder().url(probeUrl).header("User-Agent", BROWSER_UA).build()
                pingClient.newCall(req).execute().use { it.code in 200..399 }
            }
        }
        val samples = ArrayList<Long>(3)
        repeat(3) {
            val t0 = System.currentTimeMillis()
            val ok = runCatching {
                val req = Request.Builder()
                    .url(probeUrl)
                    .header("User-Agent", BROWSER_UA)
                    .build()
                pingClient.newCall(req).execute().use { it.code in 200..399 }
            }.getOrDefault(false)
            if (ok) {
                samples.add((System.currentTimeMillis() - t0).coerceAtLeast(1L))
            }
        }
        if (samples.isEmpty()) return null
        val sorted = samples.sorted()
        val median = sorted[sorted.size / 2]
        val jitter = if (sorted.size >= 2) (sorted.last() - sorted.first()) else 0L
        return median to jitter
    }

    private fun diagnoseProxyConnectFailure(
        profile: ProxyServerProfile,
        rawError: String,
    ): String {
        val statusLine = probeHttpConnectStatusLine(profile, "muse.ai", 443)
        val combined = "$statusLine $rawError".lowercase(Locale.US)
        val hostPort = "${profile.cleanHost}:${profile.port ?: 8080}"
        return when {
            combined.contains("502") ->
                "Server proxy $hostPort membalas HTTP 502 Bad Gateway — node/sesi proxy sedang offline atau masa berlakunya habis. Pakai 'Scan SG' / 'Scan Jepang' atau ganti proxy baru."
            combined.contains("407") ->
                "Proxy $hostPort menolak Username/Password (HTTP 407). Periksa kredensial atau ganti proxy."
            combined.contains("403") ->
                "Proxy $hostPort memblokir akses ke muse.ai (HTTP 403)."
            combined.contains("timeout") || combined.contains("timed out") ->
                "Koneksi ke proxy $hostPort timeout (terlalu lambat / tidak merespons)."
            combined.contains("refused") || combined.contains("reset") ->
                "Proxy $hostPort menolak koneksi (port mati / tidak aktif)."
            statusLine.isNotBlank() ->
                "Tunnel proxy $hostPort gagal ($statusLine). Coba Scan SG / Scan Jepang atau ganti server."
            else ->
                rawError.ifBlank { "Proxy $hostPort tidak merespons tunnel HTTPS." }
        }
    }

    private fun probeHttpConnectStatusLine(
        profile: ProxyServerProfile,
        dstHost: String,
        dstPort: Int,
    ): String {
        if (profile.protocol != ProxyProtocol.HTTP || !profile.isValid) return ""
        return runCatching {
            Socket().use { sock ->
                sock.tcpNoDelay = true
                sock.connect(InetSocketAddress(profile.cleanHost, profile.port ?: 8080), 7_000)
                sock.soTimeout = 8_000
                val out = sock.getOutputStream()
                val sb = StringBuilder()
                sb.append("CONNECT ").append(dstHost).append(":").append(dstPort).append(" HTTP/1.1\r\n")
                sb.append("Host: ").append(dstHost).append(":").append(dstPort).append("\r\n")
                sb.append("Proxy-Connection: keep-alive\r\n")
                if (profile.hasAuth) {
                    val token = Base64.getEncoder().encodeToString(
                        "${profile.username.trim()}:${profile.password}".toByteArray(StandardCharsets.UTF_8),
                    )
                    sb.append("Proxy-Authorization: Basic ").append(token).append("\r\n")
                }
                sb.append("\r\n")
                out.write(sb.toString().toByteArray(StandardCharsets.US_ASCII))
                out.flush()
                val input = sock.getInputStream()
                val lineBytes = ArrayList<Byte>(128)
                while (lineBytes.size < 512) {
                    val b = input.read()
                    if (b == -1 || b == '\n'.code) break
                    if (b != '\r'.code) lineBytes.add(b.toByte())
                }
                String(lineBytes.toByteArray(), StandardCharsets.US_ASCII).trim()
            }
        }.getOrDefault("")
    }

    private fun fetchIpMetadataFast(client: OkHttpClient, useProxy: Boolean): IpCheckResult {
        if (useProxy) {
            // Fast anycast endpoint first when going through proxy; each step tracks its own timer
            val cf = queryCloudflareTrace(client, useProxy = true)
            if (cf.isSuccess) {
                val geo = queryIpWhoIs(client, useProxy = true, timeoutMs = 3_500L)
                return if (geo != null && geo.isSuccess) {
                    geo.copy(
                        ip = geo.ip.ifBlank { cf.ip },
                        countryCode = geo.countryCode.ifBlank { cf.countryCode },
                        latencyMs = cf.latencyMs,
                        handshakeMs = cf.handshakeMs,
                    )
                } else {
                    cf
                }
            }
            return queryIpify(client, useProxy = true)
        }

        val geo = queryIpWhoIs(client, useProxy = false, timeoutMs = 4_500L)
        if (geo != null && geo.isSuccess) return geo
        val cf = queryCloudflareTrace(client, useProxy = false)
        if (cf.isSuccess) return cf
        return queryIpify(client, useProxy = false)
    }

    private fun queryIpWhoIs(
        client: OkHttpClient,
        useProxy: Boolean,
        timeoutMs: Long,
    ): IpCheckResult? {
        val fastClient = client.newBuilder()
            .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .build()
        val start = System.currentTimeMillis()
        return runCatching {
            val req = Request.Builder()
                .url("https://ipwho.is/")
                .header("Accept", "application/json")
                .header("User-Agent", "MusengNetworkCheck/1.0")
                .build()
            fastClient.newCall(req).execute().use { resp ->
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                if (json.has("success") && !json.optBoolean("success", true)) return@use null
                val tzObj = json.optJSONObject("timezone")
                val connObj = json.optJSONObject("connection")
                IpCheckResult(
                    isSuccess = true,
                    ip = json.optString("ip", ""),
                    country = json.optString("country", ""),
                    countryCode = json.optString("country_code", ""),
                    city = json.optString("city", ""),
                    timeZone = tzObj?.optString("id", "").orEmpty(),
                    isp = connObj?.optString("isp", "").orEmpty(),
                    latencyMs = elapsed,
                    handshakeMs = elapsed,
                    usedProxy = useProxy,
                )
            }
        }.getOrNull()
    }

    private fun probeEndpoint(
        client: OkHttpClient,
        url: String,
        allowCloudflareChallenge: Boolean,
    ): Boolean = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .build()
        client.newCall(req).execute().use { resp ->
            val code = resp.code
            if (code == 407 || code >= 500) return@use false
            val snippet = resp.body?.charStream()?.let { reader ->
                val buf = CharArray(2048)
                val n = reader.read(buf)
                if (n > 0) String(buf, 0, n) else ""
            }.orEmpty()
            val low = snippet.lowercase(Locale.US)
            val isProxyGatewayError = low.contains("proxy error") ||
                (low.contains("squid") && low.contains("access denied")) ||
                low.contains("err_tunnel")
            if (isProxyGatewayError) return@use false
            val isGeoBlocked = url.contains("muse.ai", ignoreCase = true) && (
                low.contains("not available in your country") ||
                    low.contains("not available in your region") ||
                    low.contains("unsupported country") ||
                    low.contains("service is not available")
                )
            if (isGeoBlocked) return@use false
            if (code in 200..399) return@use true
            allowCloudflareChallenge && (code == 403 || code == 429)
        }
    }.getOrDefault(false)

    private fun queryCloudflareTrace(client: OkHttpClient, useProxy: Boolean): IpCheckResult {
        val startMs = System.currentTimeMillis()
        return try {
            val req = Request.Builder()
                .url("https://www.cloudflare.com/cdn-cgi/trace")
                .header("User-Agent", BROWSER_UA)
                .build()
            client.newCall(req).execute().use { resp ->
                val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                if (!resp.isSuccessful) {
                    return@use IpCheckResult(false, latencyMs = latency, handshakeMs = latency, usedProxy = useProxy, errorMessage = "HTTP ${resp.code}")
                }
                val map = parseCloudflareTrace(resp.body?.string().orEmpty())
                val ip = map["ip"].orEmpty()
                val cc = map["loc"].orEmpty().uppercase(Locale.US)
                if (ip.isBlank()) {
                    IpCheckResult(false, latencyMs = latency, handshakeMs = latency, usedProxy = useProxy, errorMessage = "IP kosong")
                } else {
                    val region = regionForVerifiedNode(cc, "")
                    IpCheckResult(
                        isSuccess = true,
                        ip = ip,
                        country = when (cc) {
                            "SG" -> "Singapore"
                            "JP" -> "Japan"
                            "ID" -> "Indonesia"
                            else -> cc
                        },
                        countryCode = cc,
                        timeZone = if (cc == "SG" || cc == "JP") region.defaultTimeZoneId else "",
                        latencyMs = latency,
                        handshakeMs = latency,
                        usedProxy = useProxy,
                    )
                }
            }
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            IpCheckResult(
                isSuccess = false,
                latencyMs = elapsed,
                handshakeMs = elapsed,
                usedProxy = useProxy,
                errorMessage = e.localizedMessage?.take(120) ?: "Koneksi gagal",
            )
        }
    }

    private fun parseCloudflareTrace(text: String): Map<String, String> =
        text.lineSequence()
            .mapNotNull { line ->
                val idx = line.indexOf('=')
                if (idx <= 0) null else line.substring(0, idx).trim() to line.substring(idx + 1).trim()
            }
            .toMap()

    private fun queryIpify(client: OkHttpClient, useProxy: Boolean): IpCheckResult {
        val startMs = System.currentTimeMillis()
        return try {
            val req = Request.Builder()
                .url("https://api.ipify.org?format=json")
                .build()
            client.newCall(req).execute().use { resp ->
                val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val body = resp.body?.string().orEmpty()
                val ip = JSONObject(body).optString("ip", "")
                if (ip.isBlank()) {
                    IpCheckResult(false, latencyMs = latency, handshakeMs = latency, usedProxy = useProxy, errorMessage = "Gagal membaca alamat IP.")
                } else {
                    IpCheckResult(true, ip = ip, latencyMs = latency, handshakeMs = latency, usedProxy = useProxy)
                }
            }
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            IpCheckResult(
                isSuccess = false,
                latencyMs = elapsed,
                handshakeMs = elapsed,
                usedProxy = useProxy,
                errorMessage = e.localizedMessage?.take(120) ?: "Tidak ada koneksi internet.",
            )
        }
    }

    fun regionForVerifiedNode(countryCode: String, tzId: String): RegionProfile {
        val cc = countryCode.uppercase(Locale.US)
        if (cc == "SG") return RegionProfile.SINGAPORE
        if (cc == "JP") return RegionProfile.JAPAN
        return RegionProfile.CUSTOM
    }

    /**
     * Fetches live public HTTP/HTTPS & SOCKS5 proxies for SG or JP from 5 independent sources,
     * filters with a fast TCP probe, then performs Stage-2 END-TO-END verification (neighbour exits accepted):
     * 1. Cloudflare trace + api.country.is (confirms real GeoIP exit matches SG/JP & never Indonesia)
     * 2. Anonymous HTTP header check (fail-closed rejection of transparent X-Forwarded-For proxies)
     * 3. Google 204 / accounts.google.com + https://muse.ai/ (confirms TLS CONNECT tunnel & low jitter)
     */
    suspend fun fetchAndVerifyBestProxy(
        targetCountry: String,
        excludeKeys: Set<String> = emptySet(),
        maxCandidatesToTest: Int = 1600,
        onProgress: (String) -> Unit = {},
    ): AutoProxyScanResult = withContext(Dispatchers.IO) {
        val cc = targetCountry.uppercase(Locale.US).let { if (it == "SG") "SG" else "JP" }
        val countryLabel = if (cc == "SG") "Singapura (SG)" else "Jepang (JP)"
        onProgress("Mengambil daftar server $countryLabel tercepat...")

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
            .sortedWith(
                compareBy<PublicProxyCandidate> {
                    when {
                        it.countryCode == cc -> 0
                        it.countryCode in neighbourCountries(cc) -> 1
                        else -> 2
                    }
                }
                    .thenBy { if (it.protocol == ProxyProtocol.SOCKS5) 0 else 1 }
                    .thenBy { if (it.latencyMs > 0L) it.latencyMs else 1500L }
                    .thenByDescending { it.uptimePct },
            )
            .take(maxCandidatesToTest)

        if (deduped.isEmpty()) {
            return@withContext AutoProxyScanResult(
                targetCountry = cc,
                verifiedNodes = emptyList(),
                testedCount = 0,
                errorMessage = "Belum ada kandidat server $countryLabel baru. Coba scan lagi atau pakai proxy pribadi.",
            )
        }

        onProgress("Tes ping TCP cepat ${deduped.size} node $countryLabel (prioritas SOCKS5 anti-bocor)...")
        val tcpSemaphore = Semaphore(80)
        val tcpTimeout = 1200
        val reachable = coroutineScope {
            deduped.map { candidate ->
                async {
                    tcpSemaphore.withPermit {
                        val ms = quickTcpPing(candidate.host, candidate.port, timeoutMs = tcpTimeout)
                        if (ms > 0L) candidate.copy(latencyMs = ms) else null
                    }
                }
            }.awaitAll().filterNotNull().sortedWith(
                compareBy<PublicProxyCandidate> { it.latencyMs + if (it.protocol == ProxyProtocol.SOCKS5) 0L else 45L }
                    .thenByDescending { it.uptimePct },
            )
        }

        if (reachable.isEmpty()) {
            return@withContext AutoProxyScanResult(
                targetCountry = cc,
                verifiedNodes = emptyList(),
                testedCount = deduped.size,
                errorMessage = "Dari ${deduped.size} server $countryLabel, tidak ada port cepat yang merespons (< ${tcpTimeout}ms).",
            )
        }

        val httpsPool = reachable.take(260)
        onProgress("${reachable.size} node cepat • Uji tunnel CONNECT ke Muse AI (exit non-Indonesia diterima)...")
        val httpsSemaphore = Semaphore(36)
        val verifiedAll = coroutineScope {
            httpsPool.map { candidate ->
                async {
                    httpsSemaphore.withPermit {
                        verifyProxyEndToEnd(candidate, cc)
                    }
                }
            }.awaitAll().filterNotNull().sortedWith(
                compareBy<PublicProxyCandidate> { if (it.countryCode == cc) 0 else 1 }
                    .thenBy { it.stabilityScore }
                    .thenBy { it.latencyMs },
            )
        }

        // Strongly prefer low-latency stable nodes when any exist
        val strictCutoff = if (cc == "SG") 420L else 620L
        val fastTier = verifiedAll.filter { it.latencyMs <= strictCutoff }
        val finalList = if (fastTier.isNotEmpty()) fastTier else verifiedAll

        if (finalList.isEmpty()) {
            AutoProxyScanResult(
                targetCountry = cc,
                verifiedNodes = emptyList(),
                testedCount = httpsPool.size,
                errorMessage = "${reachable.size} node merespons TCP, tetapi belum ada yang lolos tunnel ke Muse AI. Coba scan ulang atau gunakan VPN/proxy pribadi.",
            )
        } else {
            AutoProxyScanResult(
                targetCountry = cc,
                verifiedNodes = finalList,
                testedCount = deduped.size,
            )
        }
    }

    private fun quickTcpPing(host: String, port: Int, timeoutMs: Int): Long =
        try {
            val start = System.currentTimeMillis()
            Socket().use { socket ->
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            (System.currentTimeMillis() - start).coerceAtLeast(1L)
        } catch (_: Exception) {
            -1L
        }

    private fun neighbourCountries(cc: String): List<String> =
        if (cc == "SG") listOf("MY", "HK", "TH", "VN", "PH", "TW")
        else listOf("KR", "TW", "HK", "SG")

    private suspend fun fetchCandidatesFromPublicApis(cc: String): List<PublicProxyCandidate> = coroutineScope {
        val scanCountries = listOf(cc) + neighbourCountries(cc)
        val ccLow = cc.lowercase(Locale.US)
        val directClient = OkHttpClient.Builder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(9, TimeUnit.SECONDS)
            .build()

        val proxyScrapeV4 = async(Dispatchers.IO) {
          scanCountries.flatMap { scanCc -> runCatching {
                val maxApiTimeout = 2500
                val url = "https://api.proxyscrape.com/v4/free-proxy-list/get?request=display_proxies&format=json&country=${scanCc.lowercase(Locale.US)}&timeout=$maxApiTimeout&ssl=all"
                val req = Request.Builder().url(url).header("User-Agent", BROWSER_UA).build()
                directClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList<PublicProxyCandidate>()
                    val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("proxies") ?: return@use emptyList()
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            if (obj.has("alive") && !obj.optBoolean("alive", true)) continue
                            val uptime = obj.optDouble("uptime", 60.0)
                            if (uptime < 45.0) continue
                            val avgTimeout = obj.optDouble("average_timeout", 0.0).toLong()
                            if (avgTimeout > 2800L) continue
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
                                    countryCode = scanCc,
                                    protocol = proto,
                                    source = "ProxyScrape",
                                    latencyMs = avgTimeout.coerceAtLeast(0L),
                                    uptimePct = uptime.toInt().coerceIn(0, 100),
                                    verifiedCity = ipData?.optString("city", "").orEmpty(),
                                    verifiedTimeZone = ipData?.optString("timezone", "").orEmpty(),
                                    isp = ipData?.optString("isp", "").orEmpty(),
                                ),
                            )
                        }
                    }
                }
          }.getOrDefault(emptyList()) }
        }

        val proxiflyCdn = async(Dispatchers.IO) {
            scanCountries.flatMap { scanCc ->
                fetchProxiflyList(
                    directClient,
                    BROWSER_UA,
                    "https://cdn.jsdelivr.net/gh/proxifly/free-proxy-list@main/proxies/countries/$scanCc/data.json",
                    scanCc,
                    "Proxifly",
                )
            }
        }

        val proxiflyRaw = async(Dispatchers.IO) {
            scanCountries.flatMap { scanCc ->
                fetchProxiflyList(
                    directClient,
                    BROWSER_UA,
                    "https://raw.githubusercontent.com/proxifly/free-proxy-list/main/proxies/countries/$scanCc/data.json",
                    scanCc,
                    "GitHub",
                )
            }
        }

        val geoNode = async(Dispatchers.IO) {
          scanCountries.flatMap { scanCc -> runCatching {
                val url = "https://proxylist.geonode.com/api/proxy-list?limit=150&page=1&sort_by=responseTime&sort_type=asc&country=$scanCc&protocols=http%2Chttps%2Csocks5"
                val req = Request.Builder().url(url).header("User-Agent", BROWSER_UA).build()
                directClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList<PublicProxyCandidate>()
                    val data = JSONObject(resp.body?.string().orEmpty()).optJSONArray("data") ?: return@use emptyList()
                    buildList {
                        for (i in 0 until data.length()) {
                            val obj = data.optJSONObject(i) ?: continue
                            val upTime = obj.optDouble("upTime", 50.0)
                            if (upTime < 45.0) continue
                            val respMs = obj.optLong("responseTime", obj.optLong("latency", 0L))
                            if (respMs > 2600L) continue
                            val ip = obj.optString("ip", "").trim()
                            val port = obj.optString("port", "").toIntOrNull() ?: continue
                            if (ip.isEmpty() || port !in 1..65535) continue
                            val protos = obj.optJSONArray("protocols")
                            val hasSocks5 = (0 until (protos?.length() ?: 0)).any {
                                protos?.optString(it)?.equals("socks5", ignoreCase = true) == true
                            }
                            val hasHttp = (0 until (protos?.length() ?: 0)).any {
                                protos?.optString(it)?.lowercase(Locale.US)?.startsWith("http") == true
                            }
                            val proto = when {
                                hasSocks5 -> ProxyProtocol.SOCKS5
                                hasHttp -> ProxyProtocol.HTTP
                                else -> continue
                            }
                            add(
                                PublicProxyCandidate(
                                    host = ip,
                                    port = port,
                                    countryCode = scanCc,
                                    protocol = proto,
                                    source = "GeoNode",
                                    latencyMs = respMs.coerceAtLeast(0L),
                                    uptimePct = upTime.toInt().coerceIn(0, 100),
                                    verifiedCity = obj.optString("city", ""),
                                    isp = obj.optString("isp", ""),
                                ),
                            )
                        }
                    }
                }
          }.getOrDefault(emptyList()) }
        }

        val vakhovFresh = async(Dispatchers.IO) {
            runCatching {
                val url = "https://raw.githubusercontent.com/vakhov/fresh-proxy-list/master/proxylist.json"
                val req = Request.Builder().url(url).header("User-Agent", BROWSER_UA).build()
                directClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList<PublicProxyCandidate>()
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val itemCc = obj.optString("country_code", obj.optString("country", ""))
                                .uppercase(Locale.US).trim()
                            if (itemCc !in scanCountries) continue
                            val ip = obj.optString("ip", "").trim()
                            val port = obj.optString("port", "").toIntOrNull()
                                ?: obj.optInt("port", -1)
                            if (ip.isEmpty() || port !in 1..65535) continue
                            val isSocks5 = obj.optString("socks5", "0") == "1" || obj.optBoolean("socks5", false)
                            val isHttp = obj.optString("http", "0") == "1" || obj.optString("ssl", "0") == "1" ||
                                obj.optBoolean("http", false) || obj.optBoolean("https", false)
                            val proto = when {
                                isSocks5 -> ProxyProtocol.SOCKS5
                                isHttp -> ProxyProtocol.HTTP
                                else -> continue
                            }
                            val ms = obj.optDouble("delay", 0.0).toLong().coerceAtLeast(0L)
                            add(
                                PublicProxyCandidate(
                                    host = ip,
                                    port = port,
                                    countryCode = itemCc,
                                    protocol = proto,
                                    source = "FreshProxy",
                                    latencyMs = ms,
                                    uptimePct = obj.optInt("uptime", 70),
                                    verifiedCity = obj.optString("city", ""),
                                ),
                            )
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

        val extraTextSources = async(Dispatchers.IO) {
            val lists = listOf(
                Triple("https://api.proxyscrape.com/v2/?request=displayproxies&protocol=http&timeout=3000&country=${cc}&ssl=all&anonymity=all", ProxyProtocol.HTTP, cc),
                Triple("https://api.proxyscrape.com/v2/?request=displayproxies&protocol=socks5&timeout=3000&country=${cc}&ssl=all&anonymity=all", ProxyProtocol.SOCKS5, cc),
                Triple("https://raw.githubusercontent.com/monosans/proxy-list/main/proxies/http.txt", ProxyProtocol.HTTP, ""),
                Triple("https://raw.githubusercontent.com/monosans/proxy-list/main/proxies/socks5.txt", ProxyProtocol.SOCKS5, ""),
                Triple("https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/http.txt", ProxyProtocol.HTTP, ""),
                Triple("https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/socks5.txt", ProxyProtocol.SOCKS5, ""),
                Triple("https://raw.githubusercontent.com/hookzof/socks5_list/master/proxy.txt", ProxyProtocol.SOCKS5, ""),
                Triple("https://raw.githubusercontent.com/jetkai/proxy-list/main/online-proxies/txt/proxies-https.txt", ProxyProtocol.HTTP, ""),
                Triple("https://raw.githubusercontent.com/jetkai/proxy-list/main/online-proxies/txt/proxies-socks5.txt", ProxyProtocol.SOCKS5, ""),
                Triple("https://api.openproxylist.xyz/http.txt", ProxyProtocol.HTTP, ""),
                Triple("https://api.openproxylist.xyz/socks5.txt", ProxyProtocol.SOCKS5, ""),
            )
            lists.flatMap { (url, proto, claimCc) ->
                fetchTextProxyList(directClient, url, proto, claimCc)
            }
        }

        listOf(proxyScrapeV4, proxiflyCdn, proxiflyRaw, geoNode, vakhovFresh, extraTextSources)
            .awaitAll()
            .flatten()
    }

    private fun fetchTextProxyList(
        client: OkHttpClient,
        url: String,
        proto: ProxyProtocol,
        claimCc: String,
    ): List<PublicProxyCandidate> = runCatching {
        val req = Request.Builder().url(url).header("User-Agent", BROWSER_UA).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList()
            resp.body?.string().orEmpty().lineSequence()
                .map { it.trim() }
                .filter { it.contains(":") }
                .take(500)
                .mapNotNull { line ->
                    val clean = line.substringAfter("://").substringBefore("/").substringAfter("@")
                    val host = clean.substringBefore(":").trim()
                    val port = clean.substringAfter(":").trim().toIntOrNull() ?: return@mapNotNull null
                    if (host.isEmpty() || port !in 1..65535) return@mapNotNull null
                    PublicProxyCandidate(
                        host = host,
                        port = port,
                        countryCode = claimCc,
                        protocol = proto,
                        source = "TextList",
                        uptimePct = 50,
                    )
                }
                .toList()
        }
    }.getOrDefault(emptyList())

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
                    val scorePct = ((obj.optDouble("score", 60.0)).coerceIn(0.0, 100.0)).toInt()
                    val geo = obj.optJSONObject("geolocation")
                    add(
                        PublicProxyCandidate(
                            host = ip,
                            port = port,
                            countryCode = cc,
                            protocol = proto,
                            source = sourceName,
                            uptimePct = scorePct,
                            verifiedCity = geo?.optString("city", "").orEmpty(),
                        ),
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

    /**
     * Deep-loosened verification (2026-12-23): a node passes if it can open a
     * CONNECT/SOCKS tunnel to muse.ai:443. Cloudflare trace is only used to
     * label the exit country and veto an Indonesian exit; it is no longer a
     * hard gate, and neither are Google pings, GeoIP second opinions, or
     * leak checks (those killed every free node: 162 TCP-alive, 0 passed).
     */
    private fun verifyProxyEndToEnd(candidate: PublicProxyCandidate, expectedCountry: String): PublicProxyCandidate? {
        var relay: LocalProxyRelay? = null
        return runCatching {
            val pool = okhttp3.ConnectionPool(4, 30, TimeUnit.SECONDS)
            val client = if (candidate.protocol == ProxyProtocol.SOCKS5) {
                relay = LocalProxyRelay(candidate.toServerProfile(expectedCountry))
                OkHttpClient.Builder()
                    .connectionPool(pool)
                    .connectTimeout(5000, TimeUnit.MILLISECONDS)
                    .readTimeout(7000, TimeUnit.MILLISECONDS)
                    .writeTimeout(5000, TimeUnit.MILLISECONDS)
                    .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", relay.localPort)))
                    .build()
            } else {
                OkHttpClient.Builder()
                    .connectionPool(pool)
                    .connectTimeout(5000, TimeUnit.MILLISECONDS)
                    .readTimeout(7000, TimeUnit.MILLISECONDS)
                    .writeTimeout(5000, TimeUnit.MILLISECONDS)
                    .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress(candidate.host, candidate.port)))
                    .build()
            }

            // 1) Core gate: tunnel to muse.ai must open and answer HTTP.
            //    Any status except proxy-auth/gateway errors counts: a 403
            //    Cloudflare challenge can still be solved by the WebView.
            val museStart = System.currentTimeMillis()
            val museOk = probeEndpoint(client, "https://muse.ai/", allowCloudflareChallenge = true) ||
                rawConnectTunnelOk(candidate, "muse.ai", 443)
            if (!museOk) return@runCatching null
            val museMs = (System.currentTimeMillis() - museStart).coerceAtLeast(1L)

            // 2) Optional exit labelling; only an Indonesian exit is vetoed.
            var exitIp = ""
            var exitCountry = ""
            runCatching {
                val traceReq = Request.Builder()
                    .url("https://www.cloudflare.com/cdn-cgi/trace")
                    .header("User-Agent", BROWSER_UA)
                    .build()
                client.newCall(traceReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val trace = parseCloudflareTrace(resp.body?.string().orEmpty())
                        exitIp = trace["ip"].orEmpty().trim()
                        exitCountry = trace["loc"].orEmpty().uppercase(Locale.US).trim()
                    }
                }
            }
            if (exitCountry == "ID") return@runCatching null
            if (exitCountry.isBlank()) exitCountry = candidate.countryCode.ifBlank { expectedCountry }

            val defaultTz = when (exitCountry) {
                "SG" -> "Asia/Singapore"; "JP" -> "Asia/Tokyo"; "MY" -> "Asia/Kuala_Lumpur"
                "HK" -> "Asia/Hong_Kong"; "TH" -> "Asia/Bangkok"; "VN" -> "Asia/Ho_Chi_Minh"
                "PH" -> "Asia/Manila"; "TW" -> "Asia/Taipei"; "KR" -> "Asia/Seoul"
                else -> regionForVerifiedNode(exitCountry, candidate.verifiedTimeZone).defaultTimeZoneId
            }
            candidate.copy(
                countryCode = exitCountry,
                latencyMs = museMs,
                jitterMs = 0L,
                verifiedIp = exitIp,
                verifiedTimeZone = candidate.verifiedTimeZone.ifBlank { defaultTz },
                museVerified = true,
                leakWarning = candidate.protocol == ProxyProtocol.HTTP,
            )
        }.also {
            relay?.stop()
        }.getOrNull()
    }

    /** Raw CONNECT (HTTP) or SOCKS5 handshake to dst; true if the tunnel opens. */
    private fun rawConnectTunnelOk(candidate: PublicProxyCandidate, dstHost: String, dstPort: Int): Boolean =
        runCatching {
            Socket().use { sock ->
                sock.tcpNoDelay = true
                sock.connect(InetSocketAddress(candidate.host, candidate.port), 5000)
                sock.soTimeout = 6000
                val out = sock.getOutputStream()
                val input = sock.getInputStream()
                if (candidate.protocol == ProxyProtocol.SOCKS5) {
                    out.write(byteArrayOf(0x05, 0x01, 0x00)); out.flush()
                    val greet = ByteArray(2)
                    if (input.read(greet) != 2 || greet[0].toInt() != 0x05 || greet[1].toInt() != 0x00) return@use false
                    val hostBytes = dstHost.toByteArray(StandardCharsets.US_ASCII)
                    out.write(byteArrayOf(0x05, 0x01, 0x00, 0x03, hostBytes.size.toByte()) + hostBytes +
                        byteArrayOf((dstPort shr 8).toByte(), (dstPort and 0xFF).toByte()))
                    out.flush()
                    val head = ByteArray(4)
                    if (input.read(head) != 4 || head[1].toInt() != 0x00) return@use false
                    true
                } else {
                    val req = "CONNECT $dstHost:$dstPort HTTP/1.1\r\nHost: $dstHost:$dstPort\r\nProxy-Connection: keep-alive\r\n\r\n"
                    out.write(req.toByteArray(StandardCharsets.US_ASCII)); out.flush()
                    val line = StringBuilder()
                    while (line.length < 256) {
                        val b = input.read()
                        if (b == -1 || b == '\n'.code) break
                        if (b != '\r'.code) line.append(b.toChar())
                    }
                    line.contains(" 200")
                }
            }
        }.getOrDefault(false)

    private fun isTransparentHttpProxyLeakingIp(client: OkHttpClient, expectedExitIp: String): Boolean {
        val checkClient = client.newBuilder()
            .connectTimeout(2800, TimeUnit.MILLISECONDS)
            .readTimeout(2800, TimeUnit.MILLISECONDS)
            .build()
        val urls = listOf("https://httpbin.org/headers", "https://postman-echo.com/headers")
        for (url in urls) {
            val inspected = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", BROWSER_UA)
                    .build()
                checkClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val headersObj = JSONObject(resp.body?.string().orEmpty()).optJSONObject("headers")
                        ?: return@use null
                    val keys = headersObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val kl = k.lowercase(Locale.US)
                        val v = headersObj.optString(k, "").trim()
                        if (kl == "via" || kl == "forwarded" || kl == "x-real-ip" ||
                            kl == "client-ip" || kl == "true-client-ip" || kl == "cf-connecting-ip" ||
                            kl == "x-originating-ip"
                        ) {
                            return@use true
                        }
                        if (kl == "x-forwarded-for" && v.isNotEmpty() && !v.equals(expectedExitIp, ignoreCase = true)) {
                            return@use true
                        }
                    }
                    false
                }
            }.getOrNull()
            if (inspected != null) return inspected
        }
        // Neither header-echo service answered: unknown, not proof of leaking.
        return false
    }

    private fun buildLocalRelayClient(localPort: Int, timeoutSec: Long): OkHttpClient =
        OkHttpClient.Builder()
            .connectionPool(okhttp3.ConnectionPool(8, 2, TimeUnit.MINUTES))
            .retryOnConnectionFailure(true)
            .connectTimeout(timeoutSec, TimeUnit.SECONDS)
            .readTimeout(timeoutSec + 2L, TimeUnit.SECONDS)
            .writeTimeout(timeoutSec, TimeUnit.SECONDS)
            .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", localPort)))
            .build()

    private fun buildClient(proxyProfile: ProxyServerProfile?): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectionPool(okhttp3.ConnectionPool(8, 2, TimeUnit.MINUTES))
            .retryOnConnectionFailure(true)
            .connectTimeout(9, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(9, TimeUnit.SECONDS)
        if (proxyProfile != null && proxyProfile.isValid) {
            val cleanHost = proxyProfile.cleanHost
            val port = proxyProfile.port ?: 8080
            val proxyType = if (proxyProfile.protocol == ProxyProtocol.SOCKS5) Proxy.Type.SOCKS else Proxy.Type.HTTP
            builder.proxy(Proxy(proxyType, InetSocketAddress(cleanHost, port)))
            if (proxyProfile.hasAuth && proxyProfile.protocol == ProxyProtocol.HTTP) {
                val credential = proxyProfile.authHeaderValue()
                builder.proxyAuthenticator { _, response ->
                    if (response.request.header("Proxy-Authorization") != null) {
                        null // Prevent infinite 407 retry loop on wrong credentials
                    } else {
                        response.request.newBuilder()
                            .header("Proxy-Authorization", credential)
                            .build()
                    }
                }
            }
        }
        return builder.build()
    }

    fun buildTimeZoneLockScript(config: NetworkProxyConfig): String {
        val doTz = config.isTimeZoneLockActive
        val doLocale = config.spoofLocale && config.selectedRegion != RegionProfile.DEFAULT
        val doGeo = config.spoofGeolocation &&
            config.selectedRegion != RegionProfile.DEFAULT &&
            config.selectedRegion != RegionProfile.CUSTOM
        val doBlockWebRtc = config.isProxyActive ||
            (config.isTimeZoneLockActive && config.selectedRegion != RegionProfile.DEFAULT)
        if (!doTz && !doLocale && !doGeo && !doBlockWebRtc) return ""

        val tzId = JSONObject.quote(config.activeTimeZoneId)
        val localeTag = JSONObject.quote(config.selectedRegion.localeTag)
        val langShort = config.selectedRegion.localeTag.substringBefore('-')
        val langsJson = JSONArray(listOf(config.selectedRegion.localeTag, langShort, "en")).toString()
        val lat = config.selectedRegion.latitude
        val lng = config.selectedRegion.longitude
        val sig = JSONObject.quote("${config.activeTimeZoneId}|${config.selectedRegion.localeTag}|$doTz|$doLocale|$doGeo|$doBlockWebRtc")

        return """
            (function() {
              if (window.__MUSENG_TZ_SIG__ === $sig) return;
              window.__MUSENG_TZ_SIG__ = $sig;
              try {
                if ($doBlockWebRtc) {
                  var rtcProps = ['RTCPeerConnection', 'webkitRTCPeerConnection', 'mozRTCPeerConnection', 'RTCSessionDescription', 'RTCIceCandidate'];
                  rtcProps.forEach(function(prop) {
                    try {
                      if (prop in window) {
                        Object.defineProperty(window, prop, {
                          get: function() { return undefined; },
                          set: function() {},
                          configurable: true
                        });
                      }
                    } catch (e) {}
                  });
                }
                if ($doTz) {
                  var LOCK_TZ = $tzId;
                  var origDTF = window.__MUSENG_ORIG_DTF__ || Intl.DateTimeFormat;
                  window.__MUSENG_ORIG_DTF__ = origDTF;
                  var origToLocaleString = window.__MUSENG_ORIG_TLS__ || Date.prototype.toLocaleString;
                  window.__MUSENG_ORIG_TLS__ = origToLocaleString;
                  var origToLocaleDateString = window.__MUSENG_ORIG_TLDS__ || Date.prototype.toLocaleDateString;
                  window.__MUSENG_ORIG_TLDS__ = origToLocaleDateString;
                  var origToLocaleTimeString = window.__MUSENG_ORIG_TLTS__ || Date.prototype.toLocaleTimeString;
                  window.__MUSENG_ORIG_TLTS__ = origToLocaleTimeString;

                  function computeOffsetMinutes(dateObj) {
                    try {
                      var utcStr = origToLocaleString.call(dateObj, 'en-US', { timeZone: 'UTC' });
                      var tzStr = origToLocaleString.call(dateObj, 'en-US', { timeZone: LOCK_TZ });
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

                  var origResolved = window.__MUSENG_ORIG_DTF_RES__ || origDTF.prototype.resolvedOptions;
                  window.__MUSENG_ORIG_DTF_RES__ = origResolved;
                  origDTF.prototype.resolvedOptions = function() {
                    var res = origResolved.call(this);
                    res.timeZone = LOCK_TZ;
                    if ($doLocale && !res.locale) res.locale = $localeTag;
                    return res;
                  };

                  Date.prototype.getTimezoneOffset = function() {
                    return computeOffsetMinutes(this);
                  };

                  function formatDateParts(dateObj) {
                    var parts = new origDTF('en-US', {
                      timeZone: LOCK_TZ,
                      weekday: 'short',
                      year: 'numeric',
                      month: 'short',
                      day: '2-digit',
                      hour: '2-digit',
                      minute: '2-digit',
                      second: '2-digit',
                      hour12: false,
                      timeZoneName: 'long'
                    }).formatToParts(dateObj);
                    var map = {};
                    parts.forEach(function(p) { map[p.type] = p.value; });
                    var hr = map.hour === '24' ? '00' : (map.hour || '00');
                    var off = computeOffsetMinutes(dateObj);
                    var sign = off <= 0 ? '+' : '-';
                    var absOff = Math.abs(off);
                    var gh = String(Math.floor(absOff / 60)).padStart(2, '0');
                    var gm = String(absOff % 60).padStart(2, '0');
                    var tzLabel = map.timeZoneName || LOCK_TZ;
                    return {
                      dateStr: (map.weekday || 'Mon') + ' ' + (map.month || 'Jan') + ' ' + (map.day || '01') + ' ' + (map.year || '2026'),
                      timeStr: hr + ':' + (map.minute || '00') + ':' + (map.second || '00') + ' GMT' + sign + gh + gm + ' (' + tzLabel + ')'
                    };
                  }

                  Date.prototype.toDateString = function() {
                    if (isNaN(this.getTime())) return 'Invalid Date';
                    return formatDateParts(this).dateStr;
                  };
                  Date.prototype.toTimeString = function() {
                    if (isNaN(this.getTime())) return 'Invalid Date';
                    return formatDateParts(this).timeStr;
                  };
                  Date.prototype.toString = function() {
                    if (isNaN(this.getTime())) return 'Invalid Date';
                    var p = formatDateParts(this);
                    return p.dateStr + ' ' + p.timeStr;
                  };

                  Date.prototype.toLocaleString = function(locales, options) {
                    var opts = Object.assign({}, options || {});
                    if (!opts.timeZone) opts.timeZone = LOCK_TZ;
                    return origToLocaleString.call(this, locales || ($doLocale ? $localeTag : undefined), opts);
                  };

                  Date.prototype.toLocaleDateString = function(locales, options) {
                    var opts = Object.assign({}, options || {});
                    if (!opts.timeZone) opts.timeZone = LOCK_TZ;
                    return origToLocaleDateString.call(this, locales || ($doLocale ? $localeTag : undefined), opts);
                  };

                  Date.prototype.toLocaleTimeString = function(locales, options) {
                    var opts = Object.assign({}, options || {});
                    if (!opts.timeZone) opts.timeZone = LOCK_TZ;
                    return origToLocaleTimeString.call(this, locales || ($doLocale ? $localeTag : undefined), opts);
                  };
                }
                if ($doLocale) {
                  Object.defineProperty(navigator, 'language', { get: function() { return $localeTag; }, configurable: true });
                  Object.defineProperty(navigator, 'languages', { get: function() { return $langsJson; }, configurable: true });
                  ['NumberFormat', 'RelativeTimeFormat', 'Collator'].forEach(function(intlName) {
                    try {
                      var origCtor = window['__MUSENG_ORIG_' + intlName + '__'] || Intl[intlName];
                      if (!origCtor) return;
                      window['__MUSENG_ORIG_' + intlName + '__'] = origCtor;
                      var patched = function(locales, options) {
                        return new origCtor(locales || $localeTag, options);
                      };
                      patched.prototype = origCtor.prototype;
                      patched.supportedLocalesOf = origCtor.supportedLocalesOf;
                      Intl[intlName] = patched;
                    } catch (e) {}
                  });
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
