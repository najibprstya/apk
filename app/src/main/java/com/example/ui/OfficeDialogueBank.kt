package com.example.ui

import com.example.data.CharacterActivity
import com.example.data.NewsHeadline
import com.example.data.OfficeZone
import com.example.data.ResolvedPhase
import com.example.data.WeatherMode

/**
 * Live physical location snapshot reported from Office3DCanvas to OfficeViewModel
 * so two characters ONLY start a conversation when they are physically close in the same room/area.
 */
data class CharacterPresence(
    val slotId: Int,
    val x: Float,
    val y: Float,
    val zone: OfficeZone,
    val activity: CharacterActivity,
    val isToiletPose: Boolean,
)

data class DialogueTurn(
    val fromFirst: Boolean,
    val text: String,
    val tag: String,
    val durationMs: Long = 5_800L,
)

data class DialogueScenario(
    val id: String,
    val turns: List<DialogueTurn>,
)

/**
 * Rich, natural, human-like Indonesian office dialogue bank with anti-repeat memory.
 * - Room-specific small talk (KAFE, CHILL/BILLIARD, KOLAM, KERJA, COMMAND, SERVER, LOBBY, TOILET)
 * - Everyday life banter (kopi, makan siang, hujan, macet, tidur, drakor, musik, gajian, charger, AC)
 * - Varied, natural news gossip threads
 * - Realistic solo thoughts (NEVER calls out another person's name when alone!)
 */
object OfficeDialogueBank {
    private val recentIds = ArrayDeque<String>()
    private const val MAX_RECENT = 14

    fun inferZoneFromPosition(x: Float, y: Float): OfficeZone = when {
        x < 0f -> OfficeZone.KOLAM
        y < 5.72f -> when {
            x < 3.32f -> OfficeZone.CHILL // Quiet rest nook
            x < 6.32f -> OfficeZone.SERVER
            x < 9.36f -> OfficeZone.TOILET
            else -> OfficeZone.KERJA
        }
        y < 11.72f -> when {
            x >= 14.32f -> OfficeZone.COMMAND
            else -> OfficeZone.SEMUA // Central corridor / library hub
        }
        else -> when {
            x < 8.32f -> OfficeZone.CHILL
            x < 15.72f -> OfficeZone.KAFE
            else -> OfficeZone.LOBBY
        }
    }

    private fun pickFresh(candidates: List<DialogueScenario>, seed: Int): DialogueScenario {
        val fresh = candidates.filter { it.id !in recentIds }
        val pool = if (fresh.isNotEmpty()) fresh else candidates
        val chosen = pool[(seed and 0x7FFFFFFF) % pool.size]
        recentIds.addLast(chosen.id)
        while (recentIds.size > MAX_RECENT) recentIds.removeFirst()
        return chosen
    }

