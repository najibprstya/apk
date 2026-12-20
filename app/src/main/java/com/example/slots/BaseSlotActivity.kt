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
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import com.example.data.SlotPrefsRepository
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.MusengTheme

abstract class BaseSlotActivity(private val slot: Int) : ComponentActivity() {
    private var webView: WebView? = null
    private var fileCallback: android.webkit.ValueCallback<Array<Uri>>? = null
    private var pendingPermRequest: PermissionRequest? = null
    private var loadProgress by mutableIntStateOf(0)
    private var currentTitle by mutableStateOf("Akun $slot")
    private var currentUrl by mutableStateOf("")
    private var isPageLoading by mutableStateOf(true)
    private var loadErrorMsg by mutableStateOf<String?>(null)
    private var showBlankFallback by mutableStateOf(false)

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
        enableEdgeToEdge()

        val initialUrl = intent.getStringExtra(EXTRA_SLOT_URL)
            ?.let { SlotPrefsRepository.sanitizeUrl(it) }
            ?: SlotPrefsRepository.urlForSlot(this, slot)
        val slotName = intent.getStringExtra(EXTRA_SLOT_NAME)
            ?.takeIf { it.isNotBlank() }
            ?: SlotPrefsRepository.nameForSlot(this, slot)
        currentTitle = slotName

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val wv = webView
                    if (wv != null && wv.canGoBack()) {
                        wv.goBack()
                    } else {
                        finish()
                    }
                }
            },
        )

        val startUrl = if (initialUrl.trimEnd('/').equals("https://muse.ai", ignoreCase = true)) {
            MUSE_LOGIN_URL
        } else {
            initialUrl
        }
        currentUrl = startUrl

        setContent {
            MusengTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFF8FAFC))
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                webView = this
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
                                    mediaPlaybackRequiresUserGesture = false
                                    loadWithOverviewMode = true
                                    useWideViewPort = true
                                    allowFileAccess = false
                                    allowContentAccess = true
                                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                    setSupportMultipleWindows(true)
                                    javaScriptCanOpenWindowsAutomatically = true
                                    // Strip "; wv" token so modern login / OAuth SPAs like muse.ai render properly
                                    userAgentString = userAgentString
                                        ?.replace("; wv)", ")")
                                        ?.replace("; wv", "")
                                        ?: userAgentString
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(
                                        view: WebView?,
                                        url: String?,
                                        favicon: android.graphics.Bitmap?,
                                    ) {
                                        isPageLoading = true
                                        loadErrorMsg = null
                                        showBlankFallback = false
                                        if (!url.isNullOrBlank()) currentUrl = url
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        isPageLoading = false
                                        if (!url.isNullOrBlank()) currentUrl = url
                                        view?.title?.takeIf { it.isNotBlank() && it != "about:blank" }?.let { pageTitle ->
                                            currentTitle = "$slotName • ${pageTitle.take(18)}"
                                        }
                                        // Detect if SPA failed to hydrate and left a blank white DOM
                                        view?.postDelayed({
                                            if (webView === view && loadErrorMsg == null) {
                                                view.evaluateJavascript(
                                                    "(function(){return document.body && document.body.innerText ? document.body.innerText.trim().length : 0;})();",
                                                ) { res ->
                                                    val len = res?.trim()?.toIntOrNull() ?: -1
                                                    if (len == 0) {
                                                        showBlankFallback = true
                                                    }
                                                }
                                            }
                                        }, 1200L)
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?,
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            isPageLoading = false
                                            loadErrorMsg = error?.description?.toString()
                                                ?.takeIf { it.isNotBlank() }
                                                ?: "Tidak dapat memuat halaman (${error?.errorCode ?: -1})"
                                        }
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: RenderProcessGoneDetail?,
                                    ): Boolean {
                                        val target = currentUrl.ifBlank { startUrl }
                                        view?.loadUrl(target)
                                        return true
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        val scheme = request?.url?.scheme?.lowercase().orEmpty()
                                        if (scheme == "http" || scheme == "https") return false
                                        return runCatching {
                                            startActivity(Intent(Intent.ACTION_VIEW, request?.url))
                                            true
                                        }.getOrDefault(true)
                                    }
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress
                                        if (newProgress >= 95) isPageLoading = false
                                    }

                                    override fun onCreateWindow(
                                        view: WebView?,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: Message?,
                                    ): Boolean {
                                        val targetWebView = view ?: return false
                                        val tempWebView = WebView(targetWebView.context)
                                        tempWebView.webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                v: WebView?,
                                                req: WebResourceRequest?,
                                            ): Boolean {
                                                val popupUrl = req?.url?.toString()
                                                if (!popupUrl.isNullOrBlank()) {
                                                    targetWebView.loadUrl(popupUrl)
                                                }
                                                tempWebView.destroy()
                                                return true
                                            }
                                        }
                                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                        transport.webView = tempWebView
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
                                if (savedInstanceState != null) {
                                    restoreState(savedInstanceState)
                                } else {
                                    loadUrl(startUrl)
                                }
                            }
                        },
                    )

                    if (loadProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { loadProgress / 100f },
                            color = IndigoPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .align(Alignment.TopCenter),
                        )
                    }

                    // Sleek loading indicator while WebView fetches & hydrates page
                    if (isPageLoading && loadProgress < 85 && loadErrorMsg == null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xF0FFFFFF),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            shadowElevation = 8.dp,
                            modifier = Modifier.align(Alignment.Center),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = IndigoPrimary,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Memuat halaman Muse AI (${loadProgress.coerceIn(5, 99)}%)...",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF0F172A),
                                )
                            }
                        }
                    }

                    // Error / blank-DOM recovery card so the user is NEVER stuck on a blank white screen
                    if (loadErrorMsg != null || showBlankFallback) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFAFFFFFF),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            shadowElevation = 12.dp,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(20.dp)
                                .widthIn(max = 420.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = if (loadErrorMsg != null) "Halaman gagal dimuat" else "Halaman belum tampil",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF0F172A),
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = loadErrorMsg ?: "Klik tombol di bawah untuk langsung membuka halaman Login https://muse.ai/login atau muat ulang.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF64748B),
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            loadErrorMsg = null
                                            showBlankFallback = false
                                            isPageLoading = true
                                            webView?.loadUrl(MUSE_LOGIN_URL)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Login muse.ai")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            loadErrorMsg = null
                                            showBlankFallback = false
                                            isPageLoading = true
                                            webView?.reload()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Text("Muat Ulang")
                                    }
                                }
                            }
                        }
                    }

                    // Compact floating slot pill bar (top-left) + Login shortcut + Lobby return button (bottom-end)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xECFFFFFF),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) {
                            IconButton(
                                onClick = {
                                    val wv = webView
                                    if (wv != null && wv.canGoBack()) wv.goBack() else finish()
                                },
                                modifier = Modifier.testTag("slot_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Kembali",
                                    tint = Color(0xFF0F172A),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldOnline),
                            )
                            Text(
                                text = currentTitle,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                                color = Color(0xFF0F172A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 170.dp)
                                    .padding(horizontal = 8.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFEEF2FF))
                                    .clickable {
                                        loadErrorMsg = null
                                        showBlankFallback = false
                                        isPageLoading = true
                                        webView?.loadUrl(MUSE_LOGIN_URL)
                                    }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                    .testTag("slot_login_muse_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Login,
                                        contentDescription = "Buka halaman login muse.ai",
                                        tint = IndigoPrimary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Login muse.ai",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp,
                                        ),
                                        color = IndigoPrimary,
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    loadErrorMsg = null
                                    showBlankFallback = false
                                    isPageLoading = true
                                    webView?.reload()
                                },
                                modifier = Modifier.testTag("slot_reload_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Muat ulang",
                                    tint = IndigoPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    // Always-accessible floating Lobby pill button
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 24.dp)
                            .shadow(8.dp, RoundedCornerShape(26.dp))
                            .clip(RoundedCornerShape(26.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(IndigoPrimary, Color(0xFF7C3AED)),
                                ),
                            )
                            .clickable { finish() }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("lobby_return_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = "Kembali ke Lobby",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Lobby",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                            )
                        }
                    }
                }
            }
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
        webView?.onResume()
    }

    override fun onDestroy() {
        webView?.destroy()
        webView = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_SLOT_URL = "slot_url"
        const val EXTRA_SLOT_NAME = "slot_name"
        const val MUSE_LOGIN_URL = "https://muse.ai/login"
    }
}
