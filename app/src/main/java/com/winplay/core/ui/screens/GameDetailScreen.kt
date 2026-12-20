package com.winplay.core.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.winplay.core.data.db.CrashLogEntity
import com.winplay.core.data.db.GameEntity
import com.winplay.core.data.db.ModEntryEntity
import com.winplay.core.data.db.SaveSnapshotEntity
import com.winplay.core.plugin.InstalledPluginInfo
import com.winplay.core.plugin.WindowsContainerApp
import com.winplay.core.scanner.EngineType
import com.winplay.core.scanner.ExecutionBackend
import com.winplay.core.ui.components.GamepadMapperDialog
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.TouchLayoutPreviewDialog
import com.winplay.core.ui.components.WinPlayFilterPill
import com.winplay.core.ui.components.WinPlayGlassCard
import com.winplay.core.ui.components.WinPlayGroupDivider
import com.winplay.core.ui.components.WinPlayGroupedCard
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlayProceduralCover
import com.winplay.core.ui.components.WinPlayToggle
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatByteSize
import com.winplay.core.ui.theme.formatPlayTime
import com.winplay.core.ui.theme.formatTimestamp
import com.winplay.sdk.WinPlayCheatProfile
import com.winplay.sdk.WinPlayGamepadProfile
import com.winplay.sdk.WinPlayPerformanceProfile
import com.winplay.sdk.WinPlayPluginCatalogEntry
import com.winplay.sdk.WinPlayTouchLayout
import java.io.File

