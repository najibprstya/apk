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
import java.io.File
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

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
    val port: Int? get() = portText.trim().toIntOrNull()?.takeIf { it in 1..65535 }
    val isValid: Boolean get() = host.trim().isNotEmpty() && port != null

    fun proxyRuleString(): String? {
        val cleanHost = host.trim().removePrefix("http://").removePrefix("https://").removePrefix("socks5://").trimEnd('/')
        val p = port ?: return null
        if (cleanHost.isEmpty()) return null
        return "${protocol.scheme}://$cleanHost:$p"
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
) {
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

object NetworkProxyRepository {
    private const val CONFIG_FILE_NAME = "network_proxy_config.json"

    private fun configFile(context: Context): File =
        File(context.applicationContext.filesDir, CONFIG_FILE_NAME)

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

    fun isDeviceVpnActive(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching false
        val active = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
        caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }.getOrDefault(false)

    suspend fun checkPublicIp(proxyProfile: ProxyServerProfile? = null): IpCheckResult =
        withContext(Dispatchers.IO) {
            val useProxy = proxyProfile != null && proxyProfile.isValid
            val client = buildClient(if (useProxy) proxyProfile else null)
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
                        return@withContext IpCheckResult(
                            isSuccess = false,
                            latencyMs = latency,
                            usedProxy = useProxy,
                            errorMessage = "HTTP ${resp.code} saat mengecek IP.",
                        )
                    }
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    if (json.has("success") && !json.optBoolean("success", true)) {
                        return@withContext fallbackCloudflareTrace(client, start, useProxy)
                    }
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
                        latencyMs = latency,
                        usedProxy = useProxy,
                    )
                }
            } catch (e: Exception) {
                return@withContext fallbackCloudflareTrace(client, start, useProxy)
            }
        }

    private fun fallbackCloudflareTrace(client: OkHttpClient, startMs: Long, usedProxy: Boolean): IpCheckResult =
        try {
            val req = Request.Builder()
                .url("https://www.cloudflare.com/cdn-cgi/trace")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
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
     * Fetches fresh live public HTTP & SOCKS5 proxy servers for SG or US from 4 independent sources
     * (ProxyScrape v4 JSON, Proxifly jsDelivr CDN, Proxifly GitHub Raw, GeoNode), performs a super-fast
     * Stage-1 TCP reachability filter, then Stage-2 real HTTPS verification via Cloudflare trace
     * (zero rate-limit, confirms HTTPS CONNECT works and verifies actual exit country).
     */
    suspend fun fetchAndVerifyBestProxy(
        targetCountry: String,
        maxCandidatesToTest: Int = 90,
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

        // Prioritize HTTP/HTTPS proxies over SOCKS5 for broadest Android WebView compatibility
        val deduped = rawCandidates
            .distinctBy { "${it.host}:${it.port}:${it.protocol.name}" }
            .sortedBy { if (it.protocol == ProxyProtocol.HTTP) 0 else 1 }
            .take(maxCandidatesToTest)

        // Stage 1: ultra-fast parallel TCP port reachability probe (~1.7s max)
        onProgress("Cek koneksi cepat ${deduped.size} node $countryLabel...")
        val tcpSemaphore = Semaphore(16)
        val reachable = coroutineScope {
            deduped.map { candidate ->
                async {
                    tcpSemaphore.withPermit {
                        val ms = quickTcpPing(candidate.host, candidate.port, timeoutMs = 1700)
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
                errorMessage = "Dari ${deduped.size} server $countryLabel, tidak ada port yang merespons. Ketuk coba lagi untuk ambil daftar terbaru.",
            )
        }

        // Stage 2: real HTTPS tunnel check through Cloudflare trace (tiny payload, zero rate limit)
        val httpsPool = reachable.take(36)
        onProgress("${reachable.size} node hidup • Verifikasi HTTPS $countryLabel...")
        val httpsSemaphore = Semaphore(8)
        val verified = coroutineScope {
            httpsPool.map { candidate ->
                async {
                    httpsSemaphore.withPermit {
                        verifyProxyViaCloudflare(candidate, cc)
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
                errorMessage = "${reachable.size} node merespons TCP, namun belum ada yang lolos tunnel HTTPS $countryLabel saat ini. Ketuk lagi untuk scan ulang.",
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
        val browserUa = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        val proxyScrapeV4 = async(Dispatchers.IO) {
            runCatching {
                val url = "https://api.proxyscrape.com/v4/free-proxy-list/get?request=display_proxies&format=json&country=$ccLow"
                val req = Request.Builder().url(url).header("User-Agent", browserUa).build()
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
                browserUa,
                "https://cdn.jsdelivr.net/gh/proxifly/free-proxy-list@main/proxies/countries/$cc/data.json",
                cc,
                "Proxifly",
            )
        }

        val proxiflyRaw = async(Dispatchers.IO) {
            fetchProxiflyList(
                directClient,
                browserUa,
                "https://raw.githubusercontent.com/proxifly/free-proxy-list/main/proxies/countries/$cc/data.json",
                cc,
                "GitHub",
            )
        }

        val geoNode = async(Dispatchers.IO) {
            runCatching {
                val url = "https://proxylist.geonode.com/api/proxy-list?limit=40&page=1&sort_by=lastChecked&sort_type=desc&country=$cc&protocols=http%2Chttps%2Csocks5"
                val req = Request.Builder().url(url).header("User-Agent", browserUa).build()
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

    private fun verifyProxyViaCloudflare(candidate: PublicProxyCandidate, expectedCountry: String): PublicProxyCandidate? {
        return runCatching {
            val proxyType = if (candidate.protocol == ProxyProtocol.SOCKS5) Proxy.Type.SOCKS else Proxy.Type.HTTP
            val client = OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .writeTimeout(5, TimeUnit.SECONDS)
                .proxy(Proxy(proxyType, InetSocketAddress(candidate.host, candidate.port)))
                .build()
            val start = System.currentTimeMillis()
            val req = Request.Builder()
                .url("https://www.cloudflare.com/cdn-cgi/trace")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                val trace = parseCloudflareTrace(resp.body?.string().orEmpty())
                val ip = trace["ip"].orEmpty().trim()
                val cc = trace["loc"].orEmpty().uppercase(Locale.US).trim()
                if (ip.isEmpty()) return@use null
                if (cc.isNotEmpty() && cc != expectedCountry) return@use null
                val defaultTz = regionForVerifiedNode(cc.ifBlank { expectedCountry }, candidate.verifiedTimeZone).defaultTimeZoneId
                candidate.copy(
                    countryCode = cc.ifBlank { expectedCountry },
                    latencyMs = latency,
                    verifiedIp = ip,
                    verifiedTimeZone = candidate.verifiedTimeZone.ifBlank { defaultTz },
                )
            }
        }.getOrNull()
    }

    private fun buildClient(proxyProfile: ProxyServerProfile?): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
        if (proxyProfile != null && proxyProfile.isValid) {
            val cleanHost = proxyProfile.host.trim()
                .removePrefix("http://")
                .removePrefix("https://")
                .removePrefix("socks5://")
                .trimEnd('/')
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
