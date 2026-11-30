package com.qiblio.app.data.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Downloads and caches images that editors attached to panel content (e.g. quote backgrounds).
 * Only https URLs are accepted, files larger than [MAX_BYTES] are refused, and the cache lives in the
 * app's cache directory (Android may clear it at any time; it is also trimmed to [MAX_CACHE_BYTES]).
 * The panel only accepts images with a recorded licence that allows commercial in-app use; the credit
 * line is shown with the image. Cards use a small decoded copy ([load]); the shareable JPG uses a
 * larger one ([loadForExport]) so 4K photos keep their detail.
 */
@Singleton
class PanelImageCache @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: OkHttpClient,
) {
    /** Decoded card images, limited by bytes (a 1920×1080 bitmap is ~8 MB). */
    private val memory = object : android.util.LruCache<String, ImageBitmap>(MEMORY_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.asAndroidBitmap().allocationByteCount
    }

    suspend fun load(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://")) return@withContext null
        memory.get(url)?.let { return@withContext it }
        val file = fetch(url) ?: return@withContext null
        val bitmap = decode(file, minShortSide = DISPLAY_MIN_SHORT) ?: return@withContext null
        bitmap.asImageBitmap().also { memory.put(url, it) }
    }

    /**
     * Decodes the photo for the 2160×2700 export: at least [EXPORT_MIN_SHORT] px on the short side when
     * the original allows it. Returns null (the caller falls back to the drawn background) on failure,
     * including low memory.
     */
    suspend fun loadForExport(url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://")) return@withContext null
        val file = fetch(url) ?: return@withContext null
        decode(file, minShortSide = EXPORT_MIN_SHORT)
    }

    private fun fetch(url: String): File? {
        val dir = File(context.cacheDir, "panel_images").apply { mkdirs() }
        val file = File(dir, sha1(url))
        if (file.exists()) {
            file.setLastModified(System.currentTimeMillis())
            return file
        }
        val ok = runCatching {
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                val body = response.body ?: return@use false
                if (!response.isSuccessful || body.contentLength() > MAX_BYTES) return@use false
                val bytes = body.byteStream().use { it.readNBytesCompat(MAX_BYTES + 1) }
                if (bytes.size > MAX_BYTES) return@use false
                val tmp = File(dir, file.name + ".part")
                tmp.writeBytes(bytes)
                tmp.renameTo(file)
            }
        }.getOrDefault(false)
        if (!ok) return null
        prune(dir)
        return file
    }

    private fun decode(file: File, minShortSide: Int): Bitmap? = try {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        val short = minOf(options.outWidth, options.outHeight)
        if (short <= 0) {
            null
        } else {
            var sample = 1
            while (short / (sample * 2) >= minShortSide) sample *= 2
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    } catch (_: OutOfMemoryError) {
        null
    }

    /** Keeps the photo cache under [MAX_CACHE_BYTES] by deleting the least recently used files. */
    private fun prune(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".part") }?.sortedByDescending { it.lastModified() } ?: return
        var total = 0L
        files.forEach { f ->
            total += f.length()
            if (total > MAX_CACHE_BYTES) f.delete()
        }
    }

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (total <= limit) {
            val n = read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            total += n
        }
        return out.toByteArray()
    }

    private fun sha1(text: String): String =
        MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    companion object {
        /** 4K JPEGs are typically 2–10 MB. */
        const val MAX_BYTES = 12 * 1024 * 1024
        private const val MAX_CACHE_BYTES = 80L * 1024 * 1024
        private const val MEMORY_BYTES = 24 * 1024 * 1024
        /** Home cards are about 300×250 dp, i.e. ~750 px high on a 3× screen. */
        private const val DISPLAY_MIN_SHORT = 720
        private const val EXPORT_MIN_SHORT = 1600
    }
}
