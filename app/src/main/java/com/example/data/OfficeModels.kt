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
    COMMAND("COMMAND", "Command & Meeting", "MEETING & COMMAND", 1, ZoneCommandColor, 0xFF2563EB, 18.8f, 8.6f, 1.48f),
    KERJA("KERJA", "Ruang Kerja", "OPEN WORKSPACE", 1, ZoneWorkColor, 0xFF14B8A6, 16.5f, 3.0f, 1.46f),
    SERVER("SERVER", "Server & Lab", "SERVER LAB", 1, ZoneServerColor, 0xFF475569, 4.7f, 3.0f, 1.56f),
    LOBBY("LOBBY", "Lobby & Lounge", "LOBBY MUSENG", 1, ZoneLobbyColor, 0xFFEC4899, 19.6f, 14.8f, 1.45f),
    TOILET("TOILET", "Kamar Mandi", "KAMAR MANDI", 1, Color(0xFF0284C7), 0xFF0284C7, 7.8f, 3.0f, 1.56f),
    KAFE("KAFE", "Kopi & Barista", "KOPI & BARISTA", 1, ZoneCafeColor, 0xFFD97706, 12.1f, 15.0f, 1.52f),
    KOLAM("KOLAM", "Kolam & Taman", "REFLECTION POOL", 1, ZonePoolColor, 0xFF06B6D4, -3.1f, 12.0f, 1.42f),
    CHILL("CHILL", "Chill & Billiard", "CHILL & BILLIARD", 1, Color(0xFF10B981), 0xFF10B981, 4.4f, 14.9f, 1.50f),
    MUSIK("MUSIK", "Fokus & Musik", "RUANG FOKUS", 1, ZoneMusicColor, 0xFFEA580C, 3.0f, 8.8f, 1.50f),
    GAME("GAME", "Istirahat & Nap", "RUANG ISTIRAHAT", 1, ZoneGameColor, 0xFF8B5CF6, 2.0f, 3.0f, 1.52f);

    companion object {
        val roomZones: List<OfficeZone> = entries.filter { it != SEMUA }
        fun fromId(id: String?): OfficeZone = entries.firstOrNull { it.id == id } ?: LOBBY
    }
}

enum class CharacterActivity {
    WALKING,
    BILLIARD,
    COFFEE,
    SWIMMING,
    WORKING,
    TOILET,
    CHATTING,
    NAPPING,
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
    val museAiLinked: Boolean = false,
    val museAiHandle: String = "",
)

data class ChatMessage(
    val id: String,
    val slotId: Int,
    val isFromUser: Boolean,
    val text: String,
    val timestampText: String,
    val timestampMs: Long,
    val isError: Boolean = false,
)

data class NewsHeadline(
    val title: String,
    val source: String,
    val link: String = "",
    val publishedAtMs: Long = 0L,
    val publishedLabel: String = "24 jam terakhir",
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
    UrlPreset("Muse AI", "https://muse.ai", "muse.ai", Color(0xFF4F46E5)),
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
