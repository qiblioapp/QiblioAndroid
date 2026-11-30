package com.qiblio.app.ui.platform

import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.R
import com.qiblio.app.data.learning.LearningRepository
import com.qiblio.app.data.learning.Lesson
import com.qiblio.app.domain.learning.CurriculumOutline
import com.qiblio.app.domain.learning.Madhhab
import com.qiblio.app.domain.learning.Prophet
import com.qiblio.app.ui.components.AutoSizeText
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.components.SmallCaption
import com.qiblio.app.ui.theme.LocalArabicFontFamily
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import kotlin.math.cos
import kotlin.math.sin

/** The four textbook modules of the Education Center (§8–§11). Module keys are used as navigation arguments. */
object Textbook {
    const val PROPHETS = "book_prophets"
    const val SIYER = "book_siyer"
    const val ILMIHAL = "book_ilmihal"
    const val CALIPHS = "book_caliphs"
    val modules = listOf(PROPHETS, SIYER, ILMIHAL, CALIPHS)
}

/** Written / planned counts for the module cards, from the bundled lessons and the outline. */
data class BookProgress(val written: Int, val total: Int)

fun bookProgress(module: String, lessons: Map<String, Lesson>): BookProgress = when (module) {
    Textbook.PROPHETS -> {
        // headings of every prophet page; the sources card counts as the bibliography heading
        val total = CurriculumOutline.prophets.size * CurriculumOutline.prophetHeadings.size
        val written = CurriculumOutline.prophets.sumOf { p ->
            val l = lessons[p.lessonId] ?: return@sumOf 0
            CurriculumOutline.prophetHeadings.size - CurriculumOutline.missingHeadings(l.body, CurriculumOutline.prophetHeadings, sourcesHeading(l)).size
        }
        BookProgress(written, total)
    }
    Textbook.SIYER -> {
        val all = CurriculumOutline.siyerMekke.map { CurriculumOutline.siyerLessonId("mekke", it.key) } +
            CurriculumOutline.siyerMedine.map { CurriculumOutline.siyerLessonId("medine", it.key) }
        BookProgress(all.count { it in lessons }, all.size)
    }
    Textbook.ILMIHAL -> {
        val total = Madhhab.entries.size * CurriculumOutline.ilmihalTopics.size
        val written = Madhhab.entries.sumOf { m -> CurriculumOutline.ilmihalTopics.count { t -> ilmihalLesson(m, t.key, lessons) != null } }
        BookProgress(written, total)
    }
    else -> {
        val total = CurriculumOutline.caliphs.size * CurriculumOutline.caliphHeadings.size
        val written = CurriculumOutline.caliphs.sumOf { c ->
            val l = lessons[c.lessonId] ?: return@sumOf 0
            CurriculumOutline.caliphHeadings.size - CurriculumOutline.missingHeadings(l.body, CurriculumOutline.caliphHeadings).size
        }
        BookProgress(written, total)
    }
}

private fun sourcesHeading(l: Lesson): Set<String> = if (l.sources.isNotEmpty()) setOf("Güvenilir kaynakça") else emptySet()

/** Lesson for a madhhab topic: common topics are written once and shown in every madhhab. */
fun ilmihalLesson(m: Madhhab, topic: String, lessons: Map<String, Lesson>): Lesson? =
    if (topic in CurriculumOutline.commonIlmihalTopics) lessons["ilm_common_$topic"] else lessons[CurriculumOutline.ilmihalLessonId(m, topic)]

/** Headings of a prophet / caliph page that are not written yet (null for other lessons). */
fun pendingHeadings(lesson: Lesson): List<String>? = when (lesson.category) {
    CurriculumOutline.PROPHETS -> if (lesson.id.endsWith("_giris")) null
    else CurriculumOutline.missingHeadings(lesson.body, CurriculumOutline.prophetHeadings, sourcesHeading(lesson))
    CurriculumOutline.CALIPHS -> if (lesson.id.endsWith("_giris")) null else CurriculumOutline.missingHeadings(lesson.body, CurriculumOutline.caliphHeadings)
    else -> null
}

