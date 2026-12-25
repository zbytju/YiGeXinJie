package com.yigexinjie.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        HeartEventEntity::class,
        ReflectionEntity::class,
        ScoreHistoryEntity::class,
        GlobalMindStateEntity::class,
        OnePhotoEntity::class,
        SyncJobEntity::class,
        DraftEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun heartEventDao(): HeartEventDao
    abstract fun reflectionDao(): ReflectionDao
    abstract fun scoreHistoryDao(): ScoreHistoryDao
    abstract fun globalMindStateDao(): GlobalMindStateDao
    abstract fun onePhotoDao(): OnePhotoDao
    abstract fun syncJobDao(): SyncJobDao
    abstract fun draftDao(): DraftDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `drafts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `eventTimeMillis` INTEGER NOT NULL,
                        `scoreText` TEXT NOT NULL,
                        `tags` TEXT NOT NULL,
                        `imagePath` TEXT,
                        `imageAssetId` TEXT,
                        `imageCaption` TEXT,
                        `capsuleRemindAtMillis` INTEGER,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "yigexinjie.db"
                ).addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
