package com.winplay.core.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import com.winplay.core.audit.PreFlightReport
import com.winplay.core.audit.PreFlightStatus
import com.winplay.core.data.db.CrashLogEntity
import com.winplay.core.data.db.GameEntity
import com.winplay.core.data.db.ModEntryEntity
import com.winplay.core.data.db.SaveSnapshotEntity
import com.winplay.core.plugin.InstalledPluginInfo
import com.winplay.core.plugin.WindowsContainerApp
import com.winplay.core.runtime.ModConflictInfo
import com.winplay.core.saves.RpgSaveSummary
import com.winplay.core.scanner.EngineType
import com.winplay.core.scanner.ExecutionBackend
import com.winplay.core.ui.components.GamepadMapperDialog
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.TouchLayoutPreviewDialog
import com.winplay.core.ui.components.WinPlayFilterPill
import com.winplay.core.ui.components.WinPlayGlassCard
import com.winplay.core.ui.components.WinPlayGroupDivider
import com.winplay.core.ui.components.WinPlayGroupedCard
import com.winplay.core.ui.components.WinPlayIcons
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
import kotlin.math.roundToInt

@Composable
fun GameDetailScreen(
    game: GameEntity,
    preFlight: PreFlightReport,
    rpgSaveFiles: List<RpgSaveSummary>,
    mods: List<ModEntryEntity>,
    modConflicts: List<ModConflictInfo>,
    snapshots: List<SaveSnapshotEntity>,
    crashLogs: List<CrashLogEntity>,
    screenshots: List<File>,
    canLaunchInApp: Boolean,
    matchingInstalledPlugin: InstalledPluginInfo?,
    matchingCatalogPlugin: WinPlayPluginCatalogEntry?,
    windowsContainers: List<WindowsContainerApp>,
    onBack: () -> Unit,
    onPlay: (openCheats: Boolean) -> Unit,
    onRunBugAudit: () -> Unit,
    onExportDiagnosticBundle: () -> Unit,
    onExportWinlatorShortcut: () -> Unit,
    onPatchRpgSaveGold: (File, Long) -> Unit,
    onUpdateCollectionTag: (String) -> Unit,
    onSetScreenshotAsCover: (String) -> Unit,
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(WinPlayColors.ObsidianCard)
                    .border(1.dp, WinPlayColors.GlassBorderStrong, RoundedCornerShape(11.dp))
                    .clickable(onClick = onBack)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text(
                text = game.title,
                color = WinPlayColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onRunBugAudit, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.BugReport, contentDescription = "System Audit", tint = WinPlayColors.AccentCyan, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { showRenameDialog = true }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = WinPlayColors.TextPrimary, modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = onPickCustomCover, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Image, contentDescription = "Cover", tint = WinPlayColors.TextPrimary, modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = onDeleteGame, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = WinPlayColors.StatusRed, modifier = Modifier.size(17.dp))
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                WinPlayGlassCard(accentColor = accent, cornerRadius = 20.dp) {
                    Column(modifier = Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(width = 86.dp, height = 114.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                    .clickable(onClick = onPickCustomCover)
                            ) {
                                val coverFile = game.coverPath?.let { File(it) }?.takeIf { it.isFile }
                                if (coverFile != null) {
                                    AsyncImage(model = coverFile, contentDescription = game.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    WinPlayProceduralCover(game.title, engine.shortBadge, accent, Modifier.fillMaxSize())
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.22f))
                                            .border(1.dp, accent.copy(alpha = 0.55f), CircleShape)
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(engine.shortBadge, color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(WinPlayColors.ObsidianElevated)
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(game.collectionTag, color = WinPlayColors.TextSecondary, fontSize = 9.5.sp)
                                    }
                                }
                                Text(game.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${game.engineVersion} • ${formatPlayTime(game.playTimeMs)} • ${game.sessionCount} session(s)",
                                    color = WinPlayColors.TextSecondary,
                                    fontSize = 11.5.sp
                                )
                                Text(
                                    text = game.rootPath,
                                    color = WinPlayColors.TextMuted,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("Playing", "Visual Novels", "RPGs", "Completed", "Backlog")) { tag ->
                                WinPlayFilterPill(tag, game.collectionTag.equals(tag, true), { onUpdateCollectionTag(tag) }, accent)
                            }
                        }

                        if (canLaunchInApp || matchingInstalledPlugin != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                WinPlayPlasmaButton(
                                    text = if (canLaunchInApp) "Play Game" else "Launch via ${matchingInstalledPlugin?.displayName}",
                                    onClick = { onPlay(false) },
                                    icon = Icons.Rounded.PlayArrow,
                                    style = PlasmaButtonStyle.PRIMARY,
                                    modifier = Modifier.weight(1.4f)
                                )
                                if (canLaunchInApp) {
                                    WinPlayPlasmaButton(
                                        text = "Cheats",
                                        onClick = { onPlay(true) },
                                        icon = WinPlayIcons.TrainerBolt,
                                        style = PlasmaButtonStyle.GOLD,
                                        modifier = Modifier.weight(0.85f)
                                    )
                                }
                            }
                        } else if (engine.backend == ExecutionBackend.WINDOWS_HANDOFF) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (windowsContainers.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        WinPlayPlasmaButton(
                                            text = "Open in ${windowsContainers.first().displayName}",
                                            onClick = { onLaunchWindowsContainer(windowsContainers.first().packageName) },
                                            icon = Icons.Rounded.Launch,
                                            style = PlasmaButtonStyle.PRIMARY,
                                            modifier = Modifier.weight(1f)
                                        )
                                        WinPlayPlasmaButton(
                                            text = ".desktop",
                                            onClick = onExportWinlatorShortcut,
                                            icon = Icons.Rounded.Download,
                                            style = PlasmaButtonStyle.GHOST
                                        )
                                    }
                                } else {
                                    WinPlayPlasmaButton(
                                        text = "Export Winlator .desktop Shortcut",
                                        onClick = onExportWinlatorShortcut,
                                        icon = Icons.Rounded.Download,
                                        style = PlasmaButtonStyle.GOLD,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        } else if (matchingCatalogPlugin != null) {
                            WinPlayPlasmaButton(
                                text = "Install ${matchingCatalogPlugin.displayName}",
                                onClick = { onDownloadRecommendedPlugin(matchingCatalogPlugin) },
                                icon = Icons.Rounded.Download,
                                style = PlasmaButtonStyle.EMERALD,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            WinPlayPlasmaButton(
                                text = "Open Engines Hub",
                                onClick = onOpenPluginHub,
                                icon = WinPlayIcons.EngineHub,
                                style = PlasmaButtonStyle.PRIMARY,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            item {
                val statusColor = when (preFlight.overallStatus) {
                    PreFlightStatus.READY -> WinPlayColors.StatusGreen
                    PreFlightStatus.WARNING -> WinPlayColors.StatusGold
                    PreFlightStatus.BLOCKED -> WinPlayColors.StatusRed
                }
                WinPlayGlassCard(accentColor = statusColor, cornerRadius = 16.dp) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("PRE-FLIGHT READINESS", color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                            Text(preFlight.overallStatus.name, color = statusColor, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }
                        preFlight.items.forEach { item ->
                            val itemTint = when (item.status) {
                                PreFlightStatus.READY -> WinPlayColors.StatusGreen
                                PreFlightStatus.WARNING -> WinPlayColors.StatusGold
                                PreFlightStatus.BLOCKED -> WinPlayColors.StatusRed
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                Icon(
                                    imageVector = when (item.status) {
                                        PreFlightStatus.READY -> Icons.Rounded.CheckCircle
                                        PreFlightStatus.WARNING -> Icons.Rounded.WarningAmber
                                        PreFlightStatus.BLOCKED -> Icons.Rounded.ErrorOutline
                                    },
                                    contentDescription = null,
                                    tint = itemTint,
                                    modifier = Modifier.size(15.dp).padding(top = 1.dp)
                                )
                                Column {
                                    Text(item.title, color = WinPlayColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(item.detail, color = WinPlayColors.TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }

            item {
                val tabs = listOf(
                    "Controls",
                    "Cheats",
                    "Engine",
                    "Mods (${mods.size})",
                    "Saves (${snapshots.size})",
                    "Shots (${screenshots.size})",
                    "Logs (${crashLogs.size})"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    itemsIndexed(tabs) { idx, title ->
                        WinPlayFilterPill(title, selectedTab == idx, { selectedTab = idx }, accent)
                    }
                }
            }

            item {
                when (selectedTab) {
                    0 -> DetailControlsTab(
                        touchLayout = game.touchLayout(),
                        canLaunchInApp = canLaunchInApp,
                        onOpenVisualEditor = onOpenVisualLayoutEditor,
                        onOpenPreview = { showTouchPreviewEditor = true },
                        onOpenGamepadMapper = { showGamepadDialog = true },
                        onApplyPreset = onSaveTouchLayout
                    )
                    1 -> DetailCheatsTab(cheat = cheat, onUpdate = onUpdateCheatProfile)
                    2 -> DetailPerfTab(
                        engine = engine,
                        perf = perf,
                        debugMode = game.debugMode,
                        onUpdatePerf = onUpdatePerfProfile,
                        onToggleDebug = onToggleDebugMode,
                        onExportDiagnostics = onExportDiagnosticBundle
                    )
                    3 -> DetailModsTab(
                        mods = mods,
                        conflicts = modConflicts,
                        onAddMod = onAddMod,
                        onToggleMod = onToggleMod,
                        onMoveMod = onMoveMod,
                        onDeleteMod = onDeleteMod
                    )
                    4 -> DetailSavesTab(
                        snapshots = snapshots,
                        rpgSaveFiles = rpgSaveFiles,
                        onPatchRpgSaveGold = onPatchRpgSaveGold,
                        onCreateSnapshot = onCreateSnapshot,
                        onRestoreSnapshot = onRestoreSnapshot,
                        onExportSnapshot = onExportSnapshot,
                        onImportSaveZip = onImportSaveZip,
                        onDeleteSnapshot = onDeleteSnapshot
                    )
                    5 -> DetailScreenshotsTab(screenshots = screenshots, onSetAsCover = onSetScreenshotAsCover)
                    6 -> DetailCrashesTab(
                        crashLogs = crashLogs,
                        onClear = onClearCrashLogs,
                        onCopy = { txt ->
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("WinPlay Crash Log", txt))
                            Toast.makeText(ctx, "Copied crash traceback", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    if (showGamepadDialog) {
        GamepadMapperDialog(
            initialProfile = game.gamepadProfile(),
            onDismiss = { showGamepadDialog = false },
            onSave = { onSaveGamepadProfile(it); showGamepadDialog = false }
        )
    }

    if (showTouchPreviewEditor) {
        TouchLayoutPreviewDialog(
            initialLayout = game.touchLayout(),
            onDismiss = { showTouchPreviewEditor = false },
            onSave = { onSaveTouchLayout(it); showTouchPreviewEditor = false }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = WinPlayColors.ObsidianElevated,
            title = { Text("Rename Game Title", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = WinPlayColors.AccentCyan,
                        unfocusedBorderColor = WinPlayColors.GlassBorderStrong
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = { onRenameTitle(renameDraft); showRenameDialog = false }) {
                    Text("Save", color = WinPlayColors.AccentCyan, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel", color = WinPlayColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun DetailControlsTab(
    touchLayout: WinPlayTouchLayout,
    canLaunchInApp: Boolean,
    onOpenVisualEditor: () -> Unit,
    onOpenPreview: () -> Unit,
    onOpenGamepadMapper: () -> Unit,
    onApplyPreset: (WinPlayTouchLayout) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WinPlayGroupedCard(title = "Touch & Controller Controls") {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canLaunchInApp) {
                        WinPlayPlasmaButton("Live Touch Editor", onOpenVisualEditor, Modifier.weight(1f), Icons.Rounded.TouchApp, PlasmaButtonStyle.PRIMARY, compact = true)
                    }
                    WinPlayPlasmaButton("Layout Preview", onOpenPreview, Modifier.weight(1f), Icons.Rounded.Edit, PlasmaButtonStyle.GHOST, compact = true)
                }
                WinPlayPlasmaButton("Physical Gamepad Button Map", onOpenGamepadMapper, Modifier.fillMaxWidth(), Icons.Rounded.Gamepad, PlasmaButtonStyle.GHOST, compact = true)
                Text("QUICK PRESETS", color = WinPlayColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { WinPlayFilterPill("Standard RPG", false, { onApplyPreset(WinPlayTouchLayout.defaultLayout()) }, WinPlayColors.AccentCyan) }
                    item { WinPlayFilterPill("Visual Novel", false, { onApplyPreset(WinPlayTouchLayout.visualNovelMinimal()) }, WinPlayColors.AccentViolet) }
                    item { WinPlayFilterPill("Compact Thumb", false, { onApplyPreset(WinPlayTouchLayout.compactThumb()) }, WinPlayColors.StatusGreen) }
                    item { WinPlayFilterPill("Hidden Touch", !touchLayout.enabled, { onApplyPreset(WinPlayTouchLayout.hiddenTouchOnly()) }, WinPlayColors.StatusGold) }
                }
            }
        }
    }
}

@Composable
private fun DetailCheatsTab(cheat: WinPlayCheatProfile, onUpdate: (WinPlayCheatProfile) -> Unit) {
    WinPlayGroupedCard(title = "Per-Game Trainer Overrides") {
        DetailSwitchRow("Enable Trainer Master Switch", cheat.masterEnabled, WinPlayColors.StatusGold) { onUpdate(cheat.copy(masterEnabled = it)) }
        WinPlayGroupDivider()
        DetailSwitchRow("Unlimited Life / God Mode", cheat.unlimitedLife, WinPlayColors.StatusGreen) { onUpdate(cheat.copy(masterEnabled = true, unlimitedLife = it)) }
        WinPlayGroupDivider()
        DetailSwitchRow("Unlimited Gold & Money", cheat.unlimitedGold, WinPlayColors.StatusGold) { onUpdate(cheat.copy(masterEnabled = true, unlimitedGold = it)) }
        WinPlayGroupDivider()
        DetailSwitchRow("Walk Through Walls", cheat.walkThroughWalls, WinPlayColors.AccentCyan) { onUpdate(cheat.copy(masterEnabled = true, walkThroughWalls = it)) }
        WinPlayGroupDivider()
        DetailSwitchRow("Ren'Py Dev Console & Rollback", cheat.renpyDevConsole, WinPlayColors.AccentViolet) {
            onUpdate(cheat.copy(masterEnabled = true, renpyDevConsole = it, renpyForceRollback = it))
        }
        WinPlayGroupDivider()
        DetailSwitchRow("Auto-Backup Save Before Cheats", cheat.autoBackupBeforeInject, WinPlayColors.AccentIndigo) { onUpdate(cheat.copy(autoBackupBeforeInject = it)) }
    }
}

@Composable
private fun DetailPerfTab(
    engine: EngineType,
    perf: WinPlayPerformanceProfile,
    debugMode: Boolean,
    onUpdatePerf: (WinPlayPerformanceProfile) -> Unit,
    onToggleDebug: (Boolean) -> Unit,
    onExportDiagnostics: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WinPlayGroupedCard(title = "Engine & Graphics Profile") {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ORIENTATION", color = WinPlayColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LANDSCAPE", "PORTRAIT", "AUTO").forEach { mode ->
                        WinPlayFilterPill(mode, perf.orientationMode == mode, { onUpdatePerf(perf.copy(orientationMode = mode)) }, WinPlayColors.AccentIndigo)
                    }
                }
                Text("FRAME RATE CAP", color = WinPlayColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30 to "30 FPS", 60 to "60 FPS", 120 to "120 FPS", 0 to "Uncapped").forEach { (cap, label) ->
                        WinPlayFilterPill(label, perf.targetFpsCap == cap, { onUpdatePerf(perf.copy(targetFpsCap = cap)) }, WinPlayColors.AccentCyan)
                    }
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Render Resolution Scale", color = Color.White, fontSize = 12.sp)
                    Text("${(perf.resolutionScale * 100).roundToInt()}%", color = WinPlayColors.AccentCyan, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
                Slider(
                    value = perf.resolutionScale,
                    onValueChange = { onUpdatePerf(perf.copy(resolutionScale = it.coerceIn(0.5f, 1.0f))) },
                    valueRange = 0.5f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = WinPlayColors.AccentCyan, activeTrackColor = WinPlayColors.AccentIndigo)
                )
            }
            WinPlayGroupDivider()
            DetailSwitchRow("Ren'Py Progressive .rpa Streaming", perf.renpyProgressiveStreaming, WinPlayColors.AccentCyan) {
                onUpdatePerf(perf.copy(renpyProgressiveStreaming = it))
            }
            if (engine == EngineType.RENPY_8 || engine == EngineType.RENPY_7) {
                WinPlayGroupDivider()
                DetailSwitchRow("Bundle Game's Own renpy/ Dir (Legacy)", perf.bundleGameRenPyRuntime, WinPlayColors.StatusGold) {
                    onUpdatePerf(perf.copy(bundleGameRenPyRuntime = it))
                }
            }
            WinPlayGroupDivider()
            DetailSwitchRow("Opt-In Extension Fallback (.ogg <-> .m4a)", perf.enableAssetExtensionFallback, WinPlayColors.StatusGold) {
                onUpdatePerf(perf.copy(enableAssetExtensionFallback = it))
            }
            WinPlayGroupDivider()
            DetailSwitchRow("Case-Insensitive VFS", perf.enableCaseInsensitiveVfs, WinPlayColors.StatusGreen) {
                onUpdatePerf(perf.copy(enableCaseInsensitiveVfs = it))
            }
            WinPlayGroupDivider()
            DetailSwitchRow("Extended RAM & Temp HUD", perf.showExtendedTelemetry, WinPlayColors.AccentIndigo) {
                onUpdatePerf(perf.copy(showExtendedTelemetry = it))
            }
            WinPlayGroupDivider()
            DetailSwitchRow("Verbose Debug Logging", debugMode, WinPlayColors.AccentViolet, onToggleDebug)
        }

        WinPlayPlasmaButton(
            text = "Export Diagnostic Bundle (.zip)",
            onClick = onExportDiagnostics,
            icon = WinPlayIcons.ExportBundle,
            style = PlasmaButtonStyle.GHOST,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DetailModsTab(
    mods: List<ModEntryEntity>,
    conflicts: List<ModConflictInfo>,
    onAddMod: () -> Unit,
    onToggleMod: (String, Boolean) -> Unit,
    onMoveMod: (Int, Boolean) -> Unit,
    onDeleteMod: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        WinPlayPlasmaButton("Add Non-Destructive Mod Folder", onAddMod, Modifier.fillMaxWidth(), Icons.Rounded.Add, PlasmaButtonStyle.PRIMARY)
        if (conflicts.isNotEmpty()) {
            WinPlayGlassCard(accentColor = WinPlayColors.StatusGold, cornerRadius = 14.dp) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${conflicts.size} Mod Override(s) Detected", color = WinPlayColors.StatusGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    conflicts.take(4).forEach { c ->
                        Text("${c.relativePath} -> ${c.winningModName} wins", color = WinPlayColors.TextSecondary, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
        if (mods.isEmpty()) {
            WinPlayGlassCard {
                Text("No mod layers attached. Mods overlay files cleanly without touching your original game folder.", color = WinPlayColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
            }
        } else {
            mods.forEachIndexed { idx, mod ->
                WinPlayGlassCard(accentColor = if (mod.enabled) WinPlayColors.AccentCyan else WinPlayColors.HairlineBorder, cornerRadius = 14.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("#${idx + 1} ${mod.name}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(mod.modDirPath, color = WinPlayColors.TextMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onMoveMod(idx, true) }, enabled = idx > 0, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ArrowUpward, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onMoveMod(idx, false) }, enabled = idx < mods.lastIndex, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ArrowDownward, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        WinPlayToggle(checked = mod.enabled, onCheckedChange = { onToggleMod(mod.id, it) })
                        IconButton(onClick = { onDeleteMod(mod.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Delete, null, tint = WinPlayColors.StatusRed, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailSavesTab(
    snapshots: List<SaveSnapshotEntity>,
    rpgSaveFiles: List<RpgSaveSummary>,
    onPatchRpgSaveGold: (File, Long) -> Unit,
    onCreateSnapshot: () -> Unit,
    onRestoreSnapshot: (SaveSnapshotEntity) -> Unit,
    onExportSnapshot: (SaveSnapshotEntity) -> Unit,
    onImportSaveZip: () -> Unit,
    onDeleteSnapshot: (SaveSnapshotEntity) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            WinPlayPlasmaButton("Backup Save ZIP", onCreateSnapshot, Modifier.weight(1f), Icons.Rounded.Backup, PlasmaButtonStyle.EMERALD, compact = true)
            WinPlayPlasmaButton("Import ZIP", onImportSaveZip, Modifier.weight(1f), Icons.Rounded.UploadFile, PlasmaButtonStyle.GHOST, compact = true)
        }

        if (rpgSaveFiles.isNotEmpty()) {
            WinPlayGroupedCard(title = "Offline RPG Save Editor (.bak auto-saved)") {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rpgSaveFiles.forEach { save ->
                        var goldDraft by remember(save.file.absolutePath, save.gold) { mutableStateOf((save.gold ?: 999999L).toString()) }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(WinPlayColors.ObsidianVoid)
                                .border(1.dp, WinPlayColors.GlassBorderSubtle, RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(save.file.name, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                Text(
                                    text = "${save.format} • Map ${save.mapId ?: "?"}",
                                    color = WinPlayColors.AccentCyan,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = goldDraft,
                                    onValueChange = { s -> goldDraft = s.filter { it.isDigit() } },
                                    label = { Text("Gold", fontSize = 10.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = WinPlayColors.StatusGold,
                                        unfocusedTextColor = WinPlayColors.StatusGold,
                                        focusedBorderColor = WinPlayColors.StatusGold,
                                        unfocusedBorderColor = WinPlayColors.GlassBorderStrong
                                    )
                                )
                                WinPlayPlasmaButton(
                                    text = "Patch Gold",
                                    onClick = { onPatchRpgSaveGold(save.file, goldDraft.toLongOrNull() ?: 999999L) },
                                    style = PlasmaButtonStyle.GOLD,
                                    compact = true
                                )
                            }
                        }
                    }
                }
            }
        }

        if (snapshots.isEmpty()) {
            WinPlayGlassCard {
                Text("No save ZIP snapshots yet. Tap Backup Save ZIP to capture your current progress.", color = WinPlayColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
            }
        } else {
            snapshots.forEach { snap ->
                WinPlayGlassCard(cornerRadius = 14.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(snap.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("${snap.fileCount} files • ${formatByteSize(snap.sizeBytes)} • ${formatTimestamp(snap.createdAtMs)}", color = WinPlayColors.TextSecondary, fontSize = 10.5.sp)
                        }
                        IconButton(onClick = { onRestoreSnapshot(snap) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Restore, contentDescription = "Restore", tint = WinPlayColors.StatusGreen, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onExportSnapshot(snap) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Download, contentDescription = "Export", tint = WinPlayColors.AccentCyan, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeleteSnapshot(snap) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = WinPlayColors.StatusRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailScreenshotsTab(screenshots: List<File>, onSetAsCover: (String) -> Unit) {
    if (screenshots.isEmpty()) {
        WinPlayGlassCard {
            Text("No in-game screenshots yet. Capture screenshots from the in-game Console Drawer.", color = WinPlayColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            screenshots.forEach { file ->
                WinPlayGlassCard(cornerRadius = 14.dp) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AsyncImage(
                            model = file,
                            contentDescription = file.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp))
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(file.name, color = WinPlayColors.TextSecondary, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            WinPlayPlasmaButton("Use as Cover", { onSetAsCover(file.absolutePath) }, style = PlasmaButtonStyle.GHOST, compact = true)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailCrashesTab(crashLogs: List<CrashLogEntity>, onClear: () -> Unit, onCopy: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (crashLogs.isNotEmpty()) {
            WinPlayPlasmaButton("Clear Crash Logs", onClear, Modifier.fillMaxWidth(), Icons.Rounded.Delete, PlasmaButtonStyle.DANGER, compact = true)
        }
        if (crashLogs.isEmpty()) {
            WinPlayGlassCard {
                Text("No crash tracebacks recorded for this game.", color = WinPlayColors.StatusGreen, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
            }
        } else {
            crashLogs.forEach { log ->
                WinPlayGlassCard(accentColor = WinPlayColors.StatusRed, cornerRadius = 14.dp) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(formatTimestamp(log.createdAtMs), color = WinPlayColors.StatusRed, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { onCopy("${log.summary}\n${log.traceback}") }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                        }
                        Text(log.summary, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(log.traceback.take(500), color = WinPlayColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailSwitchRow(label: String, checked: Boolean, accent: Color = WinPlayColors.AccentCyan, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Text(label, color = WinPlayColors.TextPrimary, fontSize = 12.5.sp, modifier = Modifier.weight(1f).padding(end = 10.dp))
        WinPlayToggle(checked = checked, onCheckedChange = onChange, activeColor = accent)
    }
}
