package com.example.audio

import android.content.Context

enum class LofiMood(val label: String) {
    SEMUA("Semua"),
    HUJAN("Hujan"),
    FOKUS("Fokus"),
    MALAM("Malam"),
    SANTAI("Santai"),
}

data class LofiTrack(
    val id: String,
    val title: String,
    val artist: String,
    val subtitle: String,
    val youtubeVideoId: String,
    val mood: LofiMood,
    val isLive: Boolean,
    val badgeLabel: String,
    val accentColorHex: Long,
    val secondaryColorHex: Long,
    val durationSec: Int = 0,
    val defaultRain: Boolean = false,
    val defaultVinyl: Boolean = false,
) {
    val youtubeUrl: String
        get() = "https://www.youtube.com/watch?v=$youtubeVideoId"

    val formattedDuration: String
        get() = if (isLive) {
            "LIVE"
        } else if (durationSec > 0) {
            val m = durationSec / 60
            val s = durationSec % 60
            "%d:%02d".format(m, s)
        } else {
            "YT"
        }
}

object LofiCatalog {
    /**
     * Curated famous & viral YouTube lofi radios and classic tracks.
     * Played directly via the embedded YouTube IFrame Player API.
     */
    val tracks: List<LofiTrack> = listOf(
        LofiTrack(
            id = "yt_lofi_girl_study",
            title = "lofi hip hop radio - relax/study",
            artist = "Lofi Girl",
            subtitle = "Radio lofi paling ikonik di dunia • 24/7 Live",
            youtubeVideoId = "jfKfPfyJRdk",
            mood = LofiMood.FOKUS,
            isLive = true,
            badgeLabel = "LIVE 24/7",
            accentColorHex = 0xFF34D399,
            secondaryColorHex = 0xFF065F46,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "yt_chillhop_radio",
            title = "Chillhop Radio - jazzy lofi beats",
            artist = "Chillhop Music",
            subtitle = "Beat jazz & hip-hop lembut paling viral • 24/7 Live",
            youtubeVideoId = "5yx6BWlEVcY",
            mood = LofiMood.FOKUS,
            isLive = true,
            badgeLabel = "LIVE 24/7",
            accentColorHex = 0xFFFB923C,
            secondaryColorHex = 0xFF9A3412,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "yt_lofi_girl_sad_rain",
            title = "sad lofi radio - rainy days",
            artist = "Lofi Girl",
            subtitle = "Nuansa hujan melankolis & hangat • 24/7 Live",
            youtubeVideoId = "rFZHOHl-L8A",
            mood = LofiMood.HUJAN,
            isLive = true,
            badgeLabel = "LIVE 24/7",
            accentColorHex = 0xFF38BDF8,
            secondaryColorHex = 0xFF1E3A5F,
            defaultRain = true,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "yt_lofi_girl_synthwave",
            title = "synthwave radio - chill/game",
            artist = "Lofi Girl",
            subtitle = "Vibe malam neon retro & fokus ngoding • 24/7 Live",
            youtubeVideoId = "4xDzrJKXOOY",
            mood = LofiMood.MALAM,
            isLive = true,
            badgeLabel = "LIVE 24/7",
            accentColorHex = 0xFFA78BFA,
            secondaryColorHex = 0xFF312E81,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "yt_lofi_girl_asian",
            title = "asian lofi radio - relax/study",
            artist = "Lofi Girl",
            subtitle = "Atmosfer Kyoto & alunan instrumen Asia • 24/7 Live",
            youtubeVideoId = "1Tl2FtV06qo",
            mood = LofiMood.SANTAI,
            isLive = true,
            badgeLabel = "LIVE 24/7",
            accentColorHex = 0xFFF472B6,
            secondaryColorHex = 0xFF831843,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "yt_lofi_girl_jazz",
            title = "jazz lofi radio - chill/study",
            artist = "Lofi Girl",
            subtitle = "Suasana kafe jazz malam santai • 24/7 Live",
            youtubeVideoId = "E2vONfzoyRI",
            mood = LofiMood.SANTAI,
            isLive = true,
            badgeLabel = "LIVE 24/7",
            accentColorHex = 0xFFFBBF24,
            secondaryColorHex = 0xFF78350F,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "yt_nujabes_aruarian",
            title = "Aruarian Dance",
            artist = "Nujabes",
            subtitle = "Legenda lofi & OST Samurai Champloo",
            youtubeVideoId = "qYcoJpqCha4",
            mood = LofiMood.SANTAI,
            isLive = false,
            badgeLabel = "KLASIK",
            accentColorHex = 0xFF2DD4BF,
            secondaryColorHex = 0xFF115E59,
            durationSec = 250,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "yt_jinsang_affection",
            title = "Affection",
            artist = "Jinsang",
            subtitle = "Anthem klasik lofi hip-hop paling ikonik",
            youtubeVideoId = "NAkZ8gUXcIE",
            mood = LofiMood.HUJAN,
            isLive = false,
            badgeLabel = "VIRAL",
            accentColorHex = 0xFF60A5FA,
            secondaryColorHex = 0xFF1E3A8A,
            durationSec = 109,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "yt_wys_snowman",
            title = "Snowman",
            artist = "WYS • Lofi Girl",
            subtitle = "Lagu andalan 1 A.M Study Session",
            youtubeVideoId = "1P5BSm_oFJg",
            mood = LofiMood.MALAM,
            isLive = false,
            badgeLabel = "VIRAL",
            accentColorHex = 0xFF818CF8,
            secondaryColorHex = 0xFF1E1B4B,
            durationSec = 188,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "yt_idealism_controlla",
            title = "Controlla",
            artist = "Idealism",
            subtitle = "Dari EP legendaris Rainy Evening",
            youtubeVideoId = "LkhPi6J5Xg0",
            mood = LofiMood.FOKUS,
            isLive = false,
            badgeLabel = "KLASIK",
            accentColorHex = 0xFF4ADE80,
            secondaryColorHex = 0xFF14532D,
            durationSec = 158,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "yt_potsu_just_friends",
            title = "just friends",
            artist = "potsu",
            subtitle = "Track lofi viral favorit untuk santai & hujan",
            youtubeVideoId = "qOif_ni_9zc",
            mood = LofiMood.HUJAN,
            isLive = false,
            badgeLabel = "VIRAL",
            accentColorHex = 0xFF38BDF8,
            secondaryColorHex = 0xFF0C4A6E,
            durationSec = 152,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "yt_kudasaibeats_girl",
            title = "The Girl I Haven't Met",
            artist = "Kudasaibeats",
            subtitle = "Melodi piano malam yang paling viral di YouTube",
            youtubeVideoId = "u125ed06cAA",
            mood = LofiMood.MALAM,
            isLive = false,
            badgeLabel = "VIRAL",
            accentColorHex = 0xFFE879F9,
            secondaryColorHex = 0xFF581C87,
            durationSec = 180,
            defaultRain = false,
            defaultVinyl = false,
        ),
    )

