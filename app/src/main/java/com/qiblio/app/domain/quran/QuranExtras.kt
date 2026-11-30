package com.qiblio.app.domain.quran

/** Verse references typed by the user: "2:255", "2 255", "2/255" or a bare surah number "36". */
data class VerseRef(val surah: Int, val ayah: Int?) {
    companion object {
        private val pattern = Regex("""^\s*(\d{1,3})\s*(?:[:./\s]\s*(\d{1,3}))?\s*$""")

        fun parse(text: String): VerseRef? {
            val m = pattern.matchEntire(text) ?: return null
            val surah = m.groupValues[1].toInt()
            val ayah = m.groupValues[2].takeIf { it.isNotEmpty() }?.toInt()
            if (surah !in 1..QuranMeta.SURAH_COUNT) return null
            if (ayah != null && !QuranMeta.isValid(surah, ayah)) return null
            return VerseRef(surah, ayah)
        }
    }
}

/** Chronological (revelation) order of the surahs according to the standard Egyptian (Al-Azhar) order. */
object RevelationOrder {
    private val order = intArrayOf(
        5, 87, 89, 92, 112, 55, 39, 88, 113, 51, 52, 53, 96, 72, 54, 70, 50, 69, 44, 45, 73, 103, 74, 102, 42, 47,
        48, 49, 85, 84, 57, 75, 90, 58, 43, 41, 56, 38, 59, 60, 61, 62, 63, 64, 65, 66, 95, 111, 106, 34, 67, 76,
        23, 37, 97, 46, 94, 105, 101, 91, 109, 110, 104, 108, 99, 107, 77, 2, 78, 79, 71, 40, 3, 4, 31, 98, 33, 80,
        81, 24, 7, 82, 86, 83, 27, 36, 8, 68, 10, 35, 26, 9, 11, 12, 28, 1, 25, 100, 93, 14, 30, 16, 13, 32, 19, 29,
        17, 15, 18, 114, 6, 22, 20, 21,
    )

    /** Position (1 = first revealed) of the given surah in the revelation order. */
    fun of(surah: Int): Int = order[surah - 1]

    fun isPermutation(): Boolean = order.sorted() == (1..114).toList()
}
