package com.winplay.core.data.repo

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.winplay.core.audit.WinPlaySelfHealer
import com.winplay.core.data.db.CrashLogEntity
import com.winplay.core.data.db.GameEntity
import com.winplay.core.data.db.ModEntryEntity
import com.winplay.core.data.db.SaveSnapshotEntity
import com.winplay.core.data.db.WinPlayDatabase
import com.winplay.core.saves.SaveBackupManager
import com.winplay.core.scanner.DetectedGameSignature
import com.winplay.core.scanner.EngineType
import com.winplay.core.scanner.FolderFirstScanner
import com.winplay.core.scanner.SafPathResolver
import com.winplay.sdk.WinPlayCheatProfile
import com.winplay.sdk.WinPlayGamepadProfile
import com.winplay.sdk.WinPlayJson
import com.winplay.sdk.WinPlayPerformanceProfile
import com.winplay.sdk.WinPlayTouchLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ImportSummary(
    val addedGames: List<GameEntity>,
    val skippedReason: String? = null
)

class GameLibraryRepository(
    private val context: Context,
    private val db: WinPlayDatabase
) {
    private val gameDao = db.gameDao()
    private val modDao = db.modDao()
    private val saveDao = db.saveSnapshotDao()
    private val crashDao = db.crashLogDao()

    private val managedSavesRoot: File
        get() = File(context.getExternalFilesDir(null) ?: context.filesDir, "winplay_saves").apply { mkdirs() }

    private val backupsRoot: File
        get() = File(context.getExternalFilesDir(null) ?: context.filesDir, "winplay_backups").apply { mkdirs() }

    private val importedGamesRoot: File
        get() = File(context.getExternalFilesDir(null) ?: context.filesDir, "winplay_imported_games").apply { mkdirs() }

    // ---- Games ----

    fun observeGames(): Flow<List<GameEntity>> = gameDao.observeAll()
    fun observeGame(id: String): Flow<GameEntity?> = gameDao.observeById(id)
    suspend fun getGameById(id: String): GameEntity? = gameDao.getById(id)

    suspend fun importFolderTreeUri(treeUri: Uri, scanSubfolders: Boolean): ImportSummary = withContext(Dispatchers.IO) {
        val posixPath = SafPathResolver.resolveTreeUriToPath(treeUri)
            ?: return@withContext ImportSummary(emptyList(), "Could not resolve storage path from selected folder URI.")

        val dir = File(posixPath)
        if (!dir.exists() || !dir.isDirectory) {
            return@withContext ImportSummary(
                emptyList(),
                "Folder not directly readable ($posixPath). Grant 'All Files Access' in Settings for direct folder scanning."
            )
        }

        val signatures = if (scanSubfolders) {
            FolderFirstScanner.scanLibraryParent(dir)
        } else {
            listOfNotNull(FolderFirstScanner.scanDirectory(dir))
        }.ifEmpty {
            listOfNotNull(detectViaSafFallback(treeUri, dir))
        }

        if (signatures.isEmpty()) {
            return@withContext ImportSummary(
                emptyList(),
                "No supported engine signature found in '${dir.name}'. Grant 'All Files Access' in Config if Android hid game files."
            )
        }

        val added = signatures.map { sig -> persistSignature(sig, treeUri.toString()) }
        ImportSummary(added)
    }

    private fun detectViaSafFallback(treeUri: Uri, posixDir: File): DetectedGameSignature? {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        val children = root.listFiles()
        val namesLower = children.mapNotNull { it.name?.lowercase() }.toSet()
        val title = root.name ?: posixDir.name

        // 1. RPG Maker MV / MZ via SAF
        val wwwDoc = children.firstOrNull { it.isDirectory && it.name.equals("www", true) }
        val contentDoc = wwwDoc ?: root
        val contentChildren = contentDoc.listFiles()
        val jsDoc = contentChildren.firstOrNull { it.isDirectory && it.name.equals("js", true) }
        val dataDoc = contentChildren.firstOrNull { it.isDirectory && it.name.equals("data", true) }
        val jsFiles = jsDoc?.listFiles()?.mapNotNull { it.name?.lowercase() }.orEmpty()
        val dataFiles = dataDoc?.listFiles()?.mapNotNull { it.name?.lowercase() }.orEmpty()
        if ("rmmz_core.js" in jsFiles || "rpg_core.js" in jsFiles || "system.json" in dataFiles) {
            val isMz = "rmmz_core.js" in jsFiles || (wwwDoc == null && "rpg_core.js" !in jsFiles)
            val prefix = if (wwwDoc != null) "www/" else ""
            return DetectedGameSignature(
                title = title,
                rootDir = posixDir,
                engineType = if (isMz) EngineType.RPG_MAKER_MZ else EngineType.RPG_MAKER_MV,
                engineVersion = if (isMz) "rmmz-1.x" else "rmmv-1.6",
                entryRelativePath = "${prefix}index.html",
                iconPath = null,
                coverPath = null,
                confidenceReason = "Detected via Android SAF bridge"
            )
        }

        // 2. Ren'Py via SAF
        val gameDoc = children.firstOrNull { it.isDirectory && it.name.equals("game", true) }
        if (gameDoc != null) {
            val gameFiles = gameDoc.listFiles().mapNotNull { it.name?.lowercase() }
            if (gameFiles.any { it.endsWith(".rpy") || it.endsWith(".rpyc") || it.endsWith(".rpa") } || "renpy" in namesLower) {
                return DetectedGameSignature(
                    title = title,
                    rootDir = posixDir,
                    engineType = EngineType.RENPY_8,
                    engineVersion = "renpy-8.3",
                    entryRelativePath = "game",
                    iconPath = null,
                    coverPath = null,
                    confidenceReason = "Detected Ren'Py game/ via SAF bridge"
                )
            }
        }

        // 3. HTML5 index.html via SAF
        if ("index.html" in namesLower) {
            return DetectedGameSignature(
                title = title,
                rootDir = posixDir,
                engineType = EngineType.HTML5_WEB,
                engineVersion = "html5",
                entryRelativePath = "index.html",
                iconPath = null,
                coverPath = null,
                confidenceReason = "Detected HTML5 index.html via SAF bridge"
            )
        }
        return null
    }

    suspend fun importZipUri(zipUri: Uri, displayName: String?): ImportSummary = withContext(Dispatchers.IO) {
        val tempZip = File(context.cacheDir, (displayName ?: "import_${System.currentTimeMillis()}.zip"))
        val copied = runCatching {
            context.contentResolver.openInputStream(zipUri)?.use { input ->
                FileOutputStream(tempZip).use { out -> input.copyTo(out, 64 * 1024) }
            } ?: error("Cannot open selected ZIP archive")
        }
        if (copied.isFailure) {
            return@withContext ImportSummary(emptyList(), copied.exceptionOrNull()?.message)
        }
        return@withContext try {
            val sig = FolderFirstScanner.extractZipAndScan(tempZip, importedGamesRoot)
                ?: return@withContext ImportSummary(emptyList(), "Extracted ZIP, but no recognized game engine signature was found.")
            val entity = persistSignature(sig, zipUri.toString())
            ImportSummary(listOf(entity))
        } catch (e: Exception) {
            ImportSummary(emptyList(), "ZIP import failed: ${e.message}")
        } finally {
            tempZip.delete()
        }
    }

    private suspend fun persistSignature(sig: DetectedGameSignature, treeUri: String): GameEntity {
        val existing = gameDao.getByRootPath(sig.rootDir.absolutePath)
        val id = existing?.id ?: UUID.randomUUID().toString()
        val saveDir = existing?.saveDirPath?.let { File(it) }
            ?: File(managedSavesRoot, id).apply { mkdirs() }
        saveDir.mkdirs()

        val coversDir = File(context.filesDir, "winplay_covers").apply { mkdirs() }
        val resolvedCover = sig.coverPath ?: existing?.coverPath ?: WinPlaySelfHealer.autoExtractRealCoverArt(
            gameRoot = sig.rootDir,
            engineType = sig.engineType,
            coversDir = coversDir,
            gameId = id
        )
        val defaultCollection = existing?.collectionTag ?: when (sig.engineType) {
            EngineType.RENPY_8, EngineType.RENPY_7 -> "Visual Novels"
            EngineType.RPG_MAKER_MV, EngineType.RPG_MAKER_MZ, EngineType.RPG_MAKER_XP_VX_ACE, EngineType.RPG_MAKER_2000_2003 -> "RPGs"
            else -> "Playing"
        }

        val entity = GameEntity(
            id = id,
            title = existing?.title ?: sig.title,
            engineTypeId = sig.engineType.id,
            engineVersion = sig.engineVersion,
            rootPath = sig.rootDir.absolutePath,
            treeUri = treeUri,
            entryRelativePath = sig.entryRelativePath,
            saveDirPath = saveDir.absolutePath,
            iconPath = sig.iconPath ?: existing?.iconPath,
            coverPath = resolvedCover,
            windowsExePath = sig.windowsExePath,
            subRuntimeHint = sig.subRuntimeHint,
            confidenceReason = sig.confidenceReason,
            isFavorite = existing?.isFavorite ?: false,
            playTimeMs = existing?.playTimeMs ?: 0L,
            lastPlayedMs = existing?.lastPlayedMs ?: 0L,
            addedAtMs = existing?.addedAtMs ?: System.currentTimeMillis(),
            debugMode = existing?.debugMode ?: false,
            collectionTag = defaultCollection,
            sessionCount = existing?.sessionCount ?: 0,
            lastSelfHealSummary = existing?.lastSelfHealSummary ?: "",
            touchLayoutJson = existing?.touchLayoutJson ?: WinPlayJson.encodeToString(
                WinPlayTouchLayout.serializer(),
                if (sig.engineType == EngineType.RENPY_8 || sig.engineType == EngineType.RENPY_7) {
                    WinPlayTouchLayout.visualNovelMinimal()
                } else {
                    WinPlayTouchLayout.defaultLayout()
                }
            ),
            gamepadProfileJson = existing?.gamepadProfileJson ?: WinPlayJson.encodeToString(
                WinPlayGamepadProfile.serializer(),
                WinPlayGamepadProfile.defaultRpgMaker()
            ),
            perfProfileJson = existing?.perfProfileJson ?: WinPlayJson.encodeToString(
                WinPlayPerformanceProfile.serializer(),
                WinPlayPerformanceProfile()
            ),
            cheatProfileJson = existing?.cheatProfileJson ?: WinPlayJson.encodeToString(
                WinPlayCheatProfile.serializer(),
                WinPlayCheatProfile()
            )
        )
        gameDao.upsert(entity)
        return entity
    }

    suspend fun toggleFavorite(game: GameEntity) {
        gameDao.update(game.copy(isFavorite = !game.isFavorite))
    }

    suspend fun updateTitle(game: GameEntity, newTitle: String) {
        if (newTitle.isNotBlank()) gameDao.update(game.copy(title = newTitle.trim()))
    }

    suspend fun updateCollectionTag(gameId: String, tag: String) {
        gameDao.updateCollectionTag(gameId, tag.ifBlank { "Playing" })
    }

    suspend fun updateSelfHealSummary(gameId: String, summary: String) {
        gameDao.updateSelfHealSummary(gameId, summary.take(200))
    }

    suspend fun setCoverArtFile(gameId: String, filePath: String) {
        val current = gameDao.getById(gameId) ?: return
        if (File(filePath).isFile) gameDao.update(current.copy(coverPath = filePath))
    }

    suspend fun rescanMissingCoverArt(games: List<GameEntity>): Int = withContext(Dispatchers.IO) {
        val coversDir = File(context.filesDir, "winplay_covers").apply { mkdirs() }
        var found = 0
        for (g in games) {
            val hasCover = !g.coverPath.isNullOrBlank() && File(g.coverPath).isFile
            if (!hasCover) {
                val extracted = WinPlaySelfHealer.autoExtractRealCoverArt(
                    gameRoot = File(g.rootPath),
                    engineType = EngineType.byId(g.engineTypeId),
                    coversDir = coversDir,
                    gameId = g.id
                )
                if (extracted != null) {
                    gameDao.update(g.copy(coverPath = extracted))
                    found++
                }
            }
        }
        found
    }

    fun listGameScreenshots(gameTitle: String): List<File> {
        val outDir = File(context.getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES) ?: context.filesDir, "WinPlay")
        if (!outDir.isDirectory) return emptyList()
        val prefix = gameTitle.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(30)
        return outDir.listFiles { f -> f.isFile && f.extension.equals("png", true) && f.name.startsWith(prefix) }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
    }

    suspend fun updateDebugMode(game: GameEntity, debug: Boolean) {
        gameDao.update(game.copy(debugMode = debug))
    }

    suspend fun updateTouchLayout(gameId: String, layout: WinPlayTouchLayout) {
        val current = gameDao.getById(gameId) ?: return
        val encoded = WinPlayJson.encodeToString(WinPlayTouchLayout.serializer(), layout)
        gameDao.update(current.copy(touchLayoutJson = encoded))
    }

    suspend fun updateGamepadProfile(gameId: String, profile: WinPlayGamepadProfile) {
        val current = gameDao.getById(gameId) ?: return
        val encoded = WinPlayJson.encodeToString(WinPlayGamepadProfile.serializer(), profile)
        gameDao.update(current.copy(gamepadProfileJson = encoded))
    }

    suspend fun updatePerfProfile(gameId: String, profile: WinPlayPerformanceProfile) {
        val current = gameDao.getById(gameId) ?: return
        val encoded = WinPlayJson.encodeToString(WinPlayPerformanceProfile.serializer(), profile)
        gameDao.update(current.copy(perfProfileJson = encoded))
    }

    suspend fun updateCheatProfile(gameId: String, profile: WinPlayCheatProfile) {
        val current = gameDao.getById(gameId) ?: return
        val encoded = WinPlayJson.encodeToString(WinPlayCheatProfile.serializer(), profile)
        gameDao.update(current.copy(cheatProfileJson = encoded))
    }

    suspend fun updateCoverArtFromUri(gameId: String, imageUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val current = gameDao.getById(gameId) ?: error("Game not found")
            val coversDir = File(context.filesDir, "winplay_covers").apply { mkdirs() }
            val outFile = File(coversDir, "${gameId}_${System.currentTimeMillis()}.img")
            context.contentResolver.openInputStream(imageUri)?.use { input ->
                FileOutputStream(outFile).use { out -> input.copyTo(out, 32 * 1024) }
            } ?: error("Cannot read selected image")
            gameDao.update(current.copy(coverPath = outFile.absolutePath))
            outFile.absolutePath
        }
    }

    suspend fun deleteGame(gameId: String) {
        gameDao.deleteById(gameId)
    }

    suspend fun recordSession(gameId: String, deltaMs: Long) {
        gameDao.recordSession(gameId, deltaMs, System.currentTimeMillis())
    }

    // ---- Non-Destructive Mods ----

    fun observeModsForGame(gameId: String): Flow<List<ModEntryEntity>> = modDao.observeForGame(gameId)
    fun observeAllMods(): Flow<List<ModEntryEntity>> = modDao.observeAll()
    suspend fun getEnabledModsForGame(gameId: String): List<ModEntryEntity> = modDao.getEnabledForGame(gameId)

    suspend fun addModFromTreeUri(gameId: String, treeUri: Uri): Result<ModEntryEntity> = withContext(Dispatchers.IO) {
        val path = SafPathResolver.resolveTreeUriToPath(treeUri)
            ?: return@withContext Result.failure(IllegalArgumentException("Cannot resolve mod folder path"))
        val dir = File(path)
        if (!dir.isDirectory) {
            return@withContext Result.failure(IllegalArgumentException("Mod folder is not readable: $path"))
        }
        val existing = modDao.getEnabledForGame(gameId)
        val entry = ModEntryEntity(
            id = UUID.randomUUID().toString(),
            gameId = gameId,
            name = dir.name,
            modDirPath = dir.absolutePath,
            enabled = true,
            priority = existing.size
        )
        modDao.upsert(entry)
        Result.success(entry)
    }

    suspend fun setModEnabled(modId: String, enabled: Boolean) = modDao.setEnabled(modId, enabled)

    suspend fun swapModPriorities(first: ModEntryEntity, second: ModEntryEntity) {
        modDao.setPriority(first.id, second.priority)
        modDao.setPriority(second.id, first.priority)
    }

    suspend fun deleteMod(modId: String) = modDao.deleteById(modId)

    // ---- Save Auto-Discovery & ZIP Backups ----

    fun observeSnapshotsForGame(gameId: String): Flow<List<SaveSnapshotEntity>> = saveDao.observeForGame(gameId)
    fun observeAllSnapshots(): Flow<List<SaveSnapshotEntity>> = saveDao.observeAll()

    suspend fun createSaveSnapshot(game: GameEntity, label: String): Result<SaveSnapshotEntity> =
        withContext(Dispatchers.IO) {
            val id = UUID.randomUUID().toString()
            val outZip = File(backupsRoot, "${game.id}_${System.currentTimeMillis()}.zip")
            val result = SaveBackupManager.createBackupZip(
                gameRoot = File(game.rootPath),
                managedSaveDir = File(game.saveDirPath),
                engineType = EngineType.byId(game.engineTypeId),
                outZip = outZip
            )
            result.map { info ->
                val entity = SaveSnapshotEntity(
                    id = id,
                    gameId = game.id,
                    label = label.ifBlank { "Snapshot" },
                    zipPath = info.zipFile.absolutePath,
                    fileCount = info.fileCount,
                    sizeBytes = info.sizeBytes
                )
                saveDao.insert(entity)
                entity
            }
        }

    suspend fun restoreSaveSnapshot(game: GameEntity, snapshot: SaveSnapshotEntity): Result<Int> =
        withContext(Dispatchers.IO) {
            SaveBackupManager.restoreBackupZip(
                zipFile = File(snapshot.zipPath),
                gameRoot = File(game.rootPath),
                managedSaveDir = File(game.saveDirPath)
            )
        }

    suspend fun exportSnapshotToUri(snapshot: SaveSnapshotEntity, destUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    SaveBackupManager.exportZipToStream(File(snapshot.zipPath), out)
                } ?: error("Cannot write to export destination")
            }
        }

    suspend fun importSaveZipUri(game: GameEntity, zipUri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(zipUri)?.use { input ->
                    SaveBackupManager.restoreFromStream(input, File(game.rootPath), File(game.saveDirPath))
                } ?: error("Cannot open save ZIP")
            }
        }

    suspend fun deleteSnapshot(snapshot: SaveSnapshotEntity) = withContext(Dispatchers.IO) {
        runCatching { File(snapshot.zipPath).delete() }
        saveDao.deleteById(snapshot.id)
    }

    // ---- Crash Logs ----

    fun observeCrashLogs(gameId: String): Flow<List<CrashLogEntity>> = crashDao.observeForGame(gameId)
    suspend fun getAllRecentCrashes(): List<CrashLogEntity> = crashDao.getRecentAll()

    suspend fun saveCrashLog(gameId: String, engineId: String, summary: String, traceback: String) {
        crashDao.insert(
            CrashLogEntity(
                id = UUID.randomUUID().toString(),
                gameId = gameId,
                engineId = engineId,
                summary = summary.take(240),
                traceback = traceback.take(32_000)
            )
        )
    }

    suspend fun clearCrashLogs(gameId: String) = crashDao.clearForGame(gameId)
}
