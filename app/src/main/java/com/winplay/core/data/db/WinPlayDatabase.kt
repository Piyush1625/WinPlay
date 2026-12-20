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
    version = 3,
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
                db.execSQL(
                    "ALTER TABLE games ADD COLUMN cheatProfileJson TEXT NOT NULL DEFAULT '{}'"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN collectionTag TEXT NOT NULL DEFAULT 'Playing'")
                db.execSQL("ALTER TABLE games ADD COLUMN sessionCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE games ADD COLUMN lastSelfHealSummary TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): WinPlayDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WinPlayDatabase::class.java,
                    "winplay_library.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
