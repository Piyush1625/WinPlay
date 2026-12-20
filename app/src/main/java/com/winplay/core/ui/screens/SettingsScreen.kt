package com.winplay.core.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.winplay.core.ui.theme.WinPlayColors

@Composable
fun SettingsScreen(
    settings: WinPlayAppSettings,
    hasAllFilesAccess: Boolean,
    connectedControllers: List<ConnectedControllerInfo>,
    windowsContainers: List<WindowsContainerApp>,
    onRequestAllFilesAccess: () -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onDynamicMaterialYouChange: (Boolean) -> Unit,
    onDefaultFpsHudChange: (Boolean) -> Unit,
    onAutoBackupChange: (Boolean) -> Unit,
    onPreferExternalFlashChange: (Boolean) -> Unit,
    onSaveHubUrl: (String) -> Unit
) {
    var hubUrlDraft by remember(settings.pluginHubManifestUrl) {
        mutableStateOf(settings.pluginHubManifestUrl)
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "Settings & System",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "WinPlay Core v${BuildConfig.VERSION_NAME} (Open Modular Runner)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Storage & Permissions
        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Storage & POSIX Bridge", fontWeight = FontWeight.Bold)
                    Text(
                        text = if (hasAllFilesAccess) {
                            "All Files Access GRANTED — direct high-speed POSIX scanning and zero-copy plugin paths active."
                        } else {
                            "All Files Access not yet granted — recommended for scanning RPG Maker, Ren'Py, and Godot folders."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasAllFilesAccess) WinPlayColors.EmeraldAccent else WinPlayColors.AmberWarn
                    )
                    FilledTonalButton(onClick = onRequestAllFilesAccess) {
                        Text(if (hasAllFilesAccess) "Manage Storage Permission" else "Grant All Files Access")
                    }
                }
            }
        }

        // Appearance & Runtime Defaults
        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Appearance & Gameplay", fontWeight = FontWeight.Bold)
                    SettingSwitchRow("Obsidian Dark Mode", settings.darkTheme, onDarkThemeChange)
                    SettingSwitchRow("Dynamic Material You (Android 12+)", settings.dynamicMaterialYou, onDynamicMaterialYouChange)
                    SettingSwitchRow("Default Real-Time FPS HUD", settings.defaultShowFpsHud, onDefaultFpsHudChange)
                    SettingSwitchRow("Auto-Backup Saves Before Plugin Launch", settings.autoBackupSavesOnLaunch, onAutoBackupChange)
                    SettingSwitchRow("Prefer External Ruffle Plugin for Flash (.swf)", settings.preferExternalFlashPlugin, onPreferExternalFlashChange)
                }
            }
        }

        // Plugin Hub Manifest Source
        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Plugin Hub Catalog URL", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = hubUrlDraft,
                        onValueChange = { hubUrlDraft = it },
                        label = { Text("JSON Manifest URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { onSaveHubUrl(hubUrlDraft) }) {
                            Text("Save & Sync")
                        }
                        FilledTonalButton(onClick = {
                            hubUrlDraft = WinPlayAppSettings.DEFAULT_HUB_URL
                            onSaveHubUrl(WinPlayAppSettings.DEFAULT_HUB_URL)
                        }) {
                            Text("Reset Official")
                        }
                    }
                }
            }
        }

        // Live Connected Physical Gamepads & Windows Containers
        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Connected Controllers & Containers", fontWeight = FontWeight.Bold)
                    if (connectedControllers.isEmpty()) {
                        Text(
                            "No Bluetooth / USB gamepads connected right now. Connect Xbox, DualSense, Switch Pro, or HID controllers for instant plug-and-play.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        connectedControllers.forEach { ctrl ->
                            Text(
                                "• ${ctrl.name} (VID:0x${ctrl.vendorId.toString(16)} PID:0x${ctrl.productId.toString(16)})",
                                color = WinPlayColors.EmeraldAccent,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (windowsContainers.isEmpty()) {
                            "Windows .exe Containers: None detected (Winlator / GameHub / Mobox)"
                        } else {
                            "Windows Containers Ready: ${windowsContainers.joinToString { it.displayName }}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Supported Engine Matrix
        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Supported Engine Matrix (9 Families)", fontWeight = FontWeight.Bold)
                    EngineType.entries.forEach { e ->
                        val tag = when (e.backend) {
                            ExecutionBackend.BUILTIN_WEBVIEW -> "Built-In Engine"
                            ExecutionBackend.EXTERNAL_PLUGIN -> "Modular Plugin APK"
                            ExecutionBackend.WINDOWS_HANDOFF -> "Container Handoff"
                        }
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(e.displayName, fontSize = 12.sp)
                            Text(tag, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
