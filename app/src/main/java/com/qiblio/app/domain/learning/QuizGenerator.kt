package com.qiblio.app.domain.learning

import com.qiblio.app.domain.model.EsmaName
import com.qiblio.app.domain.quran.QuranMeta
import kotlin.random.Random

/**
 * Generates questions from data the app already ships and tests (no invented facts):
 * - surah order and ayah counts (Kûfe count, 6236 ayahs, Tanzil text: [QuranMeta]),
 * - the 30 juz boundaries of the Hafs mushaf ([JUZ_STARTS], Tanzil quran-data),
 * - the meanings of the Esmâ-ül Hüsnâ from the reviewed catalogue,
 * - Hijri month order and the four sacred months (at-Tawba 9:36; Sahih al-Bukhari 4662).
 * Distractors are chosen deterministically per question so a question id always shows the same options.
 * Templates exist in Turkish and English; other languages use the English pool.
 */
object QuizGenerator {

    /** First (surah, ayah) of juz 1..30 in the Hafs mushaf. */
    val JUZ_STARTS: List<Pair<Int, Int>> = listOf(
        1 to 1, 2 to 142, 2 to 253, 3 to 93, 4 to 24, 4 to 148, 5 to 82, 6 to 111, 7 to 88, 8 to 41,
        9 to 93, 11 to 6, 12 to 53, 15 to 1, 17 to 1, 18 to 75, 21 to 1, 23 to 1, 25 to 21, 27 to 56,
        29 to 46, 33 to 31, 36 to 28, 39 to 32, 41 to 47, 46 to 1, 51 to 31, 58 to 1, 67 to 1, 78 to 1,
    )

    /** The four sacred months by number: Muharram, Rajab, Dhu al-Qa'dah, Dhu al-Hijjah. */
    val SACRED_MONTHS = listOf(1, 7, 11, 12)

    fun juzOf(surah: Int, ayah: Int): Int {
        var juz = 1
        JUZ_STARTS.forEachIndexed { i, (s, a) -> if (s < surah || (s == surah && a <= ayah)) juz = i + 1 }
        return juz
    }

    /**
     * Semantic groups of the 99 names (catalogue numbering, "Allah" = 1). Distractors never come from
     * the group of the asked name, so two options can never both be "right" (e.g. Gaffâr / Gafûr).
     */
    private val ESMA_GROUPS: List<Set<Int>> = listOf(
        setOf(1, 67, 68), // oneness
        setOf(2, 3, 83, 48, 79, 43), // mercy, love, kindness, generosity
        setOf(15, 35, 82, 80, 33, 99), // forgiveness, forbearance, patience
        setOf(4, 84, 77, 56), // sovereignty, guardianship
        setOf(5, 6), // holiness, peace
        setOf(9, 10, 16, 54, 55, 69, 70, 81), // might and power
        setOf(11, 34, 37, 38, 42, 78, 49, 66, 85), // greatness and majesty
        setOf(12, 13, 14, 59, 95, 60), // creation
        setOf(17, 18, 40, 89, 88, 65, 46), // giving, provision, richness
        setOf(19, 29, 30, 86), // opening, judging, justice
        setOf(20, 32, 47, 58, 41, 51, 44, 27, 28, 31), // knowledge, hearing, seeing, subtlety
        setOf(21, 22, 23, 24, 25, 26), // constricting / expanding, raising / lowering
        setOf(39, 8, 7, 53, 90), // protection, trust
        setOf(50, 61, 62, 63, 64, 96, 97), // life, death, resurrection, permanence
        setOf(57, 36), // praise, thankfulness
        setOf(45), setOf(52), setOf(87),
        setOf(71, 72, 73, 74), // first / last, advancing / delaying
        setOf(75, 76), // manifest / hidden
        setOf(91, 92), // harm / benefit
        setOf(93, 94, 98), // light, guidance
    )

    private fun groupOf(number: Int): Set<Int> = ESMA_GROUPS.firstOrNull { number in it } ?: setOf(number)