    fun pickPairDialogue(
        nameA: String,
        nameB: String,
        sharedZone: OfficeZone,
        actA: CharacterActivity?,
        actB: CharacterActivity?,
        phase: ResolvedPhase,
        weather: WeatherMode,
        headline: NewsHeadline?,
        seed: Int,
        preferNews: Boolean,
    ): DialogueScenario {
        // 1. Fresh natural news gossip when near each other
        if (headline != null && preferNews) {
            val shortTitle = headline.title.take(78)
            val newsScenarios = listOf(
                DialogueScenario(
                    "news_curious_${headline.source}_${seed % 5}",
                    listOf(
                        DialogueTurn(true, "Eh $nameB, tadi sempet liat berita ${headline.source} yang ini gak? \"$shortTitle\"", headline.source, 7_400L),
                        DialogueTurn(false, "Oh iya baru baca dikit tadi $nameA, menurutmu beneran bakal rame lagi?", "BALAS", 6_000L),
                        DialogueTurn(true, "Kayaknya sih iya, dari tadi pagi aja udah naik terus di beranda.", "LANJUT", 5_400L),
                    ),
                ),
                DialogueScenario(
                    "news_skeptic_${headline.source}_${seed % 5}",
                    listOf(
                        DialogueTurn(true, "$nameB, baca deh headline ${headline.source}: $shortTitle", headline.source, 7_400L),
                        DialogueTurn(false, "Seriusan? Kok aku agak kaget ya bacanya, coba cek sumber lengkapnya deh.", "BALAS", 6_000L),
                        DialogueTurn(true, "Ada di papan berita atas tuh $nameB, tinggal buka aja.", "LANJUT", 5_400L),
                    ),
                ),
                DialogueScenario(
                    "news_chill_${headline.source}_${seed % 5}",
                    listOf(
                        DialogueTurn(true, "Udah denger belum $nameB? Lagi rame nih: $shortTitle", headline.source, 7_400L),
                        DialogueTurn(false, "Pantesan $nameA, di grup temenku juga pada bahas itu dari tadi.", "BALAS", 5_800L),
                    ),
                ),
                DialogueScenario(
                    "news_amazed_${headline.source}_${seed % 5}",
                    listOf(
                        DialogueTurn(true, "Liat deh $nameB, barusan lewat dari ${headline.source}: $shortTitle", headline.source, 7_400L),
                        DialogueTurn(false, "Waduh cepet banget ya perkembangan berita sekarang, nggak nyangka.", "BALAS", 5_900L),
                        DialogueTurn(true, "Iya bener $nameB, kita pantau aja nanti sore gimana kelanjutannya.", "LANJUT", 5_200L),
                    ),
                ),
            )
            return pickFresh(newsScenarios, seed)
        }

        // 2. Activity & room-specific authentic conversations
        val roomCandidates = mutableListOf<DialogueScenario>()
        if (actA == CharacterActivity.BILLIARD || actB == CharacterActivity.BILLIARD || sharedZone == OfficeZone.CHILL) {
            roomCandidates += listOf(
                DialogueScenario(
                    "billiard_1",
                    listOf(
                        DialogueTurn(true, "Santai dulu bentar ya $nameB, bola 8-nya agak nanggung nih.", "BILLIARD", 6_000L),
                        DialogueTurn(false, "Tenang $nameA, pake sudut pantul kanan aja biar aman.", "BALAS", 5_600L),
                        DialogueTurn(true, "Nah sip, makasih saran sudutnya!", "LANJUT", 4_800L),
                    ),
                ),
                DialogueScenario(
                    "billiard_2",
                    listOf(
                        DialogueTurn(true, "Wah break kamu tadi rapi banget sih $nameB.", "BILLIARD", 5_600L),
                        DialogueTurn(false, "Hoki doang $nameA, tadi sempet meleset dikit kok.", "BALAS", 5_400L),
                    ),
                ),
                DialogueScenario(
                    "chill_sofa_1",
                    listOf(
                        DialogueTurn(true, "Sofa di sini enak banget ya $nameB, bikin males balik meja.", "CHILL", 5_900L),
                        DialogueTurn(false, "Iya nih, tapi bentar lagi aku lanjut beresin tugas dikit lagi kok.", "BALAS", 5_600L),
                    ),
                ),
                DialogueScenario(
                    "chill_sofa_2",
                    listOf(
                        DialogueTurn(true, "Lagu lofi yang diputer sekarang adem banget gak sih $nameB?", "CHILL", 5_800L),
                        DialogueTurn(false, "Bener $nameA, enak banget buat ngilangin penat abis mikir lama.", "BALAS", 5_500L),
                    ),
                ),
            )
        }

        if (actA == CharacterActivity.COFFEE || actB == CharacterActivity.COFFEE || sharedZone == OfficeZone.KAFE) {
            roomCandidates += listOf(
                DialogueScenario(
                    "kafe_1",
                    listOf(
                        DialogueTurn(true, "$nameB, aku pesen es kopi susu gula aren nih, kamu mau juga?", "KAFE", 6_000L),
                        DialogueTurn(false, "Boleh banget $nameA, yang less sugar sama less ice ya.", "BALAS", 5_600L),
                        DialogueTurn(true, "Oke siap, nanti aku bawain sekalian pas jadi.", "LANJUT", 4_900L),
                    ),
                ),
                DialogueScenario(
                    "kafe_2",
                    listOf(
                        DialogueTurn(true, "Wangi kopi barusan enak banget ya $nameB, bikin melek lagi.", "KAFE", 5_800L),
                        DialogueTurn(false, "Iya baristanya lagi nge-brew biji baru kayaknya hari ini.", "BALAS", 5_600L),
                    ),
                ),
                DialogueScenario(
                    "kafe_3",
                    listOf(
                        DialogueTurn(true, "Croissant di etalase kelihatan masih anget tuh $nameB.", "KAFE", 5_700L),
                        DialogueTurn(false, "Jangan bikin ngiler dong $nameA, baru aja niat ngurangin ngemil!", "BALAS", 5_800L),
                        DialogueTurn(true, "Haha sekali-kali gapapa lah buat mood booster.", "LANJUT", 4_900L),
                    ),
                ),
                DialogueScenario(
                    "kafe_4",
                    listOf(
                        DialogueTurn(true, "Kamu tim kopi panas apa es kopi sih $nameB?", "KAFE", 5_600L),
                        DialogueTurn(false, "Kalau cuaca adem gini enaknya panas, tapi kalau siang wajib es!", "BALAS", 5_800L),
                    ),
                ),
            )
        }

        if (actA == CharacterActivity.SWIMMING || actB == CharacterActivity.SWIMMING || sharedZone == OfficeZone.KOLAM) {
            roomCandidates += listOf(
                DialogueScenario(
                    "kolam_1",
                    listOf(
                        DialogueTurn(true, "Airnya pas banget nih $nameB, nggak terlalu dingin.", "KOLAM", 5_600L),
                        DialogueTurn(false, "Asik banget ya, lumayan buat ngilangin pegel di bahu.", "BALAS", 5_500L),
                    ),
                ),
                DialogueScenario(
                    "kolam_2",
                    listOf(
                        DialogueTurn(true, "Baru dua putaran aja udah lumayan kerasa nih napasnya.", "KOLAM", 5_600L),
                        DialogueTurn(false, "Pelan-pelan aja $nameA, abis ini kita minum hangat di kafe.", "BALAS", 5_400L),
                    ),
                ),
            )
        }

        if (sharedZone == OfficeZone.KERJA || sharedZone == OfficeZone.COMMAND) {
            roomCandidates += listOf(
                DialogueScenario(
                    "kerja_1",
                    listOf(
                        DialogueTurn(true, "$nameB, list kerjaan kamu hari ini masih banyak nggak?", "KERJA", 5_800L),
                        DialogueTurn(false, "Tinggal dua poin lagi sih $nameA, kelar habis istirahat kayaknya.", "BALAS", 5_600L),
                        DialogueTurn(true, "Mantap, kabarin aja kalau butuh bantuan cek bareng ya.", "LANJUT", 5_000L),
                    ),
                ),
                DialogueScenario(
                    "kerja_2",
                    listOf(
                        DialogueTurn(true, "Eh charger laptopku sempet kelihatan di sekitar mejamu nggak $nameB?", "KERJA", 6_000L),
                        DialogueTurn(false, "Coba cek di dekat colokan ruang meeting deh, tadi kayaknya ada.", "BALAS", 5_800L),
                        DialogueTurn(true, "Oh iya bener, nanti aku samperin. Makasih ya!", "LANJUT", 4_800L),
                    ),
                ),
                DialogueScenario(
                    "kerja_3",
                    listOf(
                        DialogueTurn(true, "Menurutmu AC ruangan ini agak kedinginan nggak sih $nameB?", "KERJA", 5_800L),
                        DialogueTurn(false, "Iya lumayan, makanya aku selalu sedia jaket tipis di tas.", "BALAS", 5_600L),
                    ),
                ),
                DialogueScenario(
                    "kerja_4",
                    listOf(
                        DialogueTurn(true, "Aku baru nemu ide lumayan oke nih buat project minggu ini.", "KERJA", 5_800L),
                        DialogueTurn(false, "Oh ya? Coba ceritain garis besarnya dulu dong $nameA.", "BALAS", 5_500L),
                        DialogueTurn(true, "Bentar ya aku rapihin catatannya dulu biar gampang dijelasin.", "LANJUT", 5_200L),
                    ),
                ),
            )
        }

        if (sharedZone == OfficeZone.SERVER) {
            roomCandidates += listOf(
                DialogueScenario(
                    "server_1",
                    listOf(
                        DialogueTurn(true, "Suhu rak server hari ini stabil aman kan $nameB?", "SERVER", 5_800L),
                        DialogueTurn(false, "Aman $nameA, indikatornya hijau semua dari pagi.", "BALAS", 5_400L),
                    ),
                ),
            )
        }

        if (sharedZone == OfficeZone.LOBBY) {
            roomCandidates += listOf(
                DialogueScenario(
                    "lobby_1",
                    listOf(
                        DialogueTurn(true, "Tadi berangkat ke kantor macet banget nggak $nameB?", "LOBBY", 5_800L),
                        DialogueTurn(false, "Lumayan padat di perempatan, untung berangkat lebih awal dikit.", "BALAS", 5_600L),
                    ),
                ),
                DialogueScenario(
                    "lobby_2",
                    listOf(
                        DialogueTurn(true, "Area lobi hari ini kelihatan rapi banget ya $nameB.", "LOBBY", 5_600L),
                        DialogueTurn(false, "Iya, apalagi cahayanya masuk bagus banget dari kaca depan.", "BALAS", 5_500L),
                    ),
                ),
            )
        }

        // 3. Weather & time-of-day natural human banter
        val weatherCandidates = when (weather) {
            WeatherMode.HUJAN -> listOf(
                DialogueScenario(
                    "rain_1",
                    listOf(
                        DialogueTurn(true, "Hujannya awet banget ya $nameB, tadi bawa payung nggak?", "CUACA", 5_900L),
                        DialogueTurn(false, "Nggak bawa lagi $nameA, semoga ntar sore udah reda pas pulang.", "BALAS", 5_700L),
                    ),
                ),
                DialogueScenario(
                    "rain_2",
                    listOf(
                        DialogueTurn(true, "Hujan gini paling enak makan yang anget-anget nggak sih?", "CUACA", 5_800L),
                        DialogueTurn(false, "Setuju banget $nameA, mie kuah pakai telor kayaknya mantap tuh.", "BALAS", 5_600L),
                        DialogueTurn(true, "Duh jadi kepikiran beneran kan!", "LANJUT", 4_800L),
                    ),
                ),
            )
            WeatherMode.BADAI -> listOf(
                DialogueScenario(
                    "storm_1",
                    listOf(
                        DialogueTurn(true, "Barusan liat kilatnya nggak $nameB? Kenceng banget suaranya.", "CUACA", 5_800L),
                        DialogueTurn(false, "Iya kaget dikit tadi, untung kaca di sini kedap & aman.", "BALAS", 5_600L),
                    ),
                ),
            )
            WeatherMode.BERKABUT -> listOf(
                DialogueScenario(
                    "fog_1",
                    listOf(
                        DialogueTurn(true, "Lihat keluar deh $nameB, kabutnya lumayan turun hari ini.", "CUACA", 5_800L),
                        DialogueTurn(false, "Iya, vibes-nya jadi kayak lagi di Puncak ya.", "BALAS", 5_400L),
                    ),
                ),
            )
            else -> emptyList()
        }

        val timeCandidates = when (phase) {
            ResolvedPhase.PAGI -> listOf(
                DialogueScenario(
                    "pagi_1",
                    listOf(
                        DialogueTurn(true, "Pagi $nameB, udah sempet sarapan sebelum ke kantor?", "OBROLAN", 5_700L),
                        DialogueTurn(false, "Baru roti dikit aja nih $nameA, paling nanti agak siang nyari makan.", "BALAS", 5_600L),
                    ),
                ),
                DialogueScenario(
                    "pagi_2",
                    listOf(
                        DialogueTurn(true, "Tadi malam tidur cukup nggak? Kayaknya kamu seger banget pagi ini.", "OBROLAN", 5_900L),
                        DialogueTurn(false, "Lumayan nih, kemarin sengaja nggak begadang soalnya.", "BALAS", 5_500L),
                    ),
                ),
            )
            ResolvedPhase.SIANG -> listOf(
                DialogueScenario(
                    "siang_1",
                    listOf(
                        DialogueTurn(true, "$nameB, nanti makan siang ada rencana nyari di mana?", "OBROLAN", 5_700L),
                        DialogueTurn(false, "Belum kepikiran nih, aku ngikut aja kalau pada bareng.", "BALAS", 5_400L),
                        DialogueTurn(true, "Sip, ntar aku kabarin pas jam makan ya.", "LANJUT", 4_800L),
                    ),
                ),
                DialogueScenario(
                    "siang_2",
                    listOf(
                        DialogueTurn(true, "Jam segini emang rawan banget ngantuk ya $nameB.", "OBROLAN", 5_600L),
                        DialogueTurn(false, "Bener $nameA, stretching bentar sama minum air putih lumayan ngebantu.", "BALAS", 5_600L),
                    ),
                ),
            )
            ResolvedPhase.SORE -> listOf(
                DialogueScenario(
                    "sore_1",
                    listOf(
                        DialogueTurn(true, "Nggak kerasa udah sore aja ya $nameB, cepat banget hari ini.", "OBROLAN", 5_800L),
                        DialogueTurn(false, "Iya bener, padahal tadi rasanya baru banget buka laptop pagi-pagi.", "BALAS", 5_600L),
                    ),
                ),
                DialogueScenario(
                    "sore_2",
                    listOf(
                        DialogueTurn(true, "Abis pulang nanti langsung istirahat apa ada rencana keluar?", "OBROLAN", 5_800L),
                        DialogueTurn(false, "Kayaknya langsung santai di rumah aja sih $nameA, mumpung tenang.", "BALAS", 5_500L),
                    ),
                ),
            )
            ResolvedPhase.MALAM -> listOf(
                DialogueScenario(
                    "malam_1",
                    listOf(
                        DialogueTurn(true, "Masih kuat melek nggak $nameB? Udah lumayan malam nih.", "OBROLAN", 5_700L),
                        DialogueTurn(false, "Dikit lagi kelar kok $nameA, abis itu langsung rebahan.", "BALAS", 5_500L),
                    ),
                ),
            )
        }

        // 4. Universal warm everyday banter
        val everydayCandidates = listOf(
            DialogueScenario(
                "life_weekend",
                listOf(
                    DialogueTurn(true, "Akhir pekan besok ada rencana jalan ke mana $nameB?", "OBROLAN", 5_800L),
                    DialogueTurn(false, "Paling olahraga pagi bentar terus lanjut rebahan sih, kamu?", "BALAS", 5_600L),
                    DialogueTurn(true, "Sama kayaknya, butuh ngecas energi dikit minggu ini.", "LANJUT", 5_000L),
                ),
            ),
            DialogueScenario(
                "life_watch",
                listOf(
                    DialogueTurn(true, "Lagi ada tontonan atau series seru yang kamu ikutin nggak $nameB?", "OBROLAN", 5_900L),
                    DialogueTurn(false, "Ada beberapa sih di watchlist, cuma belum sempet lanjut nonton aja.", "BALAS", 5_600L),
                ),
            ),
            DialogueScenario(
                "life_water",
                listOf(
                    DialogueTurn(true, "Jangan lupa minum air putih dulu $nameB, dari tadi fokus terus.", "OBROLAN", 5_700L),
                    DialogueTurn(false, "Oh iya bener, untung diingetin! Makasih ya $nameA.", "BALAS", 5_400L),
                ),
            ),
            DialogueScenario(
                "life_sport",
                listOf(
                    DialogueTurn(true, "Punggung udah mulai pegel nih kebanyakan duduk hari ini.", "OBROLAN", 5_700L),
                    DialogueTurn(false, "Sama banget, ayo kapan-kapan jalan santai sore bareng.", "BALAS", 5_400L),
                ),
            ),
            DialogueScenario(
                "life_snack",
                listOf(
                    DialogueTurn(true, "Camilan di meja depan masih ada nggak ya $nameB?", "OBROLAN", 5_600L),
                    DialogueTurn(false, "Tadi sih masih kelihatan sisa dikit, buruan dicek deh.", "BALAS", 5_400L),
                ),
            ),
        )

        val combined = mutableListOf<DialogueScenario>().apply {
            addAll(roomCandidates)
            addAll(weatherCandidates)
            addAll(timeCandidates)
            addAll(everydayCandidates)
        }
        return pickFresh(combined, seed)
    }

