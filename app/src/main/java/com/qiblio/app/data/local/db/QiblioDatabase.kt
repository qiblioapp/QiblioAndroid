package com.qiblio.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        SurahEntity::class,
        AyahEntity::class,
        AyahTextEntity::class,
        EditionEntity::class,
        AyahMarkEntity::class,
        ReadingHistoryEntity::class,
        FavoriteDuaEntity::class,
        HadithEntity::class,
        DailySelectionEntity::class,
        AudioUrlEntity::class,
        AudioDownloadEntity::class,
        WorshipLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class QiblioDatabase : RoomDatabase() {
    abstract fun quranDao(): QuranDao
    abstract fun userDataDao(): UserDataDao
    abstract fun hadithDao(): HadithDao
    abstract fun dailyDao(): DailyDao
    abstract fun audioDao(): AudioDao
    abstract fun worshipDao(): WorshipDao

    companion object {
        const val NAME = "qiblio.db"
    }
}
