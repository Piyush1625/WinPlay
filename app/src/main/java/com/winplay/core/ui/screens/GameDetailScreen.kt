package com.winplay.core.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winplay.core.data.db.CrashLogEntity
import com.winplay.core.data.db.GameEntity
import com.winplay.core.data.db.ModEntryEntity
import com.winplay.core.data.db.SaveSnapshotEntity
import com.winplay.core.plugin.InstalledPluginInfo
import com.winplay.core.plugin.WindowsContainerApp
import com.winplay.core.scanner.EngineType
import com.winplay.core.scanner.ExecutionBackend
import com.winplay.core.ui.components.GamepadMapperDialog
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatByteSize
import com.winplay.core.ui.theme.formatPlayTime
import com.winplay.core.ui.theme.formatTimestamp
import com.winplay.sdk.WinPlayGamepadProfile
import com.winplay.sdk.WinPlayPerformanceProfile
import com.winplay.sdk.WinPlayPluginCatalogEntry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameDetailScreen(
    game: GameEntity,
    mods: List<ModEntryEntity>,
    snapshots: List<SaveSnapshotEntity>,
    crashLogs: List<CrashLogEntity>,
    matchingInstalledPlugin: InstalledPluginInfo?,
    matchingCatalogPlugin: WinPlayPluginCatalogEntry?,
    windowsContainers: List<WindowsContainerApp>,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onOpenPluginHub: () -> Unit,
    onLaunchWindowsContainer: (String) -> Unit,
    onOpenVisualLayoutEditor: () -> Unit,
    onSaveGamepadProfile: (WinPlayGamepadProfile) -> Unit,
    onUpdatePerfProfile: (WinPlayPerformanceProfile) -> Unit,
    onToggleDebugMode: (Boolean) -> Unit,
    onAddMod: () -> Unit,
    onToggleMod: (String, Boolean) -> Unit,
    onMoveMod: (Int, Boolean) -> Unit,
    onDeleteMod: (String) -> Unit,
    onCreateSnapshot: () -> Unit,
    onRestoreSnapshot: (SaveSnapshotEntity) -> Unit,
    onExportSnapshot: (SaveSnapshotEntity) -> Unit,
    onImportSaveZip: () -> Unit,
    onDeleteSnapshot: (SaveSnapshotEntity) -> Unit,
    onClearCrashLogs: () -> Unit,
    onDeleteGame: () -> Unit
) {
    val engine = EngineType.byId(game.engineTypeId)
    val accent = Color(engine.accentHex)
    var selectedTab by remember { mutableIntStateOf(0) }
    var showGamepadDialog by remember { mutableStateOf(false) }
    val perf = remember(game.perfProfileJson) { game.perfProfile() }
    val ctx = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(game.title, maxLines = 1, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onDeleteGame) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove from Library", tint = WinPlayColors.RoseError)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Engine Status & Primary Action Banner
            ElevatedCard(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${engine.displayName} • ${game.engineVersion}",
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = game.confidenceReason.ifBlank { game.entryRelativePath },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Playtime: ${formatPlayTime(game.playTimeMs)} • ${mods.count { it.enabled }} active mod(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    when (engine.backend) {
                        ExecutionBackend.BUILTIN_WEBVIEW -> {
                            Button(onClick = onPlay, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Launch in WinPlay Built-In Engine")
                            }
                        }
                        ExecutionBackend.EXTERNAL_PLUGIN -> {
                            if (matchingInstalledPlugin != null) {
                                Button(onClick = onPlay, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Play via ${matchingInstalledPlugin.displayName}")
                                }
                            } else {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color(0x226366F1)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "Engine Plugin Required (${matchingCatalogPlugin?.displayName ?: engine.displayName})",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = "WinPlay stays lightweight by loading native C++/Python/Ruby runtimes as modular APKs.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        FilledTonalButton(onClick = onOpenPluginHub, modifier = Modifier.fillMaxWidth()) {
                                            Icon(Icons.Rounded.Extension, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Get Plugin from WinPlay Hub")
                                        }
                                    }
                                }
                            }
                        }
                        ExecutionBackend.WINDOWS_HANDOFF -> {
                            if (windowsContainers.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Compiled Windows PE (.exe) detected — launch in an external Windows compatibility container:",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    windowsContainers.forEach { container ->
                                        Button(
                                            onClick = { onLaunchWindowsContainer(container.packageName) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Rounded.Launch, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Handoff to ${container.displayName}")
                                        }
                                    }
                                }
                            } else {
                                Card(colors = CardDefaults.cardColors(containerColor = Color(0x22FF4D6D))) {
                                    Text(
                                        text = "Compiled Windows PE (.exe) detected (${game.subRuntimeHint}). Install Winlator, GameHub, or Mobox to enable 1-tap Windows container handoff.",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Detail Tabs
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Perf & Info") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Mods (${mods.size})") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Saves (${snapshots.size})") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Controls") })
                Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("Crash Logs (${crashLogs.size})") })
            }

            when (selectedTab) {
                0 -> PerfAndInfoTab(
                    game = game,
                    perf = perf,
                    onUpdatePerf = onUpdatePerfProfile,
                    onToggleDebugMode = onToggleDebugMode
                )
                1 -> ModsTab(
                    mods = mods,
                    onAddMod = onAddMod,
                    onToggleMod = onToggleMod,
                    onMoveMod = onMoveMod,
                    onDeleteMod = onDeleteMod
                )
                2 -> SavesTab(
                    snapshots = snapshots,
                    onCreateSnapshot = onCreateSnapshot,
                    onRestoreSnapshot = onRestoreSnapshot,
                    onExportSnapshot = onExportSnapshot,
                    onImportSaveZip = onImportSaveZip,
                    onDeleteSnapshot = onDeleteSnapshot
                )
                3 -> ControlsTab(
                    game = game,
                    isBuiltInWeb = engine.backend == ExecutionBackend.BUILTIN_WEBVIEW,
                    onOpenVisualLayoutEditor = onOpenVisualLayoutEditor,
                    onOpenGamepadMapper = { showGamepadDialog = true }
                )
                4 -> CrashLogsTab(
                    logs = crashLogs,
                    onCopy = { log ->
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("WinPlay Crash Log", "${log.summary}\n\n${log.traceback}"))
                    },
                    onClear = onClearCrashLogs
                )
            }
        }
    }

    if (showGamepadDialog) {
        GamepadMapperDialog(
            initialProfile = game.gamepadProfile(),
            onDismiss = { showGamepadDialog = false },
            onSave = { updated ->
                onSaveGamepadProfile(updated)
                showGamepadDialog = false
            }
        )
    }
}

