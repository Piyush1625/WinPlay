package com.winplay.core.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.winplay.core.WinPlayApp
import com.winplay.core.audit.AiDiagnosis
import com.winplay.core.audit.AiHealthSnapshot
import com.winplay.core.audit.AiRepairAction
import com.winplay.core.audit.AuditReport
import com.winplay.core.audit.SelfHealEvent
import com.winplay.core.audit.WinPlayBugAuditor
import com.winplay.core.audit.WinPlaySelfHealer
import com.winplay.core.runtime.ModConflictInfo
import com.winplay.core.runtime.ModOverlayVfs
import com.winplay.core.runtime.RenPyWebPackBuilder
import com.winplay.core.saves.RtpAndCloudManager
import com.winplay.core.saves.RtpSlotStatus
import com.winplay.core.data.db.CrashLogEntity
import com.winplay.core.data.db.GameEntity
import com.winplay.core.data.db.ModEntryEntity
import com.winplay.core.data.db.SaveSnapshotEntity
import com.winplay.core.data.prefs.WinPlayAppSettings
import com.winplay.core.plugin.InstalledPluginInfo
import com.winplay.core.plugin.PluginDownloadState
import com.winplay.core.plugin.PluginHubItem
import com.winplay.core.plugin.PluginVersionMatcher
import com.winplay.core.plugin.WindowsContainerApp
import com.winplay.core.scanner.EngineType
import com.winplay.core.scanner.ExecutionBackend
import com.winplay.sdk.WinPlayCheatProfile
import com.winplay.sdk.WinPlayGamepadProfile
import com.winplay.sdk.WinPlayLaunchRequest
import com.winplay.sdk.WinPlayPerformanceProfile
import com.winplay.sdk.WinPlayPluginCatalogEntry
import com.winplay.sdk.WinPlayPluginHelper
import com.winplay.sdk.WinPlayTouchLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class WinPlayViewModel(application: Application) : AndroidViewModel(application) {

    private val app = WinPlayApp.from(application)
    private val repo = app.repository
    private var activeDownloadJob: Job? = null

    val games: StateFlow<List<GameEntity>> = repo.observeGames()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allSnapshots: StateFlow<List<SaveSnapshotEntity>> = repo.observeAllSnapshots()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allMods: StateFlow<List<ModEntryEntity>> = repo.observeAllMods()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<WinPlayAppSettings> = app.settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WinPlayAppSettings())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _engineFilter = MutableStateFlow<String?>(null)
    val engineFilter: StateFlow<String?> = _engineFilter.asStateFlow()

    private val _installedPlugins = MutableStateFlow<List<InstalledPluginInfo>>(emptyList())
    val installedPlugins: StateFlow<List<InstalledPluginInfo>> = _installedPlugins.asStateFlow()

    private val _pluginHubItems = MutableStateFlow<List<PluginHubItem>>(emptyList())
    val pluginHubItems: StateFlow<List<PluginHubItem>> = _pluginHubItems.asStateFlow()

    private val _hubOnline = MutableStateFlow(false)
    val hubOnline: StateFlow<Boolean> = _hubOnline.asStateFlow()

    private val _hubLoading = MutableStateFlow(false)
    val hubLoading: StateFlow<Boolean> = _hubLoading.asStateFlow()

    private val _downloadState = MutableStateFlow<PluginDownloadState>(PluginDownloadState.Idle)
    val downloadState: StateFlow<PluginDownloadState> = _downloadState.asStateFlow()

    private val _windowsContainers = MutableStateFlow<List<WindowsContainerApp>>(emptyList())
    val windowsContainers: StateFlow<List<WindowsContainerApp>> = _windowsContainers.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _auditReport = MutableStateFlow<AuditReport?>(null)
    val auditReport: StateFlow<AuditReport?> = _auditReport.asStateFlow()

    private val _auditRunning = MutableStateFlow(false)
    val auditRunning: StateFlow<Boolean> = _auditRunning.asStateFlow()

    private val _aiHealthSnapshot = MutableStateFlow<AiHealthSnapshot?>(null)
    val aiHealthSnapshot: StateFlow<AiHealthSnapshot?> = _aiHealthSnapshot.asStateFlow()

    private val _aiHealRunning = MutableStateFlow(false)
    val aiHealRunning: StateFlow<Boolean> = _aiHealRunning.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _rtpSlots = MutableStateFlow<List<RtpSlotStatus>>(emptyList())
    val rtpSlots: StateFlow<List<RtpSlotStatus>> = _rtpSlots.asStateFlow()

    val selfHealEvents: StateFlow<List<SelfHealEvent>> = WinPlaySelfHealer.events

    init {
        refreshEnvironment()
    }

    fun clearStatusMessage() { _statusMessage.value = null }
    fun showStatus(msg: String) { _statusMessage.value = msg }
    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setEngineFilter(engineId: String?) { _engineFilter.value = engineId }

    fun refreshEnvironment() {
        viewModelScope.launch {
            _hubLoading.value = true
            val installed = withContext(Dispatchers.IO) { app.pluginDiscovery.discoverInstalledPlugins() }
            val containers = withContext(Dispatchers.IO) { app.windowsHandoff.detectInstalledContainers() }
            _installedPlugins.value = installed
            _windowsContainers.value = containers
            val url = settings.first().pluginHubManifestUrl
            val (catalog, online) = app.pluginHub.fetchCatalog(url)
            _pluginHubItems.value = catalog
            _hubOnline.value = online
            _cacheSizeBytes.value = withContext(Dispatchers.IO) { RenPyWebPackBuilder.getPackCacheSizeBytes(app.cacheDir) }
            _rtpSlots.value = withContext(Dispatchers.IO) { RtpAndCloudManager.inspectRtpSlots(app, settings.first().rtpBaseDirPath) }
            _hubLoading.value = false
        }
    }

    // ---- Game Import ----

    fun importFolder(treeUri: Uri, scanSubfolders: Boolean) {
        viewModelScope.launch {
            val summary = repo.importFolderTreeUri(treeUri, scanSubfolders)
            _statusMessage.value = if (summary.addedGames.isNotEmpty()) {
                "Imported ${summary.addedGames.size} title(s): ${summary.addedGames.joinToString { it.title }}"
            } else {
                summary.skippedReason ?: "No games detected in selected folder."
            }
        }
    }

    fun importZip(zipUri: Uri, displayName: String?) {
        viewModelScope.launch {
            _statusMessage.value = "Extracting & auto-scanning archive..."
            val summary = repo.importZipUri(zipUri, displayName)
            _statusMessage.value = if (summary.addedGames.isNotEmpty()) {
                "Imported from ZIP: ${summary.addedGames.first().title}"
            } else {
                summary.skippedReason ?: "ZIP archive did not contain a recognized game engine."
            }
        }
    }

    // ---- Game Detail & Cheats ----

    fun observeModsForGame(gameId: String): Flow<List<ModEntryEntity>> = repo.observeModsForGame(gameId)
    fun observeSnapshotsForGame(gameId: String): Flow<List<SaveSnapshotEntity>> = repo.observeSnapshotsForGame(gameId)
    fun observeCrashLogs(gameId: String): Flow<List<CrashLogEntity>> = repo.observeCrashLogs(gameId)

    fun toggleFavorite(game: GameEntity) = viewModelScope.launch { repo.toggleFavorite(game) }
    fun updateGameTitle(game: GameEntity, title: String) = viewModelScope.launch {
        repo.updateTitle(game, title)
        _statusMessage.value = "Renamed title to '${title.trim()}'"
    }
    fun updateCollectionTag(gameId: String, tag: String) = viewModelScope.launch {
        repo.updateCollectionTag(gameId, tag)
        _statusMessage.value = "Moved to '$tag'"
    }
    fun setScreenshotAsCover(gameId: String, path: String) = viewModelScope.launch {
        repo.setCoverArtFile(gameId, path)
        _statusMessage.value = "Screenshot applied as game poster!"
    }
    fun listGameScreenshots(gameTitle: String): List<File> = repo.listGameScreenshots(gameTitle)
    fun detectModConflicts(mods: List<ModEntryEntity>): List<ModConflictInfo> =
        ModOverlayVfs.detectModConflicts(mods.filter { it.enabled }.map { it.name to File(it.modDirPath) })

    fun openAiHealCenter(hasAllFilesAccess: Boolean) = viewModelScope.launch {
        _aiHealRunning.value = true
        val snapshot = withContext(Dispatchers.IO) {
            val crashes = repo.getAllRecentCrashes()
            val cacheBytes = RenPyWebPackBuilder.getPackCacheSizeBytes(app.cacheDir)
            _cacheSizeBytes.value = cacheBytes
            val hasRenPy = app.runtimePacks.getRuntimeDir(EngineType.RENPY_8.pluginEngineId) != null ||
                app.runtimePacks.getRuntimeDir(EngineType.RENPY_7.pluginEngineId) != null
            WinPlaySelfHealer.buildHealthSnapshot(
                hasAllFilesAccess = hasAllFilesAccess,
                hasRenPyRuntimePack = hasRenPy,
                games = games.value,
                mods = allMods.value,
                snapshots = allSnapshots.value,
                crashes = crashes,
                cacheBytes = cacheBytes
            )
        }
        _aiHealthSnapshot.value = snapshot
        _aiHealRunning.value = false
    }

    fun dismissAiHealCenter() {
        _aiHealthSnapshot.value = null
    }

    fun runDeepAiAutoHeal(hasAllFilesAccess: Boolean) = viewModelScope.launch {
        _aiHealRunning.value = true
        val fixedCovers = repo.rescanMissingCoverArt(games.value)
        var disabledMods = 0
        var badSaves = 0
        var tunedProfiles = 0
        var clearedPacks = 0
        var healedCrashes = 0

        withContext(Dispatchers.IO) {
            // 1. Disable missing mod folders
            allMods.value.forEach { m ->
                if (m.enabled && !File(m.modDirPath).isDirectory) {
                    repo.setModEnabled(m.id, false)
                    disabledMods++
                }
            }
            if (disabledMods > 0) {
                WinPlaySelfHealer.recordHeal("Mods", "$disabledMods missing mod folder(s)", "Auto-disabled broken mod layers")
            }

            // 2. Prune corrupt save ZIPs
            allSnapshots.value.forEach { s ->
                if (!com.winplay.core.plugin.RuntimePackManager.isValidZipOrApkFile(File(s.zipPath))) {
                    repo.deleteSnapshot(s)
                    badSaves++
                }
            }
            if (badSaves > 0) {
                WinPlaySelfHealer.recordHeal("Save Vault", "$badSaves corrupt snapshot(s)", "Auto-pruned invalid backup entries")
            }

            // 3. Auto-tune performance profiles across all games (Progressive Ren'Py + 60 FPS RPGM)
            games.value.forEach { g ->
                val cur = g.perfProfile()
                var next = cur
                val eng = EngineType.byId(g.engineTypeId)
                if ((eng == EngineType.RENPY_8 || eng == EngineType.RENPY_7) && !cur.renpyProgressiveStreaming) {
                    next = next.copy(renpyProgressiveStreaming = true, selfHealEnabled = true)
                }
                if ((eng == EngineType.RPG_MAKER_MV || eng == EngineType.RPG_MAKER_MZ) && cur.targetFpsCap == 0) {
                    next = next.copy(targetFpsCap = 60, selfHealEnabled = true)
                }
                if (next != cur) {
                    repo.updatePerfProfile(g.id, next)
                    tunedProfiles++
                }
            }
            if (tunedProfiles > 0) {
                WinPlaySelfHealer.recordHeal("AI Tuner", "$tunedProfiles game profile(s) suboptimal", "Auto-tuned Progressive Streaming & 60 FPS pacing")
            }

            // 4. Heal crash-diagnosed games & purge outdated/bloated packs
            val crashes = repo.getAllRecentCrashes()
            val needsPackPurge = RenPyWebPackBuilder.getPackCacheSizeBytes(app.cacheDir) > 150L * 1024L * 1024L ||
                crashes.any {
                    val d = WinPlaySelfHealer.analyzeErrorLog("${it.summary}\n${it.traceback}", it.gameId)
                    d.action == AiRepairAction.REBUILD_RENPY_PACK_WITH_MAINPY
                }
            if (needsPackPurge) {
                clearedPacks = RenPyWebPackBuilder.clearPackCache(app.cacheDir)
                if (clearedPacks > 0) {
                    WinPlaySelfHealer.recordHeal("Pack Cache", "Stale or oversized Ren'Py pack cache", "Purged $clearedPacks cached pack(s) for clean v3.1 main.py rebuild")
                }
            }

            crashes.map { it.gameId }.distinct().forEach { gid ->
                val game = games.value.firstOrNull { it.id == gid }
                val latestCrash = crashes.firstOrNull { it.gameId == gid }
                if (game != null && latestCrash != null) {
                    val diag = WinPlaySelfHealer.analyzeErrorLog("${latestCrash.summary}\n${latestCrash.traceback}", gid, game.title)
                    if (diag.autoApplicable) {
                        val updated = WinPlaySelfHealer.applyRepairToProfile(game.perfProfile(), diag.action)
                        repo.updatePerfProfile(gid, updated)
                        repo.updateSelfHealSummary(gid, "AI Doctor fixed: ${diag.title}")
                        repo.clearCrashLogs(gid)
                        healedCrashes++
                        WinPlaySelfHealer.recordHeal("AI Doctor", "${game.title}: ${diag.title}", diag.recommendedFix)
                    }
                }
            }

            _cacheSizeBytes.value = RenPyWebPackBuilder.getPackCacheSizeBytes(app.cacheDir)
        }

        val summary = buildList {
            if (healedCrashes > 0) add("$healedCrashes crash(es) healed")
            if (clearedPacks > 0) add("$clearedPacks stale pack(s) rebuilt")
            if (tunedProfiles > 0) add("$tunedProfiles profile(s) tuned")
            if (fixedCovers > 0) add("$fixedCovers cover(s) scraped")
            if (disabledMods > 0) add("$disabledMods mod(s) fixed")
            if (badSaves > 0) add("$badSaves save(s) cleaned")
        }.joinToString(" • ").ifBlank { "All systems verified 100% healthy" }
        _statusMessage.value = "WinPlay AI Heal: $summary"
        openAiHealCenter(hasAllFilesAccess)
    }

    fun applyAiDiagnosisFix(diagnosis: AiDiagnosis, hasAllFilesAccess: Boolean) {
        if (diagnosis.action == AiRepairAction.DEEP_LIBRARY_HEAL) {
            runDeepAiAutoHeal(hasAllFilesAccess)
            return
        }
        viewModelScope.launch {
            _aiHealRunning.value = true
            withContext(Dispatchers.IO) {
                when (diagnosis.action) {
                    AiRepairAction.REBUILD_RENPY_PACK_WITH_MAINPY, AiRepairAction.PRUNE_STALE_CACHES -> {
                        val count = RenPyWebPackBuilder.clearPackCache(app.cacheDir)
                        _cacheSizeBytes.value = RenPyWebPackBuilder.getPackCacheSizeBytes(app.cacheDir)
                        diagnosis.sourceGameId?.let { gid ->
                            games.value.firstOrNull { it.id == gid }?.let { g ->
                                repo.updatePerfProfile(gid, WinPlaySelfHealer.applyRepairToProfile(g.perfProfile(), diagnosis.action))
                            }
                            repo.clearCrashLogs(gid)
                        }
                        WinPlaySelfHealer.recordHeal("AI Doctor", diagnosis.title, "Purged $count cached pack(s); next launch builds v3.1 pack with main.py")
                        _statusMessage.value = "AI Fix applied: Cleared stale pack cache — ready to launch cleanly!"
                    }
                    AiRepairAction.ENABLE_60FPS_PACER -> {
                        var count = 0
                        games.value.filter {
                            it.engineTypeId == EngineType.RPG_MAKER_MV.id || it.engineTypeId == EngineType.RPG_MAKER_MZ.id
                        }.forEach { g ->
                            repo.updatePerfProfile(g.id, g.perfProfile().copy(targetFpsCap = 60, selfHealEnabled = true))
                            count++
                        }
                        WinPlaySelfHealer.recordHeal("Frame Pacing", diagnosis.title, "Engaged 60 FPS cap on $count RPG Maker title(s)")
                        _statusMessage.value = "AI Fix applied: 60 FPS pacing enabled on $count RPG Maker game(s)"
                    }
                    AiRepairAction.RETRY_FRESH_LOOPBACK_PORT,
                    AiRepairAction.SWITCH_LOW_RAM_SAFE_MODE,
                    AiRepairAction.SWITCH_RENDERER_CANVAS2D,
                    AiRepairAction.ENABLE_CASE_INSENSITIVE_VFS,
                    AiRepairAction.ENABLE_VIDEO_FALLBACK -> {
                        val gid = diagnosis.sourceGameId
                        val target = games.value.firstOrNull { it.id == gid }
                        if (target != null) {
                            val updated = WinPlaySelfHealer.applyRepairToProfile(target.perfProfile(), diagnosis.action)
                            repo.updatePerfProfile(target.id, updated)
                            repo.updateSelfHealSummary(target.id, "AI Doctor: ${diagnosis.actionLabel}")
                            repo.clearCrashLogs(target.id)
                            WinPlaySelfHealer.recordHeal("AI Doctor", "${target.title}: ${diagnosis.title}", diagnosis.recommendedFix)
                            _statusMessage.value = "AI Fix applied to ${target.title}: ${diagnosis.actionLabel}"
                        }
                    }
                    else -> Unit
                }
            }
            openAiHealCenter(hasAllFilesAccess)
        }
    }

    fun runAutonomousSelfHeal() = viewModelScope.launch {
        runDeepAiAutoHeal(hasAllFilesAccess = true)
    }

    fun clearPackCache() = viewModelScope.launch(Dispatchers.IO) {
        val count = RenPyWebPackBuilder.clearPackCache(app.cacheDir)
        _cacheSizeBytes.value = RenPyWebPackBuilder.getPackCacheSizeBytes(app.cacheDir)
        _statusMessage.value = "Cleared $count cached game pack(s)"
    }

    fun syncCloudSaves() = viewModelScope.launch(Dispatchers.IO) {
        val uri = settings.value.cloudSyncFolderUri
        val res = RtpAndCloudManager.syncSnapshotsToCloudFolder(app, uri, allSnapshots.value)
        _statusMessage.value = res.fold(
            onSuccess = { "Cloud Sync complete: $it new backup(s) synced" },
            onFailure = { it.message ?: "Cloud sync failed" }
        )
    }

    fun exportDiagnosticBundle(destUri: Uri, game: GameEntity? = null) = viewModelScope.launch(Dispatchers.IO) {
        val tmpZip = File(app.cacheDir, "winplay_diag_${System.currentTimeMillis()}.zip")
        val reportText = _auditReport.value?.toPlainTextReport().orEmpty()
        val res = WinPlaySelfHealer.exportDiagnosticBundleZip(
            context = app,
            game = game,
            consoleLogs = emptyList(),
            networkLogs = emptyList(),
            auditReportText = reportText,
            outZip = tmpZip
        )
        if (res.isSuccess) {
            runCatching {
                app.contentResolver.openOutputStream(destUri)?.use { out ->
                    tmpZip.inputStream().use { it.copyTo(out) }
                }
            }
            tmpZip.delete()
            _statusMessage.value = "Exported WinPlay diagnostic bundle (.zip)"
        } else {
            _statusMessage.value = "Bundle export failed: ${res.exceptionOrNull()?.message}"
        }
    }
    fun updateCoverArt(gameId: String, uri: Uri) = viewModelScope.launch {
        val res = repo.updateCoverArtFromUri(gameId, uri)
        _statusMessage.value = if (res.isSuccess) "Custom cover art updated!" else "Failed to set cover art"
    }
    fun updateDebugMode(game: GameEntity, debug: Boolean) = viewModelScope.launch { repo.updateDebugMode(game, debug) }
    fun updatePerfProfile(gameId: String, profile: WinPlayPerformanceProfile) =
        viewModelScope.launch { repo.updatePerfProfile(gameId, profile) }
    fun updateGamepadProfile(gameId: String, profile: WinPlayGamepadProfile) =
        viewModelScope.launch { repo.updateGamepadProfile(gameId, profile) }
    fun updateTouchLayout(gameId: String, layout: WinPlayTouchLayout) =
        viewModelScope.launch { repo.updateTouchLayout(gameId, layout) }
    fun updateCheatProfile(gameId: String, profile: WinPlayCheatProfile) =
        viewModelScope.launch { repo.updateCheatProfile(gameId, profile) }
    fun applyCheatToAllGames(profile: WinPlayCheatProfile) = viewModelScope.launch {
        app.settingsStore.setGlobalCheatProfile(profile)
        games.value.forEach { g -> repo.updateCheatProfile(g.id, profile) }
        _statusMessage.value = "Synced Cheat Engine preset across ${games.value.size} game(s)"
    }
    fun deleteGame(gameId: String) = viewModelScope.launch {
        repo.deleteGame(gameId)
        _statusMessage.value = "Removed game from WinPlay library (files kept on disk)"
    }

    // ---- Mods ----

    fun addModFolder(gameId: String, treeUri: Uri) {
        viewModelScope.launch {
            val res = repo.addModFromTreeUri(gameId, treeUri)
            _statusMessage.value = res.fold(
                onSuccess = { "Added non-destructive mod layer: ${it.name}" },
                onFailure = { "Mod error: ${it.message}" }
            )
        }
    }
    fun setModEnabled(modId: String, enabled: Boolean) = viewModelScope.launch { repo.setModEnabled(modId, enabled) }
    fun moveModPriority(mods: List<ModEntryEntity>, index: Int, moveUp: Boolean) {
        val target = if (moveUp) index - 1 else index + 1
        if (target !in mods.indices) return
        viewModelScope.launch { repo.swapModPriorities(mods[index], mods[target]) }
    }
    fun deleteMod(modId: String) = viewModelScope.launch { repo.deleteMod(modId) }

    // ---- Saves ----

    fun createSaveSnapshot(game: GameEntity, label: String = "Manual Snapshot") {
        viewModelScope.launch {
            val res = repo.createSaveSnapshot(game, label)
            _statusMessage.value = res.fold(
                onSuccess = { "Backed up ${it.fileCount} save file(s) into ZIP snapshot" },
                onFailure = { it.message ?: "No save files found yet" }
            )
        }
    }
    fun restoreSaveSnapshot(game: GameEntity, snapshot: SaveSnapshotEntity) {
        viewModelScope.launch {
            val res = repo.restoreSaveSnapshot(game, snapshot)
            _statusMessage.value = res.fold(
                onSuccess = { "Restored $it save file(s) from '${snapshot.label}'" },
                onFailure = { "Restore failed: ${it.message}" }
            )
        }
    }
    fun exportSaveSnapshot(snapshot: SaveSnapshotEntity, destUri: Uri) {
        viewModelScope.launch {
            val res = repo.exportSnapshotToUri(snapshot, destUri)
            _statusMessage.value = if (res.isSuccess) "Exported save ZIP" else "Export failed"
        }
    }
    fun importSaveZip(game: GameEntity, zipUri: Uri) {
        viewModelScope.launch {
            val res = repo.importSaveZipUri(game, zipUri)
            _statusMessage.value = res.fold(
                onSuccess = { "Imported $it save file(s) for ${game.title}" },
                onFailure = { "Save import failed: ${it.message}" }
            )
        }
    }
    fun deleteSnapshot(snapshot: SaveSnapshotEntity) = viewModelScope.launch { repo.deleteSnapshot(snapshot) }
    fun clearCrashLogs(gameId: String) = viewModelScope.launch { repo.clearCrashLogs(gameId) }

    // ---- Direct In-App Plugin Downloads & Launching ----

    fun findInstalledPluginFor(game: GameEntity): InstalledPluginInfo? {
        val engine = EngineType.byId(game.engineTypeId)
        return PluginVersionMatcher.findBestInstalled(
            installed = _installedPlugins.value,
            requiredEngineId = engine.pluginEngineId,
            detectedVersion = game.engineVersion
        )
    }

    fun findCatalogPluginFor(game: GameEntity): WinPlayPluginCatalogEntry? {
        val engine = EngineType.byId(game.engineTypeId)
        return PluginVersionMatcher.findBestCatalogEntry(
            catalog = _pluginHubItems.value.map { it.entry },
            requiredEngineId = engine.pluginEngineId,
            detectedVersion = game.engineVersion
        )
    }

    fun canLaunchInAppEngine(game: GameEntity): Boolean {
        val engine = EngineType.byId(game.engineTypeId)
        if (engine.backend == ExecutionBackend.BUILTIN_WEBVIEW) return true
        if (engine == EngineType.RENPY_8 || engine == EngineType.RENPY_7) {
            return app.runtimePacks.getRuntimeDir(engine.pluginEngineId) != null ||
                app.runtimePacks.getRuntimeDir(EngineType.RENPY_8.pluginEngineId) != null
        }
        return false
    }

    suspend fun buildExternalPluginIntent(game: GameEntity, plugin: InstalledPluginInfo): Intent {
        if (settings.value.autoBackupSavesOnLaunch) {
            repo.createSaveSnapshot(game, "Auto-Backup Before Launch")
        }
        val mods = repo.getEnabledModsForGame(game.id).map { it.modDirPath }
        val req = WinPlayLaunchRequest(
            gameTitle = game.title,
            gameDirUri = game.treeUri,
            gameDirPath = game.rootPath,
            saveDirUri = game.saveDirPath,
            saveDirPath = game.saveDirPath,
            engineVersion = game.engineVersion,
            modPaths = mods,
            gamepadProfile = game.gamepadProfile(),
            touchLayout = game.touchLayout(),
            perfProfile = game.perfProfile(),
            cheatProfile = game.cheatProfile(),
            debugMode = game.debugMode
        )
        return WinPlayPluginHelper.createLaunchIntent(
            packageName = plugin.packageName,
            activityClassName = plugin.activityClassName,
            request = req
        )
    }

    fun launchCompanionEngineApp(plugin: InstalledPluginInfo, game: GameEntity) {
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("WinPlay Game Folder", game.rootPath))
        val launchIntent = app.packageManager.getLaunchIntentForPackage(plugin.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra("winplay.game_dir", game.rootPath)
            putExtra("winplay.game_title", game.title)
        }
        if (launchIntent != null) {
            runCatching { app.startActivity(launchIntent) }
            _statusMessage.value = "Opened ${plugin.displayName} • Copied game folder path to clipboard"
        } else {
            _statusMessage.value = "${plugin.displayName} could not be launched"
        }
    }

    fun handlePluginReturnResult(gameId: String, engineId: String, resultCode: Int, data: Intent?) {
        val parsed = WinPlayPluginHelper.parseReturnResult(resultCode, data)
        viewModelScope.launch {
            if (parsed.playDurationMs > 0L) repo.recordSession(gameId, parsed.playDurationMs)
            if (!parsed.cleanExit) {
                val traceText = parsed.crashLogPath?.let { path ->
                    withContext(Dispatchers.IO) { runCatching { File(path).readText() }.getOrNull() }
                } ?: parsed.crashSummary ?: "Plugin exited abnormally without traceback."
                repo.saveCrashLog(
                    gameId = gameId,
                    engineId = engineId,
                    summary = parsed.crashSummary ?: "External plugin runtime crash",
                    traceback = traceText
                )
                _statusMessage.value = "Plugin crash captured in Game Details → Crash Logs"
            }
        }
    }

    fun downloadPlugin(entry: WinPlayPluginCatalogEntry) {
        activeDownloadJob?.cancel()
        activeDownloadJob = viewModelScope.launch {
            app.pluginHub.downloadAndInstallDirect(entry).collect { state ->
                _downloadState.value = state
                if (state is PluginDownloadState.InstalledRuntimePackReady) {
                    refreshEnvironment()
                }
            }
        }
    }

    fun cancelActiveDownload() {
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        _downloadState.value = PluginDownloadState.Idle
        _statusMessage.value = "Download cancelled"
    }

    fun uninstallRuntimePack(engineId: String, displayName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            app.pluginHub.uninstallRuntimePack(engineId)
            refreshEnvironment()
            _statusMessage.value = "Uninstalled $displayName"
        }
    }

    fun resetDownloadState() { _downloadState.value = PluginDownloadState.Idle }
    fun buildInstallApkIntent(apkFile: File): Intent = app.pluginHub.buildInstallApkIntent(apkFile)

    fun launchWindowsHandoff(containerPkg: String, game: GameEntity) {
        val exePath = game.windowsExePath ?: File(game.rootPath, game.entryRelativePath).absolutePath
        val res = app.windowsHandoff.launchHandoff(containerPkg, exePath, game.title)
        _statusMessage.value = res.fold(onSuccess = { it }, onFailure = { it.message ?: "Launch failed" })
    }

    // ---- Settings ----

    fun setDarkTheme(v: Boolean) = viewModelScope.launch { app.settingsStore.setDarkTheme(v) }
    fun setDynamicMaterialYou(v: Boolean) = viewModelScope.launch { app.settingsStore.setDynamicMaterialYou(v) }
    fun setHubManifestUrl(url: String) = viewModelScope.launch {
        app.settingsStore.setHubManifestUrl(url.trim().ifBlank { WinPlayAppSettings.DEFAULT_HUB_URL })
        refreshEnvironment()
    }
    fun setDefaultShowFpsHud(v: Boolean) = viewModelScope.launch { app.settingsStore.setDefaultShowFpsHud(v) }
    fun setAutoBackupSavesOnLaunch(v: Boolean) = viewModelScope.launch { app.settingsStore.setAutoBackupSavesOnLaunch(v) }
    fun setPreferExternalFlashPlugin(v: Boolean) = viewModelScope.launch { app.settingsStore.setPreferExternalFlashPlugin(v) }
    fun setLibraryGridView(v: Boolean) = viewModelScope.launch { app.settingsStore.setLibraryGridView(v) }
    fun setLibrarySortMode(mode: String) = viewModelScope.launch { app.settingsStore.setLibrarySortMode(mode) }
    fun setAmbientAnimations(v: Boolean) = viewModelScope.launch { app.settingsStore.setAmbientAnimations(v) }
    fun setAutoSelfHeal(v: Boolean) = viewModelScope.launch { app.settingsStore.setAutoSelfHeal(v) }
    fun setDefaultFpsCap(cap: Int) = viewModelScope.launch { app.settingsStore.setDefaultFpsCap(cap) }
    fun setBatterySaverGlobal(v: Boolean) = viewModelScope.launch { app.settingsStore.setBatterySaverGlobal(v) }
    fun setShowExtendedTelemetry(v: Boolean) = viewModelScope.launch { app.settingsStore.setShowExtendedTelemetry(v) }
    fun setGamepadUiNavigation(v: Boolean) = viewModelScope.launch { app.settingsStore.setGamepadUiNavigation(v) }
    fun setCloudSyncFolderUri(uri: String) = viewModelScope.launch {
        app.settingsStore.setCloudSyncFolderUri(uri)
        _statusMessage.value = "Cloud / Syncthing folder connected"
    }
    fun setRtpBaseDirPath(path: String) = viewModelScope.launch {
        app.settingsStore.setRtpBaseDirPath(path)
        _rtpSlots.value = withContext(Dispatchers.IO) { RtpAndCloudManager.inspectRtpSlots(app, path) }
        _statusMessage.value = "RPG Maker RTP directory updated"
    }
    fun setGlobalCheatProfile(profile: WinPlayCheatProfile) = viewModelScope.launch {
        app.settingsStore.setGlobalCheatProfile(profile)
    }

    // ---- Automated Bug Auditor ----

    fun runBugAudit() {
        viewModelScope.launch {
            _auditRunning.value = true
            val crashes = withContext(Dispatchers.IO) { repo.getAllRecentCrashes() }
            val report = WinPlayBugAuditor.runFullAudit(
                context = app,
                games = games.value,
                mods = allMods.value,
                snapshots = allSnapshots.value,
                crashes = crashes,
                runtimePackManager = app.runtimePacks
            )
            _auditReport.value = report
            _auditRunning.value = false
        }
    }

    fun dismissAuditReport() {
        _auditReport.value = null
    }

    fun cleanBrokenSaves() {
        viewModelScope.launch(Dispatchers.IO) {
            var cleaned = 0
            allSnapshots.value.forEach { snap ->
                if (!com.winplay.core.plugin.RuntimePackManager.isValidZipOrApkFile(File(snap.zipPath))) {
                    repo.deleteSnapshot(snap)
                    cleaned++
                }
            }
            _statusMessage.value = "Removed $cleaned corrupted/missing save entry(ies)"
            runBugAudit()
        }
    }

    fun disableMissingMods() {
        viewModelScope.launch(Dispatchers.IO) {
            var count = 0
            allMods.value.forEach { mod ->
                if (mod.enabled && !File(mod.modDirPath).isDirectory) {
                    repo.setModEnabled(mod.id, false)
                    count++
                }
            }
            _statusMessage.value = "Disabled $count missing mod folder(s)"
            runBugAudit()
        }
    }
}
