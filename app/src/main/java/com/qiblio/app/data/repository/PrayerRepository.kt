package com.qiblio.app.data.repository

import com.qiblio.app.data.platform.RemoteRules
import com.qiblio.app.domain.hijri.HijriCalendar
import com.qiblio.app.domain.hijri.OfficialHijriCalendars
import com.qiblio.app.domain.hijri.OverrideHijriEngine
import com.qiblio.app.domain.hijri.HijriDate
import com.qiblio.app.domain.hijri.HijriEngine
import com.qiblio.app.domain.hijri.IslamicDay
import com.qiblio.app.domain.hijri.IslamicDays
import com.qiblio.app.domain.model.AppSettings
import com.qiblio.app.domain.model.SavedLocation
import com.qiblio.app.domain.prayer.PrayerRules
import com.qiblio.app.domain.prayer.PrayerTimeCalculator
import com.qiblio.app.domain.prayer.PrayerTimes
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class RamadanDay(val dayOfRamadan: Int, val date: LocalDate, val times: PrayerTimes?)

/** Offline prayer times, Hijri dates and special days derived from the user's settings. */
@Singleton
class PrayerRepository @Inject constructor(
    private val calculator: PrayerTimeCalculator,
    private val hijriEngine: HijriEngine,
    private val remoteRules: RemoteRules,
) {
    /**
     * Umm al-Qura calculation, corrected with officially announced month starts for the user's region
     * (built-in Diyanet table for Türkiye plus corrections published from the admin panel).
     */
    fun hijriCalendar(settings: AppSettings): HijriCalendar {
        val corrections = OfficialHijriCalendars.forRegion(settings.location?.countryCode, remoteRules.hijriCorrections())
        return HijriCalendar(OverrideHijriEngine(hijriEngine, corrections), settings.hijriOffset)
    }

    /** True when official (e.g. Diyanet) month starts are applied for the user's region. */
    fun usesOfficialCalendar(settings: AppSettings): Boolean =
        OfficialHijriCalendars.forRegion(settings.location?.countryCode, remoteRules.hijriCorrections()).isNotEmpty()

    fun zoneOf(location: SavedLocation?): ZoneId =
        location?.zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()

    fun today(settings: AppSettings): LocalDate = LocalDate.now(zoneOf(settings.location))

    fun hijri(date: LocalDate, settings: AppSettings): HijriDate? =
        runCatching { hijriCalendar(settings).toHijri(date) }.getOrNull()

    fun timesFor(date: LocalDate, settings: AppSettings): PrayerTimes? {
        val location = settings.location ?: return null
        val isRamadan = hijri(date, settings)?.month == 9
        return calculator.calculate(
            date = date,
            latitude = location.latitude,
            longitude = location.longitude,
            zone = zoneOf(location),
            params = PrayerRules.effectiveParams(settings, remoteRules.prayerRules()),
            isRamadan = isRamadan,
        )
    }

    fun monthTimes(month: YearMonth, settings: AppSettings): List<Pair<LocalDate, PrayerTimes?>> =
        (1..month.lengthOfMonth()).map { day ->
            val date = month.atDay(day)
            date to timesFor(date, settings)
        }

    fun upcomingSpecialDays(settings: AppSettings, limit: Int = 14): List<IslamicDay> =
        runCatching { IslamicDays.upcoming(hijriCalendar(settings), today(settings), limit) }.getOrDefault(emptyList())

    fun specialDaysBetween(from: LocalDate, days: Int, settings: AppSettings): List<IslamicDay> =
        runCatching { IslamicDays.between(hijriCalendar(settings), from, days) }.getOrDefault(emptyList())

    /** Days of the current (or next) Ramadan with Imsak (sahur end) and Maghrib (iftar) times. */
    fun ramadan(settings: AppSettings): Pair<Int, List<RamadanDay>> {
        val calendar = hijriCalendar(settings)
        val today = today(settings)
        val year = IslamicDays.ramadanYear(calendar, today)
        val searchFrom = today.minusDays(31)
        val days = calendar.gregorianDaysOfMonth(year, 9, searchFrom)
        return year to days.mapIndexed { index, date -> RamadanDay(index + 1, date, timesFor(date, settings)) }
    }
}
