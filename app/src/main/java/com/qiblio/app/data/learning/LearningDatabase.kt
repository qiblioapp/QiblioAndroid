package com.qiblio.app.data.learning

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import javax.inject.Singleton

/*
 * Separate on-device database for the Education Center (bundled curriculum, quiz pool, test results).
 *
 * Why a separate file (qiblio_learning.db) instead of a new version of qiblio_platform.db:
 * the existing user databases are not touched at all, so an update can never lose personal
 * records. Content tables (lessons, bundled questions) are re-imported from the APK assets when
 * the bundled pack version changes; quiz attempts are user data and are kept across pack updates.
 * Roll-back plan: an older app version simply ignores this file; deleting it only removes the
 * test history, the curriculum is re-imported on the next start.
 */

/** Version of each bundled content pack that is currently imported. */
@Entity(tableName = "pack_info")
data class PackInfoEntity(
    @PrimaryKey val name: String,
    val version: Int,
    val importedAt: Long,
)

/** A lesson of the bundled (offline) curriculum. */
@Entity(tableName = "lesson")
data class LessonEntity(
    @PrimaryKey val id: String,
    val lang: String,
    val category: String,
    val sortOrder: Int,
    val title: String,
    val summary: String,
    val body: String,
    val madhhabNote: String,
    /** JSON array of {title, note}. */
    val sourcesJson: String,
    /** JSON array of "surah:ayah". */
    val quranRefsJson: String,
    val packVersion: Int,
)

/** A bundled, editor-written quiz question (generated questions are built in code). */
@Entity(tableName = "quiz_question")
data class QuizQuestionEntity(
    @PrimaryKey val id: String,
    val lang: String,
    val category: String,
    val prompt: String,
    /** JSON array of exactly four options. */
    val optionsJson: String,
    val correctIndex: Int,
    val explanation: String,
    val source: String,
    val packVersion: Int,
)

/** One finished test. */
@Entity(tableName = "quiz_attempt")
data class QuizAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val finishedAt: Long,
    val lang: String,
    val total: Int,
    val correct: Int,
    val wrong: Int,
    val score: Int,
)

/** Every answer of a test, with a snapshot of the question so old results stay readable. */
@Entity(tableName = "quiz_answer", primaryKeys = ["attemptId", "position"])
data class QuizAnswerEntity(
    val attemptId: Long,
    val position: Int,
    val questionId: String,
    val category: String,
    val prompt: String,
    val optionsJson: String,
    val correctIndex: Int,
    val chosenIndex: Int,
    val source: String,
)

@Dao
abstract class LearningDao {
    @Query("SELECT * FROM pack_info WHERE name = :name")
    abstract suspend fun pack(name: String): PackInfoEntity?

    @Upsert
    abstract suspend fun savePack(info: PackInfoEntity)

    @Query("DELETE FROM lesson WHERE lang = :lang")
    abstract suspend fun deleteLessons(lang: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertLessons(items: List<LessonEntity>)

    @Transaction
    open suspend fun replaceLessons(lang: String, items: List<LessonEntity>) {
        deleteLessons(lang)
        insertLessons(items)
    }

    @Query("SELECT * FROM lesson WHERE lang = :lang ORDER BY category, sortOrder")
    abstract fun observeLessons(lang: String): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lesson WHERE id = :id")
    abstract suspend fun lesson(id: String): LessonEntity?

    @Query("DELETE FROM quiz_question WHERE lang = :lang")
    abstract suspend fun deleteQuestions(lang: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertQuestions(items: List<QuizQuestionEntity>)

    @Transaction
    open suspend fun replaceQuestions(lang: String, items: List<QuizQuestionEntity>) {
        deleteQuestions(lang)
        insertQuestions(items)
    }

    @Query("SELECT * FROM quiz_question WHERE lang = :lang")
    abstract suspend fun questions(lang: String): List<QuizQuestionEntity>

    @Insert
    abstract suspend fun insertAttempt(attempt: QuizAttemptEntity): Long

    @Insert
    abstract suspend fun insertAnswers(answers: List<QuizAnswerEntity>)

    @Transaction
    open suspend fun saveAttempt(attempt: QuizAttemptEntity, answers: List<QuizAnswerEntity>): Long {
        val id = insertAttempt(attempt)
        insertAnswers(answers.map { it.copy(attemptId = id) })
        return id
    }

    @Query("SELECT * FROM quiz_attempt ORDER BY finishedAt DESC LIMIT :limit")
    abstract fun observeRecentAttempts(limit: Int): Flow<List<QuizAttemptEntity>>

    @Query("SELECT * FROM quiz_answer WHERE attemptId = :attemptId ORDER BY position")
    abstract suspend fun answers(attemptId: Long): List<QuizAnswerEntity>

    /** Question ids of the most recent answers, newest first (used to avoid repeats). */
    @Query("SELECT a.questionId FROM quiz_answer a JOIN quiz_attempt t ON t.id = a.attemptId ORDER BY t.finishedAt DESC, a.position LIMIT :limit")
    abstract suspend fun recentQuestionIds(limit: Int): List<String>

    /** Keeps the history small: only the newest [keep] attempts and their answers remain. */
    @Query("DELETE FROM quiz_answer WHERE attemptId NOT IN (SELECT id FROM quiz_attempt ORDER BY finishedAt DESC LIMIT :keep)")
    abstract suspend fun pruneAnswers(keep: Int)

    @Query("DELETE FROM quiz_attempt WHERE id NOT IN (SELECT id FROM quiz_attempt ORDER BY finishedAt DESC LIMIT :keep)")
    abstract suspend fun pruneAttempts(keep: Int)
}

@Database(
    entities = [PackInfoEntity::class, LessonEntity::class, QuizQuestionEntity::class, QuizAttemptEntity::class, QuizAnswerEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class LearningDatabase : RoomDatabase() {
    abstract fun dao(): LearningDao

    companion object {
        const val NAME = "qiblio_learning.db"
    }
}

@Module
@InstallIn(SingletonComponent::class)
object LearningModule {
    @Provides
    @Singleton
    fun provideLearningDatabase(@ApplicationContext context: Context): LearningDatabase =
        Room.databaseBuilder(context, LearningDatabase::class.java, LearningDatabase.NAME).build()

    @Provides
    fun provideLearningDao(db: LearningDatabase): LearningDao = db.dao()
}
