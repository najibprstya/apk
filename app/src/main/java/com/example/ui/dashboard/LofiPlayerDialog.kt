package com.example.ui.dashboard

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.audio.LofiMood
import com.example.audio.LofiTrack
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.InkDark
import com.example.ui.theme.InkLight
import com.example.ui.theme.InkLightMuted
import com.example.ui.theme.InkMuted

@Composable
fun LofiPlayerDialog(
    tracks: List<LofiTrack>,
    activeTrack: LofiTrack,
    isPlaying: Boolean,
    volume: Float,
    shuffle: Boolean,
    repeatOne: Boolean,
    rainEnabled: Boolean,
    vinylEnabled: Boolean,
    positionSec: Int,
    durationSec: Int,
    sleepMinutes: Int,
    isNight: Boolean,
    isBuffering: Boolean = false,
    errorMessage: String? = null,
    onTogglePlayPause: () -> Unit,
    onSelectTrack: (LofiTrack) -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleRain: () -> Unit,
    onToggleVinyl: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onOpenYouTube: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    var selectedMood by remember { mutableStateOf(LofiMood.SEMUA) }
    val filteredTracks = remember(tracks, selectedMood) {
        if (selectedMood == LofiMood.SEMUA) tracks else tracks.filter { it.mood == selectedMood }
    }

    val panelBg = if (isNight) Color(0xF50F172A) else Color(0xF8F8FAFC)
    val cardBg = if (isNight) Color(0xFF1E293B) else Color.White
    val borderColor = if (isNight) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isNight) InkLight else InkDark
    val textMuted = if (isNight) InkLightMuted else InkMuted
    val accent = Color(activeTrack.accentColorHex)
    val secondary = Color(activeTrack.secondaryColorHex)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = panelBg,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 780.dp)
                .heightIn(min = 340.dp, max = 420.dp)
                .testTag("lofi_player_dialog"),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(listOf(accent, secondary)),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = "Pemutar Lofi",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Radio Lofi Museng",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = textPrimary,
                            maxLines = 1,
                        )
                        Text(
                            text = "${tracks.size} radio & lagu lofi viral YouTube • putar latar belakang",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = textMuted,
                            maxLines = 1,
                        )
                    }
                    IconButton(
                        onClick = onOpenYouTube,
                        modifier = Modifier.testTag("lofi_open_youtube_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Buka di YouTube",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("lofi_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup pemutar lofi",
                            tint = textMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Body: Left Deck + Right Playlist
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // LEFT: Now Playing Deck
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            // Cover Art + Title
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.linearGradient(listOf(secondary, accent.copy(alpha = 0.85f))),
                                    )
                                    .padding(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    LofiVinylDisc(isPlaying = isPlaying)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Text(
                                                text = activeTrack.badgeLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 0.6.sp,
                                                ),
                                                color = Color.White,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(
                                                        if (activeTrack.isLive) Color(0xFFDC2626) else Color.Black.copy(alpha = 0.30f),
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                            Text(
                                                text = activeTrack.artist,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = Color.White.copy(alpha = 0.90f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = activeTrack.title,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = activeTrack.subtitle,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.5.sp),
                                            color = Color.White.copy(alpha = 0.84f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            // Progress bar
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                val progress = when {
                                    activeTrack.isLive && isPlaying -> 1f
                                    durationSec > 0 -> (positionSec.toFloat() / durationSec.toFloat()).coerceIn(0f, 1f)
                                    else -> 0f
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = if (activeTrack.isLive) Color(0xFFEF4444) else accent,
                                    trackColor = borderColor,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = if (activeTrack.isLive) "LIVE" else formatSec(positionSec),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = if (activeTrack.isLive) FontWeight.Bold else FontWeight.Normal,
                                        ),
                                        color = if (activeTrack.isLive) Color(0xFFEF4444) else textMuted,
                                    )
                                    Text(
                                        text = when {
                                            isPlaying && isBuffering -> "Menghubungkan..."
                                            isPlaying -> "YouTube Diputar"
                                            else -> "Dijeda"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = when {
                                            isPlaying && isBuffering -> Color(0xFFF59E0B)
                                            isPlaying -> EmeraldOnline
                                            else -> textMuted
                                        },
                                    )
                                    Text(
                                        text = if (activeTrack.isLive) "24/7" else formatSec(durationSec),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                        color = textMuted,
                                    )
                                }
                            }

                            // Transport controls
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                IconButton(
                                    onClick = onToggleShuffle,
                                    modifier = Modifier.testTag("lofi_shuffle_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shuffle,
                                        contentDescription = "Acak lagu",
                                        tint = if (shuffle) IndigoPrimary else textMuted,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                IconButton(
                                    onClick = onPrev,
                                    modifier = Modifier.testTag("lofi_prev_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipPrevious,
                                        contentDescription = "Lagu sebelumnya",
                                        tint = textPrimary,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(listOf(accent, IndigoPrimary)),
                                        )
                                        .clickable(onClick = onTogglePlayPause)
                                        .testTag("lofi_play_pause_button"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Jeda musik" else "Putar musik",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                                IconButton(
                                    onClick = onNext,
                                    modifier = Modifier.testTag("lofi_next_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = "Lagu berikutnya",
                                        tint = textPrimary,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                                IconButton(
                                    onClick = onToggleRepeat,
                                    modifier = Modifier.testTag("lofi_repeat_button"),
                                ) {
                                    Icon(
                                        imageVector = if (repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                        contentDescription = if (repeatOne) "Ulangi satu lagu" else "Ulangi semua",
                                        tint = if (repeatOne) IndigoPrimary else textMuted,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }

                            // Volume slider
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeDown,
                                    contentDescription = null,
                                    tint = textMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                                Slider(
                                    value = volume,
                                    onValueChange = onVolumeChange,
                                    colors = SliderDefaults.colors(
                                        thumbColor = accent,
                                        activeTrackColor = accent,
                                        inactiveTrackColor = borderColor,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(26.dp)
                                        .testTag("lofi_volume_slider"),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = textMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }

                            // Ambience & Sleep timer pills
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AmbienceChip(
                                    label = "Hujan",
                                    icon = Icons.Rounded.WaterDrop,
                                    active = rainEnabled,
                                    activeColor = Color(0xFF0284C7),
                                    isNight = isNight,
                                    borderColor = borderColor,
                                    textMuted = textMuted,
                                    testTag = "lofi_rain_toggle",
                                    onClick = onToggleRain,
                                    modifier = Modifier.weight(1f),
                                )
                                AmbienceChip(
                                    label = "Vinyl",
                                    icon = Icons.Rounded.Album,
                                    active = vinylEnabled,
                                    activeColor = Color(0xFFD97706),
                                    isNight = isNight,
                                    borderColor = borderColor,
                                    textMuted = textMuted,
                                    testTag = "lofi_vinyl_toggle",
                                    onClick = onToggleVinyl,
                                    modifier = Modifier.weight(1f),
                                )
                                AmbienceChip(
                                    label = if (sleepMinutes > 0) "${sleepMinutes}m" else "Timer",
                                    icon = Icons.Rounded.Timer,
                                    active = sleepMinutes > 0,
                                    activeColor = IndigoPrimary,
                                    isNight = isNight,
                                    borderColor = borderColor,
                                    textMuted = textMuted,
                                    testTag = "lofi_sleep_toggle",
                                    onClick = onCycleSleepTimer,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    // RIGHT: Mood Filter + Tracklist
                    Column(
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            LofiMood.entries.forEach { mood ->
                                val selected = selectedMood == mood
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            when {
                                                selected -> IndigoPrimary
                                                isNight -> Color(0xFF1E293B)
                                                else -> Color(0xFFE2E8F0)
                                            },
                                        )
                                        .clickable { selectedMood = mood }
                                        .padding(horizontal = 11.dp, vertical = 6.dp)
                                        .testTag("lofi_mood_${mood.name.lowercase()}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = mood.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = if (selected) Color.White else textPrimary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFEF4444).copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = if (isNight) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(filteredTracks, key = { it.id }) { track ->
                                val isCurrent = track.id == activeTrack.id
                                val tAccent = Color(track.accentColorHex)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isCurrent) {
                                        if (isNight) tAccent.copy(alpha = 0.16f) else tAccent.copy(alpha = 0.12f)
                                    } else {
                                        cardBg
                                    },
                                    border = BorderStroke(
                                        width = if (isCurrent) 1.5.dp else 1.dp,
                                        color = if (isCurrent) tAccent.copy(alpha = 0.7f) else borderColor,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectTrack(track) }
                                        .testTag("lofi_track_${track.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(Color(track.secondaryColorHex), tAccent),
                                                    ),
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (isCurrent && isPlaying) {
                                                LofiEqualizerBars(color = Color.White, barHeightDp = 14)
                                            } else {
                                                Icon(
                                                    imageVector = if (isCurrent) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                                                    contentDescription = "Putar ${track.title}",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                                ),
                                                color = if (isCurrent && !isNight) Color(0xFF0F172A) else textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${track.artist} • ${track.mood.label}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                                color = textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = track.formattedDuration,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = if (track.isLive) 9.sp else 10.sp,
                                                fontWeight = if (track.isLive) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = when {
                                                track.isLive -> Color(0xFFEF4444)
                                                isCurrent -> tAccent
                                                else -> textMuted
                                            },
                                            modifier = if (track.isLive) {
                                                Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0xFFEF4444).copy(alpha = 0.14f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            } else {
                                                Modifier
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AmbienceChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    activeColor: Color,
    isNight: Boolean,
    borderColor: Color,
    textMuted: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(11.dp))
            .background(
                when {
                    active && isNight -> activeColor.copy(alpha = 0.25f)
                    active -> activeColor.copy(alpha = 0.14f)
                    else -> Color.Transparent
                },
            )
            .border(
                1.dp,
                if (active) activeColor.copy(alpha = 0.65f) else borderColor,
                RoundedCornerShape(11.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeColor else textMuted,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (active) activeColor else textMuted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LofiVinylDisc(isPlaying: Boolean) {
    val angle = if (isPlaying) {
        val inf = rememberInfiniteTransition(label = "vinylSpin")
        val a by inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "vinylAngle",
        )
        a
    } else {
        0f
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .graphicsLayer { rotationZ = angle }
            .clip(CircleShape)
            .background(Color(0xFF0F172A))
            .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Album,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(34.dp),
        )
    }
}

@Composable
fun LofiEqualizerBars(
    color: Color,
    barHeightDp: Int = 12,
) {
    val inf = rememberInfiniteTransition(label = "lofiEq")
    val b1 by inf.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "eq1",
    )
    val b2 by inf.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "eq2",
    )
    val b3 by inf.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(380), RepeatMode.Reverse),
        label = "eq3",
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(barHeightDp.dp),
    ) {
        listOf(b1, b2, b3).forEach { scale ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(barHeightDp.dp)
                    .graphicsLayer {
                        scaleY = scale
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                    }
                    .clip(RoundedCornerShape(2.dp))
                    .background(color),
            )
        }
    }
}

private fun formatSec(sec: Int): String {
    val clamped = sec.coerceAtLeast(0)
    return "%d:%02d".format(clamped / 60, clamped % 60)
}
