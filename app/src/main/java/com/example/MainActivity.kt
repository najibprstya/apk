package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.data.AccountSlot
import com.example.slots.BaseSlotActivity
import com.example.slots.slotActivityClass
import com.example.ui.AppScreen
import com.example.ui.OfficeViewModel
import com.example.ui.dashboard.AboutMusengDialog
import com.example.ui.dashboard.ChatSheetDialog
import com.example.ui.dashboard.LofiPlayerDialog
import com.example.ui.dashboard.ManageAccountsDialog
import com.example.ui.dashboard.NetworkProxyScreen
import com.example.ui.dashboard.OfficeHudScreen
import com.example.ui.dashboard.SlotEditorDialog
import com.example.ui.theme.MusengTheme

class MainActivity : ComponentActivity() {
    private val viewModel: OfficeViewModel by viewModels()
    private var lastChatSlotId: Int = 1

    private val slotActivityLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val data = result.data
            var switchTargetId = -1
            if (data != null) {
                val slotId = data.getIntExtra(BaseSlotActivity.EXTRA_SLOT_ID, -1)
                val linked = data.getBooleanExtra(BaseSlotActivity.EXTRA_MUSE_LINKED, false)
                switchTargetId = data.getIntExtra(BaseSlotActivity.EXTRA_SWITCH_TO_SLOT_ID, -1)
                if (slotId > 0 && linked) {
                    viewModel.linkMuseAi(slotId, "muse.ai", null)
                }
            }
            viewModel.reloadSlots()
            if (switchTargetId in 1..10) {
                val targetSlot = viewModel.uiState.value.slots.find { it.id == switchTargetId }
                if (targetSlot != null) {
                    window.decorView.post { launchSlot(targetSlot, noAnim = true) }
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run before setContent, ViewModels, or any Firebase operations.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.isNight) {
                if (state.isNight) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        ),
                    )
                }
            }

            MusengTheme(darkTheme = state.isNight) {
                if (state.activeScreen == AppScreen.NETWORK) {
                    NetworkProxyScreen(
                        config = state.networkConfig,
                        isNight = state.isNight,
                        isVpnConnected = state.isVpnConnected,
                        isCheckingIp = state.isCheckingIp,
                        ipResult = state.ipCheckResult,
                        isTestingProxy = state.isTestingProxy,
                        proxyTestResult = state.proxyTestResult,
                        isAutoScanning = state.isAutoScanningProxy,
                        autoScanCountry = state.autoScanCountry,
                        autoScanStatus = state.autoScanStatus,
                        autoScanError = state.autoScanError,
                        verifiedNodes = state.verifiedProxyNodes,
                        toastMessage = state.networkToast,
                        onBackToLobby = { viewModel.openScreen(AppScreen.LOBBY) },
                        onSaveConfig = { cfg -> viewModel.saveNetworkConfig(cfg) },
                        onCheckCurrentIp = { viewModel.checkCurrentIp() },
                        onTestProxy = { profile -> viewModel.testProxyProfile(profile) },
                        onAutoConnect = { cc -> viewModel.autoConnectCountry(cc) },
                        onSelectVerifiedNode = { node -> viewModel.applyVerifiedNode(node) },
                        onDisconnectProxy = { viewModel.disconnectProxy() },
                        onClearGeoCache = { viewModel.clearGeoCaches() },
                    )
                } else {
                    OfficeHudScreen(
                        state = state,
                        onOpenSlot = { slot ->
                            if (state.isSlotSleeping(slot.id)) {
                                viewModel.wakeSlot(slot)
                            } else {
                                launchSlot(slot)
                            }
                        },
                        onEditSlot = { slot -> viewModel.openSlotEditor(slot) },
                        onSelectZone = { zone -> viewModel.selectZone(zone) },
                        onSelectFloor = { floor -> viewModel.selectFloor(floor) },
                        onSearchChange = { q -> viewModel.setSearchQuery(q) },
                        onFavoritesToggle = { fav -> viewModel.setFavoritesOnly(fav) },
                        onCycleLighting = { viewModel.cycleLightingMode() },
                        onCycleWeather = { viewModel.cycleWeatherMode() },
                        onToggleFps = { viewModel.toggleTargetFps() },
                        onZoomBy = { delta -> viewModel.zoomBy(delta) },
                        onRotateCamera = { deltaDeg -> viewModel.rotateCameraBy(deltaDeg) },
                        onResetCamera = { viewModel.resetCamera() },
                        onTriggerActivity = { activity -> viewModel.triggerActivity(activity) },
                        onTriggerGossip = { viewModel.triggerGossipBurst() },
                        onToggleNews = { viewModel.toggleNewsPanel() },
                        onCloseNews = { viewModel.toggleNewsPanel(false) },
                        onRefreshNews = { viewModel.refreshNews() },
                        onBroadcastHeadline = { viewModel.broadcastHeadline(it) },
                        onOpenAbout = { viewModel.setShowAbout(true) },
                        onOpenManage = { viewModel.setShowManageSheet(true) },
                        onOpenChat = {
                            val preferred = state.slots.find { it.id == lastChatSlotId }
                                ?: state.slots.firstOrNull { it.museAiLinked }
                                ?: state.slots.firstOrNull()
                            if (preferred != null) {
                                launchSlot(preferred)
                            }
                        },
                        onOpenLofi = { viewModel.setShowLofiDialog(true) },
                        onOpenNetwork = { viewModel.openScreen(AppScreen.NETWORK) },
                        onWakeAll = { viewModel.wakeAllSlots() },
                        onSleepAll = { viewModel.sleepAllSlots() },
                    )
                }

                if (state.showManageSheet) {
                    ManageAccountsDialog(
                        slots = state.slots,
                        isSlotSleeping = state::isSlotSleeping,
                        onToggleSleep = { slot ->
                            if (state.isSlotSleeping(slot.id)) {
                                viewModel.wakeSlot(slot)
                            } else {
                                viewModel.sleepSlot(slot)
                            }
                        },
                        onOpenSlot = { slot ->
                            viewModel.setShowManageSheet(false)
                            launchSlot(slot)
                        },
                        onEditSlot = { slot ->
                            viewModel.setShowManageSheet(false)
                            viewModel.openSlotEditor(slot)
                        },
                        onChatSlot = { slot ->
                            viewModel.setShowManageSheet(false)
                            launchSlot(slot)
                        },
                        onToggleFavorite = { slot -> viewModel.toggleFavorite(slot) },
                        onResetDefaults = { viewModel.resetAllSlots() },
                        onDismiss = { viewModel.setShowManageSheet(false) },
                    )
                }

                if (state.showChatDialog) {
                    ChatSheetDialog(
                        slots = state.slots,
                        activeSlotId = state.activeChatSlotId,
                        messagesBySlot = state.chatMessagesBySlot,
                        streamingTextBySlot = state.streamingChatTextBySlot,
                        isSendingSlotId = state.sendingChatSlotId,
                        isNight = state.isNight,
                        clockText = state.clockText,
                        onSelectSlot = { viewModel.selectChatSlot(it) },
                        onSendMessage = { slot, text ->
                            viewModel.recordOutgoingMusePrompt(slot, text)
                            viewModel.dismissChatDialog()
                            launchSlot(slot, initialPrompt = text)
                        },
                        onLinkMuseAi = { slotId, handle, url -> viewModel.linkMuseAi(slotId, handle, url) },
                        onUnlinkMuseAi = { slotId -> viewModel.unlinkMuseAi(slotId) },
                        onClearChat = { slotId -> viewModel.clearChat(slotId) },
                        onOpenSlotWebView = { slot ->
                            viewModel.dismissChatDialog()
                            launchSlot(slot)
                        },
                        onDismiss = { viewModel.dismissChatDialog() },
                    )
                }

                state.editingSlot?.let { editing ->
                    SlotEditorDialog(
                        slot = editing,
                        onSave = { updated -> viewModel.saveSlot(updated) },
                        onOpenNow = { updated ->
                            viewModel.saveSlot(updated)
                            launchSlot(updated)
                        },
                        onDismiss = { viewModel.dismissSlotEditor() },
                    )
                }

                if (state.showLofiDialog) {
                    LofiPlayerDialog(
                        tracks = state.lofiTracks,
                        activeTrack = state.activeLofiTrack,
                        isPlaying = state.isLofiPlaying,
                        volume = state.lofiVolume,
                        shuffle = state.lofiShuffle,
                        repeatOne = state.lofiRepeatOne,
                        rainEnabled = state.lofiRainEnabled,
                        vinylEnabled = state.lofiVinylEnabled,
                        positionSec = state.lofiPositionSec,
                        durationSec = state.lofiDurationSec,
                        sleepMinutes = state.lofiSleepMinutes,
                        isNight = state.isNight,
                        onTogglePlayPause = { viewModel.toggleLofiPlayPause() },
                        onSelectTrack = { viewModel.selectLofiTrack(it) },
                        onNext = { viewModel.nextLofiTrack() },
                        onPrev = { viewModel.prevLofiTrack() },
                        onToggleShuffle = { viewModel.toggleLofiShuffle() },
                        onToggleRepeat = { viewModel.toggleLofiRepeatOne() },
                        onVolumeChange = { viewModel.setLofiVolume(it) },
                        onToggleRain = { viewModel.toggleLofiRain() },
                        onToggleVinyl = { viewModel.toggleLofiVinyl() },
                        onCycleSleepTimer = { viewModel.cycleLofiSleepTimer() },
                        onDismiss = { viewModel.setShowLofiDialog(false) },
                    )
                }

                if (state.showAboutDialog) {
                    AboutMusengDialog(onDismiss = { viewModel.setShowAbout(false) })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.reloadSlots()
        viewModel.reloadNetworkState()
        viewModel.refreshNewsIfStale24h()
    }

    private fun launchSlot(slot: AccountSlot, initialPrompt: String? = null, noAnim: Boolean = false) {
        lastChatSlotId = slot.id
        val targetUrl = BaseSlotActivity.normalizeMuseUrl(slot.url)
        val intent = Intent(this, slotActivityClass(slot.id)).apply {
            putExtra(BaseSlotActivity.EXTRA_SLOT_URL, targetUrl)
            putExtra(BaseSlotActivity.EXTRA_SLOT_NAME, slot.name)
            if (!initialPrompt.isNullOrBlank()) {
                putExtra(BaseSlotActivity.EXTRA_INITIAL_PROMPT, initialPrompt.trim())
            }
            if (noAnim) {
                addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
        }
        slotActivityLauncher.launch(intent)
    }
}

