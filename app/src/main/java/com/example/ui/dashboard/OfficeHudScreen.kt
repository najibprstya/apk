package com.example.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SingleBed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AccountSlot
import com.example.data.CharacterActivity
import com.example.data.LightingMode
import com.example.data.NewsHeadline
import com.example.data.OfficeZone
import com.example.data.ResolvedPhase
import com.example.data.WeatherMode
import com.example.ui.OfficeUiState
import com.example.ui.office.Office3DCanvas
import com.example.ui.theme.AmberBadge
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.HudBorderDay
import com.example.ui.theme.HudBorderNight
import com.example.ui.theme.HudSurfaceDay
import com.example.ui.theme.HudSurfaceNight
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.InkDark
import com.example.ui.theme.InkLight
import com.example.ui.theme.InkLightMuted
import com.example.ui.theme.InkMuted

@Composable
fun OfficeHudScreen(
    state: OfficeUiState,
    onOpenSlot: (AccountSlot) -> Unit,
    onEditSlot: (AccountSlot) -> Unit,
    onSelectZone: (OfficeZone) -> Unit,
    onSelectFloor: (Int) -> Unit,
    onSearchChange: (String) -> Unit,
    onFavoritesToggle: (Boolean) -> Unit,
    onCycleLighting: () -> Unit,
    onCycleWeather: () -> Unit,
    onZoomBy: (Float) -> Unit,
    onRotateCamera: (Float) -> Unit,
    onResetCamera: () -> Unit,
    onTriggerActivity: (CharacterActivity) -> Unit,
    onTriggerGossip: () -> Unit,
    onToggleNews: () -> Unit,
    onCloseNews: () -> Unit,
    onRefreshNews: () -> Unit,
    onBroadcastHeadline: (NewsHeadline) -> Unit,
    onOpenAbout: () -> Unit,
    onOpenManage: () -> Unit,
    onOpenChat: () -> Unit,
    onWakeAll: () -> Unit,
    onSleepAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isNight = state.isNight
    val hudBg = if (isNight) HudSurfaceNight else HudSurfaceDay
    val hudBorder = if (isNight) HudBorderNight else HudBorderDay
    val textPrimary = if (isNight) InkLight else InkDark
    val textMuted = if (isNight) InkLightMuted else InkMuted
    val glassBorderBrush = Brush.verticalGradient(
        colors = if (isNight) {
            listOf(Color(0x55818CF8), Color(0x33334155))
        } else {
            listOf(Color(0xFFFFFFFF), Color(0xFFDDE3EE))
        },
    )
    val pulseTransition = rememberInfiniteTransition(label = "livePulse")
    val liveDotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "liveDotAlpha",
    )

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Full-bleed interactive isometric 3D office building canvas
        Office3DCanvas(
            state = state,
            onTapSlot = onOpenSlot,
            onLongPressSlot = onEditSlot,
            modifier = Modifier.fillMaxSize(),
        )

        // 2. Floating HUD overlay respecting notches & system bars
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            // --- TOP BAR (Brand pill | Search pill | Status/Tabs/Lighting/Info pill) ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Brand + Clock card (matching reference top-left)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = hudBg,
                    border = BorderStroke(1.dp, glassBorderBrush),
                    shadowElevation = 8.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_museng_logo_1797715490833),
                            contentDescription = "Logo Museng",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(31.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                        )
                        Column {
                            Text(
                                text = "Kantor Museng",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 12.5.sp,
                                    letterSpacing = (-0.2).sp,
                                ),
                                color = textPrimary,
                                maxLines = 1,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "${state.clockText} WIB",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = textMuted,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .alpha(liveDotAlpha)
                                        .clip(CircleShape)
                                        .background(EmeraldOnline),
                                )
                                Text(
                                    text = "live",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = EmeraldOnline,
                                )
                            }
                        }
                    }
                }

                // Wide Center Search Pill
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = hudBg,
                    border = BorderStroke(1.dp, glassBorderBrush),
                    shadowElevation = 7.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("search_input_container"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Cari",
                            tint = textMuted,
                            modifier = Modifier.size(18.dp),
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (state.searchQuery.isEmpty()) {
                                Text(
                                    text = "Cari orang, ruangan, atau akun...",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                                    color = textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = onSearchChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = textPrimary,
                                    fontSize = 12.sp,
                                ),
                                cursorBrush = SolidColor(IndigoPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("search_input"),
                            )
                        }
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier.testTag("clear_search_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Hapus pencarian",
                                    tint = textMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // Right Status, Filter Tabs, Lighting Toggle, and Info Pill
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = hudBg,
                    border = BorderStroke(1.dp, glassBorderBrush),
                    shadowElevation = 8.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        // Online pill
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isNight) Color(0xFF064E3B) else Color(0xFFECFDF5))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldOnline),
                            )
                            Text(
                                text = "${state.filteredCount}/${state.slots.size} akun",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = if (isNight) Color(0xFFA7F3D0) else Color(0xFF065F46),
                            )
                        }

                        // Segmented Semua / Favorit
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isNight) Color(0xFF0F172A) else Color(0xFFF1F5F9))
                                .padding(2.dp),
                        ) {
                            CompactSegmentChip(
                                text = "Semua",
                                selected = !state.favoritesOnly,
                                isNight = isNight,
                                onClick = { onFavoritesToggle(false) },
                                tag = "tab_all",
                            )
                            CompactSegmentChip(
                                text = "Favorit",
                                selected = state.favoritesOnly,
                                isNight = isNight,
                                onClick = { onFavoritesToggle(true) },
                                tag = "tab_favorites",
                            )
                        }

                        // Day / Sunset / Night / Morning lighting toggle pill
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isNight) Color(0xFF312E81) else Color(0xFFF8FAFC))
                                .border(1.dp, hudBorder, RoundedCornerShape(14.dp))
                                .clickable(onClick = onCycleLighting)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("lighting_toggle_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = lightingIcon(state.lightingMode, state.effectivePhase),
                                    contentDescription = "Mode pencahayaan ${state.effectivePhase.label}",
                                    tint = if (isNight) Color(0xFFFDE047) else Color(0xFFD97706),
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (state.lightingMode == LightingMode.AUTO) {
                                        "Auto • ${state.effectivePhase.label}"
                                    } else {
                                        state.effectivePhase.label
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = textPrimary,
                                    maxLines = 1,
                                )
                            }
                        }

                        // Weather toggle pill (Cerah / Berawan / Hujan / Badai / Berkabut)
                        val isStormy = state.weatherMode == WeatherMode.HUJAN || state.weatherMode == WeatherMode.BADAI
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    when {
                                        isStormy && isNight -> Color(0xFF1E3A5F)
                                        isStormy -> Color(0xFFE0F2FE)
                                        isNight -> Color(0xFF1E293B)
                                        else -> Color(0xFFF8FAFC)
                                    },
                                )
                                .border(
                                    1.dp,
                                    if (isStormy) Color(0xFF38BDF8).copy(alpha = 0.65f) else hudBorder,
                                    RoundedCornerShape(14.dp),
                                )
                                .clickable(onClick = onCycleWeather)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("weather_toggle_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = weatherIcon(state.weatherMode),
                                    contentDescription = "Mode cuaca ${state.weatherMode.label}",
                                    tint = weatherTint(state.weatherMode, isNight),
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = state.weatherMode.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = textPrimary,
                                    maxLines = 1,
                                )
                            }
                        }

                        // Info / About button
                        IconButton(
                            onClick = onOpenAbout,
                            modifier = Modifier.testTag("about_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "Tentang Museng",
                                tint = IndigoPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // --- LEFT SLIM ZONE SIDEBAR (frosted glass card with section header & active bar) ---
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = hudBg,
                border = BorderStroke(1.dp, glassBorderBrush),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 56.dp, bottom = 90.dp)
                    .width(158.dp)
                    .fillMaxHeight(),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 11.dp, end = 10.dp, top = 8.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "ZONA GEDUNG",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            ),
                            color = textMuted,
                        )
                        Text(
                            text = "2 Lantai",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = IndigoPrimary,
                        )
                    }
                    HorizontalDivider(
                        color = hudBorder.copy(alpha = 0.65f),
                        thickness = 0.8.dp,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    LazyColumn(
                        contentPadding = PaddingValues(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        items(OfficeZone.entries) { zone ->
                            val isSelected = state.selectedZone == zone && (zone == OfficeZone.SEMUA && state.selectedFloor == 0 || zone != OfficeZone.SEMUA)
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
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            isSelected && isNight -> Color(0xFF312E81)
                                            isSelected -> IndigoSoft
                                            else -> Color.Transparent
                                        },
                                    )
                                    .clickable { onSelectZone(zone) }
                                    .padding(horizontal = 5.dp, vertical = 5.dp)
                                    .testTag("zone_${zone.id.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Slim vertical accent indicator for active zone
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(20.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(if (isSelected) zone.badgeColor else Color.Transparent),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    zone.badgeColor,
                                                    zone.badgeColor.copy(alpha = 0.80f),
                                                ),
                                            ),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = zoneIcon(zone),
                                        contentDescription = zone.label,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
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
                                        text = if (zone == OfficeZone.SEMUA) "$count total" else "$count akun • L${zone.floor}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                        color = textMuted,
                                        maxLines = 1,
                                    )
                                }
                                if (hasFav && zone != OfficeZone.SEMUA) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(AmberBadge),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // --- RIGHT FLOATING "HARI INI" NEWS CHIP & DRAWER ---
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 56.dp),
                horizontalAlignment = Alignment.End,
            ) {
                // Night sleep or daytime nap quick pill
                AnimatedVisibility(visible = isNight || state.sleepingCount > 0) {
                    val allAwake = state.sleepingCount == 0
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (allAwake) Color(0xE8312E81) else Color(0xE84338CA),
                        border = BorderStroke(1.dp, Color(0xFF818CF8)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = if (allAwake) onSleepAll else onWakeAll)
                            .testTag("sleep_wake_all_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = if (allAwake) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                contentDescription = if (allAwake) "Tidurkan semua" else "Bangunkan semua",
                                tint = Color(0xFFFDE047),
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (allAwake) "Tidurkan Semua" else "${state.sleepingCount} tidur • Bangunkan",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = Color.White,
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = hudBg,
                    border = BorderStroke(1.dp, hudBorder),
                    shadowElevation = 5.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onToggleNews)
                        .testTag("today_news_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Newspaper,
                            contentDescription = "Berita hari ini",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Hari ini",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                            color = textPrimary,
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(AmberBadge),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = state.headlines.size.coerceAtLeast(1).toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = Color.White,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Interactive Activity Action Pills (Billiard / Ngopi / Berenang / Gosip / Toilet / Tidur Siang)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompactActivityPill(
                        label = "Billiard",
                        icon = Icons.Rounded.Weekend,
                        accent = Color(0xFF10B981),
                        hudBg = hudBg,
                        hudBorder = hudBorder,
                        textPrimary = textPrimary,
                        testTag = "activity_billiard_button",
                        onClick = { onTriggerActivity(CharacterActivity.BILLIARD) },
                    )
                    CompactActivityPill(
                        label = "Ngopi",
                        icon = Icons.Rounded.LocalCafe,
                        accent = Color(0xFFD97706),
                        hudBg = hudBg,
                        hudBorder = hudBorder,
                        textPrimary = textPrimary,
                        testTag = "activity_coffee_button",
                        onClick = { onTriggerActivity(CharacterActivity.COFFEE) },
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompactActivityPill(
                        label = "Berenang",
                        icon = Icons.Rounded.Pool,
                        accent = Color(0xFF06B6D4),
                        hudBg = hudBg,
                        hudBorder = hudBorder,
                        textPrimary = textPrimary,
                        testTag = "activity_swim_button",
                        onClick = { onTriggerActivity(CharacterActivity.SWIMMING) },
                    )
                    CompactActivityPill(
                        label = "Gosip",
                        icon = Icons.Rounded.Forum,
                        accent = Color(0xFF6366F1),
                        hudBg = hudBg,
                        hudBorder = hudBorder,
                        textPrimary = textPrimary,
                        testTag = "activity_gossip_button",
                        onClick = onTriggerGossip,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompactActivityPill(
                        label = "Toilet",
                        icon = Icons.Rounded.Wc,
                        accent = Color(0xFF0284C7),
                        hudBg = hudBg,
                        hudBorder = hudBorder,
                        textPrimary = textPrimary,
                        testTag = "activity_toilet_button",
                        onClick = { onTriggerActivity(CharacterActivity.TOILET) },
                    )
                    CompactActivityPill(
                        label = "Tidur Siang",
                        icon = Icons.Rounded.SingleBed,
                        accent = Color(0xFF8B5CF6),
                        hudBg = hudBg,
                        hudBorder = hudBorder,
                        textPrimary = textPrimary,
                        testTag = "activity_nap_button",
                        onClick = { onTriggerActivity(CharacterActivity.NAPPING) },
                    )
                }
            }

            // --- TOP-CENTER AUTO-DISMISSING NEWS POPUP ("muncul popup di tengah atas lalu hilang") ---
            val popupTimerProgress = remember(state.newsPopupKey, state.newsPanelExpanded) { Animatable(1f) }
            LaunchedEffect(state.newsPanelExpanded, state.newsPopupKey, state.isRefreshingNews) {
                if (state.newsPanelExpanded && !state.isRefreshingNews) {
                    popupTimerProgress.snapTo(1f)
                    popupTimerProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 7000, easing = LinearEasing),
                    )
                    onCloseNews()
                }
            }

            AnimatedVisibility(
                visible = state.newsPanelExpanded,
                enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { -it / 2 },
                exit = fadeOut(tween(240)) + slideOutVertically(tween(240)) { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp, start = 164.dp, end = 164.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = hudBg,
                    border = BorderStroke(1.dp, glassBorderBrush),
                    shadowElevation = 14.dp,
                    modifier = Modifier
                        .widthIn(min = 280.dp, max = 460.dp)
                        .fillMaxWidth()
                        .testTag("news_top_center_popup"),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(AmberBadge),
                                )
                                Column {
                                    Text(
                                        text = "Berita Viral Terkini",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = textPrimary,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = state.newsUpdatedLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = textMuted,
                                        maxLines = 1,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (state.isRefreshingNews) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp)
                                            .size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = IndigoPrimary,
                                    )
                                } else {
                                    IconButton(
                                        onClick = onRefreshNews,
                                        modifier = Modifier.testTag("refresh_news_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = "Perbarui berita 24 jam",
                                            tint = IndigoPrimary,
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onCloseNews,
                                    modifier = Modifier.testTag("close_news_popup_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Tutup berita",
                                        tint = textMuted,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        }

                        if (state.headlines.isEmpty()) {
                            Text(
                                text = if (state.isRefreshingNews) {
                                    "Mengambil berita terbaru 24 jam terakhir dari ANTARA, CNN ID, TEMPO & CNBC..."
                                } else {
                                    "Belum ada berita tersimpan. Ketuk ikon segarkan untuk memuat berita terbaru."
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = textMuted,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .heightIn(max = 165.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                items(state.headlines.take(10)) { item ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(if (isNight) Color(0xFF0F172A) else Color(0xFFF8FAFC))
                                            .border(0.8.dp, hudBorder.copy(alpha = 0.7f), RoundedCornerShape(11.dp))
                                            .clickable { onBroadcastHeadline(item) }
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = item.source,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                color = IndigoPrimary,
                                            )
                                            Text(
                                                text = item.publishedLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                                color = textMuted,
                                            )
                                        }
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                            color = textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(7.dp))
                        LinearProgressIndicator(
                            progress = { if (state.isRefreshingNews) 1f else popupTimerProgress.value },
                            color = IndigoPrimary,
                            trackColor = hudBorder.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(2.dp)),
                        )
                    }
                }
            }

            // --- BOTTOM-LEFT FLOOR SWITCHER + CAMERA CONTROLS (exact reference vibe!) ---
            Row(
                modifier = Modifier.align(Alignment.BottomStart),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Floor switcher pill (All / L1 / L2 / L3)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = hudBg,
                    border = BorderStroke(1.dp, glassBorderBrush),
                    shadowElevation = 8.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val floors = listOf(0 to "All", 1 to "L1", 2 to "L2")
                        floors.forEach { (floorNum, label) ->
                            val active = state.selectedFloor == floorNum
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) IndigoPrimary else Color.Transparent)
                                    .clickable { onSelectFloor(floorNum) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                    .testTag("floor_btn_${label.lowercase()}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (active) Color.White else textPrimary,
                                )
                            }
                        }
                    }
                }

                // Zoom / Rotate / Compass Camera Control Pill
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = hudBg,
                    border = BorderStroke(1.dp, glassBorderBrush),
                    shadowElevation = 8.dp,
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
                                modifier = Modifier.size(20.dp),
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

            // --- BOTTOM-RIGHT OBROLAN MUSE AI + ACCOUNT MANAGER CTA PILLS ---
            Row(
                modifier = Modifier.align(Alignment.BottomEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = hudBg,
                    border = BorderStroke(1.dp, glassBorderBrush),
                    shadowElevation = 9.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(onClick = onOpenChat)
                        .testTag("open_chat_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = "Buka obrolan Muse AI",
                            tint = if (state.linkedMuseCount > 0) EmeraldOnline else IndigoPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Obrolan",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = textPrimary,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (state.linkedMuseCount > 0) EmeraldOnline.copy(alpha = 0.18f) else IndigoSoft,
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${state.linkedMuseCount}/10",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = if (state.linkedMuseCount > 0) EmeraldOnline else IndigoPrimary,
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .shadow(10.dp, RoundedCornerShape(22.dp))
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(IndigoPrimary, Color(0xFF7C3AED)),
                            ),
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.45f), Color.Transparent),
                            ),
                            shape = RoundedCornerShape(22.dp),
                        )
                        .clickable(onClick = onOpenManage)
                        .padding(horizontal = 16.dp, vertical = 11.dp)
                        .testTag("manage_accounts_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = "Kelola semua akun",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Kelola 10 Akun",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = Color.White,
                        )
                    }
                }
            }

            // --- FLOATING WAKE / SLEEP TOAST FEEDBACK ---
            AnimatedVisibility(
                visible = state.wakingToast != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xEE1E1B4B),
                    border = BorderStroke(1.dp, Color(0xFF818CF8)),
                    shadowElevation = 10.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isNight) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            contentDescription = null,
                            tint = Color(0xFFFDE047),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = state.wakingToast.orEmpty(),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSegmentChip(
    text: String,
    selected: Boolean,
    isNight: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(11.dp))
            .background(
                when {
                    selected && isNight -> IndigoPrimary
                    selected -> Color.White
                    else -> Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = when {
                selected && isNight -> Color.White
                selected -> IndigoPrimary
                isNight -> InkLightMuted
                else -> InkMuted
            },
        )
    }
}

