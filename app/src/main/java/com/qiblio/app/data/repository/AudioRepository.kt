package com.qiblio.app.data.repository

import android.content.Context
import com.qiblio.app.data.local.db.AudioDao
import com.qiblio.app.data.local.db.AudioDownloadEntity
import com.qiblio.app.data.local.db.AudioUrlEntity
import com.qiblio.app.data.remote.AlQuranApi
import com.qiblio.app.di.ApplicationScope
import com.qiblio.app.domain.quran.QuranMeta
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** One playable ayah: local file if downloaded, otherwise the CDN URL (streamed and cached). */
data class AyahAudio(val global: Int, val surah: Int, val ayah: Int, val uri: String, val isLocal: Boolean)

sealed interface DownloadState {
    data class Running(val done: Int, val total: Int) : DownloadState
    data class Failed(val message: String?) : DownloadState
}

/**
 * Recitation audio. Exact file URLs come from the AlQuran.cloud API for the chosen reciter; files
 * are served by the Islamic Network CDN (EveryAyah sources). Downloads are stored in the app's
 * private storage so they can be played offline.
 */
@Singleton
class AudioRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: AlQuranApi,
    private val dao: AudioDao,
    private val client: OkHttpClient,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _downloads = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, DownloadState>> = _downloads.asStateFlow()
    private val jobs = ConcurrentHashMap<String, Job>()

    val completedDownloads: Flow<List<AudioDownloadEntity>> = dao.observeDownloads()

    fun key(reciter: String, surah: Int) = "$reciter#$surah"

    private fun audioDir(reciter: String) = File(context.filesDir, "audio/$reciter")

    fun localFile(reciter: String, global: Int) = File(audioDir(reciter), "$global.mp3")

    /** URLs for every ayah of a surah, cached in the database after the first request. */
    suspend fun urls(reciter: String, surah: Int): List<AudioUrlEntity> = withContext(Dispatchers.IO) {
        val cached = dao.urls(reciter, surah)
        if (cached.size == QuranMeta.ayahCount(surah)) return@withContext cached
        val response = api.surah(surah, reciter)
        val rows = response.data.ayahs.mapNotNull { a ->
            val url = a.audio ?: a.audioSecondary?.firstOrNull() ?: return@mapNotNull null
            AudioUrlEntity(reciter, a.number, surah, url)
        }
        if (rows.isNotEmpty()) dao.insertUrls(rows)
        rows
    }

    /** Builds the playlist for a surah (from [fromAyah]) using local files where available. */
    suspend fun playlist(reciter: String, surah: Int, fromAyah: Int = 1, toAyah: Int? = null): List<AyahAudio> {
        val downloaded = dao.download(reciter, surah) != null
        val last = toAyah ?: QuranMeta.ayahCount(surah)
        val result = mutableListOf<AyahAudio>()
        val urls = try {
            urls(reciter, surah)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            if (!downloaded) throw e
            emptyList()
        }
        val urlByGlobal = urls.associateBy { it.globalNumber }
        for (ayah in fromAyah..last) {
            val global = QuranMeta.globalNumber(surah, ayah)
            val file = localFile(reciter, global)
            if (file.exists() && file.length() > 0) {
                result += AyahAudio(global, surah, ayah, android.net.Uri.fromFile(file).toString(), isLocal = true)
            } else {
                val url = urlByGlobal[global]?.url ?: continue
                result += AyahAudio(global, surah, ayah, url, isLocal = false)
            }
        }
        return result
    }

    fun isDownloading(reciter: String, surah: Int) = jobs[key(reciter, surah)]?.isActive == true

    /** Downloads all ayah files of a surah for offline listening. */
    fun download(reciter: String, surah: Int) {
        val k = key(reciter, surah)
        if (jobs[k]?.isActive == true) return
        jobs[k] = scope.launch(Dispatchers.IO) {
            try {
                val urls = urls(reciter, surah)
                val total = urls.size
                var bytes = 0L
                _downloads.update { it + (k to DownloadState.Running(0, total)) }
                audioDir(reciter).mkdirs()
                urls.forEachIndexed { index, row ->
                    if (!isActive) return@launch
                    val target = localFile(reciter, row.globalNumber)
                    if (!target.exists() || target.length() == 0L) {
                        bytes += fetch(row.url, target)
                    } else {
                        bytes += target.length()
                    }
                    _downloads.update { it + (k to DownloadState.Running(index + 1, total)) }
                }
                dao.insertDownload(AudioDownloadEntity(reciter, surah, total, bytes, System.currentTimeMillis()))
                _downloads.update { it - k }
            } catch (ce: CancellationException) {
                _downloads.update { it - k }
                throw ce
            } catch (e: Exception) {
                _downloads.update { it + (k to DownloadState.Failed(e.message)) }
            } finally {
                jobs.remove(k)
            }
        }
    }

    fun cancel(reciter: String, surah: Int) {
        jobs.remove(key(reciter, surah))?.cancel()
        _downloads.update { it - key(reciter, surah) }
    }

    suspend fun delete(reciter: String, surah: Int) = withContext(Dispatchers.IO) {
        cancel(reciter, surah)
        for (ayah in 1..QuranMeta.ayahCount(surah)) {
            localFile(reciter, QuranMeta.globalNumber(surah, ayah)).delete()
        }
        dao.deleteDownload(reciter, surah)
    }

    fun usedBytes(): Long = File(context.filesDir, "audio").walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private fun fetch(url: String, target: File): Long {
        val request = Request.Builder().url(url).build()
        val tmp = File(target.parentFile, target.name + ".part")
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty body")
            body.byteStream().use { input -> tmp.outputStream().use { output -> input.copyTo(output) } }
        }
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        return target.length()
    }
}
