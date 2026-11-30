package com.qiblio.app

import com.qiblio.app.domain.model.WorshipItem
import com.qiblio.app.domain.worship.TrackerStats
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TrackerStatsTest {
    private val today = LocalDate.of(2026, 11, 24)

    @Test
    fun monthStatsCountOnlyRealRecords() {
        val log = mapOf(
            today to TrackerStats.PRAYERS,
            today.minusDays(1) to TrackerStats.PRAYERS + WorshipItem.QURAN,
            today.minusDays(2) to setOf(WorshipItem.FAJR),
            today.minusDays(40) to TrackerStats.PRAYERS, // outside the 30-day window
        )
        val s = TrackerStats.period(log, today, 30)
        assertEquals(30, s.days.size)
        assertEquals(today, s.days.last())
        assertEquals(5 + 6 + 1, s.totalDone)
        assertEquals(30 * WorshipItem.entries.size, s.possible)
        assertEquals(3, s.activeDays)
        assertEquals(2, s.fullPrayerDays)
        assertEquals(2, s.bestStreak)
        assertEquals(3, s.perItem[WorshipItem.FAJR])
        assertEquals(10, s.itemPercent(WorshipItem.FAJR)) // 3 of 30 days
        assertEquals(5, s.weeks.size) // 7+7+7+7+2
        assertEquals(12, s.weeks.sumOf { it.done })
        assertEquals(4, s.completionPercent) // 12 / 270
    }

    @Test
    fun weekStatsMatchTheSevenDayView() {
        val log = (0..6).associate { today.minusDays(it.toLong()) to TrackerStats.PRAYERS }
        val s = TrackerStats.period(log, today, 7)
        assertEquals(7, s.bestStreak)
        assertEquals(1, s.weeks.size)
        assertEquals(35, s.totalDone)
    }
}
