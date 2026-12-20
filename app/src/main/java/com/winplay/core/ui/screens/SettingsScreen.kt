package com.winplay.core.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winplay.core.BuildConfig
import com.winplay.core.audit.SelfHealEvent
import com.winplay.core.data.prefs.WinPlayAppSettings
import com.winplay.core.plugin.WindowsContainerApp
import com.winplay.core.runtime.ConnectedControllerInfo
import com.winplay.core.scanner.EngineType
import com.winplay.core.scanner.ExecutionBackend
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.WinPlayAnimatedProgressBar
import com.winplay.core.ui.components.WinPlayFilterPill
import com.winplay.core.ui.components.WinPlayGroupDivider
import com.winplay.core.ui.components.WinPlayGroupedCard
import com.winplay.core.ui.components.WinPlayIcons
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlaySectionHeader
import com.winplay.core.ui.components.WinPlaySegmentedBar
import com.winplay.core.ui.components.WinPlayToggle
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatByteSize

/**
 * Redesigned Pure Black AMOLED Settings & Autonomous AI Self-Healer Hub (WinPlay v3.0).
 * Every single setting row features a bespoke WinPlayIcons badge, clean spacing, and zero overlap.
 */
@Composable
fun SettingsScreen(
    settings: WinPlayAppSettings,
    hasAllFilesAccess: Boolean,
    auditRunning: Boolean,
    cacheSizeBytes: Long,
    selfHealEvents: List<SelfHealEvent>,
    connectedControllers: List<ConnectedControllerInfo>,
    windowsContainers: List<WindowsContainerApp>,
    onRunSelfHealAndAudit: () -> Unit,
    onExportDiagnosticBundle: () -> Unit,
    onClearPackCache: () -> Unit,
    onPickCloudSyncFolder: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onDynamicMaterialYouChange: (Boolean) -> Unit,
    onAmbientAnimationsChange: (Boolean) -> Unit,
    onAutoSelfHealChange: (Boolean) -> Unit,
    onDefaultFpsHudChange: (Boolean) -> Unit,
    onShowExtendedTelemetryChange: (Boolean) -> Unit,
    onDefaultFpsCapChange: (Int) -> Unit,
    onBatterySaverGlobalChange: (Boolean) -> Unit,
    onGamepadUiNavChange: (Boolean) -> Unit,
    onAutoBackupChange: (Boolean) -> Unit,
    onPreferExternalFlashChange: (Boolean) -> Unit,
    onSaveHubUrl: (String) -> Unit
) {
    val ctx = LocalContext.current
    var sectionTab by remember { mutableIntStateOf(0) }
    var hubUrlDraft by remember(settings.pluginHubManifestUrl) {
        mutableStateOf(settings.pluginHubManifestUrl)
    }

    val memInfo = remember {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    }
    val freeStorageBytes = remember {
        runCatching { StatFs(Environment.getDataDirectory().path).availableBytes }.getOrDefault(0L)
    }
    val ramUsedFraction = remember(memInfo) {
        if (memInfo.totalMem > 0L) 1f - (memInfo.availMem.toFloat() / memInfo.totalMem.toFloat()) else 0.5f
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            WinPlaySectionHeader(
                eyebrow = "WinPlay v${BuildConfig.VERSION_NAME} • ${selfHealEvents.size} AI heal(s)",
                title = "Settings"
            )
        }

        item {
            WinPlaySegmentedBar(
                options = listOf("General", "AI & Audit", "System"),
                selectedIndex = sectionTab,
                onSelect = { sectionTab = it }
            )
        }

        when (sectionTab) {
            0 -> {
                item {
                    WinPlayGroupedCard(title = "Storage, Cache & Cloud Sync") {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (hasAllFilesAccess) "All Files Access granted — Instant Progressive .rpa streaming active."
                                else "Grant All Files Access for 1–2s Ren'Py progressive loading.",
                                color = if (hasAllFilesAccess) WinPlayColors.StatusGreen else WinPlayColors.StatusGold,
                                fontSize = 12.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                WinPlayPlasmaButton(
                                    text = if (hasAllFilesAccess) "Storage Perm" else "Grant Storage",
                                    onClick = onRequestAllFilesAccess,
                                    icon = Icons.Rounded.Security,
                                    style = if (hasAllFilesAccess) PlasmaButtonStyle.GHOST else PlasmaButtonStyle.GOLD,
                                    compact = true,
                                    modifier = Modifier.weight(1f)
                                )
                                WinPlayPlasmaButton(
                                    text = "Prune ${formatByteSize(cacheSizeBytes)}",
                                    onClick = onClearPackCache,
                                    icon = WinPlayIcons.CacheSweep,
                                    style = PlasmaButtonStyle.GHOST,
                                    compact = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            WinPlayPlasmaButton(
                                text = if (settings.cloudSyncFolderUri.isNotBlank()) "Change Cloud / Syncthing Folder" else "Link Cloud / Syncthing Sync Folder",
                                onClick = onPickCloudSyncFolder,
                                icon = WinPlayIcons.CloudSync,
                                style = PlasmaButtonStyle.GHOST,
                                compact = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item {
                    WinPlayGroupedCard(title = "Appearance, Performance & Intelligence") {
                        SculptedSettingRow(WinPlayIcons.AiShield, "WinPlay Autonomous AI Self-Healer", "Auto-fix OOM, 404s, 120Hz speed & missing covers", WinPlayColors.StatusGreen, settings.autoSelfHeal, onAutoSelfHealChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.ConsoleHome, "Pure Black AMOLED Theme", "Pixel-off OLED canvas across all screens", Color.White, settings.darkTheme, onDarkThemeChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.SystemDial, "Dynamic Material You Accents", "Blend system wallpaper highlights", WinPlayColors.AccentBlue, settings.dynamicMaterialYou, onDynamicMaterialYouChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.TurboGauge, "Fluid UI Motion Transitions", "Spring animations on dock, cards & switches", WinPlayColors.AccentViolet, settings.ambientAnimations, onAmbientAnimationsChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.TelemetryPulse, "Dedicated Top-Center FPS Pill", "Zero-overlap top-center frame readout", WinPlayColors.StatusGreen, settings.defaultShowFpsHud, onDefaultFpsHudChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.MemoryRadar, "Extended RAM & Thermal Telemetry", "Add live RAM MB & °C to top-center pill", WinPlayColors.AccentBlue, settings.showExtendedTelemetry, onShowExtendedTelemetryChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.BatteryLeaf, "Global Battery Saver Mode", "30 FPS cap + AMOLED night dim layer", WinPlayColors.StatusGold, settings.batterySaverGlobal, onBatterySaverGlobalChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.ConsoleHome, "Gamepad UI Navigation", "Navigate tabs with L1 / R1 on controller", Color.White, settings.gamepadUiNavigation, onGamepadUiNavChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.SaveVault, "Auto-Backup Saves Before Launch", "Snapshot Save Vault ZIP before playing", WinPlayColors.StatusGreen, settings.autoBackupSavesOnLaunch, onAutoBackupChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.EngineHub, "Prefer External Flash APK", "Use third-party Flash app if installed", WinPlayColors.TextSecondary, settings.preferExternalFlashPlugin, onPreferExternalFlashChange)
                        WinPlayGroupDivider()
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Default Frame Pacing Cap (Fixes 120Hz Double-Speed)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(30 to "30 FPS", 60 to "60 FPS", 0 to "Unlocked").forEach { (cap, lbl) ->
                                    WinPlayFilterPill(lbl, settings.defaultFpsCap == cap, { onDefaultFpsCapChange(cap) })
                                }
                            }
                        }
                    }
                }

                item {
                    WinPlayGroupedCard(title = "Plugin Hub Source") {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = hubUrlDraft,
                                onValueChange = { hubUrlDraft = it },
                                label = { Text("Catalog JSON URL", fontSize = 11.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = WinPlayColors.HairlineStrong,
                                    unfocusedBorderColor = WinPlayColors.HairlineBorder,
                                    focusedContainerColor = WinPlayColors.AmoledBlack,
                                    unfocusedContainerColor = WinPlayColors.AmoledBlack
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                WinPlayPlasmaButton("Sync Catalog", { onSaveHubUrl(hubUrlDraft) }, Modifier.weight(1f), Icons.Rounded.Refresh, PlasmaButtonStyle.PRIMARY, compact = true)
                                WinPlayPlasmaButton("Reset", {
                                    hubUrlDraft = WinPlayAppSettings.DEFAULT_HUB_URL
                                    onSaveHubUrl(WinPlayAppSettings.DEFAULT_HUB_URL)
                                }, style = PlasmaButtonStyle.GHOST, compact = true)
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    WinPlayGroupedCard(title = "Autonomous AI Self-Healer & Auditor") {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "WinPlay AI automatically detects & repairs medium/minor issues — OOM crashes, missing .ogg/.m4a extensions, 120Hz double-speed, missing covers, dead mods, and broken save ZIPs.",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 12.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                WinPlayPlasmaButton(
                                    text = if (auditRunning) "Healing..." else "Run AI Heal & Audit",
                                    onClick = onRunSelfHealAndAudit,
                                    icon = WinPlayIcons.AiShield,
                                    style = PlasmaButtonStyle.EMERALD,
                                    enabled = !auditRunning,
                                    compact = true,
                                    modifier = Modifier.weight(1f)
                                )
                                WinPlayPlasmaButton(
                                    text = "Export ZIP",
                                    onClick = onExportDiagnosticBundle,
                                    icon = WinPlayIcons.ExportBundle,
                                    style = PlasmaButtonStyle.GHOST,
                                    compact = true
                                )
                            }
                        }
                    }
                }

                if (selfHealEvents.isNotEmpty()) {
                    item {
                        WinPlayGroupedCard(title = "Recent AI Auto-Fix Log (${selfHealEvents.size})") {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                selfHealEvents.asReversed().take(12).forEach { ev ->
                                    Column {
                                        Text("${ev.category} • ${ev.issueDetected}", color = WinPlayColors.StatusGold, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                        Text("→ ${ev.fixApplied}", color = WinPlayColors.StatusGreen, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                item {
                    WinPlayGroupedCard(title = "Hardware Telemetry") {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "ABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"} • ${Runtime.getRuntime().availableProcessors()} Cores • Free: ${formatByteSize(freeStorageBytes)}",
                                color = WinPlayColors.TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Memory Usage", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
                                Text("${formatByteSize(memInfo.totalMem - memInfo.availMem)} / ${formatByteSize(memInfo.totalMem)}", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            }
                            WinPlayAnimatedProgressBar(progress = ramUsedFraction, accent = WinPlayColors.AccentWhite)
                        }
                    }
                }

                item {
                    WinPlayGroupedCard(title = "Controllers & Windows Containers") {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                if (connectedControllers.isEmpty()) "No Bluetooth / USB gamepads connected"
                                else "Connected: ${connectedControllers.joinToString { it.name }}",
                                color = if (connectedControllers.isEmpty()) WinPlayColors.TextSecondary else WinPlayColors.StatusGreen,
                                fontSize = 12.sp
                            )
                            Text(
                                if (windowsContainers.isEmpty()) "Windows Containers: None detected (Winlator / GameHub / Mobox)"
                                else "Ready Containers: ${windowsContainers.joinToString { it.displayName }}",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                item {
                    WinPlayGroupedCard(title = "Supported Engine Matrix") {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EngineType.entries.forEach { e ->
                                val tag = when {
                                    e == EngineType.RENPY_8 || e == EngineType.RENPY_7 -> "Instant Stream / APK"
                                    e.backend == ExecutionBackend.BUILTIN_WEBVIEW -> "Built-In Core"
                                    e.backend == ExecutionBackend.EXTERNAL_PLUGIN -> "Hub APK"
                                    else -> "Container Handoff"
                                }
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(e.displayName, color = Color.White, fontSize = 12.sp)
                                    Text(tag, color = WinPlayColors.TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SculptedSettingRow(
    icon: ImageVector,
    label: String,
    subtitle: String,
    accent: Color,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.12f))
                    .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(9.dp))
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(label, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, color = WinPlayColors.TextMuted, fontSize = 10.sp)
            }
        }
        WinPlayToggle(checked = checked, onCheckedChange = onChange, activeColor = accent)
    }
}
