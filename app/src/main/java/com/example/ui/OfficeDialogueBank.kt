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
 * Santai, akrab, dan natural — gaya ngobrol sehari-hari anak kantor/tongkrongan Indonesia
 * (gue/lo, udah, belum, banget, mager, gabut, kopsu, laper, gass, wkwk, deh/nih/sih/dong).
 */
object OfficeDialogueBank {
    private val recentIds = ArrayDeque<String>()
    private const val MAX_RECENT = 18

    fun inferZoneFromPosition(x: Float, y: Float): OfficeZone = when {
        x < 0f -> OfficeZone.KOLAM
        y < 5.72f -> when {
            x < 3.32f -> OfficeZone.CHILL
            x < 6.32f -> OfficeZone.SERVER
            x < 9.36f -> OfficeZone.TOILET
            else -> OfficeZone.KERJA
        }
        y < 11.72f -> when {
            x >= 14.32f -> OfficeZone.COMMAND
            else -> OfficeZone.SEMUA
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
        // 1. Gosip berita santai pas lagi barengan
        if (headline != null && preferNews) {
            val shortTitle = headline.title.take(78)
            val newsScenarios = listOf(
                DialogueScenario(
                    "news_gossip_${headline.source}_${seed % 5}",
                    listOf(
                        DialogueTurn(true, "Eh $nameB, udah liat berita ${headline.source} yang ini belom? \"$shortTitle\"", headline.source, 7_400L),
                        DialogueTurn(false, "Anjir baru tau gue $nameA, seriusan tuh?", "BALAS", 5_600L),
                        DialogueTurn(true, "Hooh, rame banget di beranda dari tadi wkwk.", "LANJUT", 5_200L),
                    ),
                ),
                DialogueScenario(
                    "news_kaget_${headline.source}_${seed % 5}",
                    listOf(
                        DialogueTurn(true, "Woy $nameB, baca deh nih dari ${headline.source}: $shortTitle", headline.source, 7_400L),
                        DialogueTurn(false, "Buset cepet banget ya, bentar gue cek dulu deh.", "BALAS", 5_800L),
                        DialogueTurn(true, "Tuh ada di papan atas $nameB, langsung klik aja.", "LANJUT", 5_000L),
                    ),
                ),
                DialogueScenario(
                    "news_grup_${headline.source}_${seed % 5}",
                    listOf(
                        DialogueTurn(true, "Eh $nameB, lagi viral nih: $shortTitle", headline.source, 7_200L),
                        DialogueTurn(false, "Pantesan $nameA, di grup WA sebelah juga pada ribut bahas gituan!", "BALAS", 5_800L),
                    ),
                ),
                DialogueScenario(
                    "news_santai_${headline.source}_${seed % 5}",
                    listOf(
                        DialogueTurn(true, "Liat deh $nameB, lewat mulu di timeline nih: $shortTitle", headline.source, 7_200L),
                        DialogueTurn(false, "Waduh ada-ada aja ya berita jaman sekarang, gue pantau aja deh.", "BALAS", 5_800L),
                        DialogueTurn(true, "Sama, mager ikut debatnya juga haha.", "LANJUT", 5_000L),
                    ),
                ),
            )
            return pickFresh(newsScenarios, seed)
        }

        // 2. Obrolan tongkrongan sesuai ruangan & aktivitas
        val roomCandidates = mutableListOf<DialogueScenario>()
        if (actA == CharacterActivity.BILLIARD || actB == CharacterActivity.BILLIARD || sharedZone == OfficeZone.CHILL) {
            roomCandidates += listOf(
                DialogueScenario(
                    "billiard_1",
                    listOf(
                        DialogueTurn(true, "Sabar bro $nameB, bola 8-nya nanggung banget nih.", "BILLIARD", 5_800L),
                        DialogueTurn(false, "Gas pantul kanan aja $nameA, pasti masuk!", "BALAS", 5_400L),
                        DialogueTurn(true, "Wkwk doa lo mujarab nih, liat ya!", "LANJUT", 4_800L),
                    ),
                ),
                DialogueScenario(
                    "billiard_2",
                    listOf(
                        DialogueTurn(true, "Gila break lo barusan cakep amat $nameB!", "BILLIARD", 5_600L),
                        DialogueTurn(false, "Hoki doang itu mah $nameA, aslinya grogi gue haha.", "BALAS", 5_400L),
                    ),
                ),
                DialogueScenario(
                    "chill_sofa_1",
                    listOf(
                        DialogueTurn(true, "Duh sofa ini bikin pw parah $nameB, mager balik meja gue.", "CHILL", 5_800L),
                        DialogueTurn(false, "Sama lagi, tapi bentaran doang deh abis itu lanjut lagi.", "BALAS", 5_500L),
                    ),
                ),
                DialogueScenario(
                    "chill_sofa_2",
                    listOf(
                        DialogueTurn(true, "Enak banget ya lagu lofi-nya $nameB, bikin ngantuk santai.", "CHILL", 5_800L),
                        DialogueTurn(false, "Iya parah, kepala jadi adem abis liat layar mulu.", "BALAS", 5_500L),
                    ),
                ),
            )
        }

        if (actA == CharacterActivity.COFFEE || actB == CharacterActivity.COFFEE || sharedZone == OfficeZone.KAFE) {
            roomCandidates += listOf(
                DialogueScenario(
                    "kafe_1",
                    listOf(
                        DialogueTurn(true, "$nameB, gue mau pesen kopsu gula aren nih, nitip gak?", "KAFE", 5_800L),
                        DialogueTurn(false, "Gass $nameA! Less sugar ya, ntar gue transfer.", "BALAS", 5_400L),
                        DialogueTurn(true, "Sip santai, paling bentaran juga jadi.", "LANJUT", 4_800L),
                    ),
                ),
                DialogueScenario(
                    "kafe_2",
                    listOf(
                        DialogueTurn(true, "Gila wangi kopinya kecium sampe situ $nameB, melek langsung gue.", "KAFE", 5_800L),
                        DialogueTurn(false, "Emang lagi pake biji baru kali ya, enak banget baunya.", "BALAS", 5_500L),
                    ),
                ),
                DialogueScenario(
                    "kafe_3",
                    listOf(
                        DialogueTurn(true, "Liat croissant di situ $nameB, masih anget kayaknya tuh.", "KAFE", 5_600L),
                        DialogueTurn(false, "Ah elah $nameA jangan mancing! Gue lagi sok-sokan diet nih wkwk.", "BALAS", 5_800L),
                        DialogueTurn(true, "Halah diet mulai besok aja lah, sikat satu dulu!", "LANJUT", 4_900L),
                    ),
                ),
                DialogueScenario(
                    "kafe_4",
                    listOf(
                        DialogueTurn(true, "Lo tim es kopi apa kopi anget $nameB?", "KAFE", 5_400L),
                        DialogueTurn(false, "Kalo adem gini anget sih enak, cuma siang mah wajib es!", "BALAS", 5_600L),
                    ),
                ),
            )
        }

        if (actA == CharacterActivity.SWIMMING || actB == CharacterActivity.SWIMMING || sharedZone == OfficeZone.KOLAM) {
            roomCandidates += listOf(
                DialogueScenario(
                    "kolam_1",
                    listOf(
                        DialogueTurn(true, "Weh seger banget airnya $nameB, pas gak bikin menggigil.", "KOLAM", 5_600L),
                        DialogueTurn(false, "Asli enak banget, bahu yang kaku langsung enakan nih.", "BALAS", 5_500L),
                    ),
                ),
                DialogueScenario(
                    "kolam_2",
                    listOf(
                        DialogueTurn(true, "Baru dua putaran napas gue udah ngos-ngosan wkwk.", "KOLAM", 5_600L),
                        DialogueTurn(false, "Haha santai aja $nameA, abis ini ngopi bentar yuk.", "BALAS", 5_400L),
                    ),
                ),
            )
        }

        if (sharedZone == OfficeZone.KERJA || sharedZone == OfficeZone.COMMAND) {
            roomCandidates += listOf(
                DialogueScenario(
                    "kerja_1",
                    listOf(
                        DialogueTurn(true, "$nameB, kerjaan lo hari ini masih numpuk gak?", "KERJA", 5_600L),
                        DialogueTurn(false, "Dikit lagi kelar sih $nameA, sisa dua printilan doang.", "BALAS", 5_400L),
                        DialogueTurn(true, "Mantap, bilang aja kalo butuh dibantuin ya.", "LANJUT", 4_800L),
                    ),
                ),
                DialogueScenario(
                    "kerja_2",
                    listOf(
                        DialogueTurn(true, "Eh $nameB, liat charger laptop gue gak? Tadi perasaan di sini deh.", "KERJA", 5_800L),
                        DialogueTurn(false, "Kayaknya ketinggalan di ruang meeting deh, tadi gue liat ada kabel putih.", "BALAS", 5_800L),
                        DialogueTurn(true, "Oalah iya bener, makasih ya bre!", "LANJUT", 4_800L),
                    ),
                ),
                DialogueScenario(
                    "kerja_3",
                    listOf(
                        DialogueTurn(true, "Anjir AC-nya kenceng banget gak sih $nameB? Berasa di kulkas.", "KERJA", 5_800L),
                        DialogueTurn(false, "Bener banget, untung gue bawa jaket tiap hari.", "BALAS", 5_400L),
                    ),
                ),
                DialogueScenario(
                    "kerja_4",
                    listOf(
                        DialogueTurn(true, "Bro $nameB, gue barusan kepikiran ide lumayan nih buat project kita.", "KERJA", 5_800L),
                        DialogueTurn(false, "Wih mantap, spill dikit dong $nameA!", "BALAS", 5_400L),
                        DialogueTurn(true, "Bentar gue rapiin dulu catetannya biar enak dijelasin haha.", "LANJUT", 5_200L),
                    ),
                ),
            )
        }

        if (sharedZone == OfficeZone.SERVER) {
            roomCandidates += listOf(
                DialogueScenario(
                    "server_1",
                    listOf(
                        DialogueTurn(true, "Rak server aman kan $nameB? Gak ada yang merah tuh?", "SERVER", 5_600L),
                        DialogueTurn(false, "Aman sentosa $nameA, ijo semua dari tadi pagi.", "BALAS", 5_400L),
                    ),
                ),
            )
        }

        if (sharedZone == OfficeZone.LOBBY) {
            roomCandidates += listOf(
                DialogueScenario(
                    "lobby_1",
                    listOf(
                        DialogueTurn(true, "Tadi berangkat macet gak di jalan $nameB?", "LOBBY", 5_600L),
                        DialogueTurn(false, "Lumayan parah di lampu merah, untung gue gas lebih pagi.", "BALAS", 5_600L),
                    ),
                ),
                DialogueScenario(
                    "lobby_2",
                    listOf(
                        DialogueTurn(true, "Enak juga ya duduk di lobi $nameB, adem banget.", "LOBBY", 5_600L),
                        DialogueTurn(false, "Iya apalagi cahayanya masuk bagus, cocok buat foto-foto haha.", "BALAS", 5_500L),
                    ),
                ),
            )
        }

        // 3. Cuaca & jam ngobrol santai
        val weatherCandidates = when (weather) {
            WeatherMode.HUJAN -> listOf(
                DialogueScenario(
                    "rain_1",
                    listOf(
                        DialogueTurn(true, "Yah hujan awet banget nih $nameB, lo bawa payung gak?", "CUACA", 5_800L),
                        DialogueTurn(false, "Kagak lagi $nameA, moga aja pas pulang udah terang deh.", "BALAS", 5_600L),
                    ),
                ),
                DialogueScenario(
                    "rain_2",
                    listOf(
                        DialogueTurn(true, "Ujan gini paling mantep makan mie kuah telor gak sih?", "CUACA", 5_600L),
                        DialogueTurn(false, "Waduh parah $nameA, pake cabe rawit pula! Jadi laper beneran nih.", "BALAS", 5_600L),
                        DialogueTurn(true, "Ayo lah bentar lagi kita cari!", "LANJUT", 4_800L),
                    ),
                ),
            )
            WeatherMode.BADAI -> listOf(
                DialogueScenario(
                    "storm_1",
                    listOf(
                        DialogueTurn(true, "Buset $nameB denger gledek barusan gak? Kenceng amat!", "CUACA", 5_800L),
                        DialogueTurn(false, "Anjir kaget gue tadi, untung di dalem adem ayem aja.", "BALAS", 5_500L),
                    ),
                ),
            )
            WeatherMode.BERKABUT -> listOf(
                DialogueScenario(
                    "fog_1",
                    listOf(
                        DialogueTurn(true, "Woy liat luar $nameB, kabutnya tebel banget kayak di Puncak.", "CUACA", 5_700L),
                        DialogueTurn(false, "Iya gila, vibes-nya jadi pengen ngopi sambil nyemil pisang goreng.", "BALAS", 5_600L),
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
                        DialogueTurn(true, "Pagi $nameB, udah sarapan belom? Jangan cuma ngopi doang woy.", "OBROLAN", 5_800L),
                        DialogueTurn(false, "Baru roti doang nih $nameA, ntar agak siangan baru makan berat.", "BALAS", 5_600L),
                    ),
                ),
                DialogueScenario(
                    "pagi_2",
                    listOf(
                        DialogueTurn(true, "Wih seger amat lo pagi ini $nameB, tidur cepet ya semalem?", "OBROLAN", 5_700L),
                        DialogueTurn(false, "Hooh nih, lagi gak begadang nonton bola soalnya wkwk.", "BALAS", 5_500L),
                    ),
                ),
            )
            ResolvedPhase.SIANG -> listOf(
                DialogueScenario(
                    "siang_1",
                    listOf(
                        DialogueTurn(true, "$nameB, ntar makan siang mau di mana nih?", "OBROLAN", 5_500L),
                        DialogueTurn(false, "Terserah sih, gue ngikut yang rame aja biar seru.", "BALAS", 5_400L),
                        DialogueTurn(true, "Sip, ntar gue panggil pas jam makan ya.", "LANJUT", 4_800L),
                    ),
                ),
                DialogueScenario(
                    "siang_2",
                    listOf(
                        DialogueTurn(true, "Jam segini emang paling rawan ngantuk dah $nameB.", "OBROLAN", 5_600L),
                        DialogueTurn(false, "Asli banget, abis makan bawaannya pengen merem lima menit.", "BALAS", 5_600L),
                    ),
                ),
            )
            ResolvedPhase.SORE -> listOf(
                DialogueScenario(
                    "sore_1",
                    listOf(
                        DialogueTurn(true, "Cepet banget udah sore lagi ya $nameB, perasaan baru nyampe tadi.", "OBROLAN", 5_700L),
                        DialogueTurn(false, "Iya parah, tiba-tiba udah mau balik aja.", "BALAS", 5_400L),
                    ),
                ),
                DialogueScenario(
                    "sore_2",
                    listOf(
                        DialogueTurn(true, "Abis balik mau nongkrong apa langsung rebahan nih?", "OBROLAN", 5_600L),
                        DialogueTurn(false, "Rebahan lah $nameA, badan rasanya udah minta dipeluk kasur.", "BALAS", 5_600L),
                    ),
                ),
            )
            ResolvedPhase.MALAM -> listOf(
                DialogueScenario(
                    "malam_1",
                    listOf(
                        DialogueTurn(true, "Masih kuat gak lo $nameB? Udah lumayan malem nih.", "OBROLAN", 5_600L),
                        DialogueTurn(false, "Dikit lagi beres kok $nameA, abis ini langsung tepar gue.", "BALAS", 5_500L),
                    ),
                ),
            )
        }

        // 4. Obrolan random sehari-hari yang akrab banget
        val everydayCandidates = listOf(
            DialogueScenario(
                "life_weekend",
                listOf(
                    DialogueTurn(true, "Weekend besok ada agenda gak $nameB?", "OBROLAN", 5_500L),
                    DialogueTurn(false, "Paling lari pagi bentar terus tidur lagi sih, lo?", "BALAS", 5_600L),
                    DialogueTurn(true, "Sama dah, butuh ngecas badan banget minggu ini.", "LANJUT", 5_000L),
                ),
            ),
            DialogueScenario(
                "life_watch",
                listOf(
                    DialogueTurn(true, "Ada rekomendasi tontonan yang seru gak $nameB? Lagi gabut nih.", "OBROLAN", 5_800L),
                    DialogueTurn(false, "Banyak sih di daftar gue, cuma belum sempet gue tamatin semua wkwk.", "BALAS", 5_600L),
                ),
            ),
            DialogueScenario(
                "life_water",
                listOf(
                    DialogueTurn(true, "Eh minum dulu $nameB, jangan fokus mulu tar kering.", "OBROLAN", 5_500L),
                    DialogueTurn(false, "Oh iya bener, untung diingetin lo $nameA!", "BALAS", 5_400L),
                ),
            ),
            DialogueScenario(
                "life_pegel",
                listOf(
                    DialogueTurn(true, "Duh pinggang udah mulai encok kebanyakan duduk nih.", "OBROLAN", 5_600L),
                    DialogueTurn(false, "Sama woy, ayo kapan-kapan jalan sore biar gak kaku amat.", "BALAS", 5_500L),
                ),
            ),
            DialogueScenario(
                "life_snack",
                listOf(
                    DialogueTurn(true, "Camilan depan masih ada gak sih $nameB?", "OBROLAN", 5_400L),
                    DialogueTurn(false, "Tadi sih masih sisa dikit, cepetan gih sebelum disikat yang lain!", "BALAS", 5_500L),
                ),
            ),
            DialogueScenario(
                "life_gajian",
                listOf(
                    DialogueTurn(true, "Tanggal segini masih aman gak dompet lo $nameB? wkwk", "OBROLAN", 5_600L),
                    DialogueTurn(false, "Diem-diem aja dah $nameA, yang penting masih bisa beli es kopi.", "BALAS", 5_500L),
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
     * Gumaman santai pas lagi sendirian (TIDAK pernah manggil nama orang lain).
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
                "Duh bau kopinya bikin ngiler parah..." to "KAFE",
                "Enaknya es kopi susu apa teh anget ya?" to "KAFE",
            )
            OfficeZone.CHILL -> pool += listOf(
                "Ngaso bentar ah, lumayan biar seger." to "CHILL",
                "Adem banget di sini, bikin males gerak." to "CHILL",
            )
            OfficeZone.KERJA, OfficeZone.COMMAND -> pool += listOf(
                "Oke gas satu-satu biar cepet kelar." to "FOKUS",
                "Bentar cek catetan dulu biar gak ada yang miss." to "FOKUS",
            )
            OfficeZone.KOLAM -> pool += listOf(
                "Weh seger banget airnya..." to "KOLAM",
                "Dua putaran lagi abis itu mentas ah." to "KOLAM",
            )
            OfficeZone.SERVER -> pool += listOf(
                "Ijo semua lampunya, aman nih." to "SERVER",
            )
            OfficeZone.TOILET -> pool += listOf(
                "Cuci tangan dulu biar seger." to "TOILET",
            )
            else -> Unit
        }
        if (weather == WeatherMode.HUJAN) pool += "Enak banget ya suara hujannya, bikin ngantuk." to "CUACA"
        if (weather == WeatherMode.BADAI) pool += "Buset gledeknya kenceng bener." to "CUACA"
        if (weather == WeatherMode.BERKABUT) pool += "Kabutnya tebel amat dah sore ini." to "CUACA"
        if (activity == CharacterActivity.COFFEE) pool += "Nah gini kan langsung melek lagi." to "KAFE"
        if (activity == CharacterActivity.BILLIARD) pool += "Coba tembak sudut kanan ah..." to "BILLIARD"

        if (phase == ResolvedPhase.PAGI) pool += "Oke santai, mulai pelan-pelan pagi ini." to "PAGI"
        if (phase == ResolvedPhase.SIANG) pool += "Perut udah mulai bunyi nih, bentar lagi makan." to "SIANG"
        if (phase == ResolvedPhase.SORE) pool += "Cakep banget cahaya sorenya dari kaca." to "SORE"
        if (phase == ResolvedPhase.MALAM) pool += "Untung ada musik lofi, lumayan tenang." to "MALAM"

        if (headline != null && seed % 4 == 0) {
            pool += "Tadi sempet ngintip berita ${headline.source}, rame juga." to headline.source
        }
        pool += listOf(
            "Minum air dulu deh biar gak oleng." to "PIKIRAN",
            "Tarik napas bentar, jangan diporsir." to "PIKIRAN",
            "Lagunya pas banget nih buat santai." to "MUSIK",
        )
        return pool[(seed and 0x7FFFFFFF) % pool.size]
    }
}
