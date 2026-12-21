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
import androidx.compose.runtime.mutableStateOf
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
import com.winplay.core.plugin.Sha256Verifier
import com.winplay.core.saves.RtpSlotStatus
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.WinPlayAnimatedProgressBar
import com.winplay.core.ui.components.WinPlayGlassCard
import com.winplay.core.ui.components.WinPlayGroupDivider
import com.winplay.core.ui.components.WinPlayGroupedCard
import com.winplay.core.ui.components.WinPlayIcons
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlaySearchCapsule
import com.winplay.core.ui.components.WinPlaySectionHeader
import com.winplay.core.ui.components.WinPlaySegmentedBar
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatByteSize
import com.winplay.core.ui.theme.formatSpeed
import com.winplay.sdk.WinPlayPluginCatalogEntry

/**
 * Pure AMOLED Cyber-Deck Engines, Dual-Track Plugins & RPG Maker RTP Vault Hub (WinPlay v5.0).
 */
@Composable
fun PluginHubScreen(
    items: List<PluginHubItem>,
    installedPlugins: List<InstalledPluginInfo>,
    rtpSlots: List<RtpSlotStatus>,
    hubOnline: Boolean,
    loading: Boolean,
    downloadState: PluginDownloadState,
    onRefresh: () -> Unit,
    onPickRtpFolder: () -> Unit,
    onDownloadPlugin: (WinPlayPluginCatalogEntry) -> Unit,
    onCancelDownload: () -> Unit,
    onUninstallRuntimePack: (String, String) -> Unit
) {
    var segIndex by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }

    val filtered = remember(items, segIndex, search) {
        val tabBase = when (segIndex) {
            0 -> items.filter { it.entry.packageType != "RUNTIME_PACK" }
            1 -> items.filter { it.entry.packageType == "RUNTIME_PACK" }
            else -> emptyList()
        }
        if (search.isBlank()) tabBase
        else tabBase.filter {
            it.entry.displayName.contains(search, true) || it.entry.description.contains(search, true) || it.entry.engineId.contains(search, true)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                WinPlaySectionHeader(
                    eyebrow = "${installedPlugins.size + 4} engines ready • ${if (hubOnline) "Synced" else "Direct catalog"}",
                    title = "Engines",
                    trailing = {
                        IconButton(onClick = onRefresh, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                )
                WinPlaySearchCapsule(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Search Ren'Py, RPG Maker, Godot, Flash..."
                )
                if (loading) {
                    WinPlayAnimatedProgressBar(progress = 0.55f, accent = WinPlayColors.AccentWhite)
                }
            }
        }

        item {
            WinPlaySegmentedBar(
                options = listOf("Native APKs", "Web Packs", "RTP Vault", "Built-In"),
                selectedIndex = segIndex,
                onSelect = { segIndex = it }
            )
        }

        if (segIndex == 0) {
            item {
                WinPlayGlassCard(
                    accentColor = WinPlayColors.RenPyViolet,
                    cornerRadius = 15.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth().padding(14.dp)
                    ) {
                        Text(
                            text = "NATIVE MODULAR PLUGIN MODEL • TRACK B",
                            color = WinPlayColors.RenPyViolet,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "Install standalone ARM64 engine APKs once for instant ~2s boot. Heavy Ren'Py, RPG Maker XP/VX/Ace, 2000/2003, and Godot games read directly from disk via native C++/SDL2/Python with zero ZIP packing and zero WebView RAM limits.",
                            color = WinPlayColors.TextSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
        }

        when (segIndex) {
            2 -> {
                // RPG Maker RTP Auto-Manager (Feature #13)
                item {
                    WinPlayGroupedCard(title = "RPG Maker Shared RTP Vault") {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Point WinPlay to your RTP parent folder containing RPGXP, RPGVX, RPGVXAce, RPG2000, or RPG2003 assets to prevent missing graphics/audio crashes.",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 11.5.sp
                            )
                            WinPlayPlasmaButton(
                                text = "Select Shared RTP Folder",
                                onClick = onPickRtpFolder,
                                icon = WinPlayIcons.FolderPlus,
                                style = PlasmaButtonStyle.PRIMARY,
                                compact = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        rtpSlots.forEach { slot ->
                            WinPlayGroupDivider()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(slot.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text("${slot.folderName}/ • ${slot.fileCount} files", color = WinPlayColors.TextSecondary, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                                }
                                Text(
                                    text = if (slot.installed) "INSTALLED" else "MISSING",
                                    color = if (slot.installed) WinPlayColors.StatusGreen else WinPlayColors.TextMuted,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            3 -> {
                item {
                    WinPlayGroupedCard(title = "Pre-Installed Built-In Engines") {
                        BuiltInCoreRow("Ren'Py 8.6 Native ARM64", "Embedded Python 3.12 + SDL2 + OpenGL ES • Zero WebView OOM, runs inside WinPlay")
                        WinPlayGroupDivider()
                        BuiltInCoreRow("RPG Maker MZ", "rmmz_core.js • Sync nw.js/fs + 60 FPS Pacer + 15 Cheats")
                        WinPlayGroupDivider()
                        BuiltInCoreRow("RPG Maker MV", "www/ & root layout • .rpgmvp Decrypter + Live Cheats")
                        WinPlayGroupDivider()
                        BuiltInCoreRow("HTML5 / Twine / Tyrano / Unity WebGL", "COOP/COEP + Brotli/Gzip + Mobile Audio Unlock")
                        WinPlayGroupDivider()
                        BuiltInCoreRow("Adobe Flash (.swf)", "Built-in Ruffle player + Offline WASM pack + .sol Saves")
                    }
                }
            }

            else -> {
                items(filtered, key = { it.entry.id }) { item ->
                    SeparatedPluginCard(
                        item = item,
                        downloadState = downloadState,
                        onDownload = { onDownloadPlugin(item.entry) },
                        onCancel = onCancelDownload,
                        onUninstall = { onUninstallRuntimePack(item.entry.engineId, item.entry.displayName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BuiltInCoreRow(name: String, subtitle: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(WinPlayColors.SurfaceMid)
                    .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(10.dp))
            ) {
                Icon(WinPlayIcons.EngineHub, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = WinPlayColors.TextSecondary, fontSize = 11.sp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = WinPlayColors.StatusGreen, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("Active", color = WinPlayColors.StatusGreen, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun SeparatedPluginCard(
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

    WinPlayGlassCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(WinPlayColors.SurfaceMid)
                            .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(11.dp))
                    ) {
                        Icon(WinPlayIcons.EngineHub, contentDescription = null, tint = if (isRuntimePack) WinPlayColors.StatusGreen else WinPlayColors.AccentBlue, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(entry.displayName, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${if (isRuntimePack) "In-App Pack" else "Native APK"} • v${entry.versionName} • ${formatByteSize(entry.sizeBytes)}",
                            color = WinPlayColors.TextSecondary,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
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
                            Text("Ready", color = WinPlayColors.StatusGreen, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    PluginInstallStatus.UPDATE_AVAILABLE -> {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(WinPlayColors.StatusGold.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("Update", color = WinPlayColors.StatusGold, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    PluginInstallStatus.NOT_INSTALLED -> Unit
                }
            }

            val hasSha256 = Sha256Verifier.isValidSha256Hex(entry.sha256)
            val trackLabel = if (isRuntimePack) "TRACK A • WEB PACK" else "TRACK B • NATIVE ARM64"
            val trackColor = if (isRuntimePack) WinPlayColors.RpgmCyan else WinPlayColors.RenPyViolet
            val verifyLabel = if (hasSha256) "SHA-256 VERIFIED" else "ARCHIVE CHECK"
            val verifyColor = if (hasSha256) WinPlayColors.VerifiedEmerald else WinPlayColors.RgssAmber

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(trackColor.copy(alpha = 0.14f))
                        .border(1.dp, trackColor.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(trackLabel, color = trackColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(verifyColor.copy(alpha = 0.14f))
                        .border(1.dp, verifyColor.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(verifyLabel, color = verifyColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
            }

            Text(entry.description, color = WinPlayColors.TextSecondary, fontSize = 12.sp)

            if (isDownloadingThis && dlState != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WinPlayAnimatedProgressBar(progress = dlState.progress, accent = WinPlayColors.AccentWhite)
                    Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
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
                            WinPlayPlasmaButton("Reinstall", onDownload, Modifier.weight(1f), Icons.Rounded.Refresh, PlasmaButtonStyle.GHOST, !anotherBusy, compact = true)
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
