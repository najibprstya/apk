package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SingleBed
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CharacterActivity
import com.example.data.LightingMode
import com.example.data.OfficeZone
import com.example.data.ResolvedPhase
import com.example.data.WeatherMode
import com.example.ui.OfficeUiState
import com.example.ui.theme.AmberBadge
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.InkLightMuted
import com.example.ui.theme.InkMuted

@Composable
internal fun LeftMenuDrawer(
    state: OfficeUiState,
    isNight: Boolean,
    hudBg: Color,
    hudBorder: Color,
    glassBorderBrush: Brush,
    textPrimary: Color,
    textMuted: Color,
    onSelectZone: (OfficeZone) -> Unit,
    onSearchChange: (String) -> Unit,
    onFavoritesToggle: (Boolean) -> Unit,
    onOpenNetwork: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = hudBg,
        border = BorderStroke(1.dp, glassBorderBrush),
        shadowElevation = 2.dp,
        modifier = modifier
            .width(210.dp)
            .testTag("hud_left_drawer"),
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Navigasi & Zona",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = textPrimary,
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_left_drawer_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup menu navigasi",
                        tint = textMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // Numbered Mode Switcher: 1 • Lobby | 2 • Proxy & TZ
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(IndigoPrimary)
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                        .testTag("sidebar_mode_lobby"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text("1 • Lobby", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                val netActive = state.isVpnConnected || state.networkConfig.isProxyActive
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (netActive) EmeraldOnline.copy(alpha = 0.16f) else if (isNight) Color(0xFF0F172A) else Color(0xFFF1F5F9))
                        .border(1.dp, if (netActive) EmeraldOnline.copy(alpha = 0.5f) else hudBorder, RoundedCornerShape(11.dp))
                        .clickable {
                            onClose()
                            onOpenNetwork()
                        }
                        .padding(horizontal = 6.dp, vertical = 7.dp)
                        .testTag("sidebar_mode_network"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "2 • Proxy",
                        color = if (netActive) EmeraldOnline else textPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }

            // Search input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isNight) Color(0xFF0F172A) else Color(0xFFF1F5F9))
                    .border(1.dp, hudBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp)
                    .testTag("search_input_container"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Cari",
                    tint = textMuted,
                    modifier = Modifier.size(16.dp),
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (state.searchQuery.isEmpty()) {
                        Text(
                            text = "Cari akun / zona...",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                            color = textMuted,
                            maxLines = 1,
                        )
                    }
                    BasicTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            color = textPrimary,
                            fontSize = 11.sp,
                        ),
                        cursorBrush = SolidColor(IndigoPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_input"),
                    )
                }
                if (state.searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Hapus pencarian",
                        tint = textMuted,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onSearchChange("") }
                            .testTag("clear_search_button"),
                    )
                }
            }

            // Filter Semua / Favorit
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isNight) Color(0xFF0F172A) else Color(0xFFF1F5F9))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                MenuSegmentChip(
                    text = "Semua (${state.slots.size})",
                    selected = !state.favoritesOnly,
                    isNight = isNight,
                    onClick = { onFavoritesToggle(false) },
                    tag = "tab_all",
                    modifier = Modifier.weight(1f),
                )
                MenuSegmentChip(
                    text = "Favorit",
                    selected = state.favoritesOnly,
                    isNight = isNight,
                    onClick = { onFavoritesToggle(true) },
                    tag = "tab_favorites",
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalDivider(color = hudBorder.copy(alpha = 0.65f), thickness = 0.8.dp)

            Text(
                text = "ZONA GEDUNG • 1 LANTAI",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                ),
                color = textMuted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            LazyColumn(
                contentPadding = PaddingValues(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.heightIn(max = 200.dp),
            ) {
                items(OfficeZone.entries) { zone ->
                    val isSelected = state.selectedZone == zone &&
                        ((zone == OfficeZone.SEMUA && state.selectedFloor == 0) || zone != OfficeZone.SEMUA)
                    val count = state.zoneCount(zone)
                    val hasFav = if (zone == OfficeZone.SEMUA) {
                        state.slots.any { it.isFavorite }
                    } else {
                        state.slots.any { it.zone == zone && it.isFavorite }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                when {
                                    isSelected && isNight -> Color(0xFF312E81)
                                    isSelected -> IndigoSoft
                                    else -> Color.Transparent
                                },
                            )
                            .clickable {
                                onSelectZone(zone)
                                onClose()
                            }
                            .padding(horizontal = 6.dp, vertical = 5.dp)
                            .testTag("zone_${zone.id.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(zone.badgeColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = zoneIconHelper(zone),
                                contentDescription = zone.label,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = zone.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                ),
                                color = if (isSelected && !isNight) IndigoPrimary else textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (zone == OfficeZone.SEMUA) "$count total" else "$count akun",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                color = textMuted,
                                maxLines = 1,
                            )
                        }
                        if (hasFav && zone != OfficeZone.SEMUA) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(AmberBadge),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsControlCard(
    state: OfficeUiState,
    isNight: Boolean,
    hudBg: Color,
    hudBorder: Color,
    glassBorderBrush: Brush,
    textPrimary: Color,
    textMuted: Color,
    onCycleLighting: () -> Unit,
    onCycleWeather: () -> Unit,
    onToggleFps: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenAbout: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = hudBg,
        border = BorderStroke(1.dp, glassBorderBrush),
        shadowElevation = 2.dp,
        modifier = modifier
            .width(232.dp)
            .testTag("hud_settings_popover"),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Tampilan & Sistem",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = textPrimary,
                )
                Text(
                    text = "${state.filteredCount}/${state.slots.size} akun",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = EmeraldOnline,
                )
            }

            // Lighting
            SettingRowTile(
                icon = lightingIconHelper(state.lightingMode, state.effectivePhase),
                iconTint = if (isNight) Color(0xFFFDE047) else Color(0xFFD97706),
                title = "Pencahayaan",
                value = if (state.lightingMode == LightingMode.AUTO) "Auto • ${state.effectivePhase.label}" else state.effectivePhase.label,
                isNight = isNight,
                hudBorder = hudBorder,
                textPrimary = textPrimary,
                textMuted = textMuted,
                testTag = "lighting_toggle_button",
                onClick = onCycleLighting,
            )

            // Weather
            val isStormy = state.weatherMode == WeatherMode.HUJAN || state.weatherMode == WeatherMode.BADAI
            SettingRowTile(
                icon = weatherIconHelper(state.weatherMode),
                iconTint = weatherTintHelper(state.weatherMode, isNight),
                title = "Cuaca Kampus",
                value = state.weatherMode.label,
                isNight = isNight,
                hudBorder = if (isStormy) Color(0xFF38BDF8).copy(alpha = 0.6f) else hudBorder,
                textPrimary = textPrimary,
                textMuted = textMuted,
                testTag = "weather_toggle_button",
                onClick = onCycleWeather,
            )

            // 30 / 60 FPS Toggle
            val isBatterySaver = state.targetFps <= 30
            SettingRowTile(
                icon = if (isBatterySaver) Icons.Rounded.BatterySaver else Icons.Rounded.Speed,
                iconTint = if (isBatterySaver) EmeraldOnline else IndigoPrimary,
                title = "Performa",
                value = if (isBatterySaver) "30 FPS • Hemat" else "60 FPS • Mulus",
                isNight = isNight,
                hudBorder = if (isBatterySaver) EmeraldOnline.copy(alpha = 0.45f) else IndigoPrimary.copy(alpha = 0.4f),
                textPrimary = textPrimary,
                textMuted = textMuted,
                testTag = "fps_toggle_button",
                onClick = onToggleFps,
            )

            // Proxy & TZ
            val netBadge = when {
                state.isVpnConnected -> "VPN Aktif"
                state.networkConfig.compactHudBadge() != null -> state.networkConfig.compactHudBadge()!!
                else -> "Direct"
            }
            val netActive = state.isVpnConnected || state.networkConfig.isProxyActive
            SettingRowTile(
                icon = Icons.Rounded.Public,
                iconTint = if (netActive) EmeraldOnline else IndigoPrimary,
                title = "2 • Proxy & TZ",
                value = netBadge,
                isNight = isNight,
                hudBorder = if (netActive) EmeraldOnline.copy(alpha = 0.5f) else hudBorder,
                textPrimary = textPrimary,
                textMuted = textMuted,
                testTag = "top_network_badge",
                onClick = {
                    onClose()
                    onOpenNetwork()
                },
            )

            // About
            SettingRowTile(
                icon = Icons.Outlined.Info,
                iconTint = IndigoPrimary,
                title = "Tentang Museng",
                value = "Info",
                isNight = isNight,
                hudBorder = hudBorder,
                textPrimary = textPrimary,
                textMuted = textMuted,
                testTag = "about_button",
                onClick = {
                    onClose()
                    onOpenAbout()
                },
            )
        }
    }
}

