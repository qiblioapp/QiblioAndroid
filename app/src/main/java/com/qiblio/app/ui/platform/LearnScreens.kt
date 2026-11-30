package com.qiblio.app.ui.platform

import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import com.qiblio.app.R
import com.qiblio.app.data.catalog.DuaCatalog
import com.qiblio.app.data.catalog.DuaCategories
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.platform.CmsDao
import com.qiblio.app.data.platform.CmsItemEntity
import com.qiblio.app.data.platform.HatimDao
import com.qiblio.app.data.platform.PersonalRepository
import com.qiblio.app.data.platform.PlatformException
import com.qiblio.app.data.platform.PlatformRepository
import com.qiblio.app.data.platform.PremiumGate
import com.qiblio.app.data.platform.SourceDto
import com.qiblio.app.data.platform.TafsirRepository
import com.qiblio.app.data.platform.TafsirWork
import com.qiblio.app.data.platform.WordDto
import com.qiblio.app.data.repository.DuaRepository
import com.qiblio.app.data.repository.QuranRepository
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.QuranRef
import com.qiblio.app.domain.quran.QuranMeta
import com.qiblio.app.domain.quran.RevelationOrder
import com.qiblio.app.data.repository.AyahView
import com.qiblio.app.ui.components.ArabicText
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.EmptyState
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.components.SmallCaption
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import com.qiblio.app.data.platform.Features
import com.qiblio.app.data.platform.featureOn

// ---------------------------------------------------------------------------- CMS helpers
fun JsonObject.str(key: String): String? = this[key]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.takeIf { it.isNotBlank() }
fun JsonObject.int(key: String): Int? = this[key]?.let { runCatching { it.jsonPrimitive.intOrNull }.getOrNull() }
fun JsonObject.strings(key: String): List<String> = runCatching { this[key]!!.jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull } }.getOrDefault(emptyList())
fun JsonObject.steps(key: String): List<Pair<String, String>> = runCatching {
    this[key]!!.jsonArray.map { it.jsonObject.str("title").orEmpty() to it.jsonObject.str("text").orEmpty() }
}.getOrDefault(emptyList())

/** Picks the version of a translation group for the app language; falls back to Turkish, then English (always labelled). */
fun resolveLanguage(items: List<CmsItemEntity>, lang: String): CmsItemEntity? =
    items.firstOrNull { it.lang == lang } ?: items.firstOrNull { it.lang == "tr" } ?: items.firstOrNull { it.lang == "en" } ?: items.firstOrNull()

fun resolveGroups(items: List<CmsItemEntity>, lang: String): List<CmsItemEntity> =
    items.groupBy { it.groupKey }.values.mapNotNull { resolveLanguage(it, lang) }

data class CmsView(val item: CmsItemEntity, val data: JsonObject, val sources: List<SourceDto>, val fallback: Boolean)

/**
 * Renders the small markup used by the panel and the bundled lessons: blank line = paragraph, "## " = heading,
 * "- " = bullet, lines starting with "|" = table (first row is the header; §10 comparison tables).
 */
@Composable
fun MarkupText(text: String) {
    text.trim().split(Regex("\\n\\s*\\n")).forEach { block ->
        val lines = block.trim().lines()
        if (lines.first().startsWith("## ")) {
            Text(lines.first().removePrefix("## "), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
            MarkupLines(lines.drop(1))
        } else {
            MarkupLines(lines)
        }
    }
}

@Composable
private fun MarkupLines(lines: List<String>) {
    val items = lines.map { it.trim() }.filter { it.isNotEmpty() }
    var i = 0
    while (i < items.size) {
        val line = items[i]
        when {
            line.startsWith("|") -> {
                val rows = items.drop(i).takeWhile { it.startsWith("|") }
                MarkupTable(rows)
                i += rows.size
            }
            line.startsWith("- ") -> {
                Text("•  " + line.removePrefix("- "), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 6.dp, bottom = 4.dp))
                i++
            }
            else -> {
                val paragraph = items.drop(i).takeWhile { !it.startsWith("- ") && !it.startsWith("|") }
                Text(paragraph.joinToString("\n"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 8.dp))
                i += paragraph.size
            }
        }
    }
}

