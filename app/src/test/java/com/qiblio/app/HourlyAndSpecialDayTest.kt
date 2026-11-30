package com.qiblio.app

import com.qiblio.app.data.catalog.HourlyVerses
import com.qiblio.app.domain.hijri.HijriDate
import com.qiblio.app.domain.hijri.IslamicDay
import com.qiblio.app.domain.hijri.IslamicDayType
import com.qiblio.app.domain.hijri.ReminderWhen
import com.qiblio.app.domain.hijri.SpecialDayReminders
import com.qiblio.app.domain.quran.HourlyVersePlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class HourlyAndSpecialDayTest {

    @Test
    fun hourlyVerseDoesNotRepeatWithinACycleOrAtItsBoundary() {
        val n = HourlyVerses.pool.size
        assertTrue("pool should hold at least 60 verses, has $n", n >= 60)
        for (cycle in -3L..40L) {
            val seen = (0 until n).map { HourlyVersePlan.indexFor(cycle * n + it, n) }
            assertEquals("cycle $cycle is a permutation", n, seen.toSet().size)
            val lastOfPrevious = HourlyVersePlan.indexFor(cycle * n - 1, n)
            assertTrue("no repeat across the boundary of cycle $cycle", lastOfPrevious != seen.first())
        }
        // consecutive hours never show the same verse
        for (h in 0L..5_000L) assertTrue("hour $h", HourlyVerses.refFor(h) != HourlyVerses.refFor(h + 1))
    }

    @Test
    fun hourlyPlanIsDeterministicAndHistoryMatches() {
        val hour = 494_000L
        assertEquals(HourlyVerses.refFor(hour), HourlyVerses.refFor(hour))
        val history = HourlyVerses.history(hour, 24)
        assertEquals(24, history.size)
        assertEquals(hour to HourlyVerses.refFor(hour), history.first())
        assertEquals((hour - 23) to HourlyVerses.refFor(hour - 23), history.last())
        assertTrue(HourlyVerses.pool.all { it.toAyah - it.fromAyah <= 1 && it.surah in 1..114 })
    }

    private fun day(type: IslamicDayType, date: LocalDate, night: Boolean) = IslamicDay(type, date, night, HijriDate(1448, 7, 1))

    @Test
    fun kandilIsAnnouncedTheMorningOfItsEvening() {
        val r = SpecialDayReminders.reminderFor(day(IslamicDayType.RAGHAIB, LocalDate.of(2026, 12, 10), true))
        assertEquals(ReminderWhen.TONIGHT, r.whenKind)
        assertEquals(LocalDateTime.of(2026, 12, 10, 10, 0), r.at)
        assertEquals(LocalDateTime.of(2026, 12, 11, 0, 0), r.relevantUntil)
    }

    @Test
    fun ramadanAndEidsAreAnnouncedTheEveningBefore() {
        for (type in listOf(IslamicDayType.RAMADAN_START, IslamicDayType.EID_AL_FITR, IslamicDayType.EID_AL_ADHA)) {
            val r = SpecialDayReminders.reminderFor(day(type, LocalDate.of(2027, 2, 8), false))
            assertEquals(ReminderWhen.TOMORROW, r.whenKind)
            assertEquals(LocalDateTime.of(2027, 2, 7, 20, 0), r.at)
            assertTrue(r.at.isBefore(r.relevantUntil))
        }
        val ashura = SpecialDayReminders.reminderFor(day(IslamicDayType.ASHURA, LocalDate.of(2027, 6, 15), false))
        assertEquals(ReminderWhen.TODAY, ashura.whenKind)
        assertEquals(LocalDateTime.of(2027, 6, 15, 9, 0), ashura.at)
    }
}
