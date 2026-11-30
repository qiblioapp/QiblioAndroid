package com.qiblio.app.data.catalog

import com.qiblio.app.domain.model.QuranRef
import com.qiblio.app.domain.quran.HourlyVersePlan

/**
 * "Saat başı ayet": short, self-contained verses (one or two ayahs) from the verse-of-the-day pool and
 * the religious-quotes pool. Only references are stored; the Arabic text, the meaning and the
 * translator come from the downloaded Tanzil-based database in the user's chosen translation.
 */
object HourlyVerses {
    val pool: List<QuranRef> = (DailyAyahPool.refs + QuoteCatalog.quotes.map { it.ref })
        .filter { it.toAyah - it.fromAyah <= 1 }
        .distinct()

    fun refFor(hourIndex: Long): QuranRef = pool[HourlyVersePlan.indexFor(hourIndex, pool.size)]

    /** The verses of the last [hours] hours, newest first (hour index to verse). */
    fun history(hourIndex: Long, hours: Int): List<Pair<Long, QuranRef>> =
        (0 until hours).map { (hourIndex - it) to refFor(hourIndex - it) }
}
