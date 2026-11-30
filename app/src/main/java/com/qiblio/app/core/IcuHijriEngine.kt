package com.qiblio.app.core

import android.icu.util.Calendar
import android.icu.util.GregorianCalendar
import android.icu.util.IslamicCalendar
import android.icu.util.TimeZone
import android.icu.util.ULocale
import com.qiblio.app.domain.hijri.HijriDate
import com.qiblio.app.domain.hijri.HijriEngine
import java.time.LocalDate

/** Umm al-Qura conversion using the ICU calendar bundled with Android (API 24+). */
class IcuHijriEngine : HijriEngine {
    override fun toHijri(date: LocalDate): HijriDate {
        val utc = TimeZone.getTimeZone("UTC")
        val gregorian = GregorianCalendar(utc)
        gregorian.clear()
        gregorian.set(date.year, date.monthValue - 1, date.dayOfMonth, 12, 0, 0)
        val islamic = IslamicCalendar(utc, ULocale.ROOT)
        islamic.calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
        islamic.timeInMillis = gregorian.timeInMillis
        return HijriDate(
            year = islamic.get(Calendar.YEAR),
            month = islamic.get(Calendar.MONTH) + 1,
            day = islamic.get(Calendar.DAY_OF_MONTH),
        )
    }
}
