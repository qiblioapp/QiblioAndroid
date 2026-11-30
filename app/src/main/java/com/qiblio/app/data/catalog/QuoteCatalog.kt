package com.qiblio.app.data.catalog

import com.qiblio.app.domain.model.QuranRef

/** Background art of a quote card. Original vector drawings made for Qıblio (no third-party images). */
enum class QuoteArt { MOUNTAINS, BIRDS, MEADOW, NIGHT_SKY, SEA }

data class QuoteRef(val ref: QuranRef, val art: QuoteArt)

/**
 * "Dini Özlü Sözler": short, self-contained verses of the Quran. Only references are stored; the
 * Arabic text and the meaning are read from the downloaded Tanzil database in the user's chosen
 * translation, so no religious text is written in source code. Editors can add more quotes (and
 * licensed photographs) from the panel.
 */
object QuoteCatalog {
    private val arts = QuoteArt.entries

    private val refs: List<QuranRef> = listOf(
        QuranRef(94, 5, 6), QuranRef(13, 28), QuranRef(2, 153), QuranRef(93, 3), QuranRef(93, 4, 5),
        QuranRef(40, 60), QuranRef(39, 53), QuranRef(3, 139), QuranRef(16, 128), QuranRef(49, 13),
        QuranRef(53, 39), QuranRef(41, 34), QuranRef(2, 152), QuranRef(14, 7), QuranRef(25, 63),
        QuranRef(2, 45), QuranRef(11, 115), QuranRef(29, 69), QuranRef(50, 16), QuranRef(2, 216),
        QuranRef(4, 28), QuranRef(9, 51), QuranRef(89, 27, 28), QuranRef(99, 7, 8), QuranRef(103, 1, 3),
        QuranRef(55, 60), QuranRef(42, 43), QuranRef(33, 41, 42), QuranRef(7, 56), QuranRef(16, 97),
        QuranRef(18, 46), QuranRef(6, 162), QuranRef(21, 35), QuranRef(67, 2), QuranRef(12, 87),
        QuranRef(65, 3), QuranRef(2, 186), QuranRef(3, 200), QuranRef(64, 16), QuranRef(20, 114),
        QuranRef(17, 53), QuranRef(57, 20), QuranRef(31, 18), QuranRef(8, 46), QuranRef(2, 155),
    )

    val quotes: List<QuoteRef> = refs.mapIndexed { i, r -> QuoteRef(r, arts[i % arts.size]) }

    /** A stable selection of [count] quotes for the given day (changes every day, cycles through all). */
    fun forDay(epochDay: Long, count: Int = 5): List<QuoteRef> {
        if (quotes.isEmpty()) return emptyList()
        val start = ((epochDay * count) % quotes.size).toInt().let { if (it < 0) it + quotes.size else it }
        return (0 until minOf(count, quotes.size)).map { quotes[(start + it) % quotes.size] }
    }
}
