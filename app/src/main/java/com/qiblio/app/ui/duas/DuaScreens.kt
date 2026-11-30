package com.qiblio.app.ui.duas

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qiblio.app.R
import com.qiblio.app.audio.PlayerUiState
import com.qiblio.app.data.repository.DuaView
import com.qiblio.app.data.repository.HadithView
import com.qiblio.app.domain.model.DuaGroup
import com.qiblio.app.domain.model.DuaOccasion
import com.qiblio.app.domain.model.HadithSource
import com.qiblio.app.ui.common.copyText
import com.qiblio.app.ui.common.labelRes
import com.qiblio.app.ui.common.shareText
import com.qiblio.app.ui.components.ArabicText
import com.qiblio.app.ui.components.AyahNumberBadge
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.EmptyState
import com.qiblio.app.ui.components.ErrorState
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.LoadingState
import com.qiblio.app.ui.components.MiniPlayer
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.QiblioTopBar
import com.qiblio.app.ui.components.SegmentedTabs
import com.qiblio.app.ui.home.HadithSourceLines
import com.qiblio.app.ui.home.ayahEndMark
import com.qiblio.app.ui.home.hadithReference
import com.qiblio.app.ui.home.referenceLabel
import com.qiblio.app.ui.theme.LocalQiblioColors

@Composable
fun DuasScreen(
    onOpenDua: (String) -> Unit,
    onOpenTesbih: (String?) -> Unit,
    viewModel: DuasViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val groups = listOf(DuaGroup.QURAN, DuaGroup.SUNNAH, DuaGroup.DHIKR)

    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.duas_title), subtitle = stringResource(R.string.duas_subtitle))
        Constrained(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            SegmentedTabs(
                options = listOf(
                    stringResource(R.string.tab_quran_duas),
                    stringResource(R.string.tab_sunnah_duas),
                    stringResource(R.string.tab_dhikr),
                    stringResource(R.string.tab_favorites),
                ),
                selected = tab,
                onSelect = { tab = it },
            )
        }
        val items: List<DuaView> = if (tab < 3) {
            state.views[groups[tab]].orEmpty()
        } else {
            state.views.values.flatten().filter { it.dua.id in state.favorites }
        }
        if (state.loading) {
            LoadingState()
        } else if (items.isEmpty()) {
            EmptyState(stringResource(R.string.nothing_here), stringResource(R.string.empty_favorite_duas), Icons.Rounded.FavoriteBorder)
        } else {
            DuaList(tab, items, state, onOpenDua, onOpenTesbih, viewModel::toggleFavorite)
        }
    }
}

