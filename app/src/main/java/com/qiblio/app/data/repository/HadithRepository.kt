package com.qiblio.app.data.repository

import com.qiblio.app.data.local.db.HadithDao
import com.qiblio.app.data.local.db.HadithEntity
import com.qiblio.app.data.remote.HadithApi
import com.qiblio.app.data.remote.dto.HadithDto
import com.qiblio.app.data.remote.dto.HadithEditionDto
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.HadithCollection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class HadithGradeView(val grader: String, val grade: String)

/**
 * A narration ready for display. [translationIsFallback] is true when the user's language is not
 * available in the source, in which case the English translation is shown with a visible notice.
 */
data class HadithView(
    val collection: HadithCollection,
    val number: Int,
    val arabic: String?,
    val translation: String?,
    val translationIsFallback: Boolean,
    val turkish: String?,
    val grades: List<HadithGradeView>,
    val bookNumber: Int?,
    val hadithInBook: Int?,
    val section: Int?,
)

/**
 * Hadith from the open Hadith API (github.com/fawazahmed0/hadith-api, compiled from sunnah.com and
 * other public sources). The daily pool is An-Nawawi's Forty Hadith and the Book of Good Manners
 * (Kitab al-Adab, section 78) of Sahih al-Bukhari.
 */
@Singleton
class HadithRepository @Inject constructor(
    private val dao: HadithDao,
    private val api: HadithApi,
) {
    private val mutex = Mutex()

    /** Languages published by the source for each collection (verified against editions.json). */
    private val availability: Map<HadithCollection, Set<String>> = mapOf(
        HadithCollection.NAWAWI to setOf("ara", "ben", "eng", "fra", "tur"),
        HadithCollection.BUKHARI to setOf("ara", "ben", "eng", "fra", "ind", "rus", "tam", "tur", "urd"),
        HadithCollection.MUSLIM to setOf("ara", "ben", "eng", "fra", "ind", "rus", "tam", "tur", "urd"),
        HadithCollection.ABU_DAWUD to setOf("ara", "ben", "eng", "fra", "ind", "rus", "tur", "urd"),
        HadithCollection.TIRMIDHI to setOf("ara", "ben", "eng", "ind", "tur", "urd"),
    )

    fun isLanguageAvailable(collection: HadithCollection, language: AppLanguage): Boolean {
        val code = language.hadithLanguage ?: return false
        return code in availability[collection].orEmpty()
    }

    private fun languagesFor(language: AppLanguage): List<String> =
        listOfNotNull("ara", "eng", "tur", language.hadithLanguage).distinct()

    /** Downloads the daily pool for the given UI language. Returns true when the pool is usable. */
    suspend fun ensureDailyPool(language: AppLanguage): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            var ok = true
            for (lang in languagesFor(language)) {
                if (lang in availability.getValue(HadithCollection.NAWAWI)) {
                    val edition = edition(HadithCollection.NAWAWI, lang)
                    if (dao.countSection(edition, SECTION_WHOLE) == 0) {
                        ok = ok and runCatchingNetwork { store(HadithCollection.NAWAWI, lang, SECTION_WHOLE, fetchEdition(edition)) }
                    }
                }
                if (lang in availability.getValue(HadithCollection.BUKHARI)) {
                    val edition = edition(HadithCollection.BUKHARI, lang)
                    if (dao.countSection(edition, BUKHARI_ADAB_SECTION) == 0) {
                        ok = ok and runCatchingNetwork {
                            store(HadithCollection.BUKHARI, lang, BUKHARI_ADAB_SECTION, fetchSection(edition, BUKHARI_ADAB_SECTION))
                        }
                    }
                }
            }
            ok
        }
    }

    /** (collection, number) pairs of the daily pool that are available offline. */
    suspend fun dailyPool(): List<Pair<HadithCollection, Int>> = withContext(Dispatchers.IO) {
        val nawawi = dao.numbersInSection(HadithCollection.NAWAWI.apiKey, "eng", SECTION_WHOLE)
            .map { HadithCollection.NAWAWI to it.toInt() }
        val bukhari = dao.numbersInSection(HadithCollection.BUKHARI.apiKey, "eng", BUKHARI_ADAB_SECTION)
            .map { HadithCollection.BUKHARI to it.toInt() }
        (nawawi + bukhari).distinct()
    }

    /** Builds the display model from the local cache. */
    suspend fun view(collection: HadithCollection, number: Int, language: AppLanguage): HadithView? = withContext(Dispatchers.IO) {
        val n = number.toDouble()
        val arabicRow = dao.get(edition(collection, "ara"), n)
        val englishRow = dao.get(edition(collection, "eng"), n)
        val userCode = language.hadithLanguage
        val userRow = if (userCode != null && userCode != "ara") dao.get(edition(collection, userCode), n) else null

        if (arabicRow == null && englishRow == null && userRow == null) return@withContext null

        val (translation, fallback) = when {
            language == AppLanguage.ARABIC -> null to false
            userRow != null -> userRow.text to false
            englishRow != null -> englishRow.text to (language != AppLanguage.ENGLISH)
            else -> null to false
        }
        val turkish = if (language != AppLanguage.TURKISH) dao.get(edition(collection, "tur"), n)?.text else null
        val base = arabicRow ?: englishRow ?: userRow
        HadithView(
            collection = collection,
            number = number,
            arabic = arabicRow?.text,
            translation = translation,
            translationIsFallback = fallback,
            turkish = turkish?.takeIf { it != translation },
            grades = parseGrades((englishRow ?: arabicRow ?: userRow)?.grades.orEmpty()),
            bookNumber = base?.bookNumber,
            hadithInBook = base?.hadithInBook,
            section = base?.section?.takeIf { it > 0 },
        )
    }

    /** Fetches one narration (Arabic + user language + English + Turkish) for source verification. */
    suspend fun fetchSingle(collection: HadithCollection, number: Int, language: AppLanguage): HadithView? = withContext(Dispatchers.IO) {
        val langs = languagesFor(language).filter { it in availability[collection].orEmpty() }
        for (lang in langs) {
            val edition = edition(collection, lang)
            if (dao.get(edition, number.toDouble()) != null) continue
            runCatchingNetwork { store(collection, lang, SECTION_SINGLE, fetchSingleDto(edition, number)) }
        }
        view(collection, number, language)
    }

    private suspend fun store(collection: HadithCollection, lang: String, section: Int, dto: HadithEditionDto) {
        val edition = edition(collection, lang)
        val rows = dto.hadiths.filter { it.text.isNotBlank() }.map { it.toEntity(edition, collection, lang, section) }
        if (rows.isNotEmpty()) dao.insertAll(rows)
    }

    private suspend fun fetchEdition(edition: String): HadithEditionDto =
        try { api.edition(edition) } catch (ce: CancellationException) { throw ce } catch (t: Throwable) { api.editionPretty(edition) }

    private suspend fun fetchSection(edition: String, section: Int): HadithEditionDto =
        try { api.section(edition, section) } catch (ce: CancellationException) { throw ce } catch (t: Throwable) { api.sectionPretty(edition, section) }

    private suspend fun fetchSingleDto(edition: String, number: Int): HadithEditionDto =
        try { api.single(edition, number) } catch (ce: CancellationException) { throw ce } catch (t: Throwable) { api.singlePretty(edition, number) }

    private suspend fun runCatchingNetwork(block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        false
    }

    private fun HadithDto.toEntity(edition: String, collection: HadithCollection, lang: String, section: Int) = HadithEntity(
        edition = edition,
        collection = collection.apiKey,
        language = lang,
        number = hadithnumber,
        arabicNumber = arabicnumber,
        text = text.trim(),
        grades = grades.filter { it.grade.isNotBlank() }.joinToString(GRADE_SEPARATOR) { "${it.name}$GRADE_FIELD${it.grade}" },
        bookNumber = reference?.book?.toInt(),
        hadithInBook = reference?.hadith?.toInt(),
        section = section,
    )

    private fun parseGrades(raw: String): List<HadithGradeView> =
        raw.split(GRADE_SEPARATOR).mapNotNull { part ->
            val pieces = part.split(GRADE_FIELD)
            if (pieces.size == 2 && pieces[1].isNotBlank()) HadithGradeView(pieces[0], pieces[1]) else null
        }

    private fun edition(collection: HadithCollection, lang: String) = "$lang-${collection.apiKey}"

    companion object {
        const val BUKHARI_ADAB_SECTION = 78
        const val SECTION_WHOLE = 0
        const val SECTION_SINGLE = -1
        private const val GRADE_SEPARATOR = ";;"
        private const val GRADE_FIELD = "||"
    }
}
