package com.qiblio.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.qiblio.app.R
import com.qiblio.app.core.LocaleHelper
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.repository.PrayerRepository
import com.qiblio.app.domain.model.AppSettings
import com.qiblio.app.domain.hijri.IslamicDayType
import com.qiblio.app.domain.hijri.ReminderWhen
import com.qiblio.app.domain.hijri.SpecialDayReminder
import com.qiblio.app.domain.hijri.SpecialDayReminders
import com.qiblio.app.ui.common.labelRes
import com.qiblio.app.domain.prayer.Prayer
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import com.qiblio.app.data.platform.AdhanMode
import javax.inject.Singleton
import kotlin.math.abs

/**
 * PRAYER … IFTAR: user-facing alerts. SPECIAL_DAY: kandil nights, Eids and other special days.
 * COUNTDOWN: silent marker at every prayer time; it only moves the ongoing countdown notification on.
 */
enum class AlarmKind { PRAYER, PRE_REMINDER, FRIDAY, SAHUR, IFTAR, SPECIAL_DAY, COUNTDOWN }

/** [prayerTime]: the time announced; for SPECIAL_DAY the moment after which the reminder is no longer relevant. */
data class AlarmEvent(
    val kind: AlarmKind,
    val prayer: Prayer,
    val at: ZonedDateTime,
    val prayerTime: ZonedDateTime,
    val reminder: SpecialDayReminder? = null,
)

/**
 * Schedules only the next upcoming alert with AlarmManager. When it fires, the receiver posts the
 * due notifications and schedules the following one. Rescheduled after boot, time / time-zone
 * changes and every settings change (location, method, notification options).
 *
 * Exact alarms are used when Android allows them; otherwise the alarm is approximate and the user is
 * told that alerts may arrive a few minutes late. Every attempt (exact, approximate, nothing to
 * schedule, failed with reason) is recorded in [AlarmDeliveryLog] and shown in the notification
 * settings; a failure is also shown on the home screen. No alert can be guaranteed on every device.
 */
