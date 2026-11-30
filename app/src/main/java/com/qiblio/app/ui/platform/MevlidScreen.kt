package com.qiblio.app.ui.platform

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.R
import com.qiblio.app.audio.AudioPlayerController
import com.qiblio.app.audio.PlayerUiState
import com.qiblio.app.data.platform.MevlidSectionDto
import com.qiblio.app.data.platform.PlatformException
import com.qiblio.app.data.platform.PlatformRepository
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.components.SmallCaption
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MevlidUi(
    val loading: Boolean = true,
    val configured: Boolean = true,
    val sections: List<MevlidSectionDto> = emptyList(),
    val premiumActive: Boolean = false,
    val entitled: Boolean = false,
    val error: String? = null,
    val playingId: Int? = null,
)

/**
 * Mevlid-i Şerif (Premium). The server decides what each user may see: locked sections come without
 * text or audio, and audio is streamed through short-lived signed links after the subscription has
 * been verified on the server. Nothing is bundled in the app: recordings and edited texts are only
 * published from the panel once their rights holder and licence are recorded.
 */
@HiltViewModel
class MevlidViewModel @Inject constructor(
    private val platform: PlatformRepository,
    private val player: AudioPlayerController,
) : ViewModel() {
    private val _state = MutableStateFlow(MevlidUi(configured = platform.isConfigured))
    val state: StateFlow<MevlidUi> = _state.asStateFlow()
    val playerState: StateFlow<PlayerUiState> = player.state

    init {
        refresh()
    }

    fun refresh() = viewModelScope.launch {
        if (!platform.isConfigured) {
            _state.update { it.copy(loading = false, configured = false) }
            return@launch
        }
        _state.update { it.copy(loading = true, error = null) }
        val result = platform.mevlid()
        _state.update { s ->
            result.fold(
                onSuccess = { s.copy(loading = false, sections = it.sections, premiumActive = it.premiumActive, entitled = it.entitled) },
                onFailure = { s.copy(loading = false, error = (it as? PlatformException)?.code ?: "network") },
            )
        }
    }

    fun play(section: MevlidSectionDto, artist: String) = viewModelScope.launch {
        _state.update { it.copy(error = null) }
        platform.mevlidStreamUrl(section.id).fold(
            onSuccess = { url ->
                player.playUrls(listOf(Triple("mevlid:${section.id}", url, section.title)), 0, section.performer ?: artist)
                _state.update { it.copy(playingId = section.id) }
            },
            onFailure = { e -> _state.update { it.copy(error = (e as? PlatformException)?.code ?: "network") } },
        )
    }

    fun togglePlayPause() = player.togglePlayPause()
    fun stop() {
        player.stop()
        _state.update { it.copy(playingId = null) }
    }
    fun seekTo(ms: Long) = player.seekTo(ms)
    fun setVolume(v: Float) = player.setVolume(v)
}

@Composable
fun MevlidScreen(onBack: () -> Unit, onOpenPremium: () -> Unit, viewModel: MevlidViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val player by viewModel.playerState.collectAsStateWithLifecycle()
    val artist = stringResource(R.string.mevlid_title)
    PlatformScaffold(stringResource(R.string.mevlid_title), onBack, subtitle = stringResource(R.string.premium_title)) {
        item { InfoBanner(stringResource(R.string.mevlid_intro), icon = Icons.Rounded.MusicNote) }
        when {
            !state.configured -> item { ServerRequiredNotice() }
            state.loading -> item { SmallCaption(stringResource(R.string.loading)) }
            state.error != null -> item {
                InfoBanner(errorText(state.error), tone = BannerTone.WARNING, actionLabel = stringResource(R.string.action_refresh), onAction = { viewModel.refresh() })
            }
            state.sections.isEmpty() -> item { InfoBanner(stringResource(R.string.mevlid_pending_rights)) }
        }
        // The server says why something is locked; the banner follows it (premium, group or "could not check").
        val reasons = state.sections.filter { it.locked }.map { it.lockReason ?: "premium" }.toSet()
        if ("premium" in reasons) item {
            InfoBanner(
                stringResource(R.string.premium_feature_locked),
                tone = BannerTone.WARNING,
                icon = Icons.Rounded.Lock,
                actionLabel = stringResource(R.string.premium_title),
                onAction = onOpenPremium,
            )
        }
        if ("group" in reasons) item {
            InfoBanner(stringResource(R.string.mevlid_locked_group), tone = BannerTone.WARNING, icon = Icons.Rounded.Lock)
        }
        if ("unavailable" in reasons) item {
            InfoBanner(
                stringResource(R.string.mevlid_access_unavailable),
                tone = BannerTone.WARNING,
                actionLabel = stringResource(R.string.action_refresh),
                onAction = { viewModel.refresh() },
            )
        }
        if (state.playingId != null && player.hasMedia) item {
            PlayerPanel(player, onToggle = viewModel::togglePlayPause, onStop = viewModel::stop, onSeek = viewModel::seekTo, onVolume = viewModel::setVolume)
        }
        items(state.sections, key = { it.id }) { section ->
            SectionCard(section, playing = state.playingId == section.id, onPlay = { viewModel.play(section, artist) }, onOpenPremium = onOpenPremium)
        }
    }
}