/** Horizontally scrollable table; the first column is wider (row labels). */
@Composable
private fun MarkupTable(rows: List<String>) {
    val cells = rows.map { r -> r.trim().trim('|').split("|").map { it.trim() } }
    val columns = cells.maxOf { it.size }
    val header = MaterialTheme.colorScheme.primaryContainer
    val stripe = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    androidx.compose.foundation.layout.Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(vertical = 6.dp)) {
        Column {
            cells.forEachIndexed { ri, row ->
                androidx.compose.foundation.layout.Row(
                    Modifier.background(if (ri == 0) header else if (ri % 2 == 0) stripe else androidx.compose.ui.graphics.Color.Transparent),
                ) {
                    for (ci in 0 until columns) {
                        Text(
                            row.getOrElse(ci) { "" },
                            style = if (ri == 0 || ci == 0) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.width(if (ci == 0) 150.dp else 124.dp).padding(horizontal = 8.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Online (panel) article sections. §12: "Abdest ve Namaz Rehberi" (guides), "Ahlak" and "Kavramlar" (concepts) are no
 * longer separate sections; articles that editors filed under them are shown under İlmihal ([canonicalCategory]).
 */
val EDUCATION_CATEGORIES = listOf("prophets", "siyer", "ilmihal", "history", "sahabe", "faq", "kids")

fun canonicalCategory(category: String?): String =
    com.qiblio.app.domain.learning.CurriculumOutline.legacyCategories[category.orEmpty()] ?: category.orEmpty()

/** Extra lists in the education center that show other panel content types instead of articles. */
const val EDU_HADITHS = "_hadith"
const val EDU_DAYS = "_days"
val EDUCATION_EXTRA = listOf(EDU_HADITHS, EDU_DAYS)

/** CMS content type behind an education list key. */
fun educationType(key: String): String = when (key) {
    EDU_HADITHS -> "hadith"
    EDU_DAYS -> "special_day"
    else -> "article"
}

@Composable
fun hadithCollectionLabel(key: String?): String? = when (key) {
    "bukhari" -> stringResource(R.string.collection_bukhari)
    "muslim" -> stringResource(R.string.collection_muslim)
    "abudawud" -> stringResource(R.string.collection_abu_dawud)
    "tirmidhi" -> stringResource(R.string.collection_tirmidhi)
    "nasai" -> stringResource(R.string.collection_nasai)
    "ibnmajah" -> stringResource(R.string.collection_ibnmajah)
    "malik" -> stringResource(R.string.collection_malik)
    "ahmad" -> stringResource(R.string.collection_ahmad)
    else -> null
}

@Composable
fun categoryLabel(key: String): String = when (key) {
    "prophets" -> stringResource(R.string.edu_prophets)
    "siyer" -> stringResource(R.string.edu_siyer)
    "ilmihal", "guides", "ahlak", "concepts" -> stringResource(R.string.edu_ilmihal)
    "history" -> stringResource(R.string.edu_history)
    "sahabe" -> stringResource(R.string.edu_sahabe)
    "faq" -> stringResource(R.string.edu_faq)
    "siyer_mekke" -> stringResource(R.string.edu_siyer_mekke)
    "siyer_medine" -> stringResource(R.string.edu_siyer_medine)
    "ilmihal_common" -> stringResource(R.string.edu_ilmihal_common)
    "ilmihal_compare" -> stringResource(R.string.edu_ilmihal_compare)
    "ilmihal_hanafi" -> stringResource(R.string.madhhab_hanafi)
    "ilmihal_shafii" -> stringResource(R.string.madhhab_shafii)
    "ilmihal_maliki" -> stringResource(R.string.madhhab_maliki)
    "ilmihal_hanbali" -> stringResource(R.string.madhhab_hanbali)
    "caliphs" -> stringResource(R.string.edu_book_caliphs)
    EDU_HADITHS -> stringResource(R.string.edu_hadiths)
    EDU_DAYS -> stringResource(R.string.special_days)
    else -> stringResource(R.string.edu_kids)
}

// ============================================================================ education home + list + article
data class EducationUi(val configured: Boolean = true, val counts: Map<String, Int> = emptyMap(), val refreshing: Boolean = false, val error: String? = null)

@HiltViewModel
class EducationViewModel @Inject constructor(private val platform: PlatformRepository, cms: CmsDao) : ViewModel() {
    private val status = MutableStateFlow(EducationUi(configured = platform.isConfigured))
    val state: StateFlow<EducationUi> = combine(
        cms.observeType("article"), cms.observeType("hadith"), cms.observeType("special_day"), status,
    ) { articles, hadiths, days, s ->
        val counts = articles.groupBy { canonicalCategory(it.category) }.mapValues { (_, v) -> v.map { it.groupKey }.distinct().size } +
            mapOf(EDU_HADITHS to hadiths.map { it.groupKey }.distinct().size, EDU_DAYS to days.map { it.groupKey }.distinct().size)
        s.copy(counts = counts)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), status.value)

    fun refresh() = viewModelScope.launch {
        status.update { it.copy(refreshing = true, error = null) }
        val result = platform.syncContent()
        status.update { it.copy(refreshing = false, error = (result.exceptionOrNull() as? PlatformException)?.code) }
    }
}

@Composable
fun EducationScreen(
    onBack: (() -> Unit)?,
    onOpenCategory: (String) -> Unit,
    onOpenQuiz: () -> Unit,
    onOpenZakat: () -> Unit,
    onOpenLessons: (String) -> Unit,
    viewModel: EducationViewModel = hiltViewModel(),
    textbook: TextbookViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lessons by textbook.lessons.collectAsStateWithLifecycle()
    val config = rememberPlatformConfig()
    PlatformScaffold(stringResource(R.string.edu_title), onBack, actions = {
        if (state.configured) IconButton(onClick = viewModel::refresh, enabled = !state.refreshing) {
            Icon(Icons.Rounded.Refresh, stringResource(R.string.action_refresh), tint = LocalQiblioColors.current.onHeader)
        }
    }) {
        if (config.featureOn(Features.QUIZ)) item {
            WideCard(onClick = onOpenQuiz) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.ic3d_quiz), contentDescription = null, modifier = Modifier.size(42.dp)); Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.quiz_title), style = MaterialTheme.typography.titleMedium)
                        SmallCaption(stringResource(R.string.quiz_card_subtitle))
                    }
                }
            }
        }
        textbookModules(lessons, onOpenLessons)
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Icon(Icons.Rounded.Refresh, null, tint = LocalQiblioColors.current.gold)
                Spacer(Modifier.size(8.dp))
                SectionTitle(stringResource(R.string.edu_online_title))
            }
        }
        item { SmallCaption(stringResource(R.string.edu_online_note)) }
        if (!state.configured) item { ServerRequiredNotice() }
        state.error?.let { item { InfoBanner(errorText(it), tone = BannerTone.WARNING) } }
        item { InfoBanner(stringResource(R.string.edu_review_note), icon = Icons.Rounded.School) }
        items(EDUCATION_CATEGORIES + EDUCATION_EXTRA, key = { it }) { key ->
            val count = state.counts[key] ?: 0
            WideCard(onClick = if (count > 0) ({ onOpenCategory(key) }) else null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(categoryLabel(key), style = MaterialTheme.typography.titleMedium)
                        SmallCaption(if (count > 0) stringResource(R.string.edu_count, count) else stringResource(R.string.edu_none_yet))
                    }
                }
            }
        }
        item {
            WideCard(onClick = onOpenZakat) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.ic3d_zakat), contentDescription = null, modifier = Modifier.size(42.dp)); Spacer(Modifier.size(12.dp))
                    Text(stringResource(R.string.zakat_title), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@HiltViewModel
class ArticleListViewModel @Inject constructor(
    savedState: SavedStateHandle,
    cms: CmsDao,
    settings: SettingsRepository,
    private val platform: PlatformRepository,
) : ViewModel() {
    val category: String = savedState.get<String>("category").orEmpty()
    private val type = educationType(category)

    /** Items with their parsed fields; articles are filtered by section, hadiths and special days are listed whole. */
    val items: StateFlow<List<Pair<CmsItemEntity, JsonObject>>> = combine(cms.observeType(type), settings.settings) { all, s ->
        val pool = if (type == "article") all.filter { canonicalCategory(it.category) == category } else all
        resolveGroups(pool, s.language.tag)
            .map { it to platform.parseData(it) }
            .sortedWith(compareBy({ orderOf(it.second) }, { it.first.title }))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun orderOf(data: JsonObject): Int = when (type) {
        "special_day" -> (data.int("hijri_month") ?: 99) * 100 + (data.int("hijri_day") ?: 99)
        else -> data.int("order") ?: 9999
    }
}

@Composable
fun ArticleListScreen(onBack: () -> Unit, onOpenArticle: (Int) -> Unit, viewModel: ArticleListViewModel = hiltViewModel()) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    PlatformScaffold(categoryLabel(viewModel.category), onBack) {
        if (items.isEmpty()) item { EmptyState(stringResource(R.string.edu_none_yet), stringResource(R.string.edu_review_note), Icons.Rounded.School) }
        items(items, key = { it.first.id }) { (item, data) ->
            WideCard(onClick = { onOpenArticle(item.id) }) {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                val subtitle = when (item.type) {
                    "hadith" -> listOfNotNull(hadithCollectionLabel(data.str("collection")), data.str("number")).joinToString(" ")
                        .ifBlank { null }
                    else -> (data.str("summary") ?: data.str("description"))?.replace("\n", " ")?.let { if (it.length > 160) it.take(157) + "…" else it }
                }
                subtitle?.let { SmallCaption(it) }
            }
        }
    }
}

@HiltViewModel
class ArticleViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val cms: CmsDao,
    private val platform: PlatformRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _view = MutableStateFlow<CmsView?>(null)
    val view: StateFlow<CmsView?> = _view.asStateFlow()

    init {
        viewModelScope.launch {
            val requested = cms.byId(savedState.get<Int>("id") ?: 0) ?: return@launch
            val lang = settings.current().language.tag
            val item = resolveLanguage(cms.group(requested.type, requested.groupKey), lang) ?: requested
            _view.value = CmsView(item, platform.parseData(item), platform.parseSources(item), item.lang != lang)
        }
    }
}

