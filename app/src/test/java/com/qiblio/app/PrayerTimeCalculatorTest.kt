package com.qiblio.app

import com.qiblio.app.domain.prayer.CalculationMethod
import com.qiblio.app.domain.prayer.HighLatitudeRule
import com.qiblio.app.domain.prayer.Prayer
import com.qiblio.app.domain.prayer.PrayerAdjustments
import com.qiblio.app.domain.prayer.PrayerParams
import com.qiblio.app.domain.prayer.PrayerSchedule
import com.qiblio.app.domain.prayer.PrayerTimeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

class PrayerTimeCalculatorTest {

    private val calculator = PrayerTimeCalculator()
    private val istanbul = ZoneId.of("Europe/Istanbul")

    private fun assertNear(expected: String, actual: ZonedDateTime, toleranceMinutes: Long = 2) {
        val exp = LocalTime.parse(expected)
        val diff = abs(Duration.between(exp, actual.toLocalTime()).toMinutes())
        assertTrue("expected $expected but was ${actual.toLocalTime()}", diff <= toleranceMinutes)
    }

    /** Reference: Diyanet İşleri Başkanlığı published times for İstanbul, 11 September 2026 (05:06 06:33 13:06 16:39 19:29 20:50). */
    @Test
    fun diyanetIstanbulMatchesOfficialTimesWithinTwoMinutes() {
        val times = calculator.calculate(
            LocalDate.of(2026, 9, 11), 41.0082, 28.9784, istanbul,
            PrayerParams(method = CalculationMethod.DIYANET),
        )
        assertNotNull(times)
        times!!
        assertNear("05:06", times.fajr)
        assertNear("06:33", times.sunrise)
        assertNear("13:06", times.dhuhr)
        assertNear("16:39", times.asr)
        assertNear("19:29", times.maghrib)
        assertNear("20:50", times.isha)
    }

    /** Reference: Diyanet times for İstanbul, 18 September 2026. */
    @Test
    fun diyanetIstanbulSecondReferenceDay() {
        val times = calculator.calculate(
            LocalDate.of(2026, 9, 18), 41.0082, 28.9784, istanbul,
            PrayerParams(method = CalculationMethod.DIYANET),
        )!!
        assertNear("05:14", times.fajr)
        assertNear("06:40", times.sunrise)
        assertNear("13:03", times.dhuhr)
        assertNear("16:32", times.asr)
        assertNear("19:17", times.maghrib)
        assertNear("20:37", times.isha)
    }

    @Test
    fun timesAreInChronologicalOrderForAllMethods() {
        val zone = ZoneId.of("Asia/Riyadh")
        for (method in CalculationMethod.entries) {
            val t = calculator.calculate(LocalDate.of(2026, 3, 1), 21.4225, 39.8262, zone, PrayerParams(method = method))
            assertNotNull("method $method", t)
            t!!
            val list = Prayer.entries.map { t[it] }
            for (i in 1 until list.size) {
                assertTrue("$method: ${Prayer.entries[i - 1]} must be before ${Prayer.entries[i]}", list[i - 1].isBefore(list[i]))
            }
        }
    }

    @Test
    fun ummAlQuraIshaIsNinetyMinutesAfterMaghribAndTwoHoursInRamadan() {
        val zone = ZoneId.of("Asia/Riyadh")
        val params = PrayerParams(method = CalculationMethod.UMM_AL_QURA)
        val normal = calculator.calculate(LocalDate.of(2026, 5, 1), 21.4225, 39.8262, zone, params)!!
        assertEquals(90L, Duration.between(normal.maghrib, normal.isha).toMinutes())
        val ramadan = calculator.calculate(LocalDate.of(2026, 3, 1), 21.4225, 39.8262, zone, params, isRamadan = true)!!
        assertEquals(120L, Duration.between(ramadan.maghrib, ramadan.isha).toMinutes())
    }

    @Test
    fun hanafiAsrIsLaterThanStandardAsr() {
        val standard = calculator.calculate(LocalDate.of(2026, 7, 1), 24.8607, 67.0011, ZoneId.of("Asia/Karachi"), PrayerParams(method = CalculationMethod.KARACHI))!!
        val hanafi = calculator.calculate(
            LocalDate.of(2026, 7, 1), 24.8607, 67.0011, ZoneId.of("Asia/Karachi"),
            PrayerParams(method = CalculationMethod.KARACHI, asrMethod = com.qiblio.app.domain.prayer.AsrMethod.HANAFI),
        )!!
        assertTrue(hanafi.asr.isAfter(standard.asr))
    }

