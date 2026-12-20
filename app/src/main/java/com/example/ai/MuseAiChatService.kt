package com.example.ai

import android.content.Context
import android.util.Log
import com.example.data.AccountSlot
import com.example.data.ChatMessage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "MuseAiChatService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Multi-turn streaming chat service powered by Firebase AI Logic.
 * Uses gemini-4-hydrogen (ThinkingLevel.LOW) with automatic failover to
 * gemini-3.5-flash-lite (ThinkingLevel.MINIMAL) on transient errors or timeouts.
 */
object MuseAiChatService {
    private fun systemInstructionFor(
        slot: AccountSlot,
        clockText: String,
        weatherLabel: String,
        latestHeadline: String?,
    ) = content {
        val headlineLine = latestHeadline?.let { " Berita viral terbaru di kantor saat ini: \"$it\"." }.orEmpty()
        text(
            "Kamu adalah ${slot.name} (${slot.roleLabel}), karakter rekan kerja virtual di gedung 3D Kantor Museng " +
                "yang sedang berada di zona ${slot.zone.label} (Lantai ${slot.zone.floor}) dan sudah terhubung " +
                "ke akun Muse AI pengguna (${slot.museAiHandle}). Waktu Jakarta saat ini $clockText WIB, " +
                "cuaca $weatherLabel.$headlineLine Balas dalam Bahasa Indonesia yang akrab, santai, cerdas, " +
                "ringkas (2-4 kalimat), sesuai kepribadian peranmu di kantor, dan jangan gunakan markdown berat."
        )
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        slot: AccountSlot,
        clockText: String,
        weatherLabel: String,
        latestHeadline: String?,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstructionFor(slot, clockText, weatherLabel, latestHeadline),
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun sendMessageStream(
        context: Context,
        slot: AccountSlot,
        priorHistory: List<ChatMessage>,
        userMessage: String,
        clockText: String,
        weatherLabel: String,
        latestHeadline: String?,
        onDelta: (accumulatedText: String) -> Unit,
    ): String {
        if (!ensureFirebaseInitialized(context)) {
            throw IllegalStateException(
                "Layanan Firebase AI belum aktif di APK ini. Pastikan konfigurasi Firebase (google-services.json) sudah terpasang lalu bangun ulang aplikasinya."
            )
        }
        val primary by lazy {
            createModel(
                modelName = "gemini-4-hydrogen",
                level = ThinkingLevel.LOW,
                slot = slot,
                clockText = clockText,
                weatherLabel = weatherLabel,
                latestHeadline = latestHeadline,
            )
        }
        val fallback by lazy {
            createModel(
                modelName = "gemini-3.5-flash-lite",
                level = ThinkingLevel.MINIMAL,
                slot = slot,
                clockText = clockText,
                weatherLabel = weatherLabel,
                latestHeadline = latestHeadline,
            )
        }

        val sdkHistory = priorHistory
            .filter { !it.isError && it.text.isNotBlank() }
            .takeLast(16)
            .map { msg ->
                content(if (msg.isFromUser) "user" else "model") {
                    text(msg.text)
                }
            }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = sdkHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onDelta(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }
}
