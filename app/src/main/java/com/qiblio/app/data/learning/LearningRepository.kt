package com.qiblio.app.data.learning

import android.content.Context
import com.qiblio.app.R
import com.qiblio.app.core.LocaleHelper
import com.qiblio.app.data.catalog.EsmaCatalog
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.platform.CmsDao
import com.qiblio.app.data.platform.PlatformRepository
import com.qiblio.app.domain.learning.QuizCategory
import com.qiblio.app.domain.learning.QuizGenerator
import com.qiblio.app.domain.learning.QuizOrigin
import com.qiblio.app.domain.learning.QuizQuestion
import com.qiblio.app.domain.learning.QuizSelector
import com.qiblio.app.domain.quran.QuranMeta
import com.qiblio.app.ui.platform.int
import com.qiblio.app.ui.platform.resolveGroups
import com.qiblio.app.ui.platform.str
import com.qiblio.app.ui.platform.strings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

@Serializable
private data class LessonPack(val version: Int, val lang: String, val lessons: List<LessonJson>)

@Serializable
private data class LessonJson(
    val id: String,
    val category: String,
    val order: Int = 0,
    val title: String,
    val summary: String = "",
    val body: String,
    val madhhab: String = "",
    val sources: List<SourceJson> = emptyList(),
    val quran_refs: List<String> = emptyList(),
)

@Serializable
data class SourceJson(val title: String, val note: String = "")

@Serializable
private data class QuizPack(val version: Int, val lang: String, val questions: List<QuestionJson>)

@Serializable
private data class QuestionJson(val id: String, val c: String, val q: String, val o: List<String>, val a: Int, val e: String = "", val s: String)

/** A lesson of the offline curriculum, ready for display. */
data class Lesson(
    val id: String,
    val category: String,
    val title: String,
    val summary: String,
    val body: String,
    val madhhabNote: String,
    val sources: List<SourceJson>,
    val quranRefs: List<Pair<Int, Int>>,
    /** Language of the text (the bundled curriculum is Turkish; other languages see it labelled). */
    val lang: String,
)

/** One answer of a stored attempt. */
data class AnswerRow(
    val position: Int,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val chosenIndex: Int,
    val category: QuizCategory?,
    val source: String,
) {
    val isCorrect: Boolean get() = chosenIndex == correctIndex
}

/**
 * Education Center data: the bundled curriculum and quiz pool (imported from the APK assets into
 * [LearningDatabase] on first use and whenever the bundled pack version changes), questions generated
 * from verified metadata, questions published in the panel, and the user's test history.
 */