@HiltViewModel
class TextbookViewModel @Inject constructor(repository: LearningRepository) : ViewModel() {
    val lessons: StateFlow<Map<String, Lesson>> = repository.lessons()
        .map { list -> list.associateBy { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())
}

@Composable
fun bookTitle(module: String): String = when (module) {
    Textbook.PROPHETS -> stringResource(R.string.edu_book_prophets)
    Textbook.SIYER -> stringResource(R.string.edu_book_siyer)
    Textbook.ILMIHAL -> stringResource(R.string.edu_book_ilmihal)
    else -> stringResource(R.string.edu_book_caliphs)
}

@Composable
fun madhhabLabel(m: Madhhab): String = stringResource(
    when (m) {
        Madhhab.HANAFI -> R.string.madhhab_hanafi
        Madhhab.SHAFII -> R.string.madhhab_shafii
        Madhhab.MALIKI -> R.string.madhhab_maliki
        Madhhab.HANBALI -> R.string.madhhab_hanbali
    },
)

/** Education Center: the four offline textbook modules, shown above the online (panel) content. */
fun LazyListScope.textbookModules(lessons: Map<String, Lesson>, onOpenModule: (String) -> Unit) {
    item {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.ic3d_education), contentDescription = null, modifier = Modifier.size(34.dp))
            Spacer(Modifier.size(8.dp))
            SectionTitle(stringResource(R.string.edu_book_title))
        }
    }
    item { SmallCaption(stringResource(R.string.edu_book_note)) }
    items(Textbook.modules, key = { it }) { module ->
        val progress = bookProgress(module, lessons)
        WideCard(onClick = { onOpenModule(module) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // §17 3D icons: prophets (book and star), siyer (Hijri calendar), ilmihal (prayer rug), caliphs (arcade)
                Image(
                    painterResource(
                        when (module) {
                            Textbook.PROPHETS -> R.drawable.ic3d_education
                            Textbook.SIYER -> R.drawable.ic3d_hijri
                            Textbook.ILMIHAL -> R.drawable.ic3d_tracker
                            else -> R.drawable.ic3d_history
                        },
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    AutoSizeText(bookTitle(module), style = MaterialTheme.typography.titleMedium, maxLines = 1, fallbackMaxLines = 2)
                    SmallCaption(
                        if (lessons.isEmpty()) stringResource(R.string.loading)
                        else stringResource(R.string.edu_book_progress, progress.written, progress.total),
                    )
                }
            }
        }
    }
}

