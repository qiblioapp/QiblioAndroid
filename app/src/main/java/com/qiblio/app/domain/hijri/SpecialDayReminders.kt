package com.qiblio.app.domain.hijri

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** When a special-day reminder speaks about its day. */
enum class ReminderWhen { TONIGHT, TODAY, TOMORROW }

/**
 * A reminder for a special day. [relevantUntil]: after this moment a late delivery (device off,
 * deep sleep) is dropped instead of announcing something that has already passed.
 */
data class SpecialDayReminder(
    val day: IslamicDay,
    val at: LocalDateTime,
    val whenKind: ReminderWhen,
    val relevantUntil: LocalDateTime,
)

/**
 * Reminder times for kandil nights, Eids and other special days (local time of the user's location):
 * - kandil nights and the Night of Qadr: in the morning of the day whose evening starts the night
 *   ("Bu Akşam Regaib Kandili"), because the night begins at Maghrib of that day;
 * - start of Ramadan and the two Eids: the evening before ("Yarın …"), so the first sahur or the
 *   Eid morning can be prepared;
 * - other days (Hijri New Year, Ashura, Arafah): in the morning of the day itself.
 */
object SpecialDayReminders {
    val TONIGHT_AT: LocalTime = LocalTime.of(10, 0)
    val TODAY_AT: LocalTime = LocalTime.of(9, 0)
    val EVE_AT: LocalTime = LocalTime.of(20, 0)

    private val ANNOUNCED_THE_EVENING_BEFORE = setOf(
        IslamicDayType.RAMADAN_START, IslamicDayType.EID_AL_FITR, IslamicDayType.EID_AL_ADHA,
    )

    fun reminderFor(day: IslamicDay): SpecialDayReminder = when {
        day.isNight -> SpecialDayReminder(day, day.date.atTime(TONIGHT_AT), ReminderWhen.TONIGHT, day.date.plusDays(1).atStartOfDay())
        day.type in ANNOUNCED_THE_EVENING_BEFORE ->
            SpecialDayReminder(day, day.date.minusDays(1).atTime(EVE_AT), ReminderWhen.TOMORROW, day.date.atStartOfDay())
        else -> SpecialDayReminder(day, day.date.atTime(TODAY_AT), ReminderWhen.TODAY, day.date.plusDays(1).atStartOfDay())
    }

    /** Reminders whose time falls on [today] or within the following [days] days. */
    fun upcoming(calendar: HijriCalendar, today: LocalDate, days: Int): List<SpecialDayReminder> =
        IslamicDays.between(calendar, today, days + 1)
            .map(::reminderFor)
            .filter { !it.at.toLocalDate().isBefore(today) && it.at.toLocalDate().isBefore(today.plusDays(days.toLong())) }
            .sortedBy { it.at }
}
