package com.qiblio.app.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Surah metadata as delivered by the source (AlQuran.cloud / Tanzil). */
@Entity(tableName = "surahs")
data class SurahEntity(
    @PrimaryKey val number: Int,
    val nameArabic: String,
    val nameTransliterated: String,
    val nameTranslationEn: String,
    val revelationType: String,
    val ayahCount: Int,
)

/** Arabic (Uthmani) text exactly as received; [textClean] is a normalised copy used only for search. */
@Entity(
    tableName = "ayahs",
    indices = [Index(value = ["surahNumber", "numberInSurah"], unique = true)],
)
data class AyahEntity(
    @PrimaryKey val globalNumber: Int,
    val surahNumber: Int,
    val numberInSurah: Int,
    val juz: Int,
    val page: Int,
    val text: String,
    val textClean: String,
)

/** Translation / transliteration text of one ayah for one edition. */
@Entity(
    tableName = "ayah_texts",
    primaryKeys = ["edition", "globalNumber"],
    indices = [Index(value = ["edition", "surahNumber"])],
)
data class AyahTextEntity(
    val edition: String,
    val globalNumber: Int,
    val surahNumber: Int,
    val numberInSurah: Int,
    val text: String,
    val textNorm: String,
)

/** A downloaded edition and its source information (shown as attribution). */
@Entity(tableName = "editions")
data class EditionEntity(
    @PrimaryKey val identifier: String,
    val language: String,
    val name: String,
    val englishName: String,
    val type: String,
    val ayahCount: Int,
    val downloadedAt: Long,
)

/** Bookmarks ("BOOKMARK") and favourite ayahs ("FAVORITE"). */
@Entity(tableName = "ayah_marks", primaryKeys = ["globalNumber", "type"])
data class AyahMarkEntity(
    val globalNumber: Int,
    val type: String,
    val surahNumber: Int,
    val numberInSurah: Int,
    val createdAt: Long,
)

@Entity(tableName = "reading_history")
data class ReadingHistoryEntity(
    @PrimaryKey val surahNumber: Int,
    val ayahNumber: Int,
    val updatedAt: Long,
)

@Entity(tableName = "favorite_duas")
data class FavoriteDuaEntity(
    @PrimaryKey val duaId: String,
    val createdAt: Long,
)

/** Cached narration from the open Hadith API. */
@Entity(
    tableName = "hadiths",
    primaryKeys = ["edition", "number"],
    indices = [Index(value = ["collection", "language"])],
)
data class HadithEntity(
    val edition: String,
    val collection: String,
    val language: String,
    val number: Double,
    val arabicNumber: Double?,
    val text: String,
    val grades: String,
    val bookNumber: Int?,
    val hadithInBook: Int?,
    val section: Int?,
)

/** The items chosen for a given day so they stay the same all day long. */
@Entity(tableName = "daily_selection")
data class DailySelectionEntity(
    @PrimaryKey val date: String,
    val ayahRef: String?,
    val duaId: String?,
    val hadithCollection: String?,
    val hadithNumber: Double?,
)

@Entity(
    tableName = "audio_urls",
    primaryKeys = ["reciter", "globalNumber"],
    indices = [Index(value = ["reciter", "surahNumber"])],
)
data class AudioUrlEntity(
    val reciter: String,
    val globalNumber: Int,
    val surahNumber: Int,
    val url: String,
)

@Entity(tableName = "audio_downloads", primaryKeys = ["reciter", "surahNumber"])
data class AudioDownloadEntity(
    val reciter: String,
    val surahNumber: Int,
    val files: Int,
    val bytes: Long,
    val completedAt: Long,
)

/** Personal worship tracker: one row per day and item (e.g. "FAJR", "QURAN"). */
@Entity(tableName = "worship_log", primaryKeys = ["date", "item"])
data class WorshipLogEntity(
    val date: String,
    val item: String,
    val value: Int,
)
