package com.example.ui.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.IpCheckResult
import com.example.data.NetworkProxyConfig
import com.example.data.NetworkProxyRepository
import com.example.data.ProxyProtocol
import com.example.data.ProxyServerProfile
import com.example.data.PublicProxyCandidate
import com.example.data.RegionProfile
import com.example.ui.theme.AmberBadge
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.InkDark
import com.example.ui.theme.InkLight
import com.example.ui.theme.InkLightMuted
import com.example.ui.theme.InkMuted
import kotlinx.coroutines.delay

@Composable
fun NetworkProxyScreen(
    config: NetworkProxyConfig,
    isNight: Boolean,
    isVpnConnected: Boolean,
    isCheckingIp: Boolean,
    ipResult: IpCheckResult?,
    isTestingProxy: Boolean,
    proxyTestResult: IpCheckResult?,
    isAutoScanning: Boolean,
    autoScanCountry: String,
    autoScanStatus: String,
    autoScanError: String,
    verifiedNodes: List<PublicProxyCandidate>,
    toastMessage: String?,
    onBackToLobby: () -> Unit,
    onSaveConfig: (NetworkProxyConfig) -> Unit,
    onCheckCurrentIp: () -> Unit,
    onTestProxy: (ProxyServerProfile) -> Unit,
    onAutoConnect: (String) -> Unit,
    onSelectVerifiedNode: (PublicProxyCandidate) -> Unit,
    onDisconnectProxy: () -> Unit,
    onClearGeoCache: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBackToLobby)

    var draft by remember(config.updatedAtMs) { mutableStateOf(config) }
    var showPassword by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val bgBrush = if (isNight) {
        Brush.verticalGradient(listOf(Color(0xFF0B1120), Color(0xFF111827), Color(0xFF0F172A)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFEEF2FF), Color(0xFFF8FAFC), Color(0xFFE0F2FE)))
    }
    val cardBg = if (isNight) Color(0xEB1E293B) else Color(0xF5FFFFFF)
    val cardBorder = if (isNight) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isNight) InkLight else InkDark
    val textMuted = if (isNight) InkLightMuted else InkMuted

    val activeProfile = draft.activeProxyProfile

    fun updateActiveProfile(transform: (ProxyServerProfile) -> ProxyServerProfile) {
        val key = draft.selectedRegion.key
        if (key == RegionProfile.DEFAULT.key) return
        val current = draft.profiles[key] ?: ProxyServerProfile(key)
        val updatedMap = draft.profiles.toMutableMap().apply { put(key, transform(current)) }
        draft = draft.copy(
            profiles = updatedMap,
            isAutoProxyActive = false,
            lastAutoNodeLabel = "",
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            // --- TOP HEADER WITH NUMBERED SWITCHER: 1 • Lobby | 2 • VPN / Proxy & TZ ---
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onBackToLobby,
                        modifier = Modifier.testTag("network_back_to_lobby"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali ke Lobby",
                            tint = textPrimary,
                        )
                    }

                    // Explicit 1 / 2 Mode Switcher
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (isNight) Color(0xFF0F172A) else Color(0xFFF1F5F9))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onBackToLobby)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("nav_mode_lobby"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apartment,
                                contentDescription = null,
                                tint = textMuted,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "1 • Lobby",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = textMuted,
                                maxLines = 1,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(IndigoPrimary)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("nav_mode_network"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "2 • Proxy & TZ",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // Live Connection Status Pill
                    val statusColor = when {
                        isVpnConnected -> EmeraldOnline
                        draft.isProxyActive -> Color(0xFF0284C7)
                        draft.isTimeZoneLockActive -> Color(0xFF7C3AED)
                        else -> Color(0xFF64748B)
                    }
                    val statusText = when {
                        isVpnConnected -> "VPN Aktif"
                        draft.isProxyActive -> "Proxy ${draft.selectedRegion.badgeCode}"
                        draft.isTimeZoneLockActive -> "TZ ${draft.selectedRegion.badgeCode}"
                        else -> "Direct"
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(statusColor.copy(alpha = 0.14f))
                            .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusColor),
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // --- ADAPTIVE BODY (2 columns on landscape phones/tablets, 1 column on narrow portrait) ---
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 600.dp
                val scrollState = rememberScrollState()

                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(0.95f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            IdentityCheckCard(
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                textPrimary = textPrimary,
                                textMuted = textMuted,
                                isVpnConnected = isVpnConnected,
                                lockedTzClock = draft.formattedLiveClock(nowMs),
                                lockedTzId = draft.activeTimeZoneId,
                                isTzLocked = draft.isTimeZoneLockActive,
                                isChecking = isCheckingIp,
                                ipResult = ipResult,
                                isProxyActive = config.isProxyActive,
                                activeRegionCode = config.selectedRegion.badgeCode,
                                isScanning = isAutoScanning,
                                onCheckIp = onCheckCurrentIp,
                                onQuickToggleProxy = {
                                    if (config.isProxyActive) {
                                        onDisconnectProxy()
                                    } else {
                                        onAutoConnect("SG")
                                    }
                                },
                            )
                            RegionPickerCard(
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                textPrimary = textPrimary,
                                textMuted = textMuted,
                                isNight = isNight,
                                selectedRegion = draft.selectedRegion,
                                onSelectRegion = { region ->
                                    draft = draft.copy(
                                        selectedRegion = region,
                                        lockTimeZone = region != RegionProfile.DEFAULT,
                                    )
                                },
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1.15f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AutoProxyCard(
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                textPrimary = textPrimary,
                                textMuted = textMuted,
                                isNight = isNight,
                                isProxyActive = config.isProxyActive,
                                isAutoProxyActive = config.isAutoProxyActive && config.isProxyActive,
                                activeNodeLabel = config.lastAutoNodeLabel,
                                activeRegionCode = config.selectedRegion.badgeCode,
                                autoFailoverEnabled = draft.autoFailoverEnabled,
                                isScanning = isAutoScanning,
                                scanCountry = autoScanCountry,
                                scanStatus = autoScanStatus,
                                scanError = autoScanError,
                                verifiedNodes = verifiedNodes,
                                onToggleAutoFailover = { enabled ->
                                    val updated = draft.copy(autoFailoverEnabled = enabled)
                                    draft = updated
                                    onSaveConfig(updated)
                                },
                                onAutoConnect = onAutoConnect,
                                onSelectNode = onSelectVerifiedNode,
                                onDisconnect = onDisconnectProxy,
                            )
                            TimeZoneLockCard(
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                textPrimary = textPrimary,
                                textMuted = textMuted,
                                draft = draft,
                                liveClockText = draft.formattedLiveClock(nowMs),
                                onChange = { draft = it },
                                onClearGeoCache = onClearGeoCache,
                            )
                            ProxyConfigCard(
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                textPrimary = textPrimary,
                                textMuted = textMuted,
                                isNight = isNight,
                                region = draft.selectedRegion,
                                proxyEnabled = draft.proxyEnabled,
                                bypassLocal = draft.bypassLocal,
                                profile = activeProfile,
                                showPassword = showPassword,
                                isTesting = isTestingProxy,
                                testResult = proxyTestResult,
                                onToggleEnabled = { draft = draft.copy(proxyEnabled = it) },
                                onToggleBypassLocal = { draft = draft.copy(bypassLocal = it) },
                                onTogglePassword = { showPassword = !showPassword },
                                onUpdateProfile = ::updateActiveProfile,
                                onTestProxy = { onTestProxy(activeProfile) },
                                onSaveAndApply = { onSaveConfig(draft) },
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        IdentityCheckCard(
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textMuted = textMuted,
                            isVpnConnected = isVpnConnected,
                            lockedTzClock = draft.formattedLiveClock(nowMs),
                            lockedTzId = draft.activeTimeZoneId,
                            isTzLocked = draft.isTimeZoneLockActive,
                            isChecking = isCheckingIp,
                            ipResult = ipResult,
                            isProxyActive = config.isProxyActive,
                            activeRegionCode = config.selectedRegion.badgeCode,
                            isScanning = isAutoScanning,
                            onCheckIp = onCheckCurrentIp,
                            onQuickToggleProxy = {
                                if (config.isProxyActive) {
                                    onDisconnectProxy()
                                } else {
                                    onAutoConnect("SG")
                                }
                            },
                        )
                        AutoProxyCard(
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textMuted = textMuted,
                            isNight = isNight,
                            isProxyActive = config.isProxyActive,
                            isAutoProxyActive = config.isAutoProxyActive && config.isProxyActive,
                            activeNodeLabel = config.lastAutoNodeLabel,
                            activeRegionCode = config.selectedRegion.badgeCode,
                            autoFailoverEnabled = draft.autoFailoverEnabled,
                            isScanning = isAutoScanning,
                            scanCountry = autoScanCountry,
                            scanStatus = autoScanStatus,
                            scanError = autoScanError,
                            verifiedNodes = verifiedNodes,
                            onToggleAutoFailover = { enabled ->
                                val updated = draft.copy(autoFailoverEnabled = enabled)
                                draft = updated
                                onSaveConfig(updated)
                            },
                            onAutoConnect = onAutoConnect,
                            onSelectNode = onSelectVerifiedNode,
                            onDisconnect = onDisconnectProxy,
                        )
                        RegionPickerCard(
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textMuted = textMuted,
                            isNight = isNight,
                            selectedRegion = draft.selectedRegion,
                            onSelectRegion = { region ->
                                draft = draft.copy(
                                    selectedRegion = region,
                                    lockTimeZone = region != RegionProfile.DEFAULT,
                                )
                            },
                        )
                        TimeZoneLockCard(
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textMuted = textMuted,
                            draft = draft,
                            liveClockText = draft.formattedLiveClock(nowMs),
                            onChange = { draft = it },
                            onClearGeoCache = onClearGeoCache,
                        )
                        ProxyConfigCard(
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textMuted = textMuted,
                            isNight = isNight,
                            region = draft.selectedRegion,
                            proxyEnabled = draft.proxyEnabled,
                            bypassLocal = draft.bypassLocal,
                            profile = activeProfile,
                            showPassword = showPassword,
                            isTesting = isTestingProxy,
                            testResult = proxyTestResult,
                            onToggleEnabled = { draft = draft.copy(proxyEnabled = it) },
                            onToggleBypassLocal = { draft = draft.copy(bypassLocal = it) },
                            onTogglePassword = { showPassword = !showPassword },
                            onUpdateProfile = ::updateActiveProfile,
                            onTestProxy = { onTestProxy(activeProfile) },
                            onSaveAndApply = { onSaveConfig(draft) },
                        )
                    }
                }
            }
        }

        // Floating toast confirmation
        AnimatedVisibility(
            visible = !toastMessage.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xEE1E1B4B),
                border = BorderStroke(1.dp, Color(0xFF818CF8)),
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = EmeraldOnline,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = toastMessage.orEmpty(),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun IdentityCheckCard(
    cardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textMuted: Color,
    isVpnConnected: Boolean,
    lockedTzClock: String,
    lockedTzId: String,
    isTzLocked: Boolean,
    isChecking: Boolean,
    ipResult: IpCheckResult?,
    isProxyActive: Boolean,
    activeRegionCode: String,
    isScanning: Boolean,
    onCheckIp: () -> Unit,
    onQuickToggleProxy: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VpnKey,
                        contentDescription = null,
                        tint = IndigoPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Status IP & Koneksi",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = textPrimary,
                    )
                }
                val isProtected = isProxyActive || isVpnConnected
                val pillLabel = when {
                    isProxyActive -> "Proxy $activeRegionCode Aktif"
                    isVpnConnected -> "Tunnel Aktif"
                    else -> "Direct"
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isProtected) EmeraldOnline.copy(alpha = 0.16f) else Color(0x1864748B),
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = pillLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isProtected) EmeraldOnline else textMuted,
                    )
                }
            }

            // Detected IP Summary Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x0D4F46E5))
                    .border(1.dp, IndigoPrimary.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                    .padding(10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when {
                                isChecking -> "Mengecek alamat IP..."
                                ipResult?.isSuccess == true -> ipResult.ip
                                ipResult != null -> "Gagal cek IP"
                                else -> "Ketuk Cek IP untuk lihat lokasi asli"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            ),
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (ipResult?.isSuccess == true && ipResult.latencyMs > 0L) {
                            val pingColor = when {
                                ipResult.latencyMs <= 160L -> EmeraldOnline
                                ipResult.latencyMs <= 420L -> Color(0xFFD97706)
                                else -> Color(0xFFDC2626)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = pingColor,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "${ipResult.latencyMs} ms",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = pingColor,
                                )
                            }
                        }
                    }

                    if (ipResult?.isSuccess == true) {
                        val loc = listOf(ipResult.city, ipResult.country, ipResult.countryCode.takeIf { it.isNotBlank() }?.let { "($it)" })
                            .filter { !it.isNullOrBlank() }
                            .joinToString(" ")
                        Text(
                            text = listOfNotNull(
                                loc.takeIf { it.isNotBlank() },
                                ipResult.timeZone.takeIf { it.isNotBlank() },
                                ipResult.isp.takeIf { it.isNotBlank() },
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                            color = textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (ipResult.latencyMs > 0L) {
                            val qualityLabel = when {
                                ipResult.latencyMs <= 160L && ipResult.jitterMs <= 90L -> "Cepat & Stabil"
                                ipResult.latencyMs <= 420L && ipResult.jitterMs <= 160L -> "Stabil (Wajar jarak server)"
                                else -> "Ping Tinggi / Padat"
                            }
                            val metricsDetail = listOfNotNull(
                                "Tunnel: ${ipResult.latencyMs} ms",
                                ipResult.jitterMs.takeIf { it > 0L }?.let { "Jitter ±${it} ms" },
                                ipResult.handshakeMs.takeIf { it > 0L }?.let { "Handshake ${it} ms" },
                                qualityLabel,
                            ).joinToString(" • ")
                            Text(
                                text = metricsDetail,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val routeText = when {
                            ipResult.museReachable && ipResult.googleReachable -> "Muse AI & Google Login siap diakses"
                            ipResult.museReachable -> "Muse AI bisa diakses"
                            else -> ipResult.errorMessage.ifBlank { "Proxy belum tembus internet ke Muse AI — ganti node lain" }
                        }
                        Text(
                            text = routeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.8.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = if (ipResult.museReachable) EmeraldOnline else Color(0xFFDC2626),
                        )
                    } else if (ipResult != null && ipResult.errorMessage.isNotBlank()) {
                        Text(
                            text = ipResult.errorMessage,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                            color = Color(0xFFDC2626),
                        )
                    }

                    HorizontalDivider(color = cardBorder.copy(alpha = 0.7f), modifier = Modifier.padding(vertical = 3.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isTzLocked) "TZ Terkunci: $lockedTzId" else "TZ Perangkat: $lockedTzId",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (isTzLocked) IndigoPrimary else textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = lockedTzClock,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                            ),
                            color = textPrimary,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onCheckIp,
                    enabled = !isChecking,
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("check_ip_button"),
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(15.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cek IP", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onQuickToggleProxy,
                    enabled = !isScanning,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isProxyActive) Color(0xFFEF4444).copy(alpha = 0.5f) else EmeraldOnline.copy(alpha = 0.55f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_auto_sg_button"),
                ) {
                    if (isScanning && !isProxyActive) {
                        CircularProgressIndicator(
                            color = EmeraldOnline,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (isProxyActive) Icons.Rounded.PowerSettingsNew else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (isProxyActive) Color(0xFFDC2626) else EmeraldOnline,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            isProxyActive -> "Matikan Proxy"
                            isScanning -> "Scanning..."
                            else -> "Auto SG"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isProxyActive) Color(0xFFDC2626) else EmeraldOnline,
                    )
                }
            }
        }
    }
}

