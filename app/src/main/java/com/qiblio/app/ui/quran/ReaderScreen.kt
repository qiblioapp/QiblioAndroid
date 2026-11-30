package com.qiblio.app.ui.quran

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qiblio.app.R
import com.qiblio.app.data.repository.AyahView
import com.qiblio.app.data.repository.DownloadState
import com.qiblio.app.data.repository.MarkType
import com.qiblio.app.domain.model.QuranPrefs
import com.qiblio.app.ui.common.copyText
import com.qiblio.app.ui.common.shareText
import com.qiblio.app.ui.components.ArabicText
import com.qiblio.app.ui.components.AyahNumberBadge
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.IslamicPattern
import com.qiblio.app.ui.components.LoadingState
import com.qiblio.app.ui.components.MiniPlayer
import com.qiblio.app.ui.components.QiblioTopBar
import com.qiblio.app.ui.components.SwitchRow
import com.qiblio.app.ui.theme.LocalQiblioColors

private data class ReaderPalette(val background: Color, val card: Color, val text: Color, val muted: Color, val accent: Color)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onStudyAyah: (Int, Int) -> Unit = { _, _ -> },
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val player by viewModel.playerState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    val prefs = state.prefs
    var showTextSheet by remember { mutableStateOf(false) }
    var didInitialScroll by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val palette = if (prefs?.nightMode == true) {
        ReaderPalette(Color(0xFF0A110E), Color(0xFF111B17), Color(0xFFEAE4D3), Color(0xFFB4AE9C), brand.gold)
    } else {
        ReaderPalette(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.primary)
    }

    LaunchedEffect(state.message) {
        if (state.message != null) {
            Toast.makeText(context, R.string.error_audio, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    // Jump to the requested ayah once the content is available.
    LaunchedEffect(state.ayahs.size) {
        if (!didInitialScroll && state.ayahs.isNotEmpty()) {
            if (state.initialAyah > 1) listState.scrollToItem((state.initialAyah - 1).coerceIn(0, state.ayahs.lastIndex) + 1)
            didInitialScroll = true
        }
    }

    // Remember the reading position (last read ayah).
    LaunchedEffect(state.ayahs) {
        snapshotFlow { listState.firstVisibleItemIndex }.collect { index ->
            val ayahIndex = (index - 1).coerceAtLeast(0)
            state.ayahs.getOrNull(ayahIndex)?.let { viewModel.onVisibleAyah(it.number) }
        }
    }

    // Follow the ayah that is being recited.
    LaunchedEffect(player.currentGlobal) {
        val global = player.currentGlobal ?: return@LaunchedEffect
        val index = state.ayahs.indexOfFirst { it.global == global }
        if (index >= 0) {
            val visible = listState.layoutInfo.visibleItemsInfo.map { it.index }
            if ((index + 1) !in visible) listState.animateScrollToItem(index + 1)
        }
    }

    Column(Modifier.fillMaxSize().background(palette.background)) {
        QiblioTopBar(
            title = state.title,
            subtitle = state.surah?.let {
                stringResource(R.string.surah_meta, stringResource(if (it.isMeccan) R.string.meccan else R.string.medinan), it.ayahCount)
            },
            onBack = onBack,
            actions = {
                IconButton(onClick = { viewModel.playFrom(1) }) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.action_play_surah), tint = brand.onHeader)
                }
                when (val d = state.download) {
                    is DownloadState.Running -> Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(progress = { d.done.toFloat() / d.total.coerceAtLeast(1) }, modifier = Modifier.size(22.dp), color = brand.gold, strokeWidth = 2.dp)
                    }
                    else -> IconButton(onClick = viewModel::download, enabled = !state.downloaded) {
                        Icon(
                            if (state.downloaded) Icons.Rounded.DownloadDone else Icons.Rounded.CloudDownload,
                            contentDescription = stringResource(R.string.action_download_surah),
                            tint = brand.onHeader,
                        )
                    }
                }
                IconButton(onClick = { showTextSheet = true }) {
                    Icon(Icons.Rounded.FormatSize, contentDescription = stringResource(R.string.reading_settings), tint = brand.onHeader)
                }
            },
        )
        Box(Modifier.weight(1f)) {
            if (!state.ready || state.loading || prefs == null) {
                LoadingState(message = stringResource(R.string.loading))
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = if (player.hasMedia) 110.dp else 32.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "header") {
                        Constrained(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Column {
                                SurahHeader(state)
                                if (state.translationMissing) {
                                    Spacer(Modifier.height(10.dp))
                                    InfoBanner(stringResource(R.string.translation_downloading), tone = BannerTone.WARNING)
                                }
                                if (state.download is DownloadState.Failed) {
                                    Spacer(Modifier.height(10.dp))
                                    InfoBanner(stringResource(R.string.download_failed), tone = BannerTone.WARNING)
                                }
                            }
                        }
                    }
                    itemsIndexed(state.ayahs, key = { _, a -> a.global }) { _, ayah ->
                        Constrained(Modifier.padding(horizontal = 16.dp)) {
                            AyahItem(
                                ayah = ayah,
                                prefs = prefs,
                                palette = palette,
                                isPlaying = player.currentGlobal == ayah.global,
                                bookmarked = ayah.global in state.bookmarks,
                                favorite = ayah.global in state.favorites,
                                onPlay = { viewModel.playFrom(ayah.number) },
                                onBookmark = { viewModel.toggleMark(ayah, MarkType.BOOKMARK) },
                                onFavorite = { viewModel.toggleMark(ayah, MarkType.FAVORITE) },
                                onCopy = { copyText(context, ayahShareText(ayah, state.title)) },
                                onShare = { shareText(context, ayahShareText(ayah, state.title)) },
                                onStudy = { onStudyAyah(ayah.surah, ayah.number) },
                            )
                        }
                    }
                }
            }
            MiniPlayer(
                state = player,
                onPlayPause = viewModel::togglePlayPause,
                onNext = viewModel::nextTrack,
                onPrevious = viewModel::previousTrack,
                onStop = viewModel::stopPlayback,
                onSpeed = viewModel::cycleSpeed,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
            )
        }
    }

    if (showTextSheet && prefs != null) {
        ModalBottomSheet(onDismissRequest = { showTextSheet = false }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text(stringResource(R.string.reading_settings), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.arabic_font_size), style = MaterialTheme.typography.labelLarge)
                Slider(value = prefs.arabicScale, onValueChange = { viewModel.setArabicScale(it) }, valueRange = 0.7f..2.0f, steps = 12)
                Text(stringResource(R.string.translation_font_size), style = MaterialTheme.typography.labelLarge)
                Slider(value = prefs.translationScale, onValueChange = { viewModel.setTranslationScale(it) }, valueRange = 0.7f..1.8f, steps = 10)
                SwitchRow(stringResource(R.string.show_transliteration), prefs.showTransliteration, { viewModel.setShowTransliteration(it) })
                SwitchRow(stringResource(R.string.show_translation), prefs.showTranslation, { viewModel.setShowTranslation(it) })
                SwitchRow(stringResource(R.string.night_reading_mode), prefs.nightMode, { viewModel.setNightMode(it) })
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.current_reciter, state.reciterName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = {
                    showTextSheet = false
                    onOpenSettings()
                }) { Text(stringResource(R.string.more_quran_settings)) }
            }
        }
    }
}

