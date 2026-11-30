package com.qiblio.app

import com.qiblio.app.domain.prayer.AsrMethod
import com.qiblio.app.domain.prayer.CalculationMethod
import com.qiblio.app.domain.prayer.Prayer
import com.qiblio.app.domain.prayer.PrayerParams
import com.qiblio.app.domain.prayer.PrayerTimeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

/**
 * Checks every prayer separately, in several places and on several dates.
 *
 * 1. [diyanet] holds 54 rows of the tables published by Diyanet İşleri Başkanlığı, as republished
 *    by national news sites (Habertürk, Hukuki Haber, Yeni Şafak, Milliyet, Gazete Vatan): 5
 *    provinces in November 2026, İstanbul in September and December 2026 and 12 districts in
 *    August/September 2026. Two sources were cross-checked for every İstanbul month; one site
 *    labelled its September rows one day early, so its rows were not used. Coordinates are the
 *    town centres; Diyanet's own reference point can differ slightly, so a minute of tolerance
 *    remains and only the borderline rounding cases may differ.
 * 2. [astronomical] holds exact times produced by an independent implementation of the NOAA solar
 *    position algorithm (bisection on the true solar altitude, no shared code with the app),
 *    for 14 places on both hemispheres, including the DST change days in Berlin, Sydney and
 *    Los Angeles. These catch errors in the astronomy itself (declination, equation of time,
 *    Asr shadow, time zones).
 */
class PrayerReferenceTest {

    private val calculator = PrayerTimeCalculator()
    private val turkey = ZoneId.of("Europe/Istanbul")

    private data class DiyanetRef(val place: String, val lat: Double, val lng: Double, val date: String, val times: List<String>)