@Composable
private fun RegionPickerCard(
    cardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textMuted: Color,
    isNight: Boolean,
    selectedRegion: RegionProfile,
    onSelectRegion: (RegionProfile) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = Color(0xFF059669),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Pilih Wilayah Target",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = textPrimary,
                )
            }

            RegionProfile.entries.forEach { region ->
                val selected = selectedRegion == region
                val accent = Color(region.accentHex)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            when {
                                selected && isNight -> accent.copy(alpha = 0.24f)
                                selected -> accent.copy(alpha = 0.11f)
                                else -> Color.Transparent
                            },
                        )
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else cardBorder.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable { onSelectRegion(region) }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("region_${region.key.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = region.badgeCode,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                            ),
                            color = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = region.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            ),
                            color = textPrimary,
                            maxLines = 1,
                        )
                        Text(
                            text = region.subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                            color = textMuted,
                            maxLines = 1,
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Terpilih",
                            tint = accent,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeZoneLockCard(
    cardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textMuted: Color,
    draft: NetworkProxyConfig,
    liveClockText: String,
    onChange: (NetworkProxyConfig) -> Unit,
    onClearGeoCache: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = Color(0xFF7C3AED),
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "Lock Time Zone, WebRTC & Lokasi",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = textPrimary,
                        )
                        Text(
                            text = "Jam target: $liveClockText",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = IndigoPrimary,
                        )
                    }
                }
                Switch(
                    checked = draft.lockTimeZone,
                    onCheckedChange = { onChange(draft.copy(lockTimeZone = it)) },
                    modifier = Modifier.testTag("toggle_lock_timezone"),
                )
            }

            if (draft.selectedRegion == RegionProfile.CUSTOM) {
                OutlinedTextField(
                    value = draft.customTimeZoneId,
                    onValueChange = { onChange(draft.copy(customTimeZoneId = it)) },
                    label = { Text("IANA Time Zone ID (contoh: Asia/Tokyo)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_timezone_input"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kunci Bahasa Browser (Locale)",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = textPrimary,
                    )
                    Text(
                        text = "Accept-Language & Intl → ${draft.selectedRegion.localeTag}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = textMuted,
                    )
                }
                Switch(
                    checked = draft.spoofLocale,
                    onCheckedChange = { onChange(draft.copy(spoofLocale = it)) },
                    modifier = Modifier.testTag("toggle_spoof_locale"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kunci Koordinat Geolocation",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = textPrimary,
                    )
                    Text(
                        text = "GPS WebView diselaraskan ke wilayah ${draft.selectedRegion.badgeCode}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = textMuted,
                    )
                }
                Switch(
                    checked = draft.spoofGeolocation,
                    onCheckedChange = { onChange(draft.copy(spoofGeolocation = it)) },
                    modifier = Modifier.testTag("toggle_spoof_geo"),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x147C3AED))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = Color(0xFF7C3AED),
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "Pelindung Anti-Bocor Indonesia aktif: Date/Intl/Locale proses, Accept-Language, & blokir WebRTC UDP STUN di 10 slot. Jika pakai VPN HP (WARP/Proton/dll), cukup nyalakan Lock TZ & Locale sesuai negara VPN lalu tap Simpan.",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.7.sp),
                    color = textMuted,
                )
            }

            OutlinedButton(
                onClick = onClearGeoCache,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clear_geo_cache_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = IndigoPrimary,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Reset Cookie & Cache Geo Muse (10 Akun)",
                    fontSize = 11.5.sp,
                    color = textPrimary,
                )
            }
        }
    }
}