    /**
     * Natural solo remark / inner thought when NO coworker is physically nearby.
     * Strictly never addresses another person by name!
     */
    fun pickSoloThought(
        zone: OfficeZone,
        activity: CharacterActivity?,
        phase: ResolvedPhase,
        weather: WeatherMode,
        headline: NewsHeadline?,
        seed: Int,
    ): Pair<String, String> {
        val pool = mutableListOf<Pair<String, String>>()
        when (zone) {
            OfficeZone.KAFE -> pool += listOf(
                "Wangi kopinya bikin rileks banget..." to "KAFE",
                "Enaknya es kopi apa teh hangat ya?" to "KAFE",
            )
            OfficeZone.CHILL -> pool += listOf(
                "Duduk sebentar biar pikiran fresh lagi." to "CHILL",
                "Suasana ruangan ini nyaman banget." to "CHILL",
            )
            OfficeZone.KERJA, OfficeZone.COMMAND -> pool += listOf(
                "Fokus beresin satu per satu dulu deh." to "FOKUS",
                "Cek catatan biar nggak ada yang kelewat." to "FOKUS",
            )
            OfficeZone.KOLAM -> pool += listOf(
                "Seger banget air kolamnya..." to "KOLAM",
                "Dua putaran lagi terus istirahat." to "KOLAM",
            )
            OfficeZone.SERVER -> pool += listOf(
                "Semua lampu server kelihatan aman." to "SERVER",
            )
            OfficeZone.TOILET -> pool += listOf(
                "Cuci tangan dulu biar tetap bersih." to "TOILET",
            )
            else -> Unit
        }
        if (weather == WeatherMode.HUJAN) pool += "Suara hujannya bikin tenang banget." to "CUACA"
        if (weather == WeatherMode.BADAI) pool += "Petir di luar lumayan kenceng juga ya." to "CUACA"
        if (weather == WeatherMode.BERKABUT) pool += "Kabutnya lumayan tebal sore ini." to "CUACA"
        if (activity == CharacterActivity.COFFEE) pool += "Lumayan buat balikin energi dikit." to "KAFE"
        if (activity == CharacterActivity.BILLIARD) pool += "Latihan bidik sudut dulu bentar..." to "BILLIARD"

        if (phase == ResolvedPhase.PAGI) pool += "Semangat pagi, mulai pelan-pelan." to "PAGI"
        if (phase == ResolvedPhase.SIANG) pool += "Bentar lagi waktunya makan siang nih." to "SIANG"
        if (phase == ResolvedPhase.SORE) pool += "Cahaya sore dari jendela bagus banget." to "SORE"
        if (phase == ResolvedPhase.MALAM) pool += "Ditemenin musik lofi biar tetep rileks." to "MALAM"

        if (headline != null && seed % 4 == 0) {
            pool += "Baru sempet baca sekilas berita ${headline.source} tadi." to headline.source
        }
        pool += listOf(
            "Minum air putih dulu biar nggak dehidrasi." to "PIKIRAN",
            "Tarik napas sebentar, lanjut lagi nanti." to "PIKIRAN",
            "Musik lofinya pas banget buat suasana sekarang." to "MUSIK",
        )
        return pool[(seed and 0x7FFFFFFF) % pool.size]
    }
}
