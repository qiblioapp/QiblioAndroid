package com.qiblio.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.qiblio.app.MainActivity
import com.qiblio.app.R
import com.qiblio.app.core.LocaleHelper
import com.qiblio.app.data.catalog.DailyAyahPool
import com.qiblio.app.data.catalog.DuaCatalog
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.repository.QuranRepository
import com.qiblio.app.domain.quran.QuranMeta
import com.qiblio.app.domain.widget.WidgetSchedule
import com.qiblio.app.ui.common.labelRes
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import java.util.TimeZone

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun settings(): SettingsRepository
    fun quran(): QuranRepository
}

/**
 * "Günün Ayeti / Zikir" widget. The content changes every local hour: even hours show a remembrance
 * (dhikr) from the verified catalogue, odd hours a verse from the daily pool. Everything is read from
 * the device (bundled catalogue, downloaded Quran database), so the widget works offline; if the Quran
 * text has not been downloaded yet a dhikr is shown instead of a verse.
 *
 * Update strategy: an inexact alarm for the next local top of the hour (no permission needed, does not
 * wake a sleeping device) plus Android's own hourly `updatePeriodMillis` as a fallback. Android may
 * still deliver an update later (battery saver, Doze), so the hourly change is a target, not a promise.
 */
class DailyWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_HOURLY) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, DailyWidgetProvider::class.java))
            if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            return
        }
        super.onReceive(context, intent)
    }

    override fun onDisabled(context: Context) {
        // legacy per-widget alarm of 2.1; the shared hourly alarm stops itself when nothing needs it
        context.getSystemService(AlarmManager::class.java)?.cancel(hourlyIntent(context.applicationContext))
        com.qiblio.app.notifications.HourlyScheduler.ensure(context)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        com.qiblio.app.notifications.HourlyScheduler.ensure(context)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8_000L) { render(context.applicationContext, manager, ids) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val ACTION_HOURLY = "com.qiblio.app.widget.HOURLY"

        /** Lets Android batch the alarm with others; the redraw lands within 10 minutes of the hour. */
        private const val WINDOW_MS = 10 * 60_000L

        private fun hourlyIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 301, Intent(context, DailyWidgetProvider::class.java).setAction(ACTION_HOURLY),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        fun hasWidgets(context: Context): Boolean {
            val manager: AppWidgetManager = AppWidgetManager.getInstance(context) ?: return false
            return manager.getAppWidgetIds(ComponentName(context, DailyWidgetProvider::class.java)).isNotEmpty()
        }

        /** Asks Android to redraw every placed widget (app start, reboot, time or time-zone change). */
        fun refreshAll(context: Context) {
            // null on devices without app-widget support (e.g. some TV / Go builds)
            val manager: AppWidgetManager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, DailyWidgetProvider::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, DailyWidgetProvider::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }

        private suspend fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val entry = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
            val settings = entry.settings().current()
            val localized = LocaleHelper.localizedContext(context, settings.language)
            val lang = settings.language.tag
            val now = System.currentTimeMillis()
            val hour = WidgetSchedule.localHourIndex(now, TimeZone.getDefault().getOffset(now))
            val content = if (hour % 2L == 1L) ayah(entry, settings, hour, localized) else null
            val (title, arabic, meaning, source) = content ?: dhikr(hour, lang, localized)
            val open = PendingIntent.getActivity(
                context, 300, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_daily).apply {
                    setTextViewText(R.id.widget_title, title)
                    setTextViewText(R.id.widget_arabic, arabic)
                    setTextViewText(R.id.widget_meaning, meaning)
                    setTextViewText(R.id.widget_source, source)
                    setOnClickPendingIntent(R.id.widget_root, open)
                }
                manager.updateAppWidget(id, views)
            }
        }

        private data class Content(val title: String, val arabic: String, val meaning: String, val source: String)

        private fun dhikr(hour: Long, lang: String, localized: Context): Content {
            val pool = DuaCatalog.dhikr.filter { it.arabic != null }
            val d = pool[(hour / 2 % pool.size).toInt()]
            val meaning = d.meanings[lang] ?: d.meanings["en"].orEmpty()
            val source = d.hadith?.let { h -> localized.getString(R.string.source_hadith_short, localized.getString(h.collection.labelRes()), h.number) }
                ?: localized.getString(R.string.widget_source_catalogue)
            return Content(localized.getString(R.string.widget_title_dhikr), d.arabic.orEmpty(), meaning, source)
        }

        /** The same verse as the home screen's "Saat Başı Ayet" for this hour ([HourlyVerses]). */
        private suspend fun ayah(entry: WidgetEntryPoint, settings: com.qiblio.app.domain.model.AppSettings, hour: Long, localized: Context): Content? {
            val ref = com.qiblio.app.data.catalog.HourlyVerses.refFor(hour)
            val views = runCatching { entry.quran().ayahsFor(ref, settings.quran.copy(showTranslation = true)) }.getOrDefault(emptyList())
            if (views.isEmpty()) return null
            val meaning = views.mapNotNull { it.translation }.joinToString(" ")
            val surah = runCatching { entry.quran().surahs.first() }.getOrDefault(emptyList()).firstOrNull { it.number == ref.surah }
            val name = surah?.let { com.qiblio.app.ui.common.surahDisplayName(it, settings.language) }
                ?: QuranMeta.turkishNames.getOrElse(ref.surah - 1) { "" }
            val range = if (ref.toAyah > ref.fromAyah) "${ref.fromAyah}-${ref.toAyah}" else "${ref.fromAyah}"
            return Content(localized.getString(R.string.widget_title_ayah), views.joinToString(" ") { it.arabic }, meaning, "$name ${ref.surah}:$range")
        }
    }
}
