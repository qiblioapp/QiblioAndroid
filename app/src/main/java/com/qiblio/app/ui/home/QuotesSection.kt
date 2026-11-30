package com.qiblio.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.R
import com.qiblio.app.data.catalog.QuoteArt
import com.qiblio.app.data.catalog.QuoteCatalog
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.platform.CmsDao
import com.qiblio.app.data.platform.PanelImageCache
import com.qiblio.app.data.platform.PlatformRepository
import com.qiblio.app.data.repository.PrayerRepository
import com.qiblio.app.data.repository.QuranRepository
import com.qiblio.app.domain.model.TranslationCatalog
import com.qiblio.app.domain.quran.QuranMeta
import com.qiblio.app.domain.share.QuoteImageSpec
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.platform.resolveGroups
import com.qiblio.app.ui.platform.str
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlin.math.sin

/** One card of "Dini Özlü Sözler". */
data class QuoteCardUi(
    val key: String,
    val text: String,
    val arabic: String?,
    val reference: String,
    /** Translator / source line shown under the reference. */
    val attribution: String?,
    val art: QuoteArt,
    val surah: Int?,
    val ayah: Int?,
    /** Panel photo (only with a recorded commercial-use licence) and its credit line. */
    val imageUrl: String? = null,
    val imageCredit: String? = null,
    /** "quran", "hadith" or "scholar" (the panel's kind); shown on the card so a saying is never taken for a hadith. */
    val kind: String = "quran",
    /** True when the Arabic text is the app's verified Tanzil text (credited on the exported image). */
    val arabicFromTanzil: Boolean = false,
)

/** A licensed photo from the panel's "Söz kartı fotoğrafları" pool. */
private data class PoolPhoto(val url: String, val theme: QuoteArt?, val credit: String)

@HiltViewModel
class QuotesViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val quran: QuranRepository,
    private val prayer: PrayerRepository,
    private val cms: CmsDao,
    private val platform: PlatformRepository,
) : ViewModel() {
    private val _quotes = MutableStateFlow<List<QuoteCardUi>>(emptyList())
    val quotes: StateFlow<List<QuoteCardUi>> = _quotes.asStateFlow()

    fun load(quranReady: Boolean) = viewModelScope.launch {
        val s = settings.current()
        val today = prayer.today(s)
        val translator = TranslationCatalog.find(s.quran.translationEdition)?.translator
        val surahs = runCatching { quran.surahs.first() }.getOrDefault(emptyList())
        // Licensed photos editors added for verse cards (any language; the photo has no text).
        val photos = runCatching {
            cms.byType("quote_photo").mapNotNull { item ->
                val d = platform.parseData(item)
                val url = d.str("image_url")?.takeIf { it.startsWith("https://") } ?: return@mapNotNull null
                val licence = d.str("image_license")?.takeIf { QuoteImageSpec.licenceAllowsExport(it) } ?: return@mapNotNull null
                val author = d.str("image_author") ?: return@mapNotNull null
                val theme = runCatching { QuoteArt.valueOf(d.str("theme").orEmpty().uppercase()) }.getOrNull()
                PoolPhoto(url, theme, listOf(author, licence).joinToString(" · "))
            }.distinctBy { it.url }
        }.getOrDefault(emptyList())
        val verses = if (!quranReady) emptyList() else QuoteCatalog.forDay(today.toEpochDay()).mapNotNull { q ->
            val views = runCatching { quran.ayahsFor(q.ref, s.quran.copy(showTranslation = true)) }.getOrDefault(emptyList())
            val text = views.mapNotNull { it.translation }.joinToString(" ").ifBlank { null } ?: return@mapNotNull null
            // surah name in the app language (Turkish names in Turkish, otherwise transliterated / Arabic)
            val name = surahs.firstOrNull { it.number == q.ref.surah }?.let { com.qiblio.app.ui.common.surahDisplayName(it, s.language) }
                ?: QuranMeta.turkishNames.getOrElse(q.ref.surah - 1) { "" }
            val range = if (q.ref.toAyah > q.ref.fromAyah) "${q.ref.fromAyah}-${q.ref.toAyah}" else "${q.ref.fromAyah}"
            val key = "q_${q.ref.surah}_${q.ref.fromAyah}"
            val photo = QuoteImageSpec.pickPhoto(key, photos.filter { it.theme == q.art }, photos)
            QuoteCardUi(
                key = key, text = text, arabic = views.joinToString(" ") { it.arabic },
                reference = "$name ${q.ref.surah}:$range", attribution = translator, art = q.art,
                surah = q.ref.surah, ayah = q.ref.fromAyah, imageUrl = photo?.url, imageCredit = photo?.credit,
                kind = "quran", arabicFromTanzil = true,
            )
        }
        // Editor-reviewed quotes from the panel; photos only when a licence was recorded.
        val panel = runCatching {
            resolveGroups(cms.byType("quote"), s.language.tag).mapNotNull { item ->
                val d = platform.parseData(item)
                val text = d.str("text") ?: return@mapNotNull null
                val reference = d.str("reference") ?: return@mapNotNull null
                val image = d.str("image_url")?.takeIf { it.startsWith("https://") && QuoteImageSpec.licenceAllowsExport(d.str("image_license")) }
                val credit = image?.let { listOfNotNull(d.str("image_author"), d.str("image_license")).joinToString(" · ") }
                QuoteCardUi(
                    key = "cms_${item.id}", text = text, arabic = d.str("arabic"), reference = reference,
                    attribution = d.str("source_work"), art = runCatching { QuoteArt.valueOf(d.str("theme").orEmpty().uppercase()) }.getOrDefault(QuoteArt.MEADOW),
                    surah = null, ayah = null, imageUrl = image, imageCredit = credit,
                    kind = d.str("kind")?.takeIf { it in setOf("quran", "hadith", "scholar") } ?: "scholar",
                )
            }
        }.getOrDefault(emptyList())
        _quotes.value = panel.take(3) + verses
    }
}

