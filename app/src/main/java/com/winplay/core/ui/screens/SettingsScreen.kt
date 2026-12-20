package com.winplay.core.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winplay.core.BuildConfig
import com.winplay.core.data.prefs.WinPlayAppSettings
import com.winplay.core.plugin.WindowsContainerApp
import com.winplay.core.runtime.ConnectedControllerInfo
import com.winplay.core.scanner.EngineType
import com.winplay.core.scanner.ExecutionBackend
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.WinPlayAnimatedProgressBar
import com.winplay.core.ui.components.WinPlayGroupDivider
import com.winplay.core.ui.components.WinPlayGroupedCard
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlaySectionHeader
import com.winplay.core.ui.components.WinPlayToggle
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatByteSize

@Composable
fun SettingsScreen(
    settings: WinPlayAppSettings,
    hasAllFilesAccess: Boolean,
    auditRunning: Boolean,
    connectedControllers: List<ConnectedControllerInfo>,
    windowsContainers: List<WindowsContainerApp>,
    onRunBugAudit: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onDynamicMaterialYouChange: (Boolean) -> Unit,
    onAmbientAnimationsChange: (Boolean) -> Unit,
    onDefaultFpsHudChange: (Boolean) -> Unit,
    onAutoBackupChange: (Boolean) -> Unit,
    onPreferExternalFlashChange: (Boolean) -> Unit,
    onSaveHubUrl: (String) -> Unit
) {
    val ctx = LocalContext.current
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            WinPlaySectionHeader(
                eyebrow = "WinPlay v${BuildConfig.VERSION_NAME} • Pure AMOLED",
                title = "Settings"
            )
        }

        // Built-In System & Game Bug Auditor
        item {
            WinPlayGroupedCard(title = "Diagnostics & Bug Auditor") {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Scan permissions, Ren'Py/RPG Maker folder integrity, downloaded runtimes, WebView WASM support, mods, save ZIPs, and crash logs to detect bugs with 1-tap fixes.",
                        color = WinPlayColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                    WinPlayPlasmaButton(
                        text = if (auditRunning) "Running Bug Audit..." else "Run Full Bug Audit",
                        onClick = onRunBugAudit,
                        icon = Icons.Rounded.BugReport,
                        style = PlasmaButtonStyle.PRIMARY,
                        enabled = !auditRunning,
                        compact = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Storage & POSIX Permission
        item {
            WinPlayGroupedCard(title = "Storage & Permissions") {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (hasAllFilesAccess) "All Files Access granted — direct POSIX scanning active."
                        else "All Files Access not granted — required for fast Ren'Py & RPG Maker folder access.",
                        color = if (hasAllFilesAccess) WinPlayColors.StatusGreen else WinPlayColors.StatusGold,
                        fontSize = 12.sp
                    )
                    WinPlayPlasmaButton(
                        text = if (hasAllFilesAccess) "Manage Storage Access" else "Grant All Files Access",
                        onClick = onRequestAllFilesAccess,
                        icon = Icons.Rounded.Security,
                        style = if (hasAllFilesAccess) PlasmaButtonStyle.GHOST else PlasmaButtonStyle.GOLD,
                        compact = true
                    )
                }
            }
        }

        // Connected Interface & Engine Toggles
        item {
            WinPlayGroupedCard(title = "Interface & Runtime") {
                AmoledSettingRow("Pure Black AMOLED Theme", settings.darkTheme, onDarkThemeChange)
                WinPlayGroupDivider()
                AmoledSettingRow("Dynamic Material You Accents", settings.dynamicMaterialYou, onDynamicMaterialYouChange)
                WinPlayGroupDivider()
                AmoledSettingRow("Smooth UI Motion Transitions", settings.ambientAnimations, onAmbientAnimationsChange)
                WinPlayGroupDivider()
                AmoledSettingRow("Show Minimal FPS Counter In-Game", settings.defaultShowFpsHud, onDefaultFpsHudChange)
                WinPlayGroupDivider()
                AmoledSettingRow("Auto-Backup Saves Before Launch", settings.autoBackupSavesOnLaunch, onAutoBackupChange)
                WinPlayGroupDivider()
                AmoledSettingRow("Prefer External Flash APK over Built-in Pack", settings.preferExternalFlashPlugin, onPreferExternalFlashChange)
            }
        }

        // Device Hardware Telemetry
        item {
            WinPlayGroupedCard(title = "Hardware Telemetry") {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE}", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "ABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"} • ${Runtime.getRuntime().availableProcessors()} Cores • Free: ${formatByteSize(freeStorageBytes)}",
                        color = WinPlayColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp
                    )
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Memory", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
                        Text("${formatByteSize(memInfo.totalMem - memInfo.availMem)} / ${formatByteSize(memInfo.totalMem)}", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp)
                    }
                    WinPlayAnimatedProgressBar(progress = ramUsedFraction, accent = WinPlayColors.AccentWhite)
                }
            }
        }

        // Plugin Hub Catalog URL
        item {
            WinPlayGroupedCard(title = "Plugin Hub Source") {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hubUrlDraft,
                        onValueChange = { hubUrlDraft = it },
                        label = { Text("Manifest JSON URL", fontSize = 11.sp) },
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
                        WinPlayPlasmaButton("Sync", { onSaveHubUrl(hubUrlDraft) }, Modifier.weight(1f), Icons.Rounded.Refresh, PlasmaButtonStyle.PRIMARY, compact = true)
                        WinPlayPlasmaButton("Reset", {
                            hubUrlDraft = WinPlayAppSettings.DEFAULT_HUB_URL
                            onSaveHubUrl(WinPlayAppSettings.DEFAULT_HUB_URL)
                        }, style = PlasmaButtonStyle.GHOST, compact = true)
                    }
                }
            }
        }

        // Connected Gamepads & Engine Matrix
        item {
            WinPlayGroupedCard(title = "Controllers & Engines") {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (connectedControllers.isEmpty()) "Controllers: None connected (Xbox / DualSense / Switch / HID supported)"
                        else "Connected: ${connectedControllers.joinToString { it.name }}",
                        color = if (connectedControllers.isEmpty()) WinPlayColors.TextSecondary else WinPlayColors.StatusGreen,
                        fontSize = 11.5.sp
                    )
                    Text(
                        if (windowsContainers.isEmpty()) "Windows Containers: None detected (Winlator / GameHub / Mobox)"
                        else "Windows Containers: ${windowsContainers.joinToString { it.displayName }}",
                        color = WinPlayColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    EngineType.entries.forEach { e ->
                        val tag = when {
                            e == EngineType.RENPY_8 || e == EngineType.RENPY_7 -> "In-App Pack / APK"
                            e.backend == ExecutionBackend.BUILTIN_WEBVIEW -> "Built-In"
                            e.backend == ExecutionBackend.EXTERNAL_PLUGIN -> "Hub APK"
                            else -> "Handoff"
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(e.displayName, color = Color.White, fontSize = 11.5.sp)
                            Text(tag, color = WinPlayColors.TextSecondary, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AmoledSettingRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 10.dp)
    ) {
        Text(label, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(end = 10.dp))
        WinPlayToggle(checked = checked, onCheckedChange = onChange)
    }
}
