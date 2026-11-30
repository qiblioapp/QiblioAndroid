package com.qiblio.app.data.repository

import androidx.room.withTransaction
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.local.db.AyahEntity
import com.qiblio.app.data.local.db.AyahMarkEntity
import com.qiblio.app.data.local.db.AyahTextEntity
import com.qiblio.app.data.local.db.EditionEntity
import com.qiblio.app.data.local.db.QiblioDatabase
import com.qiblio.app.data.local.db.ReadingHistoryEntity
import com.qiblio.app.data.local.db.SurahEntity
import com.qiblio.app.data.remote.AlQuranApi
import com.qiblio.app.di.ApplicationScope
import com.qiblio.app.domain.model.QuranPrefs
import com.qiblio.app.domain.model.QuranRef
import com.qiblio.app.domain.quran.QuranMeta
import com.qiblio.app.domain.text.TextNormalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class Surah(
    val number: Int,
    val nameArabic: String,
    val nameLatin: String,
    val meaningEn: String,
    val isMeccan: Boolean,
    val ayahCount: Int,
)

data class AyahView(
    val global: Int,
    val surah: Int,
    val number: Int,
    val juz: Int,
    val page: Int,
    val arabic: String,
    val transliteration: String?,
    val translation: String?,
    val secondary: String?,
)

data class SearchHit(val ayah: AyahView, val matchedIn: String)

data class EditionInfo(val identifier: String, val language: String, val name: String, val englishName: String, val type: String)

sealed interface QuranSyncState {
    data object Idle : QuranSyncState
    data class Running(val step: Int, val totalSteps: Int, val edition: String) : QuranSyncState
    data object Ready : QuranSyncState
    data class Failed(val message: String?) : QuranSyncState
}

enum class MarkType { BOOKMARK, FAVORITE }

/**
 * Quran data. The Arabic text (Tanzil "Uthmani" via AlQuran.cloud) and translations are downloaded
 * once, validated against the Hafs structure (114 surahs / 6236 ayahs) and kept in Room for
 * offline use. The text is stored unaltered.
 */
