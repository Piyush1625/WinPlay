package com.winplay.core

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.winplay.core.data.db.GameEntity
import com.winplay.core.data.db.SaveSnapshotEntity
import com.winplay.core.plugin.PluginDownloadState
import com.winplay.core.runtime.ConnectedGamepadMonitor
import com.winplay.core.runtime.GameRunnerActivity
import com.winplay.core.scanner.EngineType
import com.winplay.core.scanner.ExecutionBackend
import com.winplay.core.ui.WinPlayViewModel
import com.winplay.core.ui.screens.GameDetailScreen
import com.winplay.core.ui.screens.LibraryScreen
import com.winplay.core.ui.screens.PluginHubScreen
import com.winplay.core.ui.screens.SavesAndModsScreen
import com.winplay.core.ui.screens.SettingsScreen
import com.winplay.core.ui.theme.WinPlayTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: WinPlayViewModel by viewModels()
    private lateinit var gamepadMonitor: ConnectedGamepadMonitor

    private enum class FolderPickMode { SINGLE_GAME, PARENT_LIBRARY, ADD_MOD }
    private var pendingFolderMode = FolderPickMode.SINGLE_GAME
    private var pendingModGameId: String? = null
    private var pendingSaveImportGame: GameEntity? = null
    private var pendingExportSnapshot: SaveSnapshotEntity? = null
    private var activePluginSessionGame: Pair<String, String>? = null

    private val hasAllFilesAccessState = mutableStateOf(false)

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
        }
    }

    private val zipGamePickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        val name = queryDisplayName(uri)
        viewModel.importZip(uri, name)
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

    private val pluginSessionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val session = activePluginSessionGame ?: return@registerForActivityResult
        activePluginSessionGame = null
        viewModel.handlePluginReturnResult(
            gameId = session.first,
            engineId = session.second,
            resultCode = result.resultCode,
            data = result.data
        )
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
                WinPlayRootShell(
                    viewModel = viewModel,
                    gamepadMonitor = gamepadMonitor,
                    hasAllFilesAccess = hasAllFilesAccessState.value,
                    onRequestAllFilesAccess = { requestAllFilesAccess() },
                    onPickSingleGameFolder = {
                        pendingFolderMode = FolderPickMode.SINGLE_GAME
                        folderPickerLauncher.launch(null)
                    },
                    onPickLibraryParentFolder = {
                        pendingFolderMode = FolderPickMode.PARENT_LIBRARY
                        folderPickerLauncher.launch(null)
                    },
                    onPickZipArchive = {
                        zipGamePickerLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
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
                    onLaunchGame = { game, openEditor -> launchGame(game, openEditor) },
                    onOpenExternalUrl = { url -> openUrl(url) },
                    onInstallApk = { apkFile ->
                        runCatching {
                            startActivity(viewModel.buildInstallApkIntent(apkFile))
                        }.onFailure { err ->
                            viewModel.showStatus("Install failed: ${err.message}")
                        }
                    }
                )
            }
        }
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

    private fun launchGame(game: GameEntity, openLayoutEditor: Boolean = false) {
        val engine = EngineType.byId(game.engineTypeId)
        val settings = viewModel.settings.value

        // Flash hybrid mode: use external Ruffle plugin if user enabled preference & plugin is installed
        if (engine == EngineType.FLASH_SWF && settings.preferExternalFlashPlugin && !openLayoutEditor) {
            val flashPlugin = viewModel.findInstalledPluginFor(game)
            if (flashPlugin != null) {
                launchExternalPlugin(game, flashPlugin)
                return
            }
        }

        when (engine.backend) {
            ExecutionBackend.BUILTIN_WEBVIEW -> {
                if (settings.autoBackupSavesOnLaunch && !openLayoutEditor) {
                    viewModel.createSaveSnapshot(game, "Auto-Backup Before Play")
                }
                startActivity(GameRunnerActivity.createIntent(this, game.id, openLayoutEditor))
            }
            ExecutionBackend.EXTERNAL_PLUGIN -> {
                val installed = viewModel.findInstalledPluginFor(game)
                if (installed != null) {
                    launchExternalPlugin(game, installed)
                } else {
                    viewModel.showStatus("Engine plugin required for ${engine.displayName}. Install it in Plugin Hub.")
                }
            }
            ExecutionBackend.WINDOWS_HANDOFF -> {
                val containers = viewModel.windowsContainers.value
                if (containers.isNotEmpty()) {
                    viewModel.launchWindowsHandoff(containers.first().packageName, game)
                } else {
                    viewModel.showStatus("Install Winlator, GameHub, or Mobox to run compiled Windows .exe games.")
                }
            }
        }
    }

    private fun launchExternalPlugin(game: GameEntity, plugin: com.winplay.core.plugin.InstalledPluginInfo) {
        lifecycleScope.launch {
            val intent = viewModel.buildExternalPluginIntent(game, plugin)
            activePluginSessionGame = game.id to game.engineTypeId
            runCatching {
                pluginSessionLauncher.launch(intent)
            }.onFailure { err ->
                activePluginSessionGame = null
                viewModel.showStatus("Failed to start plugin ${plugin.displayName}: ${err.message}")
            }
        }
    }

    private fun checkAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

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

    private fun openUrl(url: String) {
        if (url.isBlank()) return
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }
}