    private class T(
        val ayahCount: String, val ayahCountReverse: String, val order: String, val next: String, val prev: String,
        val juzStart: String, val surahJuz: String, val esmaMeaning: String, val esmaReverse: String,
        val monthNumber: String, val monthReverse: String, val sacred: String,
        val sourceQuran: String, val sourceJuz: String, val sourceEsma: String, val sourceMonths: String, val sourceSacred: String,
        val juzWord: String, val explainCount: String, val explainOrder: String, val explainJuz: String,
        val surahEndJuz: String, val explainEndJuz: String, val juzStartVerse: String, val verseRef: String,
        val explainEsma: String, val explainMonth: String, val explainSacred: String,
    )

    private val TR = T(
        ayahCount = "Kûfe sayımına göre %s suresi kaç ayettir?",
        ayahCountReverse = "Kûfe sayımına göre aşağıdaki surelerden hangisi %d ayettir?",
        order = "%s suresi Mushaf sıralamasında kaçıncı suredir?",
        next = "Mushaf'ta %s suresinden hemen sonra gelen sure hangisidir?",
        prev = "Mushaf'ta %s suresinden hemen önce gelen sure hangisidir?",
        juzStart = "Kur'an-ı Kerim'in %d. cüzü hangi surenin içinde başlar?",
        surahJuz = "%s suresi kaçıncı cüzde başlar?",
        esmaMeaning = "\"%s\" isminin anlamı aşağıdakilerden hangisidir?",
        esmaReverse = "\"%s\" anlamına gelen esmâ-i hüsnâ hangisidir?",
        monthNumber = "Hicri takvimin %d. ayı hangisidir?",
        monthReverse = "%s ayı hicri takvimin kaçıncı ayıdır?",
        sacred = "Aşağıdakilerden hangisi haram aylardan (eşhür-i hurum) biridir?",
        sourceQuran = "Kur'an-ı Kerim, Tanzil metni (Kûfe sayımı, 114 sure, 6236 ayet)",
        sourceJuz = "Kur'an-ı Kerim, Hafs rivayeti mushafı cüz başlangıçları (Tanzil)",
        sourceEsma = "Tirmizî, no. 3507 (isim listesi); anlamlar: Qıblio esmâ kataloğu",
        sourceMonths = "Hicri takvim ay sıralaması",
        sourceSacred = "Tevbe 9:36; Buhârî, no. 4662",
        juzWord = "%d. cüz",
        explainCount = "%s suresi Kûfe sayımına göre %d ayettir.",
        explainOrder = "%s, Mushaf'ın %d. suresidir.",
        explainJuz = "%d. cüz %s suresinin %d. ayetiyle başlar.",
        surahEndJuz = "%s suresi kaçıncı cüzde sona erer?",
        explainEndJuz = "%s suresinin son ayeti (%d. ayet) %d. cüzdedir.",
        juzStartVerse = "Kur'an-ı Kerim'in %d. cüzü hangi ayetle başlar?",
        verseRef = "%s %d. ayet",
        explainEsma = "%s: %s.",
        explainMonth = "Hicri takvimin %d. ayı %s ayıdır.",
        explainSacred = "Haram aylar Muharrem, Recep, Zilkade ve Zilhicce'dir.",
    )

