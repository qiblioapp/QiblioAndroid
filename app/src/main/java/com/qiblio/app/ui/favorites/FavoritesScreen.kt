package com.qiblio.app.ui.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.R
import com.qiblio.app.data.catalog.DuaCatalog
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.local.db.ReadingHistoryEntity
import com.qiblio.app.data.repository.AyahView
import com.qiblio.app.data.repository.DuaRepository
import com.qiblio.app.data.repository.DuaView
import com.qiblio.app.data.repository.MarkType
import com.qiblio.app.data.repository.QuranRepository
import com.qiblio.app.ui.common.Formatters
import com.qiblio.app.ui.common.surahDisplayName
import com.qiblio.app.ui.components.ArabicText
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.EmptyState
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.QiblioTopBar
import com.qiblio.app.ui.components.SegmentedTabs
import com.qiblio.app.ui.duas.duaTitle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

data class FavoritesState(
    val ayahs: List<AyahView> = emptyList(),
    val duas: List<DuaView> = emptyList(),
    val history: List<ReadingHistoryEntity> = emptyList(),
    val names: Map<Int, String> = emptyMap(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FavoritesViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    private val quranRepository: QuranRepository,
    duaRepository: DuaRepository,
) : ViewModel() {

    private val ayahs = combine(quranRepository.observeMarkedAyahs(MarkType.FAVORITE), settingsRepository.settings.map { it.quran }.distinctUntilChanged()) { g, p -> g to p }
        .mapLatest { (globals, prefs) ->
            val views = quranRepository.ayahsByGlobal(globals, prefs.copy(showTransliteration = false, secondaryEdition = null)).associateBy { it.global }
            globals.mapNotNull { views[it] }
        }

    private val duas = combine(duaRepository.favoriteIds, settingsRepository.settings) { ids, s -> ids to s }
        .mapLatest { (ids, s) -> ids.mapNotNull { DuaCatalog.byId(it) }.map { duaRepository.resolve(it, s) } }

    private val names = combine(quranRepository.surahs, settingsRepository.settings.map { it.language }.distinctUntilChanged()) { list, lang ->
        list.associate { it.number to surahDisplayName(it, lang) }
    }

    val state: StateFlow<FavoritesState> = combine(ayahs, duas, quranRepository.history(), names) { a, d, h, n ->
        FavoritesState(a, d, h, n)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FavoritesState())

    fun clearHistory() {
        viewModelScope.launch { quranRepository.clearHistory() }
    }
}

@Composable
fun FavoritesScreen(
    onBack: () -> Unit,
    onOpenAyah: (Int, Int) -> Unit,
    onOpenDua: (String) -> Unit,
    viewModel: FavoritesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current

    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.favorites_title), onBack = onBack)
        Constrained(Modifier.padding(16.dp)) {
            SegmentedTabs(
                options = listOf(stringResource(R.string.tab_ayahs), stringResource(R.string.tab_duas), stringResource(R.string.tab_history)),
                selected = tab,
                onSelect = { tab = it },
            )
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (tab) {
                0 -> {
                    if (state.ayahs.isEmpty()) item { EmptyState(stringResource(R.string.nothing_here), stringResource(R.string.empty_favorites), Icons.Rounded.Favorite) }
                    items(state.ayahs, key = { it.global }) { ayah ->
                        Constrained {
                            QiblioCard(onClick = { onOpenAyah(ayah.surah, ayah.number) }) {
                                Text(
                                    "${state.names[ayah.surah] ?: ""} ${ayah.surah}:${ayah.number}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                ArabicText(ayah.arabic, scale = 0.85f)
                                ayah.translation?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis) }
                            }
                        }
                    }
                }
                1 -> {
                    if (state.duas.isEmpty()) item { EmptyState(stringResource(R.string.nothing_here), stringResource(R.string.empty_favorite_duas), Icons.Rounded.VolunteerActivism) }
                    items(state.duas, key = { it.dua.id }) { view ->
                        Constrained {
                            QiblioCard(onClick = { onOpenDua(view.dua.id) }) {
                                Text(duaTitle(view, state.names), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                ArabicText(view.arabic ?: view.ayahs.joinToString(" ") { it.arabic }, scale = 0.85f)
                                view.meaning?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                            }
                        }
                    }
                }
                else -> {
                    if (state.history.isEmpty()) {
                        item { EmptyState(stringResource(R.string.nothing_here), stringResource(R.string.empty_history), Icons.Rounded.History) }
                    } else {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = viewModel::clearHistory) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.clear_history))
                                }
                            }
                        }
                    }
                    items(state.history, key = { it.surahNumber }) { entry ->
                        Constrained {
                            QiblioCard(onClick = { onOpenAyah(entry.surahNumber, entry.ayahNumber) }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "${state.names[entry.surahNumber] ?: entry.surahNumber.toString()} • ${stringResource(R.string.ayah_number, entry.ayahNumber)}",
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        val date = Instant.ofEpochMilli(entry.updatedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                                        Text(Formatters.mediumDate(context, date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}
