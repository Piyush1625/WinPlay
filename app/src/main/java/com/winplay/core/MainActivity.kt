package com.winplay.core

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.winplay.core.audit.AiRepairAction
import com.winplay.core.audit.AuditFixAction
import com.winplay.core.data.db.GameEntity
import com.winplay.core.data.db.SaveSnapshotEntity
import com.winplay.core.plugin.InstalledPluginInfo
import com.winplay.core.plugin.PluginDownloadState
import com.winplay.core.runtime.ConnectedGamepadMonitor
import com.winplay.core.runtime.GameRunnerActivity
import com.winplay.core.scanner.EngineType
import com.winplay.core.scanner.ExecutionBackend
import com.winplay.core.scanner.SafPathResolver
import com.winplay.core.ui.WinPlayViewModel
import com.winplay.core.ui.components.AiHealCenterDialog
import com.winplay.core.ui.components.BugAuditDialog
import com.winplay.core.ui.components.DockDestination
import com.winplay.core.ui.components.WinPlayAtmosphericCanvas
import com.winplay.core.ui.components.WinPlayFloatingDock
import com.winplay.core.ui.components.WinPlayIcons
import com.winplay.core.ui.components.WinPlayTopToast
import com.winplay.core.ui.screens.CheatEngineScreen
import com.winplay.core.ui.screens.GameDetailScreen
import com.winplay.core.ui.screens.LibraryScreen
import com.winplay.core.ui.screens.PluginHubScreen
import com.winplay.core.ui.screens.SavesAndModsScreen
import com.winplay.core.ui.screens.SettingsScreen
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.WinPlayTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: WinPlayViewModel by viewModels()
    private lateinit var gamepadMonitor: ConnectedGamepadMonitor

    private enum class FolderPickMode { SINGLE_GAME, PARENT_LIBRARY, ADD_MOD, CLOUD_SYNC, RTP_VAULT }
    private var pendingFolderMode = FolderPickMode.SINGLE_GAME
    private var pendingModGameId: String? = null
    private var pendingCoverGameId: String? = null
    private var pendingSaveImportGame: GameEntity? = null
    private var pendingExportSnapshot: SaveSnapshotEntity? = null
    private var pendingDiagnosticGame: GameEntity? = null
    private var activePluginSessionGame: Pair<String, String>? = null

    private val hasAllFilesAccessState = mutableStateOf(false)
    private val gamepadTabDeltaState = mutableIntStateOf(0)
    private val gamepadTabDeltaDirection = mutableIntStateOf(0)

    private val folderPickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        when (pendingFolderMode) {
            FolderPickMode.SINGLE_GAME -> viewModel.importFolder(uri, scanSubfolders = false)
            FolderPickMode.PARENT_LIBRARY -> viewModel.importFolder(uri, scanSubfolders = true)
            FolderPickMode.ADD_MOD -> {
                val gameId = pendingModGameId ?: return@registerForActivityResult
                viewModel.addModFolder(gameId, uri)
            }
            FolderPickMode.CLOUD_SYNC -> viewModel.setCloudSyncFolderUri(uri.toString())
            FolderPickMode.RTP_VAULT -> {
                val resolved = SafPathResolver.resolveTreeUriToPath(uri)
                if (resolved != null) viewModel.setRtpBaseDirPath(resolved)
                else viewModel.showStatus("Could not resolve RTP folder path")
            }
        }
    }

    private val zipGamePickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        viewModel.importZip(uri, queryDisplayName(uri))
    }

    private val coverImagePickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val gameId = pendingCoverGameId ?: return@registerForActivityResult
        if (uri != null) viewModel.updateCoverArt(gameId, uri)
    }

    private val saveImportPickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val game = pendingSaveImportGame ?: return@registerForActivityResult
        if (uri != null) viewModel.importSaveZip(game, uri)
    }

    private val saveExportCreatorLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val snap = pendingExportSnapshot ?: return@registerForActivityResult
        if (uri != null) viewModel.exportSaveSnapshot(snap, uri)
    }

    private val diagnosticBundleCreatorLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) viewModel.exportDiagnosticBundle(uri, pendingDiagnosticGame)
        pendingDiagnosticGame = null
    }

    private val openEnginesHubSignalState = mutableIntStateOf(0)

    private val gameRunnerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == GameRunnerActivity.RESULT_OPEN_ENGINES_HUB) {
            openEnginesHubSignalState.intValue += 1
        }
    }

    private val pluginSessionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val session = activePluginSessionGame ?: return@registerForActivityResult
        activePluginSessionGame = null
        viewModel.handlePluginReturnResult(session.first, session.second, result.resultCode, result.data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        gamepadMonitor = ConnectedGamepadMonitor(this).also { it.start() }
        hasAllFilesAccessState.value = checkAllFilesAccess()

        setContent {
            val settings by viewModel.settings.collectAsState()
            WinPlayTheme(
                darkTheme = settings.darkTheme,
                dynamicColor = settings.dynamicMaterialYou
            ) {
                AmoledConsoleRootShell(
                    viewModel = viewModel,
                    gamepadMonitor = gamepadMonitor,
                    hasAllFilesAccess = hasAllFilesAccessState.value,
                    gamepadTabTick = gamepadTabDeltaState.intValue,
                    gamepadTabDir = gamepadTabDeltaDirection.intValue,
                    openEnginesHubTick = openEnginesHubSignalState.intValue,
                    onRequestAllFilesAccess = { requestAllFilesAccess() },
                    onPickSingleGameFolder = {
                        pendingFolderMode = FolderPickMode.SINGLE_GAME
                        folderPickerLauncher.launch(null)
                    },
                    onPickLibraryParentFolder = {
                        pendingFolderMode = FolderPickMode.PARENT_LIBRARY
                        folderPickerLauncher.launch(null)
                    },
                    onPickCloudSyncFolder = {
                        pendingFolderMode = FolderPickMode.CLOUD_SYNC
                        folderPickerLauncher.launch(null)
                    },
                    onPickRtpFolder = {
                        pendingFolderMode = FolderPickMode.RTP_VAULT
                        folderPickerLauncher.launch(null)
                    },
                    onPickZipArchive = {
                        zipGamePickerLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                    },
                    onPickCustomCover = { gameId ->
                        pendingCoverGameId = gameId
                        coverImagePickerLauncher.launch(arrayOf("image/*"))
                    },
                    onPickModFolder = { gameId ->
                        pendingFolderMode = FolderPickMode.ADD_MOD
                        pendingModGameId = gameId
                        folderPickerLauncher.launch(null)
                    },
                    onPickImportSaveZip = { game ->
                        pendingSaveImportGame = game
                        saveImportPickerLauncher.launch(arrayOf("application/zip"))
                    },
                    onPickExportSnapshot = { snapshot ->
                        pendingExportSnapshot = snapshot
                        saveExportCreatorLauncher.launch("winplay_save_${System.currentTimeMillis()}.zip")
                    },
                    onPickExportDiagnostics = { game ->
                        pendingDiagnosticGame = game
                        diagnosticBundleCreatorLauncher.launch("winplay_diagnostics_${System.currentTimeMillis()}.zip")
                    },
                    onLaunchGame = { game, openEditor, openCheats ->
                        launchGame(game, openEditor, openCheats)
                    },
                    onLaunchSandboxDemo = {
                        gameRunnerLauncher.launch(GameRunnerActivity.createSandboxIntent(this))
                    },
                    onInstallApk = { apkFile ->
                        runCatching {
                            startActivity(viewModel.buildInstallApkIntent(apkFile))
                        }.onFailure { err ->
                            viewModel.showStatus("Installer error: ${err.message}")
                        }
                    }
                )
            }
        }
    }

    /** Full Gamepad L1 / R1 Tab Switching across the Console UI (Feature #50). */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && viewModel.settings.value.gamepadUiNavigation) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_BUTTON_L1 -> {
                    gamepadTabDeltaDirection.intValue = -1
                    gamepadTabDeltaState.intValue += 1
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_R1 -> {
                    gamepadTabDeltaDirection.intValue = 1
                    gamepadTabDeltaState.intValue += 1
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        hasAllFilesAccessState.value = checkAllFilesAccess()
        viewModel.refreshEnvironment()
    }

    override fun onDestroy() {
        gamepadMonitor.stop()
        super.onDestroy()
    }

    private fun launchGame(game: GameEntity, openLayoutEditor: Boolean = false, openCheatsDrawer: Boolean = false) {
        val engine = EngineType.byId(game.engineTypeId)
        val settings = viewModel.settings.value

        // For Ren'Py 8/7: prefer installed Native ARM64 APK (~2s instant boot!) unless user explicitly opens cheats/editor in-app
        if ((engine == EngineType.RENPY_8 || engine == EngineType.RENPY_7) && !openLayoutEditor && !openCheatsDrawer) {
            val nativeApk = viewModel.installedPlugins.value.firstOrNull {
                !it.isInAppRuntimePack && it.engineId == engine.pluginEngineId
            }
            if (nativeApk != null) {
                launchPluginOrCompanion(game, nativeApk)
                return
            }
        }

        if (viewModel.canLaunchInAppEngine(game)) {
            if (engine == EngineType.FLASH_SWF && settings.preferExternalFlashPlugin && !openLayoutEditor && !openCheatsDrawer) {
                val extFlash = viewModel.findInstalledPluginFor(game)
                if (extFlash != null && !extFlash.isInAppRuntimePack) {
                    launchPluginOrCompanion(game, extFlash)
                    return
                }
            }
            if (settings.autoBackupSavesOnLaunch && !openLayoutEditor) {
                viewModel.createSaveSnapshot(game, "Auto-Backup Before Play")
            }
            gameRunnerLauncher.launch(GameRunnerActivity.createIntent(this, game.id, openLayoutEditor, openCheatsDrawer))
            return
        }

        if (engine.backend == ExecutionBackend.EXTERNAL_PLUGIN) {
            val installed = viewModel.findInstalledPluginFor(game)
            if (installed != null) {
                launchPluginOrCompanion(game, installed)
            } else {
                viewModel.showStatus("Open Engines to install ${engine.displayName} directly in-app.")
            }
            return
        }

        val containers = viewModel.windowsContainers.value
        if (containers.isNotEmpty()) {
            viewModel.launchWindowsHandoff(containers.first().packageName, game)
        } else {
            viewModel.showStatus("Install Winlator, GameHub, or Mobox to run Windows .exe games.")
        }
    }

    private fun launchPluginOrCompanion(game: GameEntity, plugin: InstalledPluginInfo) {
        if (plugin.isCompanionStandaloneApp) {
            viewModel.launchCompanionEngineApp(plugin, game)
            return
        }
        lifecycleScope.launch {
            val intent = viewModel.buildExternalPluginIntent(game, plugin)
            activePluginSessionGame = game.id to game.engineTypeId
            runCatching { pluginSessionLauncher.launch(intent) }.onFailure { err ->
                activePluginSessionGame = null
                viewModel.showStatus("Could not launch ${plugin.displayName}: ${err.message}")
            }
        }
    }

    private fun checkAllFilesAccess(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager() else true

    private fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:$packageName")
            }
            runCatching { startActivity(intent) }.onFailure {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}

@Composable
private fun AmoledConsoleRootShell(
    viewModel: WinPlayViewModel,
    gamepadMonitor: ConnectedGamepadMonitor,
    hasAllFilesAccess: Boolean,
    gamepadTabTick: Int,
    gamepadTabDir: Int,
    openEnginesHubTick: Int,
    onRequestAllFilesAccess: () -> Unit,
    onPickSingleGameFolder: () -> Unit,
    onPickLibraryParentFolder: () -> Unit,
    onPickCloudSyncFolder: () -> Unit,
    onPickRtpFolder: () -> Unit,
    onPickZipArchive: () -> Unit,
    onPickCustomCover: (String) -> Unit,
    onPickModFolder: (String) -> Unit,
    onPickImportSaveZip: (GameEntity) -> Unit,
    onPickExportSnapshot: (SaveSnapshotEntity) -> Unit,
    onPickExportDiagnostics: (GameEntity?) -> Unit,
    onLaunchGame: (GameEntity, Boolean, Boolean) -> Unit,
    onLaunchSandboxDemo: () -> Unit,
    onInstallApk: (java.io.File) -> Unit
) {
    val games by viewModel.games.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val engineFilter by viewModel.engineFilter.collectAsState()
    val hubItems by viewModel.pluginHubItems.collectAsState()
    val installedPlugins by viewModel.installedPlugins.collectAsState()
    val hubOnline by viewModel.hubOnline.collectAsState()
    val hubLoading by viewModel.hubLoading.collectAsState()
    val downloadState by viewModel.downloadState.collectAsState()
    val windowsContainers by viewModel.windowsContainers.collectAsState()
    val allSnapshots by viewModel.allSnapshots.collectAsState()
    val allMods by viewModel.allMods.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val statusMsg by viewModel.statusMessage.collectAsState()
    val auditReport by viewModel.auditReport.collectAsState()
    val auditRunning by viewModel.auditRunning.collectAsState()
    val aiHealthSnapshot by viewModel.aiHealthSnapshot.collectAsState()
    val aiHealRunning by viewModel.aiHealRunning.collectAsState()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsState()
    val rtpSlots by viewModel.rtpSlots.collectAsState()
    val selfHealEvents by viewModel.selfHealEvents.collectAsState()
    val controllers by gamepadMonitor.controllers.collectAsState()

    var currentTab by remember { mutableIntStateOf(0) }
    var selectedGameId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(gamepadTabTick) {
        if (gamepadTabTick > 0 && selectedGameId == null) {
            currentTab = (currentTab + gamepadTabDir + 5) % 5
        }
    }

    LaunchedEffect(openEnginesHubTick) {
        if (openEnginesHubTick > 0) {
            selectedGameId = null
            currentTab = 1
        }
    }

    LaunchedEffect(statusMsg) {
        if (!statusMsg.isNullOrBlank()) {
            delay(4000L)
            viewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(downloadState) {
        when (val st = downloadState) {
            is PluginDownloadState.InstalledRuntimePackReady -> {
                viewModel.showStatus("${st.displayName} installed & ready.")
                viewModel.resetDownloadState()
            }
            is PluginDownloadState.ReadyToInstallApk -> {
                viewModel.showStatus("Verified APK — launching Android installer...")
                onInstallApk(st.apkFile)
                viewModel.resetDownloadState()
            }
            is PluginDownloadState.Failed -> {
                viewModel.showStatus(st.message)
                viewModel.resetDownloadState()
            }
            else -> Unit
        }
    }

    val destinations = remember {
        listOf(
            DockDestination(0, "Library", WinPlayIcons.ConsoleHome, WinPlayColors.AccentWhite),
            DockDestination(1, "Engines", WinPlayIcons.EngineHub, WinPlayColors.AccentBlue),
            DockDestination(2, "Cheats", WinPlayIcons.TrainerBolt, WinPlayColors.StatusGold),
            DockDestination(3, "Vault", WinPlayIcons.SaveVault, WinPlayColors.StatusGreen),
            DockDestination(4, "Settings", WinPlayIcons.SystemDial, WinPlayColors.AccentViolet)
        )
    }

    val activeDetailGame = selectedGameId?.let { id -> games.firstOrNull { it.id == id } }

    Box(modifier = Modifier.fillMaxSize()) {
        WinPlayAtmosphericCanvas(animate = settings.ambientAnimations, darkTheme = settings.darkTheme)

        AnimatedContent(
            targetState = activeDetailGame?.id ?: "tab_$currentTab",
            transitionSpec = {
                val dur = if (settings.ambientAnimations) 200 else 0
                fadeIn(tween(dur)) togetherWith fadeOut(tween(dur))
            },
            label = "amoled_router"
        ) { target ->
            if (activeDetailGame != null && target == activeDetailGame.id) {
                val mods by viewModel.observeModsForGame(activeDetailGame.id).collectAsState(initial = emptyList())
                val snaps by viewModel.observeSnapshotsForGame(activeDetailGame.id).collectAsState(initial = emptyList())
                val crashes by viewModel.observeCrashLogs(activeDetailGame.id).collectAsState(initial = emptyList())
                val conflicts = remember(mods) { viewModel.detectModConflicts(mods) }
                val screenshots = remember(activeDetailGame.title) { viewModel.listGameScreenshots(activeDetailGame.title) }

                GameDetailScreen(
                    game = activeDetailGame,
                    mods = mods,
                    modConflicts = conflicts,
                    snapshots = snaps,
                    crashLogs = crashes,
                    screenshots = screenshots,
                    canLaunchInApp = viewModel.canLaunchInAppEngine(activeDetailGame),
                    matchingInstalledPlugin = viewModel.findInstalledPluginFor(activeDetailGame),
                    matchingCatalogPlugin = viewModel.findCatalogPluginFor(activeDetailGame),
                    windowsContainers = windowsContainers,
                    onBack = { selectedGameId = null },
                    onPlay = { openCheats -> onLaunchGame(activeDetailGame, false, openCheats) },
                    onRunBugAudit = { viewModel.openAiHealCenter(hasAllFilesAccess) },
                    onExportDiagnosticBundle = { onPickExportDiagnostics(activeDetailGame) },
                    onUpdateCollectionTag = { tag -> viewModel.updateCollectionTag(activeDetailGame.id, tag) },
                    onSetScreenshotAsCover = { path -> viewModel.setScreenshotAsCover(activeDetailGame.id, path) },
                    onDownloadRecommendedPlugin = { entry ->
                        viewModel.downloadPlugin(entry)
                        selectedGameId = null
                        currentTab = 1
                    },
                    onOpenPluginHub = { selectedGameId = null; currentTab = 1 },
                    onLaunchWindowsContainer = { pkg -> viewModel.launchWindowsHandoff(pkg, activeDetailGame) },
                    onOpenVisualLayoutEditor = { onLaunchGame(activeDetailGame, true, false) },
                    onSaveTouchLayout = { layout ->
                        viewModel.updateTouchLayout(activeDetailGame.id, layout)
                        viewModel.showStatus("Button layout saved")
                    },
                    onPickCustomCover = { onPickCustomCover(activeDetailGame.id) },
                    onRenameTitle = { newName -> viewModel.updateGameTitle(activeDetailGame, newName) },
                    onSaveGamepadProfile = { prof -> viewModel.updateGamepadProfile(activeDetailGame.id, prof) },
                    onUpdatePerfProfile = { perf -> viewModel.updatePerfProfile(activeDetailGame.id, perf) },
                    onUpdateCheatProfile = { cheat -> viewModel.updateCheatProfile(activeDetailGame.id, cheat) },
                    onToggleDebugMode = { dbg -> viewModel.updateDebugMode(activeDetailGame, dbg) },
                    onAddMod = { onPickModFolder(activeDetailGame.id) },
                    onToggleMod = { id, en -> viewModel.setModEnabled(id, en) },
                    onMoveMod = { idx, up -> viewModel.moveModPriority(mods, idx, up) },
                    onDeleteMod = { id -> viewModel.deleteMod(id) },
                    onCreateSnapshot = { viewModel.createSaveSnapshot(activeDetailGame) },
                    onRestoreSnapshot = { s -> viewModel.restoreSaveSnapshot(activeDetailGame, s) },
                    onExportSnapshot = onPickExportSnapshot,
                    onImportSaveZip = { onPickImportSaveZip(activeDetailGame) },
                    onDeleteSnapshot = { s -> viewModel.deleteSnapshot(s) },
                    onClearCrashLogs = { viewModel.clearCrashLogs(activeDetailGame.id) },
                    onDeleteGame = { viewModel.deleteGame(activeDetailGame.id); selectedGameId = null }
                )
            } else {
                when (currentTab) {
                    0 -> LibraryScreen(
                        games = games,
                        installedRuntimeCount = installedPlugins.size,
                        totalModCount = allMods.size,
                        totalSnapshotCount = allSnapshots.size,
                        selfHealCount = selfHealEvents.size,
                        searchQuery = searchQuery,
                        engineFilter = engineFilter,
                        gridView = settings.libraryGridView,
                        sortMode = settings.librarySortMode,
                        hasAllFilesAccess = hasAllFilesAccess,
                        canLaunchInApp = viewModel::canLaunchInAppEngine,
                        onSearchChange = viewModel::setSearchQuery,
                        onEngineFilterChange = viewModel::setEngineFilter,
                        onToggleGridView = viewModel::setLibraryGridView,
                        onSortModeChange = viewModel::setLibrarySortMode,
                        onRequestAllFilesAccess = onRequestAllFilesAccess,
                        onRunSelfHealAndAudit = { viewModel.openAiHealCenter(hasAllFilesAccess) },
                        onPickSingleGameFolder = onPickSingleGameFolder,
                        onPickLibraryParentFolder = onPickLibraryParentFolder,
                        onPickZipArchive = onPickZipArchive,
                        onOpenGameDetail = { g -> selectedGameId = g.id },
                        onQuickPlay = { g -> onLaunchGame(g, false, false) },
                        onPlayWithCheats = { g -> onLaunchGame(g, false, true) },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onOpenEnginesTab = { currentTab = 1 },
                        onOpenCheatsTab = { currentTab = 2 },
                        onLaunchSandboxDemo = onLaunchSandboxDemo
                    )
                    1 -> PluginHubScreen(
                        items = hubItems,
                        installedPlugins = installedPlugins,
                        rtpSlots = rtpSlots,
                        hubOnline = hubOnline,
                        loading = hubLoading,
                        downloadState = downloadState,
                        onRefresh = viewModel::refreshEnvironment,
                        onPickRtpFolder = onPickRtpFolder,
                        onDownloadPlugin = viewModel::downloadPlugin,
                        onCancelDownload = viewModel::cancelActiveDownload,
                        onUninstallRuntimePack = viewModel::uninstallRuntimePack
                    )
                    2 -> CheatEngineScreen(
                        games = games,
                        globalPreset = settings.globalCheatProfile,
                        onUpdateGlobalPreset = viewModel::setGlobalCheatProfile,
                        onUpdateGameCheat = viewModel::updateCheatProfile,
                        onApplyPresetToAllGames = viewModel::applyCheatToAllGames,
                        onLaunchWithCheats = { g -> onLaunchGame(g, false, true) }
                    )
                    3 -> SavesAndModsScreen(
                        games = games,
                        snapshots = allSnapshots,
                        mods = allMods,
                        cloudSyncConnected = settings.cloudSyncFolderUri.isNotBlank(),
                        onPickCloudSyncFolder = onPickCloudSyncFolder,
                        onSyncCloudNow = viewModel::syncCloudSaves,
                        onRestoreSnapshot = { g, s -> viewModel.restoreSaveSnapshot(g, s) },
                        onExportSnapshot = onPickExportSnapshot,
                        onDeleteSnapshot = viewModel::deleteSnapshot,
                        onToggleMod = viewModel::setModEnabled,
                        onDeleteMod = viewModel::deleteMod
                    )
                    4 -> SettingsScreen(
                        settings = settings,
                        hasAllFilesAccess = hasAllFilesAccess,
                        auditRunning = auditRunning || aiHealRunning,
                        cacheSizeBytes = cacheSizeBytes,
                        selfHealEvents = selfHealEvents,
                        connectedControllers = controllers,
                        windowsContainers = windowsContainers,
                        onRunSelfHealAndAudit = { viewModel.openAiHealCenter(hasAllFilesAccess) },
                        onExportDiagnosticBundle = { onPickExportDiagnostics(null) },
                        onClearPackCache = viewModel::clearPackCache,
                        onPickCloudSyncFolder = onPickCloudSyncFolder,
                        onRequestAllFilesAccess = onRequestAllFilesAccess,
                        onDarkThemeChange = viewModel::setDarkTheme,
                        onDynamicMaterialYouChange = viewModel::setDynamicMaterialYou,
                        onAmbientAnimationsChange = viewModel::setAmbientAnimations,
                        onAutoSelfHealChange = viewModel::setAutoSelfHeal,
                        onDefaultFpsHudChange = viewModel::setDefaultShowFpsHud,
                        onShowExtendedTelemetryChange = viewModel::setShowExtendedTelemetry,
                        onDefaultFpsCapChange = viewModel::setDefaultFpsCap,
                        onBatterySaverGlobalChange = viewModel::setBatterySaverGlobal,
                        onGamepadUiNavChange = viewModel::setGamepadUiNavigation,
                        onAutoBackupChange = viewModel::setAutoBackupSavesOnLaunch,
                        onPreferExternalFlashChange = viewModel::setPreferExternalFlashPlugin,
                        onSaveHubUrl = viewModel::setHubManifestUrl
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = activeDetailGame == null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            WinPlayFloatingDock(
                destinations = destinations,
                selectedIndex = currentTab,
                onSelect = { idx -> currentTab = idx }
            )
        }

        WinPlayTopToast(
            message = statusMsg,
            onDismiss = viewModel::clearStatusMessage,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        aiHealthSnapshot?.let { snapshot ->
            AiHealCenterDialog(
                snapshot = snapshot,
                isHealing = aiHealRunning,
                onDeepAutoHealAll = { viewModel.runDeepAiAutoHeal(hasAllFilesAccess) },
                onApplyDiagnosisFix = { diag ->
                    when (diag.action) {
                        AiRepairAction.REQUEST_STORAGE_ACCESS -> {
                            viewModel.dismissAiHealCenter()
                            onRequestAllFilesAccess()
                        }
                        AiRepairAction.INSTALL_RENPY_PACK -> {
                            viewModel.dismissAiHealCenter()
                            selectedGameId = null
                            currentTab = 1
                        }
                        else -> viewModel.applyAiDiagnosisFix(diag, hasAllFilesAccess)
                    }
                },
                onRefreshScan = { viewModel.openAiHealCenter(hasAllFilesAccess) },
                onOpenFullAudit = {
                    viewModel.dismissAiHealCenter()
                    viewModel.runBugAudit()
                },
                onExportDiagnosticZip = {
                    viewModel.dismissAiHealCenter()
                    onPickExportDiagnostics(activeDetailGame)
                },
                onDismiss = viewModel::dismissAiHealCenter
            )
        }

        auditReport?.let { report ->
            BugAuditDialog(
                report = report,
                isRunning = auditRunning,
                onReRun = viewModel::runBugAudit,
                onDismiss = viewModel::dismissAuditReport,
                onFixAction = { action ->
                    when (action) {
                        AuditFixAction.GRANT_ALL_FILES -> {
                            viewModel.dismissAuditReport()
                            onRequestAllFilesAccess()
                        }
                        AuditFixAction.OPEN_PLUGIN_HUB -> {
                            viewModel.dismissAuditReport()
                            selectedGameId = null
                            currentTab = 1
                        }
                        AuditFixAction.CLEAN_BROKEN_SAVES -> viewModel.cleanBrokenSaves()
                        AuditFixAction.DISABLE_MISSING_MODS -> viewModel.disableMissingMods()
                        AuditFixAction.NONE -> Unit
                    }
                },
                onCopiedReport = { viewModel.showStatus("Copied full bug audit report to clipboard") }
            )
        }
    }
}