@Composable
private fun SurahHeader(state: ReaderState) {
    val brand = LocalQiblioColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(brand.heroBrush),
    ) {
        IslamicPattern(Modifier.matchParentSize(), cell = 34.dp)
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            state.surah?.let {
                ArabicText(it.nameArabic, scale = 1.2f, color = brand.gold, textAlign = TextAlign.Center)
                Text(state.title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(it.meaningEn, style = MaterialTheme.typography.bodySmall, color = brand.onHeaderMuted)
            }
            state.basmala?.let {
                Spacer(Modifier.height(12.dp))
                ArabicText(it, scale = 1.0f, color = Color.White, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun AyahItem(
    ayah: AyahView,
    prefs: QuranPrefs,
    palette: ReaderPalette,
    isPlaying: Boolean,
    bookmarked: Boolean,
    favorite: Boolean,
    onPlay: () -> Unit,
    onBookmark: () -> Unit,
    onFavorite: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onStudy: () -> Unit,
) {
    val brand = LocalQiblioColors.current
    val border = if (isPlaying) brand.gold else brand.cardBorder.copy(alpha = if (prefs.nightMode) 0.25f else 1f)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(if (isPlaying) brand.gold.copy(alpha = 0.10f) else palette.card)
            .border(if (isPlaying) 1.5.dp else 1.dp, border, MaterialTheme.shapes.large)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AyahNumberBadge(ayah.number, highlighted = isPlaying)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onPlay) { Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.action_play), tint = palette.accent) }
            IconButton(onClick = onBookmark) {
                Icon(if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, contentDescription = stringResource(R.string.action_bookmark), tint = palette.accent)
            }
            IconButton(onClick = onFavorite) {
                Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = stringResource(R.string.action_favorite), tint = if (favorite) brand.gold else palette.accent)
            }
            IconButton(onClick = onCopy) { Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.action_copy), tint = palette.muted) }
            IconButton(onClick = onStudy) { Icon(Icons.Rounded.School, contentDescription = stringResource(R.string.ayah_study_title), tint = palette.muted) }
            IconButton(onClick = onShare) { Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share), tint = palette.muted) }
        }
        Spacer(Modifier.height(8.dp))
        ArabicText(ayah.arabic, scale = prefs.arabicScale, color = palette.text)
        if (prefs.showTransliteration && ayah.transliteration != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                ayah.transliteration,
                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic, fontSize = (14f * prefs.translationScale).sp, lineHeight = (21f * prefs.translationScale).sp),
                color = palette.muted,
            )
        }
        if (prefs.showTranslation && ayah.translation != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                ayah.translation,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = (16f * prefs.translationScale).sp, lineHeight = (25f * prefs.translationScale).sp),
                color = palette.text,
            )
        }
        if (prefs.showTranslation && ayah.secondary != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                ayah.secondary,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = (14f * prefs.translationScale).sp, lineHeight = (21f * prefs.translationScale).sp),
                color = palette.muted,
            )
        }
    }
}

private fun ayahShareText(ayah: AyahView, surahTitle: String): String = buildString {
    append(ayah.arabic)
    ayah.translation?.let { append("\n\n").append(it) }
    append("\n(").append(surahTitle).append(' ').append(ayah.surah).append(':').append(ayah.number).append(')')
}
