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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.OutlinedTextField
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
import com.winplay.core.ui.components.WinPlayGlassCard
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlaySectionHeader
import com.winplay.core.ui.components.WinPlayToggle
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatByteSize

@Composable
fun SettingsScreen(
    settings: WinPlayAppSettings,
    hasAllFilesAccess: Boolean,
    connectedControllers: List<ConnectedControllerInfo>,
    windowsContainers: List<WindowsContainerApp>,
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            WinPlaySectionHeader(
                eyebrow = "WinPlay Core v${BuildConfig.VERSION_NAME}",
                title = "System Config",
                accent = WinPlayColors.PlasmaCyan
            )
        }

        // Hardware Telemetry & Diagnostics Card
        item {
            WinPlayGlassCard(accentColor = WinPlayColors.PlasmaCyan, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("DEVICE TELEMETRY", color = WinPlayColors.PlasmaCyan, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                    Text(
                        text = "${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "ABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"} • ${Runtime.getRuntime().availableProcessors()} Cores • Free Storage: ${formatByteSize(freeStorageBytes)}",
                        color = WinPlayColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("RAM Load", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
                        Text("${formatByteSize(memInfo.totalMem - memInfo.availMem)} / ${formatByteSize(memInfo.totalMem)}", color = WinPlayColors.NeonMint, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                    WinPlayAnimatedProgressBar(progress = ramUsedFraction, accent = WinPlayColors.NeonMint)
                }
            }
        }

        // Storage & POSIX Bridge
        item {
            WinPlayGlassCard(accentColor = if (hasAllFilesAccess) WinPlayColors.NeonMint else WinPlayColors.CheatGold, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("STORAGE & POSIX BRIDGE", color = WinPlayColors.NeonMint, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                    Text(
                        text = if (hasAllFilesAccess) {
                            "All Files Access GRANTED — high-speed direct POSIX scanning & zero-copy asset streaming active."
                        } else {
                            "Grant All Files Access so WinPlay can scan large game directories instantaneously."
                        },
                        color = if (hasAllFilesAccess) WinPlayColors.NeonMint else WinPlayColors.CheatGold,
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

        // Aether Interface & Runtime Toggles
        item {
            WinPlayGlassCard(accentColor = WinPlayColors.HyperViolet, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("AETHER CONSOLE & ENGINE DEFAULTS", color = WinPlayColors.HyperViolet, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                    AetherSettingRow("Obsidian Dark Console Mode", settings.darkTheme, WinPlayColors.PlasmaCyan, onDarkThemeChange)
                    AetherSettingRow("Ambient Aurora Animations", settings.ambientAnimations, WinPlayColors.HyperViolet, onAmbientAnimationsChange)
                    AetherSettingRow("Dynamic Material You Palette", settings.dynamicMaterialYou, WinPlayColors.NeonMint, onDynamicMaterialYouChange)
                    AetherSettingRow("Default Real-Time FPS HUD", settings.defaultShowFpsHud, WinPlayColors.PlasmaCyan, onDefaultFpsHudChange)
                    AetherSettingRow("Auto-Backup Saves Before Launch", settings.autoBackupSavesOnLaunch, WinPlayColors.NeonMint, onAutoBackupChange)
                    AetherSettingRow("Prefer External Flash APK over Built-in Pack", settings.preferExternalFlashPlugin, WinPlayColors.CheatGold, onPreferExternalFlashChange)
                }
            }
        }

        // Plugin Hub Manifest Source
        item {
            WinPlayGlassCard(accentColor = WinPlayColors.PlasmaCyan, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("PLUGIN HUB MANIFEST SOURCE", color = WinPlayColors.PlasmaCyan, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                    OutlinedTextField(
                        value = hubUrlDraft,
                        onValueChange = { hubUrlDraft = it },
                        label = { Text("Direct Catalog JSON URL") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WinPlayPlasmaButton("Save & Sync", { onSaveHubUrl(hubUrlDraft) }, Modifier.weight(1f), Icons.Rounded.Refresh, PlasmaButtonStyle.PRIMARY, compact = true)
                        WinPlayPlasmaButton("Official", {
                            hubUrlDraft = WinPlayAppSettings.DEFAULT_HUB_URL
                            onSaveHubUrl(WinPlayAppSettings.DEFAULT_HUB_URL)
                        }, style = PlasmaButtonStyle.GHOST, compact = true)
                    }
                }
            }
        }

        // Controllers & Windows Containers
        item {
            WinPlayGlassCard(accentColor = WinPlayColors.NeonMint, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("HARDWARE CONTROLLERS & WINDOWS HANDOFF", color = WinPlayColors.NeonMint, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                    if (connectedControllers.isEmpty()) {
                        Text("No Bluetooth / USB gamepads connected. Connect Xbox, DualSense, Switch Pro, or HID controllers for instant plug-and-play.", color = WinPlayColors.TextSecondary, fontSize = 12.sp)
                    } else {
                        connectedControllers.forEach { c ->
                            Text("• ${c.name} (VID:0x${c.vendorId.toString(16)})", color = WinPlayColors.NeonMint, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (windowsContainers.isEmpty()) "Windows Containers: None installed (Winlator / GameHub / Mobox)"
                        else "Detected Containers: ${windowsContainers.joinToString { it.displayName }}",
                        color = WinPlayColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                }
            }
        }

        // 9-Family Engine Compatibility Matrix
        item {
            WinPlayGlassCard(accentColor = WinPlayColors.RimSubtle, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("SUPPORTED ENGINE MATRIX (9 FAMILIES)", color = WinPlayColors.PlasmaCyan, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                    EngineType.entries.forEach { e ->
                        val tag = when {
                            e == EngineType.RENPY_8 || e == EngineType.RENPY_7 -> "In-App Pack / APK"
                            e.backend == ExecutionBackend.BUILTIN_WEBVIEW -> "Built-In Core"
                            e.backend == ExecutionBackend.EXTERNAL_PLUGIN -> "Direct Hub APK"
                            else -> "Container Handoff"
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(e.displayName, color = Color.White, fontSize = 12.sp)
                            Text(tag, color = Color(e.accentHex), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AetherSettingRow(label: String, checked: Boolean, accent: Color, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(end = 10.dp))
        WinPlayToggle(checked = checked, onCheckedChange = onChange, activeColor = accent)
    }
}
