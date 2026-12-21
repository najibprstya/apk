package com.example.audio

import android.content.Context
import androidx.annotation.RawRes
import com.example.R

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
    @RawRes val rawResId: Int,
    val mood: LofiMood,
    val badgeLabel: String,
    val licenseLabel: String,
    val accentColorHex: Long,
    val secondaryColorHex: Long,
    val durationSec: Int,
    val defaultRain: Boolean = false,
    val defaultVinyl: Boolean = false,
) {
    val formattedDuration: String
        get() {
            val m = durationSec / 60
            val s = durationSec % 60
            return "%d:%02d".format(m, s)
        }
}

object LofiCatalog {
    /**
     * Downloaded & bundled offline Creative Commons lofi tracks (stored in res/raw/).
     * Works 100% offline with zero live-streaming lag or buffering.
     */
    val tracks: List<LofiTrack> = listOf(
        LofiTrack(
            id = "offline_early_evening",
            title = "Early Evening",
            artist = "Lee Rosevere",
            subtitle = "Alunan senja hangat & tenang • CC BY-NC 4.0",
            rawResId = R.raw.lofi_early_evening,
            mood = LofiMood.SANTAI,
            badgeLabel = "OFFLINE",
            licenseLabel = "CC BY-NC 4.0",
            accentColorHex = 0xFFFB923C,
            secondaryColorHex = 0xFF9A3412,
            durationSec = 147,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "offline_morning_sun",
            title = "Morning Sun",
            artist = "Lee Rosevere",
            subtitle = "Nuansa pagi lembut untuk fokus kerja • CC BY-NC 4.0",
            rawResId = R.raw.lofi_morning_sun,
            mood = LofiMood.FOKUS,
            badgeLabel = "OFFLINE",
            licenseLabel = "CC BY-NC 4.0",
            accentColorHex = 0xFF34D399,
            secondaryColorHex = 0xFF065F46,
            durationSec = 165,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "offline_feelings_dreams",
            title = "Feelings, Memories, Dreams",
            artist = "Lee Rosevere",
            subtitle = "Melodi hujan & nostalgia santai • CC BY-NC 4.0",
            rawResId = R.raw.lofi_feelings_dreams,
            mood = LofiMood.HUJAN,
            badgeLabel = "OFFLINE",
            licenseLabel = "CC BY-NC 4.0",
            accentColorHex = 0xFF38BDF8,
            secondaryColorHex = 0xFF1E3A5F,
            durationSec = 146,
            defaultRain = true,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "offline_chasing_fireflies",
            title = "Chasing Fireflies",
            artist = "Lee Rosevere",
            subtitle = "Suasana malam syahdu & damai • CC BY-NC 4.0",
            rawResId = R.raw.lofi_chasing_fireflies,
            mood = LofiMood.MALAM,
            badgeLabel = "OFFLINE",
            licenseLabel = "CC BY-NC 4.0",
            accentColorHex = 0xFFA78BFA,
            secondaryColorHex = 0xFF312E81,
            durationSec = 149,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "offline_what_did_i_miss",
            title = "What Did I Miss",
            artist = "Lee Rosevere",
            subtitle = "Beat ringan buat teman nugas • CC BY-NC 4.0",
            rawResId = R.raw.lofi_what_did_i_miss,
            mood = LofiMood.FOKUS,
            badgeLabel = "OFFLINE",
            licenseLabel = "CC BY-NC 4.0",
            accentColorHex = 0xFF4ADE80,
            secondaryColorHex = 0xFF14532D,
            durationSec = 124,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "offline_life_is_strange",
            title = "Life Is Strange",
            artist = "Lee Rosevere",
            subtitle = "Chill atmosferik sore hari • CC BY-NC 4.0",
            rawResId = R.raw.lofi_life_is_strange,
            mood = LofiMood.SANTAI,
            badgeLabel = "OFFLINE",
            licenseLabel = "CC BY-NC 4.0",
            accentColorHex = 0xFFF472B6,
            secondaryColorHex = 0xFF831843,
            durationSec = 137,
            defaultRain = false,
            defaultVinyl = false,
        ),
        LofiTrack(
            id = "offline_tame_the_beast",
            title = "Tame The Beast",
            artist = "Lofi Lion",
            subtitle = "Beat lofi hip-hop malam santai • CC BY 4.0",
            rawResId = R.raw.lofi_tame_the_beast,
            mood = LofiMood.MALAM,
            badgeLabel = "OFFLINE",
            licenseLabel = "CC BY 4.0",
            accentColorHex = 0xFF818CF8,
            secondaryColorHex = 0xFF1E1B4B,
            durationSec = 174,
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
