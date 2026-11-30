package com.qiblio.app.ui.settings

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.local.db.AudioDownloadEntity
import com.qiblio.app.data.repository.AudioRepository
import com.qiblio.app.data.repository.DownloadState
import com.qiblio.app.data.repository.EditionInfo
import com.qiblio.app.data.repository.FontRepository
import com.qiblio.app.data.repository.FontStatus
import com.qiblio.app.data.repository.GpsResult
import com.qiblio.app.data.repository.LocationRepository
import com.qiblio.app.data.repository.QuranRepository
import com.qiblio.app.data.repository.QuranSyncState
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.AppSettings
import com.qiblio.app.domain.model.SavedLocation
import com.qiblio.app.domain.model.SoundMode
import com.qiblio.app.domain.model.ThemeMode
import com.qiblio.app.domain.prayer.AsrMethod
import com.qiblio.app.domain.prayer.CalculationMethod
import com.qiblio.app.domain.prayer.HighLatitudeRule
import com.qiblio.app.domain.prayer.Prayer
import com.qiblio.app.notifications.NotificationHelper
import com.qiblio.app.notifications.PrayerAlarmScheduler
import com.qiblio.app.ui.common.surahDisplayName
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PermissionState(
    val canNotify: Boolean = true,
    val canScheduleExact: Boolean = true,
    /** False when Android battery optimisation may hold back alarms for this app. */
    val ignoresBatteryOptimizations: Boolean = true,
    /** Scheduled and actual delivery time (epoch millis) of the last prayer alert on this device. */
    val lastDelivery: Pair<Long, Long>? = null,
    /** Outcome of the last scheduling attempt (exact / approximate / nothing / failed). */
    val lastSchedule: com.qiblio.app.notifications.ScheduleRecord? = null,
)

data class SettingsState(
    val settings: AppSettings? = null,
    val editions: List<EditionInfo> = emptyList(),
    val sync: QuranSyncState = QuranSyncState.Idle,
    val fontStatus: FontStatus = FontStatus.NOT_INSTALLED,
    val downloads: List<AudioDownloadEntity> = emptyList(),
    val downloadStates: Map<String, DownloadState> = emptyMap(),
    val usedBytes: Long = 0,
    val permissions: PermissionState = PermissionState(),
    val surahNames: Map<Int, String> = emptyMap(),
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val app: Application,
    private val settingsRepository: SettingsRepository,
    private val quranRepository: QuranRepository,
    private val audioRepository: AudioRepository,
    private val fontRepository: FontRepository,
    private val scheduler: PrayerAlarmScheduler,
) : ViewModel() {

    private val permissions = MutableStateFlow(readPermissions())
    private val usedBytes = MutableStateFlow(0L)

    private val names = combine(quranRepository.surahs, settingsRepository.settings.map { it.language }.distinctUntilChanged()) { list, lang ->
        list.associate { it.number to surahDisplayName(it, lang) }
    }

    val state: StateFlow<SettingsState> = combine(
        settingsRepository.settings,
        combine(quranRepository.editions, quranRepository.syncState) { e, s -> e to s },
        fontRepository.status,
        combine(audioRepository.completedDownloads, audioRepository.downloadStates, usedBytes) { d, st, b -> Triple(d, st, b) },
        combine(permissions, names) { p, n -> p to n },
    ) { settings, quran, font, audio, extra ->
        SettingsState(
            settings = settings,
            editions = quran.first,
            sync = quran.second,
            fontStatus = font,
            downloads = audio.first,
            downloadStates = audio.second,
            usedBytes = audio.third,
            permissions = extra.first,
            surahNames = extra.second,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsState())

    private fun readPermissions() = PermissionState(
        canNotify = NotificationHelper.canPost(app),
        canScheduleExact = scheduler.canScheduleExact(),
        ignoresBatteryOptimizations = app.getSystemService(android.os.PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(app.packageName) ?: true,
        lastDelivery = scheduler.lastDelivery(),
        lastSchedule = scheduler.lastSchedule(),
    )

    /** Called when returning from system settings / permission dialogs. */
    fun refresh() {
        permissions.value = readPermissions()
        viewModelScope.launch {
            usedBytes.value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { audioRepository.usedBytes() }
            scheduler.reschedule()
            permissions.value = readPermissions() // shows the outcome of this scheduling attempt
        }
    }

    private fun launch(block: suspend () -> Unit): Job = viewModelScope.launch { block() }

    /** Regional variant of the app language (date / time / number formats); null = the language default. */
    val region: StateFlow<String?> = settingsRepository.region
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000), null)

    fun setLanguage(language: AppLanguage) = setLanguageRegion(language, null)

    fun setLanguageRegion(language: AppLanguage, region: String?) = launch {
        settingsRepository.setRegion(region?.takeIf { it in com.qiblio.app.domain.i18n.LanguageRegistry.entry(language).regions })
        settingsRepository.setLanguage(language)
        // the widget shows its title, meaning and source in the app language
        com.qiblio.app.widget.DailyWidgetProvider.refreshAll(app)
    }
    fun setTheme(mode: ThemeMode) = launch { settingsRepository.setTheme(mode) }
    fun setMethod(method: CalculationMethod) = launch { settingsRepository.setMethod(method) }
    fun setAsr(method: AsrMethod) = launch { settingsRepository.setAsrMethod(method) }
    fun setHighLatitude(rule: HighLatitudeRule) = launch { settingsRepository.setHighLatitudeRule(rule) }
    fun setAdjustment(prayer: Prayer, minutes: Int) = launch { settingsRepository.setAdjustment(prayer, minutes) }
    fun setHijriOffset(offset: Int) = launch { settingsRepository.setHijriOffset(offset) }

    fun setPrayerNotification(prayer: Prayer, enabled: Boolean) = launch { settingsRepository.setPrayerNotification(prayer, enabled) }
    fun setSoundMode(mode: SoundMode, uri: String? = null) = launch { settingsRepository.setSoundMode(mode, uri) }
    fun setPreReminder(minutes: Int) = launch { settingsRepository.setPreReminder(minutes) }
    fun setFriday(enabled: Boolean) = launch { settingsRepository.setFridayReminder(enabled) }
    fun setSahur(enabled: Boolean) = launch { settingsRepository.setSahurReminder(enabled) }
    fun setIftar(enabled: Boolean) = launch { settingsRepository.setIftarReminder(enabled) }
    fun setSpecialDays(enabled: Boolean) = launch { settingsRepository.setSpecialDayReminders(enabled) }
    fun setCountdown(enabled: Boolean) = launch { settingsRepository.setCountdownNotification(enabled) }

    /** Saves the option, arms or stops the hourly tick and, when switched on, shows the current verse at once. */
    fun setHourlyVerse(enabled: Boolean) = launch {
        settingsRepository.setHourlyVerseNotification(enabled)
        com.qiblio.app.notifications.HourlyScheduler.setVerseEnabled(app, enabled)
        if (enabled) app.sendBroadcast(android.content.Intent(app, com.qiblio.app.notifications.HourlyReceiver::class.java))
    }

    /** Plays the app's own 4-second chime (preview in the sound options). */
    fun previewQiblioSound() {
        runCatching {
            android.media.RingtoneManager.getRingtone(app, NotificationHelper.qiblioSoundUri(app))?.play()
        }
    }

    fun setTranslation(identifier: String) = launch {
        settingsRepository.setTranslationEdition(identifier)
        quranRepository.ensureDownloaded(listOf(identifier))
    }

    fun setSecondary(identifier: String?) = launch {
        settingsRepository.setSecondaryEdition(identifier)
        if (identifier != null) quranRepository.ensureDownloaded(listOf(identifier))
    }

    fun setShowTransliteration(show: Boolean) = launch { settingsRepository.setShowTransliteration(show) }
    fun setShowTranslation(show: Boolean) = launch { settingsRepository.setShowTranslation(show) }
    fun setNightMode(enabled: Boolean) = launch { settingsRepository.setNightMode(enabled) }
    fun setArabicScale(scale: Float) = launch { settingsRepository.setArabicScale(scale) }
    fun setReciter(id: String) = launch { settingsRepository.setReciter(id) }
    fun setSpeed(speed: Float) = launch { settingsRepository.setPlaybackSpeed(speed) }

    fun downloadFont() = launch {
        if (fontRepository.download()) settingsRepository.setUseQuranFont(true)
    }

    fun setUseFont(enabled: Boolean) = launch { settingsRepository.setUseQuranFont(enabled) }

    fun removeFont() = launch {
        settingsRepository.setUseQuranFont(false)
        fontRepository.remove()
    }

    fun retryQuranDownload() {
        quranRepository.ensureDownloaded()
    }

    fun deleteEdition(identifier: String) = launch { quranRepository.deleteEdition(identifier) }

    fun deleteAudio(reciter: String, surah: Int) = launch {
        audioRepository.delete(reciter, surah)
        refresh()
    }

    fun cancelAudio(reciter: String, surah: Int) = audioRepository.cancel(reciter, surah)
}

