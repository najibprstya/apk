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
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.WebChromeClient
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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

        setContent {
            MusengTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                webView = this
                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    mediaPlaybackRequiresUserGesture = false
                                    loadWithOverviewMode = true
                                    useWideViewPort = true
                                    allowFileAccess = false
                                    setSupportMultipleWindows(true)
                                    javaScriptCanOpenWindowsAutomatically = true
                                }
                                webViewClient = object : WebViewClient() {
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
                                    loadUrl(initialUrl)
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

                    // Compact floating slot pill bar (top-left) + Lobby return button (bottom-end)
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
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                            IconButton(
                                onClick = { webView?.reload() },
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
    }
}
