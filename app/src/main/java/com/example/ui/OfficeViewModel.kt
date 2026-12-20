package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountSlot
import com.example.data.BubbleKind
import com.example.data.CharacterBubble
import com.example.data.LightingMode
import com.example.data.NewsHeadline
import com.example.data.NewsRepository
import com.example.data.OfficeZone
import com.example.data.ResolvedPhase
import com.example.data.SlotPrefsRepository
import com.example.data.WeatherMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class CameraCommand(
    val seq: Long,
    val centerX: Float,
    val centerY: Float,
    val zoom: Float,
    val zoomDelta: Float = 0f,
    val reset: Boolean = false,
)

data class OfficeUiState(
    val slots: List<AccountSlot> = emptyList(),
    val selectedZone: OfficeZone = OfficeZone.SEMUA,
    val selectedFloor: Int = 0, // 0 = All, 1 = L1, 2 = L2, 3 = L3
    val searchQuery: String = "",
    val favoritesOnly: Boolean = false,
    val lightingMode: LightingMode = LightingMode.AUTO,
    val weatherMode: WeatherMode = WeatherMode.CERAH,
    val clockText: String = "--.--",
    val clockPhase: ResolvedPhase = ResolvedPhase.SIANG,
    val wibHourFloat: Float = 12f,
    val awakeSlotIds: Set<Int> = emptySet(),
    val wakingToast: String? = null,
    val headlines: List<NewsHeadline> = emptyList(),
    val isRefreshingNews: Boolean = false,
    val activeHeadlineIndex: Int = 0,
    val activeBubbleSlotId: Int? = null,
    val activeBubbles: Map<Int, CharacterBubble> = emptyMap(),
    val newsPanelExpanded: Boolean = false,
    val editingSlot: AccountSlot? = null,
    val showAboutDialog: Boolean = false,
    val showManageSheet: Boolean = false,
    val selectedSlotId: Int? = null,
    val cameraCommand: CameraCommand? = null,
) {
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

    fun isSlotSleeping(slotId: Int): Boolean = isNight && slotId !in awakeSlotIds

    val sleepingCount: Int
        get() = if (!isNight) 0 else slots.count { it.id !in awakeSlotIds }

    val currentHeadline: NewsHeadline?
        get() = headlines.getOrNull(activeHeadlineIndex % headlines.size.coerceAtLeast(1))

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

    private var commandSeq = 1L
    private var speakerCursor = 0
    private var chatterTick = 0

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
        val (clockText, phase, hf) = currentWibClock()
        _uiState.update {
            it.copy(
                slots = loadedSlots,
                headlines = cachedNews,
                clockText = clockText,
                clockPhase = phase,
                wibHourFloat = hf,
                lightingMode = LightingMode.AUTO,
            )
        }
        startClockTicker()
        refreshNews()
        startBubbleCycle()
        startPeriodicNewsRefresh()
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
                refreshNews()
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

    private fun emitNextBubbleBatch(initialSeed: Boolean) {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val awake = state.slots.filter { state.matchesFilter(it) && !state.isSlotSleeping(it.id) }
            if (awake.isEmpty()) {
                return@update state.copy(activeBubbles = emptyMap(), activeBubbleSlotId = null)
            }

            // Prune expired bubbles and any slot that went to sleep
            val kept = state.activeBubbles.filterValues { bubble ->
                (now - bubble.shownAtMs) < bubble.durationMs &&
                    awake.any { it.id == bubble.slotId }
            }.toMutableMap()

            val toAddCount = if (initialSeed) awake.size.coerceAtMost(3) else 1
            var headlineIdx = state.activeHeadlineIndex
            var latestSlotId = state.activeBubbleSlotId

            repeat(toAddCount) {
                val maxActive = if (awake.size >= 3) 3 else awake.size
                if (kept.size >= maxActive) {
                    val oldestKey = kept.minByOrNull { it.value.shownAtMs }?.key
                    if (oldestKey != null) kept.remove(oldestKey)
                }

                // Prefer characters who aren't currently speaking so EVERY character gets a turn!
                val available = awake.filter { it.id !in kept.keys }
                val speaker = if (available.isNotEmpty()) {
                    available[speakerCursor % available.size]
                } else {
                    awake[speakerCursor % awake.size]
                }
                speakerCursor++
                chatterTick++

                val bubble = buildBubbleFor(
                    slot = speaker,
                    state = state,
                    headlineIdx = headlineIdx,
                    now = now,
                )
                if (bubble.kind == BubbleKind.GOSSIP && state.headlines.isNotEmpty()) {
                    headlineIdx = (headlineIdx + 1) % state.headlines.size
                }
                kept[speaker.id] = bubble
                latestSlotId = speaker.id
            }

            state.copy(
                activeBubbles = kept,
                activeBubbleSlotId = latestSlotId,
                activeHeadlineIndex = headlineIdx,
            )
        }
    }

    private fun buildBubbleFor(
        slot: AccountSlot,
        state: OfficeUiState,
        headlineIdx: Int,
        now: Long,
    ): CharacterBubble {
        val hasNews = state.headlines.isNotEmpty()
        val roll = chatterTick % 5

        // ~60% viral news gossip, ~20% playful coworker reply, ~20% live weather/time/office banter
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

            val bubbles = mutableMapOf<Int, CharacterBubble>()
            bubbles[announcer.id] = CharacterBubble(
                slotId = announcer.id,
                text = "Eh guys, baca nih! ${headline.title}",
                tag = headline.source,
                kind = BubbleKind.GOSSIP,
                shownAtMs = now,
                durationMs = 8_200L,
            )
            if (reactor != null) {
                bubbles[reactor.id] = CharacterBubble(
                    slotId = reactor.id,
                    text = "Wah seriusan tuh?! Rame banget!",
                    tag = "BALAS",
                    kind = BubbleKind.REPLY,
                    shownAtMs = now + 220L,
                    durationMs = 7_200L,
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

    fun wakeSlot(slot: AccountSlot) {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val updatedBubbles = state.activeBubbles.toMutableMap()
            updatedBubbles[slot.id] = CharacterBubble(
                slotId = slot.id,
                text = "Hoam... ada berita apa nih?",
                tag = "BANGUN",
                kind = BubbleKind.OFFICE,
                shownAtMs = now,
                durationMs = 5_500L,
            )
            state.copy(
                awakeSlotIds = state.awakeSlotIds + slot.id,
                selectedSlotId = slot.id,
                activeBubbles = updatedBubbles,
                activeBubbleSlotId = slot.id,
                wakingToast = "${slot.name} sudah bangun! Ketuk lagi untuk membuka akun.",
            )
        }
        scheduleToastClear()
    }

    fun sleepSlot(slot: AccountSlot) {
        _uiState.update { state ->
            state.copy(
                awakeSlotIds = state.awakeSlotIds - slot.id,
                activeBubbles = state.activeBubbles - slot.id,
                activeBubbleSlotId = if (state.activeBubbleSlotId == slot.id) null else state.activeBubbleSlotId,
                wakingToast = "${slot.name} kembali tidur di Ruang Istirahat.",
            )
        }
        scheduleToastClear()
    }

    fun wakeAllSlots() {
        _uiState.update { state ->
            state.copy(
                awakeSlotIds = state.slots.map { it.id }.toSet(),
                wakingToast = "Semua karakter sudah dibangunkan!",
            )
        }
        emitNextBubbleBatch(initialSeed = true)
        scheduleToastClear()
    }

    fun sleepAllSlots() {
        _uiState.update { state ->
            state.copy(
                awakeSlotIds = emptySet(),
                activeBubbles = emptyMap(),
                activeBubbleSlotId = null,
                wakingToast = "Semua karakter tidur di Ruang Istirahat.",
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

    fun resetCamera() {
        _uiState.update {
            it.copy(
                selectedZone = OfficeZone.SEMUA,
                selectedFloor = 0,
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
        _uiState.update {
            it.copy(newsPanelExpanded = expanded ?: !it.newsPanelExpanded)
        }
    }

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

    fun refreshNews() {
        if (_uiState.value.isRefreshingNews) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingNews = true) }
            val fresh = NewsRepository.refreshFromRss(getApplication())
            _uiState.update {
                it.copy(
                    headlines = fresh,
                    isRefreshingNews = false,
                    activeHeadlineIndex = 0,
                )
            }
            if (fresh.isNotEmpty()) {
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

    fun reloadSlots() {
        _uiState.update { it.copy(slots = SlotPrefsRepository.loadAll(getApplication())) }
    }
}