/** Renders any published panel item (article, dua, hadith, special day) field by field. */
@Composable
fun CmsBody(v: CmsView) {
    val d = v.data
    d.str("arabic")?.let { ArabicText(it, scale = 1.05f); Spacer(Modifier.height(6.dp)) }
    d.str("transliteration")?.let { Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant) }
    d.str("translation")?.let { Spacer(Modifier.height(6.dp)); Text(it, style = MaterialTheme.typography.bodyLarge) }
    d.str("summary")?.let { Text(it, style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic)); Spacer(Modifier.height(8.dp)) }
    d.str("body")?.let { MarkupText(it) }
    d.str("description")?.let { MarkupText(it) }
    d.str("explanation")?.let { Text(stringResource(R.string.ayah_explanation), style = MaterialTheme.typography.titleSmall); MarkupText(it) }
    d.str("worship")?.let { Text(stringResource(R.string.day_worship), style = MaterialTheme.typography.titleSmall); MarkupText(it) }
    when (d.str("context_status")) {
        "unknown" -> SmallCaption(stringResource(R.string.hadith_context_unknown))
        "known", "disputed" -> {
            Text(stringResource(R.string.ayah_context), style = MaterialTheme.typography.titleSmall)
            MarkupText(d.str("context").orEmpty())
            if (d.str("context_status") == "disputed") SmallCaption(stringResource(R.string.hadith_context_disputed))
        }
        else -> d.str("context")?.let { Text(stringResource(R.string.ayah_context), style = MaterialTheme.typography.titleSmall); MarkupText(it) }
    }
    d.str("grade")?.let { grade ->
        val label = when (grade) {
            "sahih" -> stringResource(R.string.grade_sahih); "hasan" -> stringResource(R.string.grade_hasan)
            "daif" -> stringResource(R.string.grade_daif); "mawdu" -> stringResource(R.string.grade_mawdu)
            "disputed" -> stringResource(R.string.grade_disputed); else -> stringResource(R.string.grade_not_graded)
        }
        Text(stringResource(R.string.hadith_grade_line, label, d.str("grade_source") ?: "—"), style = MaterialTheme.typography.labelLarge)
        if (grade in setOf("daif", "mawdu", "disputed")) InfoBanner(stringResource(R.string.hadith_weak_warning), tone = BannerTone.WARNING)
    }
    d.str("scholars")?.let { Text(stringResource(R.string.hadith_scholars), style = MaterialTheme.typography.titleSmall); MarkupText(it) }
    d.str("note")?.let { SmallCaption(it) }
    val collection = hadithCollectionLabel(d.str("collection"))
    listOfNotNull(d.str("reference"), d.str("number")?.let { n -> if (collection != null) "$collection $n" else n }).firstOrNull()?.let {
        SmallCaption(stringResource(R.string.source) + ": " + it)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ArticleScreen(onBack: () -> Unit, onOpenAyah: (Int, Int) -> Unit, viewModel: ArticleViewModel = hiltViewModel()) {
    val view by viewModel.view.collectAsStateWithLifecycle()
    val v = view
    PlatformScaffold(v?.item?.title ?: stringResource(R.string.edu_title), onBack) {
        if (v == null) return@PlatformScaffold
        if (v.fallback || v.item.machineTranslation) item { LanguageNotice(v.item.lang, v.item.machineTranslation) }
        item { WideCard { CmsBody(v) } }
        val steps = v.data.steps("steps")
        if (steps.isNotEmpty()) item {
            WideCard {
                SectionTitle(stringResource(R.string.edu_steps))
                steps.forEachIndexed { i, (title, text) ->
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp)) {
                            Text("${i + 1}", color = MaterialTheme.colorScheme.onPrimary, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 5.dp))
                        }
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleSmall)
                            Text(text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        v.data.str("madhhab_note")?.let { note ->
            item { WideCard { SectionTitle(stringResource(R.string.edu_madhhab)); MarkupText(note) } }
        }
        val refs = v.data.strings("quran_refs")
        if (refs.isNotEmpty()) item {
            WideCard {
                SectionTitle(stringResource(R.string.edu_related_ayahs))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    refs.forEach { ref ->
                        val (s, a) = ref.split(":").map { it.toIntOrNull() ?: 1 }.let { it[0] to it.getOrElse(1) { 1 } }
                        OutlinedButton(onClick = { onOpenAyah(s, a) }) { Text(ref) }
                    }
                }
            }
        }
        item { WideCard { SourcesBlock(v.sources) } }
    }
}

