package com.winplay.core.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.winplay.core.WinPlayApp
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
import com.winplay.sdk.WinPlayGamepadProfile
import com.winplay.sdk.WinPlayLaunchRequest
import com.winplay.sdk.WinPlayPerformanceProfile
import com.winplay.sdk.WinPlayPluginCatalogEntry
import com.winplay.sdk.WinPlayPluginHelper
import com.winplay.sdk.WinPlayTouchLayout
import kotlinx.coroutines.Dispatchers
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

    init {
        refreshEnvironment()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showStatus(msg: String) {
        _statusMessage.value = msg
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setEngineFilter(engineId: String?) {
        _engineFilter.value = engineId
    }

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
            _hubLoading.value = false
        }
    }

    // ---- Game Import ----

    fun importFolder(treeUri: Uri, scanSubfolders: Boolean) {
        viewModelScope.launch {
            val summary = repo.importFolderTreeUri(treeUri, scanSubfolders)
            _statusMessage.value = if (summary.addedGames.isNotEmpty()) {
                "Imported ${summary.addedGames.size} game(s): ${summary.addedGames.joinToString { it.title }}"
            } else {
                summary.skippedReason ?: "No games detected in selected folder."
            }
        }
    }

    fun importZip(zipUri: Uri, displayName: String?) {
        viewModelScope.launch {
            _statusMessage.value = "Extracting & scanning archive..."
            val summary = repo.importZipUri(zipUri, displayName)
            _statusMessage.value = if (summary.addedGames.isNotEmpty()) {
                "Imported from ZIP: ${summary.addedGames.first().title}"
            } else {
                summary.skippedReason ?: "ZIP archive did not contain a supported game."
            }
        }
    }

    // ---- Game Detail Observations & Mutations ----

    fun observeGame(id: String): Flow<GameEntity?> = repo.observeGame(id)
    fun observeModsForGame(gameId: String): Flow<List<ModEntryEntity>> = repo.observeModsForGame(gameId)
    fun observeSnapshotsForGame(gameId: String): Flow<List<SaveSnapshotEntity>> = repo.observeSnapshotsForGame(gameId)
    fun observeCrashLogs(gameId: String): Flow<List<CrashLogEntity>> = repo.observeCrashLogs(gameId)

    fun toggleFavorite(game: GameEntity) = viewModelScope.launch { repo.toggleFavorite(game) }
    fun updateGameTitle(game: GameEntity, title: String) = viewModelScope.launch { repo.updateTitle(game, title) }
    fun updateDebugMode(game: GameEntity, debug: Boolean) = viewModelScope.launch { repo.updateDebugMode(game, debug) }
    fun updatePerfProfile(gameId: String, profile: WinPlayPerformanceProfile) =
        viewModelScope.launch { repo.updatePerfProfile(gameId, profile) }
    fun updateGamepadProfile(gameId: String, profile: WinPlayGamepadProfile) =
        viewModelScope.launch { repo.updateGamepadProfile(gameId, profile) }
    fun updateTouchLayout(gameId: String, layout: WinPlayTouchLayout) =
        viewModelScope.launch { repo.updateTouchLayout(gameId, layout) }
    fun deleteGame(gameId: String) = viewModelScope.launch {
        repo.deleteGame(gameId)
        _statusMessage.value = "Removed game from WinPlay library (files on disk kept intact)"
    }

    // ---- Mod Layering ----

    fun addModFolder(gameId: String, treeUri: Uri) {
        viewModelScope.launch {
            val res = repo.addModFromTreeUri(gameId, treeUri)
            _statusMessage.value = res.fold(
                onSuccess = { "Added non-destructive mod layer: ${it.name}" },
                onFailure = { "Mod error: ${it.message}" }
            )
        }
    }

    fun setModEnabled(modId: String, enabled: Boolean) = viewModelScope.launch {
        repo.setModEnabled(modId, enabled)
    }

    fun moveModPriority(mods: List<ModEntryEntity>, index: Int, moveUp: Boolean) {
        val target = if (moveUp) index - 1 else index + 1
        if (target !in mods.indices) return
        viewModelScope.launch {
            repo.swapModPriorities(mods[index], mods[target])
        }
    }

    fun deleteMod(modId: String) = viewModelScope.launch { repo.deleteMod(modId) }

    // ---- Save Snapshots ----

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
            _statusMessage.value = if (res.isSuccess) "Exported save backup ZIP" else "Export failed"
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

    fun deleteSnapshot(snapshot: SaveSnapshotEntity) = viewModelScope.launch {
        repo.deleteSnapshot(snapshot)
    }

    fun clearCrashLogs(gameId: String) = viewModelScope.launch { repo.clearCrashLogs(gameId) }

    // ---- Plugin Matching, Launch IPC & Hub Download ----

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
            debugMode = game.debugMode
        )
        return WinPlayPluginHelper.createLaunchIntent(
            packageName = plugin.packageName,
            activityClassName = plugin.activityClassName,
            request = req
        )
    }

    fun handlePluginReturnResult(gameId: String, engineId: String, resultCode: Int, data: Intent?) {
        val parsed = WinPlayPluginHelper.parseReturnResult(resultCode, data)
        viewModelScope.launch {
            if (parsed.playDurationMs > 0L) {
                repo.recordSession(gameId, parsed.playDurationMs)
            }
            if (!parsed.cleanExit) {
                val traceText = parsed.crashLogPath?.let { path ->
                    withContext(Dispatchers.IO) {
                        runCatching { File(path).readText() }.getOrNull()
                    }
                } ?: parsed.crashSummary ?: "Plugin exited abnormally without traceback."
                repo.saveCrashLog(
                    gameId = gameId,
                    engineId = engineId,
                    summary = parsed.crashSummary ?: "External plugin runtime crash",
                    traceback = traceText
                )
                _statusMessage.value = "Plugin reported a crash — traceback saved in Game Details > Crash Logs"
            }
        }
    }

    fun downloadPlugin(entry: WinPlayPluginCatalogEntry) {
        viewModelScope.launch {
            app.pluginHub.downloadAndVerifyPlugin(entry).collect { state ->
                _downloadState.value = state
            }
        }
    }

    fun resetDownloadState() {
        _downloadState.value = PluginDownloadState.Idle
    }

    fun buildInstallApkIntent(apkFile: File): Intent = app.pluginHub.buildInstallApkIntent(apkFile)

    fun launchWindowsHandoff(containerPkg: String, game: GameEntity) {
        val exePath = game.windowsExePath ?: File(game.rootPath, game.entryRelativePath).absolutePath
        val res = app.windowsHandoff.launchHandoff(containerPkg, exePath, game.title)
        _statusMessage.value = res.fold(
            onSuccess = { it },
            onFailure = { it.message ?: "Could not launch Windows container" }
        )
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
}