    private val diyanet = listOf(
        // Provinces, November 2026
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-11-01", listOf("06:02", "07:28", "12:53", "15:41", "18:08", "19:29")),
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-11-05", listOf("06:06", "07:32", "12:53", "15:37", "18:03", "19:24")),
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-11-10", listOf("06:11", "07:38", "12:53", "15:33", "17:58", "19:20")),
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-11-15", listOf("06:16", "07:44", "12:54", "15:29", "17:53", "19:16")),
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-11-20", listOf("06:21", "07:50", "12:55", "15:26", "17:49", "19:13")),
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-11-24", listOf("06:25", "07:55", "12:56", "15:24", "17:47", "19:11")),
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-11-30", listOf("06:31", "08:01", "12:58", "15:22", "17:44", "19:09")),
        DiyanetRef("Diyarbakır", 37.9144, 40.2306, "2026-11-01", listOf("05:15", "06:37", "12:08", "15:02", "17:28", "18:45")),
        DiyanetRef("Diyarbakır", 37.9144, 40.2306, "2026-11-05", listOf("05:19", "06:42", "12:08", "14:58", "17:24", "18:41")),
        DiyanetRef("Diyarbakır", 37.9144, 40.2306, "2026-11-10", listOf("05:24", "06:47", "12:08", "14:55", "17:19", "18:37")),
        DiyanetRef("Diyarbakır", 37.9144, 40.2306, "2026-11-15", listOf("05:28", "06:52", "12:09", "14:51", "17:15", "18:34")),
        DiyanetRef("Diyarbakır", 37.9144, 40.2306, "2026-11-20", listOf("05:33", "06:58", "12:10", "14:49", "17:12", "18:31")),
        DiyanetRef("Diyarbakır", 37.9144, 40.2306, "2026-11-24", listOf("05:37", "07:02", "12:11", "14:47", "17:10", "18:30")),
        DiyanetRef("Diyarbakır", 37.9144, 40.2306, "2026-11-30", listOf("05:42", "07:08", "12:13", "14:46", "17:08", "18:28")),
        DiyanetRef("Ankara", 39.9334, 32.8597, "2026-11-01", listOf("05:46", "07:10", "12:37", "15:27", "17:54", "19:14")),
        DiyanetRef("Ankara", 39.9334, 32.8597, "2026-11-10", listOf("05:55", "07:20", "12:37", "15:20", "17:45", "19:05")),
        DiyanetRef("Ankara", 39.9334, 32.8597, "2026-11-20", listOf("06:04", "07:32", "12:39", "15:13", "17:36", "18:58")),
        DiyanetRef("Ankara", 39.9334, 32.8597, "2026-11-24", listOf("06:08", "07:36", "12:40", "15:12", "17:34", "18:57")),
        DiyanetRef("Ankara", 39.9334, 32.8597, "2026-11-30", listOf("06:14", "07:43", "12:42", "15:10", "17:32", "18:55")),
        DiyanetRef("Erzurum", 39.9043, 41.2679, "2026-11-01", listOf("05:12", "06:36", "12:04", "14:54", "17:21", "18:40")),
        DiyanetRef("Erzurum", 39.9043, 41.2679, "2026-11-10", listOf("05:21", "06:47", "12:04", "14:46", "17:11", "18:31")),
        DiyanetRef("Erzurum", 39.9043, 41.2679, "2026-11-20", listOf("05:31", "06:58", "12:05", "14:40", "17:03", "18:25")),
        DiyanetRef("Erzurum", 39.9043, 41.2679, "2026-11-24", listOf("05:35", "07:02", "12:06", "14:38", "17:00", "18:23")),
        DiyanetRef("Erzurum", 39.9043, 41.2679, "2026-11-30", listOf("05:40", "07:09", "12:08", "14:36", "16:58", "18:21")),
        DiyanetRef("İzmir", 38.4237, 27.1428, "2026-11-01", listOf("06:08", "07:30", "13:00", "15:53", "18:20", "19:37")),
        DiyanetRef("İzmir", 38.4237, 27.1428, "2026-11-10", listOf("06:16", "07:40", "13:00", "15:46", "18:10", "19:29")),
        DiyanetRef("İzmir", 38.4237, 27.1428, "2026-11-20", listOf("06:26", "07:51", "13:02", "15:40", "18:03", "19:23")),
        DiyanetRef("İzmir", 38.4237, 27.1428, "2026-11-24", listOf("06:29", "07:55", "13:03", "15:38", "18:01", "19:21")),
        DiyanetRef("İzmir", 38.4237, 27.1428, "2026-11-30", listOf("06:35", "08:01", "13:05", "15:37", "17:58", "19:20")),
        // İstanbul, September and December 2026
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-09-08", listOf("05:02", "06:30", "13:07", "16:43", "19:34", "20:56")),
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-09-09", listOf("05:03", "06:31", "13:07", "16:42", "19:32", "20:54")),
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-09-11", listOf("05:06", "06:33", "13:06", "16:39", "19:29", "20:50")),
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-09-12", listOf("05:07", "06:34", "13:06", "16:38", "19:27", "20:48")),
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-09-13", listOf("05:08", "06:35", "13:05", "16:37", "19:25", "20:46")),
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-09-18", listOf("05:14", "06:40", "13:03", "16:32", "19:17", "20:37")),
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-12-07", listOf("06:37", "08:08", "13:00", "15:22", "17:43", "19:09")),
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-12-14", listOf("06:42", "08:14", "13:04", "15:22", "17:43", "19:10")),
        DiyanetRef("İstanbul", 41.0082, 28.9784, "2026-12-21", listOf("06:46", "08:18", "13:07", "15:25", "17:46", "19:12")),
        // Districts, August/September 2026
        DiyanetRef("Tire", 38.0889, 27.7353, "2026-08-30", listOf("05:04", "06:30", "13:15", "16:55", "19:50", "21:10")),
        DiyanetRef("Tire", 38.0889, 27.7353, "2026-09-08", listOf("05:14", "06:38", "13:12", "16:47", "19:36", "20:55")),
        DiyanetRef("Kemalpaşa", 38.4264, 27.4183, "2026-09-09", listOf("05:15", "06:39", "13:13", "16:47", "19:36", "20:55")),
        DiyanetRef("Kemalpaşa", 38.4264, 27.4183, "2026-09-17", listOf("05:24", "06:46", "13:10", "16:39", "19:24", "20:41")),
        DiyanetRef("Selçuk", 37.9500, 27.3667, "2026-09-01", listOf("05:08", "06:33", "13:16", "16:54", "19:48", "21:08")),
        DiyanetRef("Selçuk", 37.9500, 27.3667, "2026-09-24", listOf("05:32", "06:53", "13:08", "16:32", "19:13", "20:29")),
        DiyanetRef("Kurtalan", 37.9275, 41.7006, "2026-08-30", listOf("04:08", "05:34", "12:19", "15:59", "18:54", "20:14")),
        DiyanetRef("Kurtalan", 37.9275, 41.7006, "2026-09-12", listOf("04:23", "05:45", "12:15", "15:47", "18:34", "19:51")),
        DiyanetRef("Akçakale", 36.7106, 38.9478, "2026-08-30", listOf("04:23", "05:46", "12:30", "16:09", "19:04", "20:22")),
        DiyanetRef("Yeşilyurt", 40.0019, 36.2286, "2026-08-28", listOf("04:22", "05:52", "12:42", "16:24", "19:21", "20:45")),
        DiyanetRef("Foça", 38.6708, 26.7575, "2026-08-30", listOf("05:06", "06:33", "13:19", "16:59", "19:55", "21:16")),
        DiyanetRef("Çeşme", 38.3236, 26.3031, "2026-08-30", listOf("05:09", "06:35", "13:21", "17:01", "19:56", "21:17")),
        DiyanetRef("Gazipaşa", 36.2689, 32.3164, "2026-08-31", listOf("04:51", "06:14", "12:56", "16:34", "19:28", "20:46")),
        DiyanetRef("Serik", 36.9172, 31.0997, "2026-08-30", listOf("04:53", "06:18", "13:01", "16:40", "19:35", "20:54")),
        DiyanetRef("İliç", 39.4558, 38.5642, "2026-08-28", listOf("04:14", "05:43", "12:32", "16:14", "19:11", "20:34")),
        DiyanetRef("Güroymak", 38.5767, 42.0233, "2026-08-25", listOf("03:59", "05:28", "12:19", "16:02", "19:01", "20:23")),
    )