@Composable
private fun SectionCard(section: MevlidSectionDto, playing: Boolean, onPlay: () -> Unit, onOpenPremium: () -> Unit) {
    var expanded by rememberSaveable(section.id) { mutableStateOf(false) }
    WideCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionTitle(section.title)
                section.performer?.let { SmallCaption(it) }
            }
            if (section.locked && (section.lockReason ?: "premium") == "premium") {
                IconButton(onClick = onOpenPremium) { Icon(Icons.Rounded.Lock, stringResource(R.string.premium_title), tint = LocalQiblioColors.current.gold) }
            } else if (section.locked) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = stringResource(R.string.mevlid_locked_short),
                    tint = LocalQiblioColors.current.gold,
                    modifier = Modifier.padding(12.dp),
                )
            } else if (section.hasAudio) {
                FilledIconButton(onClick = onPlay, enabled = !playing) { Icon(Icons.Rounded.PlayArrow, stringResource(R.string.action_play)) }
            }
        }
        val text = section.text
        if (!section.locked && !text.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = if (expanded) Int.MAX_VALUE else 6,
            )
            TextButton(onClick = { expanded = !expanded }) {
                Text(stringResource(if (expanded) R.string.action_show_less else R.string.action_show_more))
            }
            section.textSource?.let { SmallCaption(stringResource(R.string.mevlid_text_source, it)) }
        }
        Spacer(Modifier.height(4.dp))
        SmallCaption(stringResource(R.string.mevlid_rights, section.rightsHolder, section.license))
        if (section.attribution.isNotBlank()) SmallCaption(section.attribution)
    }
}

@Composable
private fun PlayerPanel(player: PlayerUiState, onToggle: () -> Unit, onStop: () -> Unit, onSeek: (Long) -> Unit, onVolume: (Float) -> Unit) {
    var volume by remember { mutableFloatStateOf(1f) }
    WideCard {
        Text(player.title, style = MaterialTheme.typography.titleSmall)
        val duration = player.durationMs.coerceAtLeast(1L)
        Slider(
            value = (player.positionMs.toFloat() / duration).coerceIn(0f, 1f),
            onValueChange = { onSeek((it * duration).toLong()) },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SmallCaption(formatMs(player.positionMs))
            SmallCaption(formatMs(player.durationMs))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledIconButton(onClick = onToggle) {
                Icon(if (player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (player.isPlaying) R.string.action_pause else R.string.action_play))
            }
            Spacer(Modifier.width(6.dp))
            OutlinedButton(onClick = onStop) { Icon(Icons.Rounded.Stop, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text(stringResource(R.string.action_stop)) }
            Spacer(Modifier.width(12.dp))
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, stringResource(R.string.mevlid_volume), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(value = volume, onValueChange = { volume = it; onVolume(it) }, modifier = Modifier.weight(1f))
        }
        SmallCaption(stringResource(R.string.mevlid_background_note))
    }
}

private fun formatMs(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}
