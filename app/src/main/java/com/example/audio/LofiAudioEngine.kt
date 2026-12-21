package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Optional ambient texture overlay (gentle rain & subtle vinyl crackle) layered cleanly
 * underneath real YouTube lofi playback. Runs zero CPU when both toggles are disabled.
 */
class LofiAudioEngine(
    private val scope: CoroutineScope,
) {
    private companion object {
        const val SAMPLE_RATE = 24_000
        const val CHUNK_SAMPLES = 1_024
    }

    @Volatile
    private var isPlaying: Boolean = false

    @Volatile
    private var volume: Float = 0.72f

    @Volatile
    private var rainEnabled: Boolean = false

    @Volatile
    private var vinylEnabled: Boolean = false

    private var playbackJob: Job? = null

    fun syncState(
        playing: Boolean,
        volume: Float,
        rainEnabled: Boolean,
        vinylEnabled: Boolean,
    ) {
        this.volume = volume.coerceIn(0f, 1f)
        this.rainEnabled = rainEnabled
        this.vinylEnabled = vinylEnabled
        this.isPlaying = playing && (rainEnabled || vinylEnabled)
        if (this.isPlaying) {
            ensureLoopRunning()
        } else {
            playbackJob?.cancel()
            playbackJob = null
        }
    }

    fun pause() {
        isPlaying = false
        playbackJob?.cancel()
        playbackJob = null
    }

    fun stopAndRelease() {
        isPlaying = false
        playbackJob?.cancel()
        playbackJob = null
    }

    private fun ensureLoopRunning() {
        if (playbackJob?.isActive == true) return
        playbackJob = scope.launch(Dispatchers.Default) {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val minBufBytes = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(CHUNK_SAMPLES * 4)

            val audioTrack = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBufBytes * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                return@launch
            }

            val pcmBuffer = ShortArray(CHUNK_SAMPLES)
            val rng = Random(System.nanoTime())
            var lpRain1 = 0f
            var lpRain2 = 0f
            var vinylPopEnv = 0f

            try {
                audioTrack.play()
                while (isActive && isPlaying) {
                    val useRain = rainEnabled
                    val useVinyl = vinylEnabled
                    val targetVol = volume * 0.42f // gentle texture under YouTube audio

                    for (i in 0 until CHUNK_SAMPLES) {
                        val white = rng.nextFloat() * 2f - 1f
                        var mix = 0f
                        if (useRain) {
                            lpRain1 += (white - lpRain1) * 0.13f
                            lpRain2 += (lpRain1 - lpRain2) * 0.075f
                            mix += lpRain2 * 0.28f
                        }
                        if (useVinyl) {
                            val hiss = white * 0.011f
                            if (rng.nextFloat() < 0.00055f) {
                                vinylPopEnv = 0.08f + rng.nextFloat() * 0.10f
                            }
                            mix += hiss + (if (rng.nextBoolean()) 1f else -1f) * vinylPopEnv
                            vinylPopEnv *= 0.86f
                        }
                        val out = tanh(mix * targetVol)
                        pcmBuffer[i] = (out * 28_000f).toInt().coerceIn(-32_767, 32_767).toShort()
                    }
                    audioTrack.write(pcmBuffer, 0, CHUNK_SAMPLES)
                }
            } catch (_: Throwable) {
                // Gracefully stop on audio interruption or cancellation
            } finally {
                try {
                    audioTrack.pause()
                    audioTrack.flush()
                    audioTrack.release()
                } catch (_: Throwable) {
                    // Ignore release errors
                }
            }
        }
    }
}
