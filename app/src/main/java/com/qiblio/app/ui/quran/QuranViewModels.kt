package com.qiblio.app.ui.quran

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qiblio.app.audio.AudioPlayerController
import com.qiblio.app.audio.PlayerUiState
import com.qiblio.app.data.catalog.ReciterCatalog
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.local.db.ReadingHistoryEntity
import com.qiblio.app.data.repository.AudioRepository
import com.qiblio.app.data.repository.AyahView
import com.qiblio.app.data.repository.DownloadState
import com.qiblio.app.data.repository.MarkType
import com.qiblio.app.data.repository.QuranRepository
import com.qiblio.app.data.repository.QuranSyncState
import com.qiblio.app.data.repository.SearchHit
import com.qiblio.app.data.repository.Surah
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.AppSettings
import com.qiblio.app.domain.model.QuranPrefs
import com.qiblio.app.domain.model.QuranRef
import com.qiblio.app.domain.quran.QuranMeta
import com.qiblio.app.domain.text.TextNormalizer
import com.qiblio.app.ui.common.AudioActions
import com.qiblio.app.ui.common.surahDisplayName
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// ----------------------------------------------------------------- Surah list

data class QuranListState(
    val language: AppLanguage = AppLanguage.DEFAULT,
    val surahs: List<Surah> = emptyList(),
    val query: String = "",
    val ready: Boolean = false,
    val sync: QuranSyncState = QuranSyncState.Idle,
    val bookmarks: List<AyahView> = emptyList(),
    val favorites: List<AyahView> = emptyList(),
    val lastRead: ReadingHistoryEntity? = null,
    val surahNames: Map<Int, String> = emptyMap(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class QuranViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val quranRepository: QuranRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")

    private fun markedViews(type: MarkType) = combine(
        quranRepository.observeMarkedAyahs(type),
        settingsRepository.settings.map { it.quran }.distinctUntilChanged(),
    ) { globals, prefs -> globals to prefs }
        .mapLatest { (globals, prefs) ->
            val views = quranRepository.ayahsByGlobal(globals, prefs.copy(showTransliteration = false, secondaryEdition = null))
                .associateBy { it.global }
            globals.mapNotNull { views[it] }
        }

    private val marks = combine(markedViews(MarkType.BOOKMARK), markedViews(MarkType.FAVORITE)) { b, f -> b to f }

    val state: StateFlow<QuranListState> = combine(
        settingsRepository.settings,
        quranRepository.surahs,
        query,
        combine(quranRepository.isReady, quranRepository.syncState) { ready, sync -> ready to sync },
        combine(marks, quranRepository.lastRead) { m, last -> m to last },
    ) { settings, surahs, q, status, extra ->
        val normalized = TextNormalizer.normalizeLatin(q)
        val filtered = if (q.isBlank()) {
            surahs
        } else {
            surahs.filter { s ->
                s.number.toString() == q.trim() ||
                    TextNormalizer.normalizeLatin(surahDisplayName(s, settings.language)).contains(normalized) ||
                    TextNormalizer.normalizeLatin(s.nameLatin).contains(normalized) ||
                    TextNormalizer.normalizeLatin(QuranMeta.turkishNames[s.number - 1]).contains(normalized) ||
                    TextNormalizer.normalizeArabic(s.nameArabic).contains(TextNormalizer.normalizeArabic(q))
            }
        }
        QuranListState(
            language = settings.language,
            surahs = filtered,
            query = q,
            ready = status.first,
            sync = status.second,
            bookmarks = extra.first.first,
            favorites = extra.first.second,
            lastRead = extra.second,
            surahNames = surahs.associate { it.number to surahDisplayName(it, settings.language) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuranListState())

    fun setQuery(value: String) = query.update { value }

    fun retry() {
        quranRepository.ensureDownloaded()
    }
}

// ----------------------------------------------------------------- Reader

data class ReaderState(
    val surahNumber: Int = 1,
    val surah: Surah? = null,
    val title: String = "",
    val ayahs: List<AyahView> = emptyList(),
    val basmala: String? = null,
    val loading: Boolean = true,
    val ready: Boolean = false,
    val prefs: QuranPrefs? = null,
    val language: AppLanguage = AppLanguage.DEFAULT,
    val bookmarks: Set<Int> = emptySet(),
    val favorites: Set<Int> = emptySet(),
    val initialAyah: Int = 0,
    val translationMissing: Boolean = false,
    val reciterName: String = "",
    val download: DownloadState? = null,
    val downloaded: Boolean = false,
    val message: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val settingsRepository: SettingsRepository,
    private val quranRepository: QuranRepository,
    private val audioRepository: AudioRepository,
    private val audioActions: AudioActions,
    private val player: AudioPlayerController,
) : ViewModel() {

    private val surahNumber: Int = (savedStateHandle.get<Int>("surah") ?: 1).coerceIn(1, QuranMeta.SURAH_COUNT)
    private val initialAyah: Int = savedStateHandle.get<Int>("ayah") ?: 0

    val playerState: StateFlow<PlayerUiState> = player.state
    private val message = MutableStateFlow<String?>(null)
    private val progress = MutableStateFlow(0)

    private val content = combine(
        settingsRepository.settings,
        quranRepository.isReady,
    ) { settings, ready -> settings to ready }
        .distinctUntilChanged { a, b -> a.second == b.second && a.first.quran == b.first.quran && a.first.language == b.first.language }
        .mapLatest { (settings, ready) ->
            if (!ready) return@mapLatest LoadedContent(settings, false, null, emptyList(), null, false)
            val surah = quranRepository.surah(surahNumber)
            val ayahs = quranRepository.surahAyahs(surahNumber, settings.quran)
            val missing = settings.quran.showTranslation && !quranRepository.isEditionDownloaded(settings.quran.translationEdition)
            if (missing) quranRepository.ensureDownloaded(listOf(settings.quran.translationEdition))
            LoadedContent(settings, true, surah, ayahs, quranRepository.basmala(), missing)
        }

    private data class LoadedContent(
        val settings: AppSettings,
        val ready: Boolean,
        val surah: Surah?,
        val ayahs: List<AyahView>,
        val basmala: String?,
        val missing: Boolean,
    )

    val state: StateFlow<ReaderState> = combine(
        content,
        quranRepository.observeMarked(MarkType.BOOKMARK),
        quranRepository.observeMarked(MarkType.FAVORITE),
        combine(audioRepository.downloadStates, audioRepository.completedDownloads) { states, done -> states to done },
        message,
    ) { c, bookmarks, favorites, downloads, msg ->
        val reciter = ReciterCatalog.byId(c.settings.quran.reciterId)
        val key = audioRepository.key(reciter.id, surahNumber)
        ReaderState(
            surahNumber = surahNumber,
            surah = c.surah,
            title = c.surah?.let { surahDisplayName(it, c.settings.language) } ?: surahNumber.toString(),
            ayahs = c.ayahs,
            basmala = if (QuranMeta.hasSeparateBasmala(surahNumber)) c.basmala else null,
            loading = c.ready && c.ayahs.isEmpty(),
            ready = c.ready,
            prefs = c.settings.quran,
            language = c.settings.language,
            bookmarks = bookmarks,
            favorites = favorites,
            initialAyah = initialAyah,
            translationMissing = c.missing,
            reciterName = reciter.name,
            download = downloads.first[key],
            downloaded = downloads.second.any { it.reciter == reciter.id && it.surahNumber == surahNumber },
            message = msg,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReaderState(surahNumber = surahNumber, initialAyah = initialAyah))

    init {
        viewModelScope.launch {
            progress.debounce(800).collect { ayah ->
                if (ayah > 0) quranRepository.saveProgress(surahNumber, ayah)
            }
        }
    }

    fun onVisibleAyah(ayah: Int) = progress.update { ayah }

    fun playFrom(ayah: Int) {
        viewModelScope.launch {
            val current = settingsRepository.current()
            audioActions.play(QuranRef(surahNumber, ayah.coerceAtLeast(1)), current, continueSurah = true)
                .onFailure { message.value = it.message ?: "audio" }
        }
    }

    fun toggleMark(ayah: AyahView, type: MarkType) {
        val marked = when (type) {
            MarkType.BOOKMARK -> ayah.global in state.value.bookmarks
            MarkType.FAVORITE -> ayah.global in state.value.favorites
        }
        viewModelScope.launch { quranRepository.setMark(ayah, type, !marked) }
    }

    fun download() {
        val reciter = state.value.prefs?.reciterId ?: return
        audioRepository.download(reciter, surahNumber)
    }

    fun setArabicScale(value: Float) = viewModelScope.launch { settingsRepository.setArabicScale(value) }
    fun setTranslationScale(value: Float) = viewModelScope.launch { settingsRepository.setTranslationScale(value) }
    fun setShowTransliteration(value: Boolean) = viewModelScope.launch { settingsRepository.setShowTransliteration(value) }
    fun setShowTranslation(value: Boolean) = viewModelScope.launch { settingsRepository.setShowTranslation(value) }
    fun setNightMode(value: Boolean) = viewModelScope.launch { settingsRepository.setNightMode(value) }

    fun clearMessage() = message.update { null }

    fun togglePlayPause() = player.togglePlayPause()
    fun stopPlayback() = player.stop()
    fun nextTrack() = player.next()
    fun previousTrack() = player.previous()
    fun cycleSpeed() {
        val speeds = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
        val next = speeds.firstOrNull { it > player.state.value.speed + 0.01f } ?: speeds.first()
        player.setSpeed(next)
        viewModelScope.launch { settingsRepository.setPlaybackSpeed(next) }
    }
}

// ----------------------------------------------------------------- Search

data class SearchState(
    val query: String = "",
    val results: List<SearchHit> = emptyList(),
    val searching: Boolean = false,
    val ready: Boolean = false,
    val language: AppLanguage = AppLanguage.DEFAULT,
    val surahNames: Map<Int, String> = emptyMap(),
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class QuranSearchViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val quranRepository: QuranRepository,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val searching = MutableStateFlow(false)

    private val results = combine(query.debounce(350), settingsRepository.settings.map { it.quran }.distinctUntilChanged()) { q, prefs -> q to prefs }
        .mapLatest { (q, prefs) ->
            if (q.trim().length < 2) {
                emptyList()
            } else {
                searching.value = true
                val hits = quranRepository.search(q, prefs)
                searching.value = false
                hits
            }
        }

    private val names = combine(quranRepository.surahs, settingsRepository.settings.map { it.language }.distinctUntilChanged()) { list, lang ->
        list.associate { it.number to surahDisplayName(it, lang) }
    }

    val state: StateFlow<SearchState> = combine(query, results, searching, quranRepository.isReady, combine(names, settingsRepository.settings) { n, s -> n to s.language }) { q, r, s, ready, extra ->
        SearchState(query = q, results = r, searching = s, ready = ready, language = extra.second, surahNames = extra.first)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchState())

    fun setQuery(value: String) = query.update { value }
}
