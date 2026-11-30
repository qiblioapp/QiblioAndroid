package com.qiblio.app.domain.prayer

import java.time.Duration
import java.time.ZonedDateTime
import java.util.Locale

/** Helpers for "current time slot", "next time" and progress between them. */
object PrayerSchedule {

    /** Next upcoming time (including Sunrise) after [now]; uses tomorrow's Fajr after Isha. */
    fun next(now: ZonedDateTime, today: PrayerTimes, tomorrow: PrayerTimes): PrayerMoment {
        val upcoming = today.entries.firstOrNull { it.second.isAfter(now) }
        return if (upcoming != null) {
            PrayerMoment(upcoming.first, upcoming.second)
        } else {
            PrayerMoment(Prayer.FAJR, tomorrow.fajr)
        }
    }

    /** Most recent time that has started at or before [now]; before Fajr it is yesterday's Isha. */
    fun current(now: ZonedDateTime, yesterday: PrayerTimes, today: PrayerTimes): PrayerMoment {
        val started = today.entries.lastOrNull { !it.second.isAfter(now) }
        return if (started != null) {
            PrayerMoment(started.first, started.second)
        } else {
            PrayerMoment(Prayer.ISHA, yesterday.isha)
        }
    }

    /** Fraction (0..1) of the interval between [from] and [to] that has elapsed at [now]. */
    fun progress(now: ZonedDateTime, from: ZonedDateTime, to: ZonedDateTime): Float {
        val total = Duration.between(from, to).seconds.toDouble()
        if (total <= 0.0) return 0f
        val elapsed = Duration.between(from, now).seconds.toDouble()
        return (elapsed / total).coerceIn(0.0, 1.0).toFloat()
    }

    /** Remaining time formatted as HH:MM:SS. */
    fun formatCountdown(duration: Duration): String {
        val totalSeconds = duration.seconds.coerceAtLeast(0)
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return String.format(Locale.ROOT, "%02d:%02d:%02d", h, m, s)
    }
}
