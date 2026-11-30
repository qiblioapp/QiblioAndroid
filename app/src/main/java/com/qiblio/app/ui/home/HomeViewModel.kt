package com.qiblio.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qiblio.app.audio.AudioPlayerController
import com.qiblio.app.audio.PlayerUiState
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.local.db.ReadingHistoryEntity
import com.qiblio.app.data.repository.DailyContent
import com.qiblio.app.data.repository.DailyContentRepository
import com.qiblio.app.data.repository.HadithRepository
import com.qiblio.app.data.repository.PrayerRepository
import com.qiblio.app.data.repository.QuranRepository
import com.qiblio.app.data.repository.QuranSyncState
import com.qiblio.app.domain.hijri.HijriDate
import com.qiblio.app.domain.hijri.IslamicDay
import com.qiblio.app.domain.model.AppSettings
import com.qiblio.app.domain.model.QuranRef
import com.qiblio.app.domain.prayer.FastDay
import com.qiblio.app.domain.prayer.PrayerMoment
import com.qiblio.app.domain.prayer.PrayerSchedule
import com.qiblio.app.domain.prayer.PrayerTimes
import com.qiblio.app.domain.prayer.RamadanCountdowns
import com.qiblio.app.domain.prayer.RamadanPhase
import com.qiblio.app.ui.calendar.RamadanCountdownUi
import com.qiblio.app.ui.common.AudioActions
import com.qiblio.app.ui.common.surahDisplayName
import com.qiblio.app.ui.common.tickerFlow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import javax.inject.Inject

data class PrayerBlock(
    val times: PrayerTimes,
    val next: PrayerMoment,
    val current: PrayerMoment,
    val countdown: String,
    val progress: Float,
)

