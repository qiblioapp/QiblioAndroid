package com.qiblio.app.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.qiblio.app.MainActivity
import com.qiblio.app.R
import com.qiblio.app.core.LocaleHelper
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.NotificationPrefs
import com.qiblio.app.domain.model.SoundMode
import com.qiblio.app.domain.prayer.Prayer
import com.qiblio.app.ui.common.labelRes

/** Notification channels (one per sound option, as required by Android 8+) and posting helpers. */
object NotificationHelper {
    private const val CHANNEL_DEFAULT = "prayer_default"
    private const val CHANNEL_ALARM = "prayer_alarm"
    private const val CHANNEL_VIBRATE = "prayer_vibrate"
    const val CHANNEL_SILENT = "prayer_silent"
    private const val CHANNEL_CUSTOM_PREFIX = "prayer_custom_"
    const val CHANNEL_REMINDERS = "reminders"
    private const val CHANNEL_QIBLIO = "prayer_qiblio_tone"
    const val CHANNEL_COUNTDOWN = "prayer_countdown"
    const val CHANNEL_HOURLY_VERSE = "hourly_verse"

    /** The app's own 4-second chime (synthesised by tools/sound/make_chime.py; an original work). */
    fun qiblioSoundUri(context: Context): Uri = Uri.parse("android.resource://${context.packageName}/${R.raw.qiblio_chime}")

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun prayerChannelId(prefs: NotificationPrefs): String = when (prefs.soundMode) {
        SoundMode.DEFAULT -> CHANNEL_DEFAULT
        SoundMode.ALARM -> CHANNEL_ALARM
        SoundMode.VIBRATE -> CHANNEL_VIBRATE
        SoundMode.SILENT -> CHANNEL_SILENT
        SoundMode.CUSTOM -> prefs.customSoundUri?.let { CHANNEL_CUSTOM_PREFIX + Integer.toHexString(it.hashCode()) } ?: CHANNEL_DEFAULT
        SoundMode.QIBLIO -> CHANNEL_QIBLIO
    }

    /** Creates or renames (after a language change) all channels. */
    fun ensureChannels(context: Context, language: AppLanguage, prefs: NotificationPrefs) {
        val l = LocaleHelper.localizedContext(context, language)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val notificationAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val alarmAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_DEFAULT, l.getString(R.string.channel_prayer_default), NotificationManager.IMPORTANCE_HIGH).apply {
                description = l.getString(R.string.channel_prayer_description)
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), notificationAttrs)
                enableVibration(true)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ALARM, l.getString(R.string.channel_prayer_alarm), NotificationManager.IMPORTANCE_HIGH).apply {
                description = l.getString(R.string.channel_prayer_description)
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), alarmAttrs)
                enableVibration(true)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_VIBRATE, l.getString(R.string.channel_prayer_vibrate), NotificationManager.IMPORTANCE_HIGH).apply {
                description = l.getString(R.string.channel_prayer_description)
                setSound(null, null)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 250, 400)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_SILENT, l.getString(R.string.channel_prayer_silent), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = l.getString(R.string.channel_prayer_description)
                setSound(null, null)
                enableVibration(false)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_QIBLIO, l.getString(R.string.channel_prayer_qiblio), NotificationManager.IMPORTANCE_HIGH).apply {
                description = l.getString(R.string.channel_prayer_description)
                setSound(qiblioSoundUri(context), notificationAttrs)
                enableVibration(true)
            },
        )
        val custom = prefs.customSoundUri
        if (prefs.soundMode == SoundMode.CUSTOM && custom != null) {
            manager.createNotificationChannel(
                NotificationChannel(prayerChannelId(prefs), l.getString(R.string.channel_prayer_custom), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = l.getString(R.string.channel_prayer_description)
                    setSound(Uri.parse(custom), alarmAttrs)
                    enableVibration(true)
                },
            )
        }
        // Remove channels of custom sounds that are no longer selected.
        manager.notificationChannels
            .filter { it.id.startsWith(CHANNEL_CUSTOM_PREFIX) && it.id != prayerChannelId(prefs) }
            .forEach { manager.deleteNotificationChannel(it.id) }

        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDERS, l.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = l.getString(R.string.channel_reminders_description)
            },
        )
        // Quiet channels: no sound, no vibration, no badge.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_COUNTDOWN, l.getString(R.string.channel_countdown), NotificationManager.IMPORTANCE_LOW).apply {
                description = l.getString(R.string.channel_countdown_description)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_HOURLY_VERSE, l.getString(R.string.channel_hourly_verse), NotificationManager.IMPORTANCE_LOW).apply {
                description = l.getString(R.string.channel_hourly_verse_description)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
        )
    }

    fun contentIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        100,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    @SuppressLint("MissingPermission")
    fun show(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        text: String,
        highPriority: Boolean,
    ) {
        if (!canPost(context)) return
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.qiblio_petrol))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(if (highPriority) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (highPriority) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (e: SecurityException) {
            // Permission revoked between the check and the call; nothing else to do.
        }
    }

    fun prayerName(context: Context, prayer: Prayer): String = context.getString(prayer.labelRes())
}