    @Test
    fun daylightSavingTimeIsAppliedAutomatically() {
        val london = ZoneId.of("Europe/London")
        val params = PrayerParams(method = CalculationMethod.MUSLIM_WORLD_LEAGUE)
        val before = calculator.calculate(LocalDate.of(2026, 3, 28), 51.5074, -0.1278, london, params)!!
        val after = calculator.calculate(LocalDate.of(2026, 3, 29), 51.5074, -0.1278, london, params)!!
        // Solar noon moves by seconds per day, but the clock moves forward by one hour on 29 March.
        assertEquals(1, after.dhuhr.hour - before.dhuhr.hour)
        val instantGap = Duration.between(before.dhuhr.toInstant(), after.dhuhr.toInstant()).toMinutes()
        assertTrue("gap was $instantGap", abs(instantGap - 24 * 60) <= 2)
    }

    @Test
    fun userAdjustmentsShiftTimes() {
        val base = calculator.calculate(LocalDate.of(2026, 9, 11), 41.0082, 28.9784, istanbul, PrayerParams(method = CalculationMethod.DIYANET))!!
        val shifted = calculator.calculate(
            LocalDate.of(2026, 9, 11), 41.0082, 28.9784, istanbul,
            PrayerParams(method = CalculationMethod.DIYANET, userAdjustments = PrayerAdjustments(maghrib = 2, fajr = -3)),
        )!!
        assertEquals(2L, Duration.between(base.maghrib, shifted.maghrib).toMinutes())
        assertEquals(-3L, Duration.between(base.fajr, shifted.fajr).toMinutes())
    }

    @Test
    fun highLatitudeRuleProvidesTimesWhereTwilightNeverEnds() {
        val oslo = ZoneId.of("Europe/Oslo")
        val date = LocalDate.of(2026, 6, 21)
        val withoutRule = calculator.calculate(date, 59.9139, 10.7522, oslo,
            PrayerParams(method = CalculationMethod.MUSLIM_WORLD_LEAGUE, highLatitudeRule = HighLatitudeRule.NONE))
        assertNull(withoutRule)
        val withRule = calculator.calculate(date, 59.9139, 10.7522, oslo,
            PrayerParams(method = CalculationMethod.MUSLIM_WORLD_LEAGUE, highLatitudeRule = HighLatitudeRule.ANGLE_BASED))
        assertNotNull(withRule)
        assertTrue(withRule!!.fajr.isBefore(withRule.sunrise))
        assertTrue(withRule.isha.isAfter(withRule.maghrib))
    }

    @Test
    fun nextPrayerRollsOverToTomorrowFajrAfterIsha() {
        val params = PrayerParams(method = CalculationMethod.DIYANET)
        val today = calculator.calculate(LocalDate.of(2026, 9, 11), 41.0082, 28.9784, istanbul, params)!!
        val tomorrow = calculator.calculate(LocalDate.of(2026, 9, 12), 41.0082, 28.9784, istanbul, params)!!
        val lateNight = today.isha.plusMinutes(30)
        val next = PrayerSchedule.next(lateNight, today, tomorrow)
        assertEquals(Prayer.FAJR, next.prayer)
        assertEquals(tomorrow.fajr, next.time)
        val afternoon = today.dhuhr.plusMinutes(1)
        assertEquals(Prayer.ASR, PrayerSchedule.next(afternoon, today, tomorrow).prayer)
    }

    @Test
    fun countdownFormatting() {
        assertEquals("01:02:03", PrayerSchedule.formatCountdown(Duration.ofSeconds(3723)))
        assertEquals("00:00:00", PrayerSchedule.formatCountdown(Duration.ofSeconds(-5)))
    }

    @Test
    fun defaultMethodPerCountry() {
        assertEquals(CalculationMethod.DIYANET, CalculationMethod.defaultForCountry("tr"))
        assertEquals(CalculationMethod.UMM_AL_QURA, CalculationMethod.defaultForCountry("SA"))
        assertEquals(CalculationMethod.MUSLIM_WORLD_LEAGUE, CalculationMethod.defaultForCountry(null))
    }
}