@Singleton
class QuranRepository @Inject constructor(
    private val db: QiblioDatabase,
    private val api: AlQuranApi,
    private val settings: SettingsRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val dao = db.quranDao()
    private val userDao = db.userDataDao()
    private val mutex = Mutex()
    private val _sync = MutableStateFlow<QuranSyncState>(QuranSyncState.Idle)
    val syncState: StateFlow<QuranSyncState> = _sync.asStateFlow()

    @Volatile
    private var basmalaCache: String? = null

    val isReady: Flow<Boolean> = dao.observeAyahCount().map { it >= QuranMeta.AYAH_COUNT }.distinctUntilChanged()

    val surahs: Flow<List<Surah>> = dao.observeSurahs().map { list -> list.map { it.toModel() } }

    val editions: Flow<List<EditionInfo>> = dao.observeEditions().map { list ->
        list.map { EditionInfo(it.identifier, it.language, it.name, it.englishName, it.type) }
    }

    /** Starts (or resumes) downloading everything needed for the current settings. */
    fun ensureDownloaded(extraEditions: Collection<String> = emptyList()): Job = scope.launch {
        sync(extraEditions)
    }

    private suspend fun sync(extraEditions: Collection<String>) = mutex.withLock {
        val prefs = settings.current().quran
        val required = linkedSetOf<String>()
        prefs.transliterationEdition?.let { required += it }
        required += prefs.translationEdition
        prefs.secondaryEdition?.let { required += it }
        required += CORE_TRANSLATIONS
        required += extraEditions

        val arabicMissing = dao.ayahCount() < QuranMeta.AYAH_COUNT
        val missing = required.filter { dao.textCount(it) < QuranMeta.AYAH_COUNT }
        val total = missing.size + if (arabicMissing) 1 else 0
        if (total == 0) {
            _sync.value = QuranSyncState.Ready
            return@withLock
        }
        var step = 0
        var lastError: Throwable? = null
        try {
            if (arabicMissing) {
                step++
                _sync.value = QuranSyncState.Running(step, total, AlQuranApi.ARABIC_EDITION)
                downloadArabic()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            _sync.value = QuranSyncState.Failed(t.message)
            return@withLock
        }
        for (edition in missing) {
            step++
            _sync.value = QuranSyncState.Running(step, total, edition)
            try {
                downloadEdition(edition)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastError = t
            }
        }
        _sync.value = if (lastError == null) QuranSyncState.Ready else QuranSyncState.Failed(lastError.message)
    }

    private suspend fun downloadArabic() = withContext(Dispatchers.IO) {
        val response = api.quran(AlQuranApi.ARABIC_EDITION)
        val surahs = response.data.surahs
        check(surahs.size == QuranMeta.SURAH_COUNT) { "Unexpected surah count ${surahs.size}" }
        for (s in surahs) {
            check(s.ayahs.size == QuranMeta.ayahCount(s.number)) { "Unexpected ayah count in surah ${s.number}" }
        }
        val surahEntities = surahs.map {
            SurahEntity(
                number = it.number,
                nameArabic = it.name,
                nameTransliterated = it.englishName,
                nameTranslationEn = it.englishNameTranslation,
                revelationType = it.revelationType,
                ayahCount = it.ayahs.size,
            )
        }
        val ayahEntities = surahs.flatMap { s ->
            s.ayahs.map { a ->
                AyahEntity(
                    globalNumber = a.number,
                    surahNumber = s.number,
                    numberInSurah = a.numberInSurah,
                    juz = a.juz,
                    page = a.page,
                    text = a.text,
                    textClean = TextNormalizer.normalizeArabic(a.text),
                )
            }
        }
        check(ayahEntities.size == QuranMeta.AYAH_COUNT) { "Unexpected total ayah count" }
        val edition = response.data.edition
        db.withTransaction {
            dao.insertSurahs(surahEntities)
            dao.insertAyahs(ayahEntities)
            dao.insertEdition(
                EditionEntity(
                    identifier = AlQuranApi.ARABIC_EDITION,
                    language = "ar",
                    name = edition?.name ?: "القرآن الكريم",
                    englishName = edition?.englishName ?: "Uthmani (Tanzil)",
                    type = "quran",
                    ayahCount = ayahEntities.size,
                    downloadedAt = System.currentTimeMillis(),
                ),
            )
        }
        basmalaCache = null
    }

    /** Downloads one translation / transliteration edition. */
    suspend fun downloadEdition(identifier: String) = withContext(Dispatchers.IO) {
        val response = api.quran(identifier)
        val surahs = response.data.surahs
        check(surahs.size == QuranMeta.SURAH_COUNT) { "Unexpected surah count for $identifier" }
        val language = response.data.edition?.language ?: identifier.substringBefore('.')
        val arabicScript = language in ARABIC_SCRIPT_LANGUAGES
        val texts = surahs.flatMap { s ->
            s.ayahs.map { a ->
                AyahTextEntity(
                    edition = identifier,
                    globalNumber = a.number,
                    surahNumber = s.number,
                    numberInSurah = a.numberInSurah,
                    text = a.text,
                    textNorm = if (arabicScript) TextNormalizer.normalizeArabic(a.text) else TextNormalizer.normalizeLatin(a.text),
                )
            }
        }
        check(texts.size == QuranMeta.AYAH_COUNT) { "Unexpected ayah count for $identifier" }
        val edition = response.data.edition
        db.withTransaction {
            dao.deleteTexts(identifier)
            dao.insertTexts(texts)
            dao.insertEdition(
                EditionEntity(
                    identifier = identifier,
                    language = language,
                    name = edition?.name ?: identifier,
                    englishName = edition?.englishName ?: identifier,
                    type = edition?.type ?: "translation",
                    ayahCount = texts.size,
                    downloadedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun deleteEdition(identifier: String) = withContext(Dispatchers.IO) {
        if (identifier in CORE_TRANSLATIONS) return@withContext
        db.withTransaction {
            dao.deleteTexts(identifier)
            dao.deleteEdition(identifier)
        }
    }

    suspend fun isEditionDownloaded(identifier: String): Boolean = dao.textCount(identifier) >= QuranMeta.AYAH_COUNT

    suspend fun surah(number: Int): Surah? = dao.surah(number)?.toModel()

    suspend fun allSurahs(): List<Surah> = dao.surahs().map { it.toModel() }

    /** Basmala text taken from Al-Fatiha 1:1 of the downloaded source. */
    suspend fun basmala(): String? {
        basmalaCache?.let { return it }
        val text = dao.ayah(1)?.text
        basmalaCache = text
        return text
    }

    suspend fun surahAyahs(surah: Int, prefs: QuranPrefs): List<AyahView> = withContext(Dispatchers.IO) {
        val ayahs = dao.ayahsOfSurah(surah)
        buildViews(ayahs, prefs) { edition -> dao.textsOfSurah(edition, surah) }
    }

    suspend fun ayahsFor(ref: QuranRef, prefs: QuranPrefs): List<AyahView> = withContext(Dispatchers.IO) {
        val ayahs = dao.ayahRange(ref.surah, ref.fromAyah, ref.toAyah)
        val globals = ayahs.map { it.globalNumber }
        buildViews(ayahs, prefs) { edition -> dao.textsFor(edition, globals) }
    }

    suspend fun ayahsByGlobal(globals: List<Int>, prefs: QuranPrefs): List<AyahView> = withContext(Dispatchers.IO) {
        if (globals.isEmpty()) return@withContext emptyList()
        val ayahs = dao.ayahs(globals)
        buildViews(ayahs, prefs) { edition -> dao.textsFor(edition, globals) }
    }

    private suspend fun buildViews(
        ayahs: List<AyahEntity>,
        prefs: QuranPrefs,
        texts: suspend (String) -> List<AyahTextEntity>,
    ): List<AyahView> {
        if (ayahs.isEmpty()) return emptyList()
        val basmala = basmala()
        val translit = if (prefs.showTransliteration && prefs.transliterationEdition != null) {
            texts(prefs.transliterationEdition).associateBy { it.globalNumber }
        } else {
            emptyMap()
        }
        val translation = if (prefs.showTranslation) texts(prefs.translationEdition).associateBy { it.globalNumber } else emptyMap()
        val secondary = prefs.secondaryEdition
            ?.takeIf { prefs.showTranslation && it != prefs.translationEdition }
            ?.let { texts(it).associateBy { t -> t.globalNumber } }
            ?: emptyMap()
        return ayahs.map { a ->
            val arabic = if (a.numberInSurah == 1 && QuranMeta.hasSeparateBasmala(a.surahNumber) && basmala != null) {
                TextNormalizer.stripLeadingBasmala(a.text, basmala)
            } else {
                a.text
            }
            AyahView(
                global = a.globalNumber,
                surah = a.surahNumber,
                number = a.numberInSurah,
                juz = a.juz,
                page = a.page,
                arabic = arabic,
                transliteration = translit[a.globalNumber]?.text,
                translation = translation[a.globalNumber]?.text,
                secondary = secondary[a.globalNumber]?.text,
            )
        }
    }

    /** Searches Arabic (diacritics-insensitive) or the selected translation / transliteration. */
    suspend fun search(query: String, prefs: QuranPrefs, limit: Int = 100): List<SearchHit> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        if (TextNormalizer.containsArabic(q)) {
            val normalized = TextNormalizer.normalizeArabic(q)
            val ayahs = dao.searchArabic(normalized, limit)
            ayahsByGlobal(ayahs.map { it.globalNumber }, prefs).map { SearchHit(it, AlQuranApi.ARABIC_EDITION) }
        } else {
            val normalized = TextNormalizer.normalizeLatin(q)
            val editions = listOfNotNull(prefs.translationEdition, prefs.transliterationEdition, prefs.secondaryEdition).distinct()
            val hits = LinkedHashMap<Int, String>()
            for (edition in editions) {
                for (t in dao.searchTexts(edition, normalized, limit)) {
                    if (hits.size >= limit) break
                    hits.putIfAbsent(t.globalNumber, edition)
                }
            }
            val views = ayahsByGlobal(hits.keys.toList(), prefs).associateBy { it.global }
            hits.mapNotNull { (global, edition) -> views[global]?.let { SearchHit(it, edition) } }
        }
    }

    // ---- Bookmarks, favourites, reading history ----

    fun observeMarked(type: MarkType): Flow<Set<Int>> = userDao.observeMarkedGlobals(type.name).map { it.toSet() }

    fun observeMarkedAyahs(type: MarkType): Flow<List<Int>> = userDao.observeMarks(type.name).map { list -> list.map { it.globalNumber } }

    suspend fun setMark(ayah: AyahView, type: MarkType, marked: Boolean) {
        if (marked) {
            userDao.insertMark(AyahMarkEntity(ayah.global, type.name, ayah.surah, ayah.number, System.currentTimeMillis()))
        } else {
            userDao.deleteMark(ayah.global, type.name)
        }
    }

    suspend fun saveProgress(surah: Int, ayah: Int) {
        userDao.upsertHistory(ReadingHistoryEntity(surah, ayah, System.currentTimeMillis()))
    }

    val lastRead: Flow<ReadingHistoryEntity?> = userDao.observeLastRead()

    fun history(limit: Int = 30): Flow<List<ReadingHistoryEntity>> = userDao.observeHistory(limit)

    suspend fun clearHistory() = userDao.clearHistory()

    private fun SurahEntity.toModel() = Surah(
        number = number,
        nameArabic = nameArabic,
        nameLatin = nameTransliterated,
        meaningEn = nameTranslationEn,
        isMeccan = revelationType.equals("Meccan", ignoreCase = true),
        ayahCount = ayahCount,
    )

    companion object {
        /** Turkish and English meals are always kept offline, as required by the product spec. */
        val CORE_TRANSLATIONS = listOf("tr.diyanet", "en.sahih")
        private val ARABIC_SCRIPT_LANGUAGES = setOf("ar", "fa", "ur", "ps", "ug", "ku", "sd")
    }
}
