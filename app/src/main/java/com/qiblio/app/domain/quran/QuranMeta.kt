package com.qiblio.app.domain.quran

/**
 * Structural metadata of the Mushaf (Hafs 'an 'Asim numbering): 114 surahs, 6236 ayahs.
 * Used to validate references; the Quran text itself is never stored in source code.
 */
object QuranMeta {
    const val SURAH_COUNT = 114
    const val AYAH_COUNT = 6236

    val ayahCounts: IntArray = intArrayOf(
        7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135,
        112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85,
        54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13,
        14, 11, 11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42,
        29, 19, 36, 25, 22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11,
        11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6,
    )

    private val offsets: IntArray = IntArray(SURAH_COUNT + 1).also { arr ->
        for (i in 1..SURAH_COUNT) arr[i] = arr[i - 1] + ayahCounts[i - 1]
    }

    fun ayahCount(surah: Int): Int = ayahCounts[surah - 1]

    fun isValid(surah: Int, ayah: Int): Boolean = surah in 1..SURAH_COUNT && ayah in 1..ayahCount(surah)

    /** Global ayah number 1..6236 as used by the AlQuran.cloud API and audio CDN. */
    fun globalNumber(surah: Int, ayah: Int): Int {
        require(isValid(surah, ayah)) { "Invalid reference $surah:$ayah" }
        return offsets[surah - 1] + ayah
    }

    fun fromGlobal(global: Int): Pair<Int, Int> {
        require(global in 1..AYAH_COUNT) { "Invalid global ayah $global" }
        var surah = 1
        while (offsets[surah] < global) surah++
        return surah to (global - offsets[surah - 1])
    }

    /** Surahs that start with a Basmala that is not counted as an ayah. */
    fun hasSeparateBasmala(surah: Int): Boolean = surah != 1 && surah != 9

    /** Turkish surah names (Diyanet spelling). Other languages use the source's transliteration. */
    val turkishNames: List<String> = listOf(
        "Fâtiha", "Bakara", "Âl-i İmrân", "Nisâ", "Mâide", "En'âm", "A'râf", "Enfâl", "Tevbe", "Yûnus",
        "Hûd", "Yûsuf", "Ra'd", "İbrâhîm", "Hicr", "Nahl", "İsrâ", "Kehf", "Meryem", "Tâhâ",
        "Enbiyâ", "Hac", "Mü'minûn", "Nûr", "Furkân", "Şuarâ", "Neml", "Kasas", "Ankebût", "Rûm",
        "Lokmân", "Secde", "Ahzâb", "Sebe'", "Fâtır", "Yâsîn", "Sâffât", "Sâd", "Zümer", "Mü'min",
        "Fussilet", "Şûrâ", "Zuhruf", "Duhân", "Câsiye", "Ahkâf", "Muhammed", "Fetih", "Hucurât", "Kâf",
        "Zâriyât", "Tûr", "Necm", "Kamer", "Rahmân", "Vâkıa", "Hadîd", "Mücâdele", "Haşr", "Mümtehine",
        "Saf", "Cuma", "Münâfikûn", "Teğâbün", "Talâk", "Tahrîm", "Mülk", "Kalem", "Hâkka", "Meâric",
        "Nûh", "Cin", "Müzzemmil", "Müddessir", "Kıyâme", "İnsân", "Mürselât", "Nebe'", "Nâziât", "Abese",
        "Tekvîr", "İnfitâr", "Mutaffifîn", "İnşikâk", "Bürûc", "Târık", "A'lâ", "Gâşiye", "Fecr", "Beled",
        "Şems", "Leyl", "Duhâ", "İnşirâh", "Tîn", "Alak", "Kadir", "Beyyine", "Zilzâl", "Âdiyât",
        "Kâria", "Tekâsür", "Asr", "Hümeze", "Fîl", "Kureyş", "Mâûn", "Kevser", "Kâfirûn", "Nasr",
        "Tebbet", "İhlâs", "Felak", "Nâs",
    )
}
