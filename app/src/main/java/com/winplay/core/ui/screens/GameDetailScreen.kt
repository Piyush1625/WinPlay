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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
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
import com.winplay.core.ui.components.WinPlayFilterPill
import com.winplay.core.ui.components.WinPlayGlassCard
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
    onDownloadRecommendedPlugin: (WinPlayPluginCatalogEntry) -> Unit,
    onOpenPluginHub: () -> Unit,
    onLaunchWindowsContainer: (String) -> Unit,
    onOpenVisualLayoutEditor: () -> Unit,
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
        // Custom Floating Top Navigation Bar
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
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(WinPlayColors.GlassCard)
                    .border(1.dp, WinPlayColors.RimSubtle, CircleShape)
                    .clickable(onClick = onBack)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = game.title,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = { showRenameDialog = true }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = WinPlayColors.PlasmaCyan)
                }
                IconButton(onClick = onPickCustomCover) {
                    Icon(Icons.Rounded.Image, contentDescription = "Set Cover", tint = WinPlayColors.HyperViolet)
                }
                IconButton(onClick = onDeleteGame) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = WinPlayColors.CrimsonRose)
                }
            }
        }

        // Cover Art Hero + Smart Primary Launch CTA
        WinPlayGlassCard(
            accentColor = accent,
            cornerRadius = 22.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(66.dp).clip(RoundedCornerShape(16.dp))) {
                        val cover = listOfNotNull(game.coverPath, game.iconPath).map { File(it) }.firstOrNull { it.isFile }
                        if (cover != null) {
                            AsyncImage(model = cover, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            WinPlayProceduralCover(game.title, engine.shortBadge, accent, Modifier.fillMaxSize())
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${engine.displayName} • ${game.engineVersion}", color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        Text(game.confidenceReason.ifBlank { game.entryRelativePath }, color = WinPlayColors.TextSecondary, fontSize = 11.sp, maxLines = 2)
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
                            WinPlayPlasmaButton(
                                text = "Launch Game",
                                onClick = { onPlay(false) },
                                icon = Icons.Rounded.PlayArrow,
                                style = PlasmaButtonStyle.PRIMARY,
                                modifier = Modifier.weight(1f)
                            )
                            WinPlayPlasmaButton(
                                text = "Cheats",
                                onClick = { onPlay(true) },
                                icon = Icons.Rounded.Bolt,
                                style = PlasmaButtonStyle.GOLD
                            )
                        }
                    }
                    engine.backend == ExecutionBackend.WINDOWS_HANDOFF -> {
                        if (windowsContainers.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                windowsContainers.forEach { container ->
                                    WinPlayPlasmaButton(
                                        text = "Handoff to ${container.displayName}",
                                        onClick = { onLaunchWindowsContainer(container.packageName) },
                                        icon = Icons.Rounded.Launch,
                                        style = PlasmaButtonStyle.PRIMARY,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Compiled Windows PE (.exe) detected. Install Winlator, GameHub, or Mobox for 1-tap handoff.",
                                color = WinPlayColors.CrimsonRose,
                                fontSize = 12.sp
                            )
                        }
                    }
                    matchingInstalledPlugin != null -> {
                        WinPlayPlasmaButton(
                            text = "Play via ${matchingInstalledPlugin.displayName}",
                            onClick = { onPlay(false) },
                            icon = Icons.Rounded.PlayArrow,
                            style = PlasmaButtonStyle.EMERALD,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    matchingCatalogPlugin != null -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Needs ${matchingCatalogPlugin.displayName} (${formatByteSize(matchingCatalogPlugin.sizeBytes)})",
                                color = WinPlayColors.CheatGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                WinPlayPlasmaButton(
                                    text = "Download Now In-App",
                                    onClick = { onDownloadRecommendedPlugin(matchingCatalogPlugin) },
                                    icon = Icons.Rounded.Download,
                                    style = PlasmaButtonStyle.EMERALD,
                                    modifier = Modifier.weight(1f)
                                )
                                WinPlayPlasmaButton(
                                    text = "Hub",
                                    onClick = onOpenPluginHub,
                                    icon = Icons.Rounded.Extension,
                                    style = PlasmaButtonStyle.GHOST
                                )
                            }
                        }
                    }
                    else -> {
                        WinPlayPlasmaButton(
                            text = "Open Plugin Hub",
                            onClick = onOpenPluginHub,
                            icon = Icons.Rounded.Extension,
                            style = PlasmaButtonStyle.PRIMARY,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Sleek Pill Tab Strip
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
        ) {
            item { WinPlayFilterPill("Cheats", selectedTab == 0, { selectedTab = 0 }, WinPlayColors.CheatGold) }
            item { WinPlayFilterPill("Performance", selectedTab == 1, { selectedTab = 1 }, WinPlayColors.PlasmaCyan) }
            item { WinPlayFilterPill("Mods (${mods.size})", selectedTab == 2, { selectedTab = 2 }, WinPlayColors.HyperViolet) }
            item { WinPlayFilterPill("Saves (${snapshots.size})", selectedTab == 3, { selectedTab = 3 }, WinPlayColors.NeonMint) }
            item { WinPlayFilterPill("Controls", selectedTab == 4, { selectedTab = 4 }, WinPlayColors.ElectricBlue) }
            item { WinPlayFilterPill("Crashes (${crashLogs.size})", selectedTab == 5, { selectedTab = 5 }, WinPlayColors.CrimsonRose) }
        }

        when (selectedTab) {
            0 -> DetailCheatsTab(cheat, onUpdateCheatProfile)
            1 -> DetailPerfTab(game, perf, onUpdatePerfProfile, onToggleDebugMode)
            2 -> DetailModsTab(mods, onAddMod, onToggleMod, onMoveMod, onDeleteMod)
            3 -> DetailSavesTab(snapshots, onCreateSnapshot, onRestoreSnapshot, onExportSnapshot, onImportSaveZip, onDeleteSnapshot)
            4 -> DetailControlsTab(game, canLaunchInApp, onOpenVisualLayoutEditor) { showGamepadDialog = true }
            5 -> DetailCrashesTab(crashLogs, { log ->
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("WinPlay Crash Log", "${log.summary}\n\n${log.traceback}"))
            }, onClearCrashLogs)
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

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Title", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    label = { Text("Game Display Name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameDraft.isNotBlank()) onRenameTitle(renameDraft)
                    showRenameDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") } }
        )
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
            WinPlayGlassCard(accentColor = WinPlayColors.CheatGold, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DetailSwitchRow("Enable Cheat Engine for This Game", cheat.masterEnabled, WinPlayColors.CheatGold) {
                        onUpdate(cheat.copy(masterEnabled = it))
                    }
                    DetailSwitchRow("Money Cheat (\$${cheat.moneyAmount})", cheat.moneyCheat, WinPlayColors.CheatGold) {
                        onUpdate(cheat.copy(masterEnabled = true, moneyCheat = it))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(100_000L to "\$100K", 999_999L to "\$999K", 9_999_999L to "\$9.9M").forEach { (amt, lbl) ->
                            WinPlayFilterPill(lbl, cheat.moneyAmount == amt, {
                                onUpdate(cheat.copy(masterEnabled = true, moneyCheat = true, moneyAmount = amt))
                            }, WinPlayColors.CheatGold)
                        }
                    }
                    DetailSwitchRow("Unlimited Life (God Mode / Infinite HP & Energy)", cheat.unlimitedLife, WinPlayColors.NeonMint) {
                        onUpdate(cheat.copy(masterEnabled = true, unlimitedLife = it))
                    }
                    DetailSwitchRow("Unlimited Gold (Lock 9,999,999)", cheat.unlimitedGold, WinPlayColors.CheatGold) {
                        onUpdate(cheat.copy(masterEnabled = true, unlimitedGold = it))
                    }
                    DetailSwitchRow("1-Hit Kill", cheat.oneHitKill, WinPlayColors.CrimsonRose) {
                        onUpdate(cheat.copy(masterEnabled = true, oneHitKill = it))
                    }
                    DetailSwitchRow("No Random Encounters", cheat.noEncounters, WinPlayColors.PlasmaCyan) {
                        onUpdate(cheat.copy(masterEnabled = true, noEncounters = it))
                    }
                    DetailSwitchRow("Walk Through Walls (Noclip)", cheat.walkThroughWalls, WinPlayColors.HyperViolet) {
                        onUpdate(cheat.copy(masterEnabled = true, walkThroughWalls = it))
                    }
                    DetailSwitchRow("Ren'Py Developer Console & Force Skip", cheat.renpyDevConsole, WinPlayColors.CheatGold) {
                        onUpdate(cheat.copy(masterEnabled = true, renpyDevConsole = it, renpyForceSkip = it))
                    }
                }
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
            WinPlayGlassCard(accentColor = WinPlayColors.PlasmaCyan, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("ORIENTATION LOCK", color = WinPlayColors.PlasmaCyan, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("LANDSCAPE", "PORTRAIT", "AUTO").forEach { mode ->
                            WinPlayFilterPill(mode, perf.orientationMode == mode, { onUpdatePerf(perf.copy(orientationMode = mode)) })
                        }
                    }
                    Text("RENDERER BACKEND", color = WinPlayColors.PlasmaCyan, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("WEBGL_AUTO", "CANVAS_2D", "SOFTWARE").forEach { b ->
                            WinPlayFilterPill(b, perf.rendererBackend == b, { onUpdatePerf(perf.copy(rendererBackend = b)) }, WinPlayColors.HyperViolet)
                        }
                    }
                    DetailSwitchRow("Show Real-Time FPS HUD", perf.showFpsHud) { onUpdatePerf(perf.copy(showFpsHud = it)) }
                    DetailSwitchRow("Case-Insensitive Windows VFS", perf.enableCaseInsensitiveVfs) { onUpdatePerf(perf.copy(enableCaseInsensitiveVfs = it)) }
                    DetailSwitchRow("Synchronous nw.js / Node fs Polyfill", perf.enableNwJsPolyfill) { onUpdatePerf(perf.copy(enableNwJsPolyfill = it)) }
                    DetailSwitchRow("COOP / COEP Headers (WASM Threads)", perf.enableCoopCoep) { onUpdatePerf(perf.copy(enableCoopCoep = it)) }
                    DetailSwitchRow("Verbose Debug Logging", game.debugMode, WinPlayColors.CheatGold, onToggleDebugMode)
                }
            }
        }
        item {
            WinPlayGlassCard(accentColor = WinPlayColors.RimSubtle, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("GAME PATH", color = WinPlayColors.PlasmaCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(game.rootPath, color = WinPlayColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("ISOLATED SAVE DIRECTORY", color = WinPlayColors.NeonMint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(game.saveDirPath, color = WinPlayColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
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
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            WinPlayPlasmaButton("Add Non-Destructive Mod Layer", onAddMod, Modifier.fillMaxWidth(), Icons.Rounded.Add, PlasmaButtonStyle.PRIMARY, compact = true)
            Spacer(Modifier.height(6.dp))
            Text("Mods overlay base files in memory at runtime (top priority wins) without mutating your base game.", color = WinPlayColors.TextSecondary, fontSize = 11.5.sp)
        }
        itemsIndexed(mods, key = { _, m -> m.id }) { idx, mod ->
            WinPlayGlassCard(accentColor = WinPlayColors.HyperViolet, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("#${idx + 1} • ${mod.name}", color = Color.White, fontWeight = FontWeight.Bold)
                        Text(mod.modDirPath, color = WinPlayColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, maxLines = 1)
                    }
                    IconButton(onClick = { onMoveMod(idx, true) }, enabled = idx > 0) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = Color.White)
                    }
                    IconButton(onClick = { onMoveMod(idx, false) }, enabled = idx < mods.lastIndex) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = Color.White)
                    }
                    WinPlayToggle(checked = mod.enabled, onCheckedChange = { onToggleMod(mod.id, it) }, activeColor = WinPlayColors.HyperViolet)
                    IconButton(onClick = { onDeleteMod(mod.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = WinPlayColors.CrimsonRose)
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
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                WinPlayPlasmaButton("Backup ZIP", onCreateSnapshot, Modifier.weight(1f), Icons.Rounded.Backup, PlasmaButtonStyle.EMERALD, compact = true)
                WinPlayPlasmaButton("Import ZIP", onImportSaveZip, Modifier.weight(1f), Icons.Rounded.UploadFile, PlasmaButtonStyle.GHOST, compact = true)
            }
        }
        items(snapshots, key = { it.id }) { snap ->
            WinPlayGlassCard(accentColor = WinPlayColors.NeonMint, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(snap.label, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("${snap.fileCount} file(s) • ${formatByteSize(snap.sizeBytes)} • ${formatTimestamp(snap.createdAtMs)}", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
                    }
                    IconButton(onClick = { onRestoreSnapshot(snap) }) {
                        Icon(Icons.Rounded.Restore, contentDescription = "Restore", tint = WinPlayColors.NeonMint)
                    }
                    IconButton(onClick = { onExportSnapshot(snap) }) {
                        Icon(Icons.Rounded.Download, contentDescription = "Export", tint = WinPlayColors.PlasmaCyan)
                    }
                    IconButton(onClick = { onDeleteSnapshot(snap) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = WinPlayColors.CrimsonRose)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailControlsTab(
    game: GameEntity,
    canLaunchInApp: Boolean,
    onOpenVisualLayoutEditor: () -> Unit,
    onOpenGamepadMapper: () -> Unit
) {
    val touch = remember(game.touchLayoutJson) { game.touchLayout() }
    val pad = remember(game.gamepadProfileJson) { game.gamepadProfile() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        WinPlayGlassCard(accentColor = WinPlayColors.PlasmaCyan, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Virtual On-Screen Touch Gamepad", color = Color.White, fontWeight = FontWeight.Bold)
                Text("${touch.controls.count { it.visible }} buttons • Opacity ${(touch.opacity * 100).toInt()}% • Auto-hide on controller: ${touch.autoHideOnGamepad}", color = WinPlayColors.TextSecondary, fontSize = 12.sp)
                WinPlayPlasmaButton(
                    text = if (canLaunchInApp) "Open Visual Drag-and-Drop Editor" else "Install Runtime Pack to Preview Layout",
                    onClick = onOpenVisualLayoutEditor,
                    icon = Icons.Rounded.Edit,
                    style = PlasmaButtonStyle.PRIMARY,
                    enabled = canLaunchInApp,
                    compact = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        WinPlayGlassCard(accentColor = WinPlayColors.HyperViolet, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Physical Bluetooth / USB Controller", color = Color.White, fontWeight = FontWeight.Bold)
                Text("${pad.profileName} • ${pad.bindings.size} mapped buttons • Deadzone ${(pad.analogDeadzone * 100).toInt()}%", color = WinPlayColors.TextSecondary, fontSize = 12.sp)
                WinPlayPlasmaButton("Remap Physical Gamepad", onOpenGamepadMapper, Modifier.fillMaxWidth(), Icons.Rounded.Gamepad, PlasmaButtonStyle.GHOST, compact = true)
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
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (logs.isNotEmpty()) {
            item {
                WinPlayPlasmaButton("Clear Crash Logs", onClear, Modifier.fillMaxWidth(), Icons.Rounded.Delete, PlasmaButtonStyle.DANGER, compact = true)
            }
        }
        if (logs.isEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.BugReport, contentDescription = null, tint = WinPlayColors.NeonMint)
                    Text("Zero crashes recorded for this game.", color = WinPlayColors.TextSecondary)
                }
            }
        }
        items(logs, key = { it.id }) { log ->
            WinPlayGlassCard(accentColor = WinPlayColors.CrimsonRose, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.summary, color = WinPlayColors.CrimsonRose, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(formatTimestamp(log.createdAtMs), color = WinPlayColors.TextMuted, fontSize = 10.5.sp)
                        }
                        IconButton(onClick = { onCopy(log) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = WinPlayColors.PlasmaCyan)
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF04070E)).padding(10.dp)) {
                        Text(log.traceback, color = Color(0xFFE2E8F0), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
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
    accent: Color = WinPlayColors.PlasmaCyan,
    onChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(end = 8.dp))
        WinPlayToggle(checked = checked, onCheckedChange = onChange, activeColor = accent)
    }
}
