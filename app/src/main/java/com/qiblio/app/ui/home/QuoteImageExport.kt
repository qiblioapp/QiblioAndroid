package com.qiblio.app.ui.home

import android.Manifest
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristic
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.R
import com.qiblio.app.data.catalog.QuoteArt
import com.qiblio.app.data.platform.PanelImageCache
import com.qiblio.app.data.repository.FontRepository
import com.qiblio.app.domain.share.Box as SpecBox
import com.qiblio.app.domain.share.QuoteImageSpec
import com.qiblio.app.domain.share.QuoteTemplate
import com.qiblio.app.ui.common.shareText
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

// ---------------------------------------------------------------------------------------------- content

/** Everything printed on the image; the labels are resolved in the UI language by the dialog. */
data class QuoteImageContent(
    val key: String,
    val text: String,
    val arabic: String?,
    val reference: String,
    /** "Meal: …" for verses or the source work of a panel quote. */
    val attribution: String?,
    /** "Kur'an-ı Kerim", "Hadis-i Şerif" or "Âlim Sözü". */
    val kindLabel: String?,
    val art: QuoteArt,
    /** "Fotoğraf: author · licence" — only when a photo is used. */
    val photoCredit: String?,
    /** "Arapça metin: Tanzil.net" when the verified Tanzil text is shown. */
    val arabicSource: String?,
)

sealed interface QuoteRender {
    data class Ready(val bitmap: Bitmap) : QuoteRender
    /** The text does not fit without cutting it; verses are never shortened, so the image is not made. */
    data object TooLong : QuoteRender
}

// ---------------------------------------------------------------------------------------------- renderer

/**
 * Draws the 2160 × 2700 JPG: licensed photo (centre-cropped) or the original drawn background, a scrim,
 * one of four templates, the text and the app's original logo (`ic_qiblio_mark` + "Qıblio") burned in
 * at about 30 % opacity in the top-right corner — always the same position and ratio ([QuoteImageSpec]).
 */
object QuoteImageRenderer {
    const val WORD_MARK = "Qıblio"

    private const val GOLD = 0xFFD8B655.toInt()
    private const val GOLD_SOFT = 0xFFE5C870.toInt()
    private const val CREAM = 0xFFF6E7B0.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val SHADOW = 0x99000000.toInt()

    private val SCALES = floatArrayOf(1f, 0.92f, 0.85f, 0.78f, 0.72f, 0.66f, 0.6f, 0.55f, 0.5f)

