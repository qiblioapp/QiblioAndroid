package com.qiblio.app

import com.qiblio.app.domain.hijri.FallbackHijriEngine
import com.qiblio.app.domain.hijri.HijriCalendar
import com.qiblio.app.domain.hijri.HijriDate
import com.qiblio.app.domain.hijri.HijriEngine
import com.qiblio.app.domain.hijri.IslamicDayType
import com.qiblio.app.domain.hijri.IslamicDays
import com.qiblio.app.domain.hijri.JavaTimeHijriEngine
import com.qiblio.app.domain.hijri.TabularHijriEngine
import com.qiblio.app.domain.qibla.QiblaCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

class QiblaAndHijriTest {

    @Test
    fun qiblaBearingsForKnownCities() {
        assertEquals(151.6, QiblaCalculator.bearing(41.0082, 28.9784), 0.5) // İstanbul
        assertEquals(58.5, QiblaCalculator.bearing(40.7128, -74.0060), 0.5) // New York
        assertEquals(119.0, QiblaCalculator.bearing(51.5074, -0.1278), 0.5) // London
        assertEquals(295.2, QiblaCalculator.bearing(-6.2088, 106.8456), 0.5) // Jakarta
    }

    @Test
    fun qiblaDistance() {
        assertEquals(2405.0, QiblaCalculator.distanceKm(41.0082, 28.9784), 15.0)
        assertTrue(QiblaCalculator.distanceKm(QiblaCalculator.KAABA_LATITUDE, QiblaCalculator.KAABA_LONGITUDE) < 0.01)
    }

    @Test
    fun signedDeltaTakesShortestPath() {
        assertEquals(20.0, QiblaCalculator.signedDelta(350.0, 10.0), 1e-9)
        assertEquals(-20.0, QiblaCalculator.signedDelta(10.0, 350.0), 1e-9)
        assertEquals(0, QiblaCalculator.compassPointIndex(359.0))
        assertEquals(3, QiblaCalculator.compassPointIndex(151.6))
    }

    private val ummAlQura = HijriCalendar(JavaTimeHijriEngine())

    @Test
    fun ummAlQuraKnownDates() {
        assertEquals(HijriDate(1446, 9, 1), ummAlQura.toHijri(LocalDate.of(2025, 3, 1)))
        assertEquals(HijriDate(1446, 10, 1), ummAlQura.toHijri(LocalDate.of(2025, 3, 30)))
        assertEquals(HijriDate(1446, 12, 10), ummAlQura.toHijri(LocalDate.of(2025, 6, 6)))
    }

    @Test
    fun offsetShiftsHijriDate() {
        val minusOne = HijriCalendar(JavaTimeHijriEngine(), offsetDays = -1)
        // Diyanet started Ramadan 1447 on 19 February 2026, one day after Umm al-Qura.
        assertEquals(HijriDate(1447, 9, 1), minusOne.toHijri(LocalDate.of(2026, 2, 19)))
        assertEquals(2, HijriCalendar(JavaTimeHijriEngine(), offsetDays = 9).offsetDays)
    }

    @Test
    fun tabularEngineStaysWithinTwoDaysOfUmmAlQura() {
        val tabular = TabularHijriEngine()
        val uq = JavaTimeHijriEngine()
        var d = LocalDate.of(2024, 1, 1)
        fun approxDays(h: HijriDate) = (h.year - 1) * 354.367 + (h.month - 1) * 29.5306 + h.day
        while (d.isBefore(LocalDate.of(2028, 1, 1))) {
            val a = uq.toHijri(d)
            val b = tabular.toHijri(d)
            assertTrue("$d: $a vs $b", abs(approxDays(a) - approxDays(b)) <= 2.6)
            d = d.plusDays(7)
        }
    }

    @Test
    fun fallbackEngineUsesNextEngineOnFailure() {
        val failing = HijriEngine { throw IllegalStateException("unsupported") }
        val engine = FallbackHijriEngine(listOf(failing, JavaTimeHijriEngine()))
        assertEquals(HijriDate(1446, 9, 1), engine.toHijri(LocalDate.of(2025, 3, 1)))
    }

    @Test
    fun specialDaysOf2026MatchPublishedCalendar() {
        val days = IslamicDays.between(ummAlQura, LocalDate.of(2026, 1, 1), 365)
        fun dateOf(type: IslamicDayType) = days.first { it.type == type }.date
        // Published by Diyanet for 2026 (these coincide with Umm al-Qura).
        assertEquals(LocalDate.of(2026, 1, 15), dateOf(IslamicDayType.ISRA_MIRAJ))
        assertEquals(LocalDate.of(2026, 2, 2), dateOf(IslamicDayType.BARAAH))
        assertEquals(LocalDate.of(2026, 3, 20), dateOf(IslamicDayType.EID_AL_FITR))
        assertEquals(LocalDate.of(2026, 5, 26), dateOf(IslamicDayType.ARAFAH))
        assertEquals(LocalDate.of(2026, 5, 27), dateOf(IslamicDayType.EID_AL_ADHA))
        assertEquals(LocalDate.of(2026, 12, 10), dateOf(IslamicDayType.RAGHAIB))
        assertTrue(days.zipWithNext().all { !it.first.date.isAfter(it.second.date) })
    }

    @Test
    fun ramadanDaysAreTwentyNineOrThirty() {
        val year = IslamicDays.ramadanYear(ummAlQura, LocalDate.of(2026, 11, 17))
        assertEquals(1448, year)
        val days = ummAlQura.gregorianDaysOfMonth(year, 9, LocalDate.of(2026, 11, 17))
        assertTrue(days.size == 29 || days.size == 30)
        assertEquals(HijriDate(1448, 9, 1), ummAlQura.toHijri(days.first()))
    }
}