@Composable
fun QuotesSection(quranReady: Boolean, onOpenReader: (Int, Int) -> Unit, viewModel: QuotesViewModel = hiltViewModel()) {
    val quotes by viewModel.quotes.collectAsStateWithLifecycle()
    LaunchedEffect(quranReady) { viewModel.load(quranReady) }
    var viewing by remember { mutableStateOf<QuoteCardUi?>(null) }
    Column {
        Constrained(Modifier.padding(horizontal = 16.dp)) {
            SectionTitle(stringResource(R.string.quotes_title), icon = Icons.Rounded.FormatQuote)
        }
        Spacer(Modifier.height(10.dp))
        if (quotes.isEmpty()) {
            Constrained(Modifier.padding(horizontal = 16.dp)) {
                Text(stringResource(if (quranReady) R.string.loading else R.string.daily_waiting_quran), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(quotes, key = { it.key }) { q ->
                    // Tapping opens the image card (JPG export, share, save); reading the verse is offered there.
                    QuoteCard(q, onClick = { viewing = q })
                }
            }
        }
        Constrained(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Text(stringResource(R.string.quotes_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    viewing?.let { q ->
        QuoteImageDialog(
            quote = q,
            onDismiss = { viewing = null },
            onOpenReader = if (q.surah != null && q.ayah != null) ({ viewing = null; onOpenReader(q.surah, q.ayah) }) else null,
        )
    }
}

@Composable
private fun QuoteCard(q: QuoteCardUi, onClick: (() -> Unit)?) {
    val shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomStart = 14.dp, bottomEnd = 14.dp)
    var photo by remember(q.imageUrl) { mutableStateOf<ImageBitmap?>(null) }
    if (q.imageUrl != null) {
        val cache = rememberPanelImageCache()
        LaunchedEffect(q.imageUrl) { photo = cache?.load(q.imageUrl) }
    }
    Box(
        Modifier
            .width(300.dp)
            .height(250.dp)
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        val current = photo
        if (current != null) {
            Image(current, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            QuoteArtCanvas(q.art, Modifier.fillMaxSize())
        }
        // Scrim keeps white text readable on any background.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33000000), Color(0x99000000), Color(0xCC000000)))))
        Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.Bottom) {
            val shadow = Shadow(Color(0x99000000), Offset(0f, 2f), 6f)
            // A saying of a scholar is labelled as such so it is never taken for a verse or a hadith.
            if (q.kind != "quran") {
                Text(
                    stringResource(if (q.kind == "hadith") R.string.quote_kind_hadith else R.string.quote_kind_scholar),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, shadow = shadow),
                    color = LocalQiblioColors.current.goldSoft,
                )
                Spacer(Modifier.height(4.dp))
            }
            Text(
                "“" + q.text.trim() + "”",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, lineHeight = 23.sp, shadow = shadow),
                color = Color.White,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Text(q.reference, style = MaterialTheme.typography.labelLarge.copy(shadow = shadow), color = LocalQiblioColors.current.goldSoft)
            q.attribution?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = Color(0xCCFFFFFF), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            q.imageCredit?.let { Text(stringResource(R.string.quotes_photo_credit, it), style = MaterialTheme.typography.labelSmall, color = Color(0xB3FFFFFF), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        // The app's original logo as a ~30 % watermark, top right — same place and ratio as on the exported JPG.
        // (Branding only; it never replaces a photo licence.)
        Row(
            Modifier.align(Alignment.TopEnd).padding(12.dp).alpha(QuoteImageSpec.WATERMARK_ALPHA),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.ic_qiblio_mark), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(QuoteImageRenderer.WORD_MARK, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp), color = Color.White)
        }
    }
}

/**
 * Original backgrounds drawn for Qıblio (mountains and sky, birds, meadow, night sky, sea). They are
 * vector drawings made in code, so no third-party image licence is involved. The same drawing is used
 * on the home card and, scaled, in the exported JPG ([drawQuoteArt]).
 */
@Composable
fun QuoteArtCanvas(art: QuoteArt, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawQuoteArt(art) }
}

/** Draws a background at any size; strokes and dots scale with the width ([QuoteImageSpec.artUnit]). */
fun DrawScope.drawQuoteArt(art: QuoteArt) {
    val u = com.qiblio.app.domain.share.QuoteImageSpec.artUnit(size.width)
    when (art) {
        QuoteArt.MOUNTAINS -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF1B3A5C), Color(0xFF6E8FB5), Color(0xFFF2C58A))))
            drawCircle(Color(0x66FFF1C9), radius = size.width * 0.09f, center = Offset(size.width * 0.72f, size.height * 0.34f))
            mountain(0.30f, Color(0xFF3B5674), peaks = listOf(0.0f to 0.62f, 0.22f to 0.38f, 0.45f to 0.55f, 0.7f to 0.33f, 1f to 0.5f))
            mountain(0.0f, Color(0xFF223A52), peaks = listOf(0.0f to 0.75f, 0.3f to 0.52f, 0.55f to 0.7f, 0.82f to 0.5f, 1f to 0.68f))
        }
        QuoteArt.BIRDS -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0F5C63), Color(0xFF4FA3A5), Color(0xFFE8D7A8))))
            listOf(0.18f to 0.28f, 0.32f to 0.22f, 0.45f to 0.31f, 0.6f to 0.18f, 0.74f to 0.26f, 0.53f to 0.4f).forEachIndexed { i, (x, y) ->
                bird(Offset(size.width * x, size.height * y), size.width * (0.045f + (i % 3) * 0.01f), u)
            }
            drawRect(Color(0x33FFFFFF), topLeft = Offset(0f, size.height * 0.82f), size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.18f))
        }
        QuoteArt.MEADOW -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF86B6D9), Color(0xFFD9ECF2), Color(0xFF9CC58A))))
            hill(0.58f, Color(0xFF6FA35C))
            hill(0.7f, Color(0xFF4E8A45))
            listOf(0.15f, 0.27f, 0.8f).forEach { x -> tree(Offset(size.width * x, size.height * 0.68f), size.height * 0.16f) }
        }
        QuoteArt.NIGHT_SKY -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF050B1F), Color(0xFF17264D), Color(0xFF3B3F6B))))
            val r = java.util.Random(7)
            repeat(55) { drawCircle(Color(0xCCFFFFFF), radius = (0.6f + r.nextFloat() * 1.6f) * u, center = Offset(r.nextFloat() * size.width, r.nextFloat() * size.height * 0.75f)) }
            // crescent
            val c = Offset(size.width * 0.75f, size.height * 0.25f)
            drawCircle(Color(0xFFF6E7B0), radius = size.width * 0.08f, center = c)
            drawCircle(Color(0xFF0B1530), radius = size.width * 0.075f, center = Offset(c.x + size.width * 0.03f, c.y - size.width * 0.012f))
            mountain(0.0f, Color(0xFF0A1022), peaks = listOf(0.0f to 0.8f, 0.35f to 0.7f, 0.6f to 0.78f, 1f to 0.68f))
        }
        QuoteArt.SEA -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFF6B48F), Color(0xFFE48C7A), Color(0xFF2E5E8C), Color(0xFF173A5E))))
            drawCircle(Color(0x99FFE3B3), radius = size.width * 0.11f, center = Offset(size.width * 0.5f, size.height * 0.48f))
            for (i in 0 until 5) wave(size.height * (0.55f + i * 0.09f), Color(0x33FFFFFF), u)
        }
    }
}

