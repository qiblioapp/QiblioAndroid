package com.qiblio.app.domain.hijri

import java.time.DayOfWeek
import java.time.LocalDate

enum class IslamicDayType {
    HIJRI_NEW_YEAR,
    ASHURA,
    MAWLID,
    RAGHAIB,
    ISRA_MIRAJ,
    BARAAH,
    RAMADAN_START,
    QADR,
    EID_AL_FITR,
    ARAFAH,
    EID_AL_ADHA,
}

/**
 * A special day. For "night" events (kandil nights) [date] is the Gregorian day whose evening
 * starts the night, which is how they are commonly announced.
 */
data class IslamicDay(
    val type: IslamicDayType,
    val date: LocalDate,
    val isNight: Boolean,
    val hijri: HijriDate,
)

object IslamicDays {

    /** Special days whose (evening) date falls in [from, from + days). Sorted by date. */
    fun between(calendar: HijriCalendar, from: LocalDate, days: Int): List<IslamicDay> {
        val until = from.plusDays(days.toLong())
        val result = mutableListOf<IslamicDay>()
        // Start a day early so that a night event announced on `from` is not missed.
        var d = from.minusDays(1)
        val end = until.plusDays(1)
        while (d.isBefore(end)) {
            val h = calendar.toHijri(d)
            detect(d, h)?.let { if (!it.date.isBefore(from) && it.date.isBefore(until)) result += it }
            d = d.plusDays(1)
        }
        return result.distinctBy { it.type to it.date }.sortedBy { it.date }
    }

    fun upcoming(calendar: HijriCalendar, from: LocalDate, limit: Int = 12): List<IslamicDay> =
        between(calendar, from, 400).take(limit)

    private fun detect(day: LocalDate, h: HijriDate): IslamicDay? = when {
        h.month == 1 && h.day == 1 -> IslamicDay(IslamicDayType.HIJRI_NEW_YEAR, day, false, h)
        h.month == 1 && h.day == 10 -> IslamicDay(IslamicDayType.ASHURA, day, false, h)
        h.month == 3 && h.day == 12 -> IslamicDay(IslamicDayType.MAWLID, day.minusDays(1), true, h)
        h.month == 7 && h.day <= 7 && day.dayOfWeek == DayOfWeek.FRIDAY ->
            IslamicDay(IslamicDayType.RAGHAIB, day.minusDays(1), true, h)
        h.month == 7 && h.day == 27 -> IslamicDay(IslamicDayType.ISRA_MIRAJ, day.minusDays(1), true, h)
        h.month == 8 && h.day == 15 -> IslamicDay(IslamicDayType.BARAAH, day.minusDays(1), true, h)
        h.month == 9 && h.day == 1 -> IslamicDay(IslamicDayType.RAMADAN_START, day, false, h)
        h.month == 9 && h.day == 27 -> IslamicDay(IslamicDayType.QADR, day.minusDays(1), true, h)
        h.month == 10 && h.day == 1 -> IslamicDay(IslamicDayType.EID_AL_FITR, day, false, h)
        h.month == 12 && h.day == 9 -> IslamicDay(IslamicDayType.ARAFAH, day, false, h)
        h.month == 12 && h.day == 10 -> IslamicDay(IslamicDayType.EID_AL_ADHA, day, false, h)
        else -> null
    }

    /** Hijri year of the current or next Ramadan relative to [today]. */
    fun ramadanYear(calendar: HijriCalendar, today: LocalDate): Int {
        val h = calendar.toHijri(today)
        return if (h.month <= 9) h.year else h.year + 1
    }
}
