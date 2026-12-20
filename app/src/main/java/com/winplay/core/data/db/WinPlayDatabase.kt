package com.winplay.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        GameEntity::class,
        ModEntryEntity::class,
        SaveSnapshotEntity::class,
        CrashLogEntity::class
    ],
    version = 1,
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

        fun getInstance(context: Context): WinPlayDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WinPlayDatabase::class.java,
                    "winplay_library.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}
