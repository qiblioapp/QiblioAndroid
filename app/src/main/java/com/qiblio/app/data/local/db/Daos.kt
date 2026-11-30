package com.qiblio.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface QuranDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSurahs(items: List<SurahEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAyahs(items: List<AyahEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTexts(items: List<AyahTextEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEdition(item: EditionEntity)

    @Query("SELECT * FROM surahs ORDER BY number")
    fun observeSurahs(): Flow<List<SurahEntity>>

    @Query("SELECT * FROM surahs ORDER BY number")
    suspend fun surahs(): List<SurahEntity>

    @Query("SELECT * FROM surahs WHERE number = :number")
    suspend fun surah(number: Int): SurahEntity?

    @Query("SELECT COUNT(*) FROM ayahs")
    suspend fun ayahCount(): Int

    @Query("SELECT COUNT(*) FROM ayahs")
    fun observeAyahCount(): Flow<Int>

    @Query("SELECT * FROM ayahs WHERE surahNumber = :surah ORDER BY numberInSurah")
    suspend fun ayahsOfSurah(surah: Int): List<AyahEntity>

    @Query("SELECT * FROM ayahs WHERE surahNumber = :surah AND numberInSurah BETWEEN :from AND :to ORDER BY numberInSurah")
    suspend fun ayahRange(surah: Int, from: Int, to: Int): List<AyahEntity>

    @Query("SELECT * FROM ayahs WHERE globalNumber = :global")
    suspend fun ayah(global: Int): AyahEntity?

    @Query("SELECT * FROM ayahs WHERE globalNumber IN (:globals) ORDER BY globalNumber")
    suspend fun ayahs(globals: List<Int>): List<AyahEntity>

    @Query("SELECT * FROM ayah_texts WHERE edition = :edition AND surahNumber = :surah ORDER BY numberInSurah")
    suspend fun textsOfSurah(edition: String, surah: Int): List<AyahTextEntity>

    @Query("SELECT * FROM ayah_texts WHERE edition = :edition AND globalNumber IN (:globals)")
    suspend fun textsFor(edition: String, globals: List<Int>): List<AyahTextEntity>

    @Query("SELECT COUNT(*) FROM ayah_texts WHERE edition = :edition")
    suspend fun textCount(edition: String): Int

    @Query("SELECT * FROM editions ORDER BY identifier")
    fun observeEditions(): Flow<List<EditionEntity>>

    @Query("SELECT * FROM editions WHERE identifier = :identifier")
    suspend fun edition(identifier: String): EditionEntity?

    @Query("DELETE FROM ayah_texts WHERE edition = :edition")
    suspend fun deleteTexts(edition: String)

    @Query("DELETE FROM editions WHERE identifier = :edition")
    suspend fun deleteEdition(edition: String)

    @Query("SELECT * FROM ayahs WHERE textClean LIKE '%' || :query || '%' ORDER BY globalNumber LIMIT :limit")
    suspend fun searchArabic(query: String, limit: Int): List<AyahEntity>

    @Query("SELECT * FROM ayah_texts WHERE edition = :edition AND textNorm LIKE '%' || :query || '%' ORDER BY globalNumber LIMIT :limit")
    suspend fun searchTexts(edition: String, query: String, limit: Int): List<AyahTextEntity>
}

@Dao
interface UserDataDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMark(mark: AyahMarkEntity)

    @Query("DELETE FROM ayah_marks WHERE globalNumber = :global AND type = :type")
    suspend fun deleteMark(global: Int, type: String)

    @Query("SELECT globalNumber FROM ayah_marks WHERE type = :type")
    fun observeMarkedGlobals(type: String): Flow<List<Int>>

    @Query("SELECT * FROM ayah_marks WHERE type = :type ORDER BY createdAt DESC")
    fun observeMarks(type: String): Flow<List<AyahMarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(item: ReadingHistoryEntity)

    @Query("SELECT * FROM reading_history ORDER BY updatedAt DESC LIMIT :limit")
    fun observeHistory(limit: Int): Flow<List<ReadingHistoryEntity>>

    @Query("SELECT * FROM reading_history ORDER BY updatedAt DESC LIMIT 1")
    fun observeLastRead(): Flow<ReadingHistoryEntity?>

    @Query("DELETE FROM reading_history")
    suspend fun clearHistory()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavoriteDua(item: FavoriteDuaEntity)

    @Query("DELETE FROM favorite_duas WHERE duaId = :id")
    suspend fun deleteFavoriteDua(id: String)

    @Query("SELECT duaId FROM favorite_duas ORDER BY createdAt DESC")
    fun observeFavoriteDuaIds(): Flow<List<String>>
}

@Dao
interface HadithDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<HadithEntity>)

    @Query("SELECT * FROM hadiths WHERE edition = :edition AND number = :number LIMIT 1")
    suspend fun get(edition: String, number: Double): HadithEntity?

    @Query("SELECT DISTINCT number FROM hadiths WHERE collection = :collection AND language = :language AND section = :section ORDER BY number")
    suspend fun numbersInSection(collection: String, language: String, section: Int): List<Double>

    @Query("SELECT COUNT(*) FROM hadiths WHERE edition = :edition AND section = :section")
    suspend fun countSection(edition: String, section: Int): Int
}

@Dao
interface DailyDao {
    @Query("SELECT * FROM daily_selection WHERE date = :date")
    suspend fun get(date: String): DailySelectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: DailySelectionEntity)

    @Query("DELETE FROM daily_selection WHERE date < :before")
    suspend fun deleteOlderThan(before: String)
}

@Dao
interface AudioDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUrls(items: List<AudioUrlEntity>)

    @Query("SELECT * FROM audio_urls WHERE reciter = :reciter AND surahNumber = :surah ORDER BY globalNumber")
    suspend fun urls(reciter: String, surah: Int): List<AudioUrlEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(item: AudioDownloadEntity)

    @Query("DELETE FROM audio_downloads WHERE reciter = :reciter AND surahNumber = :surah")
    suspend fun deleteDownload(reciter: String, surah: Int)

    @Query("SELECT * FROM audio_downloads ORDER BY reciter, surahNumber")
    fun observeDownloads(): Flow<List<AudioDownloadEntity>>

    @Query("SELECT * FROM audio_downloads WHERE reciter = :reciter AND surahNumber = :surah")
    suspend fun download(reciter: String, surah: Int): AudioDownloadEntity?
}

@Dao
interface WorshipDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: WorshipLogEntity)

    @Query("DELETE FROM worship_log WHERE date = :date AND item = :item")
    suspend fun delete(date: String, item: String)

    @Query("SELECT * FROM worship_log WHERE date BETWEEN :from AND :to")
    fun observeRange(from: String, to: String): Flow<List<WorshipLogEntity>>
}