@Composable
fun GameDetailScreen(
    game: GameEntity,
    mods: List<ModEntryEntity>,
    snapshots: List<SaveSnapshotEntity>,
    crashLogs: List<CrashLogEntity>,
    canLaunchInApp: Boolean,
    matchingInstalledPlugin: InstalledPluginInfo?,
    matchingCatalogPlugin: WinPlayPluginCatalogEntry?,
    windowsContainers: List<WindowsContainerApp>,
    onBack: () -> Unit,
    onPlay: (openCheats: Boolean) -> Unit,
    onRunBugAudit: () -> Unit,
    onDownloadRecommendedPlugin: (WinPlayPluginCatalogEntry) -> Unit,
    onOpenPluginHub: () -> Unit,
    onLaunchWindowsContainer: (String) -> Unit,
    onOpenVisualLayoutEditor: () -> Unit,
    onSaveTouchLayout: (WinPlayTouchLayout) -> Unit,
    onPickCustomCover: () -> Unit,
    onRenameTitle: (String) -> Unit,
    onSaveGamepadProfile: (WinPlayGamepadProfile) -> Unit,
    onUpdatePerfProfile: (WinPlayPerformanceProfile) -> Unit,
    onUpdateCheatProfile: (WinPlayCheatProfile) -> Unit,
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
    var showTouchPreviewEditor by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember(game.title) { mutableStateOf(game.title) }
    val perf = remember(game.perfProfileJson) { game.perfProfile() }
    val cheat = remember(game.cheatProfileJson) { game.cheatProfile() }
    val ctx = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Compact Structured Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(WinPlayColors.SurfaceLow)
                    .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(10.dp))
                    .clickable(onClick = onBack)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text(
                text = game.title,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onRunBugAudit, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.BugReport, contentDescription = "Audit", tint = WinPlayColors.TextPrimary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { showRenameDialog = true }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = WinPlayColors.TextPrimary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onPickCustomCover, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Image, contentDescription = "Cover", tint = WinPlayColors.TextPrimary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDeleteGame, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = WinPlayColors.StatusRed, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Compact Summary Card + Launch CTA
        WinPlayGlassCard(
            cornerRadius = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(54.dp).clip(RoundedCornerShape(10.dp))) {
                        val cover = listOfNotNull(game.coverPath, game.iconPath).map { File(it) }.firstOrNull { it.isFile }
                        if (cover != null) {
                            AsyncImage(model = cover, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            WinPlayProceduralCover(game.title, engine.shortBadge, accent, Modifier.fillMaxSize())
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${engine.displayName} • ${game.engineVersion}", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                        Text(game.confidenceReason.ifBlank { game.entryRelativePath }, color = WinPlayColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "${formatPlayTime(game.playTimeMs)} • ${mods.count { it.enabled }} active mod(s)",
                            color = WinPlayColors.TextMuted,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                when {
                    canLaunchInApp -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            WinPlayPlasmaButton("Launch Game", { onPlay(false) }, Modifier.weight(1f), Icons.Rounded.PlayArrow, PlasmaButtonStyle.PRIMARY, compact = true)
                            WinPlayPlasmaButton("Cheats", { onPlay(true) }, icon = Icons.Rounded.Bolt, style = PlasmaButtonStyle.GOLD, compact = true)
                        }
                    }
                    engine.backend == ExecutionBackend.WINDOWS_HANDOFF -> {
                        if (windowsContainers.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                windowsContainers.forEach { container ->
                                    WinPlayPlasmaButton("Handoff to ${container.displayName}", { onLaunchWindowsContainer(container.packageName) }, Modifier.fillMaxWidth(), Icons.Rounded.Launch, PlasmaButtonStyle.PRIMARY, compact = true)
                                }
                            }
                        } else {
                            Text("Compiled Windows PE (.exe). Install Winlator, GameHub, or Mobox for handoff.", color = WinPlayColors.StatusRed, fontSize = 11.5.sp)
                        }
                    }
                    matchingInstalledPlugin != null -> {
                        WinPlayPlasmaButton("Play via ${matchingInstalledPlugin.displayName}", { onPlay(false) }, Modifier.fillMaxWidth(), Icons.Rounded.PlayArrow, PlasmaButtonStyle.EMERALD, compact = true)
                    }
                    matchingCatalogPlugin != null -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            WinPlayPlasmaButton(
                                text = "Install ${matchingCatalogPlugin.displayName.take(18)} (${formatByteSize(matchingCatalogPlugin.sizeBytes)})",
                                onClick = { onDownloadRecommendedPlugin(matchingCatalogPlugin) },
                                icon = Icons.Rounded.Download,
                                style = PlasmaButtonStyle.EMERALD,
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                            WinPlayPlasmaButton("Hub", onOpenPluginHub, icon = Icons.Rounded.Extension, style = PlasmaButtonStyle.GHOST, compact = true)
                        }
                    }
                    else -> {
                        WinPlayPlasmaButton("Open Plugin Hub", onOpenPluginHub, Modifier.fillMaxWidth(), Icons.Rounded.Extension, PlasmaButtonStyle.PRIMARY, compact = true)
                    }
                }
            }
        }

        // Structured Tab Strip
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        ) {
            item { WinPlayFilterPill("Controls", selectedTab == 0, { selectedTab = 0 }) }
            item { WinPlayFilterPill("Cheats", selectedTab == 1, { selectedTab = 1 }, WinPlayColors.StatusGold) }
            item { WinPlayFilterPill("Performance", selectedTab == 2, { selectedTab = 2 }) }
            item { WinPlayFilterPill("Mods (${mods.size})", selectedTab == 3, { selectedTab = 3 }) }
            item { WinPlayFilterPill("Saves (${snapshots.size})", selectedTab == 4, { selectedTab = 4 }) }
            item { WinPlayFilterPill("Crashes (${crashLogs.size})", selectedTab == 5, { selectedTab = 5 }, WinPlayColors.StatusRed) }
        }

        when (selectedTab) {
            0 -> DetailControlsTab(
                game = game,
                canLaunchInApp = canLaunchInApp,
                onOpenStandaloneEditor = { showTouchPreviewEditor = true },
                onOpenLiveEditor = onOpenVisualLayoutEditor,
                onApplyTouchPreset = onSaveTouchLayout,
                onOpenGamepadMapper = { showGamepadDialog = true }
            )
            1 -> DetailCheatsTab(cheat, onUpdateCheatProfile)
            2 -> DetailPerfTab(game, perf, onUpdatePerfProfile, onToggleDebugMode)
            3 -> DetailModsTab(mods, onAddMod, onToggleMod, onMoveMod, onDeleteMod)
            4 -> DetailSavesTab(snapshots, onCreateSnapshot, onRestoreSnapshot, onExportSnapshot, onImportSaveZip, onDeleteSnapshot)
            5 -> DetailCrashesTab(crashLogs, { log ->
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("WinPlay Crash Log", "${log.summary}\n\n${log.traceback}"))
            }, onClearCrashLogs)
        }
    }

    if (showTouchPreviewEditor) {
        TouchLayoutPreviewDialog(
            initialLayout = game.touchLayout(),
            onDismiss = { showTouchPreviewEditor = false },
            onSave = { updated ->
                onSaveTouchLayout(updated)
                showTouchPreviewEditor = false
            }
        )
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

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = WinPlayColors.SurfaceLow,
            title = { Text("Rename Title", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(value = renameDraft, onValueChange = { renameDraft = it }, singleLine = true, label = { Text("Display Name") })
            },
            confirmButton = {
                TextButton(onClick = { if (renameDraft.isNotBlank()) onRenameTitle(renameDraft); showRenameDialog = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun DetailControlsTab(
    game: GameEntity,
    canLaunchInApp: Boolean,
    onOpenStandaloneEditor: () -> Unit,
    onOpenLiveEditor: () -> Unit,
    onApplyTouchPreset: (WinPlayTouchLayout) -> Unit,
    onOpenGamepadMapper: () -> Unit
) {
    val touch = remember(game.touchLayoutJson) { game.touchLayout() }
    val pad = remember(game.gamepadProfileJson) { game.gamepadProfile() }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            WinPlayGroupedCard(title = "On-Screen Button Customization") {
                DetailSwitchRow("Show On-Screen Buttons", touch.enabled) {
                    onApplyTouchPreset(touch.copy(enabled = it))
                }
                WinPlayGroupDivider()
                DetailSwitchRow("Auto-Hide When Controller Connected", touch.autoHideOnGamepad) {
                    onApplyTouchPreset(touch.copy(autoHideOnGamepad = it))
                }
                WinPlayGroupDivider()
                DetailSwitchRow("Snap Buttons to Grid", touch.snapToGrid) {
                    onApplyTouchPreset(touch.copy(snapToGrid = it))
                }
                WinPlayGroupDivider()
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${touch.controls.count { it.visible }} active buttons • Opacity ${(touch.opacity * 100).toInt()}%", color = WinPlayColors.TextSecondary, fontSize = 11.5.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { WinPlayFilterPill("RPG Full", false, { onApplyTouchPreset(WinPlayTouchLayout.defaultLayout()) }) }
                        item { WinPlayFilterPill("VN Minimal", false, { onApplyTouchPreset(WinPlayTouchLayout.visualNovelMinimal()) }) }
                        item { WinPlayFilterPill("Compact", false, { onApplyTouchPreset(WinPlayTouchLayout.compactThumb()) }) }
                        item { WinPlayFilterPill("Touch Only", !touch.enabled, { onApplyTouchPreset(WinPlayTouchLayout.hiddenTouchOnly()) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WinPlayPlasmaButton("Adjust Buttons Now", onOpenStandaloneEditor, Modifier.weight(1f), Icons.Rounded.Edit, PlasmaButtonStyle.PRIMARY, compact = true)
                        if (canLaunchInApp) {
                            WinPlayPlasmaButton("Live In-Game", onOpenLiveEditor, style = PlasmaButtonStyle.GHOST, compact = true)
                        }
                    }
                }
            }
        }
        item {
            WinPlayGroupedCard(title = "Physical Bluetooth / USB Controller") {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${pad.profileName} • ${pad.bindings.size} mapped buttons • Deadzone ${(pad.analogDeadzone * 100).toInt()}%", color = WinPlayColors.TextSecondary, fontSize = 11.5.sp)
                    WinPlayPlasmaButton("Remap Physical Controller", onOpenGamepadMapper, Modifier.fillMaxWidth(), Icons.Rounded.Gamepad, PlasmaButtonStyle.GHOST, compact = true)
                }
            }
        }
    }
}

@Composable
private fun DetailCheatsTab(cheat: WinPlayCheatProfile, onUpdate: (WinPlayCheatProfile) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            WinPlayGroupedCard(title = "Per-Game Trainer") {
                DetailSwitchRow("Enable Cheat Engine", cheat.masterEnabled, WinPlayColors.StatusGold) { onUpdate(cheat.copy(masterEnabled = it)) }
                WinPlayGroupDivider()
                DetailSwitchRow("Money Cheat (\$${cheat.moneyAmount})", cheat.moneyCheat, WinPlayColors.StatusGold) { onUpdate(cheat.copy(masterEnabled = true, moneyCheat = it)) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 13.dp, end = 13.dp, bottom = 10.dp)) {
                    listOf(100_000L to "\$100K", 999_999L to "\$999K", 9_999_999L to "\$9.9M").forEach { (amt, lbl) ->
                        WinPlayFilterPill(lbl, cheat.moneyAmount == amt, { onUpdate(cheat.copy(masterEnabled = true, moneyCheat = true, moneyAmount = amt)) }, WinPlayColors.StatusGold)
                    }
                }
                WinPlayGroupDivider()
                DetailSwitchRow("Unlimited Life (God Mode)", cheat.unlimitedLife, WinPlayColors.StatusGreen) { onUpdate(cheat.copy(masterEnabled = true, unlimitedLife = it)) }
                WinPlayGroupDivider()
                DetailSwitchRow("Unlimited Gold (9,999,999)", cheat.unlimitedGold, WinPlayColors.StatusGold) { onUpdate(cheat.copy(masterEnabled = true, unlimitedGold = it)) }
                WinPlayGroupDivider()
                DetailSwitchRow("1-Hit Kill", cheat.oneHitKill, WinPlayColors.StatusRed) { onUpdate(cheat.copy(masterEnabled = true, oneHitKill = it)) }
                WinPlayGroupDivider()
                DetailSwitchRow("No Random Encounters", cheat.noEncounters) { onUpdate(cheat.copy(masterEnabled = true, noEncounters = it)) }
                WinPlayGroupDivider()
                DetailSwitchRow("Walk Through Walls", cheat.walkThroughWalls) { onUpdate(cheat.copy(masterEnabled = true, walkThroughWalls = it)) }
                WinPlayGroupDivider()
                DetailSwitchRow("Ren'Py Dev Console & Force Skip", cheat.renpyDevConsole, WinPlayColors.StatusGold) { onUpdate(cheat.copy(masterEnabled = true, renpyDevConsole = it, renpyForceSkip = it)) }
            }
        }
    }
}