    private val EN = T(
        ayahCount = "According to the Kufan count, how many verses does Surah %s have?",
        ayahCountReverse = "According to the Kufan count, which of these surahs has %d verses?",
        order = "What is the position of Surah %s in the order of the mushaf?",
        next = "Which surah comes directly after Surah %s in the mushaf?",
        prev = "Which surah comes directly before Surah %s in the mushaf?",
        juzStart = "In which surah does juz %d of the Quran begin?",
        surahJuz = "In which juz does Surah %s begin?",
        esmaMeaning = "What is the meaning of the name \"%s\"?",
        esmaReverse = "Which of the Beautiful Names means \"%s\"?",
        monthNumber = "Which is month %d of the Hijri calendar?",
        monthReverse = "Which month of the Hijri calendar is %s?",
        sacred = "Which of these is one of the four sacred months?",
        sourceQuran = "The Quran, Tanzil text (Kufan count, 114 surahs, 6236 verses)",
        sourceJuz = "The Quran, juz boundaries of the Hafs mushaf (Tanzil)",
        sourceEsma = "Tirmidhi no. 3507 (list of names); meanings: Qıblio names catalogue",
        sourceMonths = "Order of the Hijri months",
        sourceSacred = "At-Tawba 9:36; Sahih al-Bukhari 4662",
        juzWord = "Juz %d",
        explainCount = "Surah %s has %d verses in the Kufan count.",
        explainOrder = "%s is surah number %d of the mushaf.",
        explainJuz = "Juz %d begins at Surah %s, verse %d.",
        surahEndJuz = "In which juz does Surah %s end?",
        explainEndJuz = "The last verse of Surah %s (verse %d) is in juz %d.",
        juzStartVerse = "With which verse does juz %d of the Quran begin?",
        verseRef = "%s, verse %d",
        explainEsma = "%s: %s.",
        explainMonth = "Month %d of the Hijri calendar is %s.",
        explainSacred = "The sacred months are Muharram, Rajab, Dhu al-Qa'dah and Dhu al-Hijjah.",
    )

    /** Standard English transliterations, used when the Quran database has not been downloaded yet. */
    val ENGLISH_SURAH_NAMES: List<String> = listOf(
        "Al-Fatihah", "Al-Baqarah", "Ali 'Imran", "An-Nisa", "Al-Ma'idah", "Al-An'am", "Al-A'raf", "Al-Anfal", "At-Tawbah", "Yunus",
        "Hud", "Yusuf", "Ar-Ra'd", "Ibrahim", "Al-Hijr", "An-Nahl", "Al-Isra", "Al-Kahf", "Maryam", "Ta-Ha",
        "Al-Anbiya", "Al-Hajj", "Al-Mu'minun", "An-Nur", "Al-Furqan", "Ash-Shu'ara", "An-Naml", "Al-Qasas", "Al-'Ankabut", "Ar-Rum",
        "Luqman", "As-Sajdah", "Al-Ahzab", "Saba", "Fatir", "Ya-Sin", "As-Saffat", "Sad", "Az-Zumar", "Ghafir",
        "Fussilat", "Ash-Shura", "Az-Zukhruf", "Ad-Dukhan", "Al-Jathiyah", "Al-Ahqaf", "Muhammad", "Al-Fath", "Al-Hujurat", "Qaf",
        "Adh-Dhariyat", "At-Tur", "An-Najm", "Al-Qamar", "Ar-Rahman", "Al-Waqi'ah", "Al-Hadid", "Al-Mujadilah", "Al-Hashr", "Al-Mumtahanah",
        "As-Saff", "Al-Jumu'ah", "Al-Munafiqun", "At-Taghabun", "At-Talaq", "At-Tahrim", "Al-Mulk", "Al-Qalam", "Al-Haqqah", "Al-Ma'arij",
        "Nuh", "Al-Jinn", "Al-Muzzammil", "Al-Muddaththir", "Al-Qiyamah", "Al-Insan", "Al-Mursalat", "An-Naba", "An-Nazi'at", "'Abasa",
        "At-Takwir", "Al-Infitar", "Al-Mutaffifin", "Al-Inshiqaq", "Al-Buruj", "At-Tariq", "Al-A'la", "Al-Ghashiyah", "Al-Fajr", "Al-Balad",
        "Ash-Shams", "Al-Layl", "Ad-Duha", "Ash-Sharh", "At-Tin", "Al-'Alaq", "Al-Qadr", "Al-Bayyinah", "Az-Zalzalah", "Al-'Adiyat",
        "Al-Qari'ah", "At-Takathur", "Al-'Asr", "Al-Humazah", "Al-Fil", "Quraysh", "Al-Ma'un", "Al-Kawthar", "Al-Kafirun", "An-Nasr",
        "Al-Masad", "Al-Ikhlas", "Al-Falaq", "An-Nas",
    )