    @Test
    fun diyanetTimesStayWithinOneMinuteOfPublishedTables() {
        val prayers = Prayer.entries
        val exact = IntArray(6)
        val early = IntArray(6)
        val late = IntArray(6)
        for (ref in diyanet) {
            val t = calculator.calculate(LocalDate.parse(ref.date), ref.lat, ref.lng, turkey, PrayerParams(method = CalculationMethod.DIYANET))
            assertNotNull("${ref.place} ${ref.date}", t)
            prayers.forEachIndexed { i, prayer ->
                val diff = Duration.between(LocalTime.parse(ref.times[i]), t!![prayer].toLocalTime()).toMinutes()
                assertTrue("${ref.place} ${ref.date} $prayer: expected ${ref.times[i]} got ${t[prayer].toLocalTime()}", abs(diff) <= 1)
                when {
                    diff == 0L -> exact[i]++
                    diff < 0L -> early[i]++
                    else -> late[i]++
                }
            }
        }
        val n = diyanet.size
        prayers.forEachIndexed { i, p -> println("Diyanet $p: exact ${exact[i]}/$n, 1 min early ${early[i]}, 1 min late ${late[i]}") }
        // Starting a prayer (or breaking the fast) early is the dangerous direction.
        for (p in listOf(Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)) {
            assertEquals("$p must never be earlier than Diyanet", 0, early[p.ordinal])
        }
        // A late Imsak would let someone keep eating after dawn; a late sunrise would let Fajr run too long.
        assertEquals("Fajr late", 0, late[Prayer.FAJR.ordinal])
        assertEquals("Sunrise late", 0, late[Prayer.SUNRISE.ordinal])
        assertTrue("overall exact ${exact.sum()} of ${n * 6}", exact.sum() >= (n * 6 * 0.90).toInt())
    }

    private data class AstroRef(
        val place: String,
        val lat: Double,
        val lng: Double,
        val zone: String,
        val date: String,
        val method: CalculationMethod,
        val asrFactor: Int,
        val times: List<String>,
    )

