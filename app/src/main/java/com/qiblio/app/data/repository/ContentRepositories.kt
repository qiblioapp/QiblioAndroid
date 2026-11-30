package com.qiblio.app.data.repository

import com.qiblio.app.data.catalog.DailyAyahPool
import com.qiblio.app.data.catalog.DuaCatalog
import com.qiblio.app.data.local.db.DailyDao
import com.qiblio.app.data.local.db.DailySelectionEntity
import com.qiblio.app.data.local.db.FavoriteDuaEntity
import com.qiblio.app.data.local.db.UserDataDao
import com.qiblio.app.data.local.db.WorshipDao
import com.qiblio.app.data.local.db.WorshipLogEntity
import com.qiblio.app.domain.daily.DailySelector
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.AppSettings
import com.qiblio.app.domain.model.Dua
import com.qiblio.app.domain.model.HadithCollection
import com.qiblio.app.domain.model.QuranRef
import com.qiblio.app.domain.model.WorshipItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** A supplication resolved for display in the user's language. */
data class DuaView(
    val dua: Dua,
    /** Arabic text for Sunnah duas (from the catalogue). Quranic duas use [ayahs]. */
    val arabic: String?,
    val ayahs: List<AyahView>,
    val transliteration: String?,
    val meaning: String?,
    /** True when [meaning] is shown in English because the user's language is not available yet. */
    val meaningIsFallback: Boolean,
    /** False when the Quran text has not been downloaded yet. */
    val textAvailable: Boolean,
)

@Singleton
class DuaRepository @Inject constructor(
    private val quran: QuranRepository,
    private val userDao: UserDataDao,
) {
    val favoriteIds: Flow<Set<String>> = userDao.observeFavoriteDuaIds().map { it.toSet() }

    suspend fun setFavorite(id: String, favorite: Boolean) {
        if (favorite) userDao.insertFavoriteDua(FavoriteDuaEntity(id, System.currentTimeMillis())) else userDao.deleteFavoriteDua(id)
    }

    suspend fun resolve(dua: Dua, settings: AppSettings): DuaView {
        val language = settings.language
        val ayahs = dua.quran.flatMap { ref -> quran.ayahsFor(ref, settings.quran.copy(showTransliteration = true, showTranslation = true)) }
        if (dua.arabic == null) {
            return DuaView(
                dua = dua,
                arabic = null,
                ayahs = ayahs,
                transliteration = ayahs.mapNotNull { it.transliteration }.joinToString(" ").ifBlank { null },
                meaning = ayahs.mapNotNull { it.translation }.joinToString(" ").ifBlank { null },
                meaningIsFallback = false,
                textAvailable = ayahs.isNotEmpty(),
            )
        }
        val transliteration = if (language == AppLanguage.TURKISH) dua.transliterationTr else dua.transliterationEn
        val own = dua.meanings[language.tag]
        val meaning = own ?: if (language == AppLanguage.ARABIC) null else dua.meanings["en"]
        return DuaView(
            dua = dua,
            arabic = dua.arabic,
            ayahs = ayahs,
            transliteration = if (language == AppLanguage.ARABIC) null else transliteration,
            meaning = meaning,
            meaningIsFallback = own == null && meaning != null && language != AppLanguage.ENGLISH,
            textAvailable = true,
        )
    }
}

data class DailyAyah(val ref: QuranRef, val ayahs: List<AyahView>)

data class DailyContent(
    val date: LocalDate,
    val ayah: DailyAyah?,
    val dua: DuaView?,
    val hadith: HadithView?,
    val quranReady: Boolean,
    val hadithLoading: Boolean,
)

/**
 * "Ayah, dua and hadith of the day". Picks are deterministic per date and persisted, so they do not
 * change when the app is reopened on the same day; the date comes from the user's time zone.
 */
@Singleton
class DailyContentRepository @Inject constructor(
    private val dailyDao: DailyDao,
    private val quran: QuranRepository,
    private val duas: DuaRepository,
    private val hadiths: HadithRepository,
) {
    suspend fun load(date: LocalDate, settings: AppSettings, quranReady: Boolean): DailyContent {
        val key = date.toString()
        var stored: DailySelectionEntity? = dailyDao.get(key)
        if (stored == null) {
            val ref = DailySelector.pick(date, DailyAyahPool.refs, salt = 1)
            val dua = DailySelector.pick(date, DuaCatalog.dailyPool, salt = 2)
            val created = DailySelectionEntity(key, ref?.let { encode(it) }, dua?.id, null, null)
            dailyDao.upsert(created)
            dailyDao.deleteOlderThan(date.minusDays(60).toString())
            stored = created
        }
        var chosen: DailySelectionEntity = stored
        if (chosen.hadithNumber == null) {
            val pool = hadiths.dailyPool()
            val pick = DailySelector.pick(date, pool, salt = 3)
            if (pick != null) {
                chosen = chosen.copy(hadithCollection = pick.first.apiKey, hadithNumber = pick.second.toDouble())
                dailyDao.upsert(chosen)
            }
        }
        val selection: DailySelectionEntity = chosen

        val ayah = if (quranReady) {
            selection.ayahRef?.let { decode(it) }?.let { ref ->
                val views = quran.ayahsFor(ref, settings.quran.copy(showTransliteration = true, showTranslation = true))
                if (views.isEmpty()) null else DailyAyah(ref, views)
            }
        } else {
            null
        }
        val dua = if (quranReady) selection.duaId?.let { DuaCatalog.byId(it) }?.let { duas.resolve(it, settings) } else null
        val hadith = selection.hadithNumber?.let { number ->
            val collection = HadithCollection.entries.firstOrNull { it.apiKey == selection.hadithCollection }
            collection?.let { hadiths.view(it, number.toInt(), settings.language) }
        }
        return DailyContent(
            date = date,
            ayah = ayah,
            dua = dua,
            hadith = hadith,
            quranReady = quranReady,
            hadithLoading = hadith == null,
        )
    }

    private fun encode(ref: QuranRef) = "${ref.surah}:${ref.fromAyah}-${ref.toAyah}"

    private fun decode(value: String): QuranRef? = runCatching {
        val surah = value.substringBefore(':').toInt()
        val range = value.substringAfter(':')
        QuranRef(surah, range.substringBefore('-').toInt(), range.substringAfter('-').toInt())
    }.getOrNull()
}

@Singleton
class WorshipRepository @Inject constructor(
    private val dao: WorshipDao,
) {
    fun observe(from: LocalDate, to: LocalDate): Flow<Map<LocalDate, Set<WorshipItem>>> =
        dao.observeRange(from.toString(), to.toString()).map { rows ->
            rows.filter { it.value > 0 }
                .groupBy { LocalDate.parse(it.date) }
                .mapValues { (_, list) -> list.mapNotNull { row -> WorshipItem.entries.firstOrNull { it.name == row.item } }.toSet() }
        }

    suspend fun set(date: LocalDate, item: WorshipItem, done: Boolean) {
        if (done) dao.upsert(WorshipLogEntity(date.toString(), item.name, 1)) else dao.delete(date.toString(), item.name)
    }
}
