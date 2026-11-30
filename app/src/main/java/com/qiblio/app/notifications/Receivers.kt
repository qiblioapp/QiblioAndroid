package com.qiblio.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.widget.DailyWidgetProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AlarmEntryPoint {
    fun scheduler(): PrayerAlarmScheduler
    fun settings(): SettingsRepository
}

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
        try {
            withTimeoutOrNull(9_000L) { block() }
        } finally {
            pending.finish()
        }
    }
}

/** Fires at prayer / reminder times. */
class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_PRAYER_ALARM) return
        val entryPoint = EntryPointAccessors.fromApplication(context.applicationContext, AlarmEntryPoint::class.java)
        val triggerAt = intent.getLongExtra(EXTRA_TRIGGER_AT, 0L)
        runAsync { entryPoint.scheduler().onAlarm(triggerAt) }
    }

    companion object {
        const val ACTION_PRAYER_ALARM = "com.qiblio.app.action.PRAYER_ALARM"
        const val EXTRA_TRIGGER_AT = "trigger_at"
    }
}

/**
 * Re-creates alarms after reboot, app update, clock / time-zone changes and permission changes, and
 * redraws the widget (its hourly alarm is lost on reboot and its hour depends on the time zone).
 */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val entryPoint = EntryPointAccessors.fromApplication(context.applicationContext, AlarmEntryPoint::class.java)
        DailyWidgetProvider.refreshAll(context.applicationContext)
        runAsync {
            val settings = entryPoint.settings().current()
            NotificationHelper.ensureChannels(context.applicationContext, settings.language, settings.notifications)
            entryPoint.scheduler().reschedule()
            HourlyScheduler.ensure(context.applicationContext) // inexact alarms are lost on reboot
        }
    }
}
