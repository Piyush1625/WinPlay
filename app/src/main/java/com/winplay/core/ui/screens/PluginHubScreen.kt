package com.winplay.core.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winplay.core.plugin.InstalledPluginInfo
import com.winplay.core.plugin.PluginDownloadState
import com.winplay.core.plugin.PluginHubItem
import com.winplay.core.plugin.PluginInstallStatus
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.WinPlayAnimatedProgressBar
import com.winplay.core.ui.components.WinPlayGlassCard
import com.winplay.core.ui.components.WinPlayGroupDivider
import com.winplay.core.ui.components.WinPlayGroupedCard
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlaySectionHeader
import com.winplay.core.ui.components.WinPlaySegmentedBar
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatByteSize
import com.winplay.core.ui.theme.formatSpeed
import com.winplay.sdk.WinPlayPluginCatalogEntry

/**
 * Pure Black AMOLED Engine & Plugin Hub.
 * Explicitly displays BOTH Built-In Core Engines (RPG Maker MV, RPG Maker MZ, HTML5, Flash)
 * AND Direct In-App Downloadable Packs/APKs (Ren'Py 8.3/8.6/7.8, mkxp-z, EasyRPG, Ruffle, Godot 4/3).
 */
@Composable
fun PluginHubScreen(
    items: List<PluginHubItem>,
    installedPlugins: List<InstalledPluginInfo>,
    hubOnline: Boolean,
    loading: Boolean,
    downloadState: PluginDownloadState,
    onRefresh: () -> Unit,
    onDownloadPlugin: (WinPlayPluginCatalogEntry) -> Unit,
    onCancelDownload: () -> Unit,
    onUninstallRuntimePack: (String, String) -> Unit
) {
    var segIndex by remember { mutableIntStateOf(0) }

    val filtered = remember(items, segIndex) {
        when (segIndex) {
            1 -> items.filter { it.entry.engineId.startsWith("renpy") || it.entry.packageType == "RUNTIME_PACK" }
            2 -> items.filter { it.entry.engineId in setOf("mkxp_z", "easyrpg", "godot_4", "godot_3") }
            3 -> items.filter { it.status != PluginInstallStatus.NOT_INSTALLED }
            else -> items
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            WinPlaySectionHeader(
                eyebrow = "${installedPlugins.size + 4} engines ready • ${if (hubOnline) "Synced" else "Direct catalog"}",
                title = "Engines & Plugins",
                trailing = {
                    IconButton(onClick = onRefresh, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
            )
            if (loading) {
                Spacer(Modifier.height(8.dp))
                WinPlayAnimatedProgressBar(progress = 0.55f, accent = WinPlayColors.AccentWhite)
            }
        }

        // Built-In Engines Section (Clearly shows RPG Maker MV, RPG Maker MZ, HTML5 & Flash!)
        item {
            WinPlayGroupedCard(title = "Built-In Core Engines (Pre-Installed & Active)") {
                BuiltInEngineRow("RPG Maker MZ", "rmmz_core.js • Sync nw.js/fs + Live Cheats")
                WinPlayGroupDivider()
                BuiltInEngineRow("RPG Maker MV", "www/ & root layout • Sync nw.js/fs + Live Cheats")
                WinPlayGroupDivider()
                BuiltInEngineRow("HTML5 / Twine / Tyrano / Unity WebGL", "COOP/COEP + Brotli/Gzip + Live Cheats")
                WinPlayGroupDivider()
                BuiltInEngineRow("Adobe Flash (.swf)", "Built-in player + optional offline Ruffle pack below")
            }
        }

        // Structured Segmented Filter
        item {
            WinPlaySegmentedBar(
                options = listOf("All", "Ren'Py", "RPGM / Native", "Installed"),
                selectedIndex = segIndex,
                onSelect = { segIndex = it }
            )
        }

        items(filtered, key = { it.entry.id }) { item ->
            AmoledPluginCard(
                item = item,
                downloadState = downloadState,
                onDownload = { onDownloadPlugin(item.entry) },
                onCancel = onCancelDownload,
                onUninstall = { onUninstallRuntimePack(item.entry.engineId, item.entry.displayName) }
            )
        }
    }
}

@Composable
private fun BuiltInEngineRow(name: String, subtitle: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = WinPlayColors.TextSecondary, fontSize = 11.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = WinPlayColors.StatusGreen, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("Built-In", color = WinPlayColors.StatusGreen, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun AmoledPluginCard(
    item: PluginHubItem,
    downloadState: PluginDownloadState,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onUninstall: () -> Unit
) {
    val entry = item.entry
    val isRuntimePack = entry.packageType == "RUNTIME_PACK"
    val dlState = downloadState as? PluginDownloadState.Downloading
    val isDownloadingThis = dlState != null && dlState.pluginId == entry.id
    val extractState = downloadState as? PluginDownloadState.ExtractingOrVerifying
    val isExtractingThis = extractState != null && extractState.pluginId == entry.id
    val anotherBusy = (downloadState is PluginDownloadState.Downloading || downloadState is PluginDownloadState.ExtractingOrVerifying) &&
        !isDownloadingThis && !isExtractingThis

    WinPlayGlassCard(cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(entry.displayName, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${if (isRuntimePack) "In-App Pack" else "Native APK"} • v${entry.versionName} • ${formatByteSize(entry.sizeBytes)}",
                        color = WinPlayColors.TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                when (item.status) {
                    PluginInstallStatus.INSTALLED -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(WinPlayColors.StatusGreen.copy(alpha = 0.14f))
                                .border(1.dp, WinPlayColors.StatusGreen.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = WinPlayColors.StatusGreen, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ready", color = WinPlayColors.StatusGreen, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    PluginInstallStatus.UPDATE_AVAILABLE -> {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(WinPlayColors.StatusGold.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("Update", color = WinPlayColors.StatusGold, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    PluginInstallStatus.NOT_INSTALLED -> Unit
                }
            }

            Text(entry.description, color = WinPlayColors.TextSecondary, fontSize = 12.sp)

            if (isDownloadingThis && dlState != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WinPlayAnimatedProgressBar(progress = dlState.progress, accent = WinPlayColors.AccentWhite)
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${formatByteSize(dlState.downloadedBytes)} / ${formatByteSize(dlState.totalBytes)} • ${formatSpeed(dlState.speedBytesPerSec)}",
                            color = WinPlayColors.TextPrimary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        WinPlayPlasmaButton("Cancel", onCancel, icon = Icons.Rounded.Close, style = PlasmaButtonStyle.DANGER, compact = true)
                    }
                }
            } else if (isExtractingThis && extractState != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WinPlayAnimatedProgressBar(progress = 0.96f, accent = WinPlayColors.StatusGold)
                    Text(extractState.stageLabel, color = WinPlayColors.StatusGold, fontSize = 11.5.sp)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    when (item.status) {
                        PluginInstallStatus.INSTALLED -> {
                            WinPlayPlasmaButton(
                                text = "Reinstall",
                                onClick = onDownload,
                                icon = Icons.Rounded.Refresh,
                                style = PlasmaButtonStyle.GHOST,
                                enabled = !anotherBusy,
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (isRuntimePack) {
                                WinPlayPlasmaButton("Remove", onUninstall, icon = Icons.Rounded.Delete, style = PlasmaButtonStyle.DANGER, compact = true)
                            }
                        }
                        PluginInstallStatus.UPDATE_AVAILABLE -> {
                            WinPlayPlasmaButton("Download Update", onDownload, Modifier.fillMaxWidth(), Icons.Rounded.Update, PlasmaButtonStyle.GOLD, !anotherBusy, compact = true)
                        }
                        PluginInstallStatus.NOT_INSTALLED -> {
                            WinPlayPlasmaButton(
                                text = if (isRuntimePack) "Install In-App" else "Download APK",
                                onClick = onDownload,
                                icon = Icons.Rounded.Download,
                                style = PlasmaButtonStyle.PRIMARY,
                                enabled = !anotherBusy,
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
