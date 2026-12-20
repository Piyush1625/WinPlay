package com.winplay.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM games ORDER BY isFavorite DESC, lastPlayedMs DESC, addedAtMs DESC")
    fun observeAll(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE id = :id")
    fun observeById(id: String): Flow<GameEntity?>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun getById(id: String): GameEntity?

    @Query("SELECT * FROM games WHERE rootPath = :rootPath LIMIT 1")
    suspend fun getByRootPath(rootPath: String): GameEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(game: GameEntity)

    @Update
    suspend fun update(game: GameEntity)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE games SET playTimeMs = playTimeMs + :deltaMs, lastPlayedMs = :nowMs, sessionCount = sessionCount + 1 WHERE id = :id")
    suspend fun recordSession(id: String, deltaMs: Long, nowMs: Long)

    @Query("UPDATE games SET collectionTag = :tag WHERE id = :id")
    suspend fun updateCollectionTag(id: String, tag: String)

    @Query("UPDATE games SET lastSelfHealSummary = :summary WHERE id = :id")
    suspend fun updateSelfHealSummary(id: String, summary: String)
}

@Dao
interface ModDao {
    @Query("SELECT * FROM mods WHERE gameId = :gameId ORDER BY priority ASC, addedAtMs ASC")
    fun observeForGame(gameId: String): Flow<List<ModEntryEntity>>

    @Query("SELECT * FROM mods WHERE gameId = :gameId AND enabled = 1 ORDER BY priority ASC")
    suspend fun getEnabledForGame(gameId: String): List<ModEntryEntity>

    @Query("SELECT * FROM mods ORDER BY addedAtMs DESC")
    fun observeAll(): Flow<List<ModEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(mod: ModEntryEntity)

    @Query("UPDATE mods SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("UPDATE mods SET priority = :priority WHERE id = :id")
    suspend fun setPriority(id: String, priority: Int)

    @Query("DELETE FROM mods WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SaveSnapshotDao {
    @Query("SELECT * FROM save_snapshots WHERE gameId = :gameId ORDER BY createdAtMs DESC")
    fun observeForGame(gameId: String): Flow<List<SaveSnapshotEntity>>

    @Query("SELECT * FROM save_snapshots ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<SaveSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(snapshot: SaveSnapshotEntity)

    @Query("DELETE FROM save_snapshots WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CrashLogDao {
    @Query("SELECT * FROM crash_logs WHERE gameId = :gameId ORDER BY createdAtMs DESC LIMIT 20")
    fun observeForGame(gameId: String): Flow<List<CrashLogEntity>>

    @Query("SELECT * FROM crash_logs ORDER BY createdAtMs DESC LIMIT 50")
    suspend fun getRecentAll(): List<CrashLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: CrashLogEntity)

    @Query("DELETE FROM crash_logs WHERE gameId = :gameId")
    suspend fun clearForGame(gameId: String)
}
