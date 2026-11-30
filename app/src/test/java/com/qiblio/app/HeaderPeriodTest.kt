package com.qiblio.app

import com.qiblio.app.domain.prayer.PrayerTimes
import com.qiblio.app.domain.time.HeaderPeriod
import com.qiblio.app.domain.time.HeaderPeriods
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class HeaderPeriodTest {
    private val zone = ZoneId.of("Europe/Istanbul")
    private val date = LocalDate.of(2026, 11, 30)
    private fun t(h: Int, m: Int) = ZonedDateTime.of(date, java.time.LocalTime.of(h, m), zone)
    private val times = PrayerTimes(date, zone, t(6, 0), t(7, 30), t(12, 30), t(14, 50), t(17, 10), t(18, 40))

    @Test
    fun followsThePrayerTimes() {
        assertEquals(HeaderPeriod.YATSI, HeaderPeriods.at(t(2, 0), times))
        assertEquals(HeaderPeriod.IMSAK, HeaderPeriods.at(t(6, 0), times))
        assertEquals(HeaderPeriod.IMSAK, HeaderPeriods.at(t(6, 35), times))   // 40 % of 90 min = 36 min
        assertEquals(HeaderPeriod.SABAH, HeaderPeriods.at(t(6, 36), times))
        assertEquals(HeaderPeriod.GUNES, HeaderPeriods.at(t(7, 30), times))
        assertEquals(HeaderPeriod.GUNES, HeaderPeriods.at(t(8, 59), times))   // at most 90 min of sunrise light
        assertEquals(HeaderPeriod.OGLE, HeaderPeriods.at(t(9, 0), times))
        assertEquals(HeaderPeriod.IKINDI, HeaderPeriods.at(t(14, 50), times))
        assertEquals(HeaderPeriod.AKSAM, HeaderPeriods.at(t(17, 10), times))
        assertEquals(HeaderPeriod.YATSI, HeaderPeriods.at(t(23, 59), times))
    }

    @Test
    fun shortMorningsKeepTheSunriseLightProportional() {
        // high-latitude winter day: sunrise 09:00, noon 11:30 → 40 % of 150 min = 60 min of sunrise light
        val short = PrayerTimes(date, zone, t(7, 0), t(9, 0), t(11, 30), t(12, 30), t(14, 0), t(16, 0))
        assertEquals(HeaderPeriod.GUNES, HeaderPeriods.at(t(9, 59), short))
        assertEquals(HeaderPeriod.OGLE, HeaderPeriods.at(t(10, 0), short))
    }
}
