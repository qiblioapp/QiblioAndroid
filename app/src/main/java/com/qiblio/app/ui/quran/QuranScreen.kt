package com.qiblio.app.ui.quran

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qiblio.app.R
import com.qiblio.app.data.repository.AyahView
import com.qiblio.app.data.repository.QuranSyncState
import com.qiblio.app.data.repository.Surah
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.ui.common.surahDisplayName
import com.qiblio.app.ui.components.ArabicText
import com.qiblio.app.ui.components.AyahNumberBadge
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.EmptyState
import com.qiblio.app.ui.components.ErrorState
import com.qiblio.app.ui.components.LoadingState
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.QiblioTopBar
import com.qiblio.app.ui.components.SettingRow
import com.qiblio.app.ui.components.SegmentedTabs
import com.qiblio.app.ui.theme.LocalQiblioColors

@Composable
fun QuranScreen(
    onOpenSurah: (Int, Int) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: QuranViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(
            title = stringResource(R.string.quran_title),
            subtitle = stringResource(R.string.quran_subtitle),
            actions = {
                IconButton(onClick = onOpenSearch) { Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.search_ayah), tint = LocalQiblioColors.current.onHeader) }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Tune, contentDescription = stringResource(R.string.settings_quran), tint = LocalQiblioColors.current.onHeader) }
            },
        )
        // Quran settings live at the top of the Quran tab (moved from Profile); every option is unchanged.
        Constrained(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            SettingRow(
                stringResource(R.string.settings_quran),
                subtitle = stringResource(R.string.quran_settings_subtitle),
                icon = Icons.Rounded.Tune,
                onClick = onOpenSettings,
            )
        }
        if (!state.ready) {
            QuranNotReady(state.sync, onRetry = viewModel::retry)
        } else {
            Constrained(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                SegmentedTabs(
                    options = listOf(stringResource(R.string.tab_surahs), stringResource(R.string.tab_bookmarks), stringResource(R.string.tab_favorites)),
                    selected = tab,
                    onSelect = { tab = it },
                )
            }
            when (tab) {
                0 -> SurahList(state.surahs, state.query, state.language, viewModel::setQuery, onOpenSurah)
                1 -> MarkedList(state.bookmarks, state.surahNames, Icons.Rounded.Bookmark, R.string.empty_bookmarks, onOpenSurah)
                else -> MarkedList(state.favorites, state.surahNames, Icons.Rounded.Favorite, R.string.empty_favorites, onOpenSurah)
            }
        }
    }
}

@Composable
private fun QuranNotReady(sync: QuranSyncState, onRetry: () -> Unit) {
    when (sync) {
        is QuranSyncState.Failed -> ErrorState(stringResource(R.string.quran_download_failed), onRetry)
        is QuranSyncState.Running -> Column {
            LoadingState(
                message = stringResource(R.string.quran_download_progress, sync.step, sync.totalSteps),
                progress = (sync.step - 1).coerceAtLeast(0).toFloat() / sync.totalSteps,
            )
            Text(
                stringResource(R.string.quran_source_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
        }
        else -> LoadingState(message = stringResource(R.string.quran_download_waiting))
    }
}

@Composable
private fun SurahList(
    surahs: List<Surah>,
    query: String,
    language: AppLanguage,
    onQuery: (String) -> Unit,
    onOpen: (Int, Int) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Constrained(Modifier.padding(horizontal = 16.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQuery,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text(stringResource(R.string.search_surah)) },
                    shape = MaterialTheme.shapes.large,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        if (surahs.isEmpty()) {
            item { EmptyState(stringResource(R.string.no_results), stringResource(R.string.no_results_message), Icons.Rounded.Search) }
        }
        items(surahs, key = { it.number }) { surah ->
            Constrained(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                SurahRow(surah, language) { onOpen(surah.number, 0) }
            }
        }
    }
}

@Composable
private fun SurahRow(surah: Surah, language: AppLanguage, onClick: () -> Unit) {
    QiblioCard(onClick = onClick, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AyahNumberBadge(surah.number, size = 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(surahDisplayName(surah, language), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(
                        R.string.surah_meta,
                        stringResource(if (surah.isMeccan) R.string.meccan else R.string.medinan),
                        surah.ayahCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                surah.nameArabic,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = com.qiblio.app.ui.theme.LocalArabicFontFamily.current),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun MarkedList(
    ayahs: List<AyahView>,
    names: Map<Int, String>,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    emptyText: Int,
    onOpen: (Int, Int) -> Unit,
) {
    if (ayahs.isEmpty()) {
        EmptyState(stringResource(R.string.nothing_here), stringResource(emptyText), icon)
        return
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(ayahs, key = { it.global }) { ayah ->
            Constrained(Modifier.padding(horizontal = 16.dp)) {
                QiblioCard(onClick = { onOpen(ayah.surah, ayah.number) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "${names[ayah.surah] ?: stringResource(R.string.surah_number_label, ayah.surah)} ${ayah.surah}:${ayah.number}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    ArabicText(ayah.arabic, scale = 0.85f)
                    ayah.translation?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