@Singleton
class PrayerAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val prayerRepository: PrayerRepository,
    private val adhanController: AdhanController,
    private val countdown: PrayerCountdownNotifier,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val deliveryLog = AlarmDeliveryLog(context)

    /** Scheduled / delivered time of the last prayer alert (for the honest delay notice in settings). */
    fun lastDelivery(): Pair<Long, Long>? = deliveryLog.lastDelivery()

    /** Outcome of the last scheduling attempt (for the settings screen and the home banner). */
    fun lastSchedule(): ScheduleRecord? = deliveryLog.lastSchedule()

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager?.canScheduleExactAlarms() == true

    fun events(settings: AppSettings, now: ZonedDateTime, days: Int = 3): List<AlarmEvent> {
        if (settings.location == null) return emptyList()
        val prefs = settings.notifications
        val zone = prayerRepository.zoneOf(settings.location)
        val today = now.withZoneSameInstant(zone).toLocalDate()
        val result = mutableListOf<AlarmEvent>()
        for (offset in 0 until days) {
            val date = today.plusDays(offset.toLong())
            val times = prayerRepository.timesFor(date, settings) ?: continue
            for (prayer in prefs.enabled) {
                val t = times[prayer]
                result += AlarmEvent(AlarmKind.PRAYER, prayer, t, t)
                if (prefs.preReminderMinutes > 0 && prayer != Prayer.SUNRISE) {
                    result += AlarmEvent(AlarmKind.PRE_REMINDER, prayer, t.minusMinutes(prefs.preReminderMinutes.toLong()), t)
                }
            }
            if (prefs.friday && date.dayOfWeek == DayOfWeek.FRIDAY) {
                result += AlarmEvent(AlarmKind.FRIDAY, Prayer.DHUHR, times.dhuhr.minusMinutes(FRIDAY_LEAD_MINUTES), times.dhuhr)
            }
            val isRamadan = prayerRepository.hijri(date, settings)?.month == 9
            if (isRamadan && prefs.sahur) {
                result += AlarmEvent(AlarmKind.SAHUR, Prayer.FAJR, times.fajr.minusMinutes(SAHUR_LEAD_MINUTES), times.fajr)
            }
            if (isRamadan && prefs.iftar) {
                result += AlarmEvent(AlarmKind.IFTAR, Prayer.MAGHRIB, times.maghrib, times.maghrib)
            }
            if (prefs.countdown) {
                for (prayer in Prayer.entries) {
                    val t = times[prayer]
                    result += AlarmEvent(AlarmKind.COUNTDOWN, prayer, t, t)
                }
            }
        }
        if (prefs.specialDays) {
            val calendar = prayerRepository.hijriCalendar(settings)
            for (r in SpecialDayReminders.upcoming(calendar, today, days)) {
                result += AlarmEvent(AlarmKind.SPECIAL_DAY, Prayer.MAGHRIB, r.at.atZone(zone), r.relevantUntil.atZone(zone), r)
            }
        }
        val threshold = now.plusSeconds(2)
        return result.filter { it.at.isAfter(threshold) }.sortedBy { it.at }
    }

    suspend fun reschedule() {
        val settings = settingsRepository.current()
        val nowMs = System.currentTimeMillis()
        // The countdown notification follows every change of times or settings.
        runCatching { countdown.refresh(settings) }
        val manager = alarmManager
        if (manager == null) {
            deliveryLog.recordSchedule(ScheduleRecord(nowMs, null, ScheduleMode.FAILED, "no_alarm_service"))
            return
        }
        manager.cancel(alarmIntent(0L))
        val next = try {
            events(settings, ZonedDateTime.now()).firstOrNull()
        } catch (e: Exception) {
            deliveryLog.recordSchedule(ScheduleRecord(nowMs, null, ScheduleMode.FAILED, "calc:${e.javaClass.simpleName}"))
            return
        }
        if (next == null) {
            deliveryLog.recordSchedule(ScheduleRecord(nowMs, null, ScheduleMode.NOTHING, if (settings.location == null) "no_location" else null))
            return
        }
        val triggerAt = next.at.toInstant().toEpochMilli()
        val intent = alarmIntent(triggerAt)
        val mode = try {
            if (canScheduleExact()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, intent)
                ScheduleMode.EXACT
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, intent)
                ScheduleMode.APPROXIMATE
            }
        } catch (e: SecurityException) {
            // exact alarms were revoked between the check and the call
            runCatching { manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, intent) }
                .fold({ ScheduleMode.APPROXIMATE }, { ScheduleMode.FAILED })
        } catch (e: Exception) {
            deliveryLog.recordSchedule(ScheduleRecord(nowMs, triggerAt, ScheduleMode.FAILED, e.javaClass.simpleName))
            return
        }
        deliveryLog.recordSchedule(ScheduleRecord(nowMs, triggerAt, mode, if (mode == ScheduleMode.FAILED) "security" else null))
    }

    /** Called by [PrayerAlarmReceiver]: posts every alert that is due and schedules the next one. */
    suspend fun onAlarm(triggerAtMillis: Long) {
        val settings = settingsRepository.current()
        val now = ZonedDateTime.now()
        val reference = if (triggerAtMillis > 0) {
            ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(triggerAtMillis), now.zone)
        } else {
            now
        }
        val due = events(settings, reference.minusMinutes(2), days = 2).filter {
            abs(Duration.between(it.at, reference).seconds) <= DUE_WINDOW_SECONDS &&
                !it.at.isAfter(now.plusSeconds(DUE_WINDOW_SECONDS))
        }
            // A very late delivery (device off, deep sleep) must not announce a time that has long passed.
            .filter { isStillRelevant(it, now) }
            // Never post the same alert twice.
            .filter { deliveryLog.markIfNew("${it.kind}:${it.prayer}:${it.at.toEpochSecond() / 60}") }
        if (triggerAtMillis > 0 && due.any { it.kind == AlarmKind.PRAYER }) {
            deliveryLog.recordDelivery(triggerAtMillis, System.currentTimeMillis())
        }
        if (due.isNotEmpty()) {
            NotificationHelper.ensureChannels(context, settings.language, settings.notifications)
            val l = LocaleHelper.localizedContext(context, settings.language)
            val city = settings.location?.name.orEmpty()
            val formatter = DateTimeFormatter.ofPattern("HH:mm")
            for (event in due) {
                if (event.kind == AlarmKind.COUNTDOWN) continue // handled by the countdown refresh below
                if (event.kind == AlarmKind.SPECIAL_DAY) {
                    event.reminder?.let { postSpecialDay(it, settings, l) }
                    continue
                }
                val prayerName = NotificationHelper.prayerName(l, event.prayer)
                val time = formatter.format(event.prayerTime)
                val (title, text, channel) = when (event.kind) {
                    AlarmKind.PRAYER -> Triple(
                        l.getString(R.string.notif_prayer_title, prayerName),
                        l.getString(R.string.notif_prayer_text, time, city),
                        NotificationHelper.prayerChannelId(settings.notifications),
                    )
                    AlarmKind.PRE_REMINDER -> Triple(
                        l.getString(R.string.notif_pre_title, prayerName),
                        l.getString(R.string.notif_pre_text, settings.notifications.preReminderMinutes, prayerName, time),
                        NotificationHelper.CHANNEL_REMINDERS,
                    )
                    AlarmKind.FRIDAY -> Triple(
                        l.getString(R.string.notif_friday_title),
                        l.getString(R.string.notif_friday_text, time),
                        NotificationHelper.CHANNEL_REMINDERS,
                    )
                    AlarmKind.SAHUR -> Triple(
                        l.getString(R.string.notif_sahur_title),
                        l.getString(R.string.notif_sahur_text, time),
                        NotificationHelper.CHANNEL_REMINDERS,
                    )
                    AlarmKind.IFTAR -> Triple(
                        l.getString(R.string.notif_iftar_title),
                        l.getString(R.string.notif_iftar_text, time),
                        NotificationHelper.prayerChannelId(settings.notifications),
                    )
                    AlarmKind.SPECIAL_DAY, AlarmKind.COUNTDOWN -> continue
                }
                val id = NOTIFICATION_BASE + event.kind.ordinal * 10 + event.prayer.ordinal
                // Per-prayer delivery: adhan audio, normal notification or silent (also during quiet hours).
                val mode = if (event.kind == AlarmKind.PRAYER) adhanController.effectiveMode(event.prayer, event.prayerTime) else null
                if (mode == AdhanMode.ADHAN && adhanController.play(title, text, id)) continue
                val finalChannel = if (mode == AdhanMode.SILENT) NotificationHelper.CHANNEL_SILENT else channel
                NotificationHelper.show(context, finalChannel, id, title, text, highPriority = event.kind == AlarmKind.PRAYER || event.kind == AlarmKind.IFTAR)
            }
        }
        reschedule() // also moves the countdown notification to the next prayer time
    }

    private fun isStillRelevant(event: AlarmEvent, now: ZonedDateTime): Boolean = when (event.kind) {
        AlarmKind.PRAYER, AlarmKind.IFTAR -> Duration.between(event.at, now).seconds <= MAX_LATE_SECONDS
        // Reminders only make sense before the time they announce.
        AlarmKind.PRE_REMINDER, AlarmKind.FRIDAY, AlarmKind.SAHUR, AlarmKind.SPECIAL_DAY -> now.isBefore(event.prayerTime)
        AlarmKind.COUNTDOWN -> true
    }

    /** "Bu Akşam Regaib Kandili", "Bugün Aşure Günü", "Yarın Ramazan Bayramı" (with real times where useful). */
    private fun postSpecialDay(r: SpecialDayReminder, settings: AppSettings, l: Context) {
        val dayName = l.getString(r.day.type.labelRes())
        val times = prayerRepository.timesFor(r.day.date, settings)
        val hhmm = DateTimeFormatter.ofPattern("HH:mm")
        val (title, text) = when (r.whenKind) {
            ReminderWhen.TONIGHT -> l.getString(R.string.notif_kandil_title, dayName) to
                (times?.let { l.getString(R.string.notif_kandil_text, hhmm.format(it.maghrib)) } ?: l.getString(R.string.notif_kandil_text_plain))
            ReminderWhen.TODAY -> l.getString(R.string.notif_day_today_title, dayName) to l.getString(R.string.notif_day_today_text)
            ReminderWhen.TOMORROW -> l.getString(R.string.notif_day_tomorrow_title, dayName) to when (r.day.type) {
                IslamicDayType.RAMADAN_START ->
                    times?.let { l.getString(R.string.notif_ramadan_eve_text, hhmm.format(it.fajr)) } ?: l.getString(R.string.notif_day_today_text)
                else -> l.getString(R.string.notif_eid_eve_text)
            }
        }
        NotificationHelper.show(context, NotificationHelper.CHANNEL_REMINDERS, SPECIAL_DAY_NOTIFICATION + r.day.type.ordinal, title, text, highPriority = false)
    }

    private fun alarmIntent(triggerAt: Long): PendingIntent {
        val intent = Intent(context, PrayerAlarmReceiver::class.java)
            .setAction(PrayerAlarmReceiver.ACTION_PRAYER_ALARM)
            .putExtra(PrayerAlarmReceiver.EXTRA_TRIGGER_AT, triggerAt)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val REQUEST_CODE = 7001
        private const val NOTIFICATION_BASE = 2000
        private const val SPECIAL_DAY_NOTIFICATION = 2600
        private const val DUE_WINDOW_SECONDS = 120L
        private const val MAX_LATE_SECONDS = 20L * 60
        private const val FRIDAY_LEAD_MINUTES = 60L
        private const val SAHUR_LEAD_MINUTES = 45L
    }
}
