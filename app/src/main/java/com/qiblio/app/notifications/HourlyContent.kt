package com.qiblio.app.notifications

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.qiblio.app.R
import com.qiblio.app.core.LocaleHelper
import com.qiblio.app.data.catalog.HourlyVerses
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.repository.QuranRepository
import com.qiblio.app.domain.model.AppSettings
import com.qiblio.app.domain.model.QuranRef
import com.qiblio.app.domain.model.TranslationCatalog
import com.qiblio.app.domain.quran.QuranMeta
import com.qiblio.app.domain.widget.WidgetSchedule
import com.qiblio.app.ui.common.surahDisplayName
import com.qiblio.app.widget.DailyWidgetProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One hourly tick for everything that changes on the hour: the home-screen widget and the optional
 * hourly-verse notification (which also shows on the lock screen when the device allows silent
 * notifications there). The alarm is inexact and does not wake a sleeping device, so it costs almost
 * no battery; Android delivers it at the next wake-up, which is when the screen is looked at anyway.
 * It is armed only while a widget is placed or the hourly verse is switched on.
 *
 * Qıblio does not change the system lock screen itself; it uses the mechanisms Android offers
 * (notifications, and lock-screen widgets on devices that support them).
 */
object HourlyScheduler {
    private const val ACTION_HOURLY = "com.qiblio.app.action.HOURLY"
    private const val PREFS = "qiblio_hourly"
    private const val KEY_VERSE = "verse_enabled"
    private const val WINDOW_MS = 10 * 60_000L

    /** Mirrors the setting so that receivers can decide without reading DataStore. */
    fun setVerseEnabled(context: Context, enabled: Boolean) {
        val app = context.applicationContext
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_VERSE, enabled).apply()
        if (!enabled) NotificationManagerCompat.from(app).cancel(HourlyVerseNotifier.NOTIFICATION_ID)
        ensure(app)
    }

    fun verseEnabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_VERSE, false)

    /** Arms the alarm for the next local top of the hour, or cancels it when nothing needs it. */
    fun ensure(context: Context) {
        val app = context.applicationContext
        val alarm = app.getSystemService(AlarmManager::class.java) ?: return
        val intent = pendingIntent(app)
        if (!verseEnabled(app) && !DailyWidgetProvider.hasWidgets(app)) {
            alarm.cancel(intent)
            return
        }
        val now = System.currentTimeMillis()
        alarm.setWindow(AlarmManager.RTC, WidgetSchedule.nextLocalHour(now, TimeZone.getDefault().getOffset(now)), WINDOW_MS, intent)
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 302, Intent(context, HourlyReceiver::class.java).setAction(ACTION_HOURLY),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface HourlyEntryPoint {
    fun settings(): SettingsRepository
    fun verses(): HourlyVerseNotifier
}

class HourlyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        DailyWidgetProvider.refreshAll(app)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                withTimeoutOrNull(9_000L) {
                    if (HourlyScheduler.verseEnabled(app)) {
                        val entry = EntryPointAccessors.fromApplication(app, HourlyEntryPoint::class.java)
                        entry.verses().post(entry.settings().current())
                    }
                }
            } finally {
                HourlyScheduler.ensure(app)
                pending.finish()
            }
        }
    }
}

/**
 * Silent notification with the verse of the current hour: Arabic text, meaning in the chosen
 * translation, surah name, verse number and translator. Nothing is shown while the Quran text has
 * not been downloaded (no text is ever invented).
 */
@Singleton
class HourlyVerseNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val quran: QuranRepository,
) {
    @SuppressLint("MissingPermission")
    suspend fun post(settings: AppSettings) {
        if (!settings.notifications.hourlyVerse || !NotificationHelper.canPost(context)) return
        val now = System.currentTimeMillis()
        val hour = WidgetSchedule.localHourIndex(now, TimeZone.getDefault().getOffset(now))
        val ref = HourlyVerses.refFor(hour)
        val ayahs = runCatching { quran.ayahsFor(ref, settings.quran.copy(showTranslation = true)) }.getOrDefault(emptyList())
        if (ayahs.isEmpty()) return
        val l = LocaleHelper.localizedContext(context, settings.language)
        val reference = reference(ref, settings)
        val translator = TranslationCatalog.editions.firstOrNull { it.identifier == settings.quran.translationEdition }?.translator
        val meaning = ayahs.mapNotNull { it.translation }.joinToString(" ")
        val arabic = ayahs.joinToString(" ") { it.arabic }
        val source = listOfNotNull(reference, translator?.let { l.getString(R.string.hourly_verse_translator, it) }).joinToString(" · ")
        val big = buildString {
            append(arabic)
            if (meaning.isNotBlank()) append("\n\n").append(meaning)
            append("\n— ").append(source)
        }
        NotificationHelper.ensureChannels(context, settings.language, settings.notifications)
        val notification = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_HOURLY_VERSE)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.qiblio_petrol))
            .setContentTitle(l.getString(R.string.hourly_verse_title) + " · " + reference)
            .setContentText(meaning.ifBlank { arabic })
            .setStyle(NotificationCompat.BigTextStyle().bigText(big))
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(NotificationHelper.contentIntent(context))
            .setTimeoutAfter(65 * 60_000L)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // permission revoked between the check and the call
        }
    }

    private suspend fun reference(ref: QuranRef, settings: AppSettings): String {
        val surah = runCatching { quran.surahs.first() }.getOrDefault(emptyList()).firstOrNull { it.number == ref.surah }
        val name = surah?.let { surahDisplayName(it, settings.language) } ?: QuranMeta.turkishNames.getOrElse(ref.surah - 1) { "${ref.surah}" }
        val range = if (ref.toAyah > ref.fromAyah) "${ref.fromAyah}-${ref.toAyah}" else "${ref.fromAyah}"
        return "$name ${ref.surah}:$range"
    }

    companion object {
        const val NOTIFICATION_ID = 1991
    }
}