    fun render(context: Context, content: QuoteImageContent, photo: Bitmap?, arabicTypeface: Typeface?): QuoteRender {
        val w = QuoteImageSpec.WIDTH
        val h = QuoteImageSpec.HEIGHT
        val template = QuoteImageSpec.templateFor(content.key)
        val box = QuoteImageSpec.textBox(template, w, h)
        val blocks = fit(content, template, box, w, arabicTypeface) ?: return QuoteRender.TooLong

        val image = ImageBitmap(w, h, ImageBitmapConfig.Argb8888)
        val bitmap = image.asAndroidBitmap()
        val canvas = android.graphics.Canvas(bitmap)
        if (photo != null) {
            drawPhoto(canvas, photo, w, h)
        } else {
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(image), Size(w.toFloat(), h.toFloat())) {
                drawQuoteArt(content.art)
            }
        }
        drawScrim(canvas, template, w, h)
        drawFrame(canvas, template, w, h)
        drawBlocks(canvas, blocks, template, box, w)
        drawWatermark(context, canvas, w)
        return QuoteRender.Ready(bitmap)
    }

    // ------------------------------------------------------------------ text fitting

    private class Block(val layout: StaticLayout, val gapAfter: Float, val dividerAfter: Boolean = false)

    private fun fit(c: QuoteImageContent, t: QuoteTemplate, box: SpecBox, w: Int, arabicTf: Typeface?): List<Block>? {
        val withArabic = !c.arabic.isNullOrBlank()
        for (includeArabic in if (withArabic) listOf(true, false) else listOf(false)) {
            for (scale in SCALES) {
                val blocks = blocks(c, t, box, w, scale, includeArabic, arabicTf)
                if (height(blocks, w) <= box.height) return blocks
            }
        }
        return null
    }

    private fun height(blocks: List<Block>, w: Int): Float =
        blocks.sumOf { (it.layout.height + it.gapAfter + if (it.dividerAfter) dividerHeight(w) else 0f).toDouble() }.toFloat()

    private fun dividerHeight(w: Int) = w * 0.05f

    private fun blocks(c: QuoteImageContent, t: QuoteTemplate, box: SpecBox, w: Int, scale: Float, includeArabic: Boolean, arabicTf: Typeface?): List<Block> {
        val width = box.width.roundToInt()
        val start = t == QuoteTemplate.LOWER_LEFT
        val ltrAlign = if (start) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
        val out = mutableListOf<Block>()
        c.kindLabel?.let {
            out += Block(layout(it, paint(w * 0.026f * max(scale, 0.8f), GOLD, Typeface.create("sans-serif-medium", Typeface.NORMAL), 0.1f), width, ltrAlign, 1.1f), w * 0.025f)
        }
        if (includeArabic && !c.arabic.isNullOrBlank()) {
            val arabic = c.arabic.trim()
            // In an RTL paragraph ALIGN_OPPOSITE is the left edge (matches the lower-left template).
            val align = if (start) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_CENTER
            out += Block(
                layout(arabic, paint(QuoteImageSpec.arabicTextSize(arabic.length, w) * scale, CREAM, arabicTf ?: Typeface.DEFAULT), width, align, 1.5f, TextDirectionHeuristics.RTL),
                w * 0.012f, dividerAfter = true,
            )
        }
        val meaning = "“" + c.text.trim() + "”"
        out += Block(layout(meaning, paint(QuoteImageSpec.meaningTextSize(c.text.length, w) * scale, WHITE, Typeface.create(Typeface.SERIF, Typeface.NORMAL)), width, ltrAlign, 1.28f), w * 0.034f)
        out += Block(layout(c.reference, paint(w * 0.034f * max(scale, 0.75f), GOLD_SOFT, Typeface.create("sans-serif-medium", Typeface.BOLD)), width, ltrAlign, 1.15f), w * 0.008f)
        listOfNotNull(c.attribution, c.photoCredit, c.arabicSource).forEach { line ->
            out += Block(layout(line, paint(w * 0.022f * max(scale, 0.8f), 0xD9FFFFFF.toInt(), Typeface.create("sans-serif", Typeface.NORMAL)), width, ltrAlign, 1.15f), w * 0.005f)
        }
        return out
    }

    private fun paint(size: Float, color: Int, typeface: Typeface, spacing: Float = 0f) = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textSize = size
        this.color = color
        this.typeface = typeface
        letterSpacing = spacing
        setShadowLayer(size * 0.12f, 0f, size * 0.04f, SHADOW)
    }

    private fun layout(
        text: CharSequence,
        paint: TextPaint,
        width: Int,
        align: Layout.Alignment,
        spacing: Float,
        direction: TextDirectionHeuristic = TextDirectionHeuristics.FIRSTSTRONG_LTR,
    ): StaticLayout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(align)
        .setTextDirection(direction)
        .setLineSpacing(0f, spacing)
        .setIncludePad(true)
        .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
        .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
        .build()

    // ------------------------------------------------------------------ drawing

    private fun drawPhoto(canvas: android.graphics.Canvas, photo: Bitmap, w: Int, h: Int) {
        val scale = max(w.toFloat() / photo.width, h.toFloat() / photo.height)
        val srcW = w / scale
        val srcH = h / scale
        val left = (photo.width - srcW) / 2f
        val top = (photo.height - srcH) / 2f
        val src = Rect(left.roundToInt(), top.roundToInt(), (left + srcW).roundToInt(), (top + srcH).roundToInt())
        canvas.drawBitmap(photo, src, Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
    }

    private fun drawScrim(canvas: android.graphics.Canvas, t: QuoteTemplate, w: Int, h: Int) {
        val (colors, stops) = when (t) {
            QuoteTemplate.CENTERED -> intArrayOf(0x59000000, 0x99000000.toInt(), 0x8C000000.toInt()) to floatArrayOf(0f, 0.5f, 1f)
            QuoteTemplate.FRAMED -> intArrayOf(0x80000000.toInt(), 0x99000000.toInt(), 0x99000000.toInt()) to floatArrayOf(0f, 0.5f, 1f)
            QuoteTemplate.LOWER_LEFT -> intArrayOf(0x40000000, 0x14000000, 0xB3000000.toInt(), 0xE0000000.toInt()) to floatArrayOf(0f, 0.3f, 0.65f, 1f)
            QuoteTemplate.ARCH -> intArrayOf(0x66000000, 0x8C000000.toInt(), 0xA6000000.toInt()) to floatArrayOf(0f, 0.5f, 1f)
        }
        val paint = Paint().apply { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), colors, stops, Shader.TileMode.CLAMP) }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    }

    private fun stroke(width: Float, color: Int = GOLD) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        this.color = color
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; this.color = color }

    /** Eight-pointed star (two overlapping squares), the geometric motif of the brand. */
    private fun octagram(cx: Float, cy: Float, r: Float) = android.graphics.Path().apply {
        val inner = r * 0.765f
        for (i in 0 until 16) {
            val a = Math.toRadians(i * 22.5 - 90.0)
            val rr = if (i % 2 == 0) r else inner
            val x = cx + (rr * cos(a)).toFloat()
            val y = cy + (rr * sin(a)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    /** Pointed (Ottoman) arch from the bottom-left corner, over the apex, to the bottom-right corner. */
    private fun arch(left: Float, right: Float, spring: Float, apex: Float, bottom: Float) = android.graphics.Path().apply {
        val cx = (left + right) / 2f
        val rise = spring - apex
        val half = right - left
        moveTo(left, bottom)
        lineTo(left, spring)
        cubicTo(left, spring - rise * 0.62f, cx - half * 0.18f, apex + rise * 0.18f, cx, apex)
        cubicTo(cx + half * 0.18f, apex + rise * 0.18f, right, spring - rise * 0.62f, right, spring)
        lineTo(right, bottom)
    }

    private fun drawFrame(canvas: android.graphics.Canvas, t: QuoteTemplate, w: Int, h: Int) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        when (t) {
            QuoteTemplate.FRAMED -> {
                // starts below the logo band so the watermark never crosses a line
                val outer = RectF(wf * 0.05f, wf * 0.125f, wf * 0.95f, hf - wf * 0.05f)
                canvas.drawRect(outer, stroke(wf * 0.004f))
                val d = wf * 0.016f
                canvas.drawRect(RectF(outer.left + d, outer.top + d, outer.right - d, outer.bottom - d), stroke(wf * 0.0015f, GOLD_SOFT))
                listOf(outer.left to outer.top, outer.right to outer.top, outer.left to outer.bottom, outer.right to outer.bottom).forEach { (x, y) ->
                    canvas.drawPath(octagram(x, y, wf * 0.02f), fill(GOLD))
                }
            }
            QuoteTemplate.ARCH -> {
                val left = wf * 0.08f
                val right = wf * 0.92f
                val spring = hf * 0.30f
                val apex = hf * 0.13f
                val bottom = hf * 0.93f
                val outline = arch(left, right, spring, apex, bottom)
                canvas.drawPath(android.graphics.Path(outline).apply { close() }, fill(0x33000000))
                canvas.drawPath(outline, stroke(wf * 0.004f))
                val d = wf * 0.018f
                canvas.drawPath(arch(left + d, right - d, spring, apex + d * 1.4f, bottom - d), stroke(wf * 0.0015f, GOLD_SOFT))
                canvas.drawLine(left, bottom, right, bottom, stroke(wf * 0.004f))
                canvas.drawPath(octagram(wf / 2f, apex - wf * 0.032f, wf * 0.016f), fill(GOLD))
            }
            QuoteTemplate.CENTERED, QuoteTemplate.LOWER_LEFT -> Unit
        }
    }

    private fun drawBlocks(canvas: android.graphics.Canvas, blocks: List<Block>, t: QuoteTemplate, box: SpecBox, w: Int) {
        val total = height(blocks, w)
        var y = if (t == QuoteTemplate.LOWER_LEFT) box.bottom - total else box.top + (box.height - total) / 2f
        val top = y
        blocks.forEach { b ->
            canvas.save()
            canvas.translate(box.left, y)
            b.layout.draw(canvas)
            canvas.restore()
            y += b.layout.height + b.gapAfter
            if (b.dividerAfter) {
                drawDivider(canvas, if (t == QuoteTemplate.LOWER_LEFT) box.left + w * 0.11f else (box.left + box.right) / 2f, y + dividerHeight(w) / 2f, w)
                y += dividerHeight(w)
            }
        }
        when (t) {
            QuoteTemplate.LOWER_LEFT -> canvas.drawLine(box.left - w * 0.035f, top, box.left - w * 0.035f, top + total, stroke(w * 0.004f))
            QuoteTemplate.CENTERED -> canvas.drawPath(octagram((box.left + box.right) / 2f, top - w * 0.05f, w * 0.014f), fill(GOLD))
            else -> Unit
        }
    }

    private fun drawDivider(canvas: android.graphics.Canvas, cx: Float, cy: Float, w: Int) {
        val line = stroke(w * 0.002f, GOLD_SOFT)
        canvas.drawLine(cx - w * 0.11f, cy, cx - w * 0.025f, cy, line)
        canvas.drawLine(cx + w * 0.025f, cy, cx + w * 0.11f, cy, line)
        canvas.drawPath(octagram(cx, cy, w * 0.012f), fill(GOLD))
    }

    /** Original logo + word mark, top right, ~30 % opacity, identical on every image. */
    private fun drawWatermark(context: Context, canvas: android.graphics.Canvas, w: Int) {
        val alpha = (QuoteImageSpec.WATERMARK_ALPHA * 255).roundToInt()
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = QuoteImageSpec.watermarkTextSize(w)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.06f
            color = WHITE
            this.alpha = alpha
        }
        val layout = QuoteImageSpec.watermark(w, text.measureText(WORD_MARK))
        AppCompatResources.getDrawable(context, R.drawable.ic_qiblio_mark)?.mutate()?.let { mark ->
            mark.setBounds(layout.mark.left.roundToInt(), layout.mark.top.roundToInt(), layout.mark.right.roundToInt(), layout.mark.bottom.roundToInt())
            mark.alpha = alpha
            mark.draw(canvas)
        }
        canvas.drawText(WORD_MARK, layout.textX, layout.textBaseline, text)
    }
}

