package com.qiblio.app.notifications

import android.content.Context

/**
 * Small on-device log used by the alarm receiver.
 *
 * - Prevents the same alert (kind + prayer + minute) from being posted twice, e.g. when the system
 *   delivers a stale alarm while a reschedule after boot or a time change is running.
 * - Remembers how late the last prayer alert was delivered, so the notification settings can tell
 *   the user honestly whether Android is delaying alarms on this device.
 * - Records the outcome of the last scheduling attempt (exact, approximate, nothing to schedule or
 *   failed, with the reason), shown in the notification settings and on the home screen.
 * Nothing here leaves the device; entries older than two days are dropped.
 */
class AlarmDeliveryLog(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Returns true (and records the key) when the alert has not been posted yet. */
    @Synchronized
    fun markIfNew(key: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val cutoff = nowMillis - KEEP_MILLIS
        val stale = prefs.all.filter { (k, v) -> k.startsWith(POSTED) && (v as? Long ?: 0L) < cutoff }.keys
        val editor = prefs.edit()
        stale.forEach { editor.remove(it) }
        val already = prefs.contains(POSTED + key)
        if (!already) editor.putLong(POSTED + key, nowMillis)
        editor.apply()
        return !already
    }

    fun recordDelivery(scheduledMillis: Long, deliveredMillis: Long) {
        prefs.edit().putLong(LAST_SCHEDULED, scheduledMillis).putLong(LAST_DELIVERED, deliveredMillis).apply()
    }

    fun recordSchedule(record: ScheduleRecord) {
        prefs.edit()
            .putLong(SCHED_AT, record.atMillis)
            .putLong(SCHED_NEXT, record.nextAlertMillis ?: 0L)
            .putString(SCHED_MODE, record.mode.name)
            .putString(SCHED_ERROR, record.error)
            .apply()
    }

    fun lastSchedule(): ScheduleRecord? {
        val at = prefs.getLong(SCHED_AT, 0L)
        if (at <= 0L) return null
        val mode = ScheduleMode.entries.firstOrNull { it.name == prefs.getString(SCHED_MODE, null) } ?: return null
        return ScheduleRecord(at, prefs.getLong(SCHED_NEXT, 0L).takeIf { it > 0 }, mode, prefs.getString(SCHED_ERROR, null))
    }

    /** Scheduled and actual delivery time of the last prayer alert, or null when none was delivered yet. */
    fun lastDelivery(): Pair<Long, Long>? {
        val scheduled = prefs.getLong(LAST_SCHEDULED, 0L)
        val delivered = prefs.getLong(LAST_DELIVERED, 0L)
        return if (scheduled > 0 && delivered > 0) scheduled to delivered else null
    }

    companion object {
        private const val PREFS = "qiblio_alarm_log"
        private const val POSTED = "posted:"
        private const val LAST_SCHEDULED = "last_scheduled"
        private const val LAST_DELIVERED = "last_delivered"
        private const val KEEP_MILLIS = 2L * 24 * 3600 * 1000
        private const val SCHED_AT = "sched_at"
        private const val SCHED_NEXT = "sched_next"
        private const val SCHED_MODE = "sched_mode"
        private const val SCHED_ERROR = "sched_error"
    }
}

/** How the next alert was handed to Android. */
enum class ScheduleMode {
    /** Exact alarm: delivered on time unless the device is off. */
    EXACT,
    /** Exact alarms not allowed: Android may deliver a few minutes late. */
    APPROXIMATE,
    /** Nothing to schedule (no location chosen or every alert switched off). */
    NOTHING,
    /** Scheduling failed; [ScheduleRecord.error] has the reason. */
    FAILED,
}

data class ScheduleRecord(val atMillis: Long, val nextAlertMillis: Long?, val mode: ScheduleMode, val error: String?)