@Composable
private fun PerfAndInfoTab(
    game: GameEntity,
    perf: WinPlayPerformanceProfile,
    onUpdatePerf: (WinPlayPerformanceProfile) -> Unit,
    onToggleDebugMode: (Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text("Orientation Lock", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("LANDSCAPE", "PORTRAIT", "AUTO").forEach { mode ->
                    FilterChip(
                        selected = perf.orientationMode == mode,
                        onClick = { onUpdatePerf(perf.copy(orientationMode = mode)) },
                        label = { Text(mode) }
                    )
                }
            }
        }
        item {
            Text("Renderer Backend Override", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("WEBGL_AUTO", "CANVAS_2D", "SOFTWARE").forEach { backend ->
                    FilterChip(
                        selected = perf.rendererBackend == backend,
                        onClick = { onUpdatePerf(perf.copy(rendererBackend = backend)) },
                        label = { Text(backend) }
                    )
                }
            }
        }
        item {
            PerfToggleRow("Show Real-Time FPS HUD", perf.showFpsHud) {
                onUpdatePerf(perf.copy(showFpsHud = it))
            }
            PerfToggleRow("Case-Insensitive Windows VFS", perf.enableCaseInsensitiveVfs) {
                onUpdatePerf(perf.copy(enableCaseInsensitiveVfs = it))
            }
            PerfToggleRow("Synchronous nw.js / Node fs Polyfill", perf.enableNwJsPolyfill) {
                onUpdatePerf(perf.copy(enableNwJsPolyfill = it))
            }
            PerfToggleRow("COOP / COEP Headers (WebAssembly Threads)", perf.enableCoopCoep) {
                onUpdatePerf(perf.copy(enableCoopCoep = it))
            }
            PerfToggleRow("Launch Plugin in Verbose Debug Mode", game.debugMode, onToggleDebugMode)
        }
        item {
            ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Game Directory", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(game.rootPath, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text("Managed Save Directory", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(game.saveDirPath, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PerfToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ModsTab(
    mods: List<ModEntryEntity>,
    onAddMod: () -> Unit,
    onToggleMod: (String, Boolean) -> Unit,
    onMoveMod: (Int, Boolean) -> Unit,
    onDeleteMod: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            FilledTonalButton(onClick = onAddMod, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Add Non-Destructive Mod Layer Folder")
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Mods overlay base game files at runtime in priority order (top wins) without ever overwriting your original game directory.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (mods.isEmpty()) {
            item {
                Text("No mods added for this game yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        itemsIndexed(mods, key = { _, m -> m.id }) { idx, mod ->
            ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("#${idx + 1} • ${mod.name}", fontWeight = FontWeight.Bold)
                        Text(
                            mod.modDirPath,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = { onMoveMod(idx, true) }, enabled = idx > 0) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Higher Priority")
                    }
                    IconButton(onClick = { onMoveMod(idx, false) }, enabled = idx < mods.lastIndex) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Lower Priority")
                    }
                    Switch(checked = mod.enabled, onCheckedChange = { onToggleMod(mod.id, it) })
                    IconButton(onClick = { onDeleteMod(mod.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = WinPlayColors.RoseError)
                    }
                }
            }
        }
    }
}

