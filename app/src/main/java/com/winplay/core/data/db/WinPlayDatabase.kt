package com.winplay.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        GameEntity::class,
        ModEntryEntity::class,
        SaveSnapshotEntity::class,
        CrashLogEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class WinPlayDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao
    abstract fun modDao(): ModDao
    abstract fun saveSnapshotDao(): SaveSnapshotDao
    abstract fun crashLogDao(): CrashLogDao

    companion object {
        @Volatile
        private var instance: WinPlayDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN cheatProfileJson TEXT NOT NULL DEFAULT '{}'")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN collectionTag TEXT NOT NULL DEFAULT 'Playing'")
                db.execSQL("ALTER TABLE games ADD COLUMN sessionCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE games ADD COLUMN lastSelfHealSummary TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS games_v4 (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        engineTypeId TEXT NOT NULL,
                        engineVersion TEXT NOT NULL,
                        rootPath TEXT NOT NULL,
                        treeUri TEXT NOT NULL,
                        entryRelativePath TEXT NOT NULL,
                        saveDirPath TEXT NOT NULL,
                        iconPath TEXT,
                        coverPath TEXT,
                        windowsExePath TEXT,
                        subRuntimeHint TEXT NOT NULL,
                        confidenceReason TEXT NOT NULL,
                        isFavorite INTEGER NOT NULL,
                        playTimeMs INTEGER NOT NULL,
                        lastPlayedMs INTEGER NOT NULL,
                        addedAtMs INTEGER NOT NULL,
                        debugMode INTEGER NOT NULL,
                        collectionTag TEXT NOT NULL,
                        sessionCount INTEGER NOT NULL,
                        touchLayoutJson TEXT NOT NULL,
                        gamepadProfileJson TEXT NOT NULL,
                        perfProfileJson TEXT NOT NULL,
                        cheatProfileJson TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO games_v4 (
                        id, title, engineTypeId, engineVersion, rootPath, treeUri, entryRelativePath,
                        saveDirPath, iconPath, coverPath, windowsExePath, subRuntimeHint, confidenceReason,
                        isFavorite, playTimeMs, lastPlayedMs, addedAtMs, debugMode, collectionTag,
                        sessionCount, touchLayoutJson, gamepadProfileJson, perfProfileJson, cheatProfileJson
                    )
                    SELECT
                        id, title, engineTypeId, engineVersion, rootPath, treeUri, entryRelativePath,
                        saveDirPath, iconPath, coverPath, windowsExePath, subRuntimeHint, confidenceReason,
                        isFavorite, playTimeMs, lastPlayedMs, addedAtMs, debugMode, collectionTag,
                        sessionCount, touchLayoutJson, gamepadProfileJson, perfProfileJson, cheatProfileJson
                    FROM games
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE games")
                db.execSQL("ALTER TABLE games_v4 RENAME TO games")
            }
        }

        fun getInstance(context: Context): WinPlayDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WinPlayDatabase::class.java,
                    "winplay_library.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
