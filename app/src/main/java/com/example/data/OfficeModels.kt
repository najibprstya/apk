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
    COMMAND("COMMAND", "Command Center", "COMMAND CENTER", 2, ZoneCommandColor, 0xFF2563EB, 5.7f, 8.6f, 1.48f),
    KERJA("KERJA", "Ruang Kerja", "RUANG KERJA", 2, ZoneWorkColor, 0xFF14B8A6, 5.7f, 3.3f, 1.48f),
    SERVER("SERVER", "Server & Lab", "SERVER LAB", 2, ZoneServerColor, 0xFF475569, 5.7f, 1.0f, 1.56f),
    LOBBY("LOBBY", "Lobby Utama", "LOBBY MUSENG", 1, ZoneLobbyColor, 0xFFEC4899, 9.5f, 5.3f, 1.44f),
    KAFE("KAFE", "Kafe & Lounge", "KAFE LOUNGE", 1, ZoneCafeColor, 0xFFD97706, 9.5f, 8.6f, 1.44f),
    KOLAM("KOLAM", "Kolam & Taman", "KOLAM & TAMAN", 1, ZonePoolColor, 0xFF06B6D4, 9.5f, 1.8f, 1.46f),
    MUSIK("MUSIK", "Studio Musik", "STUDIO MUSIK", 3, ZoneMusicColor, 0xFFEA580C, 1.9f, 8.2f, 1.52f),
    GAME("GAME", "Game & Bioskop", "GAME & CINEMA", 3, ZoneGameColor, 0xFF8B5CF6, 1.9f, 1.2f, 1.56f);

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

enum class WeatherMode(val label: String, val isOvercast: Boolean) {
    CERAH("Cerah", false),
    BERAWAN("Berawan", false),
    HUJAN("Hujan", true),
    BADAI("Badai", true),
    BERKABUT("Berkabut", true),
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

enum class BubbleKind {
    GOSSIP,
    REPLY,
    OFFICE,
}

data class CharacterBubble(
    val slotId: Int,
    val text: String,
    val tag: String,
    val kind: BubbleKind,
    val shownAtMs: Long,
    val durationMs: Long = 6500L,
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
