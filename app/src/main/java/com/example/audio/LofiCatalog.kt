package com.example.audio

import android.content.Context

enum class LofiMood(val label: String) {
    SEMUA("Semua"),
    HUJAN("Hujan"),
    FOKUS("Fokus"),
    MALAM("Malam"),
    SANTAI("Santai"),
}

enum class DrumStyle {
    BOOM_BAP,
    LAID_BACK,
    SOFT_PULSE,
    JAZZ_BRUSH,
    MINIMAL_STUDY,
}

enum class LeadVoice {
    RHODES,
    WARM_BELL,
    MUSIC_BOX,
    SOFT_FLUTE,
    TAPE_PAD,
}

data class LofiChord(
    val rootMidi: Int,
    val notesMidi: List<Int>,
)

data class LofiTrack(
    val id: String,
    val title: String,
    val subtitle: String,
    val mood: LofiMood,
    val bpm: Int,
    val keyLabel: String,
    val accentColorHex: Long,
    val secondaryColorHex: Long,
    val durationSec: Int,
    val swing: Float,
    val lowPassCutoffHz: Float,
    val wobbleDepth: Float,
    val drumStyle: DrumStyle,
    val leadVoice: LeadVoice,
    val defaultRain: Boolean,
    val defaultVinyl: Boolean,
    val chords: List<LofiChord>,
    val melodySteps: List<Int>, // index into current chord + octave shifts; -1 = rest
    val melodyOctave: Int = 12,
) {
    val formattedDuration: String
        get() {
            val m = durationSec / 60
            val s = durationSec % 60
            return "%d:%02d".format(m, s)
        }
}