@Composable
private fun CompactActivityPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    hudBg: Color,
    hudBorder: Color,
    textPrimary: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = hudBg,
        border = BorderStroke(1.dp, hudBorder),
        shadowElevation = 4.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(14.dp),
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
}

private fun zoneIcon(zone: OfficeZone): ImageVector = when (zone) {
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

private fun lightingIcon(mode: LightingMode, phase: ResolvedPhase): ImageVector = when {
    mode == LightingMode.AUTO -> Icons.Rounded.Schedule
    phase == ResolvedPhase.MALAM -> Icons.Rounded.DarkMode
    phase == ResolvedPhase.SORE || phase == ResolvedPhase.PAGI -> Icons.Rounded.WbTwilight
    else -> Icons.Rounded.LightMode
}

private fun weatherIcon(weather: WeatherMode): ImageVector = when (weather) {
    WeatherMode.CERAH -> Icons.Rounded.WbSunny
    WeatherMode.BERAWAN -> Icons.Rounded.Cloud
    WeatherMode.HUJAN -> Icons.Rounded.WaterDrop
    WeatherMode.BADAI -> Icons.Rounded.Thunderstorm
    WeatherMode.BERKABUT -> Icons.Rounded.Air
}

private fun weatherTint(weather: WeatherMode, isNight: Boolean): Color = when (weather) {
    WeatherMode.CERAH -> if (isNight) Color(0xFFFDE047) else Color(0xFFF59E0B)
    WeatherMode.BERAWAN -> if (isNight) Color(0xFFCBD5E1) else Color(0xFF64748B)
    WeatherMode.HUJAN -> if (isNight) Color(0xFF7DD3FC) else Color(0xFF0284C7)
    WeatherMode.BADAI -> if (isNight) Color(0xFFC4B5FD) else Color(0xFF6D28D9)
    WeatherMode.BERKABUT -> if (isNight) Color(0xFF94A3B8) else Color(0xFF475569)
}