// ============================================================================ ayah study (tafsir, word meanings, nüzul)
data class AyahStudyUi(
    val surah: Int = 1,
    val ayah: Int = 1,
    val view: AyahView? = null,
    val surahName: String = "",
    val meccan: Boolean? = null,
    val note: CmsView? = null,
    val tafsirNotes: List<CmsView> = emptyList(),
    val work: TafsirWork = TafsirWork.JALALAYN,
    val tafsir: String? = null,
    val tafsirLoading: Boolean = false,
    val tafsirError: Boolean = false,
    val words: List<WordDto>? = null,
    val wordsError: String? = null,
    val wordsLoading: Boolean = false,
    val wordsLocked: Boolean = false,
    /** Word meanings need the server's Quran Foundation access and the panel switch to be on. */
    val wordsAvailable: Boolean = false,
    val activeHatimId: Long? = null,
    val hatimMessage: Boolean = false,
    val language: AppLanguage = AppLanguage.DEFAULT,
)

@HiltViewModel
class AyahStudyViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val quran: QuranRepository,
    private val settings: SettingsRepository,
    private val cms: CmsDao,
    private val platform: PlatformRepository,
    private val tafsirs: TafsirRepository,
    private val personal: PersonalRepository,
    private val hatimDao: HatimDao,
    private val gate: PremiumGate,
) : ViewModel() {
    private val surah = (savedState.get<Int>("surah") ?: 1).coerceIn(1, QuranMeta.SURAH_COUNT)
    private val ayah = (savedState.get<Int>("ayah") ?: 1).coerceIn(1, QuranMeta.ayahCount(surah))
    private val _state = MutableStateFlow(AyahStudyUi(surah, ayah))
    val state: StateFlow<AyahStudyUi> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val s = settings.current()
            val lang = s.language.tag
            val view = quran.ayahsFor(QuranRef(surah, ayah), s.quran.copy(showTranslation = true, showTransliteration = true)).firstOrNull()
            val info = quran.surah(surah)
            val note = resolveLanguage(cms.group("ayah_note", "ayah-$surah-$ayah"), lang)?.let {
                CmsView(it, platform.parseData(it), platform.parseSources(it), it.lang != lang)
            }
            val tafsirNotes = resolveGroups(cms.byType("tafsir"), lang).mapNotNull { item ->
                val d = platform.parseData(item)
                val from = d.int("ayah_from") ?: 0
                val to = d.int("ayah_to") ?: 0
                if (d.int("surah") == surah && ayah in from..to) CmsView(item, d, platform.parseSources(item), item.lang != lang) else null
            }
            val locked = gate.status.first().isLocked(PremiumGate.WORD_MEANINGS)
            val config = platform.currentConfig()
            val wordsAvailable = platform.isConfigured && config?.wordMeaningsAvailable == true && config.featureOn(Features.WORD_MEANINGS)
            val hatim = hatimDao.all().firstOrNull { it.completedDate == null }?.id
            _state.update {
                it.copy(view = view, surahName = info?.nameLatin ?: QuranMeta.turkishNames.getOrElse(surah - 1) { "" }, meccan = info?.isMeccan,
                    note = note, tafsirNotes = tafsirNotes, wordsLocked = locked, wordsAvailable = wordsAvailable, activeHatimId = hatim, language = s.language)
            }
            loadTafsir(TafsirWork.JALALAYN)
        }
    }

    fun loadTafsir(work: TafsirWork) = viewModelScope.launch {
        _state.update { it.copy(work = work, tafsirLoading = true, tafsir = null, tafsirError = false) }
        val result = tafsirs.tafsir(work, surah, ayah)
        _state.update { it.copy(tafsirLoading = false, tafsir = result.getOrNull(), tafsirError = result.isFailure) }
    }

    fun loadWords() = viewModelScope.launch {
        if (_state.value.wordsLocked || !_state.value.wordsAvailable) return@launch
        _state.update { it.copy(wordsLoading = true, wordsError = null) }
        val result = platform.words(surah, ayah, settings.current().language.tag)
        _state.update { it.copy(wordsLoading = false, words = result.getOrNull()?.words, wordsError = (result.exceptionOrNull() as? PlatformException)?.code) }
    }

    fun markHatim() = viewModelScope.launch {
        val id = _state.value.activeHatimId ?: return@launch
        val page = _state.value.view?.page ?: return@launch
        personal.readUntil(id, page)
        _state.update { it.copy(hatimMessage = true) }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AyahStudyScreen(onBack: () -> Unit, onOpenReader: (Int, Int) -> Unit, onOpenPremium: () -> Unit, viewModel: AyahStudyViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PlatformScaffold(stringResource(R.string.ayah_study_title), onBack, subtitle = "${state.surahName} ${state.surah}:${state.ayah}") {
        item {
            WideCard {
                state.view?.let { v ->
                    ArabicText(v.arabic, scale = 1.1f)
                    v.transliteration?.let { Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    v.translation?.let { Spacer(Modifier.height(6.dp)); Text(it, style = MaterialTheme.typography.bodyLarge) }
                    SmallCaption(stringResource(R.string.ayah_translation_label))
                } ?: SmallCaption(stringResource(R.string.quran_download_waiting))
                Spacer(Modifier.height(8.dp))
                val type = when (state.meccan) { true -> stringResource(R.string.surah_meccan); false -> stringResource(R.string.surah_medinan); null -> "" }
                SmallCaption(stringResource(R.string.ayah_info_line, type, RevelationOrder.of(state.surah), state.view?.juz ?: 0, state.view?.page ?: 0))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedButton(onClick = { onOpenReader(state.surah, state.ayah) }) { Text(stringResource(R.string.action_read)) }
                    if (state.activeHatimId != null && state.view != null) {
                        OutlinedButton(onClick = viewModel::markHatim) { Text(stringResource(R.string.hatim_mark_here, state.view?.page ?: 0)) }
                    }
                }
                if (state.hatimMessage) SmallCaption(stringResource(R.string.hatim_saved))
            }
        }
        item {
            WideCard {
                SectionTitle(stringResource(R.string.ayah_explanation))
                val note = state.note
                if (note == null) {
                    SmallCaption(stringResource(R.string.ayah_no_explanation))
                } else {
                    if (note.fallback || note.item.machineTranslation) LanguageNotice(note.item.lang, note.item.machineTranslation)
                    note.data.str("explanation")?.let { MarkupText(it) }
                    note.data.str("tafsir_summary")?.let { Text(stringResource(R.string.ayah_tafsir_summary), style = MaterialTheme.typography.titleSmall); MarkupText(it) }
                    note.data.str("context")?.let { Text(stringResource(R.string.ayah_context), style = MaterialTheme.typography.titleSmall); MarkupText(it) }
                }
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.ayah_nuzul), style = MaterialTheme.typography.titleSmall)
                when (note?.data?.str("nuzul_status")) {
                    "known" -> MarkupText(note.data.str("nuzul").orEmpty())
                    "disputed" -> { MarkupText(note.data.str("nuzul").orEmpty()); SmallCaption(stringResource(R.string.ayah_nuzul_disputed)) }
                    else -> SmallCaption(stringResource(R.string.ayah_nuzul_unknown))
                }
                note?.let { SourcesBlock(it.sources) }
            }
        }
        item {
            WideCard {
                SectionTitle(stringResource(R.string.ayah_words))
                when {
                    !state.wordsAvailable -> InfoBanner(stringResource(R.string.ayah_words_unavailable))
                    state.wordsLocked -> InfoBanner(stringResource(R.string.premium_feature_locked), tone = BannerTone.WARNING, icon = Icons.Rounded.Lock,
                        actionLabel = stringResource(R.string.premium_title), onAction = onOpenPremium)
                    state.words == null -> {
                        state.wordsError?.let { InfoBanner(errorText(it), tone = BannerTone.WARNING) }
                        TextButton(onClick = viewModel::loadWords, enabled = !state.wordsLoading) { Text(stringResource(R.string.ayah_words_load)) }
                    }
                    else -> {
                        val words = state.words.orEmpty()
                        words.forEach { w ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(w.meaning.orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                ArabicText(w.arabic.orEmpty(), scale = 0.8f)
                            }
                        }
                        val languages = words.mapNotNull { it.meaningLanguage }.distinct()
                        if (languages.isNotEmpty()) SmallCaption(stringResource(R.string.ayah_words_language, languages.joinToString()))
                        SmallCaption(stringResource(R.string.ayah_words_source))
                    }
                }
            }
        }
        item {
            WideCard {
                SectionTitle(stringResource(R.string.ayah_tafsir))
                SmallCaption(stringResource(R.string.ayah_tafsir_note))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TafsirWork.entries.forEach { w -> FilterChip(selected = w == state.work, onClick = { viewModel.loadTafsir(w) }, label = { Text(w.author) }) }
                }
                when {
                    state.tafsirLoading -> SmallCaption(stringResource(R.string.loading))
                    state.tafsirError -> SmallCaption(stringResource(R.string.ayah_tafsir_error))
                    state.tafsir.isNullOrBlank() -> SmallCaption(stringResource(R.string.ayah_tafsir_empty))
                    else -> ArabicText(state.tafsir.orEmpty(), scale = 0.75f)
                }
                SmallCaption(stringResource(R.string.ayah_tafsir_attribution, state.work.title, state.work.author, state.work.diedHijri))
            }
        }
        items(state.tafsirNotes, key = { it.item.id }) { t ->
            WideCard {
                SectionTitle(t.data.str("work") ?: t.item.title)
                t.data.str("author")?.let { SmallCaption(it) }
                if (t.fallback) LanguageNotice(t.item.lang, t.item.machineTranslation)
                t.data.str("text")?.let { MarkupText(it) }
                t.data.str("translator")?.let { SmallCaption(stringResource(R.string.ayah_translator, it)) }
                t.data.str("license")?.let { SmallCaption(it) }
                SourcesBlock(t.sources)
            }
        }
    }
}

