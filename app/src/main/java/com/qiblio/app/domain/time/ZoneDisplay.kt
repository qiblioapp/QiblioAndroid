package com.qiblio.app.domain.time

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.abs

/**
 * Time-zone facts for the location screen and the world clocks. Everything comes from the IANA rules
 * of java.time (kept current by Android system updates), evaluated at the given instant, so the
 * offset is never a fixed number and daylight saving time is applied automatically.
 */
object ZoneDisplay {

    /** "GMT+3 (UTC+3)", "GMT+5:30 (UTC+5:30)", "GMT-3:30 (UTC-3:30)", "GMT+0 (UTC+0)". */
    fun offsetLabel(offset: ZoneOffset): String {
        val short = offsetShort(offset)
        return "GMT$short (UTC$short)"
    }

    fun offsetLabel(zone: ZoneId, at: Instant): String = offsetLabel(zone.rules.getOffset(at))

    /** "+3", "+5:30", "-3:30", "+0". */
    fun offsetShort(offset: ZoneOffset): String {
        val total = offset.totalSeconds
        val sign = if (total < 0) "-" else "+"
        val hours = abs(total) / 3600
        val minutes = (abs(total) % 3600) / 60
        return if (minutes == 0) "$sign$hours" else "$sign$hours:${minutes.toString().padStart(2, '0')}"
    }

    fun isDaylightSaving(zone: ZoneId, at: Instant): Boolean = zone.rules.isDaylightSavings(at)

    /** The next offset change (start or end of daylight saving time), or null when the zone has none. */
    fun nextTransition(zone: ZoneId, at: Instant): ZonedDateTime? =
        zone.rules.nextTransition(at)?.let { ZonedDateTime.ofInstant(it.instant, zone) }

    /** True when the device clock and the location are currently in different offsets. */
    fun differsFromDevice(locationZone: ZoneId, deviceZone: ZoneId, at: Instant): Boolean =
        locationZone.rules.getOffset(at) != deviceZone.rules.getOffset(at)

    /** Hours:minutes difference "+2", "-1:30" between [other] and [base] at [at] (for world clocks). */
    fun differenceLabel(base: ZoneId, other: ZoneId, at: Instant): String {
        val diff = other.rules.getOffset(at).totalSeconds - base.rules.getOffset(at).totalSeconds
        return offsetShort(ZoneOffset.ofTotalSeconds(diff))
    }
}