/** One textbook module: prophets grid, siyer timeline, madhhab tabs or caliph tabs. */
@Composable
fun TextbookModuleScreen(module: String, onBack: () -> Unit, onOpenLesson: (String) -> Unit, viewModel: TextbookViewModel = hiltViewModel()) {
    val lessons by viewModel.lessons.collectAsStateWithLifecycle()
    var tab by rememberSaveable(module) { mutableIntStateOf(0) }
    PlatformScaffold(bookTitle(module), onBack, subtitle = stringResource(R.string.edu_book_title)) {
        item { InfoBanner(stringResource(R.string.edu_offline_review_note), icon = Icons.Rounded.School) }
        when (module) {
            Textbook.PROPHETS -> prophetsGrid(lessons, onOpenLesson)
            Textbook.SIYER -> {
                item {
                    TabStrip(listOf(stringResource(R.string.edu_siyer_mekke), stringResource(R.string.edu_siyer_medine)), tab) { tab = it }
                }
                val period = if (tab == 0) "mekke" else "medine"
                val outline = if (tab == 0) CurriculumOutline.siyerMekke else CurriculumOutline.siyerMedine
                lessons["siy_${period}_00"]?.let { intro -> item { LessonLink(intro, index = null, onOpenLesson) } }
                items(outline.size, key = { "siyer_${period}_$it" }) { i ->
                    val item = outline[i]
                    val lesson = lessons[CurriculumOutline.siyerLessonId(period, item.key)]
                    if (lesson != null) LessonLink(lesson, index = i + 1, onOpenLesson) else PendingRow(item.title, i + 1)
                }
            }
            Textbook.ILMIHAL -> {
                val tabs = listOf(stringResource(R.string.edu_ilmihal_common)) + Madhhab.entries.map { madhhabLabel(it) } +
                    stringResource(R.string.edu_ilmihal_compare)
                item { TabStrip(tabs, tab) { tab = it } }
                when (tab) {
                    0 -> {
                        val common = lessons.values.filter { it.category == CurriculumOutline.ILMIHAL_COMMON }.sortedBy { it.id }
                        items(common, key = { it.id }) { LessonLink(it, index = null, onOpenLesson) }
                    }
                    tabs.lastIndex -> {
                        item { SmallCaption(stringResource(R.string.edu_compare_note)) }
                        val tables = lessons.values.filter { it.category == CurriculumOutline.ILMIHAL_COMPARE }
                            .sortedBy { l -> CurriculumOutline.ilmihalTopics.indexOfFirst { "cmp_${it.key}" == l.id } }
                        items(tables, key = { it.id }) { LessonLink(it, index = null, onOpenLesson) }
                    }
                    else -> {
                        val m = Madhhab.entries[tab - 1]
                        item { SmallCaption(stringResource(R.string.edu_madhhab_tab_note, madhhabLabel(m))) }
                        items(CurriculumOutline.ilmihalTopics.size, key = { "ilm_${m.key}_$it" }) { i ->
                            val topic = CurriculumOutline.ilmihalTopics[i]
                            val lesson = ilmihalLesson(m, topic.key, lessons)
                            if (lesson != null) LessonLink(lesson, index = i + 1, onOpenLesson, titleOverride = topic.title,
                                common = topic.key in CurriculumOutline.commonIlmihalTopics)
                            else PendingRow(topic.title, i + 1)
                        }
                    }
                }
            }
            else -> {
                val caliphs = CurriculumOutline.caliphs
                item { TabStrip(caliphs.map { it.name }, tab) { tab = it } }
                lessons["hal_00_giris"]?.let { intro -> item { LessonLink(intro, index = null, onOpenLesson) } }
                val c = caliphs[tab.coerceIn(0, caliphs.lastIndex)]
                val lesson = lessons[c.lessonId]
                if (lesson == null) item { PendingRow(c.name, null) } else {
                    item { LessonLink(lesson, index = null, onOpenLesson) }
                    val missing = CurriculumOutline.missingHeadings(lesson.body, CurriculumOutline.caliphHeadings).toSet()
                    item { SectionTitle(stringResource(R.string.edu_book_headings)) }
                    items(CurriculumOutline.caliphHeadings, key = { "${c.key}_$it" }) { h -> HeadingStatus(h, written = h !in missing) }
                }
            }
        }
    }
}

@Composable
private fun TabStrip(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    ScrollableTabRow(
        selectedTabIndex = selected.coerceIn(0, options.lastIndex),
        edgePadding = 0.dp,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth(),
    ) {
        options.forEachIndexed { i, label ->
            Tab(selected = i == selected, onClick = { onSelect(i) }, text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) })
        }
    }
}

@Composable
private fun LessonLink(lesson: Lesson, index: Int?, onOpen: (String) -> Unit, titleOverride: String? = null, common: Boolean = false) {
    WideCard(onClick = { onOpen(lesson.id) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (index != null) IndexBadge(index, done = true) else Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                AutoSizeText(titleOverride ?: lesson.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, fallbackMaxLines = 2)
                if (lesson.summary.isNotBlank()) SmallCaption(lesson.summary)
                if (common) SmallCaption(stringResource(R.string.edu_book_common_note), color = LocalQiblioColors.current.copper)
            }
        }
    }
}

@Composable
private fun PendingRow(title: String, index: Int?) {
    WideCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (index != null) IndexBadge(index, done = false) else Icon(Icons.Rounded.HourglassEmpty, null, tint = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SmallCaption(stringResource(R.string.edu_book_pending))
            }
        }
    }
}

@Composable
private fun HeadingStatus(title: String, written: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (written) Icons.Rounded.CheckCircle else Icons.Rounded.HourglassEmpty, null,
            tint = if (written) LocalQiblioColors.current.success else MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (!written) SmallCaption(stringResource(R.string.edu_book_pending))
    }
}

