package com.qiblio.app.data.repository

import android.content.Context
import android.graphics.Typeface
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class FontStatus { NOT_INSTALLED, DOWNLOADING, INSTALLED, FAILED }

/**
 * Optional "Amiri Quran" typeface (SIL Open Font License 1.1, by Khaled Hosny / The Amiri Project),
 * downloaded from CTAN mirrors on request. Without it the system's Noto Naskh Arabic font is used.
 */
@Singleton
class FontRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: OkHttpClient,
) {
    private val file = File(context.filesDir, "fonts/amiri_quran.ttf")
    private val _status = MutableStateFlow(if (isValidFont(file)) FontStatus.INSTALLED else FontStatus.NOT_INSTALLED)
    val status: StateFlow<FontStatus> = _status.asStateFlow()

    @Volatile
    private var cached: Typeface? = null

    fun typeface(): Typeface? {
        val known = cached
        if (known != null) return known
        if (!isValidFont(file)) return null
        return runCatching { Typeface.createFromFile(file) }.getOrNull()?.also { cached = it }
    }

    suspend fun download(): Boolean = withContext(Dispatchers.IO) {
        _status.value = FontStatus.DOWNLOADING
        file.parentFile?.mkdirs()
        for (url in SOURCES) {
            val ok = runCatching {
                client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    if (!response.isSuccessful) return@use false
                    val tmp = File(file.parentFile, "amiri_quran.part")
                    response.body?.byteStream()?.use { input -> tmp.outputStream().use { input.copyTo(it) } } ?: return@use false
                    if (!isValidFont(tmp)) {
                        tmp.delete()
                        return@use false
                    }
                    tmp.copyTo(file, overwrite = true)
                    tmp.delete()
                    true
                }
            }.getOrDefault(false)
            if (ok && typefaceLoads()) {
                _status.value = FontStatus.INSTALLED
                return@withContext true
            }
        }
        file.delete()
        _status.value = FontStatus.FAILED
        false
    }

    fun remove() {
        file.delete()
        cached = null
        _status.value = FontStatus.NOT_INSTALLED
    }

    private fun typefaceLoads(): Boolean {
        cached = null
        return typeface() != null
    }

    /** Checks the TrueType / OpenType signature and a sane size. */
    private fun isValidFont(f: File): Boolean {
        if (!f.exists() || f.length() < 20_000L) return false
        val header = ByteArray(4)
        f.inputStream().use { if (it.read(header) != 4) return false }
        val tag = header.joinToString("") { "%02x".format(it) }
        return tag == "00010000" || tag == "74727565" || tag == "4f54544f"
    }

    companion object {
        private val SOURCES = listOf(
            "https://mirrors.ctan.org/fonts/amiri/AmiriQuran.ttf",
            "https://ftp.nluug.nl/os/Linux/distr/CTAN/fonts/amiri/AmiriQuran.ttf",
        )
    }
}
