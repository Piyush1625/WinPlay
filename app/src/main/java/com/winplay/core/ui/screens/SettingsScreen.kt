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
import androidx.compose.runtime.mutableIntStateOf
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
import com.winplay.core.ui.components.WinPlaySegmentedBar
import com.winplay.core.ui.components.WinPlayToggle
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatByteSize

/**
 * Cleanly Separated 3-Section Settings Hub (`General` | `Audit` | `System`).
 * Zero long cluttered scroll walls — every control sits in its own focused pure AMOLED space.
 */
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
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            WinPlaySectionHeader(
                eyebrow = "WinPlay v${BuildConfig.VERSION_NAME}",
                title = "Settings"
            )
        }

        item {
            WinPlaySegmentedBar(
                options = listOf("General", "Bug Audit", "System"),
                selectedIndex = sectionTab,
                onSelect = { sectionTab = it }
            )
        }

        when (sectionTab) {
            0 -> {
                item {
                    WinPlayGroupedCard(title = "Storage & Permissions") {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (hasAllFilesAccess) "All Files Access granted — direct high-speed folder access active."
                                else "Grant All Files Access for direct Ren'Py & RPG Maker scanning.",
                                color = if (hasAllFilesAccess) WinPlayColors.StatusGreen else WinPlayColors.StatusGold,
                                fontSize = 12.sp
                            )
                            WinPlayPlasmaButton(
                                text = if (hasAllFilesAccess) "Manage Permission" else "Grant All Files Access",
                                onClick = onRequestAllFilesAccess,
                                icon = Icons.Rounded.Security,
                                style = if (hasAllFilesAccess) PlasmaButtonStyle.GHOST else PlasmaButtonStyle.GOLD,
                                compact = true
                            )
                        }
                    }
                }

                item {
                    WinPlayGroupedCard(title = "Appearance & Runtime") {
                        SeparatedSettingRow("Pure Black AMOLED Theme", settings.darkTheme, onDarkThemeChange)
                        WinPlayGroupDivider()
                        SeparatedSettingRow("Dynamic Material You Accents", settings.dynamicMaterialYou, onDynamicMaterialYouChange)
                        WinPlayGroupDivider()
                        SeparatedSettingRow("Smooth UI Motion Transitions", settings.ambientAnimations, onAmbientAnimationsChange)
                        WinPlayGroupDivider()
                        SeparatedSettingRow("Minimal FPS Counter In-Game", settings.defaultShowFpsHud, onDefaultFpsHudChange)
                        WinPlayGroupDivider()
                        SeparatedSettingRow("Auto-Backup Saves Before Launch", settings.autoBackupSavesOnLaunch, onAutoBackupChange)
                        WinPlayGroupDivider()
                        SeparatedSettingRow("Prefer External Flash APK", settings.preferExternalFlashPlugin, onPreferExternalFlashChange)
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
                    WinPlayGroupedCard(title = "Automated Bug Auditor") {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "Inspects 10 critical areas to detect hidden bugs and provide 1-tap fixes:",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "• Android 11+ Scoped Storage & SAF URI grants\n" +
                                    "• Ren'Py game/ files & installed WebAssembly binaries\n" +
                                    "• RPG Maker MV/MZ entry scripts & save writability\n" +
                                    "• Embedded Ktor loopback server socket\n" +
                                    "• Android WebView Chromium WASM/WebGL2 version\n" +
                                    "• Missing mod layers, corrupted save ZIPs & crash logs",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 11.5.sp,
                                lineHeight = 18.sp
                            )
                            WinPlayPlasmaButton(
                                text = if (auditRunning) "Scanning..." else "Run Full Bug Audit",
                                onClick = onRunBugAudit,
                                icon = Icons.Rounded.BugReport,
                                style = PlasmaButtonStyle.PRIMARY,
                                enabled = !auditRunning,
                                modifier = Modifier.fillMaxWidth()
                            )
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
                                    e == EngineType.RENPY_8 || e == EngineType.RENPY_7 -> "In-App Pack / APK"
                                    e.backend == ExecutionBackend.BUILTIN_WEBVIEW -> "Built-In"
                                    e.backend == ExecutionBackend.EXTERNAL_PLUGIN -> "Hub APK"
                                    else -> "Handoff"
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
private fun SeparatedSettingRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(end = 10.dp))
        WinPlayToggle(checked = checked, onCheckedChange = onChange)
    }
}
