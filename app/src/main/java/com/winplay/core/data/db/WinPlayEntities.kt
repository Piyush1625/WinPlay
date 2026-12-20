package com.winplay.core.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.winplay.sdk.WinPlayCheatProfile
import com.winplay.sdk.WinPlayGamepadProfile
import com.winplay.sdk.WinPlayJson
import com.winplay.sdk.WinPlayPerformanceProfile
import com.winplay.sdk.WinPlayTouchLayout

@Entity(tableName = "games")
data class GameEntity(
    @PrimaryKey val id: String,
    val title: String,
    val engineTypeId: String,
    val engineVersion: String,
    val rootPath: String,
    val treeUri: String,
    val entryRelativePath: String,
    val saveDirPath: String,
    val iconPath: String? = null,
    val coverPath: String? = null,
    val windowsExePath: String? = null,
    val subRuntimeHint: String = "",
    val confidenceReason: String = "",
    val isFavorite: Boolean = false,
    val playTimeMs: Long = 0L,
    val lastPlayedMs: Long = 0L,
    val addedAtMs: Long = System.currentTimeMillis(),
    val debugMode: Boolean = false,
    val collectionTag: String = "Playing",
    val sessionCount: Int = 0,
    val lastSelfHealSummary: String = "",
    val touchLayoutJson: String = WinPlayJson.encodeToString(
        WinPlayTouchLayout.serializer(),
        WinPlayTouchLayout.defaultLayout()
    ),
    val gamepadProfileJson: String = WinPlayJson.encodeToString(
        WinPlayGamepadProfile.serializer(),
        WinPlayGamepadProfile.defaultRpgMaker()
    ),
    val perfProfileJson: String = WinPlayJson.encodeToString(
        WinPlayPerformanceProfile.serializer(),
        WinPlayPerformanceProfile()
    ),
    val cheatProfileJson: String = WinPlayJson.encodeToString(
        WinPlayCheatProfile.serializer(),
        WinPlayCheatProfile()
    )
) {
    fun touchLayout(): WinPlayTouchLayout =
        runCatching { WinPlayJson.decodeFromString(WinPlayTouchLayout.serializer(), touchLayoutJson) }
            .getOrDefault(WinPlayTouchLayout.defaultLayout())

    fun gamepadProfile(): WinPlayGamepadProfile =
        runCatching { WinPlayJson.decodeFromString(WinPlayGamepadProfile.serializer(), gamepadProfileJson) }
            .getOrDefault(WinPlayGamepadProfile.defaultRpgMaker())

    fun perfProfile(): WinPlayPerformanceProfile =
        runCatching { WinPlayJson.decodeFromString(WinPlayPerformanceProfile.serializer(), perfProfileJson) }
            .getOrDefault(WinPlayPerformanceProfile())

    fun cheatProfile(): WinPlayCheatProfile =
        runCatching { WinPlayJson.decodeFromString(WinPlayCheatProfile.serializer(), cheatProfileJson) }
            .getOrDefault(WinPlayCheatProfile())
}

@Entity(
    tableName = "mods",
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("gameId")]
)
data class ModEntryEntity(
    @PrimaryKey val id: String,
    val gameId: String,
    val name: String,
    val modDirPath: String,
    val enabled: Boolean = true,
    val priority: Int = 0,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "save_snapshots",
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("gameId")]
)
data class SaveSnapshotEntity(
    @PrimaryKey val id: String,
    val gameId: String,
    val label: String,
    val zipPath: String,
    val fileCount: Int,
    val sizeBytes: Long,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "crash_logs",
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("gameId")]
)
data class CrashLogEntity(
    @PrimaryKey val id: String,
    val gameId: String,
    val engineId: String,
    val summary: String,
    val traceback: String,
    val createdAtMs: Long = System.currentTimeMillis()
)