@Composable
private fun DetailPerfTab(
    game: GameEntity,
    perf: WinPlayPerformanceProfile,
    onUpdatePerf: (WinPlayPerformanceProfile) -> Unit,
    onToggleDebugMode: (Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            WinPlayGroupedCard(title = "Display & Compatibility") {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Orientation", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("LANDSCAPE", "PORTRAIT", "AUTO").forEach { mode ->
                            WinPlayFilterPill(mode, perf.orientationMode == mode, { onUpdatePerf(perf.copy(orientationMode = mode)) })
                        }
                    }
                    Text("Renderer", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("WEBGL_AUTO", "CANVAS_2D", "SOFTWARE").forEach { b ->
                            WinPlayFilterPill(b, perf.rendererBackend == b, { onUpdatePerf(perf.copy(rendererBackend = b)) })
                        }
                    }
                }
                WinPlayGroupDivider()
                DetailSwitchRow("Show Minimal FPS Counter", perf.showFpsHud) { onUpdatePerf(perf.copy(showFpsHud = it)) }
                WinPlayGroupDivider()
                DetailSwitchRow("Case-Insensitive Windows VFS", perf.enableCaseInsensitiveVfs) { onUpdatePerf(perf.copy(enableCaseInsensitiveVfs = it)) }
                WinPlayGroupDivider()
                DetailSwitchRow("Synchronous nw.js / fs Polyfill", perf.enableNwJsPolyfill) { onUpdatePerf(perf.copy(enableNwJsPolyfill = it)) }
                WinPlayGroupDivider()
                DetailSwitchRow("COOP / COEP WASM Headers", perf.enableCoopCoep) { onUpdatePerf(perf.copy(enableCoopCoep = it)) }
                WinPlayGroupDivider()
                DetailSwitchRow("Verbose Debug Logging", game.debugMode, WinPlayColors.StatusGold, onToggleDebugMode)
            }
        }
        item {
            WinPlayGroupedCard(title = "Paths") {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Game Folder", color = WinPlayColors.TextMuted, fontSize = 10.sp)
                    Text(game.rootPath, color = WinPlayColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Save Directory", color = WinPlayColors.TextMuted, fontSize = 10.sp)
                    Text(game.saveDirPath, color = WinPlayColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp)
                }
            }
        }
    }
}