// ---------------------------------------------------------------------------------------------- export

/** Saves the JPG to the gallery (Pictures/Qiblio) or hands it to the Android share sheet. */
object QuoteImageExporter {
    /** ASCII folder name: some computers show non-ASCII folder names badly over USB. */
    const val FOLDER = "Qiblio"
    private const val SHARE_DIR = "shared"
    private const val SHARE_MAX_AGE_MS = 24L * 60 * 60 * 1000

    fun fileName(key: String, now: Long = System.currentTimeMillis()): String =
        "qiblio_" + key.filter { it.isLetterOrDigit() || it == '_' }.take(40) + "_" + now + ".jpg"

    fun needsStoragePermission(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

    /** Returns the saved image's uri, or null on failure (nothing half-written is left behind). */
    suspend fun saveToGallery(context: Context, bitmap: Bitmap, name: String): Uri? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + FOLDER)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = runCatching { resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values) }.getOrNull()
                ?: return@withContext null
            val written = runCatching {
                resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.JPEG, QuoteImageSpec.JPEG_QUALITY, it) } == true
            }.getOrDefault(false)
            if (!written) {
                runCatching { resolver.delete(uri, null, null) }
                return@withContext null
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            runCatching { resolver.update(uri, values, null, null) }
            uri
        } else {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                return@withContext null
            }
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), FOLDER)
            if (!dir.exists() && !dir.mkdirs()) return@withContext null
            val file = File(dir, name)
            val written = runCatching {
                FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, QuoteImageSpec.JPEG_QUALITY, it) }
            }.getOrDefault(false)
            if (!written) {
                file.delete()
                return@withContext null
            }
            MediaScannerConnection.scanFile(context, arrayOf(file.path), arrayOf("image/jpeg"), null)
            Uri.fromFile(file)
        }
    }

    /** Writes the JPG to the app cache (cleared after a day) and returns a content uri for sharing. */
    suspend fun cacheForSharing(context: Context, bitmap: Bitmap, name: String): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
            val now = System.currentTimeMillis()
            dir.listFiles()?.filter { now - it.lastModified() > SHARE_MAX_AGE_MS }?.forEach { it.delete() }
            val file = File(dir, name)
            val ok = FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, QuoteImageSpec.JPEG_QUALITY, it) }
            if (!ok) null else FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        }.getOrNull()
    }

    fun shareIntent(uri: Uri, chooserTitle: String): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, chooserTitle)
    }
}

