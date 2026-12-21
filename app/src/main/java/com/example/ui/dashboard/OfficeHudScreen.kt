package com.example.ui.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.data.NewsHeadline
import com.example.data.OfficeZone
import com.example.ui.CharacterPresence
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

private enum class HudPopover {
    NONE,
    LEFT_MENU,
    SETTINGS,
    ACTIVITIES,
    CAMERA,
}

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
    onToggleFps: () -> Unit,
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
    onOpenLofi: () -> Unit,
    onOpenNetwork: () -> Unit,
    onWakeAll: () -> Unit,
    onSleepAll: () -> Unit,
    onPresenceUpdate: (Map<Int, CharacterPresence>) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isNight = state.isNight
    val hudBg = if (isNight) HudSurfaceNight else HudSurfaceDay
    val hudBorder = if (isNight) HudBorderNight else HudBorderDay
    val textPrimary = if (isNight) InkLight else InkDark
    val textMuted = if (isNight) InkLightMuted else InkMuted
    val glassBorderBrush = remember(isNight) {
        Brush.verticalGradient(
            colors = if (isNight) {
                listOf(Color(0x55818CF8), Color(0x33334155))
            } else {
                listOf(Color(0xFFFFFFFF), Color(0xFFDDE3EE))
            },
        )
    }

    var openPopover by remember { mutableStateOf(HudPopover.NONE) }
    fun togglePopover(target: HudPopover) {
        openPopover = if (openPopover == target) HudPopover.NONE else target
    }

    BackHandler(enabled = openPopover != HudPopover.NONE || state.newsPanelExpanded) {
        if (state.newsPanelExpanded) onCloseNews() else openPopover = HudPopover.NONE
    }

    val netActive = state.isVpnConnected || state.networkConfig.isProxyActive

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Full-bleed interactive isometric 3D office building canvas
        Office3DCanvas(
            state = state,
            onTapSlot = { slot ->
                if (openPopover != HudPopover.NONE) {
                    openPopover = HudPopover.NONE
                } else {
                    onOpenSlot(slot)
                }
            },
            onLongPressSlot = onEditSlot,
            onPresenceUpdate = onPresenceUpdate,
            modifier = Modifier.fillMaxSize(),
        )

        // 2. Clean, separated minimal HUD anchors (tap any anchor to animate open its menu)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            // --- TOP-LEFT: Compact Brand + Menu Trigger Anchor ---
            Row(
                modifier = Modifier.align(Alignment.TopStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = hudBg,
                    border = BorderStroke(
                        1.dp,
                        if (openPopover == HudPopover.LEFT_MENU) IndigoPrimary.copy(alpha = 0.7f) else hudBorder,
                    ),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { togglePopover(HudPopover.LEFT_MENU) }
                        .testTag("toggle_left_menu_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 6.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_museng_logo_1797715490833),
                            contentDescription = "Logo Museng",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(9.dp)),
                        )
                        Column {
                            Text(
                                text = "Kantor Museng",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 12.sp,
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
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = textMuted,
                                )
                                LivePulseDot()
                                Text(
                                    text = "live",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = EmeraldOnline,
                                )
                            }
                        }
                        Icon(
                            imageVector = if (openPopover == HudPopover.LEFT_MENU) Icons.Rounded.Close else Icons.Rounded.Menu,
                            contentDescription = "Buka menu zona dan pencarian",
                            tint = if (openPopover == HudPopover.LEFT_MENU) IndigoPrimary else textMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // --- TOP-RIGHT: Compact Action Triggers (Berita • Lofi • Setelan) ---
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Berita pill
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = hudBg,
                    border = BorderStroke(1.dp, if (state.newsPanelExpanded) IndigoPrimary.copy(alpha = 0.7f) else hudBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            openPopover = HudPopover.NONE
                            onToggleNews()
                        }
                        .testTag("today_news_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Newspaper,
                            contentDescription = "Berita hari ini",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Box(
                            modifier = Modifier
                                .size(17.dp)
                                .clip(CircleShape)
                                .background(AmberBadge),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = state.headlines.size.coerceAtLeast(1).toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = Color.White,
                            )
                        }
                    }
                }

                // Lofi pill
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (state.isLofiPlaying) {
                        if (isNight) Color(0xE81E1B4B) else Color(0xF0EEF2FF)
                    } else {
                        hudBg
                    },
                    border = BorderStroke(
                        1.dp,
                        if (state.isLofiPlaying) Color(state.activeLofiTrack.accentColorHex).copy(alpha = 0.75f) else hudBorder,
                    ),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            openPopover = HudPopover.NONE
                            onOpenLofi()
                        }
                        .testTag("lofi_player_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (state.isLofiPlaying) {
                            LofiEqualizerBars(
                                color = Color(state.activeLofiTrack.accentColorHex),
                                barHeightDp = 12,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = "Buka musik Lofi",
                                tint = IndigoPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = "Lofi",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = textPrimary,
                            maxLines = 1,
                        )
                    }
                }

                // Aktivitas trigger pill
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (openPopover == HudPopover.ACTIVITIES) IndigoPrimary else hudBg,
                    border = BorderStroke(1.dp, if (openPopover == HudPopover.ACTIVITIES) IndigoPrimary else hudBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { togglePopover(HudPopover.ACTIVITIES) }
                        .testTag("toggle_activities_menu_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Menu aktivitas karakter",
                            tint = if (openPopover == HudPopover.ACTIVITIES) Color.White else Color(0xFFD97706),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Aksi",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (openPopover == HudPopover.ACTIVITIES) Color.White else textPrimary,
                            maxLines = 1,
                        )
                    }
                }

                // Setelan trigger pill (Cuaca, Cahaya, 30/60 FPS, Proxy & TZ, Info)
                Box {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (openPopover == HudPopover.SETTINGS) IndigoPrimary else hudBg,
                        border = BorderStroke(1.dp, if (openPopover == HudPopover.SETTINGS) IndigoPrimary else hudBorder),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { togglePopover(HudPopover.SETTINGS) }
                            .testTag("toggle_settings_menu_button"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (openPopover == HudPopover.SETTINGS) Icons.Rounded.Close else Icons.Rounded.Tune,
                                contentDescription = "Pengaturan tampilan, FPS, dan proxy",
                                tint = if (openPopover == HudPopover.SETTINGS) Color.White else textPrimary,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                    if (netActive && openPopover != HudPopover.SETTINGS) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 4.dp, end = 4.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(EmeraldOnline)
                                .border(1.dp, Color.White, CircleShape),
                        )
                    }
                }
            }

            // --- ANIMATED EXPANDABLE LEFT DRAWER (Navigasi, Search, Filter, Zona) ---
            AnimatedVisibility(
                visible = openPopover == HudPopover.LEFT_MENU,
                enter = fadeIn(tween(180)) + slideInHorizontally(
                    spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                ) { -it / 2 },
                exit = fadeOut(tween(150)) + slideOutHorizontally(tween(150)) { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 52.dp),
            ) {
                LeftMenuDrawer(
                    state = state,
                    isNight = isNight,
                    hudBg = hudBg,
                    hudBorder = hudBorder,
                    glassBorderBrush = glassBorderBrush,
                    textPrimary = textPrimary,
                    textMuted = textMuted,
                    onSelectZone = onSelectZone,
                    onSearchChange = onSearchChange,
                    onFavoritesToggle = onFavoritesToggle,
                    onOpenNetwork = onOpenNetwork,
                    onClose = { openPopover = HudPopover.NONE },
                )
            }

            // --- ANIMATED EXPANDABLE SETTINGS POPOVER (Cahaya, Cuaca, 30/60 FPS, Proxy, Info) ---
            AnimatedVisibility(
                visible = openPopover == HudPopover.SETTINGS,
                enter = fadeIn(tween(170)) + scaleIn(
                    initialScale = 0.90f,
                    transformOrigin = TransformOrigin(1f, 0f),
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
                ),
                exit = fadeOut(tween(140)) + scaleOut(
                    targetScale = 0.92f,
                    transformOrigin = TransformOrigin(1f, 0f),
                    animationSpec = tween(140),
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 52.dp),
            ) {
                SettingsControlCard(
                    state = state,
                    isNight = isNight,
                    hudBg = hudBg,
                    hudBorder = hudBorder,
                    glassBorderBrush = glassBorderBrush,
                    textPrimary = textPrimary,
                    textMuted = textMuted,
                    onCycleLighting = onCycleLighting,
                    onCycleWeather = onCycleWeather,
                    onToggleFps = onToggleFps,
                    onOpenNetwork = onOpenNetwork,
                    onOpenAbout = onOpenAbout,
                    onClose = { openPopover = HudPopover.NONE },
                )
            }

            // --- ANIMATED EXPANDABLE ACTIVITIES POPOVER (Billiard, Ngopi, Berenang, Gosip, Toilet, Tidur) ---
            AnimatedVisibility(
                visible = openPopover == HudPopover.ACTIVITIES,
                enter = fadeIn(tween(170)) + scaleIn(
                    initialScale = 0.90f,
                    transformOrigin = TransformOrigin(0.85f, 0f),
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
                ),
                exit = fadeOut(tween(140)) + scaleOut(
                    targetScale = 0.92f,
                    transformOrigin = TransformOrigin(0.85f, 0f),
                    animationSpec = tween(140),
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 52.dp, end = 48.dp),
            ) {
                ActivitiesMenuCard(
                    state = state,
                    isNight = isNight,
                    hudBg = hudBg,
                    hudBorder = hudBorder,
                    glassBorderBrush = glassBorderBrush,
                    textPrimary = textPrimary,
                    onTriggerActivity = onTriggerActivity,
                    onTriggerGossip = onTriggerGossip,
                    onWakeAll = onWakeAll,
                    onSleepAll = onSleepAll,
                    onClose = { openPopover = HudPopover.NONE },
                )
            }

            // --- TOP-CENTER AUTO-DISMISSING NEWS POPUP ---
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
                    .padding(top = 52.dp, start = 48.dp, end = 48.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = hudBg,
                    border = BorderStroke(1.dp, glassBorderBrush),
                    shadowElevation = 4.dp,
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
                                    "Mengambil berita terbaru dari Google News ID, ANTARA, DETIK & CNN ID..."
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

            // --- BOTTOM-LEFT: Compact Kamera Trigger + Animated Slide-Out Controls ---
            Row(
                modifier = Modifier.align(Alignment.BottomStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (openPopover == HudPopover.CAMERA) IndigoPrimary else hudBg,
                    border = BorderStroke(
                        1.dp,
                        if (openPopover == HudPopover.CAMERA) IndigoPrimary else hudBorder,
                    ),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { togglePopover(HudPopover.CAMERA) }
                        .testTag("toggle_camera_menu_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (openPopover == HudPopover.CAMERA) Icons.Rounded.Close else Icons.Rounded.Videocam,
                            contentDescription = "Kontrol kamera",
                            tint = if (openPopover == HudPopover.CAMERA) Color.White else IndigoPrimary,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = if (openPopover == HudPopover.CAMERA) "Tutup" else "Kamera",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (openPopover == HudPopover.CAMERA) Color.White else textPrimary,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = openPopover == HudPopover.CAMERA,
                    enter = fadeIn(tween(180)) + slideInHorizontally(
                        spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                    ) { -it / 3 },
                    exit = fadeOut(tween(140)) + slideOutHorizontally(tween(140)) { -it / 3 },
                ) {
                    CameraControlStrip(
                        selectedFloor = state.selectedFloor,
                        hudBg = hudBg,
                        glassBorderBrush = glassBorderBrush,
                        textPrimary = textPrimary,
                        onSelectFloor = onSelectFloor,
                        onRotateCamera = onRotateCamera,
                        onZoomBy = onZoomBy,
                        onResetCamera = onResetCamera,
                    )
                }
            }

            // --- BOTTOM-RIGHT: Clean Primary CTA Pair (Obrolan & Kelola 10 Akun) ---
            Row(
                modifier = Modifier.align(Alignment.BottomEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = hudBg,
                    border = BorderStroke(1.dp, glassBorderBrush),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable {
                            openPopover = HudPopover.NONE
                            onOpenChat()
                        }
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
                        .clickable {
                            openPopover = HudPopover.NONE
                            onOpenManage()
                        }
                        .padding(horizontal = 15.dp, vertical = 10.dp)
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

            // --- FLOATING TOAST FEEDBACK ---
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
                    shadowElevation = 2.dp,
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
private fun LivePulseDot() {
    val pulseTransition = rememberInfiniteTransition(label = "livePulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "liveDotAlpha",
    )
    Box(
        modifier = Modifier
            .size(6.dp)
            .graphicsLayer { alpha = dotAlpha }
            .clip(CircleShape)
            .background(EmeraldOnline),
    )
}