@Singleton
class LearningRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: LearningDao,
    private val cms: CmsDao,
    private val platform: PlatformRepository,
    private val settings: SettingsRepository,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val importLock = Mutex()
    private val stringList = ListSerializer(String.serializer())
    private val sourceList = ListSerializer(SourceJson.serializer())

    /** Imports the bundled packs when they are missing or older than the APK's copy. Safe to call often. */
    suspend fun ensureImported() = withContext(Dispatchers.IO) {
        importLock.withLock {
            importLessons()
            importQuestions()
        }
    }

    private suspend fun importLessons() {
        val pack = readAsset("learning/lessons_tr.json")?.let { json.decodeFromString(LessonPack.serializer(), it) } ?: return
        val name = "lessons_${pack.lang}"
        if ((dao.pack(name)?.version ?: 0) >= pack.version) return
        dao.replaceLessons(pack.lang, pack.lessons.map {
            LessonEntity(
                id = it.id, lang = pack.lang, category = it.category, sortOrder = it.order, title = it.title,
                summary = it.summary, body = it.body, madhhabNote = it.madhhab,
                sourcesJson = json.encodeToString(sourceList, it.sources),
                quranRefsJson = json.encodeToString(stringList, it.quran_refs), packVersion = pack.version,
            )
        })
        dao.savePack(PackInfoEntity(name, pack.version, System.currentTimeMillis()))
    }

    private suspend fun importQuestions() {
        val pack = readAsset("learning/quiz_tr.json")?.let { json.decodeFromString(QuizPack.serializer(), it) } ?: return
        val name = "quiz_${pack.lang}"
        if ((dao.pack(name)?.version ?: 0) >= pack.version) return
        dao.replaceQuestions(pack.lang, pack.questions.map {
            QuizQuestionEntity(
                id = it.id, lang = pack.lang, category = it.c, prompt = it.q, optionsJson = json.encodeToString(stringList, it.o),
                correctIndex = it.a, explanation = it.e, source = it.s, packVersion = pack.version,
            )
        })
        dao.savePack(PackInfoEntity(name, pack.version, System.currentTimeMillis()))
    }

    private fun readAsset(path: String): String? =
        runCatching { context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() } }.getOrNull()

    // ------------------------------------------------------------------ curriculum
    /** The bundled curriculum; it is written in Turkish, so every language sees the Turkish lessons. */
    fun lessons(): Flow<List<Lesson>> = dao.observeLessons(CURRICULUM_LANG)
        .onStart { ensureImported() }
        .map { list -> list.map { it.toLesson() } }

    suspend fun lesson(id: String): Lesson? = withContext(Dispatchers.IO) { ensureImported(); dao.lesson(id)?.toLesson() }

    private fun LessonEntity.toLesson() = Lesson(
        id = id, category = category, title = title, summary = summary, body = body, madhhabNote = madhhabNote,
        sources = runCatching { json.decodeFromString(sourceList, sourcesJson) }.getOrDefault(emptyList()),
        quranRefs = runCatching { json.decodeFromString(stringList, quranRefsJson) }.getOrDefault(emptyList()).mapNotNull { ref ->
            val parts = ref.split(':')
            val s = parts.getOrNull(0)?.toIntOrNull()
            val a = parts.getOrNull(1)?.toIntOrNull()
            if (s != null && a != null && QuranMeta.isValid(s, a)) s to a else null
        },
        lang = lang,
    )

    // ------------------------------------------------------------------ quiz
    /** Language of the quiz pool: Turkish has the full pool, every other language the English one. */
    fun quizLanguage(appLanguage: String): String = if (appLanguage == "tr") "tr" else "en"

    suspend fun quizPool(appLanguage: String): List<QuizQuestion> = withContext(Dispatchers.IO) {
        ensureImported()
        val lang = quizLanguage(appLanguage)
        val localized = LocaleHelper.localizedContext(context, settings.current().language)
        val months = runCatching { localized.resources.getStringArray(R.array.hijri_months).toList() }.getOrDefault(emptyList())
            .takeIf { it.size == 12 } ?: emptyList()
        val surahNames = if (lang == "tr") QuranMeta.turkishNames else QuizGenerator.ENGLISH_SURAH_NAMES
        val generated = if (months.size == 12) QuizGenerator.generate(lang, surahNames, months, EsmaCatalog.names) else emptyList()
        val bundled = dao.questions(lang).mapNotNull { e ->
            val category = QuizCategory.fromKey(e.category) ?: return@mapNotNull null
            val options = runCatching { json.decodeFromString(stringList, e.optionsJson) }.getOrNull() ?: return@mapNotNull null
            QuizQuestion(e.id, category, e.prompt, options, e.correctIndex, e.explanation, e.source, lang, QuizOrigin.BUNDLED)
        }
        (generated + bundled + panelQuestions(lang)).filter { it.isValid }
    }

    /** Questions published in the panel (editor-reviewed). Only four-option questions with a source are used. */
    private suspend fun panelQuestions(lang: String): List<QuizQuestion> = runCatching {
        resolveGroups(cms.byType("quiz"), lang).filter { it.lang == lang }.mapNotNull { item ->
            val d = platform.parseData(item)
            val options = d.strings("options")
            val correct = d.int("correct") ?: return@mapNotNull null
            val category = QuizCategory.fromAnyKey(d.str("category") ?: item.category) ?: QuizCategory.BASICS
            val source = d.str("source") ?: platform.parseSources(item).firstOrNull()?.title ?: return@mapNotNull null
            if (options.size != QuizQuestion.OPTION_COUNT || correct !in 1..options.size) return@mapNotNull null
            QuizQuestion("panel_${item.id}", category, d.str("question") ?: item.title, options, correct - 1,
                d.str("explanation").orEmpty(), source, lang, QuizOrigin.PANEL)
        }
    }.getOrDefault(emptyList())

    suspend fun newTest(appLanguage: String, random: Random = Random.Default): List<QuizQuestion> {
        val pool = quizPool(appLanguage)
        val recent = withContext(Dispatchers.IO) { dao.recentQuestionIds(RECENT_WINDOW) }
        return QuizSelector.buildTest(pool, recent, random)
    }

    suspend fun saveAttempt(lang: String, startedAt: Long, questions: List<QuizQuestion>, answers: List<Int>) = withContext(Dispatchers.IO) {
        val total = questions.size
        val correct = questions.indices.count { answers.getOrNull(it) == questions[it].correctIndex }
        val attempt = QuizAttemptEntity(
            startedAt = startedAt, finishedAt = System.currentTimeMillis(), lang = lang, total = total,
            correct = correct, wrong = total - correct, score = QuizSelector.score(correct, total),
        )
        val rows = questions.mapIndexed { i, q ->
            QuizAnswerEntity(0, i, q.id, q.category.key, q.prompt, json.encodeToString(stringList, q.options), q.correctIndex,
                answers.getOrElse(i) { -1 }, q.source)
        }
        val id = dao.saveAttempt(attempt, rows)
        dao.pruneAnswers(KEEP_ATTEMPTS)
        dao.pruneAttempts(KEEP_ATTEMPTS)
        id
    }

    fun recentAttempts(): Flow<List<QuizAttemptEntity>> = dao.observeRecentAttempts(HISTORY_SIZE)

    suspend fun answers(attemptId: Long): List<AnswerRow> = withContext(Dispatchers.IO) {
        dao.answers(attemptId).map {
            AnswerRow(it.position, it.prompt, runCatching { json.decodeFromString(stringList, it.optionsJson) }.getOrDefault(emptyList()),
                it.correctIndex, it.chosenIndex, QuizCategory.fromKey(it.category), it.source)
        }
    }

    companion object {
        const val CURRICULUM_LANG = "tr"
        /** The last 10 attempts are shown; a few more are kept so repeats can be avoided. */
        const val HISTORY_SIZE = 10
        const val KEEP_ATTEMPTS = 30
        private const val RECENT_WINDOW = 400
    }
}
