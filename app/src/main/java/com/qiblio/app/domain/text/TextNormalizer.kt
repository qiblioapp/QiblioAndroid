package com.qiblio.app.domain.text

import java.text.Normalizer
import java.util.Locale

/**
 * Text helpers used for searching and for presenting Quran text without ever altering the
 * stored source text (normalised copies are only used for matching).
 */
object TextNormalizer {

    /** Removes Arabic diacritics / Quranic annotation marks and unifies letter variants for search. */
    fun normalizeArabic(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val c = ch.code
            when {
                isArabicMark(c) -> Unit
                c == 0x0640 -> Unit // tatweel
                c == 0x0671 || c == 0x0622 || c == 0x0623 || c == 0x0625 || c == 0x0672 || c == 0x0673 -> sb.append('ا')
                c == 0x0649 || c == 0x06CC -> sb.append('ي')
                c == 0x0629 -> sb.append('ه')
                c == 0x06A9 -> sb.append('ك')
                c == 0x0624 -> sb.append('و')
                c == 0x0626 -> sb.append('ي')
                else -> sb.append(ch)
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun isArabicMark(c: Int): Boolean =
        c in 0x0610..0x061A ||
            c in 0x064B..0x065F ||
            c == 0x0670 ||
            c in 0x06D6..0x06DC ||
            c in 0x06DF..0x06E8 ||
            c in 0x06EA..0x06ED ||
            c in 0x08D3..0x08FF

    /** Lower-cases (Turkish aware), removes Latin accents/circumflexes and apostrophes for search. */
    fun normalizeLatin(input: String): String {
        val lowered = input
            .replace('İ', 'i')
            .replace('I', 'ı')
            .lowercase(Locale.ROOT)
            .replace('ı', 'i')
        val decomposed = Normalizer.normalize(lowered, Normalizer.Form.NFD)
        val sb = StringBuilder(decomposed.length)
        for (ch in decomposed) {
            val type = Character.getType(ch)
            if (type == Character.NON_SPACING_MARK.toInt()) continue
            if (ch == '\'' || ch == '’' || ch == 'ʿ' || ch == 'ʾ' || ch == '`' || ch == '‘') continue
            sb.append(ch)
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    /** True if [query] contains Arabic letters. */
    fun containsArabic(query: String): Boolean = query.any { it.code in 0x0600..0x06FF || it.code in 0x0750..0x077F }

    /**
     * The quran-uthmani edition repeats the Basmala at the start of the first ayah of every surah
     * except Al-Fatiha and At-Tawbah. In the Hafs numbering the Basmala is not part of those ayahs,
     * so the app shows it once as a header. The comparison is done on normalised words; the
     * remaining text is returned exactly as received from the source.
     */
    fun stripLeadingBasmala(ayahText: String, basmala: String): String {
        val basmalaWords = normalizeArabic(basmala).split(' ').filter { it.isNotBlank() }
        if (basmalaWords.isEmpty()) return ayahText
        var index = 0
        val n = ayahText.length
        for (expected in basmalaWords) {
            while (index < n && ayahText[index].isWhitespace()) index++
            val start = index
            while (index < n && !ayahText[index].isWhitespace()) index++
            if (start == index) return ayahText
            val word = normalizeArabic(ayahText.substring(start, index))
            if (word != expected) return ayahText
        }
        val rest = ayahText.substring(index).trimStart()
        return rest.ifEmpty { ayahText }
    }
}