@Composable
private fun AutoProxyCard(
    cardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textMuted: Color,
    isNight: Boolean,
    isProxyActive: Boolean,
    isAutoProxyActive: Boolean,
    activeNodeLabel: String,
    activeRegionCode: String,
    autoFailoverEnabled: Boolean,
    isScanning: Boolean,
    scanCountry: String,
    scanStatus: String,
    scanError: String,
    verifiedNodes: List<PublicProxyCandidate>,
    onToggleAutoFailover: (Boolean) -> Unit,
    onAutoConnect: (String) -> Unit,
    onSelectNode: (PublicProxyCandidate) -> Unit,
    onDisconnect: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isProxyActive) 1.5.dp else 1.dp,
            color = if (isProxyActive) EmeraldOnline.copy(alpha = 0.65f) else cardBorder,
        ),
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF059669), Color(0xFF2563EB)),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Auto Scan Proxy SG & Jepang",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isProxyActive) {
                                "Aktif • $activeRegionCode • ${activeNodeLabel.ifBlank { "Proxy manual" }}"
                            } else {
                                "1 ketuk scan otomatis node SG / JP tercepat untuk Muse AI"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.8.sp),
                            color = if (isProxyActive) EmeraldOnline else textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (isProxyActive) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("auto_proxy_disconnect_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = "Putuskan proxy",
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Off", fontSize = 11.sp, color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Primary 1-Tap Auto Scan Buttons: Singapura & Jepang
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onAutoConnect("SG") },
                    enabled = !isScanning,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("auto_connect_sg_button"),
                ) {
                    if (isScanning && scanCountry == "SG") {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        "Scan SG",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                    )
                }

                Button(
                    onClick = { onAutoConnect("JP") },
                    enabled = !isScanning,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("auto_connect_jp_button"),
                ) {
                    if (isScanning && scanCountry == "JP") {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        "Scan Jepang",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }

            // Live scan progress banner
            if (isScanning && scanStatus.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(IndigoPrimary.copy(alpha = 0.10f))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        color = IndigoPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = scanStatus,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                        color = IndigoPrimary,
                    )
                }
            }

            if (scanError.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x16DC2626))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = scanError,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color(0xFF991B1B),
                    )
                }
            }

            // Verified live nodes returned by latest scan (1-tap switch)
            if (verifiedNodes.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "Server Aktif Terverifikasi (${verifiedNodes.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = textMuted,
                    )
                    verifiedNodes.take(4).forEach { node ->
                        val isCurrent = isAutoProxyActive && activeNodeLabel == node.label
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isCurrent -> EmeraldOnline.copy(alpha = 0.14f)
                                        isNight -> Color(0xFF0F172A)
                                        else -> Color(0xFFF8FAFC)
                                    },
                                )
                                .border(
                                    1.dp,
                                    if (isCurrent) EmeraldOnline else cardBorder.copy(alpha = 0.7f),
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { onSelectNode(node) }
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = node.countryCode,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                ),
                                color = when (node.countryCode) {
                                    "SG" -> Color(0xFF059669)
                                    "JP" -> Color(0xFFE11D48)
                                    else -> Color(0xFF7C3AED)
                                },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${node.verifiedIp.ifBlank { node.host }}:${node.port}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.5.sp,
                                    ),
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = listOfNotNull(
                                        node.verifiedCity.takeIf { it.isNotBlank() },
                                        node.jitterMs.takeIf { it > 0L }?.let { "±${it}ms" },
                                        node.uptimePct.takeIf { it > 0 }?.let { "Uptime ${it}%" },
                                        node.source,
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val nodePingColor = when {
                                isCurrent -> EmeraldOnline
                                node.latencyMs <= 160L -> EmeraldOnline
                                node.latencyMs <= 420L -> IndigoPrimary
                                else -> Color(0xFFD97706)
                            }
                            Text(
                                text = if (isCurrent) "Dipakai" else "${node.latencyMs}ms",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp,
                                ),
                                color = nodePingColor,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-Ganti Server jika Putus",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
                        color = textPrimary,
                    )
                    Text(
                        text = "WebView otomatis cari node SG/JP baru saat error/timeout",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = textMuted,
                    )
                }
                Switch(
                    checked = autoFailoverEnabled,
                    onCheckedChange = onToggleAutoFailover,
                    modifier = Modifier.testTag("toggle_auto_failover"),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AmberBadge.copy(alpha = 0.12f))
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = AmberBadge,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "Auto Scan memprioritaskan SOCKS5 anti-bocor (tidak mengirim header IP asli) & menyaring proxy transparan. Jika node publik gratis sering putus saat jam sibuk, gunakan VPN HP + Lock TZ di atas atau tempel proxy pribadi SOCKS5/HTTP di bawah.",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.3.sp),
                    color = textMuted,
                )
            }
        }
    }
}