    /**
     * @param surahNames 114 names in the quiz language
     * @param hijriMonths 12 month names in the quiz language
     */
    fun generate(lang: String, surahNames: List<String>, hijriMonths: List<String>, esma: List<EsmaName>): List<QuizQuestion> {
        require(surahNames.size == QuranMeta.SURAH_COUNT) { "114 surah names required" }
        require(hijriMonths.size == 12) { "12 month names required" }
        val t = if (lang == "tr") TR else EN
        val out = mutableListOf<QuizQuestion>()
        fun add(id: String, category: QuizCategory, prompt: String, correct: String, distractors: List<String>, explanation: String, source: String) {
            val options = listOf(correct) + distractors
            out += QuizQuestion("gen_${lang}_$id", category, prompt, options, 0, explanation, source, lang, QuizOrigin.GENERATED)
        }
        val counts = (1..QuranMeta.SURAH_COUNT).associateWith { QuranMeta.ayahCount(it) }
        val distinctCounts = counts.values.distinct()

        for (s in 1..QuranMeta.SURAH_COUNT) {
            val name = surahNames[s - 1]
            val n = counts.getValue(s)
            val rnd = Random(s * 7919 + 1)
            // 1) ayah count
            val near = distinctCounts.filter { it != n }.sortedBy { kotlin.math.abs(it - n) }.take(8).shuffled(rnd).take(3)
            add("count_$s", QuizCategory.QURAN, t.ayahCount.format(name), n.toString(), near.map { it.toString() },
                t.explainCount.format(name, n), t.sourceQuran)
            // 2) which surah has n ayahs (correct option must be the only one with that count)
            val others = (1..QuranMeta.SURAH_COUNT).filter { counts.getValue(it) != n }.shuffled(Random(s * 104729 + 3)).take(3)
            add("count_rev_$s", QuizCategory.QURAN, t.ayahCountReverse.format(n), name, others.map { surahNames[it - 1] },
                t.explainCount.format(name, n), t.sourceQuran)
            // 3) position in the mushaf
            val positions = ((s - 6)..(s + 6)).filter { it in 1..QuranMeta.SURAH_COUNT && it != s }.shuffled(Random(s * 31 + 5)).take(3)
            add("order_$s", QuizCategory.QURAN, t.order.format(name), s.toString(), positions.map { it.toString() },
                t.explainOrder.format(name, s), t.sourceQuran)
            // 4) / 5) neighbours
            if (s < QuranMeta.SURAH_COUNT) {
                val wrong = (1..QuranMeta.SURAH_COUNT).filter { it !in (s - 1)..(s + 1) }.shuffled(Random(s * 13 + 7)).take(3)
                add("next_$s", QuizCategory.QURAN, t.next.format(name), surahNames[s], wrong.map { surahNames[it - 1] },
                    t.explainOrder.format(surahNames[s], s + 1), t.sourceQuran)
            }
            if (s > 1) {
                val wrong = (1..QuranMeta.SURAH_COUNT).filter { it !in (s - 1)..(s + 1) }.shuffled(Random(s * 17 + 11)).take(3)
                add("prev_$s", QuizCategory.QURAN, t.prev.format(name), surahNames[s - 2], wrong.map { surahNames[it - 1] },
                    t.explainOrder.format(surahNames[s - 2], s - 1), t.sourceQuran)
            }
            // 6) juz in which the surah begins
            val juz = juzOf(s, 1)
            val juzOptions = ((juz - 4)..(juz + 4)).filter { it in 1..30 && it != juz }.shuffled(Random(s * 19 + 13)).take(3)
            add("surah_juz_$s", QuizCategory.QURAN, t.surahJuz.format(name), t.juzWord.format(juz), juzOptions.map { t.juzWord.format(it) },
                t.explainJuz.format(juz, surahNames[JUZ_STARTS[juz - 1].first - 1], JUZ_STARTS[juz - 1].second), t.sourceJuz)
        }
        // 6b) juz in which the surah ends
        for (s in 1..QuranMeta.SURAH_COUNT) {
            val name = surahNames[s - 1]
            val last = counts.getValue(s)
            val juz = juzOf(s, last)
            val juzOptions = ((juz - 4)..(juz + 4)).filter { it in 1..30 && it != juz }.shuffled(Random(s * 29 + 31)).take(3)
            add("surah_end_juz_$s", QuizCategory.QURAN, t.surahEndJuz.format(name), t.juzWord.format(juz), juzOptions.map { t.juzWord.format(it) },
                t.explainEndJuz.format(name, last, juz), t.sourceJuz)
        }
        // 7) surah in which a juz begins
        for (j in 2..30) {
            val (s, a) = JUZ_STARTS[j - 1]
            val wrong = (1..QuranMeta.SURAH_COUNT).filter { it != s }.sortedBy { kotlin.math.abs(it - s) }.take(10).shuffled(Random(j * 23 + 17)).take(3)
            add("juz_start_$j", QuizCategory.QURAN, t.juzStart.format(j), surahNames[s - 1], wrong.map { surahNames[it - 1] },
                t.explainJuz.format(j, surahNames[s - 1], a), t.sourceJuz)
            // exact starting verse: distractors are the starts of neighbouring juz (all real verse references)
            val label = { pair: Pair<Int, Int> -> t.verseRef.format(surahNames[pair.first - 1], pair.second) }
            val others = JUZ_STARTS.indices.filter { it != j - 1 && it != 0 }.sortedBy { kotlin.math.abs(it - (j - 1)) }.take(6)
                .shuffled(Random(j * 47 + 37)).take(3).map { label(JUZ_STARTS[it]) }
            add("juz_start_verse_$j", QuizCategory.QURAN, t.juzStartVerse.format(j), label(JUZ_STARTS[j - 1]), others,
                t.explainJuz.format(j, surahNames[s - 1], a), t.sourceJuz)
        }
        // 8) Esmâ-ül Hüsnâ (the name "Allah" itself is not asked)
        val names = esma.filter { it.number > 1 }
        for (e in names) {
            val rnd = Random(e.number * 37 + 19)
            val group = groupOf(e.number)
            val pool = names.filter { it.number !in group }.shuffled(rnd).take(3)
            val label = if (lang == "tr") e.transliterationTr else e.transliterationEn
            val meaning = if (lang == "tr") e.meaningTr else e.meaningEn
            add("esma_${e.number}", QuizCategory.BASICS, t.esmaMeaning.format(label), meaning,
                pool.map { if (lang == "tr") it.meaningTr else it.meaningEn }, t.explainEsma.format(label, meaning), t.sourceEsma)
            add("esma_rev_${e.number}", QuizCategory.BASICS, t.esmaReverse.format(meaning), label,
                pool.map { if (lang == "tr") it.transliterationTr else it.transliterationEn }, t.explainEsma.format(label, meaning), t.sourceEsma)
        }
        // 9) Hijri months
        for (m in 1..12) {
            val wrong = (1..12).filter { it != m }.shuffled(Random(m * 41 + 23)).take(3)
            add("month_$m", QuizCategory.BASICS, t.monthNumber.format(m), hijriMonths[m - 1], wrong.map { hijriMonths[it - 1] },
                t.explainMonth.format(m, hijriMonths[m - 1]), t.sourceMonths)
            add("month_rev_$m", QuizCategory.BASICS, t.monthReverse.format(hijriMonths[m - 1]), m.toString(), wrong.map { it.toString() },
                t.explainMonth.format(m, hijriMonths[m - 1]), t.sourceMonths)
        }
        for (m in SACRED_MONTHS) {
            val wrong = (1..12).filter { it !in SACRED_MONTHS }.shuffled(Random(m * 43 + 29)).take(3)
            add("sacred_$m", QuizCategory.BASICS, t.sacred, hijriMonths[m - 1], wrong.map { hijriMonths[it - 1] }, t.explainSacred, t.sourceSacred)
        }
        return out
    }
}
