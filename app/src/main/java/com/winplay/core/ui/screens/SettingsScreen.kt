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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Save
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
import com.winplay.core.data.prefs.WinPlayAppSettings
import com.winplay.core.plugin.WindowsContainerApp
import com.winplay.core.runtime.ConnectedControllerInfo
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

@Composable
fun SettingsScreen(
    settings: WinPlayAppSettings,
    hasAllFilesAccess: Boolean,
    auditRunning: Boolean,
    cacheSizeBytes: Long,
    connectedControllers: List<ConnectedControllerInfo>,
    windowsContainers: List<WindowsContainerApp>,
    onRunSystemAudit: () -> Unit,
    onRescanCovers: () -> Unit,
    onExportDiagnosticBundle: () -> Unit,
    onClearPackCache: () -> Unit,
    onPickCloudSyncFolder: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onDynamicMaterialYouChange: (Boolean) -> Unit,
    onAmbientAnimationsChange: (Boolean) -> Unit,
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
                eyebrow = "WinPlay v${BuildConfig.VERSION_NAME} • Obsidian Console",
                title = "Settings",
                accent = WinPlayColors.AccentViolet
            )
        }

        item {
            WinPlaySegmentedBar(
                options = listOf("General", "Diagnostics", "System"),
                selectedIndex = sectionTab,
                onSelect = { sectionTab = it }
            )
        }

        when (sectionTab) {
            0 -> {
                item {
                    WinPlayGroupedCard(title = "Storage, Pack Cache & Cloud Sync") {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (hasAllFilesAccess) "All Files Access granted — direct POSIX .rpa & asset streaming active."
                                else "Grant All Files Access for reliable Ren'Py & RPG Maker folder access.",
                                color = if (hasAllFilesAccess) WinPlayColors.StatusGreen else WinPlayColors.StatusGold,
                                fontSize = 12.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                WinPlayPlasmaButton(
                                    text = if (hasAllFilesAccess) "Storage OK" else "Grant Storage",
                                    onClick = onRequestAllFilesAccess,
                                    style = if (hasAllFilesAccess) PlasmaButtonStyle.GHOST else PlasmaButtonStyle.EMERALD,
                                    compact = true,
                                    modifier = Modifier.weight(1f)
                                )
                                WinPlayPlasmaButton(
                                    text = "Cloud Folder",
                                    onClick = onPickCloudSyncFolder,
                                    icon = WinPlayIcons.CloudSync,
                                    style = PlasmaButtonStyle.GHOST,
                                    compact = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            WinPlayPlasmaButton(
                                text = "Clear Ren'Py Pack Cache (${formatByteSize(cacheSizeBytes)})",
                                onClick = onClearPackCache,
                                icon = WinPlayIcons.CacheSweep,
                                style = PlasmaButtonStyle.GHOST,
                                compact = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item {
                    WinPlayGroupedCard(title = "Display, FPS & Battery") {
                        SculptedSettingRow(WinPlayIcons.TelemetryPulse, "Show FPS HUD", "Display live frame rate pill in-game", WinPlayColors.AccentCyan, settings.defaultShowFpsHud, onDefaultFpsHudChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.MemoryRadar, "Extended Telemetry", "Show RAM MB & battery temperature", WinPlayColors.AccentIndigo, settings.showExtendedTelemetry, onShowExtendedTelemetryChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.BatteryLeaf, "Global Battery Saver", "Cap 30 FPS & dim AMOLED overlay", WinPlayColors.StatusGreen, settings.batterySaverGlobal, onBatterySaverGlobalChange)
                        WinPlayGroupDivider()
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("DEFAULT FPS CAP", color = WinPlayColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(30 to "30", 60 to "60", 120 to "120", 0 to "Max").forEach { (cap, label) ->
                                    WinPlayFilterPill(label, settings.defaultFpsCap == cap, { onDefaultFpsCapChange(cap) }, WinPlayColors.AccentCyan)
                                }
                            }
                        }
                    }
                }

                item {
                    WinPlayGroupedCard(title = "Interface & Saves") {
                        SculptedSettingRow(WinPlayIcons.SystemDial, "Obsidian Dark Theme", "Deep obsidian glass console UI", WinPlayColors.AccentViolet, settings.darkTheme, onDarkThemeChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.SystemDial, "Dynamic Material You", "Use Android wallpaper color palette", WinPlayColors.AccentIndigo, settings.dynamicMaterialYou, onDynamicMaterialYouChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.ConsoleHome, "Smooth UI Transitions", "Spring animations across tabs & cards", WinPlayColors.AccentCyan, settings.ambientAnimations, onAmbientAnimationsChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.ConsoleHome, "Gamepad L1 / R1 Tab Nav", "Switch tabs using Bluetooth controller", WinPlayColors.StatusGreen, settings.gamepadUiNavigation, onGamepadUiNavChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.SaveVault, "Auto-Backup Before Launch", "Snapshot save ZIP before starting game", WinPlayColors.StatusGold, settings.autoBackupSavesOnLaunch, onAutoBackupChange)
                        WinPlayGroupDivider()
                        SculptedSettingRow(WinPlayIcons.EngineHub, "Prefer External Flash APK", "Route .swf to external plugin if installed", WinPlayColors.StatusGold, settings.preferExternalFlashPlugin, onPreferExternalFlashChange)
                    }
                }
            }

            1 -> {
                item {
                    WinPlayGroupedCard(title = "System Audit & Library Maintenance") {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Run deterministic checks on storage permissions, installed WASM packs, game folders, save ZIP headers, and WebView Chromium version.",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 12.sp
                            )
                            WinPlayPlasmaButton(
                                text = if (auditRunning) "Running System Audit..." else "Run Full System Audit",
                                onClick = onRunSystemAudit,
                                icon = Icons.Rounded.BugReport,
                                style = PlasmaButtonStyle.PRIMARY,
                                enabled = !auditRunning,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                WinPlayPlasmaButton(
                                    text = "Scan Covers",
                                    onClick = onRescanCovers,
                                    icon = Icons.Rounded.ImageSearch,
                                    style = PlasmaButtonStyle.GHOST,
                                    compact = true,
                                    modifier = Modifier.weight(1f)
                                )
                                WinPlayPlasmaButton(
                                    text = "Export Logs ZIP",
                                    onClick = onExportDiagnosticBundle,
                                    icon = WinPlayIcons.ExportBundle,
                                    style = PlasmaButtonStyle.GHOST,
                                    compact = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            2 -> {
                item {
                    WinPlayGroupedCard(title = "Device Telemetry") {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Device", color = WinPlayColors.TextSecondary, fontSize = 12.sp)
                                Text("${Build.MANUFACTURER} ${Build.MODEL}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Android / ABIs", color = WinPlayColors.TextSecondary, fontSize = 12.sp)
                                Text("Android ${Build.VERSION.RELEASE} • ${Build.SUPPORTED_ABIS.firstOrNull() ?: "ARM64"}", color = WinPlayColors.AccentCyan, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                            }
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Memory Used", color = WinPlayColors.TextSecondary, fontSize = 12.sp)
                                Text("${formatByteSize(memInfo.totalMem - memInfo.availMem)} / ${formatByteSize(memInfo.totalMem)}", color = Color.White, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                            }
                            WinPlayAnimatedProgressBar(progress = ramUsedFraction, accent = WinPlayColors.AccentCyan, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Internal Free Space", color = WinPlayColors.TextSecondary, fontSize = 12.sp)
                                Text(formatByteSize(freeStorageBytes), color = WinPlayColors.StatusGreen, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                            }
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Connected Gamepads", color = WinPlayColors.TextSecondary, fontSize = 12.sp)
                                Text("${connectedControllers.size}", color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            }
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Windows Containers", color = WinPlayColors.TextSecondary, fontSize = 12.sp)
                                Text(
                                    text = if (windowsContainers.isEmpty()) "None detected" else windowsContainers.joinToString { it.displayName },
                                    color = WinPlayColors.TextPrimary,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }

                item {
                    WinPlayGroupedCard(title = "Plugin Hub Manifest URL") {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = hubUrlDraft,
                                onValueChange = { hubUrlDraft = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = WinPlayColors.TextSecondary,
                                    focusedBorderColor = WinPlayColors.AccentCyan,
                                    unfocusedBorderColor = WinPlayColors.GlassBorderStrong
                                )
                            )
                            WinPlayPlasmaButton(
                                text = "Save & Sync Manifest",
                                onClick = { onSaveHubUrl(hubUrlDraft) },
                                icon = Icons.Rounded.Save,
                                style = PlasmaButtonStyle.PRIMARY,
                                compact = true,
                                modifier = Modifier.fillMaxWidth()
                            )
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
    title: String,
    subtitle: String,
    accent: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.16f))
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = WinPlayColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = WinPlayColors.TextSecondary, fontSize = 11.sp)
        }
        WinPlayToggle(checked = checked, onCheckedChange = onCheckedChange, activeColor = accent)
    }
}