object LofiCatalog {
    val tracks: List<LofiTrack> = listOf(
        LofiTrack(
            id = "hujan_sore",
            title = "Hujan Sore di Kantor",
            subtitle = "Rhodes hangat • rintik jendela & piringan hitam",
            mood = LofiMood.HUJAN,
            bpm = 72,
            keyLabel = "C Maj",
            accentColorHex = 0xFF38BDF8,
            secondaryColorHex = 0xFF1E3A5F,
            durationSec = 160,
            swing = 0.08f,
            lowPassCutoffHz = 1950f,
            wobbleDepth = 0.0022f,
            drumStyle = DrumStyle.BOOM_BAP,
            leadVoice = LeadVoice.RHODES,
            defaultRain = true,
            defaultVinyl = true,
            chords = listOf(
                LofiChord(53, listOf(60, 64, 67, 69)), // Fmaj7
                LofiChord(52, listOf(59, 62, 67, 71)), // Em7
                LofiChord(50, listOf(57, 60, 64, 69)), // Dm9
                LofiChord(48, listOf(55, 59, 62, 64)), // Cmaj9
            ),
            melodySteps = listOf(0, -1, 2, 3, -1, 1, -1, 0, -1, 3, 2, -1, 1, -1, 0, -1),
        ),
        LofiTrack(
            id = "kopi_tengah_malam",
            title = "Kopi Susu Tengah Malam",
            subtitle = "Groove pelan • bass dalam & aroma espresso",
            mood = LofiMood.MALAM,
            bpm = 66,
            keyLabel = "A Min",
            accentColorHex = 0xFFA78BFA,
            secondaryColorHex = 0xFF312E81,
            durationSec = 175,
            swing = 0.11f,
            lowPassCutoffHz = 1600f,
            wobbleDepth = 0.0030f,
            drumStyle = DrumStyle.LAID_BACK,
            leadVoice = LeadVoice.RHODES,
            defaultRain = false,
            defaultVinyl = true,
            chords = listOf(
                LofiChord(45, listOf(55, 60, 64, 67)), // Am7
                LofiChord(50, listOf(57, 60, 65, 69)), // Dm7
                LofiChord(43, listOf(53, 59, 62, 67)), // G13
                LofiChord(48, listOf(55, 59, 64, 67)), // Cmaj7
            ),
            melodySteps = listOf(2, -1, -1, 1, 0, -1, 3, -1, 1, -1, 2, -1, 0, -1, -1, -1),
        ),
        LofiTrack(
            id = "fokus_coding",
            title = "Fokus Coding & Skripsi",
            subtitle = "Minimalis tenang • ritme stabil tanpa distraksi",
            mood = LofiMood.FOKUS,
            bpm = 76,
            keyLabel = "D Maj",
            accentColorHex = 0xFF34D399,
            secondaryColorHex = 0xFF064E3B,
            durationSec = 190,
            swing = 0.04f,
            lowPassCutoffHz = 2150f,
            wobbleDepth = 0.0014f,
            drumStyle = DrumStyle.MINIMAL_STUDY,
            leadVoice = LeadVoice.WARM_BELL,
            defaultRain = false,
            defaultVinyl = true,
            chords = listOf(
                LofiChord(50, listOf(57, 61, 64, 66)), // Dmaj9
                LofiChord(47, listOf(54, 57, 61, 62)), // Bm9
                LofiChord(52, listOf(59, 62, 64, 67)), // Em7
                LofiChord(45, listOf(55, 59, 61, 64)), // A9
            ),
            melodySteps = listOf(0, -1, 1, -1, 3, -1, 2, -1, 1, -1, 0, -1, 2, -1, 3, -1),
        ),
        LofiTrack(
            id = "senja_jakarta",
            title = "Senja di Sudut Kota",
            subtitle = "Nuansa oranye sore • flute lembut & chord jazz",
            mood = LofiMood.SANTAI,
            bpm = 80,
            keyLabel = "Eb Maj",
            accentColorHex = 0xFFFB923C,
            secondaryColorHex = 0xFF7C2D12,
            durationSec = 165,
            swing = 0.10f,
            lowPassCutoffHz = 2300f,
            wobbleDepth = 0.0018f,
            drumStyle = DrumStyle.JAZZ_BRUSH,
            leadVoice = LeadVoice.SOFT_FLUTE,
            defaultRain = false,
            defaultVinyl = true,
            chords = listOf(
                LofiChord(51, listOf(58, 62, 65, 67)), // Ebmaj9
                LofiChord(48, listOf(55, 58, 62, 63)), // Cm9
                LofiChord(53, listOf(60, 63, 67, 68)), // Fm9
                LofiChord(46, listOf(56, 60, 62, 65)), // Bb9
            ),
            melodySteps = listOf(3, -1, 2, 1, -1, 0, -1, 2, 3, -1, 1, -1, 2, -1, 0, -1),
        ),
        LofiTrack(
            id = "gerimis_pagi",
            title = "Gerimis Pagi & Teh Hangat",
            subtitle = "Cerah lembut • denting kotak musik di beranda",
            mood = LofiMood.HUJAN,
            bpm = 82,
            keyLabel = "G Maj",
            accentColorHex = 0xFF2DD4BF,
            secondaryColorHex = 0xFF115E59,
            durationSec = 155,
            swing = 0.06f,
            lowPassCutoffHz = 2450f,
            wobbleDepth = 0.0012f,
            drumStyle = DrumStyle.SOFT_PULSE,
            leadVoice = LeadVoice.MUSIC_BOX,
            defaultRain = true,
            defaultVinyl = false,
            chords = listOf(
                LofiChord(55, listOf(62, 66, 69, 71)), // Gmaj9
                LofiChord(52, listOf(59, 62, 66, 67)), // Em9
                LofiChord(48, listOf(55, 59, 62, 64)), // Cmaj9
                LofiChord(50, listOf(57, 60, 64, 66)), // D13
            ),
            melodySteps = listOf(0, 2, -1, 3, -1, 2, 1, -1, 0, -1, 3, 2, -1, 1, -1, -1),
        ),
        LofiTrack(
            id = "teras_rooftop",
            title = "Angin Rooftop Malam",
            subtitle = "Ambience luas • pad analog menenangkan pikiran",
            mood = LofiMood.MALAM,
            bpm = 62,
            keyLabel = "F Min",
            accentColorHex = 0xFF818CF8,
            secondaryColorHex = 0xFF1E1B4B,
            durationSec = 185,
            swing = 0.05f,
            lowPassCutoffHz = 1480f,
            wobbleDepth = 0.0034f,
            drumStyle = DrumStyle.SOFT_PULSE,
            leadVoice = LeadVoice.TAPE_PAD,
            defaultRain = true,
            defaultVinyl = true,
            chords = listOf(
                LofiChord(41, listOf(56, 60, 63, 67)), // Fm9
                LofiChord(46, listOf(56, 61, 65, 68)), // Bbm7
                LofiChord(39, listOf(55, 58, 61, 65)), // Eb9
                LofiChord(44, listOf(56, 60, 63, 67)), // Abmaj7
            ),
            melodySteps = listOf(0, -1, -1, 2, -1, -1, 3, -1, 1, -1, -1, 2, -1, -1, 0, -1),
        ),
        LofiTrack(
            id = "istirahat_siang",
            title = "Istirahat Siang Santai",
            subtitle = "Ayunan santai • cocok sambil ngopi di kafe",
            mood = LofiMood.SANTAI,
            bpm = 74,
            keyLabel = "Bb Maj",
            accentColorHex = 0xFFFBBF24,
            secondaryColorHex = 0xFF78350F,
            durationSec = 160,
            swing = 0.12f,
            lowPassCutoffHz = 2100f,
            wobbleDepth = 0.0020f,
            drumStyle = DrumStyle.JAZZ_BRUSH,
            leadVoice = LeadVoice.RHODES,
            defaultRain = false,
            defaultVinyl = true,
            chords = listOf(
                LofiChord(46, listOf(58, 62, 65, 69)), // Bbmaj7
                LofiChord(43, listOf(55, 58, 62, 65)), // Gm7
                LofiChord(48, listOf(58, 60, 63, 67)), // Cm7
                LofiChord(41, listOf(57, 60, 63, 67)), // F9
            ),
            melodySteps = listOf(1, -1, 3, -1, 2, 1, -1, 0, -1, 2, -1, 3, 1, -1, 0, -1),
        ),
        LofiTrack(
            id = "meja_perpustakaan",
            title = "Meja Sudut Perpustakaan",
            subtitle = "Deep work • chord bersih & ketukan lembut",
            mood = LofiMood.FOKUS,
            bpm = 70,
            keyLabel = "C Min",
            accentColorHex = 0xFF60A5FA,
            secondaryColorHex = 0xFF1E3A8A,
            durationSec = 195,
            swing = 0.06f,
            lowPassCutoffHz = 1850f,
            wobbleDepth = 0.0018f,
            drumStyle = DrumStyle.MINIMAL_STUDY,
            leadVoice = LeadVoice.WARM_BELL,
            defaultRain = true,
            defaultVinyl = true,
            chords = listOf(
                LofiChord(48, listOf(55, 58, 62, 63)), // Cm9
                LofiChord(44, listOf(55, 60, 63, 67)), // Abmaj7
                LofiChord(46, listOf(58, 62, 65, 67)), // Bb6
                LofiChord(43, listOf(55, 59, 62, 65)), // G7
            ),
            melodySteps = listOf(2, -1, 0, -1, 3, -1, 1, -1, 2, -1, 3, -1, 0, -1, 1, -1),
        ),
        LofiTrack(
            id = "begadang_proyek",
            title = "Lembur & Ide Baru",
            subtitle = "Tape nostalgia • nada melankolis yang menenangkan",
            mood = LofiMood.MALAM,
            bpm = 68,
            keyLabel = "E Min",
            accentColorHex = 0xFFF472B6,
            secondaryColorHex = 0xFF831843,
            durationSec = 170,
            swing = 0.09f,
            lowPassCutoffHz = 1520f,
            wobbleDepth = 0.0036f,
            drumStyle = DrumStyle.BOOM_BAP,
            leadVoice = LeadVoice.SOFT_FLUTE,
            defaultRain = false,
            defaultVinyl = true,
            chords = listOf(
                LofiChord(40, listOf(55, 59, 62, 66)), // Em9
                LofiChord(48, listOf(55, 59, 64, 67)), // Cmaj7
                LofiChord(45, listOf(55, 57, 60, 64)), // Am7
                LofiChord(47, listOf(54, 57, 63, 66)), // B7b9-ish cozy
            ),
            melodySteps = listOf(3, -1, 1, -1, 2, -1, 0, -1, -1, 3, 2, -1, 1, -1, 0, -1),
        ),
        LofiTrack(
            id = "sore_di_taman",
            title = "Sore Tenang di Taman",
            subtitle = "Akustik lo-fi • angin sepoi & nada kotak musik",
            mood = LofiMood.SANTAI,
            bpm = 78,
            keyLabel = "F Maj",
            accentColorHex = 0xFF4ADE80,
            secondaryColorHex = 0xFF14532D,
            durationSec = 165,
            swing = 0.07f,
            lowPassCutoffHz = 2250f,
            wobbleDepth = 0.0015f,
            drumStyle = DrumStyle.LAID_BACK,
            leadVoice = LeadVoice.MUSIC_BOX,
            defaultRain = false,
            defaultVinyl = false,
            chords = listOf(
                LofiChord(53, listOf(60, 64, 67, 69)), // Fmaj9
                LofiChord(50, listOf(57, 60, 64, 65)), // Dm9
                LofiChord(46, listOf(53, 57, 60, 62)), // Bbmaj9
                LofiChord(48, listOf(55, 58, 62, 64)), // C9
            ),
            melodySteps = listOf(0, -1, 2, 1, -1, 3, -1, 2, 0, -1, 1, -1, 3, -1, 2, -1),
        ),
    )

    fun byId(id: String): LofiTrack = tracks.firstOrNull { it.id == id } ?: tracks.first()
}

data class LofiPrefsSnapshot(
    val trackId: String = LofiCatalog.tracks.first().id,
    val volume: Float = 0.65f,
    val rainEnabled: Boolean = true,
    val vinylEnabled: Boolean = true,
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
        return LofiPrefsSnapshot(
            trackId = p.getString(KEY_TRACK_ID, first.id).orEmpty().ifBlank { first.id },
            volume = p.getFloat(KEY_VOLUME, 0.65f).coerceIn(0f, 1f),
            rainEnabled = p.getBoolean(KEY_RAIN, first.defaultRain),
            vinylEnabled = p.getBoolean(KEY_VINYL, first.defaultVinyl),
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
