package com.qiblio.app.domain.hijri

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

/** A Hijri (Islamic lunar) date. [month] is 1..12 (1 = Muharram, 9 = Ramadan). */
data class HijriDate(val year: Int, val month: Int, val day: Int) {
    init {
        require(month in 1..12) { "month must be 1..12" }
        require(day in 1..30) { "day must be 1..30" }
    }
}

/** Converts a Gregorian date to a Hijri date. */
fun interface HijriEngine {
    fun toHijri(date: LocalDate): HijriDate
}

/** Umm al-Qura based conversion from java.time (available on Android API 26+ and on the JVM). */
class JavaTimeHijriEngine : HijriEngine {
    override fun toHijri(date: LocalDate): HijriDate {
        val h = HijrahDate.from(date)
        return HijriDate(
            year = h.get(ChronoField.YEAR),
            month = h.get(ChronoField.MONTH_OF_YEAR),
            day = h.get(ChronoField.DAY_OF_MONTH),
        )
    }
}

/**
 * Arithmetic (tabular, civil) Islamic calendar. Used only as a last-resort fallback because it
 * can differ from observed or Umm al-Qura dates by one or two days.
 */
class TabularHijriEngine : HijriEngine {
    override fun toHijri(date: LocalDate): HijriDate {
        val jd = floor(gregorianToJulianDay(date)) + 0.5
        val year = floor((30 * (jd - ISLAMIC_EPOCH) + 10646) / 10631).toInt()
        val month = min(12.0, ceil((jd - (29 + islamicToJulianDay(year, 1, 1))) / 29.5) + 1).toInt()
        val day = (jd - islamicToJulianDay(year, month, 1)).toInt() + 1
        return HijriDate(year, month.coerceIn(1, 12), day.coerceIn(1, 30))
    }

    private fun islamicToJulianDay(year: Int, month: Int, day: Int): Double =
        day + ceil(29.5 * (month - 1)) + (year - 1) * 354 + floor((3 + 11.0 * year) / 30) + ISLAMIC_EPOCH - 1

    private fun gregorianToJulianDay(date: LocalDate): Double = date.toEpochDay() + 2440587.5

    private companion object {
        const val ISLAMIC_EPOCH = 1948439.5
    }
}

/** Tries each engine in order; useful because platform calendars can throw outside their range. */
class FallbackHijriEngine(private val engines: List<HijriEngine>) : HijriEngine {
    override fun toHijri(date: LocalDate): HijriDate {
        var lastError: Throwable? = null
        for (engine in engines) {
            try {
                return engine.toHijri(date)
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw IllegalStateException("No Hijri engine could convert $date", lastError)
    }
}

/**
 * User facing Hijri calendar with a manual day offset (-2..+2) so the dates can be aligned with
 * local moon sighting or the national authority (e.g. Diyanet).
 */
class HijriCalendar(private val engine: HijriEngine, offsetDays: Int = 0) {
    val offsetDays: Int = offsetDays.coerceIn(-MAX_OFFSET, MAX_OFFSET)

    fun toHijri(date: LocalDate): HijriDate = engine.toHijri(date.plusDays(offsetDays.toLong()))

    /** Finds the Gregorian date for a Hijri date, searching forward from [from] up to [maxDays]. */
    fun findGregorian(target: HijriDate, from: LocalDate, maxDays: Int = 420): LocalDate? {
        var d = from
        repeat(maxDays) {
            if (toHijri(d) == target) return d
            d = d.plusDays(1)
        }
        return null
    }

    /** All Gregorian dates that belong to the given Hijri month (29 or 30 days). */
    fun gregorianDaysOfMonth(year: Int, month: Int, searchFrom: LocalDate): List<LocalDate> {
        val first = findGregorian(HijriDate(year, month, 1), searchFrom) ?: return emptyList()
        val days = mutableListOf<LocalDate>()
        var d = first
        while (true) {
            val h = toHijri(d)
            if (h.year != year || h.month != month) break
            days += d
            d = d.plusDays(1)
            if (days.size > 30) break
        }
        return days
    }

    companion object {
        const val MAX_OFFSET = 2
    }
}
