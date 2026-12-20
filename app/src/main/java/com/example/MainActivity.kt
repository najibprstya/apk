package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AccountSlot
import com.example.slots.BaseSlotActivity
import com.example.slots.slotActivityClass
import com.example.ui.OfficeViewModel
import com.example.ui.dashboard.AboutMusengDialog
import com.example.ui.dashboard.ManageAccountsDialog
import com.example.ui.dashboard.OfficeHudScreen
import com.example.ui.dashboard.SlotEditorDialog
import com.example.ui.theme.MusengTheme

class MainActivity : ComponentActivity() {
    private val viewModel: OfficeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                    onZoomBy = { delta -> viewModel.zoomBy(delta) },
                    onResetCamera = { viewModel.resetCamera() },
                    onToggleNews = { viewModel.toggleNewsPanel() },
                    onRefreshNews = { viewModel.refreshNews() },
                    onBroadcastHeadline = { viewModel.broadcastHeadline(it) },
                    onOpenAbout = { viewModel.setShowAbout(true) },
                    onOpenManage = { viewModel.setShowManageSheet(true) },
                    onWakeAll = { viewModel.wakeAllSlots() },
                    onSleepAll = { viewModel.sleepAllSlots() },
                )

                if (state.showManageSheet) {
                    ManageAccountsDialog(
                        slots = state.slots,
                        isNight = state.isNight,
                        awakeSlotIds = state.awakeSlotIds,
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
                        onToggleFavorite = { slot -> viewModel.toggleFavorite(slot) },
                        onResetDefaults = { viewModel.resetAllSlots() },
                        onDismiss = { viewModel.setShowManageSheet(false) },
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

                if (state.showAboutDialog) {
                    AboutMusengDialog(onDismiss = { viewModel.setShowAbout(false) })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.reloadSlots()
    }

    private fun launchSlot(slot: AccountSlot) {
        val intent = Intent(this, slotActivityClass(slot.id)).apply {
            putExtra(BaseSlotActivity.EXTRA_SLOT_URL, slot.url)
            putExtra(BaseSlotActivity.EXTRA_SLOT_NAME, slot.name)
        }
        startActivity(intent)
    }
}