@Composable
private fun DetailModsTab(
    mods: List<ModEntryEntity>,
    onAddMod: () -> Unit,
    onToggleMod: (String, Boolean) -> Unit,
    onMoveMod: (Int, Boolean) -> Unit,
    onDeleteMod: (String) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        item {
            WinPlayPlasmaButton("Add Mod Layer Folder", onAddMod, Modifier.fillMaxWidth(), Icons.Rounded.Add, PlasmaButtonStyle.PRIMARY, compact = true)
        }
        itemsIndexed(mods, key = { _, m -> m.id }) { idx, mod ->
            WinPlayGlassCard(cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("#${idx + 1} • ${mod.name}", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        Text(mod.modDirPath, color = WinPlayColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.sp, maxLines = 1)
                    }
                    IconButton(onClick = { onMoveMod(idx, true) }, enabled = idx > 0, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { onMoveMod(idx, false) }, enabled = idx < mods.lastIndex, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    WinPlayToggle(checked = mod.enabled, onCheckedChange = { onToggleMod(mod.id, it) })
                    IconButton(onClick = { onDeleteMod(mod.id) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = WinPlayColors.StatusRed, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailSavesTab(
    snapshots: List<SaveSnapshotEntity>,
    onCreateSnapshot: () -> Unit,
    onRestoreSnapshot: (SaveSnapshotEntity) -> Unit,
    onExportSnapshot: (SaveSnapshotEntity) -> Unit,
    onImportSaveZip: () -> Unit,
    onDeleteSnapshot: (SaveSnapshotEntity) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                WinPlayPlasmaButton("Backup ZIP", onCreateSnapshot, Modifier.weight(1f), Icons.Rounded.Backup, PlasmaButtonStyle.PRIMARY, compact = true)
                WinPlayPlasmaButton("Import ZIP", onImportSaveZip, Modifier.weight(1f), Icons.Rounded.UploadFile, PlasmaButtonStyle.GHOST, compact = true)
            }
        }
        items(snapshots, key = { it.id }) { snap ->
            WinPlayGlassCard(cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(11.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(snap.label, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        Text("${snap.fileCount} file(s) • ${formatByteSize(snap.sizeBytes)} • ${formatTimestamp(snap.createdAtMs)}", color = WinPlayColors.TextSecondary, fontSize = 10.5.sp)
                    }
                    IconButton(onClick = { onRestoreSnapshot(snap) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Restore, contentDescription = "Restore", tint = WinPlayColors.StatusGreen, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onExportSnapshot(snap) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Download, contentDescription = "Export", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onDeleteSnapshot(snap) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = WinPlayColors.StatusRed, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailCrashesTab(
    logs: List<CrashLogEntity>,
    onCopy: (CrashLogEntity) -> Unit,
    onClear: () -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        if (logs.isNotEmpty()) {
            item { WinPlayPlasmaButton("Clear Crash History", onClear, Modifier.fillMaxWidth(), Icons.Rounded.Delete, PlasmaButtonStyle.DANGER, compact = true) }
        }
        if (logs.isEmpty()) {
            item { Text("No crashes logged for this title.", color = WinPlayColors.TextSecondary, fontSize = 12.sp) }
        }
        items(logs, key = { it.id }) { log ->
            WinPlayGlassCard(accentColor = WinPlayColors.StatusRed, cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.summary, color = WinPlayColors.StatusRed, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                            Text(formatTimestamp(log.createdAtMs), color = WinPlayColors.TextMuted, fontSize = 10.sp)
                        }
                        IconButton(onClick = { onCopy(log) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(WinPlayColors.AmoledBlack).padding(8.dp)) {
                        Text(log.traceback, color = WinPlayColors.TextSecondary, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailSwitchRow(
    label: String,
    checked: Boolean,
    accent: Color = WinPlayColors.AccentWhite,
    onChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 10.dp)
    ) {
        Text(label, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(end = 8.dp))
        WinPlayToggle(checked = checked, onCheckedChange = onChange, activeColor = accent)
    }
}