    /** Exact (seconds) local times from the independent NOAA-based reference implementation. */
    private val astronomical = listOf(
        AstroRef("London", 51.5074, -0.1278, "Europe/London", "2026-11-24", CalculationMethod.MUSLIM_WORLD_LEAGUE, 1, listOf("05:33:36", "07:33:17", "11:47:10", "13:40:35", "16:00:36", "17:53:40")),
        AstroRef("Mecca", 21.4225, 39.8262, "Asia/Riyadh", "2026-11-24", CalculationMethod.MUSLIM_WORLD_LEAGUE, 1, listOf("05:19:19", "06:37:12", "12:07:19", "15:15:23", "17:37:17", "18:50:43")),
        AstroRef("New York", 40.7128, -74.006, "America/New_York", "2026-07-01", CalculationMethod.ISNA, 1, listOf("03:49:35", "05:28:38", "12:59:58", "16:59:54", "20:31:05", "22:09:58")),
        AstroRef("Lahore", 31.5204, 74.3587, "Asia/Karachi", "2026-03-15", CalculationMethod.KARACHI, 1, listOf("04:52:19", "06:13:03", "12:11:30", "15:36:21", "18:10:26", "19:31:17")),
        AstroRef("Lahore (Hanafi)", 31.5204, 74.3587, "Asia/Karachi", "2026-03-15", CalculationMethod.KARACHI, 2, listOf("04:52:19", "06:13:03", "12:11:30", "16:28:32", "18:10:26", "19:31:17")),
        AstroRef("Jakarta", -6.2088, 106.8456, "Asia/Jakarta", "2026-01-15", CalculationMethod.KEMENAG, 1, listOf("04:24:42", "05:48:34", "12:01:55", "15:26:53", "18:15:13", "19:30:07")),
        AstroRef("Sydney (DST starts)", -33.8688, 151.2093, "Australia/Sydney", "2026-10-04", CalculationMethod.MUSLIM_WORLD_LEAGUE, 1, listOf("05:04:14", "06:28:46", "12:44:01", "16:16:54", "18:59:48", "20:19:29")),
        AstroRef("Berlin (DST starts)", 52.52, 13.405, "Europe/Berlin", "2026-03-29", CalculationMethod.MUSLIM_WORLD_LEAGUE, 1, listOf("04:48:02", "06:48:02", "13:11:07", "16:39:46", "19:35:17", "21:28:18")),
        AstroRef("Los Angeles (DST ends)", 34.0522, -118.2437, "America/Los_Angeles", "2026-11-01", CalculationMethod.ISNA, 1, listOf("05:02:34", "06:12:42", "11:36:29", "14:37:00", "16:59:52", "18:09:58")),
        AstroRef("Cape Town", -33.9249, 18.4241, "Africa/Johannesburg", "2026-06-21", CalculationMethod.MUSLIM_WORLD_LEAGUE, 1, listOf("06:21:48", "07:51:19", "12:48:07", "15:26:58", "17:44:54", "19:09:23")),
        AstroRef("Cairo", 30.0444, 31.2357, "Africa/Cairo", "2026-05-10", CalculationMethod.EGYPTIAN, 1, listOf("04:27:28", "06:05:04", "12:51:28", "16:28:27", "19:38:16", "21:04:57")),
        AstroRef("İstanbul (MWL)", 41.0082, 28.9784, "Europe/Istanbul", "2026-06-21", CalculationMethod.MUSLIM_WORLD_LEAGUE, 1, listOf("03:24:08", "05:32:01", "13:05:53", "17:06:49", "20:39:45", "22:38:12")),
        AstroRef("Moscow", 55.7558, 37.6173, "Europe/Moscow", "2026-02-10", CalculationMethod.RUSSIA, 1, listOf("06:14:02", "08:05:28", "12:43:45", "14:52:57", "17:22:52", "19:07:21")),
        AstroRef("Kuala Lumpur", 3.139, 101.6869, "Asia/Kuala_Lumpur", "2026-09-23", CalculationMethod.JAKIM, 1, listOf("05:45:42", "07:02:29", "13:05:44", "16:11:35", "19:08:56", "20:17:42")),
    )

    @Test
    fun everyPrayerMatchesAnIndependentAstronomicalReference() {
        var worst = 0L
        for (ref in astronomical) {
            val params = PrayerParams(
                method = ref.method,
                asrMethod = if (ref.asrFactor == 2) AsrMethod.HANAFI else AsrMethod.STANDARD,
            )
            val t = calculator.calculate(LocalDate.parse(ref.date), ref.lat, ref.lng, ZoneId.of(ref.zone), params)
            assertNotNull(ref.place, t)
            Prayer.entries.forEachIndexed { i, prayer ->
                val expected = LocalTime.parse(ref.times[i])
                val seconds = abs(Duration.between(expected, t!![prayer].toLocalTime()).seconds)
                worst = maxOf(worst, seconds)
                // The app shows whole minutes: 30 s of rounding plus at most 15 s of model difference.
                assertTrue("${ref.place} $prayer: reference $expected, app ${t[prayer].toLocalTime()}", seconds <= 45)
            }
        }
        println("Astronomical reference: worst difference $worst s over ${astronomical.size * 6} times")
    }

    @Test
    fun daylightSavingChangeDaysUseTheNewOffset() {
        val berlin = calculator.calculate(LocalDate.of(2026, 3, 29), 52.52, 13.405, ZoneId.of("Europe/Berlin"), PrayerParams())!!
        assertEquals(7200, berlin.dhuhr.offset.totalSeconds)
        val la = calculator.calculate(LocalDate.of(2026, 11, 1), 34.0522, -118.2437, ZoneId.of("America/Los_Angeles"), PrayerParams(method = CalculationMethod.ISNA))!!
        assertEquals(-8 * 3600, la.fajr.offset.totalSeconds)
    }
}
