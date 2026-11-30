package com.qiblio.app

import com.qiblio.app.domain.hijri.IslamicDayType
import com.qiblio.app.domain.hijri.SpecialDayKeys
import com.qiblio.app.domain.prayer.FastDay
import com.qiblio.app.domain.prayer.PrayerSchedule
import com.qiblio.app.domain.prayer.RamadanCountdowns
import com.qiblio.app.domain.prayer.RamadanPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class RamadanAndDaysTest {
    private val istanbul = ZoneId.of("Europe/Istanbul")

    private fun at(date: String, time: String, zone: ZoneId = istanbul): ZonedDateTime =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), zone)

    /** Three fasting days starting 2027-02-08 (1 Ramadan 1448 in the Diyanet calendar). */
    private val days = listOf(
        FastDay(1, LocalDate.parse("2027-02-08"), at("2027-02-08", "06:20"), at("2027-02-08", "18:05")),
        FastDay(2, LocalDate.parse("2027-02-09"), at("2027-02-09", "06:19"), at("2027-02-09", "18:06")),
        FastDay(3, LocalDate.parse("2027-02-10"), at("2027-02-10", "06:18"), at("2027-02-10", "18:07")),
    )
    private val eve = at("2027-02-07", "18:04")

    @Test
    fun ramadanCountdownPhases() {
        val before = RamadanCountdowns.compute(at("2027-02-01", "12:00"), days, eve)!!
        assertEquals(RamadanPhase.BEFORE, before.phase)
        assertEquals(7L, before.daysUntil)

        // The first sahur night starts at Maghrib on the eve.
        val eveAfternoon = RamadanCountdowns.compute(at("2027-02-07", "17:00"), days, eve)!!
        assertEquals(RamadanPhase.BEFORE, eveAfternoon.phase)
        val firstNight = RamadanCountdowns.compute(at("2027-02-07", "23:00"), days, eve)!!
        assertEquals(RamadanPhase.UNTIL_SAHUR_END, firstNight.phase)
        assertEquals(1, firstNight.dayOfRamadan)
        assertEquals(days[0].imsak, firstNight.target)

        val fasting = at("2027-02-08", "12:00")
        val day1 = RamadanCountdowns.compute(fasting, days, eve)!!
        assertEquals(RamadanPhase.UNTIL_IFTAR, day1.phase)
        assertEquals(days[0].iftar, day1.target)
        assertEquals("06:05:00", PrayerSchedule.formatCountdown(day1.remaining(fasting)))

        val afterIftar = RamadanCountdowns.compute(at("2027-02-08", "20:00"), days, eve)!!
        assertEquals(RamadanPhase.UNTIL_SAHUR_END, afterIftar.phase)
        assertEquals(2, afterIftar.dayOfRamadan)
        assertEquals(days[1].imsak, afterIftar.target)

        val exactlyIftar = RamadanCountdowns.compute(days[1].iftar, days, eve)!!
        assertEquals("At iftar the next sahur is counted", RamadanPhase.UNTIL_SAHUR_END, exactlyIftar.phase)
        assertEquals(3, exactlyIftar.dayOfRamadan)

        val ended = RamadanCountdowns.compute(at("2027-02-10", "19:00"), days, eve)!!
        assertEquals(RamadanPhase.ENDED, ended.phase)
        assertNull(ended.target)
        assertEquals(Duration.ZERO, ended.remaining(at("2027-02-10", "19:00")))

        assertNull(RamadanCountdowns.compute(fasting, emptyList(), eve))
    }

    @Test
    fun ramadanCountdownWithoutEveUsesTwelveHourWindow() {
        assertEquals(RamadanPhase.BEFORE, RamadanCountdowns.compute(at("2027-02-07", "16:00"), days, null)!!.phase)
        assertEquals(RamadanPhase.UNTIL_SAHUR_END, RamadanCountdowns.compute(at("2027-02-07", "19:00"), days, null)!!.phase)
    }

    @Test
    fun ramadanCountdownAcrossDaylightSavingChange() {
        // New York switches to summer time at 02:00 on 2026-03-08, during Ramadan 1447.
        val ny = ZoneId.of("America/New_York")
        val fasts = listOf(
            FastDay(18, LocalDate.parse("2026-03-07"), at("2026-03-07", "05:30", ny), at("2026-03-07", "18:00", ny)),
            FastDay(19, LocalDate.parse("2026-03-08"), at("2026-03-08", "05:30", ny), at("2026-03-08", "19:00", ny)),
        )
        val now = at("2026-03-07", "19:00", ny)
        val c = RamadanCountdowns.compute(now, fasts, null)!!
        assertEquals(RamadanPhase.UNTIL_SAHUR_END, c.phase)
        // 10.5 hours on the wall clock, but one hour is skipped by the clock change.
        assertEquals(Duration.ofMinutes(9 * 60 + 30), c.remaining(now))
        assertEquals("09:30:00", PrayerSchedule.formatCountdown(c.remaining(now)))
    }

    @Test
    fun specialDayKeysCoverEveryDay() {
        val seedKeys = listOf(
            "regaip", "mirac", "berat", "ramazan", "kadir", "ramazan_bayrami",
            "arefe", "kurban_bayrami", "hicri_yilbasi", "asure", "mevlid",
        )
        val mapped = seedKeys.map { requireNotNull(SpecialDayKeys.typeOf(it)) { it } }
        assertEquals(IslamicDayType.entries.toSet(), mapped.toSet())
        assertEquals(IslamicDayType.QADR, SpecialDayKeys.typeOf(" Kadir "))
        assertEquals(IslamicDayType.EID_AL_ADHA, SpecialDayKeys.typeOf("kurban-bayrami"))
        assertEquals(IslamicDayType.ISRA_MIRAJ, SpecialDayKeys.typeOf("miraj"))
        assertNull(SpecialDayKeys.typeOf("cuma"))
        assertNull(SpecialDayKeys.typeOf(null))
    }
}
