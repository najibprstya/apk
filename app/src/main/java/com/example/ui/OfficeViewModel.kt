package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountSlot
import com.example.data.LightingMode
import com.example.data.NewsHeadline
import com.example.data.NewsRepository
import com.example.data.OfficeZone
import com.example.data.ResolvedPhase
import com.example.data.SlotPrefsRepository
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
    val clockText: String = "--.--",
    val clockPhase: ResolvedPhase = ResolvedPhase.SIANG,
    val wibHourFloat: Float = 12f,
    val awakeSlotIds: Set<Int> = emptySet(),
    val wakingToast: String? = null,
    val headlines: List<NewsHeadline> = emptyList(),
    val isRefreshingNews: Boolean = false,
    val activeHeadlineIndex: Int = 0,
    val activeBubbleSlotId: Int? = null,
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
                lightingMode = LightingMode.AUTO, // Live sync with real Asia/Jakarta (WIB) time
            )
        }
        startClockTicker()
        refreshNews()
        startBubbleCycle()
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

    private fun startBubbleCycle() {
        viewModelScope.launch {
            while (true) {
                delay(7_500L)
                _uiState.update { state ->
                    if (state.headlines.isEmpty() || state.slots.isEmpty()) {
                        state.copy(activeBubbleSlotId = null)
                    } else {
                        val awakeFiltered = state.slots.filter { state.matchesFilter(it) && !state.isSlotSleeping(it.id) }
                        if (awakeFiltered.isEmpty()) {
                            // Everyone is fast asleep — keep the office quiet and peaceful!
                            state.copy(activeBubbleSlotId = null)
                        } else {
                            val nextIdx = (state.activeHeadlineIndex + 1) % state.headlines.size
                            val slot = awakeFiltered[nextIdx % awakeFiltered.size]
                            state.copy(
                                activeHeadlineIndex = nextIdx,
                                activeBubbleSlotId = slot.id,
                            )
                        }
                    }
                }
            }
        }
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
            // Entering night puts characters to sleep naturally
            val nextAwake = if (!state.isNight && nextIsNight) emptySet() else state.awakeSlotIds
            state.copy(
                lightingMode = next,
                awakeSlotIds = nextAwake,
                activeBubbleSlotId = if (nextIsNight && nextAwake.isEmpty()) null else state.activeBubbleSlotId,
            )
        }
    }

    fun wakeSlot(slot: AccountSlot) {
        _uiState.update { state ->
            state.copy(
                awakeSlotIds = state.awakeSlotIds + slot.id,
                selectedSlotId = slot.id,
                wakingToast = "${slot.name} sudah bangun! Ketuk lagi untuk membuka akun.",
            )
        }
        scheduleToastClear()
    }

    fun sleepSlot(slot: AccountSlot) {
        _uiState.update { state ->
            state.copy(
                awakeSlotIds = state.awakeSlotIds - slot.id,
                activeBubbleSlotId = if (state.activeBubbleSlotId == slot.id) null else state.activeBubbleSlotId,
                wakingToast = "${slot.name} kembali tidur.",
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
        scheduleToastClear()
    }

    fun sleepAllSlots() {
        _uiState.update { state ->
            state.copy(
                awakeSlotIds = emptySet(),
                activeBubbleSlotId = null,
                wakingToast = "Semua karakter beristirahat.",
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
        _uiState.update {
            it.copy(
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
                    activeBubbleSlotId = if (fresh.isNotEmpty()) it.slots.firstOrNull()?.id else null,
                )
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
