package com.qiblio.app.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.qiblio.app.data.repository.AyahAudio
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

data class PlayerUiState(
    val isConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val hasMedia: Boolean = false,
    val currentGlobal: Int? = null,
    val title: String = "",
    val subtitle: String = "",
    val speed: Float = 1f,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val errorMessage: String? = null,
)

/** UI-side controller of [PlaybackService]. All MediaController calls run on the main thread. */
@Singleton
class AudioPlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutex = Mutex()
    private var controller: MediaController? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            refresh(player)
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update { it.copy(errorMessage = error.errorCodeName) }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _state.update { it.copy(speed = playbackParameters.speed) }
        }
    }

    private suspend fun obtain(): MediaController = mutex.withLock {
        val existing = controller
        if (existing != null && existing.isConnected) {
            existing
        } else {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val created = MediaController.Builder(context, token).buildAsync().await()
            created.addListener(listener)
            controller = created
            _state.update { it.copy(isConnected = true) }
            refresh(created)
            created
        }
    }

    /** Plays a list of ayahs starting at [startIndex]. */
    fun play(items: List<AyahAudio>, startIndex: Int, titleOf: (AyahAudio) -> String, artist: String, speed: Float) {
        if (items.isEmpty()) return
        scope.launch {
            val c = runCatching { obtain() }.getOrElse { e ->
                _state.update { it.copy(errorMessage = e.message) }
                return@launch
            }
            val mediaItems = items.map { a ->
                MediaItem.Builder()
                    .setMediaId("ayah:${a.global}")
                    .setUri(a.uri)
                    .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(a.uri)).build())
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(titleOf(a))
                            .setArtist(artist)
                            .build(),
                    )
                    .build()
            }
            _state.update { it.copy(errorMessage = null) }
            c.setMediaItems(mediaItems, startIndex.coerceIn(0, mediaItems.lastIndex), 0L)
            c.setPlaybackSpeed(speed)
            c.prepare()
            c.play()
        }
    }

    /** Plays generic audio items (e.g. Mevlid sections): (id, uri, title). Uses the same background service. */
    fun playUrls(items: List<Triple<String, String, String>>, startIndex: Int, artist: String) {
        if (items.isEmpty()) return
        scope.launch {
            val c = runCatching { obtain() }.getOrElse { e ->
                _state.update { it.copy(errorMessage = e.message) }
                return@launch
            }
            val mediaItems = items.map { (id, uri, title) ->
                MediaItem.Builder()
                    .setMediaId(id)
                    .setUri(uri)
                    .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(uri)).build())
                    .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).build())
                    .build()
            }
            _state.update { it.copy(errorMessage = null) }
            c.setMediaItems(mediaItems, startIndex.coerceIn(0, mediaItems.lastIndex), 0L)
            c.setPlaybackSpeed(1f)
            c.prepare()
            c.play()
        }
    }

    fun seekTo(positionMs: Long) {
        scope.launch { runCatching { obtain().seekTo(positionMs.coerceAtLeast(0L)) } }
    }

    /** Player volume 0..1 (independent of the system media volume). */
    fun setVolume(volume: Float) {
        scope.launch { runCatching { obtain().volume = volume.coerceIn(0f, 1f) } }
    }

    fun togglePlayPause() {
        scope.launch {
            val c = controller ?: return@launch
            if (c.isPlaying) c.pause() else {
                if (c.playbackState == Player.STATE_ENDED) c.seekTo(0, 0L)
                c.play()
            }
        }
    }

    fun next() {
        scope.launch { controller?.takeIf { it.hasNextMediaItem() }?.seekToNextMediaItem() }
    }

    fun previous() {
        scope.launch { controller?.takeIf { it.hasPreviousMediaItem() }?.seekToPreviousMediaItem() }
    }

    fun setSpeed(speed: Float) {
        scope.launch { controller?.setPlaybackSpeed(speed) }
        _state.update { it.copy(speed = speed) }
    }

    fun stop() {
        scope.launch {
            controller?.run {
                stop()
                clearMediaItems()
            }
        }
    }

    fun clearError() = _state.update { it.copy(errorMessage = null) }

    private fun refresh(player: Player) {
        val mediaId = player.currentMediaItem?.mediaId
        val global = mediaId?.removePrefix("ayah:")?.toIntOrNull()
        val metadata = player.mediaMetadata
        _state.update {
            it.copy(
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                hasMedia = player.mediaItemCount > 0,
                currentGlobal = global,
                title = metadata.title?.toString().orEmpty(),
                subtitle = metadata.artist?.toString().orEmpty(),
                speed = player.playbackParameters.speed,
                hasNext = player.hasNextMediaItem(),
                hasPrevious = player.hasPreviousMediaItem(),
                positionMs = player.currentPosition.coerceAtLeast(0),
                durationMs = player.duration.coerceAtLeast(0),
            )
        }
        if (player.isPlaying) startProgress(player) else progressJob?.cancel()
    }

    private fun startProgress(player: Player) {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive && player.isPlaying) {
                _state.update { it.copy(positionMs = player.currentPosition.coerceAtLeast(0), durationMs = player.duration.coerceAtLeast(0)) }
                delay(500)
            }
        }
    }
}
