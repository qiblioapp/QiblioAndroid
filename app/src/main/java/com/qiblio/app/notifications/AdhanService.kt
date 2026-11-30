package com.qiblio.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.qiblio.app.R
import com.qiblio.app.data.platform.AdhanMode
import com.qiblio.app.data.platform.AdhanRepository
import com.qiblio.app.data.platform.PlatformPrefs
import com.qiblio.app.domain.prayer.Prayer
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/** Decides how a prayer alert is delivered (adhan, normal notification or silent) and starts the adhan. */
@Singleton
class AdhanController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: PlatformPrefs,
    private val files: AdhanRepository,
) {
    suspend fun effectiveMode(prayer: Prayer, time: ZonedDateTime): AdhanMode {
        val adhan = prefs.current().adhan
        val mode = adhan.modeFor(prayer)
        if (adhan.isQuiet(time.hour * 60 + time.minute)) return AdhanMode.SILENT
        if (mode == AdhanMode.ADHAN && !files.isDownloaded(adhan.adhanId)) return AdhanMode.NOTIFICATION
        return mode
    }

    /** Returns false when the system does not allow starting the playback service (the caller then notifies normally). */
    suspend fun play(title: String, text: String, notificationId: Int): Boolean {
        val adhan = prefs.current().adhan
        val intent = Intent(context, AdhanService::class.java)
            .putExtra(AdhanService.EXTRA_FILE, files.fileFor(adhan.adhanId).absolutePath)
            .putExtra(AdhanService.EXTRA_VOLUME, adhan.volume)
            .putExtra(AdhanService.EXTRA_TITLE, title)
            .putExtra(AdhanService.EXTRA_TEXT, text)
            .putExtra(AdhanService.EXTRA_NOTIFICATION_ID, notificationId)
        return try {
            ContextCompat.startForegroundService(context, intent)
            true
        } catch (e: IllegalStateException) { // ForegroundServiceStartNotAllowedException on Android 12+
            false
        } catch (e: SecurityException) {
            false
        }
    }

    fun preview(file: String, volume: Int) {
        val intent = Intent(context, AdhanService::class.java)
            .putExtra(AdhanService.EXTRA_FILE, file)
            .putExtra(AdhanService.EXTRA_VOLUME, volume)
            .putExtra(AdhanService.EXTRA_TITLE, context.getString(R.string.adhan_preview_title))
            .putExtra(AdhanService.EXTRA_TEXT, "")
            .putExtra(AdhanService.EXTRA_NOTIFICATION_ID, AdhanService.PREVIEW_ID)
        runCatching { ContextCompat.startForegroundService(context, intent) }
    }

    fun stop() {
        runCatching { context.startService(Intent(context, AdhanService::class.java).setAction(AdhanService.ACTION_STOP)) }
    }
}

/** Plays the selected adhan once on the alarm stream, with a notification that can stop it. */
class AdhanService : Service() {
    private var player: MediaPlayer? = null
    private var title: String = ""
    private var text: String = ""
    private var notificationId: Int = PREVIEW_ID

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_STOP) {
            stopPlayback()
            return START_NOT_STICKY
        }
        title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
        notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, PREVIEW_ID)
        ensureChannel(this)
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(this, R.color.qiblio_petrol))
            .setContentTitle(title)
            .setContentText(text.ifEmpty { null })
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .addAction(0, getString(R.string.adhan_stop), stopIntent())
            .setDeleteIntent(stopIntent())
            .build()
        ServiceCompat.startForeground(this, FOREGROUND_ID, notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0)
        player?.release()
        val volume = intent.getIntExtra(EXTRA_VOLUME, 80).coerceIn(0, 100) / 100f
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(intent.getStringExtra(EXTRA_FILE).orEmpty())
                setVolume(volume, volume)
                setOnCompletionListener { stopPlayback() }
                setOnErrorListener { _, _, _ -> stopPlayback(); true }
                prepare()
                start()
            }
        }.getOrNull()
        if (player == null) stopPlayback()
        return START_NOT_STICKY
    }

    private fun stopPlayback() {
        player?.runCatching { stop() }
        player?.release()
        player = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        if (notificationId != PREVIEW_ID && title.isNotEmpty()) {
            // Leave a normal (silent) prayer notification behind once the adhan has finished or was stopped.
            NotificationHelper.show(this, NotificationHelper.CHANNEL_SILENT, notificationId, title, text, highPriority = false)
        }
        stopSelf()
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }

    private fun stopIntent(): PendingIntent = PendingIntent.getService(
        this, 1, Intent(this, AdhanService::class.java).setAction(ACTION_STOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val ACTION_STOP = "com.qiblio.app.action.STOP_ADHAN"
        const val EXTRA_FILE = "file"
        const val EXTRA_VOLUME = "volume"
        const val EXTRA_TITLE = "title"
        const val EXTRA_TEXT = "text"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
        const val PREVIEW_ID = -1
        private const val FOREGROUND_ID = 4401
        private const val CHANNEL = "adhan_playback"

        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL, context.getString(R.string.channel_adhan), NotificationManager.IMPORTANCE_HIGH).apply {
                        setSound(null, null) // the adhan itself is played by MediaPlayer
                        enableVibration(false)
                    },
                )
            }
        }
    }
}