@Composable
private fun DuaList(
    tab: Int,
    items: List<DuaView>,
    state: DuasState,
    onOpenDua: (String) -> Unit,
    onOpenTesbih: (String?) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (tab == 2) {
            item {
                Constrained(Modifier.padding(horizontal = 16.dp)) {
                    QiblioCard(onClick = { onOpenTesbih(null) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = LocalQiblioColors.current.gold)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.tesbih_title), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(R.string.tesbih_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        items(items, key = { it.dua.id }) { view ->
            Constrained(Modifier.padding(horizontal = 16.dp)) {
                DuaListCard(
                    view = view,
                    names = state.surahNames,
                    favorite = view.dua.id in state.favorites,
                    onClick = { onOpenDua(view.dua.id) },
                    onFavorite = { onToggleFavorite(view.dua.id) },
                )
            }
        }
    }
}

@Composable
private fun DuaListCard(view: DuaView, names: Map<Int, String>, favorite: Boolean, onClick: () -> Unit, onFavorite: () -> Unit) {
    QiblioCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(duaTitle(view, names), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                if (view.dua.occasion != DuaOccasion.ANY) {
                    Text(stringResource(view.dua.occasion.labelRes()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(R.string.action_favorite),
                    tint = if (favorite) LocalQiblioColors.current.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!view.textAvailable) {
            Text(stringResource(R.string.daily_waiting_quran), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@QiblioCard
        }
        val arabic = view.arabic ?: view.ayahs.joinToString(" ") { it.arabic }
        ArabicText(arabic, scale = 0.85f, modifier = Modifier.padding(vertical = 4.dp))
        view.meaning?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Title of a supplication: verse reference for Quranic items, source for hadith items. */
@Composable
fun duaTitle(view: DuaView, names: Map<Int, String>): String {
    val refs = view.dua.quran
    val hadith = view.dua.hadith
    return when {
        view.dua.arabic == null && refs.isNotEmpty() && hadith == null -> refs.map { referenceLabel(it, names) }.joinToString(" • ")
        hadith != null -> hadithSourceLabel(hadith)
        else -> refs.map { referenceLabel(it, names) }.joinToString(" • ")
    }
}

@Composable
fun hadithSourceLabel(source: HadithSource): String =
    stringResource(source.collection.labelRes()) + " · " + stringResource(R.string.hadith_number, source.number)

@Composable
fun DuaDetailScreen(
    onBack: () -> Unit,
    onOpenHadith: (String, Int) -> Unit,
    onOpenTesbih: (String?) -> Unit,
    viewModel: DuaDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val player by viewModel.playerState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val brand = LocalQiblioColors.current

    LaunchedEffect(state.message) {
        if (state.message != null) {
            Toast.makeText(context, R.string.error_audio, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    Column(Modifier.fillMaxSize()) {
        val view = state.view
        QiblioTopBar(
            title = view?.let { duaTitle(it, state.surahNames) } ?: stringResource(R.string.duas_title),
            onBack = onBack,
            actions = {
                IconButton(onClick = viewModel::toggleFavorite) {
                    Icon(
                        if (state.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = stringResource(R.string.action_favorite),
                        tint = if (state.favorite) brand.gold else brand.onHeader,
                    )
                }
            },
        )
        if (view == null) {
            LoadingState()
        } else {
            DuaDetailBody(view, state, player, onOpenHadith, onOpenTesbih, viewModel)
        }
    }
}

@Composable
private fun ColumnScope.DuaDetailBody(
    view: DuaView,
    state: DuaDetailState,
    player: PlayerUiState,
    onOpenHadith: (String, Int) -> Unit,
    onOpenTesbih: (String?) -> Unit,
    viewModel: DuaDetailViewModel,
) {
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    Box(Modifier.weight(1f)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(bottom = if (player.hasMedia) 96.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!view.textAvailable) {
                InfoBanner(stringResource(R.string.daily_waiting_quran), tone = BannerTone.WARNING)
            }
            QiblioCard {
                if (view.dua.occasion != DuaOccasion.ANY) {
                    Text(stringResource(view.dua.occasion.labelRes()), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                }
                if (view.arabic != null) {
                    ArabicText(view.arabic, scale = 1.05f)
                } else {
                    view.ayahs.forEach { ayah ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AyahNumberBadge(ayah.number, size = 32.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${state.surahNames[ayah.surah] ?: ""} ${ayah.surah}:${ayah.number}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        ArabicText(ayah.arabic + " " + ayahEndMark(ayah.number), scale = 1.05f)
                        Spacer(Modifier.height(8.dp))
                    }
                }
                view.dua.repeatCount?.let {
                    Text(stringResource(R.string.repeat_times, it), style = MaterialTheme.typography.labelLarge, color = brand.gold)
                }
                view.transliteration?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.transliteration), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(it, style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic))
                }
                view.meaning?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.meaning), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (view.meaningIsFallback) {
                        InfoBanner(stringResource(R.string.translation_fallback_notice), tone = BannerTone.WARNING, modifier = Modifier.padding(vertical = 6.dp))
                    }
                    Text(it, style = MaterialTheme.typography.bodyLarge)
                }
                HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (view.dua.quran.isNotEmpty() && view.textAvailable) {
                        Button(onClick = viewModel::play) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.action_listen))
                        }
                    }
                    state.presetId?.let { preset ->
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { onOpenTesbih(preset) }) { Text(stringResource(R.string.count_with_tesbih)) }
                    }
                    Spacer(Modifier.weight(1f))
                    val share = duaShareText(view)
                    IconButton(onClick = { copyText(context, share) }) { Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.action_copy)) }
                    IconButton(onClick = { shareText(context, share) }) { Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share)) }
                }
            }
            SourceCard(
                view = view,
                names = state.surahNames,
                source = state.source,
                loading = state.sourceLoading,
                failed = state.sourceFailed,
                onLoad = viewModel::loadSource,
                onOpenHadith = onOpenHadith,
            )
            if (view.dua.hadith == null && view.dua.arabic == null) {
                InfoBanner(stringResource(R.string.audio_source_note))
            }
        }
        MiniPlayer(
            state = player,
            onPlayPause = viewModel::togglePlayPause,
            onNext = viewModel::nextTrack,
            onPrevious = viewModel::previousTrack,
            onStop = viewModel::stopPlayback,
            onSpeed = {},
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun SourceCard(
    view: DuaView,
    names: Map<Int, String>,
    source: HadithView?,
    loading: Boolean,
    failed: Boolean,
    onLoad: () -> Unit,
    onOpenHadith: (String, Int) -> Unit,
) {
    QiblioCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.source), style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        val refs = view.dua.quran
        if (refs.isNotEmpty()) {
            Text(
                stringResource(R.string.source_quran, refs.map { referenceLabel(it, names) }.joinToString(", ")),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(stringResource(R.string.quran_text_attribution), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val hadith = view.dua.hadith ?: return@QiblioCard
        Spacer(Modifier.height(8.dp))
        Text(hadithSourceLabel(hadith), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        val grade = stringResource(hadith.grade.labelRes()) + if (hadith.graders.isNotBlank()) " (${hadith.graders})" else ""
        Text(stringResource(R.string.hadith_grade_label, grade), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        when {
            loading -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            source != null -> {
                source.arabic?.let { ArabicText(it, scale = 0.75f) }
                if (source.translationIsFallback) {
                    InfoBanner(stringResource(R.string.translation_fallback_notice), tone = BannerTone.WARNING, modifier = Modifier.padding(vertical = 6.dp))
                }
                source.translation?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 10, overflow = TextOverflow.Ellipsis) }
                OutlinedButton(onClick = { onOpenHadith(hadith.collection.apiKey, hadith.number) }) { Text(stringResource(R.string.action_read_all)) }
            }
            else -> {
                if (failed) Text(stringResource(R.string.source_load_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = onLoad) {
                    Icon(Icons.Rounded.FormatQuote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.show_source_hadith))
                }
            }
        }
    }
}

private fun duaShareText(view: DuaView): String = buildString {
    append(view.arabic ?: view.ayahs.joinToString(" ") { it.arabic })
    view.transliteration?.let { append("\n\n").append(it) }
    view.meaning?.let { append("\n\n").append(it) }
}

@Composable
fun HadithDetailScreen(onBack: () -> Unit, viewModel: HadithDetailViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        val view = state.view
        QiblioTopBar(title = view?.let { hadithReference(it) } ?: stringResource(R.string.hadith_title), onBack = onBack)
        when {
            state.loading -> LoadingState()
            view == null -> ErrorState(stringResource(R.string.source_load_failed), onRetry = viewModel::load)
            else -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                view.arabic?.let {
                    QiblioCard {
                        Text(stringResource(R.string.arabic_original), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        ArabicText(it, scale = 0.9f)
                    }
                }
                view.translation?.let {
                    QiblioCard {
                        Text(stringResource(R.string.translation), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (view.translationIsFallback) {
                            InfoBanner(stringResource(R.string.translation_fallback_notice), tone = BannerTone.WARNING, modifier = Modifier.padding(vertical = 6.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(it, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                view.turkish?.let {
                    QiblioCard {
                        Text(stringResource(R.string.turkish_translation), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Text(it, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                QiblioCard {
                    HadithSourceLines(view)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.hadith_source_attribution), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row {
                        Spacer(Modifier.weight(1f))
                        val share = listOfNotNull(view.arabic, view.translation).joinToString("\n\n")
                        IconButton(onClick = { copyText(context, share) }) { Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.action_copy)) }
                        IconButton(onClick = { shareText(context, share) }) { Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share)) }
                    }
                }
            }
        }
    }
}
