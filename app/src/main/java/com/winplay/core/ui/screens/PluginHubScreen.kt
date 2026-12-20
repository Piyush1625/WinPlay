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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.WinPlayAnimatedProgressBar
import com.winplay.core.ui.components.WinPlayFilterPill
import com.winplay.core.ui.components.WinPlayGlassCard
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlaySectionHeader
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatByteSize
import com.winplay.core.ui.theme.formatSpeed
import com.winplay.sdk.WinPlayPluginCatalogEntry

/**
 * Zero-Redirect Direct In-App Engine & Plugin Hub.
 *
 * Every Runtime Pack (Ren'Py 8.3/8.6, Ren'Py 7.8, Ruffle Offline Flash) downloads & unpacks
 * 100% inside WinPlay with live MB/s progress, and every Native APK (mkxp-z, EasyRPG, Godot 4/3,
 * Ren'Py Native Port) downloads directly inside WinPlay and invokes Android's Package Installer!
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
    var categoryFilter by remember { mutableStateOf("ALL") }

    val filtered = remember(items, categoryFilter) {
        when (categoryFilter) {
            "INSTANT" -> items.filter { it.entry.packageType == "RUNTIME_PACK" }
            "NATIVE_APK" -> items.filter { it.entry.packageType != "RUNTIME_PACK" }
            "INSTALLED" -> items.filter { it.status != PluginInstallStatus.NOT_INSTALLED }
            else -> items
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            WinPlaySectionHeader(
                eyebrow = "Direct In-App Engine Store",
                title = "Plugin Hub",
                accent = WinPlayColors.HyperViolet,
                trailing = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = WinPlayColors.PlasmaCyan)
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = if (hubOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = if (hubOnline) WinPlayColors.NeonMint else WinPlayColors.CheatGold,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "${installedPlugins.size} installed • Direct Download Ready (Zero Browser Redirects)",
                    color = WinPlayColors.TextSecondary,
                    fontSize = 11.5.sp
                )
            }
            if (loading) {
                Spacer(Modifier.height(8.dp))
                WinPlayAnimatedProgressBar(progress = 0.6f, accent = WinPlayColors.HyperViolet)
            }
        }

        // Category Filter Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { WinPlayFilterPill("All (${items.size})", categoryFilter == "ALL", { categoryFilter = "ALL" }, WinPlayColors.PlasmaCyan) }
                item { WinPlayFilterPill("Instant In-App Packs", categoryFilter == "INSTANT", { categoryFilter = "INSTANT" }, WinPlayColors.NeonMint) }
                item { WinPlayFilterPill("Native APKs", categoryFilter == "NATIVE_APK", { categoryFilter = "NATIVE_APK" }, WinPlayColors.HyperViolet) }
                item { WinPlayFilterPill("Installed (${installedPlugins.size})", categoryFilter == "INSTALLED", { categoryFilter = "INSTALLED" }, WinPlayColors.CheatGold) }
            }
        }

        // Direct Download Info Banner
        item {
            WinPlayGlassCard(accentColor = WinPlayColors.NeonMint, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(WinPlayColors.NeonMint.copy(alpha = 0.16f))
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = WinPlayColors.NeonMint)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("1-Tap Instant In-App Runtimes", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            "Ren'Py 8.3, Ren'Py 7.8 & Ruffle Flash install right inside WinPlay in seconds — no sideloading needed. Native APKs also download & install directly in-app.",
                            color = WinPlayColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        items(filtered, key = { it.entry.id }) { item ->
            AetherPluginCard(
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
private fun AetherPluginCard(
    item: PluginHubItem,
    downloadState: PluginDownloadState,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onUninstall: () -> Unit
) {
    val entry = item.entry
    val isRuntimePack = entry.packageType == "RUNTIME_PACK"
    val accent = if (isRuntimePack) WinPlayColors.NeonMint else WinPlayColors.HyperViolet
    val dlState = downloadState as? PluginDownloadState.Downloading
    val isDownloadingThis = dlState != null && dlState.pluginId == entry.id
    val extractState = downloadState as? PluginDownloadState.ExtractingOrVerifying
    val isExtractingThis = extractState != null && extractState.pluginId == entry.id
    val anotherBusy = (downloadState is PluginDownloadState.Downloading || downloadState is PluginDownloadState.ExtractingOrVerifying) &&
        !isDownloadingThis && !isExtractingThis

    WinPlayGlassCard(accentColor = accent, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent.copy(alpha = 0.16f))
                                .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isRuntimePack) "IN-APP PACK" else "NATIVE APK",
                                color = accent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = "v${entry.versionName} • ${formatByteSize(entry.sizeBytes)}",
                            color = WinPlayColors.TextSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(entry.displayName, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp)
                }

                when (item.status) {
                    PluginInstallStatus.INSTALLED -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(WinPlayColors.NeonMint.copy(alpha = 0.16f))
                                .border(1.dp, WinPlayColors.NeonMint.copy(alpha = 0.55f), CircleShape)
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = WinPlayColors.NeonMint, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("READY", color = WinPlayColors.NeonMint, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    PluginInstallStatus.UPDATE_AVAILABLE -> {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(WinPlayColors.CheatGold.copy(alpha = 0.18f))
                                .border(1.dp, WinPlayColors.CheatGold, CircleShape)
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text("UPDATE", color = WinPlayColors.CheatGold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    PluginInstallStatus.NOT_INSTALLED -> Unit
                }
            }

            Text(entry.description, color = WinPlayColors.TextSecondary, fontSize = 12.sp)

            if (isDownloadingThis && dlState != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WinPlayAnimatedProgressBar(progress = dlState.progress, accent = accent)
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${formatByteSize(dlState.downloadedBytes)} / ${formatByteSize(dlState.totalBytes)} • ${formatSpeed(dlState.speedBytesPerSec)}",
                            color = accent,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        WinPlayPlasmaButton("Cancel", onCancel, icon = Icons.Rounded.Close, style = PlasmaButtonStyle.DANGER, compact = true)
                    }
                }
            } else if (isExtractingThis && extractState != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WinPlayAnimatedProgressBar(progress = 0.96f, accent = WinPlayColors.CheatGold)
                    Text(extractState.stageLabel, color = WinPlayColors.CheatGold, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    when (item.status) {
                        PluginInstallStatus.INSTALLED -> {
                            WinPlayPlasmaButton(
                                text = if (isRuntimePack) "Reinstall Pack" else "Re-Download APK",
                                onClick = onDownload,
                                icon = Icons.Rounded.Refresh,
                                style = PlasmaButtonStyle.GHOST,
                                enabled = !anotherBusy,
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (isRuntimePack) {
                                WinPlayPlasmaButton(
                                    text = "Remove",
                                    onClick = onUninstall,
                                    icon = Icons.Rounded.Delete,
                                    style = PlasmaButtonStyle.DANGER,
                                    compact = true
                                )
                            }
                        }
                        PluginInstallStatus.UPDATE_AVAILABLE -> {
                            WinPlayPlasmaButton(
                                text = "Download Update In-App",
                                onClick = onDownload,
                                icon = Icons.Rounded.Update,
                                style = PlasmaButtonStyle.GOLD,
                                enabled = !anotherBusy,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        PluginInstallStatus.NOT_INSTALLED -> {
                            WinPlayPlasmaButton(
                                text = if (isRuntimePack) "Download & Install In-App" else "Download APK In-App",
                                onClick = onDownload,
                                icon = Icons.Rounded.Download,
                                style = if (isRuntimePack) PlasmaButtonStyle.EMERALD else PlasmaButtonStyle.PRIMARY,
                                enabled = !anotherBusy,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}
