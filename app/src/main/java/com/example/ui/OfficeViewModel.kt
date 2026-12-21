package com.example.ui

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.MuseAiChatService
import com.example.audio.LofiAudioEngine
import com.example.audio.LofiCatalog
import com.example.audio.LofiPrefsRepository
import com.example.audio.LofiPrefsSnapshot
import com.example.audio.LofiTrack
import com.example.data.AccountSlot
import com.example.data.BubbleKind
import com.example.data.CharacterActivity
import com.example.data.CharacterBubble
import com.example.data.ChatMessage
import com.example.data.ChatPrefsRepository
import com.example.data.IpCheckResult
import com.example.data.LightingMode
import com.example.data.NetworkProxyConfig
import com.example.data.NetworkProxyRepository
import com.example.data.NewsHeadline
import com.example.data.NewsRepository
import com.example.data.OfficeZone
import com.example.data.ProxyServerProfile
import com.example.data.PublicProxyCandidate
import com.example.data.RegionProfile
import com.example.data.ResolvedPhase
import com.example.data.SlotPrefsRepository
import com.example.data.WeatherMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

enum class AppScreen {
    LOBBY,
    NETWORK,
}

data class CameraCommand(
    val seq: Long,
    val centerX: Float,
    val centerY: Float,
    val zoom: Float,
    val zoomDelta: Float = 0f,
    val reset: Boolean = false,
)

data class OfficeUiState(
    val activeScreen: AppScreen = AppScreen.LOBBY,
    val networkConfig: NetworkProxyConfig = NetworkProxyConfig(),
    val isVpnConnected: Boolean = false,
    val isCheckingIp: Boolean = false,
    val ipCheckResult: IpCheckResult? = null,
    val isTestingProxy: Boolean = false,
    val proxyTestResult: IpCheckResult? = null,
    val isAutoScanningProxy: Boolean = false,
    val autoScanCountry: String = "",
    val autoScanStatus: String = "",
    val autoScanError: String = "",
    val verifiedProxyNodes: List<PublicProxyCandidate> = emptyList(),
    val networkToast: String? = null,
    val slots: List<AccountSlot> = emptyList(),
    val selectedZone: OfficeZone = OfficeZone.SEMUA,
    val selectedFloor: Int = 0, // 0 = All, 1 = L1, 2 = L2, 3 = L3
    val searchQuery: String = "",
    val favoritesOnly: Boolean = false,
    val lightingMode: LightingMode = LightingMode.AUTO,
    val weatherMode: WeatherMode = WeatherMode.CERAH,
    val targetFps: Int = 30,
    val clockText: String = "--.--",
    val clockPhase: ResolvedPhase = ResolvedPhase.SIANG,
    val wibHourFloat: Float = 12f,
    val awakeSlotIds: Set<Int> = emptySet(),
    val wakingToast: String? = null,
    val headlines: List<NewsHeadline> = emptyList(),
    val isRefreshingNews: Boolean = false,
    val lastNewsUpdatedAtMs: Long = 0L,
    val activeHeadlineIndex: Int = 0,
    val activeBubbleSlotId: Int? = null,
    val activeBubbles: Map<Int, CharacterBubble> = emptyMap(),
    val newsPanelExpanded: Boolean = false,
    val newsPopupKey: Long = 0L,
    val editingSlot: AccountSlot? = null,
    val showAboutDialog: Boolean = false,
    val showManageSheet: Boolean = false,
    val showChatDialog: Boolean = false,
    val activeChatSlotId: Int = 1,
    val chatMessagesBySlot: Map<Int, List<ChatMessage>> = emptyMap(),
    val streamingChatTextBySlot: Map<Int, String> = emptyMap(),
    val sendingChatSlotId: Int? = null,
    val selectedSlotId: Int? = null,
    val cameraYawDeg: Float = 0f,
    val characterActivities: Map<Int, CharacterActivity> = emptyMap(),
    val activeFocusActivity: CharacterActivity? = null,
    val cameraCommand: CameraCommand? = null,
    val lofiTracks: List<LofiTrack> = LofiCatalog.tracks,
    val activeLofiTrackId: String = LofiCatalog.tracks.first().id,
    val isLofiPlaying: Boolean = false,
    val lofiVolume: Float = 0.65f,
    val lofiShuffle: Boolean = false,
    val lofiRepeatOne: Boolean = false,
    val lofiRainEnabled: Boolean = true,
    val lofiVinylEnabled: Boolean = false,
    val lofiPositionSec: Int = 0,
    val lofiDurationSec: Int = LofiCatalog.tracks.first().durationSec,
    val lofiSleepMinutes: Int = 0,
    val showLofiDialog: Boolean = false,
    val isLofiBuffering: Boolean = false,
    val lofiErrorMessage: String? = null,
    val lofiReplayToken: Long = 0L,
) {
    val activeLofiTrack: LofiTrack
        get() = lofiTracks.firstOrNull { it.id == activeLofiTrackId } ?: LofiCatalog.tracks.first()
    val linkedMuseCount: Int get() = slots.count { it.museAiLinked }
    val effectivePhase: ResolvedPhase
        get() = when (lightingMode) {
            LightingMode.AUTO -> clockPhase
            LightingMode.PAGI -> ResolvedPhase.PAGI
            LightingMode.SIANG -> ResolvedPhase.SIANG
            LightingMode.SORE -> ResolvedPhase.SORE
            LightingMode.MALAM -> ResolvedPhase.MALAM
        }

    val effectiveHourFloat: Float
        get() = when (lightingMode) {
            LightingMode.AUTO -> wibHourFloat
            LightingMode.PAGI -> 7.5f
            LightingMode.SIANG -> 12.5f
            LightingMode.SORE -> 17.2f
            LightingMode.MALAM -> 22.0f
        }

    val isNight: Boolean get() = effectivePhase.isDark

    fun isSlotSleeping(slotId: Int): Boolean =
        (isNight && slotId !in awakeSlotIds) ||
            (!isNight && characterActivities[slotId] == CharacterActivity.NAPPING)

    val sleepingCount: Int
        get() = slots.count { isSlotSleeping(it.id) }

    val currentHeadline: NewsHeadline?
        get() = headlines.getOrNull(activeHeadlineIndex % headlines.size.coerceAtLeast(1))

    val newsUpdatedLabel: String
        get() {
            if (lastNewsUpdatedAtMs <= 0L) return "Memuat berita..."
            val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta")).apply {
                timeInMillis = lastNewsUpdatedAtMs
            }
            return String.format(
                Locale.US,
                "Live • %02d.%02d WIB",
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
            )
        }

    fun zoneCount(zone: OfficeZone): Int =
        if (zone == OfficeZone.SEMUA) slots.size else slots.count { it.zone == zone }

    fun matchesFilter(slot: AccountSlot): Boolean {
        if (favoritesOnly && !slot.isFavorite) return false
        val q = searchQuery.trim().lowercase()
        if (q.isNotEmpty()) {
            return slot.name.lowercase().contains(q) ||
                slot.url.lowercase().contains(q) ||
                slot.zone.label.lowercase().contains(q) ||
                slot.roleLabel.lowercase().contains(q) ||
                "akun ${slot.id}".contains(q)
        }
        if (selectedZone != OfficeZone.SEMUA && slot.zone != selectedZone) return false
        if (selectedFloor != 0 && slot.zone.floor != selectedFloor) return false
        return true
    }

    val filteredCount: Int get() = slots.count { matchesFilter(it) }
}

class OfficeViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(OfficeUiState())
    val uiState: StateFlow<OfficeUiState> = _uiState.asStateFlow()

    private data class QueuedBubble(
        val slotId: Int,
        val text: String,
        val tag: String,
        val kind: BubbleKind,
        val durationMs: Long = 5_800L,
    )

    private var commandSeq = 1L
    private var speakerCursor = 0
    private var chatterTick = 0
    private val pendingChatTurns = ArrayDeque<QueuedBubble>()
    private var lofiSleepJob: kotlinx.coroutines.Job? = null
    private var consecutiveYtErrors = 0
    private val lofiEngine: LofiAudioEngine by lazy {
        LofiAudioEngine(scope = viewModelScope)
    }

    private val gossipLeadIns = listOf(
        "Eh udah baca? ",
        "Lagi viral nih: ",
        "Rame banget di online: ",
        "Barusan lewat FYP: ",
        "Tau berita ini gak? ",
        "Gosip panas nih: ",
        "Waduh rame nih: ",
        "Seriusan ini?! ",
    )

    private val replyLines = listOf(
        "Beneran tuh? Spill dong!",
        "Aku juga liat tadi!",
        "Pantesan dari tadi rame!",
        "Seru banget bahasannya!",
        "Cek link beritanya ah!",
        "Wkwk ada-ada aja nih",
        "Kok baru tau aku ya!",
        "Wah wajib dibahas nih!",
        "Setuju sih, lagi trending!",
        "Santai dulu sambil nyimak!",
    )

    private val officeMorningLines = listOf(
        "Selamat pagi guys!",
        "Ngopi dulu biar melek!",
        "Semangat ya hari ini!",
        "Udah sarapan belum?",
    )

    private val officeDayLines = listOf(
        "Siapa mau titip es kopi?",
        "Makan siang apa hari ini?",
        "Fokus bentar yuk!",
        "Ruang sebelah seru nih!",
    )

    private val officeAfternoonLines = listOf(
        "Bentaran lagi pulang nih!",
        "Sore-sore enak ngemil!",
        "Langitnya cakep banget!",
        "Nongkrong di kafe yuk!",
    )

    private val officeNightLines = listOf(
        "Lembur dikit dulu deh",
        "Masih rame aja nih!",
        "Ngantuk nih, bentar tidur",
        "Malam-malam masih ngobrol!",
    )

    init {
        val loadedSlots = SlotPrefsRepository.loadAll(application)
        val cachedNews = NewsRepository.loadCached(application)
        val lastNewsMs = NewsRepository.lastUpdatedAtMs(application)
        val loadedChats = ChatPrefsRepository.loadAll(application)
        val netConfig = NetworkProxyRepository.load(application)
        val cachedVerifiedNodes = NetworkProxyRepository.loadVerifiedNodes(application)
        val vpnActive = NetworkProxyRepository.isDeviceVpnActive(application)
        val savedFps = application
            .getSharedPreferences(UI_PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_TARGET_FPS, 30)
            .let { if (it >= 60) 60 else 30 }
        val lofiPrefs = LofiPrefsRepository.load(application)
        val initialTrack = LofiCatalog.byId(lofiPrefs.trackId)
        val (clockText, phase, hf) = currentWibClock()
        _uiState.update {
            it.copy(
                slots = loadedSlots,
                headlines = cachedNews,
                lastNewsUpdatedAtMs = lastNewsMs,
                chatMessagesBySlot = loadedChats,
                networkConfig = netConfig,
                verifiedProxyNodes = cachedVerifiedNodes,
                isVpnConnected = vpnActive,
                targetFps = savedFps,
                activeLofiTrackId = initialTrack.id,
                lofiVolume = lofiPrefs.volume,
                lofiRainEnabled = lofiPrefs.rainEnabled,
                lofiVinylEnabled = lofiPrefs.vinylEnabled,
                lofiShuffle = lofiPrefs.shuffle,
                lofiRepeatOne = lofiPrefs.repeatOne,
                lofiDurationSec = initialTrack.durationSec,
                clockText = clockText,
                clockPhase = phase,
                wibHourFloat = hf,
                lightingMode = LightingMode.AUTO,
            )
        }
        startClockTicker()
        if (cachedNews.isEmpty() || NewsRepository.isCacheStale(application)) {
            refreshNews()
        }
        startBubbleCycle()
        startPeriodicNewsRefresh()
        startActivityCycle()
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (true) {
                val (text, phase, hf) = currentWibClock()
                _uiState.update { state ->
                    val phaseChangedToNight = !state.clockPhase.isDark && phase.isDark && state.lightingMode == LightingMode.AUTO
                    state.copy(
                        clockText = text,
                        clockPhase = phase,
                        wibHourFloat = hf,
                        awakeSlotIds = if (phaseChangedToNight || !phase.isDark && state.lightingMode == LightingMode.AUTO) {
                            emptySet()
                        } else {
                            state.awakeSlotIds
                        },
                    )
                }
                delay(10_000L)
            }
        }
    }

    private fun startPeriodicNewsRefresh() {
        viewModelScope.launch {
            while (true) {
                delay(10 * 60_000L)
                refreshNewsIfStale()
            }
        }
    }

    /**
     * Multi-character office chatter & Indonesian viral news gossip engine:
     * Keeps 3 characters conversing naturally at a time, rotating across EVERY awake character!
     */
    private fun startBubbleCycle() {
        viewModelScope.launch {
            // Immediate lively welcome bubbles on startup!
            delay(450L)
            emitNextBubbleBatch(initialSeed = true)

            while (true) {
                delay(2_900L)
                emitNextBubbleBatch(initialSeed = false)
            }
        }
    }

    private fun firstName(slot: AccountSlot): String {
        val clean = slot.name.trim()
        if (clean.isBlank()) return SlotPrefsRepository.defaultNameFor(slot.id)
        val parts = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return SlotPrefsRepository.defaultNameFor(slot.id)
        val first = parts.first()
        // Never chop "Akun 1" or "Akun Budi" down to literally "Akun"
        return when {
            first.equals("akun", ignoreCase = true) && parts.size >= 2 -> {
                val second = parts[1]
                if (second.all { it.isDigit() }) SlotPrefsRepository.defaultNameFor(slot.id) else second
            }
            first.equals("akun", ignoreCase = true) -> SlotPrefsRepository.defaultNameFor(slot.id)
            else -> first.take(14)
        }
    }

    private fun emitNextBubbleBatch(initialSeed: Boolean) {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val awake = state.slots.filter { state.matchesFilter(it) && !state.isSlotSleeping(it.id) }
            if (awake.isEmpty()) {
                pendingChatTurns.clear()
                return@update state.copy(activeBubbles = emptyMap(), activeBubbleSlotId = null)
            }

            // Prune expired bubbles and any slot that went to sleep
            val kept = state.activeBubbles.filterValues { bubble ->
                (now - bubble.shownAtMs) < bubble.durationMs &&
                    awake.any { it.id == bubble.slotId }
            }.toMutableMap()

            // Continue active multi-turn dialogue thread first so coworkers genuinely reply to each other!
            if (!initialSeed) {
                while (pendingChatTurns.isNotEmpty()) {
                    val nextTurn = pendingChatTurns.removeFirst()
                    if (awake.none { it.id == nextTurn.slotId }) continue
                    while (kept.size >= 3) {
                        val oldestKey = kept.filterKeys { it != nextTurn.slotId }.minByOrNull { it.value.shownAtMs }?.key
                            ?: break
                        kept.remove(oldestKey)
                    }
                    kept[nextTurn.slotId] = CharacterBubble(
                        slotId = nextTurn.slotId,
                        text = nextTurn.text,
                        tag = nextTurn.tag,
                        kind = nextTurn.kind,
                        shownAtMs = now,
                        durationMs = nextTurn.durationMs,
                    )
                    chatterTick++
                    return@update state.copy(
                        activeBubbles = kept,
                        activeBubbleSlotId = nextTurn.slotId,
                    )
                }
            } else {
                pendingChatTurns.clear()
            }

            // Start a fresh 2-or-3 turn interactive conversation between two awake coworkers!
            if (awake.size >= 2) {
                val chatPartners = awake.filter { state.characterActivities[it.id] == CharacterActivity.CHATTING }
                val pA: AccountSlot
                val pB: AccountSlot
                if (chatPartners.size >= 2 && chatterTick % 2 == 0) {
                    pA = chatPartners[speakerCursor % chatPartners.size]
                    pB = chatPartners[(speakerCursor + 1) % chatPartners.size]
                } else {
                    pA = awake[speakerCursor % awake.size]
                    pB = awake[(speakerCursor + 1) % awake.size]
                }
                speakerCursor += 2
                chatterTick++

                val nameA = firstName(pA)
                val nameB = firstName(pB)
                var headlineIdx = state.activeHeadlineIndex
                val actA = state.characterActivities[pA.id]
                val hasNews = state.headlines.isNotEmpty()

                val turn1: CharacterBubble
                if (actA == CharacterActivity.TOILET) {
                    turn1 = CharacterBubble(
                        slotId = pA.id,
                        text = "$nameB, aku ke kamar mandi sebentar ya!",
                        tag = "TOILET",
                        kind = BubbleKind.OFFICE,
                        shownAtMs = now,
                        durationMs = 5_000L,
                    )
                    pendingChatTurns.addLast(
                        QueuedBubble(
                            slotId = pB.id,
                            text = "Siap $nameA, jangan lupa cuci tangan ya!",
                            tag = "BALAS",
                            kind = BubbleKind.REPLY,
                        ),
                    )
                } else if (hasNews && chatterTick % 2 == 0) {
                    val item = state.headlines[headlineIdx % state.headlines.size]
                    headlineIdx = (headlineIdx + 1) % state.headlines.size
                    turn1 = CharacterBubble(
                        slotId = pA.id,
                        text = "$nameB, udah baca berita ${item.source}? ${item.title}",
                        tag = item.source,
                        kind = BubbleKind.GOSSIP,
                        shownAtMs = now,
                        durationMs = 7_600L,
                    )
                    val reactions = listOf(
                        "Seriusan $nameA?! Baru rame banget tuh, gimana kelanjutannya?",
                        "Iya nih $nameA, aku juga liat tadi! Rame banget pembahasannya.",
                        "Waduh $nameA, pantesan dari tadi viral terus di timeline!",
                        "Wah wajib pantau tuh $nameA! Makasih infonya ya.",
                    )
                    pendingChatTurns.addLast(
                        QueuedBubble(
                            slotId = pB.id,
                            text = reactions[(chatterTick + pB.id) % reactions.size],
                            tag = "BALAS",
                            kind = BubbleKind.REPLY,
                            durationMs = 6_000L,
                        ),
                    )
                    val followUps = listOf(
                        "Buka aja papan berita di atas $nameB, masih hangat!",
                        "Iya $nameB, tiap beberapa menit ada update baru terus.",
                        "Setuju $nameB, yuk ngobrol sambil cek update berikutnya!",
                    )
                    pendingChatTurns.addLast(
                        QueuedBubble(
                            slotId = pA.id,
                            text = followUps[(chatterTick + pA.id) % followUps.size],
                            tag = "LANJUT",
                            kind = BubbleKind.REPLY,
                            durationMs = 5_400L,
                        ),
                    )
                } else if (actA == CharacterActivity.BILLIARD || state.characterActivities[pB.id] == CharacterActivity.BILLIARD) {
                    turn1 = CharacterBubble(
                        slotId = pA.id,
                        text = "$nameB, ayo tanding billiard! Siap kena break?",
                        tag = "BILLIARD",
                        kind = BubbleKind.OFFICE,
                        shownAtMs = now,
                        durationMs = 6_200L,
                    )
                    pendingChatTurns.addLast(
                        QueuedBubble(
                            slotId = pB.id,
                            text = "Gas $nameA! Lihat nih bola 8 masuk duluan!",
                            tag = "SAHUT",
                            kind = BubbleKind.REPLY,
                        ),
                    )
                    pendingChatTurns.addLast(
                        QueuedBubble(
                            slotId = pA.id,
                            text = "Wkwk mantap juga aim kamu $nameB!",
                            tag = "LANJUT",
                            kind = BubbleKind.REPLY,
                        ),
                    )
                } else if (actA == CharacterActivity.COFFEE || state.characterActivities[pB.id] == CharacterActivity.COFFEE) {
                    turn1 = CharacterBubble(
                        slotId = pA.id,
                        text = "$nameB, mau sekalian dibikinin es kopi susu?",
                        tag = "KAFE",
                        kind = BubbleKind.OFFICE,
                        shownAtMs = now,
                        durationMs = 6_200L,
                    )
                    pendingChatTurns.addLast(
                        QueuedBubble(
                            slotId = pB.id,
                            text = "Mau banget $nameA, less sugar ya biar fokus!",
                            tag = "BALAS",
                            kind = BubbleKind.REPLY,
                        ),
                    )
                    pendingChatTurns.addLast(
                        QueuedBubble(
                            slotId = pA.id,
                            text = "Siap $nameB, langsung aku antar ke meja kamu!",
                            tag = "LANJUT",
                            kind = BubbleKind.REPLY,
                        ),
                    )
                } else if (actA == CharacterActivity.SWIMMING || state.characterActivities[pB.id] == CharacterActivity.SWIMMING) {
                    turn1 = CharacterBubble(
                        slotId = pA.id,
                        text = "$nameB, air kolamnya seger banget lho!",
                        tag = "KOLAM",
                        kind = BubbleKind.OFFICE,
                        shownAtMs = now,
                        durationMs = 6_000L,
                    )
                    pendingChatTurns.addLast(
                        QueuedBubble(
                            slotId = pB.id,
                            text = "Tungguin $nameA, aku nyusul nyebur habis beresin kerjaan!",
                            tag = "SAHUT",
                            kind = BubbleKind.REPLY,
                        ),
                    )
                } else {
                    val (t1, t2) = when {
                        state.weatherMode == WeatherMode.HUJAN ->
                            "$nameB, di luar hujan deras banget, enaknya ngopi ya!" to
                                "Bener banget $nameA, suara hujannya bikin betah di kantor!"
                        state.weatherMode == WeatherMode.BADAI ->
                            "$nameB, petirnya gede banget di luar, aman kan?" to
                                "Aman $nameA, untung atap kantor kita nyaman banget!"
                        state.effectivePhase == ResolvedPhase.PAGI ->
                            "Pagi $nameB! Udah siap ngegas prompt Muse AI hari ini?" to
                                "Pagi $nameA! Udah siap dong, abis ngopi langsung fokus!"
                        state.effectivePhase == ResolvedPhase.SORE ->
                            "Sore $nameB, langitnya cakep ya dari jendela lobi!" to
                                "Iya $nameA, abis ini istirahat di Chill Room yuk!"
                        state.effectivePhase == ResolvedPhase.MALAM ->
                            "$nameB, masih semangat lembur malam nih?" to
                                "Masih dong $nameA, ditemenin lofi biar gak ngantuk!"
                        else ->
                            "$nameB, kerjaan Muse AI kamu aman?" to
                                "Aman lancar $nameA! Kalau ada ide seru kasih tau ya."
                    }
                    turn1 = CharacterBubble(
                        slotId = pA.id,
                        text = t1,
                        tag = "OBROLAN",
                        kind = BubbleKind.OFFICE,
                        shownAtMs = now,
                        durationMs = 6_200L,
                    )
                    pendingChatTurns.addLast(
                        QueuedBubble(
                            slotId = pB.id,
                            text = t2,
                            tag = "BALAS",
                            kind = BubbleKind.REPLY,
                        ),
                    )
                }

                kept.clear()
                kept[pA.id] = turn1
                return@update state.copy(
                    activeBubbles = kept,
                    activeBubbleSlotId = pA.id,
                    activeHeadlineIndex = headlineIdx,
                )
            }

            // Fallback when only 1 awake character
            val solo = awake.first()
            chatterTick++
            val soloBubble = buildBubbleFor(solo, state, state.activeHeadlineIndex, now)
            kept[solo.id] = soloBubble
            state.copy(
                activeBubbles = kept,
                activeBubbleSlotId = solo.id,
                activeHeadlineIndex = if (soloBubble.kind == BubbleKind.GOSSIP && state.headlines.isNotEmpty()) {
                    (state.activeHeadlineIndex + 1) % state.headlines.size
                } else {
                    state.activeHeadlineIndex
                },
            )
        }
    }

    private fun buildBubbleFor(
        slot: AccountSlot,
        state: OfficeUiState,
        headlineIdx: Int,
        now: Long,
    ): CharacterBubble {
        if (state.characterActivities[slot.id] == CharacterActivity.TOILET) {
            val bathLine = if (chatterTick % 2 == 0) {
                "Bentar ya, lagi di kamar mandi!"
            } else {
                "Cuci tangan dulu biar tetap higienis!"
            }
            return CharacterBubble(
                slotId = slot.id,
                text = bathLine,
                tag = "TOILET",
                kind = BubbleKind.OFFICE,
                shownAtMs = now,
                durationMs = 4_800L,
            )
        }
        val hasNews = state.headlines.isNotEmpty()
        val roll = chatterTick % 5

        return when {
            hasNews && roll in listOf(0, 1, 3) -> {
                val item = state.headlines[headlineIdx % state.headlines.size]
                val lead = gossipLeadIns[(chatterTick + slot.id) % gossipLeadIns.size]
                CharacterBubble(
                    slotId = slot.id,
                    text = "$lead${item.title}",
                    tag = item.source,
                    kind = BubbleKind.GOSSIP,
                    shownAtMs = now,
                    durationMs = 7_600L,
                )
            }
            hasNews && roll == 2 -> {
                CharacterBubble(
                    slotId = slot.id,
                    text = replyLines[(chatterTick + slot.id) % replyLines.size],
                    tag = "BALAS",
                    kind = BubbleKind.REPLY,
                    shownAtMs = now,
                    durationMs = 5_400L,
                )
            }
            else -> {
                val weatherLine = when (state.weatherMode) {
                    WeatherMode.HUJAN -> "Di luar lagi hujan nih!"
                    WeatherMode.BADAI -> "Waduh petirnya gede banget!"
                    WeatherMode.BERKABUT -> "Berkabut banget ya hari ini"
                    WeatherMode.BERAWAN -> "Adem nih lagi berawan"
                    WeatherMode.CERAH -> null
                }
                val text = if (weatherLine != null && chatterTick % 2 == 0) {
                    weatherLine
                } else {
                    val pool = when (state.effectivePhase) {
                        ResolvedPhase.PAGI -> officeMorningLines
                        ResolvedPhase.SIANG -> officeDayLines
                        ResolvedPhase.SORE -> officeAfternoonLines
                        ResolvedPhase.MALAM -> officeNightLines
                    }
                    if (!hasNews && chatterTick % 3 == 0) {
                        "Lagi cek berita viral terbaru nih..."
                    } else {
                        pool[(chatterTick + slot.id) % pool.size]
                    }
                }
                CharacterBubble(
                    slotId = slot.id,
                    text = text,
                    tag = if (weatherLine != null && text == weatherLine) "CUACA" else "OBROLAN",
                    kind = BubbleKind.OFFICE,
                    shownAtMs = now,
                    durationMs = 5_800L,
                )
            }
        }
    }

    /**
     * Triggered when user taps a headline inside the "Hari ini" news drawer:
     * Immediately sparks a live office conversation about that exact viral headline!
     */
    fun broadcastHeadline(headline: NewsHeadline) {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val awake = state.slots.filter { !state.isSlotSleeping(it.id) }
            if (awake.isEmpty()) return@update state
            val announcer = awake[speakerCursor % awake.size]
            val reactor = if (awake.size > 1) awake[(speakerCursor + 1) % awake.size] else null
            speakerCursor += 2
            pendingChatTurns.clear()

            val nameAnn = firstName(announcer)
            val bubbles = mutableMapOf<Int, CharacterBubble>()
            bubbles[announcer.id] = CharacterBubble(
                slotId = announcer.id,
                text = "Eh guys, baca nih dari ${headline.source}! ${headline.title}",
                tag = headline.source,
                kind = BubbleKind.GOSSIP,
                shownAtMs = now,
                durationMs = 8_200L,
            )
            if (reactor != null) {
                val nameReact = firstName(reactor)
                pendingChatTurns.addLast(
                    QueuedBubble(
                        slotId = reactor.id,
                        text = "Wah seriusan $nameAnn?! Rame banget tuh di ${headline.source}!",
                        tag = "BALAS",
                        kind = BubbleKind.REPLY,
                        durationMs = 6_400L,
                    ),
                )
                pendingChatTurns.addLast(
                    QueuedBubble(
                        slotId = announcer.id,
                        text = "Iya $nameReact, barusan aja naik top berita hari ini!",
                        tag = "LANJUT",
                        kind = BubbleKind.REPLY,
                        durationMs = 5_600L,
                    ),
                )
            }
            val foundIdx = state.headlines.indexOfFirst { it.title == headline.title }.coerceAtLeast(0)
            state.copy(
                activeBubbles = bubbles,
                activeBubbleSlotId = announcer.id,
                activeHeadlineIndex = foundIdx,
                newsPanelExpanded = false,
                wakingToast = "${announcer.name} mulai ngomongin berita ${headline.source}!",
            )
        }
        scheduleToastClear()
    }

    private fun currentWibClock(): Triple<String, ResolvedPhase, Float> {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"))
        val hh = cal.get(Calendar.HOUR_OF_DAY)
        val mm = cal.get(Calendar.MINUTE)
        val hf = hh + mm / 60f
        val phase = when {
            hf < 5.5f || hf >= 18.5f -> ResolvedPhase.MALAM
            hf < 10.0f -> ResolvedPhase.PAGI
            hf < 15.5f -> ResolvedPhase.SIANG
            else -> ResolvedPhase.SORE
        }
        return Triple(String.format(Locale.US, "%02d.%02d", hh, mm), phase, hf)
    }

    fun selectZone(zone: OfficeZone) {
        _uiState.update {
            it.copy(
                selectedZone = zone,
                selectedFloor = if (zone == OfficeZone.SEMUA) 0 else zone.floor,
                cameraCommand = CameraCommand(
                    seq = ++commandSeq,
                    centerX = zone.focusCenterX,
                    centerY = zone.focusCenterY,
                    zoom = zone.focusZoom,
                    reset = zone == OfficeZone.SEMUA,
                ),
            )
        }
    }

    fun selectFloor(floor: Int) {
        _uiState.update {
            it.copy(
                selectedFloor = floor,
                selectedZone = if (floor == 0 || it.selectedZone.floor != floor) OfficeZone.SEMUA else it.selectedZone,
                cameraCommand = CameraCommand(
                    seq = ++commandSeq,
                    centerX = 0f,
                    centerY = 0f,
                    zoom = if (floor == 0) 1.0f else 1.12f,
                    reset = floor == 0,
                ),
            )
        }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setFavoritesOnly(favOnly: Boolean) {
        _uiState.update { it.copy(favoritesOnly = favOnly) }
    }

    fun cycleLightingMode() {
        _uiState.update { state ->
            val order = listOf(LightingMode.AUTO, LightingMode.PAGI, LightingMode.SIANG, LightingMode.SORE, LightingMode.MALAM)
            val next = order[(order.indexOf(state.lightingMode) + 1) % order.size]
            val nextIsNight = when (next) {
                LightingMode.AUTO -> state.clockPhase.isDark
                LightingMode.MALAM -> true
                else -> false
            }
            val nextAwake = if (!state.isNight && nextIsNight) emptySet() else state.awakeSlotIds
            state.copy(
                lightingMode = next,
                awakeSlotIds = nextAwake,
                activeBubbles = if (nextIsNight && nextAwake.isEmpty()) emptyMap() else state.activeBubbles,
                activeBubbleSlotId = if (nextIsNight && nextAwake.isEmpty()) null else state.activeBubbleSlotId,
            )
        }
    }

    fun cycleWeatherMode() {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val order = WeatherMode.entries
            val next = order[(order.indexOf(state.weatherMode) + 1) % order.size]
            val reaction = when (next) {
                WeatherMode.HUJAN -> "Eh turun hujan nih di luar!"
                WeatherMode.BADAI -> "Waduh badai & petir, hati-hati ya!"
                WeatherMode.BERKABUT -> "Wah berkabut tebal nih!"
                WeatherMode.BERAWAN -> "Langitnya adem berawan nih"
                WeatherMode.CERAH -> "Cerah lagi nih, seger!"
            }
            val awake = state.slots.filter { !state.isSlotSleeping(it.id) }
            val updatedBubbles = state.activeBubbles.toMutableMap()
            awake.firstOrNull()?.let { speaker ->
                updatedBubbles[speaker.id] = CharacterBubble(
                    slotId = speaker.id,
                    text = reaction,
                    tag = "CUACA",
                    kind = BubbleKind.OFFICE,
                    shownAtMs = now,
                    durationMs = 5_200L,
                )
            }
            state.copy(weatherMode = next, activeBubbles = updatedBubbles)
        }
    }

    fun toggleTargetFps() {
        val nextFps = if (_uiState.value.targetFps >= 60) 30 else 60
        getApplication<Application>()
            .getSharedPreferences(UI_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_TARGET_FPS, nextFps)
            .apply()
        val label = if (nextFps <= 30) {
            "Mode 30 FPS aktif (Hemat Baterai)"
        } else {
            "Mode 60 FPS aktif (Animasi Mulus)"
        }
        _uiState.update { state ->
            state.copy(
                targetFps = nextFps,
                wakingToast = label,
            )
        }
        scheduleToastClear()
    }

    private companion object {
        const val UI_PREFS_NAME = "museng_ui_prefs"
        const val KEY_TARGET_FPS = "target_fps"
    }

    fun wakeSlot(slot: AccountSlot) {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val updatedBubbles = state.activeBubbles.toMutableMap()
            updatedBubbles[slot.id] = CharacterBubble(
                slotId = slot.id,
                text = "Hoam... udah seger lagi, ada kerjaan apa nih?",
                tag = "BANGUN",
                kind = BubbleKind.OFFICE,
                shownAtMs = now,
                durationMs = 5_500L,
            )
            val updatedActivities = state.characterActivities.toMutableMap()
            if (updatedActivities[slot.id] == CharacterActivity.NAPPING) {
                updatedActivities[slot.id] = CharacterActivity.WALKING
            }
            state.copy(
                awakeSlotIds = state.awakeSlotIds + slot.id,
                characterActivities = updatedActivities,
                selectedSlotId = slot.id,
                activeBubbles = updatedBubbles,
                activeBubbleSlotId = slot.id,
                wakingToast = "${slot.name} sudah bangun! Ketuk lagi untuk membuka obrolan Muse AI.",
            )
        }
        scheduleToastClear()
    }

    fun sleepSlot(slot: AccountSlot) {
        _uiState.update { state ->
            val updatedActivities = state.characterActivities.toMutableMap()
            if (!state.isNight) {
                updatedActivities[slot.id] = CharacterActivity.NAPPING
            }
            state.copy(
                awakeSlotIds = state.awakeSlotIds - slot.id,
                characterActivities = updatedActivities,
                activeBubbles = state.activeBubbles - slot.id,
                activeBubbleSlotId = if (state.activeBubbleSlotId == slot.id) null else state.activeBubbleSlotId,
                wakingToast = if (state.isNight) {
                    "${slot.name} kembali tidur di Ruang Istirahat."
                } else {
                    "${slot.name} pergi tidur siang di Ruang Istirahat."
                },
            )
        }
        scheduleToastClear()
    }

    fun wakeAllSlots() {
        _uiState.update { state ->
            val wokenActivities = state.characterActivities.mapValues { (_, act) ->
                if (act == CharacterActivity.NAPPING) CharacterActivity.WALKING else act
            }
            state.copy(
                awakeSlotIds = state.slots.map { it.id }.toSet(),
                characterActivities = wokenActivities,
                wakingToast = "Semua karakter sudah dibangunkan!",
            )
        }
        emitNextBubbleBatch(initialSeed = true)
        scheduleToastClear()
    }

    fun sleepAllSlots() {
        _uiState.update { state ->
            val sleepingActivities = if (!state.isNight) {
                state.slots.associate { it.id to CharacterActivity.NAPPING }
            } else {
                state.characterActivities
            }
            state.copy(
                awakeSlotIds = emptySet(),
                characterActivities = sleepingActivities,
                activeBubbles = emptyMap(),
                activeBubbleSlotId = null,
                wakingToast = if (state.isNight) {
                    "Semua karakter tidur di Ruang Istirahat."
                } else {
                    "Semua karakter tidur siang di Ruang Istirahat."
                },
            )
        }
        scheduleToastClear()
    }

    private fun scheduleToastClear() {
        viewModelScope.launch {
            delay(2_800L)
            _uiState.update { it.copy(wakingToast = null) }
        }
    }

    fun zoomBy(delta: Float) {
        _uiState.update {
            it.copy(
                cameraCommand = CameraCommand(
                    seq = ++commandSeq,
                    centerX = 0f,
                    centerY = 0f,
                    zoom = 1f,
                    zoomDelta = delta,
                ),
            )
        }
    }

    private fun startActivityCycle() {
        viewModelScope.launch {
            delay(700L)
            assignInitialActivities()
            while (true) {
                delay(11_500L)
                rotateAutonomousActivities()
            }
        }
    }

    private fun assignInitialActivities() {
        _uiState.update { state ->
            val map = mutableMapOf<Int, CharacterActivity>()
            state.slots.forEachIndexed { idx, slot ->
                map[slot.id] = when (idx) {
                    0, 1 -> CharacterActivity.CHATTING
                    2 -> CharacterActivity.BILLIARD
                    3 -> CharacterActivity.COFFEE
                    4 -> CharacterActivity.SWIMMING
                    5 -> CharacterActivity.TOILET
                    6 -> CharacterActivity.WORKING
                    7 -> if (!state.isNight) CharacterActivity.NAPPING else CharacterActivity.WALKING
                    8 -> CharacterActivity.BILLIARD
                    else -> CharacterActivity.WALKING
                }
            }
            state.copy(characterActivities = map)
        }
    }

    private fun rotateAutonomousActivities() {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val nextMap = state.characterActivities.toMutableMap()
            val updatedBubbles = state.activeBubbles.toMutableMap()

            // 1. Anyone finishing in Kamar Mandi returns to normal office life
            state.slots.forEach { slot ->
                if (nextMap[slot.id] == CharacterActivity.TOILET && !state.isSlotSleeping(slot.id)) {
                    nextMap[slot.id] = if ((chatterTick + slot.id) % 2 == 0) CharacterActivity.WALKING else CharacterActivity.COFFEE
                    updatedBubbles[slot.id] = CharacterBubble(
                        slotId = slot.id,
                        text = "Lega! Sudah cuci tangan juga dong.",
                        tag = "TOILET",
                        kind = BubbleKind.OFFICE,
                        shownAtMs = now,
                        durationMs = 4_800L,
                    )
                }
            }

            // 2. Wake someone who's been napping during the day so nappers rotate naturally
            val currentNappers = state.slots.filter { nextMap[it.id] == CharacterActivity.NAPPING }
            if (!state.isNight && currentNappers.size >= 2 && chatterTick % 2 == 0) {
                val waking = currentNappers.first()
                nextMap[waking.id] = CharacterActivity.WALKING
                updatedBubbles[waking.id] = CharacterBubble(
                    slotId = waking.id,
                    text = "Hoam, udah cukup tidur siangnya! Balik kerja ah.",
                    tag = "BANGUN",
                    kind = BubbleKind.OFFICE,
                    shownAtMs = now,
                    durationMs = 5_000L,
                )
            }

            val awake = state.slots.filter { !state.isSlotSleeping(it.id) }
            if (awake.isEmpty()) return@update state.copy(characterActivities = nextMap, activeBubbles = updatedBubbles)

            // 3. Idle / bored WALKING characters decide to nap during the day when they have no task!
            val boredWalkers = awake.filter { nextMap[it.id] == CharacterActivity.WALKING }
            val napCount = state.slots.count { nextMap[it.id] == CharacterActivity.NAPPING }
            if (!state.isNight && boredWalkers.isNotEmpty() && napCount < 2 && chatterTick % 2 == 1) {
                val sleepy = boredWalkers.first()
                nextMap[sleepy.id] = CharacterActivity.NAPPING
            } else {
                // Rotate lively realistic activities (social chatting pair, bathroom trip, billiard, coffee, swimming, work)
                val pick1 = awake[speakerCursor % awake.size]
                val pick2 = awake[(speakerCursor + 1) % awake.size]
                speakerCursor += 2
                when (chatterTick % 5) {
                    0 -> {
                        // Bathroom urge!
                        nextMap[pick1.id] = CharacterActivity.TOILET
                        updatedBubbles[pick1.id] = CharacterBubble(
                            slotId = pick1.id,
                            text = "Permisi, keburu pipis ke kamar mandi dulu ya!",
                            tag = "TOILET",
                            kind = BubbleKind.OFFICE,
                            shownAtMs = now,
                            durationMs = 5_400L,
                        )
                    }
                    1, 2 -> {
                        // Pair 2 coworkers face-to-face for live viral gossip & conversation!
                        nextMap[pick1.id] = CharacterActivity.CHATTING
                        nextMap[pick2.id] = CharacterActivity.CHATTING
                    }
                    3 -> {
                        nextMap[pick1.id] = CharacterActivity.COFFEE
                        nextMap[pick2.id] = CharacterActivity.BILLIARD
                    }
                    else -> {
                        nextMap[pick1.id] = CharacterActivity.SWIMMING
                        nextMap[pick2.id] = CharacterActivity.WALKING
                    }
                }
            }
            state.copy(characterActivities = nextMap, activeBubbles = updatedBubbles)
        }
    }

    fun rotateCameraBy(deltaDeg: Float) {
        _uiState.update { it.copy(cameraYawDeg = it.cameraYawDeg + deltaDeg) }
    }

    fun triggerActivity(activity: CharacterActivity) {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val awake = state.slots.filter { !state.isSlotSleeping(it.id) }
            if (awake.isEmpty()) return@update state.copy(wakingToast = "Karakter sedang tidur di Ruang Istirahat! Bangunkan dulu.")

            val updatedActivities = state.characterActivities.toMutableMap()
            if (activity == CharacterActivity.NAPPING) {
                val idleOrFirst = awake.filter { updatedActivities[it.id] == CharacterActivity.WALKING }.ifEmpty { awake }
                val n1 = idleOrFirst.first()
                val n2 = idleOrFirst.getOrNull(1)
                if (!state.isNight) {
                    updatedActivities[n1.id] = CharacterActivity.NAPPING
                    if (n2 != null) updatedActivities[n2.id] = CharacterActivity.NAPPING
                }
                val updatedAwake = if (state.isNight) {
                    state.awakeSlotIds - setOfNotNull(n1.id, n2?.id)
                } else {
                    state.awakeSlotIds
                }
                val toast = "${n1.name}${if (n2 != null) " & ${n2.name}" else ""} lagi rebahan tidur siang di Ruang Istirahat!"
                return@update state.copy(
                    selectedZone = OfficeZone.SEMUA,
                    selectedFloor = 2,
                    awakeSlotIds = updatedAwake,
                    characterActivities = updatedActivities,
                    activeFocusActivity = activity,
                    activeBubbles = state.activeBubbles - setOfNotNull(n1.id, n2?.id),
                    wakingToast = toast,
                    cameraCommand = CameraCommand(
                        seq = ++commandSeq,
                        centerX = 3.8f,
                        centerY = 8.9f,
                        zoom = 1.48f,
                        reset = false,
                    ),
                )
            }

            val p1 = awake[speakerCursor % awake.size]
            val p2 = if (awake.size > 1) awake[(speakerCursor + 1) % awake.size] else null
            speakerCursor += 2

            updatedActivities[p1.id] = activity
            if (p2 != null && activity != CharacterActivity.TOILET) updatedActivities[p2.id] = activity

            val (zone, line1, line2, toast) = when (activity) {
                CharacterActivity.BILLIARD -> Quad(
                    OfficeZone.CHILL,
                    "Ayo tanding billiard! Bola 8 masuk dulu!",
                    "Siap, aku break dulu ya!",
                    "${p1.name}${if (p2 != null) " & ${p2.name}" else ""} lagi main Billiard di Chill Room!",
                )
                CharacterActivity.COFFEE -> Quad(
                    OfficeZone.KAFE,
                    "Bikin es kopi susu dulu biar melek!",
                    "Aku pesan cappuccino ya!",
                    "${p1.name}${if (p2 != null) " & ${p2.name}" else ""} lagi bikin kopi di Kafe Lounge!",
                )
                CharacterActivity.SWIMMING -> Quad(
                    OfficeZone.KOLAM,
                    "Seger banget berenang di kolam!",
                    "Lomba nyebur yuk!",
                    "${p1.name}${if (p2 != null) " & ${p2.name}" else ""} lagi berenang di Kolam!",
                )
                CharacterActivity.TOILET -> Quad(
                    OfficeZone.TOILET,
                    "Keburu pipis! Ke kamar mandi dulu ya!",
                    "Jangan lupa cuci tangan habis dari toilet!",
                    "${p1.name} lagi menuju Kamar Mandi untuk pipis & cuci tangan!",
                )
                CharacterActivity.CHATTING -> {
                    val headline = state.currentHeadline
                    val topic = if (headline != null) "Eh udah denger? ${headline.title}" else "Eh sini merapat, ada gosip kantor seru nih!"
                    Quad(
                        OfficeZone.LOBBY,
                        topic,
                        "Seriusan tuh?! Cerita lengkapnya dong!",
                        "${p1.name}${if (p2 != null) " & ${p2.name}" else ""} lagi ngobrol & gosip seru bareng!",
                    )
                }
                else -> Quad(
                    OfficeZone.COMMAND,
                    "Kembali fokus kerja dulu guys!",
                    "Gas selesain tugas!",
                    "${p1.name} kembali beraktivitas.",
                )
            }

            val updatedBubbles = state.activeBubbles.toMutableMap()
            updatedBubbles[p1.id] = CharacterBubble(
                slotId = p1.id,
                text = line1,
                tag = if (activity == CharacterActivity.CHATTING) "GOSIP" else activity.name,
                kind = if (activity == CharacterActivity.CHATTING) BubbleKind.GOSSIP else BubbleKind.OFFICE,
                shownAtMs = now,
                durationMs = 6_600L,
            )
            if (p2 != null && activity != CharacterActivity.TOILET) {
                updatedBubbles[p2.id] = CharacterBubble(
                    slotId = p2.id,
                    text = line2,
                    tag = "BALAS",
                    kind = BubbleKind.REPLY,
                    shownAtMs = now + 320L,
                    durationMs = 6_000L,
                )
            }

            state.copy(
                selectedZone = zone,
                selectedFloor = zone.floor,
                characterActivities = updatedActivities,
                activeFocusActivity = activity,
                activeBubbles = updatedBubbles,
                activeBubbleSlotId = p1.id,
                wakingToast = toast,
                cameraCommand = CameraCommand(
                    seq = ++commandSeq,
                    centerX = zone.focusCenterX,
                    centerY = zone.focusCenterY,
                    zoom = zone.focusZoom,
                    reset = false,
                ),
            )
        }
        scheduleToastClear()
    }

    private data class Quad(val zone: OfficeZone, val line1: String, val line2: String, val toast: String)

    fun triggerGossipBurst() {
        val state = _uiState.value
        val nextHeadline = state.headlines.getOrNull(state.activeHeadlineIndex % state.headlines.size.coerceAtLeast(1))
        triggerActivity(CharacterActivity.CHATTING)
        if (nextHeadline != null) {
            broadcastHeadline(nextHeadline)
            _uiState.update { it.copy(activeHeadlineIndex = (it.activeHeadlineIndex + 1) % it.headlines.size) }
        }
    }

    fun resetCamera() {
        _uiState.update {
            it.copy(
                selectedZone = OfficeZone.SEMUA,
                selectedFloor = 0,
                cameraYawDeg = 0f,
                activeFocusActivity = null,
                cameraCommand = CameraCommand(
                    seq = ++commandSeq,
                    centerX = 0f,
                    centerY = 0f,
                    zoom = 1.0f,
                    reset = true,
                ),
            )
        }
    }

    fun toggleNewsPanel(expanded: Boolean? = null) {
        var shouldRefresh = false
        _uiState.update { state ->
            val next = expanded ?: !state.newsPanelExpanded
            if (next && (state.headlines.isEmpty() || NewsRepository.isCacheStale(getApplication()))) {
                shouldRefresh = true
            }
            state.copy(
                newsPanelExpanded = next,
                newsPopupKey = if (next) state.newsPopupKey + 1L else state.newsPopupKey,
            )
        }
        if (shouldRefresh) {
            refreshNews()
        }
    }

    fun refreshNewsIfStale() {
        val state = _uiState.value
        if (state.headlines.isEmpty() || NewsRepository.isCacheStale(getApplication())) {
            refreshNews()
        }
    }

    fun refreshNewsIfStale24h() = refreshNewsIfStale()

    fun showSlotNewsBubble(slotId: Int) {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val slot = state.slots.firstOrNull { it.id == slotId } ?: return@update state
            val bubble = buildBubbleFor(slot, state, state.activeHeadlineIndex, now)
            state.copy(
                activeBubbles = state.activeBubbles + (slotId to bubble),
                activeBubbleSlotId = slotId,
                selectedSlotId = slotId,
            )
        }
    }

    fun refreshNews(manual: Boolean = true) {
        if (_uiState.value.isRefreshingNews) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingNews = true) }
            val res = NewsRepository.refreshWithStatus(getApplication())
            val updatedAt = NewsRepository.lastUpdatedAtMs(getApplication())
            _uiState.update {
                it.copy(
                    headlines = res.headlines,
                    isRefreshingNews = false,
                    lastNewsUpdatedAtMs = updatedAt,
                    activeHeadlineIndex = 0,
                    wakingToast = if (manual) {
                        if (res.updatedFromNetwork) {
                            "Berita diperbarui (${res.headlines.size} tajuk terbaru)"
                        } else {
                            "Gagal mengambil berita baru, cek internet."
                        }
                    } else {
                        it.wakingToast
                    },
                )
            }
            if (manual) scheduleToastClear()
            if (res.headlines.isNotEmpty()) {
                emitNextBubbleBatch(initialSeed = true)
            }
        }
    }

    fun openSlotEditor(slot: AccountSlot) {
        _uiState.update { it.copy(editingSlot = slot, selectedSlotId = slot.id) }
    }

    fun dismissSlotEditor() {
        _uiState.update { it.copy(editingSlot = null) }
    }

    fun saveSlot(updated: AccountSlot) {
        SlotPrefsRepository.saveSlot(getApplication(), updated)
        _uiState.update {
            it.copy(
                slots = SlotPrefsRepository.loadAll(getApplication()),
                editingSlot = null,
            )
        }
    }

    fun toggleFavorite(slot: AccountSlot) {
        val nextFav = !slot.isFavorite
        SlotPrefsRepository.setFavorite(getApplication(), slot.id, nextFav)
        _uiState.update {
            it.copy(slots = SlotPrefsRepository.loadAll(getApplication()))
        }
    }

    fun resetAllSlots() {
        SlotPrefsRepository.resetAll(getApplication())
        _uiState.update {
            it.copy(
                slots = SlotPrefsRepository.loadAll(getApplication()),
                editingSlot = null,
                showManageSheet = false,
            )
        }
    }

    fun setShowAbout(show: Boolean) {
        _uiState.update { it.copy(showAboutDialog = show) }
    }

    fun setShowManageSheet(show: Boolean) {
        _uiState.update { it.copy(showManageSheet = show) }
    }

    fun openChatDialog(slotId: Int? = null) {
        _uiState.update { state ->
            val targetId = slotId ?: state.activeChatSlotId.takeIf { id -> state.slots.any { it.id == id } }
                ?: state.slots.firstOrNull()?.id ?: 1
            state.copy(
                showChatDialog = true,
                activeChatSlotId = targetId,
                selectedSlotId = targetId,
            )
        }
    }

    fun dismissChatDialog() {
        _uiState.update { it.copy(showChatDialog = false) }
    }

    fun selectChatSlot(slotId: Int) {
        _uiState.update { it.copy(activeChatSlotId = slotId, selectedSlotId = slotId) }
    }

    fun linkMuseAi(slotId: Int, handle: String, optionalUrl: String? = null) {
        val cleanHandle = handle.trim()
        if (cleanHandle.isEmpty()) return
        val app = getApplication<Application>()
        SlotPrefsRepository.setMuseAiLink(app, slotId, linked = true, handle = cleanHandle, optionalUrl = optionalUrl)
        val refreshed = SlotPrefsRepository.loadAll(app)
        val slotName = refreshed.firstOrNull { it.id == slotId }?.name ?: SlotPrefsRepository.defaultNameFor(slotId)
        _uiState.update {
            it.copy(
                slots = refreshed,
                wakingToast = "$slotName berhasil terhubung ke akun Muse AI ($cleanHandle)!",
            )
        }
        scheduleToastClear()
    }

    fun unlinkMuseAi(slotId: Int) {
        val app = getApplication<Application>()
        SlotPrefsRepository.setMuseAiLink(app, slotId, linked = false, handle = "")
        val refreshed = SlotPrefsRepository.loadAll(app)
        val slotName = refreshed.firstOrNull { it.id == slotId }?.name ?: SlotPrefsRepository.defaultNameFor(slotId)
        _uiState.update {
            it.copy(
                slots = refreshed,
                wakingToast = "Koneksi Muse AI $slotName diputuskan.",
            )
        }
        scheduleToastClear()
    }

    fun clearChat(slotId: Int) {
        ChatPrefsRepository.clearMessages(getApplication(), slotId)
        _uiState.update {
            it.copy(
                chatMessagesBySlot = it.chatMessagesBySlot - slotId,
                streamingChatTextBySlot = it.streamingChatTextBySlot - slotId,
            )
        }
    }

    fun recordOutgoingMusePrompt(slot: AccountSlot, rawText: String) {
        val userText = rawText.trim()
        if (userText.isEmpty()) return
        val now = System.currentTimeMillis()
        val timeText = _uiState.value.clockText
        val priorHistory = _uiState.value.chatMessagesBySlot[slot.id].orEmpty()
        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            slotId = slot.id,
            isFromUser = true,
            text = userText,
            timestampText = timeText,
            timestampMs = now,
        )
        val updatedWithUser = priorHistory + userMsg
        ChatPrefsRepository.saveMessages(getApplication(), slot.id, updatedWithUser)
        _uiState.update { state ->
            state.copy(
                chatMessagesBySlot = state.chatMessagesBySlot + (slot.id to updatedWithUser),
                streamingChatTextBySlot = state.streamingChatTextBySlot - slot.id,
                sendingChatSlotId = null,
            )
        }
    }

    fun sendChatMessage(slot: AccountSlot, rawText: String) {
        recordOutgoingMusePrompt(slot, rawText)
    }

    private fun appendChatError(slotId: Int, errorText: String) {
        val errMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            slotId = slotId,
            isFromUser = false,
            text = errorText,
            timestampText = _uiState.value.clockText,
            timestampMs = System.currentTimeMillis(),
            isError = true,
        )
        _uiState.update { state ->
            val nextList = state.chatMessagesBySlot[slotId].orEmpty() + errMsg
            state.copy(
                chatMessagesBySlot = state.chatMessagesBySlot + (slotId to nextList),
                streamingChatTextBySlot = state.streamingChatTextBySlot - slotId,
                sendingChatSlotId = null,
            )
        }
    }

    fun reloadSlots() {
        _uiState.update { it.copy(slots = SlotPrefsRepository.loadAll(getApplication())) }
    }

    fun openScreen(screen: AppScreen) {
        val vpn = NetworkProxyRepository.isDeviceVpnActive(getApplication())
        _uiState.update { it.copy(activeScreen = screen, isVpnConnected = vpn) }
    }

    fun reloadNetworkState() {
        val app = getApplication<Application>()
        _uiState.update {
            it.copy(
                networkConfig = NetworkProxyRepository.load(app),
                isVpnConnected = NetworkProxyRepository.isDeviceVpnActive(app),
            )
        }
    }

    fun saveNetworkConfig(config: NetworkProxyConfig) {
        if (config.proxyEnabled && config.selectedRegion != RegionProfile.DEFAULT) {
            val validationErr = NetworkProxyRepository.validateHostAndPort(
                config.activeProxyProfile.cleanHost,
                config.activeProxyProfile.portText,
            )
            if (validationErr != null) {
                _uiState.update { it.copy(networkToast = validationErr, wakingToast = validationErr) }
                scheduleToastClear()
                viewModelScope.launch {
                    delay(2_800L)
                    _uiState.update { it.copy(networkToast = null) }
                }
                return
            }
        }
        val app = getApplication<Application>()
        NetworkProxyRepository.save(app, config)
        val reloaded = NetworkProxyRepository.load(app)
        val msg = when {
            reloaded.isProxyActive -> "Proxy ${reloaded.selectedRegion.badgeCode} & Lock TZ disimpan untuk 10 akun!"
            reloaded.isTimeZoneLockActive -> "Lock TZ (${reloaded.activeTimeZoneId}) aktif di semua slot Muse AI!"
            else -> "Pengaturan jaringan direset ke Default."
        }
        _uiState.update { it.copy(networkConfig = reloaded, networkToast = msg, wakingToast = msg) }
        scheduleToastClear()
        viewModelScope.launch {
            delay(2_800L)
            _uiState.update { it.copy(networkToast = null) }
        }
    }

    fun checkCurrentIp() {
        if (_uiState.value.isCheckingIp) return
        val app = getApplication<Application>()
        val vpn = NetworkProxyRepository.isDeviceVpnActive(app)
        val currentCfg = _uiState.value.networkConfig
        val activeProxy = if (currentCfg.isProxyActive) currentCfg.activeProxyProfile else null
        _uiState.update { it.copy(isCheckingIp = true, isVpnConnected = vpn) }
        viewModelScope.launch {
            val res = NetworkProxyRepository.checkPublicIp(activeProxy)
            _uiState.update {
                it.copy(
                    isCheckingIp = false,
                    ipCheckResult = res,
                    isVpnConnected = NetworkProxyRepository.isDeviceVpnActive(app),
                )
            }
        }
    }

    fun testProxyProfile(profile: ProxyServerProfile) {
        if (_uiState.value.isTestingProxy) return
        val validationErr = NetworkProxyRepository.validateHostAndPort(profile.cleanHost, profile.portText)
        if (validationErr != null) {
            _uiState.update {
                it.copy(proxyTestResult = IpCheckResult(isSuccess = false, errorMessage = validationErr))
            }
            return
        }
        _uiState.update { it.copy(isTestingProxy = true, proxyTestResult = null) }
        viewModelScope.launch {
            val res = NetworkProxyRepository.checkPublicIp(profile)
            _uiState.update { it.copy(isTestingProxy = false, proxyTestResult = res) }
        }
    }

    fun autoConnectCountry(countryCode: String) {
        if (_uiState.value.isAutoScanningProxy) return
        val cc = if (countryCode.equals("SG", ignoreCase = true)) "SG" else "JP"
        _uiState.update {
            it.copy(
                isAutoScanningProxy = true,
                autoScanCountry = cc,
                autoScanStatus = "Mencari server ${if (cc == "SG") "Singapura" else "Jepang"} tercepat...",
                autoScanError = "",
            )
        }
        viewModelScope.launch {
            val scan = NetworkProxyRepository.fetchAndVerifyBestProxy(
                targetCountry = cc,
                onProgress = { msg ->
                    _uiState.update { it.copy(autoScanStatus = msg) }
                },
            )
            val best = scan.bestNode
            if (best == null) {
                _uiState.update {
                    it.copy(
                        isAutoScanningProxy = false,
                        autoScanStatus = "",
                        autoScanError = scan.errorMessage,
                        verifiedProxyNodes = emptyList(),
                    )
                }
            } else {
                NetworkProxyRepository.saveVerifiedNodes(getApplication(), scan.verifiedNodes)
                _uiState.update {
                    it.copy(
                        isAutoScanningProxy = false,
                        autoScanStatus = "",
                        autoScanError = "",
                        verifiedProxyNodes = scan.verifiedNodes,
                    )
                }
                applyVerifiedNode(best)
            }
        }
    }

    fun applyVerifiedNode(node: PublicProxyCandidate) {
        val app = getApplication<Application>()
        val current = _uiState.value.networkConfig
        val targetRegion = NetworkProxyRepository.regionForVerifiedNode(node.countryCode, node.verifiedTimeZone)
        val serverProfile = node.toServerProfile(targetRegion.key)
        val updatedProfiles = current.profiles.toMutableMap().apply {
            put(targetRegion.key, serverProfile)
        }
        val nextConfig = current.copy(
            selectedRegion = targetRegion,
            lockTimeZone = true,
            spoofLocale = true,
            spoofGeolocation = true,
            proxyEnabled = true,
            isAutoProxyActive = true,
            lastAutoNodeLabel = node.label,
            profiles = updatedProfiles,
            customTimeZoneId = node.verifiedTimeZone.ifBlank { current.customTimeZoneId },
        )
        NetworkProxyRepository.save(app, nextConfig)
        val reloaded = NetworkProxyRepository.load(app)
        val ipRes = IpCheckResult(
            isSuccess = true,
            ip = node.verifiedIp.ifBlank { node.host },
            country = when (node.countryCode.uppercase(Locale.US)) {
                "SG" -> "Singapore"
                "JP" -> "Japan"
                else -> node.countryCode
            },
            countryCode = node.countryCode,
            city = node.verifiedCity,
            timeZone = node.verifiedTimeZone.ifBlank { targetRegion.defaultTimeZoneId },
            isp = node.isp,
            latencyMs = node.latencyMs,
            jitterMs = node.jitterMs,
            usedProxy = true,
            museReachable = node.museVerified,
            googleReachable = node.museVerified,
        )
        val msg = "Terhubung ke ${targetRegion.label} (${node.latencyMs} ms) • Siap Muse AI!"
        _uiState.update {
            it.copy(
                networkConfig = reloaded,
                ipCheckResult = ipRes,
                proxyTestResult = ipRes,
                networkToast = msg,
                wakingToast = msg,
            )
        }
        scheduleToastClear()
        viewModelScope.launch {
            delay(3_200L)
            _uiState.update { it.copy(networkToast = null) }
        }
    }

    fun disconnectProxy() {
        val app = getApplication<Application>()
        val current = _uiState.value.networkConfig
        val next = current.copy(
            proxyEnabled = false,
            isAutoProxyActive = false,
            lastAutoNodeLabel = "",
        )
        NetworkProxyRepository.save(app, next)
        val reloaded = NetworkProxyRepository.load(app)
        val msg = "Proxy dimatikan. Koneksi kembali langsung (Direct)."
        _uiState.update {
            it.copy(
                networkConfig = reloaded,
                networkToast = msg,
                wakingToast = msg,
            )
        }
        scheduleToastClear()
        viewModelScope.launch {
            delay(2_600L)
            _uiState.update { it.copy(networkToast = null) }
        }
    }

    fun clearGeoCaches() {
        val app = getApplication<Application>()
        val current = _uiState.value.networkConfig
        val next = current.copy(geoCacheClearEpoch = current.geoCacheClearEpoch + 1L)
        NetworkProxyRepository.save(app, next)
        val reloaded = NetworkProxyRepository.load(app)
        val msg = "Cache & cookie lokasi Muse AI direset untuk semua 10 akun."
        _uiState.update {
            it.copy(
                networkConfig = reloaded,
                networkToast = msg,
                wakingToast = msg,
            )
        }
        scheduleToastClear()
        viewModelScope.launch {
            delay(2_800L)
            _uiState.update { it.copy(networkToast = null) }
        }
    }

    // --- Lofi Music Player Controls ---

    fun setShowLofiDialog(show: Boolean) {
        _uiState.update { it.copy(showLofiDialog = show) }
    }

    fun toggleLofiPlayPause() {
        val state = _uiState.value
        if (state.isLofiPlaying) {
            lofiEngine.pause()
            _uiState.update { it.copy(isLofiPlaying = false, isLofiBuffering = false) }
        } else {
            val track = state.activeLofiTrack
            consecutiveYtErrors = 0
            lofiEngine.syncState(
                playing = true,
                volume = state.lofiVolume,
                rainEnabled = state.lofiRainEnabled,
                vinylEnabled = state.lofiVinylEnabled,
            )
            _uiState.update {
                it.copy(
                    isLofiPlaying = true,
                    isLofiBuffering = true,
                    lofiErrorMessage = null,
                    lofiDurationSec = if (track.isLive) 0 else track.durationSec,
                    wakingToast = "YouTube Lofi: ${track.title}",
                )
            }
            scheduleToastClear()
        }
    }

    fun selectLofiTrack(track: LofiTrack, autoPlay: Boolean = true, fromErrorSkip: Boolean = false) {
        val state = _uiState.value
        val shouldPlay = autoPlay || state.isLofiPlaying
        if (!fromErrorSkip) {
            consecutiveYtErrors = 0
        }
        lofiEngine.syncState(
            playing = shouldPlay,
            volume = state.lofiVolume,
            rainEnabled = state.lofiRainEnabled,
            vinylEnabled = state.lofiVinylEnabled,
        )
        _uiState.update {
            it.copy(
                activeLofiTrackId = track.id,
                isLofiPlaying = shouldPlay,
                isLofiBuffering = shouldPlay,
                lofiErrorMessage = if (fromErrorSkip) it.lofiErrorMessage else null,
                lofiPositionSec = 0,
                lofiDurationSec = if (track.isLive) 0 else track.durationSec,
                wakingToast = if (shouldPlay) "Memutar: ${track.artist} — ${track.title}" else null,
            )
        }
        persistLofiPrefs()
        if (shouldPlay) scheduleToastClear()
    }

    fun nextLofiTrack(fromErrorSkip: Boolean = false) {
        val state = _uiState.value
        val list = state.lofiTracks
        if (list.isEmpty()) return
        val curIdx = list.indexOfFirst { it.id == state.activeLofiTrackId }.coerceAtLeast(0)
        val nextTrack = if (state.lofiShuffle && list.size > 1) {
            val others = list.filter { it.id != state.activeLofiTrackId }
            others.random()
        } else {
            list[(curIdx + 1) % list.size]
        }
        selectLofiTrack(nextTrack, autoPlay = true, fromErrorSkip = fromErrorSkip)
    }

    fun prevLofiTrack() {
        val state = _uiState.value
        val list = state.lofiTracks
        if (list.isEmpty()) return
        val curIdx = list.indexOfFirst { it.id == state.activeLofiTrackId }.coerceAtLeast(0)
        val prevTrack = list[(curIdx - 1 + list.size) % list.size]
        selectLofiTrack(prevTrack, autoPlay = true)
    }

    fun toggleLofiShuffle() {
        _uiState.update { it.copy(lofiShuffle = !it.lofiShuffle) }
        persistLofiPrefs()
    }

    fun toggleLofiRepeatOne() {
        _uiState.update { it.copy(lofiRepeatOne = !it.lofiRepeatOne) }
        persistLofiPrefs()
    }

    fun setLofiVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        _uiState.update { it.copy(lofiVolume = clamped) }
        val state = _uiState.value
        lofiEngine.syncState(state.isLofiPlaying, clamped, state.lofiRainEnabled, state.lofiVinylEnabled)
        persistLofiPrefs()
    }

    fun toggleLofiRain() {
        val next = !_uiState.value.lofiRainEnabled
        _uiState.update { it.copy(lofiRainEnabled = next) }
        val state = _uiState.value
        lofiEngine.syncState(state.isLofiPlaying, state.lofiVolume, next, state.lofiVinylEnabled)
        persistLofiPrefs()
    }

    fun toggleLofiVinyl() {
        val next = !_uiState.value.lofiVinylEnabled
        _uiState.update { it.copy(lofiVinylEnabled = next) }
        val state = _uiState.value
        lofiEngine.syncState(state.isLofiPlaying, state.lofiVolume, state.lofiRainEnabled, next)
        persistLofiPrefs()
    }

    fun cycleLofiSleepTimer() {
        val options = listOf(0, 15, 30, 60)
        val cur = _uiState.value.lofiSleepMinutes
        val next = options[(options.indexOf(cur) + 1) % options.size]
        lofiSleepJob?.cancel()
        if (next > 0) {
            lofiSleepJob = viewModelScope.launch {
                delay(next * 60_000L)
                lofiEngine.pause()
                _uiState.update {
                    it.copy(
                        isLofiPlaying = false,
                        isLofiBuffering = false,
                        lofiSleepMinutes = 0,
                        wakingToast = "Timer tidur selesai • musik Lofi dijeda.",
                    )
                }
                scheduleToastClear()
            }
        }
        _uiState.update {
            it.copy(
                lofiSleepMinutes = next,
                wakingToast = if (next == 0) "Timer tidur Lofi dimatikan" else "Timer tidur Lofi: $next menit",
            )
        }
        scheduleToastClear()
    }

    fun onYouTubeStateChanged(isPlaying: Boolean, isBuffering: Boolean) {
        if (isPlaying && !isBuffering) {
            consecutiveYtErrors = 0
        }
        _uiState.update { state ->
            state.copy(
                isLofiBuffering = if (state.isLofiPlaying) isBuffering else false,
                lofiErrorMessage = if (isPlaying && !isBuffering) null else state.lofiErrorMessage,
            )
        }
    }

    fun onYouTubeProgress(posSec: Int, durSec: Int) {
        _uiState.update { state ->
            if (state.activeLofiTrack.isLive) {
                state.copy(lofiPositionSec = posSec, lofiDurationSec = 0)
            } else {
                state.copy(
                    lofiPositionSec = posSec,
                    lofiDurationSec = if (durSec > 0) durSec else state.activeLofiTrack.durationSec,
                )
            }
        }
    }

    fun onYouTubeError(code: Int, message: String) {
        val state = _uiState.value
        _uiState.update {
            it.copy(
                isLofiBuffering = false,
                lofiErrorMessage = message,
            )
        }
        // Auto-skip embed-restricted videos up to 3 times if playing
        if (state.isLofiPlaying && (code == 101 || code == 150 || code == 153 || code == 100) && consecutiveYtErrors < 3) {
            consecutiveYtErrors++
            viewModelScope.launch {
                delay(900L)
                if (_uiState.value.isLofiPlaying) {
                    nextLofiTrack(fromErrorSkip = true)
                }
            }
        } else if (code == -1) {
            lofiEngine.pause()
            _uiState.update { it.copy(isLofiPlaying = false) }
        }
    }

    fun handleLofiTrackCompleted() {
        val state = _uiState.value
        if (!state.isLofiPlaying) return
        if (state.lofiRepeatOne) {
            _uiState.update { it.copy(lofiPositionSec = 0, lofiReplayToken = it.lofiReplayToken + 1L) }
        } else {
            nextLofiTrack()
        }
    }

    private fun persistLofiPrefs() {
        val state = _uiState.value
        LofiPrefsRepository.save(
            getApplication(),
            LofiPrefsSnapshot(
                trackId = state.activeLofiTrackId,
                volume = state.lofiVolume,
                rainEnabled = state.lofiRainEnabled,
                vinylEnabled = state.lofiVinylEnabled,
                shuffle = state.lofiShuffle,
                repeatOne = state.lofiRepeatOne,
            ),
        )
    }

    override fun onCleared() {
        lofiSleepJob?.cancel()
        lofiEngine.stopAndRelease()
        super.onCleared()
    }
}