    fun byId(id: String): LofiTrack = tracks.firstOrNull { it.id == id } ?: tracks.first()
}

data class LofiPrefsSnapshot(
    val trackId: String = LofiCatalog.tracks.first().id,
    val volume: Float = 0.72f,
    val rainEnabled: Boolean = false,
    val vinylEnabled: Boolean = false,
    val shuffle: Boolean = false,
    val repeatOne: Boolean = false,
)

object LofiPrefsRepository {
    private const val PREFS = "museng_lofi_prefs"
    private const val KEY_TRACK_ID = "track_id"
    private const val KEY_VOLUME = "volume"
    private const val KEY_RAIN = "rain"
    private const val KEY_VINYL = "vinyl"
    private const val KEY_SHUFFLE = "shuffle"
    private const val KEY_REPEAT = "repeat_one"

    fun load(context: Context): LofiPrefsSnapshot {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val first = LofiCatalog.tracks.first()
        val savedId = p.getString(KEY_TRACK_ID, first.id).orEmpty()
        // Smoothly migrate old synthesized track IDs to the new YouTube catalog
        val validId = if (LofiCatalog.tracks.any { it.id == savedId }) savedId else first.id
        return LofiPrefsSnapshot(
            trackId = validId,
            volume = p.getFloat(KEY_VOLUME, 0.72f).coerceIn(0f, 1f),
            rainEnabled = p.getBoolean(KEY_RAIN, false),
            vinylEnabled = p.getBoolean(KEY_VINYL, false),
            shuffle = p.getBoolean(KEY_SHUFFLE, false),
            repeatOne = p.getBoolean(KEY_REPEAT, false),
        )
    }

    fun save(context: Context, snap: LofiPrefsSnapshot) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_TRACK_ID, snap.trackId)
            .putFloat(KEY_VOLUME, snap.volume.coerceIn(0f, 1f))
            .putBoolean(KEY_RAIN, snap.rainEnabled)
            .putBoolean(KEY_VINYL, snap.vinylEnabled)
            .putBoolean(KEY_SHUFFLE, snap.shuffle)
            .putBoolean(KEY_REPEAT, snap.repeatOne)
            .apply()
    }
}