// ---------------------------------------------------------------------------------------------- view model

enum class QuoteImageMessage { SAVED, SAVE_FAILED, SHARE_FAILED, PERMISSION_DENIED }

data class QuoteImageUi(
    val key: String? = null,
    val preview: ImageBitmap? = null,
    val rendering: Boolean = false,
    val working: Boolean = false,
    val tooLong: Boolean = false,
    val failed: Boolean = false,
    val message: QuoteImageMessage? = null,
)

/** Labels in the UI language, resolved by the dialog (the application context may not follow the per-app language). */
data class QuoteImageLabels(val kind: String?, val attribution: String?, val credit: String?, val arabicSource: String?)

@HiltViewModel
class QuoteImageViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val images: PanelImageCache,
    private val fonts: FontRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(QuoteImageUi())
    val state: StateFlow<QuoteImageUi> = _state.asStateFlow()

    private var bitmap: Bitmap? = null
    private var job: Job? = null

    fun prepare(q: QuoteCardUi, labels: QuoteImageLabels, force: Boolean = false) {
        val s = _state.value
        if (!force && s.key == q.key && (s.rendering || s.preview != null || s.tooLong)) return
        job?.cancel()
        bitmap = null
        _state.value = QuoteImageUi(key = q.key, rendering = true)
        job = viewModelScope.launch {
            val result = runCatching {
                val photo = q.imageUrl?.let { images.loadForExport(it) }
                val content = QuoteImageContent(
                    key = q.key, text = q.text, arabic = q.arabic, reference = q.reference, attribution = labels.attribution,
                    kindLabel = labels.kind, art = q.art, photoCredit = if (photo != null) labels.credit else null,
                    arabicSource = labels.arabicSource,
                )
                withContext(Dispatchers.Default) {
                    when (val r = QuoteImageRenderer.render(context, content, photo, fonts.typeface())) {
                        is QuoteRender.Ready -> {
                            // Small copy for the screen: some GPUs cannot upload a 2160×2700 texture.
                            val preview = Bitmap.createScaledBitmap(r.bitmap, QuoteImageSpec.WIDTH / 2, QuoteImageSpec.HEIGHT / 2, true)
                            r.bitmap to preview
                        }
                        QuoteRender.TooLong -> null
                    }
                }
            }
            result.fold(
                onSuccess = { pair ->
                    if (pair == null) {
                        _state.update { it.copy(rendering = false, tooLong = true) }
                    } else {
                        bitmap = pair.first
                        _state.update { it.copy(rendering = false, preview = pair.second.asImageBitmap()) }
                    }
                },
                onFailure = { e ->
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    _state.update { it.copy(rendering = false, failed = true) }
                },
            )
        }
    }

    fun save() {
        val b = bitmap ?: return
        val key = _state.value.key ?: return
        viewModelScope.launch {
            _state.update { it.copy(working = true, message = null) }
            val uri = QuoteImageExporter.saveToGallery(context, b, QuoteImageExporter.fileName(key))
            _state.update { it.copy(working = false, message = if (uri != null) QuoteImageMessage.SAVED else QuoteImageMessage.SAVE_FAILED) }
        }
    }

    suspend fun shareUri(): Uri? {
        val b = bitmap ?: return null
        val key = _state.value.key ?: return null
        _state.update { it.copy(working = true, message = null) }
        return QuoteImageExporter.cacheForSharing(context, b, QuoteImageExporter.fileName(key)).also {
            _state.update { s -> s.copy(working = false) }
        }
    }

    fun report(message: QuoteImageMessage) = _state.update { it.copy(working = false, message = message) }

    /** Frees the full-size bitmap when the dialog closes. */
    fun clear() {
        job?.cancel()
        bitmap = null
        _state.value = QuoteImageUi()
    }
}