data class HomeUiState(
    val settings: AppSettings? = null,
    val today: LocalDate? = null,
    val hijri: HijriDate? = null,
    val prayer: PrayerBlock? = null,
    val prayerUnavailable: Boolean = false,
    val daily: DailyContent? = null,
    val lastRead: ReadingHistoryEntity? = null,
    val sync: QuranSyncState = QuranSyncState.Idle,
    val quranReady: Boolean = false,
    val upcomingDay: IslamicDay? = null,
    /** "Yaklaşan Mübarek Günler": the next few special days and nights. */
    val upcomingDays: List<IslamicDay> = emptyList(),
    /** True when officially announced month starts (e.g. Diyanet for Türkiye) are applied on top of Umm al-Qura. */
    val officialHijri: Boolean = false,
    /** Ramadan mode: live sahur / iftar countdown, only while a sahur night or a fast is under way. */
    val ramadan: RamadanCountdownUi? = null,
    val message: String? = null,
    val surahNames: Map<Int, String> = emptyMap(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val prayerRepository: PrayerRepository,
    private val quranRepository: QuranRepository,
    private val dailyRepository: DailyContentRepository,
    private val hadithRepository: HadithRepository,
    private val audioActions: AudioActions,
    private val player: AudioPlayerController,
) : ViewModel() {

    private val daily = MutableStateFlow<DailyContent?>(null)
    private val message = MutableStateFlow<String?>(null)
    val playerState: StateFlow<PlayerUiState> = player.state

    private var cacheKey: Pair<LocalDate, AppSettings>? = null
    private var cachedDays: Triple<PrayerTimes?, PrayerTimes?, PrayerTimes?>? = null
    private var cachedFast: Pair<List<FastDay>, ZonedDateTime?> = emptyList<FastDay>() to null
    private var specialKey: Pair<LocalDate, AppSettings>? = null
    private var specialCache: List<IslamicDay> = emptyList()

    private val quranStatus = combine(quranRepository.syncState, quranRepository.isReady) { sync, ready -> sync to ready }

    private val surahNames = combine(
        quranRepository.surahs,
        settingsRepository.settings.map { it.language }.distinctUntilChanged(),
    ) { list, language ->
        if (list.isEmpty()) {
            if (language == com.qiblio.app.domain.model.AppLanguage.TURKISH) {
                com.qiblio.app.domain.quran.QuranMeta.turkishNames.mapIndexed { i, n -> (i + 1) to n }.toMap()
            } else {
                emptyMap()
            }
        } else {
            list.associate { it.number to surahDisplayName(it, language) }
        }
    }

    val state: StateFlow<HomeUiState> = combine(
        settingsRepository.settings,
        tickerFlow(),
        daily,
        quranRepository.lastRead,
        quranStatus,
    ) { settings, now, dailyContent, lastRead, status ->
        buildState(settings, now, dailyContent, lastRead, status.first, status.second)
    }.combine(combine(message, surahNames) { m, n -> m to n }) { s, extra -> s.copy(message = extra.first, surahNames = extra.second) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    init {
        viewModelScope.launch {
            combine(settingsRepository.settings, quranRepository.isReady, tickerFlow(30_000)) { s, ready, _ ->
                Triple(prayerRepository.today(s), s, ready)
            }
                .distinctUntilChanged { a, b ->
                    a.first == b.first && a.third == b.third &&
                        a.second.language == b.second.language && a.second.quran == b.second.quran
                }
                .collectLatest { (date, s, ready) ->
                    daily.value = dailyRepository.load(date, s, ready)
                    if (daily.value?.hadith == null) {
                        hadithRepository.ensureDailyPool(s.language)
                        daily.value = dailyRepository.load(date, s, ready)
                    }
                }
        }
    }

    private fun buildState(
        settings: AppSettings,
        nowMillis: Long,
        dailyContent: DailyContent?,
        lastRead: ReadingHistoryEntity?,
        sync: QuranSyncState,
        ready: Boolean,
    ): HomeUiState {
        val zone = prayerRepository.zoneOf(settings.location)
        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
        val today = now.toLocalDate()
        val key = today to settings
        if (cacheKey != key) {
            cachedDays = Triple(
                prayerRepository.timesFor(today.minusDays(1), settings),
                prayerRepository.timesFor(today, settings),
                prayerRepository.timesFor(today.plusDays(1), settings),
            )
            cachedFast = fastDaysAround(today, settings, cachedDays?.first, cachedDays?.second, cachedDays?.third)
            cacheKey = key
        }
        if (specialKey != key) {
            specialCache = prayerRepository.upcomingSpecialDays(settings, limit = 3)
            specialKey = key
        }
        val (yesterday, todayTimes, tomorrow) = cachedDays ?: Triple(null, null, null)
        val block = if (yesterday != null && todayTimes != null && tomorrow != null) {
            val next = PrayerSchedule.next(now, todayTimes, tomorrow)
            val current = PrayerSchedule.current(now, yesterday, todayTimes)
            PrayerBlock(
                times = todayTimes,
                next = next,
                current = current,
                countdown = PrayerSchedule.formatCountdown(Duration.between(now, next.time)),
                progress = PrayerSchedule.progress(now, current.time, next.time),
            )
        } else {
            null
        }
        return HomeUiState(
            settings = settings,
            today = today,
            hijri = prayerRepository.hijri(today, settings),
            prayer = block,
            prayerUnavailable = settings.location != null && block == null,
            daily = dailyContent,
            lastRead = lastRead,
            sync = sync,
            quranReady = ready,
            upcomingDay = specialCache.firstOrNull(),
            upcomingDays = specialCache,
            officialHijri = prayerRepository.usesOfficialCalendar(settings),
            ramadan = RamadanCountdowns.compute(now, cachedFast.first, cachedFast.second)
                ?.takeIf { it.phase == RamadanPhase.UNTIL_SAHUR_END || it.phase == RamadanPhase.UNTIL_IFTAR }
                ?.let { RamadanCountdownUi(it, PrayerSchedule.formatCountdown(it.remaining(now))) },
        )
    }

    /** Today's and tomorrow's fasts (if they fall in Ramadan) and, on the eve of Ramadan, the Maghrib that starts the first sahur night. */
    private fun fastDaysAround(
        today: LocalDate,
        settings: AppSettings,
        yesterdayTimes: PrayerTimes?,
        todayTimes: PrayerTimes?,
        tomorrowTimes: PrayerTimes?,
    ): Pair<List<FastDay>, ZonedDateTime?> {
        val tomorrow = today.plusDays(1)
        val hToday = prayerRepository.hijri(today, settings)
        val hTomorrow = prayerRepository.hijri(tomorrow, settings)
        val days = buildList {
            if (hToday?.month == 9 && todayTimes != null) add(FastDay(hToday.day, today, todayTimes.fajr, todayTimes.maghrib))
            if (hTomorrow?.month == 9 && tomorrowTimes != null) add(FastDay(hTomorrow.day, tomorrow, tomorrowTimes.fajr, tomorrowTimes.maghrib))
        }
        // The night before a fast is its sahur night: it starts at the previous day's Maghrib.
        val eve = when {
            hToday?.month == 9 -> yesterdayTimes?.maghrib
            hTomorrow?.month == 9 -> todayTimes?.maghrib
            else -> null
        }
        return days to eve
    }

    fun retrySync() {
        quranRepository.ensureDownloaded()
    }

    fun play(ref: QuranRef) {
        val settings = state.value.settings ?: return
        viewModelScope.launch {
            audioActions.play(ref, settings).onFailure { message.value = it.message ?: "audio" }
        }
    }

    fun playAll(refs: List<QuranRef>) {
        val settings = state.value.settings ?: return
        viewModelScope.launch {
            audioActions.playAll(refs, settings).onFailure { message.value = it.message ?: "audio" }
        }
    }

    fun clearMessage() = message.update { null }

    fun togglePlayPause() = player.togglePlayPause()
    fun stopPlayback() = player.stop()
    fun nextTrack() = player.next()
    fun previousTrack() = player.previous()
    fun cycleSpeed() {
        val speeds = listOf(0.75f, 1f, 1.25f, 1.5f)
        val current = player.state.value.speed
        val next = speeds.firstOrNull { it > current + 0.01f } ?: speeds.first()
        player.setSpeed(next)
        viewModelScope.launch { settingsRepository.setPlaybackSpeed(next) }
    }

    val isPlayingAnything = player.state.map { it.hasMedia }
}
