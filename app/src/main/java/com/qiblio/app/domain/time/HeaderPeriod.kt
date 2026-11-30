package com.qiblio.app.domain.time

import com.qiblio.app.domain.prayer.PrayerTimes
import java.time.Duration
import java.time.ZonedDateTime

/**
 * The seven light moods of the home-screen header (§16), one image each. They follow the active prayer time:
 * İmsak and Sabah split the time between Fajr and sunrise (dark dawn, then pastel dawn), Güneş covers the first
 * part of the morning (at most 90 minutes after sunrise), then Öğle, İkindi, Akşam and Yatsı follow the prayers.
 */
enum class HeaderPeriod { IMSAK, SABAH, GUNES, OGLE, IKINDI, AKSAM, YATSI }

object HeaderPeriods {
    private const val IMSAK_SHARE = 0.4
    private val MAX_SUNRISE_GLOW: Duration = Duration.ofMinutes(90)

    fun at(now: ZonedDateTime, today: PrayerTimes): HeaderPeriod {
        val fajrToSunrise = Duration.between(today.fajr, today.sunrise)
        val sabahStart = today.fajr.plus(Duration.ofSeconds((fajrToSunrise.seconds * IMSAK_SHARE).toLong()))
        val sunriseToNoon = Duration.between(today.sunrise, today.dhuhr)
        val glow = if (sunriseToNoon.multipliedBy(2) < MAX_SUNRISE_GLOW.multipliedBy(5)) sunriseToNoon.multipliedBy(2).dividedBy(5) else MAX_SUNRISE_GLOW
        val ogleLight = today.sunrise.plus(glow)
        return when {
            now.isBefore(today.fajr) -> HeaderPeriod.YATSI
            now.isBefore(sabahStart) -> HeaderPeriod.IMSAK
            now.isBefore(today.sunrise) -> HeaderPeriod.SABAH
            now.isBefore(ogleLight) -> HeaderPeriod.GUNES
            now.isBefore(today.asr) -> HeaderPeriod.OGLE
            now.isBefore(today.maghrib) -> HeaderPeriod.IKINDI
            now.isBefore(today.isha) -> HeaderPeriod.AKSAM
            else -> HeaderPeriod.YATSI
        }
    }
}
