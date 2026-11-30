package com.qiblio.app.ui.platform

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.qiblio.app.R
import com.qiblio.app.data.platform.PlatformPrefs
import com.qiblio.app.data.platform.SourceDto
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.QiblioTopBar
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import com.qiblio.app.data.platform.ConfigDto
import com.qiblio.app.data.platform.PlatformRepository
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue

object PlatformRoutes {
    const val MOSQUES = "mosques"
    const val EDUCATION = "education"
    const val ARTICLES = "education/{category}"
    fun articles(category: String) = "education/$category"
    const val ARTICLE = "article/{id}"
    fun article(id: Int) = "article/$id"
    const val QUIZ = "quiz"
    const val LESSONS = "lessons/{category}"
    const val LESSON = "lesson/{id}"
    const val CONTRIBUTORS = "contributors"
    const val MEVLID = "mevlid"
    const val ZAKAT = "zakat"
    const val KAZA = "kaza"
    const val HATIM = "hatim"
    const val GOALS = "goals"
    const val WORSHIP_STATS = "worship_stats"
    const val ANNOUNCEMENTS = "announcements"
    const val ACCOUNT = "account"
    const val PREMIUM = "premium"
    const val FEEDBACK = "feedback"
    const val ADHAN = "adhan_settings"
    const val DISPLAY = "display_settings"
    const val SEARCH = "search"
    const val DUA_CATEGORIES = "dua_categories"
    const val AYAH_STUDY = "ayah_study/{surah}/{ayah}"
    fun ayahStudy(surah: Int, ayah: Int) = "ayah_study/$surah/$ayah"
    fun lessons(category: String) = "lessons/$category"
    fun lesson(id: String) = "lesson/$id"
}

/** Routes of the Qıblio platform features (added in v2). [openReader], [openDua] and [openTesbih] reuse v1 screens. */
fun NavGraphBuilder.platformGraph(
    nav: NavHostController,
    openReader: (Int, Int) -> Unit,
    openDua: (String) -> Unit,
    openTesbih: () -> Unit,
) {
    val back: () -> Unit = { nav.popBackStack() }
    composable(PlatformRoutes.MOSQUES) { MosqueScreen(onBack = back) }
    // The Education Center is a bottom navigation tab (no back arrow there).
    composable(PlatformRoutes.EDUCATION) {
        EducationScreen(onBack = null, onOpenCategory = { nav.navigate(PlatformRoutes.articles(it)) },
            onOpenQuiz = { nav.navigate(PlatformRoutes.QUIZ) }, onOpenZakat = { nav.navigate(PlatformRoutes.ZAKAT) },
            onOpenLessons = { nav.navigate(PlatformRoutes.lessons(it)) })
    }
    composable(PlatformRoutes.LESSONS, arguments = listOf(navArgument("category") { type = NavType.StringType })) { entry ->
        val category = entry.arguments?.getString("category").orEmpty()
        // §8–§11 textbook modules (prophets, siyer, four-madhhab ilmihal, caliphs); other keys keep the plain list
        if (category in Textbook.modules) {
            TextbookModuleScreen(category, onBack = back, onOpenLesson = { nav.navigate(PlatformRoutes.lesson(it)) })
        } else {
            LessonListScreen(onBack = back, onOpenLesson = { nav.navigate(PlatformRoutes.lesson(it)) })
        }
    }
    composable(PlatformRoutes.LESSON, arguments = listOf(navArgument("id") { type = NavType.StringType })) {
        LessonScreen(onBack = back, onOpenAyah = openReader)
    }
    composable(PlatformRoutes.CONTRIBUTORS) { ContributorsScreen(onBack = back) }
    composable(PlatformRoutes.MEVLID) { MevlidScreen(onBack = back, onOpenPremium = { nav.navigate(PlatformRoutes.PREMIUM) }) }
    composable(PlatformRoutes.ARTICLES, arguments = listOf(navArgument("category") { type = NavType.StringType })) {
        ArticleListScreen(onBack = back, onOpenArticle = { nav.navigate(PlatformRoutes.article(it)) })
    }
    composable(PlatformRoutes.ARTICLE, arguments = listOf(navArgument("id") { type = NavType.IntType })) {
        ArticleScreen(onBack = back, onOpenAyah = openReader)
    }
    composable(PlatformRoutes.QUIZ) { QuizScreen(onBack = back) }
    composable(PlatformRoutes.ZAKAT) { ZakatScreen(onBack = back) }
    composable(PlatformRoutes.KAZA) { KazaScreen(onBack = back) }
    composable(PlatformRoutes.HATIM) { HatimScreen(onBack = back, onOpenReader = openReader, onOpenPremium = { nav.navigate(PlatformRoutes.PREMIUM) }) }
    composable(PlatformRoutes.GOALS) { GoalsScreen(onBack = back) }
    composable(PlatformRoutes.WORSHIP_STATS) { WorshipStatsScreen(onBack = back, onOpenTesbih = openTesbih) }
    composable(PlatformRoutes.ANNOUNCEMENTS) { AnnouncementsScreen(onBack = back) }
    composable(PlatformRoutes.ACCOUNT) { AccountScreen(onBack = back, onOpenPremium = { nav.navigate(PlatformRoutes.PREMIUM) }) }
    composable(PlatformRoutes.PREMIUM) { PremiumScreen(onBack = back, onOpenAccount = { nav.navigate(PlatformRoutes.ACCOUNT) }) }
    composable(PlatformRoutes.FEEDBACK) { FeedbackScreen(onBack = back) }
    composable(PlatformRoutes.ADHAN) { AdhanSettingsScreen(onBack = back) }
    composable(PlatformRoutes.DISPLAY) { DisplaySettingsScreen(onBack = back) }
    composable(PlatformRoutes.SEARCH) {
        GlobalSearchScreen(onBack = back, onOpenAyah = openReader, onOpenDua = openDua,
            onOpenArticle = { nav.navigate(PlatformRoutes.article(it)) }, onOpenRoute = { nav.navigate(it) })
    }
    composable(PlatformRoutes.DUA_CATEGORIES) { DuaCategoriesScreen(onBack = back, onOpenDua = openDua, onOpenArticle = { nav.navigate(PlatformRoutes.article(it)) }) }
    composable(
        PlatformRoutes.AYAH_STUDY,
        arguments = listOf(navArgument("surah") { type = NavType.IntType }, navArgument("ayah") { type = NavType.IntType }),
    ) {
        AyahStudyScreen(onBack = back, onOpenReader = openReader, onOpenPremium = { nav.navigate(PlatformRoutes.PREMIUM) })
    }
}