@Composable
internal fun ActivitiesMenuCard(
    state: OfficeUiState,
    isNight: Boolean,
    hudBg: Color,
    hudBorder: Color,
    glassBorderBrush: Brush,
    textPrimary: Color,
    onTriggerActivity: (CharacterActivity) -> Unit,
    onTriggerGossip: () -> Unit,
    onWakeAll: () -> Unit,
    onSleepAll: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = hudBg,
        border = BorderStroke(1.dp, glassBorderBrush),
        shadowElevation = 2.dp,
        modifier = modifier
            .width(196.dp)
            .testTag("hud_activities_popover"),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (isNight || state.sleepingCount > 0) {
                val allAwake = state.sleepingCount == 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (allAwake) Color(0xFF312E81) else Color(0xFF4338CA))
                        .clickable {
                            if (allAwake) onSleepAll() else onWakeAll()
                            onClose()
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("sleep_wake_all_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (allAwake) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                        contentDescription = if (allAwake) "Tidurkan semua" else "Bangunkan semua",
                        tint = Color(0xFFFDE047),
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = if (allAwake) "Tidurkan Semua" else "${state.sleepingCount} tidur • Bangun",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                ActivityGridItem(
                    label = "Billiard",
                    icon = Icons.Rounded.Weekend,
                    accent = Color(0xFF10B981),
                    isNight = isNight,
                    hudBorder = hudBorder,
                    textPrimary = textPrimary,
                    testTag = "activity_billiard_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onTriggerActivity(CharacterActivity.BILLIARD)
                        onClose()
                    },
                )
                ActivityGridItem(
                    label = "Ngopi",
                    icon = Icons.Rounded.LocalCafe,
                    accent = Color(0xFFD97706),
                    isNight = isNight,
                    hudBorder = hudBorder,
                    textPrimary = textPrimary,
                    testTag = "activity_coffee_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onTriggerActivity(CharacterActivity.COFFEE)
                        onClose()
                    },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                ActivityGridItem(
                    label = "Berenang",
                    icon = Icons.Rounded.Pool,
                    accent = Color(0xFF06B6D4),
                    isNight = isNight,
                    hudBorder = hudBorder,
                    textPrimary = textPrimary,
                    testTag = "activity_swim_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onTriggerActivity(CharacterActivity.SWIMMING)
                        onClose()
                    },
                )
                ActivityGridItem(
                    label = "Gosip",
                    icon = Icons.Rounded.Forum,
                    accent = Color(0xFF6366F1),
                    isNight = isNight,
                    hudBorder = hudBorder,
                    textPrimary = textPrimary,
                    testTag = "activity_gossip_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onTriggerGossip()
                        onClose()
                    },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                ActivityGridItem(
                    label = "Toilet",
                    icon = Icons.Rounded.Wc,
                    accent = Color(0xFF0284C7),
                    isNight = isNight,
                    hudBorder = hudBorder,
                    textPrimary = textPrimary,
                    testTag = "activity_toilet_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onTriggerActivity(CharacterActivity.TOILET)
                        onClose()
                    },
                )
                ActivityGridItem(
                    label = "Tidur",
                    icon = Icons.Rounded.SingleBed,
                    accent = Color(0xFF8B5CF6),
                    isNight = isNight,
                    hudBorder = hudBorder,
                    textPrimary = textPrimary,
                    testTag = "activity_nap_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onTriggerActivity(CharacterActivity.NAPPING)
                        onClose()
                    },
                )
            }
        }
    }
}

