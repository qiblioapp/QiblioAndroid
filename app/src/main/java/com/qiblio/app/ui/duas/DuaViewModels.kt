package com.qiblio.app.ui.duas

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qiblio.app.audio.AudioPlayerController
import com.qiblio.app.audio.PlayerUiState
import com.qiblio.app.data.catalog.DuaCatalog
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.repository.DuaRepository
import com.qiblio.app.data.repository.DuaView
import com.qiblio.app.data.repository.HadithRepository
import com.qiblio.app.data.repository.HadithView
import com.qiblio.app.data.repository.QuranRepository
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.DuaGroup
import com.qiblio.app.domain.model.HadithCollection
import com.qiblio.app.ui.common.AudioActions
import com.qiblio.app.ui.common.surahDisplayName
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DuasState(
    val language: AppLanguage = AppLanguage.DEFAULT,
    val views: Map<DuaGroup, List<DuaView>> = emptyMap(),
    val favorites: Set<String> = emptySet(),
    val surahNames: Map<Int, String> = emptyMap(),
    val loading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DuasViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    quranRepository: QuranRepository,
    private val duaRepository: DuaRepository,
) : ViewModel() {

    private val resolved = combine(
        settingsRepository.settings,
        quranRepository.isReady,
    ) { s, ready -> s to ready }
        .distinctUntilChanged { a, b -> a.second == b.second && a.first.language == b.first.language && a.first.quran == b.first.quran }
        .mapLatest { (settings, _) ->
            DuaGroup.entries.associateWith { group ->
                DuaCatalog.all.filter { it.group == group }.map { duaRepository.resolve(it, settings) }
            }
        }

    private val names = combine(quranRepository.surahs, settingsRepository.settings.map { it.language }.distinctUntilChanged()) { list, lang ->
        list.associate { it.number to surahDisplayName(it, lang) }
    }

    val state: StateFlow<DuasState> = combine(
        resolved,
        duaRepository.favoriteIds,
        settingsRepository.settings,
        names,
    ) { views, favs, settings, n ->
        DuasState(language = settings.language, views = views, favorites = favs, surahNames = n, loading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DuasState())

    fun toggleFavorite(id: String) {
        val fav = id in state.value.favorites
        viewModelScope.launch { duaRepository.setFavorite(id, !fav) }
    }
}

data class DuaDetailState(
    val view: DuaView? = null,
    val favorite: Boolean = false,
    val source: HadithView? = null,
    val sourceLoading: Boolean = false,
    val sourceFailed: Boolean = false,
    val language: AppLanguage = AppLanguage.DEFAULT,
    val surahNames: Map<Int, String> = emptyMap(),
    val presetId: String? = null,
    val message: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DuaDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val settingsRepository: SettingsRepository,
    quranRepository: QuranRepository,
    private val duaRepository: DuaRepository,
    private val hadithRepository: HadithRepository,
    private val audioActions: AudioActions,
    private val player: AudioPlayerController,
) : ViewModel() {

    private val id: String = savedStateHandle.get<String>("id").orEmpty()
    private val dua = DuaCatalog.byId(id)
    private val source = MutableStateFlow<HadithView?>(null)
    private val sourceStatus = MutableStateFlow(0) // 0 idle, 1 loading, 2 failed
    private val message = MutableStateFlow<String?>(null)
    val playerState: StateFlow<PlayerUiState> = player.state

    private val view = combine(settingsRepository.settings, quranRepository.isReady) { s, r -> s to r }
        .mapLatest { (s, _) -> dua?.let { duaRepository.resolve(it, s) } }

    private val names = combine(quranRepository.surahs, settingsRepository.settings.map { it.language }.distinctUntilChanged()) { list, lang ->
        list.associate { it.number to surahDisplayName(it, lang) }
    }

    val state: StateFlow<DuaDetailState> = combine(
        view,
        duaRepository.favoriteIds,
        combine(source, sourceStatus) { s, st -> s to st },
        combine(settingsRepository.settings, names) { s, n -> s.language to n },
        message,
    ) { v, favs, src, extra, msg ->
        DuaDetailState(
            view = v,
            favorite = id in favs,
            source = src.first,
            sourceLoading = src.second == 1,
            sourceFailed = src.second == 2,
            language = extra.first,
            surahNames = extra.second,
            presetId = DuaCatalog.tasbihPresets.firstOrNull { it.sourceDuaId == id }?.id,
            message = msg,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DuaDetailState())

    fun toggleFavorite() {
        val fav = state.value.favorite
        viewModelScope.launch { duaRepository.setFavorite(id, !fav) }
    }

    fun play() {
        val refs = dua?.quran.orEmpty()
        if (refs.isEmpty()) return
        viewModelScope.launch {
            audioActions.playAll(refs, settingsRepository.current()).onFailure { message.value = it.message ?: "audio" }
        }
    }

    fun loadSource() {
        val h = dua?.hadith ?: return
        if (sourceStatus.value == 1) return
        sourceStatus.value = 1
        viewModelScope.launch {
            val result = hadithRepository.fetchSingle(h.collection, h.number, settingsRepository.current().language)
            source.value = result
            sourceStatus.value = if (result == null) 2 else 0
        }
    }

    fun clearMessage() = message.update { null }
    fun togglePlayPause() = player.togglePlayPause()
    fun stopPlayback() = player.stop()
    fun nextTrack() = player.next()
    fun previousTrack() = player.previous()
}

data class HadithDetailState(
    val loading: Boolean = true,
    val view: HadithView? = null,
    val failed: Boolean = false,
    val language: AppLanguage = AppLanguage.DEFAULT,
)

@HiltViewModel
class HadithDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val settingsRepository: SettingsRepository,
    private val hadithRepository: HadithRepository,
) : ViewModel() {
    private val collection = HadithCollection.entries.firstOrNull { it.apiKey == savedStateHandle.get<String>("collection") }
    private val number: Int = savedStateHandle.get<Int>("number") ?: 0
    private val _state = MutableStateFlow(HadithDetailState())
    val state: StateFlow<HadithDetailState> = _state

    init {
        load()
    }

    fun load() {
        val c = collection ?: run {
            _state.value = HadithDetailState(loading = false, failed = true)
            return
        }
        _state.update { it.copy(loading = true, failed = false) }
        viewModelScope.launch {
            val language = settingsRepository.current().language
            val cached = hadithRepository.view(c, number, language)
            val view = if (cached?.arabic != null && (cached.translation != null || language == AppLanguage.ARABIC)) {
                cached
            } else {
                hadithRepository.fetchSingle(c, number, language) ?: cached
            }
            _state.value = HadithDetailState(loading = false, view = view, failed = view == null, language = language)
        }
    }
}
