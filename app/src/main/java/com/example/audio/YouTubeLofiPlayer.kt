package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject

/**
 * Persistent YouTube IFrame Player controller backed by an Android WebView.
 * Plays famous/viral YouTube lofi live streams and classic tracks seamlessly in the background.
 */
class YouTubeLofiPlayer(
    context: Context,
    private val onStateChanged: (isPlaying: Boolean, isBuffering: Boolean) -> Unit,
    private val onProgress: (posSec: Int, durSec: Int) -> Unit,
    private val onEnded: () -> Unit,
    private val onError: (code: Int, message: String) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isPlayerReady = false
    private var isReleased = false
    private var pendingVideoId: String? = null
    private var pendingPlay = false
    private var currentVideoId: String = ""
    private var lastVolumePct: Int = 72
    private var progressPolling = false

    val webView: WebView = createConfiguredWebView(context)

    private val progressRunnable = object : Runnable {
        override fun run() {
            if (isReleased || !progressPolling) return
            evalJs("window.ytPoll && window.ytPoll();")
            mainHandler.postDelayed(this, 1000L)
        }
    }

    init {
        loadPlayerShell()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createConfiguredWebView(context: Context): WebView {
        return WebView(context.applicationContext).apply {
            setBackgroundColor(Color.TRANSPARENT)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                loadWithOverviewMode = true
                useWideViewPort = true
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            addJavascriptInterface(Bridge(), "MusengYtBridge")
            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean = true
            }
            webViewClient = object : WebViewClient() {
                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (request?.isForMainFrame == true) {
                        mainHandler.post {
                            onError(-1, "Gagal memuat pemutar YouTube. Periksa koneksi internet.")
                        }
                    }
                }
            }
        }
    }

    private fun loadPlayerShell() {
        val origin = "https://www.youtube-nocookie.com"
        val html = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0" />
              <meta name="referrer" content="strict-origin-when-cross-origin" />
              <style>
                html, body {
                  margin: 0;
                  padding: 0;
                  width: 100%;
                  height: 100%;
                  background: #0f172a;
                  overflow: hidden;
                }
                #player {
                  width: 100%;
                  height: 100%;
                }
              </style>
            </head>
            <body>
              <div id="player"></div>
              <script src="https://www.youtube.com/iframe_api"></script>
              <script>
                var player = null;
                var ready = false;
                var lastId = "";
                var targetVol = 72;
                var wantPlay = false;

                function onYouTubeIframeAPIReady() {
                  player = new YT.Player('player', {
                    width: '100%',
                    height: '100%',
                    playerVars: {
                      autoplay: 0,
                      controls: 0,
                      disablekb: 1,
                      fs: 0,
                      iv_load_policy: 3,
                      modestbranding: 1,
                      playsinline: 1,
                      rel: 0,
                      origin: '$origin'
                    },
                    events: {
                      onReady: function() {
                        ready = true;
                        try { player.setVolume(targetVol); } catch (e) {}
                        if (lastId) {
                          if (wantPlay) {
                            player.loadVideoById({ videoId: lastId, startSeconds: 0 });
                          } else {
                            player.cueVideoById({ videoId: lastId, startSeconds: 0 });
                          }
                        }
                        MusengYtBridge.onReady();
                      },
                      onStateChange: function(event) {
                        var st = event.data;
                        var dur = 0;
                        var pos = 0;
                        try {
                          dur = Math.floor(player.getDuration() || 0);
                          pos = Math.floor(player.getCurrentTime() || 0);
                        } catch (e) {}
                        MusengYtBridge.onStateChange(st, pos, dur);
                      },
                      onError: function(event) {
                        MusengYtBridge.onError(event.data || -1);
                      }
                    }
                  });
                }

                window.ytLoad = function(videoId, playNow) {
                  lastId = videoId;
                  wantPlay = !!playNow;
                  if (!ready || !player) return;
                  try {
                    player.setVolume(targetVol);
                    if (wantPlay) {
                      player.loadVideoById({ videoId: videoId, startSeconds: 0 });
                    } else {
                      player.cueVideoById({ videoId: videoId, startSeconds: 0 });
                    }
                  } catch (e) {}
                };

                window.ytPlay = function() {
                  wantPlay = true;
                  if (!ready || !player) return;
                  try {
                    player.setVolume(targetVol);
                    player.playVideo();
                  } catch (e) {}
                };

                window.ytPause = function() {
                  wantPlay = false;
                  if (!ready || !player) return;
                  try { player.pauseVideo(); } catch (e) {}
                };

                window.ytSetVolume = function(pct) {
                  targetVol = Math.max(0, Math.min(100, Math.round(pct)));
                  if (!ready || !player) return;
                  try {
                    player.setVolume(targetVol);
                    if (targetVol === 0) player.mute(); else player.unMute();
                  } catch (e) {}
                };

                window.ytPoll = function() {
                  if (!ready || !player) return;
                  try {
                    var pos = Math.floor(player.getCurrentTime() || 0);
                    var dur = Math.floor(player.getDuration() || 0);
                    MusengYtBridge.onProgress(pos, dur);
                  } catch (e) {}
                };
              </script>
            </body>
            </html>
        """.trimIndent()

        webView.loadDataWithBaseURL(origin, html, "text/html", "UTF-8", null)
    }

    fun syncPlayback(track: LofiTrack, shouldPlay: Boolean, volume: Float) {
        if (isReleased) return
        val volPct = (volume.coerceIn(0f, 1f) * 100f).toInt()
        if (volPct != lastVolumePct) {
            lastVolumePct = volPct
            evalJs("window.ytSetVolume && window.ytSetVolume($volPct);")
        }

        val idChanged = track.youtubeVideoId != currentVideoId
        if (idChanged) {
            currentVideoId = track.youtubeVideoId
            pendingVideoId = track.youtubeVideoId
            pendingPlay = shouldPlay
            if (isPlayerReady) {
                val safeId = JSONObject.quote(track.youtubeVideoId)
                evalJs("window.ytLoad && window.ytLoad($safeId, $shouldPlay);")
            }
        } else if (shouldPlay != pendingPlay) {
            pendingPlay = shouldPlay
            if (isPlayerReady) {
                if (shouldPlay) {
                    evalJs("window.ytPlay && window.ytPlay();")
                } else {
                    evalJs("window.ytPause && window.ytPause();")
                }
            }
        }

        setPolling(shouldPlay)
    }

    fun forceReload(track: LofiTrack, shouldPlay: Boolean) {
        if (isReleased) return
        currentVideoId = track.youtubeVideoId
        pendingVideoId = track.youtubeVideoId
        pendingPlay = shouldPlay
        if (isPlayerReady) {
            val safeId = JSONObject.quote(track.youtubeVideoId)
            evalJs("window.ytLoad && window.ytLoad($safeId, $shouldPlay);")
        } else {
            loadPlayerShell()
        }
        setPolling(shouldPlay)
    }

    fun pause() {
        pendingPlay = false
        setPolling(false)
        if (!isReleased && isPlayerReady) {
            evalJs("window.ytPause && window.ytPause();")
        }
    }

    private fun setPolling(active: Boolean) {
        if (active == progressPolling) return
        progressPolling = active
        mainHandler.removeCallbacks(progressRunnable)
        if (active && !isReleased) {
            mainHandler.postDelayed(progressRunnable, 1000L)
        }
    }

    private fun evalJs(script: String) {
        if (isReleased) return
        mainHandler.post {
            if (!isReleased) {
                try {
                    webView.evaluateJavascript(script, null)
                } catch (_: Throwable) {
                    // Ignore transient WebView teardown errors
                }
            }
        }
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        setPolling(false)
        mainHandler.removeCallbacksAndMessages(null)
        try {
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        } catch (_: Throwable) {
            // Ignore cleanup errors
        }
    }

    private inner class Bridge {
        @JavascriptInterface
        fun onReady() {
            mainHandler.post {
                if (isReleased) return@post
                isPlayerReady = true
                evalJs("window.ytSetVolume && window.ytSetVolume($lastVolumePct);")
                val id = pendingVideoId
                if (!id.isNullOrBlank()) {
                    val safeId = JSONObject.quote(id)
                    evalJs("window.ytLoad && window.ytLoad($safeId, $pendingPlay);")
                }
            }
        }

        @JavascriptInterface
        fun onStateChange(state: Int, posSec: Int, durSec: Int) {
            mainHandler.post {
                if (isReleased) return@post
                // YT Player states: -1 unstarted, 0 ended, 1 playing, 2 paused, 3 buffering, 5 cued
                when (state) {
                    1 -> {
                        onStateChanged(true, false)
                        if (durSec > 0 || posSec > 0) onProgress(posSec, durSec)
                    }
                    2 -> {
                        onStateChanged(false, false)
                    }
                    3 -> {
                        onStateChanged(true, true)
                    }
                    0 -> {
                        onStateChanged(false, false)
                        onEnded()
                    }
                }
            }
        }

        @JavascriptInterface
        fun onProgress(posSec: Int, durSec: Int) {
            mainHandler.post {
                if (isReleased) return@post
                this@YouTubeLofiPlayer.onProgress(posSec.coerceAtLeast(0), durSec.coerceAtLeast(0))
            }
        }

        @JavascriptInterface
        fun onError(code: Int) {
            mainHandler.post {
                if (isReleased) return@post
                val msg = when (code) {
                    2 -> "ID video YouTube tidak valid."
                    5 -> "Pemutar HTML5 bermasalah."
                    100 -> "Video YouTube sudah dihapus atau privat."
                    101, 150, 153 -> "Video ini membatasi pemutaran embed. Beralih ke track berikutnya..."
                    else -> "Gagal memutar stream YouTube (kode $code)."
                }
                this@YouTubeLofiPlayer.onError(code, msg)
            }
        }
    }
}
