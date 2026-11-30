package com.qiblio.app.domain.widget

/**
 * Hour arithmetic for the hourly "Günün Ayeti / Zikir" widget. It works in the device's local time, so
 * the content also changes on the hour in half-hour or quarter-hour zones (India, Iran, Nepal…), where
 * UTC hour boundaries fall at :30 or :15.
 */
object WidgetSchedule {
    const val HOUR_MS = 3_600_000L

    /** A few seconds past the hour, so the redraw never lands just before the boundary. */
    const val AFTER_BOUNDARY_MS = 5_000L

    /** Index of the current local hour since the epoch; even hours show a dhikr, odd hours a verse. */
    fun localHourIndex(nowMs: Long, offsetMs: Int): Long = Math.floorDiv(nowMs + offsetMs, HOUR_MS)

    /** Epoch milliseconds of the next local top of the hour (plus [AFTER_BOUNDARY_MS]). */
    fun nextLocalHour(nowMs: Long, offsetMs: Int): Long =
        (localHourIndex(nowMs, offsetMs) + 1) * HOUR_MS - offsetMs + AFTER_BOUNDARY_MS
}