// ---------------------------------------------------------------------------------------------- dialog

@Composable
fun QuoteImageDialog(
    quote: QuoteCardUi,
    onDismiss: () -> Unit,
    onOpenReader: (() -> Unit)?,
    viewModel: QuoteImageViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val labels = QuoteImageLabels(
        kind = stringResource(
            when (quote.kind) {
                "hadith" -> R.string.quote_kind_hadith
                "scholar" -> R.string.quote_kind_scholar
                else -> R.string.quote_kind_quran
            },
        ),
        attribution = quote.attribution?.let { if (quote.arabicFromTanzil) stringResource(R.string.hourly_verse_translator, it) else it },
        credit = quote.imageCredit?.let { stringResource(R.string.quotes_photo_credit, it) },
        arabicSource = if (quote.arabicFromTanzil && !quote.arabic.isNullOrBlank()) stringResource(R.string.quote_arabic_source) else null,
    )
    LaunchedEffect(quote.key, labels) { viewModel.prepare(quote, labels) }
    DisposableEffect(Unit) { onDispose { viewModel.clear() } }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.save() else viewModel.report(QuoteImageMessage.PERMISSION_DENIED)
    }
    val chooserTitle = stringResource(R.string.quote_share_chooser)
    val onSave = {
        if (QuoteImageExporter.needsStoragePermission() &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            viewModel.save()
        }
    }
    val onShare: () -> Unit = {
        scope.launch {
            val uri = viewModel.shareUri()
            if (uri == null) {
                viewModel.report(QuoteImageMessage.SHARE_FAILED)
            } else {
                runCatching { context.startActivity(QuoteImageExporter.shareIntent(uri, chooserTitle)) }
                    .onFailure { viewModel.report(QuoteImageMessage.SHARE_FAILED) }
            }
        }
    }
    val textToShare = buildString {
        append("“").append(quote.text.trim()).append("”\n— ").append(quote.reference)
        labels.attribution?.let { append(" (").append(it).append(")") }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.padding(16.dp).widthIn(max = 560.dp),
        ) {
            BoxWithConstraints {
                // Keep the whole 4:5 preview plus buttons on screen, also in landscape.
                val byHeight = (maxHeight - 230.dp) * 0.8f
                val previewWidth = minOf(maxWidth - 32.dp, byHeight, 440.dp).coerceAtLeast(150.dp)
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.quote_card_title),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close)) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .width(previewWidth)
                            .aspectRatio(QuoteImageSpec.WIDTH.toFloat() / QuoteImageSpec.HEIGHT)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        val preview = state.preview
                        when {
                            preview != null -> Image(
                                preview,
                                contentDescription = stringResource(R.string.quote_card_preview_desc, quote.reference),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                            state.tooLong -> Text(
                                stringResource(R.string.quote_too_long),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(20.dp),
                            )
                            state.failed -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                                Text(stringResource(R.string.quote_render_failed), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                                TextButton(onClick = { viewModel.prepare(quote, labels, force = true) }) { Text(stringResource(R.string.action_retry)) }
                            }
                            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(10.dp))
                                Text(stringResource(R.string.quote_card_preparing), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    val ready = state.preview != null && !state.working
                    if (state.tooLong) {
                        Button(onClick = { shareText(context, textToShare) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.quote_share_text), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onSave, enabled = ready, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.quote_save), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(onClick = onShare, enabled = ready, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_share), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (onOpenReader != null) {
                        TextButton(onClick = onOpenReader) {
                            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.quote_read), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    state.message?.let { m ->
                        val ok = m == QuoteImageMessage.SAVED
                        Text(
                            stringResource(
                                when (m) {
                                    QuoteImageMessage.SAVED -> R.string.quote_saved
                                    QuoteImageMessage.SAVE_FAILED -> R.string.quote_save_failed
                                    QuoteImageMessage.SHARE_FAILED -> R.string.quote_share_failed
                                    QuoteImageMessage.PERMISSION_DENIED -> R.string.quote_storage_denied
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ok) LocalQiblioColors.current.success else MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
        }
    }
}
