package com.qiblio.app.data.platform

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/*
 * Personal worship records (tesbih history, kaza, hatim, goals) and the offline cache of published
 * panel content. Kept in a separate database ("qiblio_platform.db") so the Quran cache database can
 * be rebuilt without ever touching the user's private records. Never uses destructive migration.
 */

@Entity(tableName = "tasbih_log", primaryKeys = ["date", "presetId"])
data class TasbihLogEntity(val date: String, val presetId: String, val label: String, val count: Int)

@Entity(tableName = "custom_dhikr")
data class CustomDhikrEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val arabic: String?,
    val target: Int,
    val createdAt: Long,
)

@Entity(tableName = "kaza")
data class KazaEntity(@PrimaryKey val prayer: String, val owed: Int, val done: Int, val updatedAt: Long)

@Entity(tableName = "kaza_log", indices = [Index("date")])
data class KazaLogEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val date: String, val prayer: String, val delta: Int)

@Entity(tableName = "hatim")
data class HatimEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startDate: String,
    val targetDate: String?,
    val dailyPages: Int,
    val currentPage: Int,
    val completedDate: String?,
)

@Entity(tableName = "hatim_log", indices = [Index("hatimId")])
data class HatimLogEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val hatimId: Long, val date: String, val pages: Int)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val dailyTarget: Int,
    val active: Boolean,
    val createdAt: Long,
)

@Entity(tableName = "goal_log", primaryKeys = ["goalId", "date"])
data class GoalLogEntity(val goalId: Long, val date: String, val value: Int)

@Entity(tableName = "cms_items", indices = [Index("type"), Index("groupKey")])
data class CmsItemEntity(
    @PrimaryKey val id: Int,
    val type: String,
    val lang: String,
    val groupKey: String,
    val title: String,
    val category: String?,
    val dataJson: String,
    val sourcesJson: String,
    val machineTranslation: Boolean,
    val version: Int,
    val publishedAt: Long,
)

@Entity(tableName = "announcements")
data class AnnouncementEntity(
    @PrimaryKey val id: Int,
    val lang: String,
    val title: String,
    val body: String,
    val link: String?,
    val startsAt: Long?,
    val endsAt: Long?,
    val notify: Boolean,
    val seen: Boolean,
)

@Entity(tableName = "tafsir_cache", primaryKeys = ["edition", "surah", "ayah"])
data class TafsirCacheEntity(val edition: String, val surah: Int, val ayah: Int, val text: String)

@Entity(tableName = "word_cache")
data class WordCacheEntity(@PrimaryKey val key: String, val json: String, val fetchedAt: Long)

@Dao
abstract class TasbihDao {
    @Query("UPDATE tasbih_log SET count = count + :delta, label = :label WHERE date = :date AND presetId = :presetId")
    abstract suspend fun increment(date: String, presetId: String, label: String, delta: Int): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insert(row: TasbihLogEntity)

    @Transaction
    open suspend fun add(date: String, presetId: String, label: String, delta: Int) {
        if (increment(date, presetId, label, delta) == 0) insert(TasbihLogEntity(date, presetId, label, delta))
    }

    @Query("SELECT * FROM tasbih_log WHERE date >= :from ORDER BY date DESC, count DESC")
    abstract fun observeSince(from: String): Flow<List<TasbihLogEntity>>

    @Query("SELECT * FROM tasbih_log")
    abstract suspend fun all(): List<TasbihLogEntity>

    @Query("SELECT * FROM custom_dhikr ORDER BY createdAt")
    abstract fun observeCustom(): Flow<List<CustomDhikrEntity>>

    @Query("SELECT * FROM custom_dhikr")
    abstract suspend fun allCustom(): List<CustomDhikrEntity>

    @Upsert
    abstract suspend fun upsertCustom(item: CustomDhikrEntity): Long

    @Query("DELETE FROM custom_dhikr WHERE id = :id")
    abstract suspend fun deleteCustom(id: Long)

    @Upsert
    abstract suspend fun upsertLogs(rows: List<TasbihLogEntity>)

    @Query("DELETE FROM tasbih_log") abstract suspend fun clearLogs()
    @Query("DELETE FROM custom_dhikr") abstract suspend fun clearCustom()
}

@Dao
interface KazaDao {
    @Query("SELECT * FROM kaza")
    fun observe(): Flow<List<KazaEntity>>

    @Query("SELECT * FROM kaza")
    suspend fun all(): List<KazaEntity>

    @Upsert
    suspend fun upsert(item: KazaEntity)

    @Upsert
    suspend fun upsertAll(items: List<KazaEntity>)

    @Insert
    suspend fun log(entry: KazaLogEntity)

    @Query("SELECT * FROM kaza_log WHERE date >= :from ORDER BY date")
    fun observeLogSince(from: String): Flow<List<KazaLogEntity>>

    @Query("SELECT * FROM kaza_log")
    suspend fun allLogs(): List<KazaLogEntity>

    @Query("SELECT COALESCE(SUM(delta), 0) FROM kaza_log WHERE date = :date AND delta > 0")
    suspend fun doneOn(date: String): Int

    @Query("DELETE FROM kaza") suspend fun clear()
    @Query("DELETE FROM kaza_log") suspend fun clearLogs()
}