@Composable
private fun WinPlayRootShell(
    viewModel: WinPlayViewModel,
    gamepadMonitor: ConnectedGamepadMonitor,
    hasAllFilesAccess: Boolean,
    onRequestAllFilesAccess: () -> Unit,
    onPickSingleGameFolder: () -> Unit,
    onPickLibraryParentFolder: () -> Unit,
    onPickZipArchive: () -> Unit,
    onPickModFolder: (String) -> Unit,
    onPickImportSaveZip: (GameEntity) -> Unit,
    onPickExportSnapshot: (SaveSnapshotEntity) -> Unit,
    onLaunchGame: (GameEntity, Boolean) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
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
    val controllers by gamepadMonitor.controllers.collectAsState()

    var currentTab by remember { mutableIntStateOf(0) }
    var selectedGameId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMsg) {
        statusMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(downloadState) {
        when (val st = downloadState) {
            is PluginDownloadState.ReadyToInstall -> {
                onInstallApk(st.apkFile)
                viewModel.resetDownloadState()
            }
            is PluginDownloadState.OpenReleasePage -> {
                snackbarHostState.showSnackbar(st.reason)
                onOpenExternalUrl(st.url)
                viewModel.resetDownloadState()
            }
            is PluginDownloadState.Failed -> {
                snackbarHostState.showSnackbar(st.message)
                viewModel.resetDownloadState()
            }
            else -> Unit
        }
    }

    val activeDetailGame = selectedGameId?.let { id -> games.firstOrNull { it.id == id } }

    if (activeDetailGame != null) {
        val mods by viewModel.observeModsForGame(activeDetailGame.id).collectAsState(initial = emptyList())
        val snaps by viewModel.observeSnapshotsForGame(activeDetailGame.id).collectAsState(initial = emptyList())
        val crashes by viewModel.observeCrashLogs(activeDetailGame.id).collectAsState(initial = emptyList())

        GameDetailScreen(
            game = activeDetailGame,
            mods = mods,
            snapshots = snaps,
            crashLogs = crashes,
            matchingInstalledPlugin = viewModel.findInstalledPluginFor(activeDetailGame),
            matchingCatalogPlugin = viewModel.findCatalogPluginFor(activeDetailGame),
            windowsContainers = windowsContainers,
            onBack = { selectedGameId = null },
            onPlay = { onLaunchGame(activeDetailGame, false) },
            onOpenPluginHub = {
                selectedGameId = null
                currentTab = 1
            },
            onLaunchWindowsContainer = { pkg -> viewModel.launchWindowsHandoff(pkg, activeDetailGame) },
            onOpenVisualLayoutEditor = { onLaunchGame(activeDetailGame, true) },
            onSaveGamepadProfile = { prof -> viewModel.updateGamepadProfile(activeDetailGame.id, prof) },
            onUpdatePerfProfile = { perf -> viewModel.updatePerfProfile(activeDetailGame.id, perf) },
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
            onDeleteGame = {
                viewModel.deleteGame(activeDetailGame.id)
                selectedGameId = null
            }
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    icon = { Icon(Icons.Rounded.SportsEsports, contentDescription = null) },
                    label = { Text("Library") }
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.Rounded.Extension, contentDescription = null) },
                    label = { Text("Plugin Hub") }
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.Rounded.Inventory2, contentDescription = null) },
                    label = { Text("Vault") }
                )
                NavigationBarItem(
                    selected = currentTab == 3,
                    onClick = { currentTab = 3 },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text("Settings") }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (currentTab) {
                0 -> LibraryScreen(
                    games = games,
                    searchQuery = searchQuery,
                    engineFilter = engineFilter,
                    hasAllFilesAccess = hasAllFilesAccess,
                    onSearchChange = viewModel::setSearchQuery,
                    onEngineFilterChange = viewModel::setEngineFilter,
                    onRequestAllFilesAccess = onRequestAllFilesAccess,
                    onPickSingleGameFolder = onPickSingleGameFolder,
                    onPickLibraryParentFolder = onPickLibraryParentFolder,
                    onPickZipArchive = onPickZipArchive,
                    onOpenGameDetail = { g -> selectedGameId = g.id },
                    onQuickPlay = { g -> onLaunchGame(g, false) },
                    onToggleFavorite = viewModel::toggleFavorite
                )
                1 -> PluginHubScreen(
                    items = hubItems,
                    installedPlugins = installedPlugins,
                    hubOnline = hubOnline,
                    loading = hubLoading,
                    downloadState = downloadState,
                    onRefresh = viewModel::refreshEnvironment,
                    onDownloadPlugin = viewModel::downloadPlugin,
                    onOpenUrl = onOpenExternalUrl
                )
                2 -> SavesAndModsScreen(
                    games = games,
                    snapshots = allSnapshots,
                    mods = allMods,
                    onRestoreSnapshot = { g, s -> viewModel.restoreSaveSnapshot(g, s) },
                    onExportSnapshot = onPickExportSnapshot,
                    onDeleteSnapshot = viewModel::deleteSnapshot,
                    onToggleMod = viewModel::setModEnabled,
                    onDeleteMod = viewModel::deleteMod
                )
                3 -> SettingsScreen(
                    settings = settings,
                    hasAllFilesAccess = hasAllFilesAccess,
                    connectedControllers = controllers,
                    windowsContainers = windowsContainers,
                    onRequestAllFilesAccess = onRequestAllFilesAccess,
                    onDarkThemeChange = viewModel::setDarkTheme,
                    onDynamicMaterialYouChange = viewModel::setDynamicMaterialYou,
                    onDefaultFpsHudChange = viewModel::setDefaultShowFpsHud,
                    onAutoBackupChange = viewModel::setAutoBackupSavesOnLaunch,
                    onPreferExternalFlashChange = viewModel::setPreferExternalFlashPlugin,
                    onSaveHubUrl = viewModel::setHubManifestUrl
                )
            }
        }
    }
}
