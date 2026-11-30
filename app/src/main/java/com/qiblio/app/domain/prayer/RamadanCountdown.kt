package com.qiblio.app.domain.prayer

import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** What the Ramadan screen is counting down to at a given moment. */
enum class RamadanPhase {
    /** Ramadan has not started yet and the first sahur night has not begun. */
    BEFORE,

    /** Sahur time: counting down to imsak (end of sahur). */
    UNTIL_SAHUR_END,

    /** Fasting time: counting down to iftar (maghrib). */
    UNTIL_IFTAR,

    /** The last iftar of this Ramadan has passed. */
    ENDED,
}

/** One fasting day: imsak (Fajr) ends the sahur, iftar is at Maghrib. */
data class FastDay(val day: Int, val date: LocalDate, val imsak: ZonedDateTime, val iftar: ZonedDateTime)

data class RamadanCountdown(
    val phase: RamadanPhase,
    /** The imsak or iftar moment being counted down to; null for [RamadanPhase.BEFORE] and [RamadanPhase.ENDED]. */
    val target: ZonedDateTime? = null,
    /** Ramadan day (1-based) that [target] belongs to. */
    val dayOfRamadan: Int? = null,
    /** Whole calendar days until the first fast (only for [RamadanPhase.BEFORE]). */
    val daysUntil: Long? = null,
) {
    fun remaining(now: ZonedDateTime): Duration =
        target?.let { Duration.between(now, it) }?.takeIf { !it.isNegative } ?: Duration.ZERO
}

object RamadanCountdowns {
    /**
     * Decides what to count down to.
     *
     * @param days fasting days of the current (or next) Ramadan. Days whose times could not be
     *   calculated are simply left out by the caller.
     * @param eveMaghrib Maghrib on the day before the first fast. From that moment the first sahur
     *   night has begun, so the countdown to the first imsak is shown. When unknown, the countdown
     *   starts 12 hours before the first imsak.
     */
    fun compute(now: ZonedDateTime, days: List<FastDay>, eveMaghrib: ZonedDateTime?): RamadanCountdown? {
        if (days.isEmpty()) return null
        val sorted = days.sortedBy { it.imsak.toInstant() }
        val first = sorted.first()
        if (now.isBefore(first.imsak)) {
            val sahurNightStarted = if (eveMaghrib != null) {
                !now.isBefore(eveMaghrib)
            } else {
                Duration.between(now, first.imsak) <= Duration.ofHours(12)
            }
            return if (sahurNightStarted) {
                RamadanCountdown(RamadanPhase.UNTIL_SAHUR_END, first.imsak, first.day)
            } else {
                val days = ChronoUnit.DAYS.between(now.toLocalDate(), first.date).coerceAtLeast(1)
                RamadanCountdown(RamadanPhase.BEFORE, daysUntil = days)
            }
        }
        val current = sorted.firstOrNull { now.isBefore(it.iftar) } ?: return RamadanCountdown(RamadanPhase.ENDED)
        return if (now.isBefore(current.imsak)) {
            RamadanCountdown(RamadanPhase.UNTIL_SAHUR_END, current.imsak, current.day)
        } else {
            RamadanCountdown(RamadanPhase.UNTIL_IFTAR, current.iftar, current.day)
        }
    }
}