@Composable
private fun IndexBadge(index: Int, done: Boolean) {
    val brand = LocalQiblioColors.current
    Box(
        Modifier.size(34.dp).clip(CircleShape)
            .background(if (done) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Text(index.toString(), style = MaterialTheme.typography.labelLarge, color = if (done) MaterialTheme.colorScheme.primary else brand.copper)
    }
}

// ---------------------------------------------------------------------------------------------- prophets

private fun LazyListScope.prophetsGrid(lessons: Map<String, Lesson>, onOpen: (String) -> Unit) {
    lessons["pro_00_giris"]?.let { intro -> item { LessonLink(intro, index = null, onOpen) } }
    item {
        com.qiblio.app.ui.components.Constrained {
            // 3–6 covers per row depending on the width (phones, foldables, tablets)
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val spacing = 10.dp
                val columns = (maxWidth / 104.dp).toInt().coerceIn(3, 6)
                val tile = (maxWidth - spacing * (columns - 1)) / columns
                Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                    CurriculumOutline.prophets.chunked(columns).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                            row.forEach { p ->
                                val available = lessons[p.lessonId] != null
                                Column(
                                    Modifier.width(tile)
                                        .clip(RoundedCornerShape(16.dp))
                                        .then(if (available) Modifier.clickable { onOpen(p.lessonId) } else Modifier),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    ProphetCover(p, Modifier.fillMaxWidth().aspectRatio(0.78f))
                                    Spacer(Modifier.height(4.dp))
                                    AutoSizeText(
                                        p.name, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                                        maxLines = 1, fallbackMaxLines = 2, modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val coverPalettes = listOf(
    listOf(Color(0xFF0E1A2B), Color(0xFF0F5257)), listOf(Color(0xFF14243C), Color(0xFF5C3311)),
    listOf(Color(0xFF072A2E), Color(0xFF1C8189)), listOf(Color(0xFF1B2E4A), Color(0xFF9A5B24)),
    listOf(Color(0xFF0B3D42), Color(0xFF14243C)),
)

/**
 * Symbolic cover for a prophet page (§8): an original geometric design — never a face or figure —
 * with the name in Arabic and the order number. Colours and motif vary with the order.
 */
@Composable
fun ProphetCover(p: Prophet, modifier: Modifier = Modifier) {
    val brand = LocalQiblioColors.current
    val colors = coverPalettes[(p.order - 1) % coverPalettes.size]
    val description = stringResource(R.string.edu_cover_desc, p.name)
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(colors)).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) { drawCoverMotif(p.order, brand.gold) }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(6.dp)) {
            Text(
                p.arabic,
                fontFamily = LocalArabicFontFamily.current,
                fontSize = 22.sp,
                color = Color(0xFFF6E7B0),
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Text(p.order.toString(), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = brand.gold)
        }
    }
}

private fun DrawScope.drawCoverMotif(order: Int, gold: Color) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = size.minDimension * 0.42f
    val stroke = Stroke(width = size.minDimension * 0.012f)
    // outer eight-pointed star frame, rotated a little differently on every cover
    val path = Path()
    val turn = (order % 4) * 11.25
    for (i in 0 until 16) {
        val a = Math.toRadians(i * 22.5 - 90.0 + turn)
        val rr = if (i % 2 == 0) r else r * 0.765f
        val x = c.x + (rr * cos(a)).toFloat()
        val y = c.y + (rr * sin(a)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, gold.copy(alpha = 0.55f), style = stroke)
    drawCircle(gold.copy(alpha = 0.25f), radius = r * 0.62f, center = c, style = stroke)
    // small stars in the corners (count varies)
    val n = 2 + order % 3
    for (k in 0 until n) {
        val ang = Math.toRadians(360.0 / n * k + order * 7.0)
        drawCircle(gold.copy(alpha = 0.35f), radius = size.minDimension * 0.018f,
            center = Offset(c.x + (r * 1.08f * cos(ang)).toFloat(), c.y + (r * 1.08f * sin(ang)).toFloat()))
    }
}

/** Banner shown on lessons whose page has headings still being written. */
@Composable
fun PendingHeadingsCard(missing: List<String>) {
    if (missing.isEmpty()) return
    WideCard {
        SectionTitle(stringResource(R.string.edu_book_pending_headings))
        Spacer(Modifier.height(4.dp))
        missing.forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Spacer(Modifier.height(6.dp))
        SmallCaption(stringResource(R.string.edu_book_pending_note))
    }
}
