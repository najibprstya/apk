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
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Lightweight offline real-time Lofi DSP synthesizer using Android AudioTrack (24 kHz mono PCM).
 * Produces warm low-pass filtered Rhodes/bell/flute chords, mellow sub bass, soft swinging drums,
 * and optional vinyl crackle & gentle rain ambience with zero network dependency and minimal CPU use.
 */
class LofiAudioEngine(
    private val scope: CoroutineScope,
    private val onProgressSec: (Int, Int) -> Unit,
    private val onTrackCompleted: () -> Unit,
) {
    private companion object {
        const val SAMPLE_RATE = 24_000
        const val TWO_PI = 2.0 * PI
        const val CHUNK_SAMPLES = 1_024
    }

    @Volatile
    private var currentTrack: LofiTrack = LofiCatalog.tracks.first()

    @Volatile
    private var isPlaying: Boolean = false

    @Volatile
    private var volume: Float = 0.65f

    @Volatile
    private var rainEnabled: Boolean = true

    @Volatile
    private var vinylEnabled: Boolean = true

    @Volatile
    private var trackRestartRequested: Boolean = false

    private var playbackJob: Job? = null

    fun configure(
        track: LofiTrack,
        volume: Float,
        rainEnabled: Boolean,
        vinylEnabled: Boolean,
    ) {
        val changed = track.id != currentTrack.id
        currentTrack = track
        this.volume = volume.coerceIn(0f, 1f)
        this.rainEnabled = rainEnabled
        this.vinylEnabled = vinylEnabled
        if (changed) {
            trackRestartRequested = true
        }
    }

    fun updateMix(volume: Float, rainEnabled: Boolean, vinylEnabled: Boolean) {
        this.volume = volume.coerceIn(0f, 1f)
        this.rainEnabled = rainEnabled
        this.vinylEnabled = vinylEnabled
    }

    fun play(track: LofiTrack) {
        if (track.id != currentTrack.id) {
            currentTrack = track
            trackRestartRequested = true
        }
        isPlaying = true
        ensureLoopRunning()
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

            // DSP state
            var totalSamplesInTrack = 0L
            var lastReportedSec = -1
            var fadeGain = 0f
            var chordPhases = DoubleArray(4)
            var bassPhase = 0.0
            var leadPhase = 0.0
            var wobblePhase = 0.0
            var kickPhase = 0.0
            var kickEnv = 0f
            var snareEnv = 0f
            var hatEnv = 0f
            var leadEnv = 0f
            var leadMidi = 64
            var chordEnv = 0f
            var currentChordIndex = -1
            var currentSixteenth = -1
            var barCount = 0

            // Warm 1-pole filters
            var lpMain = 0f
            var lpRain1 = 0f
            var lpRain2 = 0f
            var lpSnare = 0f
            var hpHatPrev = 0f
            var vinylPopEnv = 0f

            // Simple gentle delay/echo buffer (0.375s warm room tail)
            val delayLen = (SAMPLE_RATE * 0.375f).toInt()
            val delayBuf = FloatArray(delayLen)
            var delayIdx = 0

            fun midiToFreq(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

            try {
                audioTrack.play()
                while (isActive && isPlaying) {
                    val track = currentTrack
                    if (trackRestartRequested) {
                        trackRestartRequested = false
                        totalSamplesInTrack = 0L
                        lastReportedSec = -1
                        currentChordIndex = -1
                        currentSixteenth = -1
                        barCount = 0
                        fadeGain = 0f
                        delayBuf.fill(0f)
                    }

                    val bpm = track.bpm.coerceIn(55, 110)
                    val secPerBeat = 60.0 / bpm
                    val secPerBar = secPerBeat * 4.0
                    val samplesPerBar = (secPerBar * SAMPLE_RATE).toInt().coerceAtLeast(1)
                    val samplesPerSixteenth = (samplesPerBar / 16.0)
                    val durationSamples = track.durationSec.toLong() * SAMPLE_RATE.toLong()
                    val cutoffAlpha = (TWO_PI * track.lowPassCutoffHz / SAMPLE_RATE)
                        .toFloat()
                        .coerceIn(0.08f, 0.72f)
                    val targetVol = volume
                    val useRain = rainEnabled
                    val useVinyl = vinylEnabled

                    for (i in 0 until CHUNK_SAMPLES) {
                        val posInBar = (totalSamplesInTrack % samplesPerBar).toInt()
                        val rawSixteenthF = posInBar / samplesPerSixteenth
                        val stepFloat = rawSixteenthF.toInt().coerceIn(0, 15)
                        val stepInBar = stepFloat
                        val barIdx = (totalSamplesInTrack / samplesPerBar).toInt()
                        val chordIdx = barIdx % track.chords.size
                        val chord = track.chords[chordIdx]

                        // Trigger new bar chord smoothly
                        if (chordIdx != currentChordIndex || barIdx != barCount) {
                            currentChordIndex = chordIdx
                            barCount = barIdx
                            currentSixteenth = -1
                            chordEnv = 0.05f
                        }

                        // Slight lofi swing offset for odd 16th steps
                        val swingSamples = if (stepInBar % 2 == 1) {
                            (samplesPerSixteenth * track.swing).toInt()
                        } else {
                            0
                        }
                        val stepTriggerPos = (stepInBar * samplesPerSixteenth + swingSamples).toInt()
                        if (stepInBar != currentSixteenth && posInBar >= stepTriggerPos) {
                            currentSixteenth = stepInBar

                            // Drum patterns per track style
                            when (track.drumStyle) {
                                DrumStyle.BOOM_BAP -> {
                                    if (stepInBar == 0 || stepInBar == 10 || (stepInBar == 7 && barIdx % 2 == 1)) {
                                        kickEnv = 1.0f
                                        kickPhase = 0.0
                                    }
                                    if (stepInBar == 4 || stepInBar == 12) snareEnv = 0.78f
                                    if (stepInBar % 2 == 0) hatEnv = if (stepInBar % 4 == 2) 0.42f else 0.24f
                                }
                                DrumStyle.LAID_BACK -> {
                                    if (stepInBar == 0 || stepInBar == 6 || (stepInBar == 11 && barIdx % 2 == 0)) {
                                        kickEnv = 0.90f
                                        kickPhase = 0.0
                                    }
                                    if (stepInBar == 4 || stepInBar == 12) snareEnv = 0.62f
                                    if (stepInBar == 2 || stepInBar == 6 || stepInBar == 10 || stepInBar == 14) {
                                        hatEnv = 0.30f
                                    }
                                }
                                DrumStyle.SOFT_PULSE -> {
                                    if (stepInBar == 0 || stepInBar == 8) {
                                        kickEnv = 0.72f
                                        kickPhase = 0.0
                                    }
                                    if (stepInBar == 12 && barIdx % 2 == 1) snareEnv = 0.40f
                                    if (stepInBar == 4 || stepInBar == 12) hatEnv = 0.19f
                                }
                                DrumStyle.JAZZ_BRUSH -> {
                                    if (stepInBar == 0 || stepInBar == 9) {
                                        kickEnv = 0.78f
                                        kickPhase = 0.0
                                    }
                                    if (stepInBar == 4 || stepInBar == 12 || (stepInBar == 15 && barIdx % 2 == 1)) {
                                        snareEnv = 0.50f
                                    }
                                    if (stepInBar % 2 == 0 || stepInBar == 7 || stepInBar == 15) {
                                        hatEnv = if (stepInBar % 4 == 0) 0.32f else 0.18f
                                    }
                                }
                                DrumStyle.MINIMAL_STUDY -> {
                                    if (stepInBar == 0 || (stepInBar == 10 && barIdx % 2 == 0)) {
                                        kickEnv = 0.65f
                                        kickPhase = 0.0
                                    }
                                    if (stepInBar == 4 || stepInBar == 12) snareEnv = 0.42f
                                    if (stepInBar % 4 == 2) hatEnv = 0.20f
                                }
                            }

                            // Melody note trigger
                            val melStep = track.melodySteps[(stepInBar + (barIdx / 4) * 3) % track.melodySteps.size]
                            if (melStep >= 0 && (barIdx % 8 != 7 || stepInBar < 10)) {
                                val noteIdx = melStep % chord.notesMidi.size
                                val extraOct = if ((barIdx + stepInBar) % 7 == 0) 12 else 0
                                leadMidi = chord.notesMidi[noteIdx] + track.melodyOctave + extraOct
                                leadEnv = 0.90f
                            }
                        }

                        // Subtle tape wow/flutter
                        wobblePhase += TWO_PI * 0.65 / SAMPLE_RATE
                        val tapeDetune = 1.0 + sin(wobblePhase) * track.wobbleDepth

                        // Warm chord envelope (gentle swell & long warm sustain)
                        val barProgress = posInBar.toFloat() / samplesPerBar.toFloat()
                        val chordShape = when {
                            barProgress < 0.04f -> barProgress / 0.04f
                            barProgress > 0.92f -> ((1f - barProgress) / 0.08f).coerceAtLeast(0f)
                            else -> 0.85f + 0.15f * exp(-barProgress * 2.2f)
                        }
                        chordEnv += (chordShape - chordEnv) * 0.01f

                        // 4-voice warm Rhodes / electric piano chords
                        var chordSum = 0.0
                        val nCount = chord.notesMidi.size.coerceAtMost(4)
                        for (v in 0 until nCount) {
                            val freq = midiToFreq(chord.notesMidi[v]) * tapeDetune
                            chordPhases[v] += TWO_PI * freq / SAMPLE_RATE
                            val p = chordPhases[v]
                            val voice = sin(p) * 0.72 + sin(p * 2.0) * 0.19 + sin(p * 3.0) * 0.06
                            chordSum += voice
                        }
                        val chordSample = (chordSum / nCount.toDouble()).toFloat() * chordEnv * 0.34f

                        // Mellow sub bass
                        val bassMidi = chord.rootMidi - 12
                        bassPhase += TWO_PI * midiToFreq(bassMidi) * tapeDetune / SAMPLE_RATE
                        val bassSample = (sin(bassPhase) * 0.85 + sin(bassPhase * 2.0) * 0.15).toFloat() *
                            (0.65f + 0.35f * chordEnv) * 0.28f

                        // Lead voice timbre
                        leadPhase += TWO_PI * midiToFreq(leadMidi) * tapeDetune / SAMPLE_RATE
                        val lp = leadPhase
                        val rawLead = when (track.leadVoice) {
                            LeadVoice.RHODES -> sin(lp) * 0.8 + sin(lp * 2.0) * 0.2 * leadEnv
                            LeadVoice.WARM_BELL -> sin(lp) * 0.75 + sin(lp * 3.0) * 0.25 * leadEnv
                            LeadVoice.MUSIC_BOX -> sin(lp) * 0.65 + sin(lp * 4.0) * 0.20 * leadEnv
                            LeadVoice.SOFT_FLUTE -> sin(lp) * 0.88 + sin(lp * 2.0) * 0.09
                            LeadVoice.TAPE_PAD -> sin(lp) * 0.65 + sin(lp * 0.5) * 0.35
                        }.toFloat()
                        val leadDecay = when (track.leadVoice) {
                            LeadVoice.TAPE_PAD -> 0.99982f
                            LeadVoice.SOFT_FLUTE -> 0.99968f
                            LeadVoice.RHODES -> 0.99955f
                            else -> 0.99940f
                        }
                        leadEnv *= leadDecay
                        val leadSample = rawLead * leadEnv * 0.20f

                        // Soft warm boom-bap kick
                        var kickSample = 0f
                        if (kickEnv > 0.002f) {
                            val kFreq = 46.0 + 98.0 * kickEnv * kickEnv
                            kickPhase += TWO_PI * kFreq / SAMPLE_RATE
                            kickSample = sin(kickPhase).toFloat() * kickEnv * 0.48f
                            kickEnv *= 0.9986f
                        }

                        // Mellow brushed snare
                        val white = rng.nextFloat() * 2f - 1f
                        var snareSample = 0f
                        if (snareEnv > 0.002f) {
                            lpSnare += (white - lpSnare) * 0.32f
                            snareSample = lpSnare * snareEnv * 0.24f
                            snareEnv *= 0.9978f
                        }

                        // Soft dusty hi-hat
                        var hatSample = 0f
                        if (hatEnv > 0.002f) {
                            val hp = white - hpHatPrev
                            hpHatPrev = white
                            hatSample = hp * hatEnv * 0.08f
                            hatEnv *= 0.9945f
                        }

                        // Warm room delay echo for chord + melody
                        val dryMusic = chordSample + leadSample
                        val delayed = delayBuf[delayIdx]
                        delayBuf[delayIdx] = dryMusic + delayed * 0.36f
                        delayIdx = (delayIdx + 1) % delayLen

                        var mainMix = chordSample + bassSample + leadSample + delayed * 0.30f +
                            kickSample + snareSample + hatSample

                        // Lofi master low-pass warmth
                        lpMain += (mainMix - lpMain) * cutoffAlpha
                        mainMix = lpMain

                        // Ambience: Gentle rain noise
                        var rainSample = 0f
                        if (useRain) {
                            lpRain1 += (white - lpRain1) * 0.14f
                            lpRain2 += (lpRain1 - lpRain2) * 0.08f
                            rainSample = lpRain2 * 0.13f
                        }

                        // Ambience: Warm vinyl crackle
                        var vinylSample = 0f
                        if (useVinyl) {
                            val hiss = white * 0.008f
                            if (rng.nextFloat() < 0.00055f) {
                                vinylPopEnv = 0.09f + rng.nextFloat() * 0.11f
                            }
                            vinylSample = hiss + (if (rng.nextBoolean()) 1f else -1f) * vinylPopEnv
                            vinylPopEnv *= 0.86f
                        }

                        // Smooth fade-in / fade-out envelope at track boundaries
                        val remainingSamples = (durationSamples - totalSamplesInTrack).coerceAtLeast(0L)
                        val boundaryFade = when {
                            totalSamplesInTrack < SAMPLE_RATE -> totalSamplesInTrack.toFloat() / SAMPLE_RATE.toFloat()
                            remainingSamples < SAMPLE_RATE * 2 -> remainingSamples.toFloat() / (SAMPLE_RATE * 2f)
                            else -> 1f
                        }.coerceIn(0f, 1f)
                        fadeGain += (boundaryFade - fadeGain) * 0.005f

                        val out = tanh((mainMix + rainSample + vinylSample) * targetVol * fadeGain * 1.15f)
                        pcmBuffer[i] = (out * 30_000f).toInt().coerceIn(-32_767, 32_767).toShort()
                        totalSamplesInTrack++
                    }

                    audioTrack.write(pcmBuffer, 0, CHUNK_SAMPLES)

                    val curSec = (totalSamplesInTrack / SAMPLE_RATE).toInt().coerceAtMost(track.durationSec)
                    if (curSec != lastReportedSec) {
                        lastReportedSec = curSec
                        onProgressSec(curSec, track.durationSec)
                    }

                    if (totalSamplesInTrack >= durationSamples) {
                        totalSamplesInTrack = 0L
                        lastReportedSec = -1
                        onTrackCompleted()
                    }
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