@Composable
private fun SavesTab(
    snapshots: List<SaveSnapshotEntity>,
    onCreateSnapshot: () -> Unit,
    onRestoreSnapshot: (SaveSnapshotEntity) -> Unit,
    onExportSnapshot: (SaveSnapshotEntity) -> Unit,
    onImportSaveZip: () -> Unit,
    onDeleteSnapshot: (SaveSnapshotEntity) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(onClick = onCreateSnapshot, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Backup ZIP")
                }
                OutlinedButton(onClick = onImportSaveZip, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import ZIP")
                }
            }
        }
        if (snapshots.isEmpty()) {
            item {
                Text(
                    "No save snapshots yet. WinPlay auto-discovers RPG Maker, Ren'Py, Godot, and managed save folders when you tap Backup ZIP.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(snapshots, key = { it.id }) { snap ->
            ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(snap.label, fontWeight = FontWeight.Bold)
                        Text(
                            "${snap.fileCount} file(s) • ${formatByteSize(snap.sizeBytes)} • ${formatTimestamp(snap.createdAtMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onRestoreSnapshot(snap) }) {
                        Icon(Icons.Rounded.Restore, contentDescription = "Restore", tint = WinPlayColors.EmeraldAccent)
                    }
                    IconButton(onClick = { onExportSnapshot(snap) }) {
                        Icon(Icons.Rounded.Download, contentDescription = "Export ZIP", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { onDeleteSnapshot(snap) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = WinPlayColors.RoseError)
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlsTab(
    game: GameEntity,
    isBuiltInWeb: Boolean,
    onOpenVisualLayoutEditor: () -> Unit,
    onOpenGamepadMapper: () -> Unit
) {
    val touch = remember(game.touchLayoutJson) { game.touchLayout() }
    val pad = remember(game.gamepadProfileJson) { game.gamepadProfile() }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().padding(16.dp)
    ) {
        ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Virtual On-Screen Touch Gamepad", fontWeight = FontWeight.Bold)
                Text(
                    text = "${touch.controls.count { it.visible }} visible buttons • Opacity ${(touch.opacity * 100).toInt()}% • Auto-hide when physical gamepad connected: ${touch.autoHideOnGamepad}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = onOpenVisualLayoutEditor,
                    enabled = isBuiltInWeb,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBuiltInWeb) "Open Drag-and-Drop Visual Layout Editor" else "Layout Exported Automatically to Plugin APK")
                }
            }
        }

        ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Physical Bluetooth / USB Controller", fontWeight = FontWeight.Bold)
                Text(
                    text = "Profile: ${pad.profileName} • ${pad.bindings.size} mapped buttons • Deadzone ${(pad.analogDeadzone * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(onClick = onOpenGamepadMapper, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Gamepad, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Remap Physical Controller Buttons")
                }
            }
        }
    }
}

@Composable
private fun CrashLogsTab(
    logs: List<CrashLogEntity>,
    onCopy: (CrashLogEntity) -> Unit,
    onClear: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (logs.isNotEmpty()) {
            item {
                OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) {
                    Text("Clear Crash History")
                }
            }
        }
        if (logs.isEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.BugReport, contentDescription = null, tint = WinPlayColors.EmeraldAccent)
                    Text("No crashes recorded for this title.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        items(logs, key = { it.id }) { log ->
            ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.summary, color = WinPlayColors.RoseError, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(formatTimestamp(log.createdAtMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onCopy(log) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Traceback")
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF060810))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = log.traceback,
                            color = Color(0xFFE2E8F0),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}
