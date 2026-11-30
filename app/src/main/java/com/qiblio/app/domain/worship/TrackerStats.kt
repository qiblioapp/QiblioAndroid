package com.qiblio.app.domain.worship

import com.qiblio.app.domain.model.WorshipItem
import java.time.LocalDate

/** Statistics of the worship tracker for a period, computed only from the user's own records. */
data class PeriodStats(
    val days: List<LocalDate>,
    /** Number of completed items per day, oldest first (same order as [days]). */
    val perDay: List<Int>,
    val totalDone: Int,
    val possible: Int,
    val activeDays: Int,
    /** Days on which all five daily prayers were marked. */
    val fullPrayerDays: Int,
    val perItem: Map<WorshipItem, Int>,
    val weeks: List<WeekStats>,
    val bestStreak: Int,
) {
    val completionPercent: Int get() = if (possible == 0) 0 else (totalDone * 100 + possible / 2) / possible
    val averagePerDay: Double get() = if (days.isEmpty()) 0.0 else totalDone.toDouble() / days.size
    fun itemPercent(item: WorshipItem): Int = if (days.isEmpty()) 0 else ((perItem[item] ?: 0) * 100 + days.size / 2) / days.size
}

data class WeekStats(val from: LocalDate, val to: LocalDate, val done: Int, val possible: Int) {
    val percent: Int get() = if (possible == 0) 0 else (done * 100 + possible / 2) / possible
}

object TrackerStats {
    val PRAYERS = setOf(WorshipItem.FAJR, WorshipItem.DHUHR, WorshipItem.ASR, WorshipItem.MAGHRIB, WorshipItem.ISHA)

    /** Last [length] days ending with [today] (inclusive), e.g. 7 or 30. */
    fun period(log: Map<LocalDate, Set<WorshipItem>>, today: LocalDate, length: Int): PeriodStats {
        val days = (length - 1 downTo 0).map { today.minusDays(it.toLong()) }
        val items = WorshipItem.entries.size
        val perDay = days.map { log[it].orEmpty().size }
        val perItem = WorshipItem.entries.associateWith { item -> days.count { item in log[it].orEmpty() } }
        val weeks = days.chunked(7).map { chunk ->
            WeekStats(chunk.first(), chunk.last(), chunk.sumOf { log[it].orEmpty().size }, chunk.size * items)
        }
        var best = 0
        var run = 0
        for (d in days) {
            if (log[d].orEmpty().containsAll(PRAYERS)) {
                run++
                best = maxOf(best, run)
            } else {
                run = 0
            }
        }
        return PeriodStats(
            days = days,
            perDay = perDay,
            totalDone = perDay.sum(),
            possible = days.size * items,
            activeDays = perDay.count { it > 0 },
            fullPrayerDays = days.count { log[it].orEmpty().containsAll(PRAYERS) },
            perItem = perItem,
            weeks = weeks,
            bestStreak = best,
        )
    }
}