// ============================================================================ dua categories
@Composable
fun duaCategoryLabel(key: String): String = when (key) {
    "morning" -> stringResource(R.string.duacat_morning)
    "evening" -> stringResource(R.string.duacat_evening)
    "meals" -> stringResource(R.string.duacat_meals)
    "travel" -> stringResource(R.string.duacat_travel)
    "sleep" -> stringResource(R.string.duacat_sleep)
    "illness" -> stringResource(R.string.duacat_illness)
    "protection" -> stringResource(R.string.duacat_protection)
    "after_prayer" -> stringResource(R.string.duacat_after_prayer)
    "peace_patience" -> stringResource(R.string.duacat_peace_patience)
    "parents" -> stringResource(R.string.duacat_parents)
    "family" -> stringResource(R.string.duacat_family)
    "abundance" -> stringResource(R.string.duacat_abundance)
    "prophets" -> stringResource(R.string.duacat_prophets)
    else -> stringResource(R.string.duacat_daily_life)
}

data class DuaRow(val id: String, val title: String, val subtitle: String?)

@HiltViewModel
class DuaCategoriesViewModel @Inject constructor(
    private val duas: DuaRepository,
    private val settings: SettingsRepository,
    cms: CmsDao,
    private val platform: PlatformRepository,
) : ViewModel() {
    val category = MutableStateFlow("morning")
    private val catalogRows = MutableStateFlow<Map<String, DuaRow>>(emptyMap())

    val rows: StateFlow<Pair<List<DuaRow>, List<CmsItemEntity>>> = combine(category, catalogRows, cms.observeType("dua"), settings.settings) { cat, rows, cmsItems, s ->
        DuaCategories.map[cat].orEmpty().mapNotNull { rows[it] } to
            resolveGroups(cmsItems.filter { it.category == cat }, s.language.tag)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<DuaRow>() to emptyList())

    init {
        viewModelScope.launch {
            val s = settings.current()
            val ids = DuaCategories.map.values.flatten().toSet()
            catalogRows.value = ids.mapNotNull { id -> DuaCatalog.byId(id) }.associate { dua ->
                val view = runCatching { duas.resolve(dua, s) }.getOrNull()
                val title = view?.meaning?.take(90) ?: view?.transliteration?.take(90) ?: dua.id
                val ref = dua.quran.firstOrNull()?.let { "${QuranMeta.turkishNames.getOrElse(it.surah - 1) { "" }} ${it.surah}:${it.fromAyah}" }
                dua.id to DuaRow(dua.id, title, ref)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun DuaCategoriesScreen(onBack: () -> Unit, onOpenDua: (String) -> Unit, onOpenArticle: (Int) -> Unit, viewModel: DuaCategoriesViewModel = hiltViewModel()) {
    val selected by viewModel.category.collectAsStateWithLifecycle()
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    PlatformScaffold(stringResource(R.string.duacat_title), onBack) {
        item {
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DuaCategories.map.keys.forEach { key -> FilterChip(selected = key == selected, onClick = { viewModel.category.value = key }, label = { Text(duaCategoryLabel(key)) }) }
            }
        }
        items(rows.first, key = { it.id }) { row ->
            WideCard(onClick = { onOpenDua(row.id) }) {
                Text(row.title, style = MaterialTheme.typography.bodyLarge)
                row.subtitle?.let { SmallCaption(it) }
            }
        }
        if (rows.second.isNotEmpty()) item { SectionTitle(stringResource(R.string.duacat_from_panel)) }
        items(rows.second, key = { "cms_${it.id}" }) { item ->
            WideCard(onClick = { onOpenArticle(item.id) }) {
                Text(item.title, style = MaterialTheme.typography.bodyLarge)
                SmallCaption(stringResource(R.string.duacat_reviewed))
            }
        }
    }
}
