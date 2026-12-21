package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Offline bundled lofi MP3 player backed by Android MediaPlayer reading from res/raw/.
 * Supports instant playback, track switching, real seek bar scrubbing, volume control,
 * gapless completion callbacks, and background playback across screens.
 */
class LocalLofiPlayer(
    context: Context,
    private val scope: CoroutineScope,
    private val onProgress: (posSec: Int, durSec: Int) -> Unit,
    private val onEnded: () -> Unit,
) {
    private val appContext = context.applicationContext
    private var mediaPlayer: MediaPlayer? = null
    private var loadedTrackId: String? = null
    private var currentVolume: Float = 0.72f
    private var progressJob: Job? = null
    private var isPrepared: Boolean = false

    fun syncPlayback(track: LofiTrack, shouldPlay: Boolean, volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        val mp = mediaPlayer

        if (loadedTrackId != track.id || mp == null) {
            prepareTrack(track, shouldPlay)
            return
        }

        if (isPrepared) {
            try {
                mp.setVolume(currentVolume, currentVolume)
                if (shouldPlay && !mp.isPlaying) {
                    mp.start()
                    startProgressPolling()
                } else if (!shouldPlay && mp.isPlaying) {
                    mp.pause()
                    stopProgressPolling()
                }
            } catch (_: Throwable) {
                prepareTrack(track, shouldPlay)
            }
        }
    }

    fun seekTo(sec: Int) {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        try {
            val durMs = mp.duration.coerceAtLeast(1)
            val targetMs = (sec.coerceAtLeast(0) * 1000).coerceIn(0, durMs)
            mp.seekTo(targetMs)
            onProgress(targetMs / 1000, durMs / 1000)
        } catch (_: Throwable) {
            // Ignore transient MediaPlayer state errors
        }
    }

    fun restartCurrent(shouldPlay: Boolean) {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        try {
            mp.seekTo(0)
            if (shouldPlay && !mp.isPlaying) {
                mp.start()
                startProgressPolling()
            }
            onProgress(0, (mp.duration / 1000).coerceAtLeast(0))
        } catch (_: Throwable) {
            // Ignore transient state errors
        }
    }

    private fun prepareTrack(track: LofiTrack, shouldPlay: Boolean) {
        releasePlayerOnly()
        loadedTrackId = track.id
        isPrepared = false
        try {
            val afd = appContext.resources.openRawResourceFd(track.rawResId) ?: return
            val player = MediaPlayer()
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build(),
            )
            afd.use { fd ->
                player.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
            }
            player.setOnPreparedListener { mp ->
                isPrepared = true
                mp.setVolume(currentVolume, currentVolume)
                val durSec = (mp.duration / 1000).coerceAtLeast(track.durationSec)
                onProgress(0, durSec)
                if (shouldPlay) {
                    try {
                        mp.start()
                        startProgressPolling()
                    } catch (_: Throwable) {
                    }
                }
            }
            player.setOnCompletionListener {
                stopProgressPolling()
                onEnded()
            }
            player.setOnErrorListener { _, _, _ ->
                stopProgressPolling()
                isPrepared = false
                true
            }
            mediaPlayer = player
            player.prepareAsync()
        } catch (_: Throwable) {
            isPrepared = false
            mediaPlayer = null
        }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null && isPrepared) {
                    try {
                        if (mp.isPlaying) {
                            onProgress((mp.currentPosition / 1000).coerceAtLeast(0), (mp.duration / 1000).coerceAtLeast(0))
                        }
                    } catch (_: Throwable) {
                        // Safe ignore during release race
                    }
                }
                delay(450L)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun releasePlayerOnly() {
        stopProgressPolling()
        isPrepared = false
        val old = mediaPlayer
        mediaPlayer = null
        try {
            old?.setOnPreparedListener(null)
            old?.setOnCompletionListener(null)
            old?.setOnErrorListener(null)
            if (old?.isPlaying == true) old.stop()
            old?.release()
        } catch (_: Throwable) {
        }
    }

    fun release() {
        loadedTrackId = null
        releasePlayerOnly()
    }
}