@Composable
private fun ProxyConfigCard(
    cardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textMuted: Color,
    isNight: Boolean,
    region: RegionProfile,
    proxyEnabled: Boolean,
    bypassLocal: Boolean,
    profile: ProxyServerProfile,
    showPassword: Boolean,
    isTesting: Boolean,
    testResult: IpCheckResult?,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleBypassLocal: (Boolean) -> Unit,
    onTogglePassword: () -> Unit,
    onUpdateProfile: ((ProxyServerProfile) -> ProxyServerProfile) -> Unit,
    onTestProxy: () -> Unit,
    onSaveAndApply: () -> Unit,
) {
    val isDefault = region == RegionProfile.DEFAULT
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = null,
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "Proxy Server (${region.label})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Berlaku untuk WebView :acc1–:acc10",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = textMuted,
                        )
                    }
                }
                Switch(
                    checked = proxyEnabled && !isDefault,
                    enabled = !isDefault,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("toggle_proxy_enabled"),
                )
            }

            if (isDefault) {
                Text(
                    text = "Pilih Singapura (SG), Jepang (JP), atau Kustom di sebelah kiri untuk mengatur server proxy.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = textMuted,
                )
            } else {
                // Protocol selector
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProxyProtocol.entries.forEach { proto ->
                        val active = profile.protocol == proto
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    when {
                                        active -> IndigoPrimary
                                        isNight -> Color(0xFF0F172A)
                                        else -> Color(0xFFF1F5F9)
                                    },
                                )
                                .clickable { onUpdateProfile { it.copy(protocol = proto) } }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("proxy_proto_${proto.name.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = proto.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (active) Color.White else textPrimary,
                            )
                        }
                    }
                }

                // Host & Port row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = profile.host,
                        onValueChange = { v ->
                            val isPasteOrFullUri = v.contains("://") ||
                                v.contains('@') ||
                                v.count { it == ':' } >= 3 ||
                                (v.contains(':') && (v.length - profile.host.length) > 2)
                            val parsed = if (isPasteOrFullUri) {
                                NetworkProxyRepository.parseProxyInputString(v, region.key)
                            } else {
                                null
                            }
                            if (parsed != null) {
                                onUpdateProfile {
                                    parsed.copy(
                                        username = parsed.username.ifBlank { it.username },
                                        password = parsed.password.ifBlank { it.password },
                                    )
                                }
                            } else {
                                onUpdateProfile { it.copy(host = v) }
                            }
                        },
                        label = { Text("Host / Tempel URL Proxy") },
                        placeholder = { Text("ip:port atau socks5://user:pass@ip:port") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.7f)
                            .testTag("proxy_host_input"),
                    )
                    OutlinedTextField(
                        value = profile.portText,
                        onValueChange = { v ->
                            val digits = v.filter { it.isDigit() }.take(5)
                            onUpdateProfile { it.copy(portText = digits) }
                        },
                        label = { Text("Port") },
                        placeholder = { Text("8080") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("proxy_port_input"),
                    )
                }

                // Optional Auth row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = profile.username,
                        onValueChange = { v -> onUpdateProfile { it.copy(username = v) } },
                        label = { Text("Username (opsional)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("proxy_user_input"),
                    )
                    OutlinedTextField(
                        value = profile.password,
                        onValueChange = { v -> onUpdateProfile { it.copy(password = v) } },
                        label = { Text("Password (opsional)") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = onTogglePassword) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "Sembunyikan sandi" else "Lihat sandi",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("proxy_pass_input"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Bypass alamat lokal / LAN",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = textMuted,
                    )
                    Switch(
                        checked = bypassLocal,
                        onCheckedChange = onToggleBypassLocal,
                        modifier = Modifier.testTag("toggle_bypass_local"),
                    )
                }

                // Live Proxy Test Result Banner
                testResult?.let { res ->
                    val fullyReady = res.isSuccess && res.museReachable
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (fullyReady) EmeraldOnline.copy(alpha = 0.14f) else Color(0x18DC2626),
                            )
                            .border(
                                1.dp,
                                if (fullyReady) EmeraldOnline.copy(alpha = 0.4f) else Color(0x44DC2626),
                                RoundedCornerShape(12.dp),
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (fullyReady) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (fullyReady) EmeraldOnline else Color(0xFFDC2626),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = when {
                                fullyReady -> {
                                    "Proxy OK & Siap Muse AI • IP ${res.ip} ${if (res.countryCode.isNotBlank()) "(${res.countryCode})" else ""} • ${res.latencyMs} ms"
                                }
                                res.isSuccess -> {
                                    "Terhubung ke IP ${res.ip}, tetapi gagal akses muse.ai (${res.errorMessage.ifBlank { "diblokir/no internet" }})"
                                }
                                else -> {
                                    "Proxy gagal: ${res.errorMessage}"
                                }
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                            ),
                            color = if (fullyReady) Color(0xFF065F46) else Color(0xFF991B1B),
                        )
                    }
                }
            }

            // Security disclaimer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AmberBadge.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = AmberBadge,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "Isi Host, Port, serta Username & Password (jika ada) untuk memakai proxy pribadi HTTP / SOCKS5 SG atau JP. Semua WebView :acc1–:acc10 langsung melewati proxy yang aktif.",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.8.sp),
                    color = textMuted,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!isDefault) {
                    OutlinedButton(
                        onClick = onTestProxy,
                        enabled = !isTesting && profile.isValid,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_proxy_button"),
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = IndigoPrimary,
                                modifier = Modifier.size(15.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = null,
                                tint = IndigoPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tes Proxy", fontSize = 12.sp, color = textPrimary)
                    }
                }

                Button(
                    onClick = onSaveAndApply,
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("save_network_config_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan & Terapkan", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
