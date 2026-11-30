package com.qiblio.app

import android.app.Application
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.platform.PlatformRepository
import com.qiblio.app.data.platform.RemoteRules
import com.qiblio.app.di.ApplicationScope
import com.qiblio.app.notifications.NotificationHelper
import com.qiblio.app.notifications.PrayerAlarmScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex

@HiltAndroidApp
class QiblioApp : Application() {

    @Inject
    lateinit var startup: AppStartup

    override fun onCreate() {
        super.onCreate()
        startup.run(this)
    }
}

/** Work done once per process start (notification channels, next prayer alarm) and on every return to the app. */
@Singleton
class AppStartup @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val scheduler: PrayerAlarmScheduler,
    private val remoteRules: RemoteRules,
    private val platform: PlatformRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val refreshing = Mutex()

    fun run(app: Application) {
        remoteRules.observe(scope)
        scope.launch {
            val settings = settingsRepository.current()
            NotificationHelper.ensureChannels(app, settings.language, settings.notifications)
            scheduler.reschedule()
            // Placed home-screen widgets get fresh content whenever the app starts.
            runCatching { com.qiblio.app.widget.DailyWidgetProvider.refreshAll(app) }
            refreshPlatform()
        }
    }

    /** Called when the app comes to the foreground; the repository throttles the actual downloads. */
    fun onForeground() {
        scope.launch { refreshPlatform() }
    }

    // Panel content, Hijri corrections and prayer rules (only when a server is configured; failures are silent
    // because everything keeps working offline with the cached copy).
    private suspend fun refreshPlatform() {
        if (!refreshing.tryLock()) return
        try {
            val before = remoteRules.prayerRules() to remoteRules.hijriCorrections()
            runCatching { platform.refreshAll() }
            if (before != (remoteRules.prayerRules() to remoteRules.hijriCorrections())) scheduler.reschedule()
        } finally {
            refreshing.unlock()
        }
    }
}