@Dao
interface HatimDao {
    @Query("SELECT * FROM hatim ORDER BY completedDate IS NOT NULL, id DESC")
    fun observe(): Flow<List<HatimEntity>>

    @Query("SELECT * FROM hatim")
    suspend fun all(): List<HatimEntity>

    @Query("SELECT * FROM hatim WHERE id = :id")
    suspend fun byId(id: Long): HatimEntity?

    @Upsert
    suspend fun upsert(item: HatimEntity): Long

    @Query("DELETE FROM hatim WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun log(entry: HatimLogEntity)

    @Query("SELECT * FROM hatim_log WHERE date >= :from")
    fun observeLogSince(from: String): Flow<List<HatimLogEntity>>

    @Query("SELECT * FROM hatim_log")
    suspend fun allLogs(): List<HatimLogEntity>

    @Query("SELECT COALESCE(SUM(pages), 0) FROM hatim_log WHERE date = :date")
    suspend fun pagesOn(date: String): Int

    @Query("DELETE FROM hatim") suspend fun clear()
    @Query("DELETE FROM hatim_log") suspend fun clearLogs()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals WHERE active = 1 ORDER BY id")
    fun observeActive(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals")
    suspend fun all(): List<GoalEntity>

    @Upsert
    suspend fun upsert(goal: GoalEntity): Long

    @Query("UPDATE goals SET active = 0 WHERE id = :id")
    suspend fun archive(id: Long)

    @Upsert
    suspend fun upsertLog(entry: GoalLogEntity)

    @Query("SELECT * FROM goal_log WHERE date >= :from")
    fun observeLogSince(from: String): Flow<List<GoalLogEntity>>

    @Query("SELECT * FROM goal_log")
    suspend fun allLogs(): List<GoalLogEntity>

    @Query("SELECT COUNT(*) FROM goal_log l JOIN goals g ON g.id = l.goalId WHERE l.date = :date AND l.value >= g.dailyTarget")
    suspend fun completedOn(date: String): Int

    @Query("DELETE FROM goals") suspend fun clear()
    @Query("DELETE FROM goal_log") suspend fun clearLogs()
}

@Dao
interface CmsDao {
    @Upsert
    suspend fun upsert(items: List<CmsItemEntity>)

    @Query("DELETE FROM cms_items WHERE id IN (:ids)")
    suspend fun delete(ids: List<Int>)

    @Query("SELECT * FROM cms_items WHERE type = :type ORDER BY title")
    fun observeType(type: String): Flow<List<CmsItemEntity>>

    @Query("SELECT * FROM cms_items WHERE type = :type")
    suspend fun byType(type: String): List<CmsItemEntity>

    @Query("SELECT * FROM cms_items WHERE id = :id")
    suspend fun byId(id: Int): CmsItemEntity?

    @Query("SELECT * FROM cms_items WHERE type = :type AND groupKey = :group")
    suspend fun group(type: String, group: String): List<CmsItemEntity>

    @Query("SELECT * FROM cms_items WHERE title LIKE :q OR dataJson LIKE :q LIMIT 60")
    suspend fun search(q: String): List<CmsItemEntity>

    @Upsert
    suspend fun upsertAnnouncements(items: List<AnnouncementEntity>)

    @Query("DELETE FROM announcements WHERE id NOT IN (:keep)")
    suspend fun pruneAnnouncements(keep: List<Int>)

    @Query("DELETE FROM announcements")
    suspend fun clearAnnouncements()

    @Query("SELECT * FROM announcements ORDER BY COALESCE(startsAt, 0) DESC, id DESC")
    fun observeAnnouncements(): Flow<List<AnnouncementEntity>>

    @Query("SELECT * FROM announcements WHERE notify = 1 AND seen = 0")
    suspend fun unseenNotifiable(): List<AnnouncementEntity>

    @Query("UPDATE announcements SET seen = 1 WHERE id IN (:ids)")
    suspend fun markSeen(ids: List<Int>)

    @Query("SELECT text FROM tafsir_cache WHERE edition = :edition AND surah = :surah AND ayah = :ayah")
    suspend fun tafsir(edition: String, surah: Int, ayah: Int): String?

    @Upsert
    suspend fun saveTafsir(items: List<TafsirCacheEntity>)

    @Query("SELECT * FROM word_cache WHERE `key` = :key")
    suspend fun words(key: String): WordCacheEntity?

    @Upsert
    suspend fun saveWords(item: WordCacheEntity)
}

@Database(
    entities = [
        TasbihLogEntity::class, CustomDhikrEntity::class, KazaEntity::class, KazaLogEntity::class, HatimEntity::class,
        HatimLogEntity::class, GoalEntity::class, GoalLogEntity::class, CmsItemEntity::class, AnnouncementEntity::class,
        TafsirCacheEntity::class, WordCacheEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class PlatformDatabase : RoomDatabase() {
    abstract fun tasbihDao(): TasbihDao
    abstract fun kazaDao(): KazaDao
    abstract fun hatimDao(): HatimDao
    abstract fun goalDao(): GoalDao
    abstract fun cmsDao(): CmsDao

    companion object {
        const val NAME = "qiblio_platform.db"
    }
}