@Composable
internal fun CameraControlStrip(
    selectedFloor: Int,
    hudBg: Color,
    glassBorderBrush: Brush,
    textPrimary: Color,
    onSelectFloor: (Int) -> Unit,
    onRotateCamera: (Float) -> Unit,
    onZoomBy: (Float) -> Unit,
    onResetCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.testTag("hud_camera_popover"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = hudBg,
            border = BorderStroke(1.dp, glassBorderBrush),
            shadowElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { onRotateCamera(-90f) },
                    modifier = Modifier.testTag("rotate_left_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RotateLeft,
                        contentDescription = "Putar kamera ke kiri",
                        tint = IndigoPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = { onZoomBy(-0.22f) },
                    modifier = Modifier.testTag("zoom_out_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Perkecil kamera",
                        tint = textPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onResetCamera,
                    modifier = Modifier.testTag("reset_camera_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = "Reset sudut pandang",
                        tint = IndigoPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(
                    onClick = { onZoomBy(0.22f) },
                    modifier = Modifier.testTag("zoom_in_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Perbesar kamera",
                        tint = textPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = { onRotateCamera(90f) },
                    modifier = Modifier.testTag("rotate_right_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RotateRight,
                        contentDescription = "Putar kamera ke kanan",
                        tint = IndigoPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingRowTile(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    value: String,
    isNight: Boolean,
    hudBorder: Color,
    textPrimary: Color,
    textMuted: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isNight) Color(0xFF0F172A) else Color(0xFFF8FAFC))
            .border(1.dp, hudBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = iconTint,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = textPrimary,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = textMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun ActivityGridItem(
    label: String,
    icon: ImageVector,
    accent: Color,
    isNight: Boolean,
    hudBorder: Color,
    textPrimary: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isNight) Color(0xFF0F172A) else Color(0xFFF8FAFC))
            .border(1.dp, hudBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(17.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = textPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun MenuSegmentChip(
    text: String,
    selected: Boolean,
    isNight: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .background(
                when {
                    selected && isNight -> IndigoPrimary
                    selected -> Color.White
                    else -> Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = when {
                selected && isNight -> Color.White
                selected -> IndigoPrimary
                isNight -> InkLightMuted
                else -> InkMuted
            },
            maxLines = 1,
        )
    }
}

private fun zoneIconHelper(zone: OfficeZone): ImageVector = when (zone) {
    OfficeZone.SEMUA -> Icons.Rounded.GridView
    OfficeZone.COMMAND -> Icons.Rounded.Apartment
    OfficeZone.KERJA -> Icons.Rounded.Computer
    OfficeZone.SERVER -> Icons.Rounded.Dns
    OfficeZone.LOBBY -> Icons.Rounded.MeetingRoom
    OfficeZone.TOILET -> Icons.Rounded.Wc
    OfficeZone.KAFE -> Icons.Rounded.LocalCafe
    OfficeZone.KOLAM -> Icons.Rounded.Pool
    OfficeZone.CHILL -> Icons.Rounded.Weekend
    OfficeZone.MUSIK -> Icons.Rounded.MusicNote
    OfficeZone.GAME -> Icons.Rounded.SportsEsports
}

private fun lightingIconHelper(mode: LightingMode, phase: ResolvedPhase): ImageVector = when {
    mode == LightingMode.AUTO -> Icons.Rounded.Schedule
    phase == ResolvedPhase.MALAM -> Icons.Rounded.DarkMode
    phase == ResolvedPhase.SORE || phase == ResolvedPhase.PAGI -> Icons.Rounded.WbTwilight
    else -> Icons.Rounded.LightMode
}

private fun weatherIconHelper(weather: WeatherMode): ImageVector = when (weather) {
    WeatherMode.CERAH -> Icons.Rounded.WbSunny
    WeatherMode.BERAWAN -> Icons.Rounded.Cloud
    WeatherMode.HUJAN -> Icons.Rounded.WaterDrop
    WeatherMode.BADAI -> Icons.Rounded.Thunderstorm
    WeatherMode.BERKABUT -> Icons.Rounded.Air
}

private fun weatherTintHelper(weather: WeatherMode, isNight: Boolean): Color = when (weather) {
    WeatherMode.CERAH -> if (isNight) Color(0xFFFDE047) else Color(0xFFF59E0B)
    WeatherMode.BERAWAN -> if (isNight) Color(0xFFCBD5E1) else Color(0xFF64748B)
    WeatherMode.HUJAN -> if (isNight) Color(0xFF7DD3FC) else Color(0xFF0284C7)
    WeatherMode.BADAI -> if (isNight) Color(0xFFC4B5FD) else Color(0xFF6D28D9)
    WeatherMode.BERKABUT -> if (isNight) Color(0xFF94A3B8) else Color(0xFF475569)
}
