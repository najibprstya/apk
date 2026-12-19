package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ZoneAllColor
import com.example.ui.theme.ZoneCafeColor
import com.example.ui.theme.ZoneCommandColor
import com.example.ui.theme.ZoneGameColor
import com.example.ui.theme.ZoneLobbyColor
import com.example.ui.theme.ZoneMusicColor
import com.example.ui.theme.ZonePoolColor
import com.example.ui.theme.ZoneServerColor
import com.example.ui.theme.ZoneWorkColor

enum class OfficeZone(
    val id: String,
    val label: String,
    val bannerTitle: String,
    val floor: Int,
    val badgeColor: Color,
    val accentHex: Long,
    val focusCenterX: Float,
    val focusCenterY: Float,
    val focusZoom: Float,
) {
    SEMUA("ALL", "Semua", "KANTOR MUSENG", 0, ZoneAllColor, 0xFF6366F1, 0f, 0f, 1.0f),
    COMMAND("COMMAND", "Command Center", "COMMAND CENTER", 2, ZoneCommandColor, 0xFF2563EB, 2.2f, 2.5f, 1.48f),
    KERJA("KERJA", "Ruang Kerja", "RUANG KERJA", 2, ZoneWorkColor, 0xFF14B8A6, 2.2f, 6.8f, 1.48f),
    SERVER("SERVER", "Server & Lab", "SERVER LAB", 2, ZoneServerColor, 0xFF475569, 6.6f, 2.4f, 1.52f),
    LOBBY("LOBBY", "Lobby Utama", "LOBBY MUSENG", 1, ZoneLobbyColor, 0xFFEC4899, 2.6f, 7.6f, 1.42f),
    KAFE("KAFE", "Kafe & Lounge", "KAFE LOUNGE", 1, ZoneCafeColor, 0xFFD97706, 2.6f, 3.0f, 1.42f),
    KOLAM("KOLAM", "Kolam & Taman", "KOLAM & TAMAN", 1, ZonePoolColor, 0xFF06B6D4, 7.8f, 6.2f, 1.42f),
    MUSIK("MUSIK", "Studio Musik", "STUDIO MUSIK", 3, ZoneMusicColor, 0xFFEA580C, 2.0f, 2.4f, 1.55f),
    GAME("GAME", "Game & Bioskop", "GAME & CINEMA", 3, ZoneGameColor, 0xFF8B5CF6, 2.0f, 6.6f, 1.55f);

    companion object {
        val roomZones: List<OfficeZone> = entries.filter { it != SEMUA }
        fun fromId(id: String?): OfficeZone = entries.firstOrNull { it.id == id } ?: LOBBY
    }
}

enum class LightingMode(val label: String) {
    AUTO("Otomatis"),
    PAGI("Pagi"),
    SIANG("Siang"),
    SORE("Sore"),
    MALAM("Malam"),
}

enum class ResolvedPhase(val label: String, val isDark: Boolean) {
    PAGI("Pagi", false),
    SIANG("Siang", false),
    SORE("Sore", false),
    MALAM("Malam", true),
}

data class AccountSlot(
    val id: Int,
    val name: String,
    val url: String,
    val zone: OfficeZone,
    val isFavorite: Boolean,
    val shirtColorHex: Long,
    val hairColorHex: Long,
    val skinToneHex: Long,
    val roleLabel: String,
)

data class NewsHeadline(
    val title: String,
    val source: String,
    val link: String = "",
)

data class UrlPreset(
    val label: String,
    val url: String,
    val shortHost: String,
    val accentColor: Color,
)

val DEFAULT_URL_PRESETS = listOf(
    UrlPreset("WhatsApp", "https://web.whatsapp.com", "web.whatsapp.com", Color(0xFF16A34A)),
    UrlPreset("Telegram", "https://web.telegram.org", "web.telegram.org", Color(0xFF0EA5E9)),
    UrlPreset("Discord", "https://discord.com/app", "discord.com", Color(0xFF5865F2)),
    UrlPreset("Instagram", "https://www.instagram.com", "instagram.com", Color(0xFFE1306C)),
    UrlPreset("TikTok", "https://www.tiktok.com", "tiktok.com", Color(0xFF0F172A)),
    UrlPreset("X", "https://x.com", "x.com", Color(0xFF334155)),
    UrlPreset("YouTube", "https://m.youtube.com", "youtube.com", Color(0xFFDC2626)),
    UrlPreset("Gmail", "https://mail.google.com", "mail.google.com", Color(0xFFEA4335)),
)

val OUTFIT_PALETTE = listOf(
    0xFF4F46E5L,
    0xFFEC4899L,
    0xFF0EA5E9L,
    0xFF10B981L,
    0xFFF59E0BL,
    0xFF8B5CF6L,
    0xFFEF4444L,
    0xFF14B8A6L,
    0xFFEA580CL,
    0xFF334155L,
)