private fun DrawScope.mountain(offset: Float, color: Color, peaks: List<Pair<Float, Float>>) {
    val path = Path().apply {
        moveTo(0f, size.height)
        peaks.forEach { (x, y) -> lineTo(size.width * x, size.height * (y + offset * 0.1f)) }
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.bird(center: Offset, span: Float, u: Float) {
    val path = Path().apply {
        moveTo(center.x - span, center.y)
        quadraticBezierTo(center.x - span / 2, center.y - span * 0.55f, center.x, center.y)
        quadraticBezierTo(center.x + span / 2, center.y - span * 0.55f, center.x + span, center.y)
    }
    drawPath(path, Color(0xE6FFFFFF), style = Stroke(width = 2.2f * u))
}

private fun DrawScope.hill(top: Float, color: Color) {
    val path = Path().apply {
        moveTo(0f, size.height)
        lineTo(0f, size.height * top)
        cubicTo(size.width * 0.3f, size.height * (top - 0.12f), size.width * 0.65f, size.height * (top + 0.08f), size.width, size.height * (top - 0.05f))
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.tree(base: Offset, height: Float) {
    drawRect(Color(0xFF5B4632), topLeft = Offset(base.x - height * 0.05f, base.y - height * 0.35f), size = androidx.compose.ui.geometry.Size(height * 0.1f, height * 0.35f))
    drawCircle(Color(0xFF2F6B3A), radius = height * 0.33f, center = Offset(base.x, base.y - height * 0.55f))
}

private fun DrawScope.wave(y: Float, color: Color, u: Float) {
    val path = Path()
    val step = size.width / 40f
    path.moveTo(0f, y)
    var x = 0f
    while (x <= size.width) {
        path.lineTo(x, y + sin(x / size.width * Math.PI * 6).toFloat() * 4f * u)
        x += step
    }
    drawPath(path, color, style = Stroke(width = 2f * u))
}

/** Access to the shared panel image cache from composables (null in previews). */
@Composable
private fun rememberPanelImageCache(): PanelImageCache? {
    val vm: PanelImagesViewModel = hiltViewModel()
    return vm.cache
}

@HiltViewModel
class PanelImagesViewModel @Inject constructor(val cache: PanelImageCache) : ViewModel()
