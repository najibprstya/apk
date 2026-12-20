package com.example.slots

import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.data.AccountSlot
import com.example.data.LocalProxyRelay
import com.example.data.NetworkProxyConfig
import com.example.data.NetworkProxyRepository
import com.example.data.ProxyProtocol
import com.example.data.PublicProxyCandidate
import com.example.data.RegionProfile
import com.example.data.SlotPrefsRepository
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.MusengTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

abstract class BaseSlotActivity(private val slot: Int) : ComponentActivity() {
    private var webView: WebView? = null
    private var popupWebView by mutableStateOf<WebView?>(null)
    private var localProxyRelay: LocalProxyRelay? = null
    private var fileCallback: android.webkit.ValueCallback<Array<Uri>>? = null
    private var pendingPermRequest: PermissionRequest? = null
    private var loadProgress by mutableIntStateOf(0)
    private var currentTitle by mutableStateOf("Akun $slot")
    private var currentUrl by mutableStateOf("")
    private var isPageLoading by mutableStateOf(true)
    private var loadErrorMsg by mutableStateOf<String?>(null)
    private var isLinked by mutableStateOf(false)
    private var isExpanded by mutableStateOf(false)
    private var showSwitcherBar by mutableStateOf(true)
    private var allSlots by mutableStateOf<List<AccountSlot>>(emptyList())
    private var linkedMap by mutableStateOf<Map<Int, Boolean>>(emptyMap())
    private var networkConfig by mutableStateOf(NetworkProxyConfig())
    private var pendingPrompt: String? = null
    private var isVpnActive by mutableStateOf(false)
    private var isFailoverScanning by mutableStateOf(false)
    private var failoverAttempts = 0
    private val triedNodeKeys = mutableSetOf<String>()

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uris: Array<Uri>? = if (result.resultCode == RESULT_OK && result.data != null) {
                val data = result.data!!
                when {
                    data.data != null -> arrayOf(data.data!!)
                    data.clipData != null -> Array(data.clipData!!.itemCount) { i ->
                        data.clipData!!.getItemAt(i).uri
                    }
                    else -> null
                }
            } else {
                null
            }
            fileCallback?.onReceiveValue(uris)
            fileCallback = null
        }

    private val mediaPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val req = pendingPermRequest ?: return@registerForActivityResult
            pendingPermRequest = null
            if (grants.values.any { it }) {
                req.grant(req.resources)
            } else {
                req.deny()
            }
        }

    private fun refreshLinkedSnapshot() {
        val loaded = SlotPrefsRepository.loadAll(this)
        allSlots = loaded
        linkedMap = loaded.associate { it.id to SlotPrefsRepository.isCrossProcessLinked(this, it.id) }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        // Multi-process WebView isolation: must run before creating any WebView in this process
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                WebView.setDataDirectorySuffix("acc$slot")
            } catch (_: IllegalStateException) {
                // Already set in this process
            }
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        disableTransition()

        refreshLinkedSnapshot()
        networkConfig = NetworkProxyRepository.load(this)
        isVpnActive = NetworkProxyRepository.isDeviceVpnActive(this)
        val rawInitialUrl = intent.getStringExtra(EXTRA_SLOT_URL)
            ?.let { SlotPrefsRepository.sanitizeUrl(it) }
            ?: SlotPrefsRepository.urlForSlot(this, slot)
        val startUrl = normalizeMuseUrl(rawInitialUrl)
        val slotName = intent.getStringExtra(EXTRA_SLOT_NAME)
            ?.takeIf { it.isNotBlank() }
            ?: SlotPrefsRepository.nameForSlot(this, slot)
        currentTitle = slotName
        currentUrl = startUrl
        isLinked = linkedMap[slot] == true
        pendingPrompt = intent.getStringExtra(EXTRA_INITIAL_PROMPT)?.trim()?.takeIf { it.isNotEmpty() }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val popup = popupWebView
                    if (popup != null) {
                        if (popup.canGoBack()) popup.goBack() else dismissPopupWebView()
                        return
                    }
                    val wv = webView
                    if (wv != null && wv.canGoBack()) {
                        wv.goBack()
                    } else {
                        finishWithResult()
                    }
                }
            },
        )

        setContent {
            MusengTheme(darkTheme = false) {
                val backdropInteraction = remember { MutableInteractionSource() }
                val cardInteraction = remember { MutableInteractionSource() }
                val safeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                val switcherVisible = showSwitcherBar

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (isExpanded) Color.White else Color(0x520B1120))
                        .clickable(
                            interactionSource = backdropInteraction,
                            indication = null,
                        ) {
                            if (!isExpanded) finishWithResult()
                        }
                        .windowInsetsPadding(safeInsets)
                        .imePadding()
                        .padding(
                            horizontal = if (isExpanded) 0.dp else 8.dp,
                            vertical = if (isExpanded) 0.dp else 6.dp,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    val cardShape = if (isExpanded) RoundedCornerShape(0.dp) else RoundedCornerShape(18.dp)
                    Surface(
                        shape = cardShape,
                        color = Color.White,
                        border = if (isExpanded) null else BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        shadowElevation = 0.dp, // Avoid heavy translucent GPU blur over office canvas
                        modifier = Modifier
                            .then(
                                if (isExpanded) {
                                    Modifier.fillMaxSize()
                                } else {
                                    Modifier
                                        .fillMaxWidth(0.99f)
                                        .widthIn(max = 1040.dp)
                                        .fillMaxHeight(0.98f)
                                },
                            )
                            .clickable(
                                interactionSource = cardInteraction,
                                indication = null,
                                onClick = {},
                            )
                            .testTag("floating_muse_dialog"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White),
                        ) {
                            // Ultra-slim top bar so Muse AI chat gets maximum vertical height!
                            Surface(
                                color = Color(0xFFFAFAFC),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (isExpanded) 40.dp else 44.dp)
                                        .padding(start = 8.dp, end = 2.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(Color(0xFF6366F1), Color(0xFF7C3AED)),
                                                ),
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = "Muse AI",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (isLinked) EmeraldOnline else Color(0xFFF59E0B)),
                                        )
                                        Text(
                                            text = currentTitle,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = Color(0xFF0F172A),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        val netTag = when {
                                            isVpnActive -> "VPN"
                                            else -> networkConfig.compactHudBadge()
                                        }
                                        if (netTag != null) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(if (isVpnActive) Color(0xFFECFDF5) else Color(0xFFEEF2FF))
                                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                                            ) {
                                                Text(
                                                    text = netTag,
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isVpnActive) EmeraldOnline else IndigoPrimary,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }

                                    // Compact Akun toggle chip (lets user hide/show Akun 1..10 bar anytime!)
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (switcherVisible) Color(0xFFEEF2FF) else Color(0xFFF1F5F9))
                                            .clickable { showSwitcherBar = !showSwitcherBar }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                            .testTag("slot_toggle_switcher_button"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Group,
                                                contentDescription = "Pilih Akun",
                                                tint = IndigoPrimary,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Text(
                                                text = "Akun $slot",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = IndigoPrimary,
                                                maxLines = 1,
                                            )
                                        }
                                    }

                                    // Compact status/sync pill
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isLinked) Color(0xFFECFDF5) else Color(0xFFFFFBEB))
                                            .clickable {
                                                markSlotLinked("muse.ai")
                                                Toast.makeText(
                                                    this@BaseSlotActivity,
                                                    "$slotName terhubung!",
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                            .padding(horizontal = 7.dp, vertical = 4.dp)
                                            .testTag("slot_link_confirm_button"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = if (isLinked) "Terhubung" else "Aktifkan",
                                            tint = if (isLinked) EmeraldOnline else Color(0xFFF59E0B),
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            val wv = webView
                                            if (wv != null && wv.canGoBack()) wv.goBack() else finishWithResult()
                                        },
                                        modifier = Modifier.testTag("slot_back_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Kembali",
                                            tint = Color(0xFF334155),
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            loadErrorMsg = null
                                            isPageLoading = true
                                            val target = currentUrl.ifBlank { startUrl }
                                            webView?.loadUrl(target)
                                        },
                                        modifier = Modifier.testTag("slot_reload_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Muat ulang",
                                            tint = IndigoPrimary,
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            val nextExp = !isExpanded
                                            isExpanded = nextExp
                                            // Auto-hide switcher bar in fullscreen so chat occupies ~90%+ of screen!
                                            showSwitcherBar = !nextExp
                                        },
                                        modifier = Modifier.testTag("slot_expand_toggle_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (isExpanded) {
                                                Icons.Rounded.CloseFullscreen
                                            } else {
                                                Icons.Rounded.OpenInFull
                                            },
                                            contentDescription = if (isExpanded) "Perkecil dialog" else "Layar penuh",
                                            tint = Color(0xFF334155),
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }

                                    IconButton(
                                        onClick = { finishWithResult() },
                                        modifier = Modifier.testTag("lobby_return_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Tutup dialog obrolan",
                                            tint = Color(0xFF334155),
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                            }

                            // Collapsible Akun 1..10 strip (cached linked state, zero disk I/O per frame!)
                            if (switcherVisible) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFFF8FAFC))
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    allSlots.forEach { acc ->
                                        val selected = acc.id == slot
                                        val accLinked = if (selected) isLinked else (linkedMap[acc.id] == true)
                                        val dotColor = Color(acc.shirtColorHex)
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) Color(0xFFEEF2FF) else Color.White,
                                            border = BorderStroke(
                                                width = if (selected) 1.5.dp else 1.dp,
                                                color = if (selected) IndigoPrimary else Color(0xFFE2E8F0),
                                            ),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    if (!selected) switchToSlot(acc.id)
                                                }
                                                .testTag("slot_switcher_chip_${acc.id}"),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = acc.id.toString(),
                                                        color = Color.White,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                }
                                                Text(
                                                    text = acc.name,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 10.sp,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    ),
                                                    color = if (selected) Color(0xFF1E1B4B) else Color(0xFF334155),
                                                    maxLines = 1,
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (accLinked) EmeraldOnline else Color(0xFFF59E0B),
                                                        ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)

                            if (loadProgress in 1..99) {
                                LinearProgressIndicator(
                                    progress = { loadProgress / 100f },
                                    color = IndigoPrimary,
                                    trackColor = Color(0xFFEEF2FF),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp),
                                )
                            }

                            // Hardware-accelerated live, realtime Muse AI WebView filling 100% of remaining space!
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .background(Color.White),
                            ) {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { ctx ->
                                        WebView(ctx).apply {
                                            webView = this
                                            setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                            )
                                            setBackgroundColor(android.graphics.Color.WHITE)
                                            setInitialScale(0)
                                            CookieManager.getInstance().setAcceptCookie(true)
                                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                            settings.apply {
                                                javaScriptEnabled = true
                                                domStorageEnabled = true
                                                databaseEnabled = true
                                                mediaPlaybackRequiresUserGesture = false
                                                loadWithOverviewMode = false
                                                useWideViewPort = true
                                                textZoom = 100
                                                allowFileAccess = false
                                                allowContentAccess = true
                                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                                cacheMode = WebSettings.LOAD_DEFAULT
                                                setSupportMultipleWindows(true)
                                                javaScriptCanOpenWindowsAutomatically = true
                                                userAgentString = userAgentString
                                                    ?.replace("; wv)", ")")
                                                    ?.replace("; wv", "")
                                                    ?: userAgentString
                                            }
                                            val tzScript = NetworkProxyRepository.buildTimeZoneLockScript(networkConfig)
                                            if (tzScript.isNotEmpty() && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                                                runCatching {
                                                    WebViewCompat.addDocumentStartJavaScript(this, tzScript, setOf("*"))
                                                }
                                            }
                                            webViewClient = object : WebViewClient() {
                                                override fun onReceivedHttpAuthRequest(
                                                    view: WebView?,
                                                    handler: HttpAuthHandler?,
                                                    host: String?,
                                                    realm: String?,
                                                ) {
                                                    val profile = networkConfig.activeProxyProfile
                                                    if (networkConfig.isProxyActive && profile.username.isNotBlank() && handler != null) {
                                                        handler.proceed(profile.username.trim(), profile.password)
                                                    } else {
                                                        super.onReceivedHttpAuthRequest(view, handler, host, realm)
                                                    }
                                                }

                                                override fun onPageStarted(
                                                    view: WebView?,
                                                    url: String?,
                                                    favicon: android.graphics.Bitmap?,
                                                ) {
                                                    isPageLoading = true
                                                    loadErrorMsg = null
                                                    if (!url.isNullOrBlank()) currentUrl = url
                                                    if (tzScript.isNotEmpty()) {
                                                        view?.evaluateJavascript(tzScript, null)
                                                    }
                                                }

                                                override fun onPageFinished(view: WebView?, url: String?) {
                                                    isPageLoading = false
                                                    if (!url.isNullOrBlank()) currentUrl = url
                                                    failoverAttempts = 0
                                                    CookieManager.getInstance().flush()
                                                    if (tzScript.isNotEmpty()) {
                                                        view?.evaluateJavascript(tzScript, null)
                                                    }
                                                    view?.title?.takeIf { it.isNotBlank() && it != "about:blank" }?.let { pageTitle ->
                                                        currentTitle = if (pageTitle.length > 18) {
                                                            "$slotName • ${pageTitle.take(18)}"
                                                        } else {
                                                            "$slotName • $pageTitle"
                                                        }
                                                    }
                                                    // Ensure Muse AI stretches full width edge-to-edge without wasted side margins
                                                    if (url != null && url.contains("muse.ai", ignoreCase = true)) {
                                                        view?.evaluateJavascript(
                                                            "(function(){if(!document.getElementById('museng-fullwidth')){var s=document.createElement('style');s.id='museng-fullwidth';s.textContent='html,body{width:100%!important;max-width:100vw!important;margin:0!important;padding:0!important;}main,[class*=\"max-w\"]{max-width:100%!important;}';document.head&&document.head.appendChild(s);}var t=(document.body&&document.body.innerText)||'';return JSON.stringify({notFound:t.indexOf('Halaman tidak ditemukan')>=0||t.indexOf('Page not found')>=0,hasChat:t.indexOf('Kirim pesan')>=0||t.indexOf('sedang bekerja')>=0||t.indexOf('Send a message')>=0||t.indexOf('New chat')>=0});})();",
                                                        ) { res ->
                                                            val raw = res.orEmpty()
                                                            val notFound = raw.contains("\"notFound\":true")
                                                            val hasChat = raw.contains("\"hasChat\":true")
                                                            val hasCookie = !CookieManager.getInstance().getCookie(MUSE_HOME_URL).isNullOrBlank()
                                                            if (notFound) {
                                                                view.loadUrl(MUSE_HOME_URL)
                                                            } else if (hasChat || hasCookie) {
                                                                markSlotLinked("muse.ai")
                                                            }
                                                        }
                                                        val promptToFill = pendingPrompt
                                                        if (!promptToFill.isNullOrBlank()) {
                                                            pendingPrompt = null
                                                            fillPromptIntoMuseWebView(view, promptToFill)
                                                        }
                                                    }
                                                }

                                                override fun onReceivedError(
                                                    view: WebView?,
                                                    request: WebResourceRequest?,
                                                    error: WebResourceError?,
                                                ) {
                                                    if (request?.isForMainFrame == true) {
                                                        val errDesc = error?.description?.toString().orEmpty()
                                                        val isProxyLikeError = networkConfig.isProxyActive &&
                                                            (errDesc.contains("PROXY", true) ||
                                                                errDesc.contains("TIMED_OUT", true) ||
                                                                errDesc.contains("CONNECTION_REFUSED", true) ||
                                                                errDesc.contains("CONNECTION_RESET", true) ||
                                                                errDesc.contains("TUNNEL", true) ||
                                                                errDesc.contains("INTERNET_DISCONNECTED", true) ||
                                                                errDesc.contains("EMPTY_RESPONSE", true) ||
                                                                error?.errorCode in listOf(-2, -6, -7, -8, -11, -15))
                                                        if (isProxyLikeError &&
                                                            networkConfig.isAutoProxyActive &&
                                                            networkConfig.autoFailoverEnabled &&
                                                            failoverAttempts < 3
                                                        ) {
                                                            failoverAttempts++
                                                            tryFailoverToHealthyNode(
                                                                view = view,
                                                                targetUrl = normalizeMuseUrl(currentUrl.ifBlank { startUrl }),
                                                                fallbackError = errDesc.ifBlank { "Proxy tidak ada koneksi internet (${error?.errorCode ?: -1})" },
                                                            )
                                                        } else {
                                                            isPageLoading = false
                                                            loadErrorMsg = errDesc
                                                                .takeIf { it.isNotBlank() }
                                                                ?: "Tidak dapat memuat halaman (${error?.errorCode ?: -1})"
                                                        }
                                                    }
                                                }

                                                override fun onRenderProcessGone(
                                                    view: WebView?,
                                                    detail: RenderProcessGoneDetail?,
                                                ): Boolean {
                                                    val target = normalizeMuseUrl(currentUrl.ifBlank { startUrl })
                                                    view?.loadUrl(target)
                                                    return true
                                                }

                                                override fun shouldOverrideUrlLoading(
                                                    view: WebView?,
                                                    request: WebResourceRequest?,
                                                ): Boolean {
                                                    val uri = request?.url ?: return false
                                                    val scheme = uri.scheme?.lowercase().orEmpty()
                                                    if (scheme == "http" || scheme == "https") {
                                                        return false
                                                    }
                                                    return runCatching {
                                                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                                                        true
                                                    }.getOrDefault(true)
                                                }
                                            }
                                            webChromeClient = object : WebChromeClient() {
                                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                                    loadProgress = newProgress
                                                    if (newProgress >= 90) isPageLoading = false
                                                }

                                                override fun onCreateWindow(
                                                    view: WebView?,
                                                    isDialog: Boolean,
                                                    isUserGesture: Boolean,
                                                    resultMsg: Message?,
                                                ): Boolean {
                                                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                                    val popup = createPopupWebView(tzScript)
                                                    dismissPopupWebView()
                                                    popupWebView = popup
                                                    transport.webView = popup
                                                    resultMsg.sendToTarget()
                                                    return true
                                                }

                                                override fun onShowFileChooser(
                                                    webView: WebView?,
                                                    filePathCallback: android.webkit.ValueCallback<Array<Uri>>?,
                                                    fileChooserParams: FileChooserParams?,
                                                ): Boolean {
                                                    fileCallback = filePathCallback
                                                    return try {
                                                        val chooser = fileChooserParams?.createIntent() ?: return false
                                                        fileChooserLauncher.launch(chooser)
                                                        true
                                                    } catch (_: Exception) {
                                                        fileCallback = null
                                                        false
                                                    }
                                                }

                                                override fun onPermissionRequest(request: PermissionRequest) {
                                                    val hasCam = ContextCompat.checkSelfPermission(
                                                        this@BaseSlotActivity,
                                                        Manifest.permission.CAMERA,
                                                    ) == PackageManager.PERMISSION_GRANTED
                                                    val hasMic = ContextCompat.checkSelfPermission(
                                                        this@BaseSlotActivity,
                                                        Manifest.permission.RECORD_AUDIO,
                                                    ) == PackageManager.PERMISSION_GRANTED
                                                    if (hasCam || hasMic) {
                                                        request.grant(request.resources)
                                                    } else {
                                                        pendingPermRequest = request
                                                        mediaPermLauncher.launch(
                                                            arrayOf(
                                                                Manifest.permission.CAMERA,
                                                                Manifest.permission.RECORD_AUDIO,
                                                            ),
                                                        )
                                                    }
                                                }
                                            }
                                            setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                                                runCatching {
                                                    val req = DownloadManager.Request(Uri.parse(url))
                                                    val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                                                    req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                                                    req.addRequestHeader("User-Agent", userAgent)
                                                    CookieManager.getInstance().getCookie(url)?.let { ck ->
                                                        req.addRequestHeader("Cookie", ck)
                                                    }
                                                    req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                                    val dm = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
                                                    dm.enqueue(req)
                                                    Toast.makeText(this@BaseSlotActivity, "Mengunduh $fileName", Toast.LENGTH_SHORT).show()
                                                }.onFailure { err ->
                                                    Toast.makeText(
                                                        this@BaseSlotActivity,
                                                        "Unduhan gagal: ${err.message}",
                                                        Toast.LENGTH_LONG,
                                                    ).show()
                                                }
                                            }
                                            val startLoading: () -> Unit = {
                                                if (savedInstanceState != null) {
                                                    restoreState(savedInstanceState)
                                                } else {
                                                    val headers = if (networkConfig.spoofLocale && networkConfig.selectedRegion != com.example.data.RegionProfile.DEFAULT) {
                                                        mapOf("Accept-Language" to networkConfig.selectedRegion.acceptLanguage)
                                                    } else {
                                                        emptyMap()
                                                    }
                                                    if (headers.isNotEmpty()) {
                                                        loadUrl(startUrl, headers)
                                                    } else {
                                                        loadUrl(startUrl)
                                                    }
                                                }
                                            }
                                            applyWebViewProxy(networkConfig, onReady = startLoading)
                                        }
                                    },
                                )

                                popupWebView?.let { activePopup ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                        shadowElevation = 6.dp,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(8.dp),
                                    ) {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(Color(0xFFF8FAFC))
                                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                            ) {
                                                Text(
                                                    text = "Autentikasi / Login Akun",
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                    ),
                                                    color = Color(0xFF0F172A),
                                                )
                                                IconButton(
                                                    onClick = { dismissPopupWebView() },
                                                    modifier = Modifier.testTag("close_oauth_popup_button"),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Tutup jendela login",
                                                        tint = Color(0xFF334155),
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                            HorizontalDivider(color = Color(0xFFE2E8F0))
                                            AndroidView(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxWidth(),
                                                factory = { activePopup },
                                            )
                                        }
                                    }
                                }

                                if ((isPageLoading && loadProgress < 80 && loadErrorMsg == null) || isFailoverScanning) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color(0xF5FFFFFF),
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                        modifier = Modifier.align(Alignment.Center),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                color = IndigoPrimary,
                                                strokeWidth = 2.5.dp,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = if (isFailoverScanning) {
                                                    "Mencari node proxy yang tembus Muse AI..."
                                                } else {
                                                    "Memuat Muse AI (${loadProgress.coerceIn(5, 99)}%)..."
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color(0xFF0F172A),
                                            )
                                        }
                                    }
                                }

                                loadErrorMsg?.let { errMsg ->
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = Color(0xFAFFFFFF),
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(18.dp)
                                            .widthIn(max = 430.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Text(
                                                text = "Halaman gagal dimuat",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = Color(0xFF0F172A),
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = errMsg,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFF64748B),
                                                textAlign = TextAlign.Center,
                                            )
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = {
                                                        loadErrorMsg = null
                                                        isPageLoading = true
                                                        webView?.loadUrl(MUSE_HOME_URL)
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                                                    shape = RoundedCornerShape(12.dp),
                                                ) {
                                                    Text("Buka muse.ai")
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        loadErrorMsg = null
                                                        isPageLoading = true
                                                        webView?.reload()
                                                    },
                                                    shape = RoundedCornerShape(12.dp),
                                                ) {
                                                    Text("Muat Ulang")
                                                }
                                            }
                                            if (networkConfig.isProxyActive) {
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            failoverAttempts = 0
                                                            tryFailoverToHealthyNode(
                                                                view = webView,
                                                                targetUrl = currentUrl.ifBlank { startUrl },
                                                                fallbackError = errMsg,
                                                            )
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.testTag("slot_switch_proxy_node_button"),
                                                    ) {
                                                        Text("Ganti Server Proxy", fontSize = 11.5.sp)
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            val directCfg = networkConfig.copy(
                                                                proxyEnabled = false,
                                                                isAutoProxyActive = false,
                                                            )
                                                            NetworkProxyRepository.save(this@BaseSlotActivity, directCfg)
                                                            networkConfig = NetworkProxyRepository.load(this@BaseSlotActivity)
                                                            loadErrorMsg = null
                                                            isPageLoading = true
                                                            applyWebViewProxy(networkConfig) {
                                                                webView?.loadUrl(currentUrl.ifBlank { MUSE_HOME_URL })
                                                            }
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.testTag("slot_disable_proxy_button"),
                                                    ) {
                                                        Text("Matikan Proxy", fontSize = 11.5.sp, color = Color(0xFFDC2626))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun markSlotLinked(handle: String) {
        if (!isLinked) {
            isLinked = true
        }
        linkedMap = linkedMap.toMutableMap().apply { put(slot, true) }
        SlotPrefsRepository.writeCrossProcessMuseLink(this, slot, handle)
    }

    private fun switchToSlot(targetSlotId: Int) {
        val data = Intent().apply {
            putExtra(EXTRA_SLOT_ID, slot)
            putExtra(EXTRA_MUSE_LINKED, isLinked)
            putExtra(EXTRA_SWITCH_TO_SLOT_ID, targetSlotId)
        }
        setResult(RESULT_OK, data)
        finish()
        disableCloseTransition()
    }

    private fun finishWithResult() {
        val data = Intent().apply {
            putExtra(EXTRA_SLOT_ID, slot)
            putExtra(EXTRA_MUSE_LINKED, isLinked)
        }
        setResult(RESULT_OK, data)
        finish()
        disableCloseTransition()
    }

    private fun disableTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun disableCloseTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView?.saveState(outState)
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
        webView?.onPause()
    }

    override fun onResume() {
        super.onResume()
        refreshLinkedSnapshot()
        val freshCfg = NetworkProxyRepository.load(this)
        isVpnActive = NetworkProxyRepository.isDeviceVpnActive(this)
        if (freshCfg.updatedAtMs != networkConfig.updatedAtMs) {
            networkConfig = freshCfg
            applyWebViewProxy(freshCfg) {
                webView?.reload()
            }
        }
        webView?.onResume()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createPopupWebView(tzScript: String): WebView {
        return WebView(this).apply {
            setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(android.graphics.Color.WHITE)
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                useWideViewPort = true
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                setSupportMultipleWindows(false)
                javaScriptCanOpenWindowsAutomatically = true
                userAgentString = userAgentString
                    ?.replace("; wv)", ")")
                    ?.replace("; wv", "")
                    ?: userAgentString
            }
            if (tzScript.isNotEmpty() && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                runCatching {
                    WebViewCompat.addDocumentStartJavaScript(this, tzScript, setOf("*"))
                }
            }
            webViewClient = object : WebViewClient() {
                override fun onReceivedHttpAuthRequest(
                    view: WebView?,
                    handler: HttpAuthHandler?,
                    host: String?,
                    realm: String?,
                ) {
                    val profile = networkConfig.activeProxyProfile
                    if (networkConfig.isProxyActive && profile.username.isNotBlank() && handler != null) {
                        handler.proceed(profile.username.trim(), profile.password)
                    } else {
                        super.onReceivedHttpAuthRequest(view, handler, host, realm)
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    CookieManager.getInstance().flush()
                    if (tzScript.isNotEmpty()) {
                        view?.evaluateJavascript(tzScript, null)
                    }
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val uri = request?.url ?: return false
                    val scheme = uri.scheme?.lowercase().orEmpty()
                    if (scheme == "http" || scheme == "https") return false
                    return runCatching {
                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                        true
                    }.getOrDefault(true)
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onCloseWindow(window: WebView?) {
                    dismissPopupWebView()
                }
            }
        }
    }

    private fun dismissPopupWebView() {
        val existing = popupWebView ?: return
        popupWebView = null
        runCatching {
            CookieManager.getInstance().flush()
            existing.stopLoading()
            existing.destroy()
        }
    }

    private fun tryFailoverToHealthyNode(
        view: WebView?,
        targetUrl: String,
        fallbackError: String,
    ) {
        if (isFailoverScanning) return
        isFailoverScanning = true
        loadErrorMsg = null
        isPageLoading = true
        val cur = networkConfig.activeProxyProfile
        if (cur.isValid) {
            triedNodeKeys.add("${cur.cleanHost}:${cur.port}")
        }
        val cc = if (networkConfig.selectedRegion == RegionProfile.SINGAPORE) "SG" else "US"
        Toast.makeText(
            this,
            "Koneksi proxy gagal ke Muse, mencari server $cc baru...",
            Toast.LENGTH_SHORT,
        ).show()

        lifecycleScope.launch {
            val cached = withContext(Dispatchers.IO) {
                NetworkProxyRepository.loadVerifiedNodes(this@BaseSlotActivity)
                    .firstOrNull { node ->
                        node.countryCode.equals(cc, ignoreCase = true) && node.key !in triedNodeKeys
                    }
            }
            val chosen: PublicProxyCandidate? = if (cached != null) {
                cached
            } else {
                val scan = NetworkProxyRepository.fetchAndVerifyBestProxy(
                    targetCountry = cc,
                    excludeKeys = triedNodeKeys,
                )
                if (scan.verifiedNodes.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        NetworkProxyRepository.saveVerifiedNodes(this@BaseSlotActivity, scan.verifiedNodes)
                    }
                }
                scan.bestNode
            }

            isFailoverScanning = false
            if (chosen != null) {
                triedNodeKeys.add(chosen.key)
                val targetRegion = NetworkProxyRepository.regionForVerifiedNode(chosen.countryCode, chosen.verifiedTimeZone)
                val updatedProfiles = networkConfig.profiles.toMutableMap().apply {
                    put(targetRegion.key, chosen.toServerProfile(targetRegion.key))
                }
                val nextCfg = networkConfig.copy(
                    selectedRegion = targetRegion,
                    lockTimeZone = true,
                    proxyEnabled = true,
                    isAutoProxyActive = true,
                    lastAutoNodeLabel = chosen.label,
                    profiles = updatedProfiles,
                )
                NetworkProxyRepository.save(this@BaseSlotActivity, nextCfg)
                networkConfig = NetworkProxyRepository.load(this@BaseSlotActivity)
                loadErrorMsg = null
                isPageLoading = true
                applyWebViewProxy(networkConfig) {
                    view?.loadUrl(targetUrl)
                }
            } else {
                isPageLoading = false
                loadErrorMsg = fallbackError
            }
        }
    }

    private fun applyWebViewProxy(config: NetworkProxyConfig, onReady: () -> Unit) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            onReady()
            return
        }
        val executor = java.util.concurrent.Executor { runnable -> runOnUiThread(runnable) }
        val profile = config.activeProxyProfile
        val oldRelay = localProxyRelay
        localProxyRelay = null
        oldRelay?.stop()

        if (!config.isProxyActive) {
            runCatching {
                ProxyController.getInstance().clearProxyOverride(executor) {
                    onReady()
                }
            }.onFailure {
                onReady()
            }
            return
        }

        val needsLocalRelay = profile.protocol == ProxyProtocol.SOCKS5 || profile.username.isNotBlank()
        if (needsLocalRelay) {
            lifecycleScope.launch {
                val relay = withContext(Dispatchers.IO) {
                    runCatching { LocalProxyRelay(profile) }.getOrNull()
                }
                if (relay == null) {
                    onReady()
                    return@launch
                }
                localProxyRelay = relay
                applyProxyRuleToController(relay.localProxyRule, config.bypassLocal, executor, onReady)
            }
        } else {
            val directRule = profile.proxyRuleString()
            if (directRule.isNullOrBlank()) {
                onReady()
                return
            }
            applyProxyRuleToController(directRule, config.bypassLocal, executor, onReady)
        }
    }

    private fun applyProxyRuleToController(
        rule: String,
        bypassLocal: Boolean,
        executor: java.util.concurrent.Executor,
        onReady: () -> Unit,
    ) {
        runCatching {
            val builder = ProxyConfig.Builder().addProxyRule(rule)
            if (bypassLocal) {
                builder.bypassSimpleHostnames()
                builder.addBypassRule("localhost")
                builder.addBypassRule("127.0.0.1")
            }
            ProxyController.getInstance().setProxyOverride(builder.build(), executor) {
                onReady()
            }
        }.onFailure {
            onReady()
        }
    }

    override fun onDestroy() {
        dismissPopupWebView()
        localProxyRelay?.stop()
        localProxyRelay = null
        webView?.destroy()
        webView = null
        super.onDestroy()
    }

    private fun fillPromptIntoMuseWebView(view: WebView?, prompt: String) {
        if (view == null) return
        val cm = getSystemService(CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        cm?.setPrimaryClip(android.content.ClipData.newPlainText("Pesan Muse AI", prompt))
        val quoted = org.json.JSONObject.quote(prompt)
        val js = """
            (function(){
              var text = $quoted;
              var tries = 0;
              function applyPrompt(){
                tries++;
                var el = document.querySelector('textarea, [contenteditable="true"], input[type="text"]');
                if (!el) {
                  if (tries < 12) setTimeout(applyPrompt, 450);
                  return;
                }
                el.focus();
                if (el.tagName === 'TEXTAREA' || el.tagName === 'INPUT') {
                  var proto = el.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                  var setter = Object.getOwnPropertyDescriptor(proto, 'value');
                  if (setter && setter.set) setter.set.call(el, text); else el.value = text;
                } else {
                  el.textContent = text;
                }
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
              }
              setTimeout(applyPrompt, 350);
            })();
        """.trimIndent()
        view.evaluateJavascript(js, null)
    }

    companion object {
        const val EXTRA_SLOT_URL = "slot_url"
        const val EXTRA_SLOT_NAME = "slot_name"
        const val EXTRA_SLOT_ID = "slot_id"
        const val EXTRA_MUSE_LINKED = "muse_linked"
        const val EXTRA_INITIAL_PROMPT = "initial_prompt"
        const val EXTRA_SWITCH_TO_SLOT_ID = "switch_to_slot_id"
        const val MUSE_HOME_URL = "https://muse.ai/"

        fun normalizeMuseUrl(url: String): String {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return MUSE_HOME_URL
            val low = trimmed.lowercase().trimEnd('/')
            return if (low == "http://muse.ai" || low == "https://muse.ai") {
                MUSE_HOME_URL
            } else {
                trimmed
            }
        }
    }
}