/** Global platform values needed above the navigation graph (in-app text size). */
@HiltViewModel
class PlatformRootViewModel @Inject constructor(prefs: PlatformPrefs) : ViewModel() {
    val fontScale: StateFlow<Float> = prefs.state.map { it.fontScale }.stateIn(viewModelScope, SharingStarted.Eagerly, 1f)
}

/** Server configuration (feature switches, maintenance notice) for screens outside the platform graph. */
@HiltViewModel
class FeatureFlagsViewModel @Inject constructor(platform: PlatformRepository) : ViewModel() {
    val config: StateFlow<ConfigDto?> = platform.config.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

/** The cached server configuration; null when no server is configured or nothing was downloaded yet. */
@Composable
fun rememberPlatformConfig(): ConfigDto? {
    val vm: FeatureFlagsViewModel = hiltViewModel()
    val config by vm.config.collectAsStateWithLifecycle()
    return config
}

// ---------------------------------------------------------------------------- shared building blocks
@Composable
fun PlatformScaffold(
    title: String,
    onBack: (() -> Unit)?,
    subtitle: String? = null,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = title, onBack = onBack, subtitle = subtitle, actions = actions)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** Card limited to a comfortable reading width on tablets and desktops. */
@Composable
fun WideCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Constrained(modifier) { QiblioCard(onClick = onClick, content = content) }
}

@Composable
fun SourcesBlock(sources: List<SourceDto>) {
    if (sources.isEmpty()) return
    val uri = LocalUriHandler.current
    Text(stringResource(R.string.sources_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
    sources.forEach { s ->
        val label = buildString {
            append("• ").append(s.title)
            if (s.note.isNotBlank()) append(" (").append(s.note).append(")")
        }
        Text(
            label,
            style = MaterialTheme.typography.bodySmall.copy(textDecoration = if (s.url.isNotBlank()) TextDecoration.Underline else null),
            color = if (s.url.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = if (s.url.startsWith("https://")) Modifier.clickable { runCatching { uri.openUri(s.url) } } else Modifier,
        )
    }
}

/** Shown when the content is not available in the app language: the original language is named, never hidden. */
@Composable
fun LanguageNotice(itemLang: String, machineTranslation: Boolean) {
    val name = java.util.Locale.forLanguageTag(itemLang).let { it.getDisplayLanguage(it) }.replaceFirstChar { it.uppercase() }
    if (machineTranslation) {
        InfoBanner(stringResource(R.string.content_machine_translation), tone = BannerTone.WARNING, icon = Icons.Rounded.Translate)
    }
    InfoBanner(stringResource(R.string.content_language_fallback, name), icon = Icons.Rounded.Translate)
}

@Composable
fun ServerRequiredNotice() {
    InfoBanner(stringResource(R.string.platform_server_not_configured), icon = Icons.Rounded.Info)
}

@Composable
fun NumberInput(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, decimal: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || (decimal && (it == ',' || it == '.')) }.take(14)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Minimal accessible bar chart; [labels] are announced through the content description of the card. */
@Composable
fun BarChart(values: List<Float>, labels: List<String>, modifier: Modifier = Modifier, highlightLast: Boolean = true) {
    val primary = MaterialTheme.colorScheme.primary
    val gold = LocalQiblioColors.current.gold
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            if (values.isEmpty()) return@Canvas
            val max = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
            val slot = size.width / values.size
            val barWidth = (slot * 0.62f).coerceAtLeast(2f)
            values.forEachIndexed { i, v ->
                val x = i * slot + (slot - barWidth) / 2
                drawRoundRect(track, Offset(x, 0f), Size(barWidth, size.height), CornerRadius(6f, 6f))
                val h = size.height * (v / max)
                drawRoundRect(if (highlightLast && i == values.lastIndex) gold else primary, Offset(x, size.height - h), Size(barWidth, h), CornerRadius(6f, 6f))
            }
        }
        if (labels.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(labels.first(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(labels.last(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Maps server / network error codes to user-facing messages. */
@Composable
fun errorText(code: String?): String = when (code) {
    null -> ""
    "network" -> stringResource(R.string.error_network)
    "invalid_credentials" -> stringResource(R.string.account_error_credentials)
    "email_taken" -> stringResource(R.string.account_error_email_taken)
    "weak_password" -> stringResource(R.string.account_error_weak_password)
    "locked", "rate_limited" -> stringResource(R.string.account_error_rate_limited)
    "server_not_configured" -> stringResource(R.string.platform_server_not_configured)
    "not_logged_in", "unauthorized" -> stringResource(R.string.account_login_required)
    "word_meanings_not_configured" -> stringResource(R.string.words_not_configured)
    "premium_required" -> stringResource(R.string.premium_feature_locked)
    "group_required" -> stringResource(R.string.mevlid_locked_group)
    "access_unavailable" -> stringResource(R.string.mevlid_access_unavailable)
    else -> stringResource(R.string.error_generic_code, code)
}
