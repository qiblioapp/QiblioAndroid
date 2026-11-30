package com.qiblio.app.notifications

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.qiblio.app.R
import com.qiblio.app.core.LocaleHelper
import com.qiblio.app.data.repository.PrayerRepository
import com.qiblio.app.domain.model.AppSettings
import com.qiblio.app.domain.prayer.PrayerSchedule
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ongoing notification "İkindi Vaktine Kalan Süre 1:24:36" (opt-in).
 *
 * Battery: no foreground service and no per-second work. The remaining time is drawn by a system
 * Chronometer that counts down on its own; the app posts a new notification only when the next prayer
 * time changes, from the existing exact alarm at every prayer time ([PrayerAlarmScheduler] adds a
 * silent COUNTDOWN event per time), after boot, time or time-zone changes and after settings changes.
 * If that refresh is delayed (exact alarms not allowed), the notification removes itself shortly after
 * the prayer time instead of showing a negative time.
 *
 * Android 14+ lets users swipe away ongoing notifications; it comes back at the next prayer time and
 * can be switched off in the notification settings.
 */
@Singleton
class PrayerCountdownNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prayerRepository: PrayerRepository,
) {
    @SuppressLint("MissingPermission")
    fun refresh(settings: AppSettings) {
        val manager = NotificationManagerCompat.from(context)
        val location = settings.location
        if (!settings.notifications.countdown || location == null || !NotificationHelper.canPost(context)) {
            manager.cancel(NOTIFICATION_ID)
            return
        }
        val zone = prayerRepository.zoneOf(location)
        val now = ZonedDateTime.now(zone)
        val today = prayerRepository.timesFor(now.toLocalDate(), settings)
        val tomorrow = prayerRepository.timesFor(now.toLocalDate().plusDays(1), settings)
        if (today == null || tomorrow == null) {
            manager.cancel(NOTIFICATION_ID) // e.g. polar day/night without a computable time
            return
        }
        // A time that starts within a few seconds counts as reached (the alarm may fire a moment early).
        val next = PrayerSchedule.next(now.plusSeconds(5), today, tomorrow)
        val remainingMs = Duration.between(ZonedDateTime.now(zone), next.time).toMillis().coerceAtLeast(0L)

        val l = LocaleHelper.localizedContext(context, settings.language)
        val prayerName = NotificationHelper.prayerName(l, next.prayer)
        val title = l.getString(R.string.countdown_title, prayerName)
        val text = l.getString(R.string.countdown_text, DateTimeFormatter.ofPattern("HH:mm").format(next.time), location.name)
        val views = RemoteViews(context.packageName, R.layout.notification_countdown).apply {
            setTextViewText(R.id.countdown_title, title)
            setTextViewText(R.id.countdown_text, text)
            setChronometer(R.id.countdown_timer, SystemClock.elapsedRealtime() + remainingMs, null, true)
            setChronometerCountDown(R.id.countdown_timer, true)
        }
        val notification = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_COUNTDOWN)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.qiblio_petrol))
            .setContentTitle(title)
            .setContentText(text)
            .setCustomContentView(views)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(NotificationHelper.contentIntent(context))
            .setTimeoutAfter(remainingMs + LATE_GRACE_MS)
            .build()
        try {
            NotificationHelper.ensureChannels(context, settings.language, settings.notifications)
            manager.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // permission revoked between the check and the call
        }
    }

    companion object {
        const val NOTIFICATION_ID = 1990
        /** The refresh normally arrives at the prayer time; this is how long a late one may take. */
        private const val LATE_GRACE_MS = 90_000L
    }
}