// ----------------------------------------------------------------- Location

enum class GpsStatus { IDLE, LOCATING, PERMISSION, DISABLED, TIMEOUT }

data class LocationState(
    val current: SavedLocation? = null,
    val language: AppLanguage = AppLanguage.DEFAULT,
    val query: String = "",
    val results: List<SavedLocation> = emptyList(),
    val online: Boolean = true,
    val searching: Boolean = false,
    val gps: GpsStatus = GpsStatus.IDLE,
    val saved: Boolean = false,
)

@OptIn(FlowPreview::class)
@HiltViewModel
class LocationViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val locationRepository: LocationRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(LocationState(results = locationRepository.offlineSearch("")))
    val state: StateFlow<LocationState> = _state.asStateFlow()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { s -> _state.update { it.copy(current = s.location, language = s.language) } }
        }
    }

    fun setQuery(value: String) {
        _state.update { it.copy(query = value) }
        searchJob?.cancel()
        if (value.trim().length < 2) {
            _state.update { it.copy(results = locationRepository.offlineSearch(value), searching = false, online = true) }
            return
        }
        searchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(400)
            _state.update { it.copy(searching = true) }
            val (results, online) = locationRepository.search(value, _state.value.language)
            _state.update { it.copy(results = results, online = online, searching = false) }
        }
    }

    fun hasPermission() = locationRepository.hasPermission()

    fun useGps() {
        _state.update { it.copy(gps = GpsStatus.LOCATING) }
        viewModelScope.launch {
            when (val result = locationRepository.locateWithGps(_state.value.language)) {
                is GpsResult.Success -> select(result.location)
                GpsResult.PermissionMissing -> _state.update { it.copy(gps = GpsStatus.PERMISSION) }
                GpsResult.LocationDisabled -> _state.update { it.copy(gps = GpsStatus.DISABLED) }
                GpsResult.Timeout -> _state.update { it.copy(gps = GpsStatus.TIMEOUT) }
            }
        }
    }

    fun onPermissionDenied() = _state.update { it.copy(gps = GpsStatus.PERMISSION) }

    fun select(location: SavedLocation) {
        viewModelScope.launch {
            settingsRepository.setLocation(location)
            _state.update { it.copy(gps = GpsStatus.IDLE, saved = true, current = location) }
        }
    }

    fun consumeSaved() = _state.update { it.copy(saved = false) }
}
