package com.winplay.core.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winplay.core.plugin.InstalledPluginInfo
import com.winplay.core.plugin.PluginDownloadState
import com.winplay.core.plugin.PluginHubItem
import com.winplay.core.plugin.PluginInstallStatus
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatByteSize
import com.winplay.sdk.WinPlayContract
import com.winplay.sdk.WinPlayPluginCatalogEntry

@Composable
fun PluginHubScreen(
    items: List<PluginHubItem>,
    installedPlugins: List<InstalledPluginInfo>,
    hubOnline: Boolean,
    loading: Boolean,
    downloadState: PluginDownloadState,
    onRefresh: () -> Unit,
    onDownloadPlugin: (WinPlayPluginCatalogEntry) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Plugin Hub",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = if (hubOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (hubOnline) WinPlayColors.EmeraldAccent else WinPlayColors.AmberWarn,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${installedPlugins.size} installed • ${if (hubOnline) "Synced with GitHub Manifest" else "Embedded Offline Catalog"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Catalog")
                }
            }
            if (loading) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        // Open Plugin SDK Architecture Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0x1F22D3EE)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0x5522D3EE), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Code, contentDescription = null, tint = WinPlayColors.CyanAccent)
                        Text("Open-Source Modular Plugin SDK (API v${WinPlayContract.CURRENT_API_VERSION})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Text(
                        text = "Core APK stays ultra-lightweight (~15 MB) with built-in RPG Maker MV/MZ, HTML5/Twine/WebGL & Flash engines. Heavy native C++/Python/Ruby runtimes install cleanly as standalone APKs verified by SHA-256.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Intent: ${WinPlayContract.ACTION_LAUNCH_ENGINE}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = WinPlayColors.CyanAccent
                    )
                }
            }
        }

        // Plugin Catalog Entries
        items(items, key = { it.entry.id }) { item ->
            PluginCatalogCard(
                item = item,
                downloadState = downloadState,
                onDownload = { onDownloadPlugin(item.entry) },
                onOpenRepo = { onOpenUrl(item.entry.repositoryUrl) }
            )
        }
    }
}

@Composable
private fun PluginCatalogCard(
    item: PluginHubItem,
    downloadState: PluginDownloadState,
    onDownload: () -> Unit,
    onOpenRepo: () -> Unit
) {
    val entry = item.entry
    val isDownloadingThis = downloadState is PluginDownloadState.Downloading && downloadState.pluginId == entry.id
    val isVerifyingThis = downloadState is PluginDownloadState.Verifying && downloadState.pluginId == entry.id

    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.displayName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "v${entry.versionName} • ${formatByteSize(entry.sizeBytes)} • Engine: ${entry.engineId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                when (item.status) {
                    PluginInstallStatus.INSTALLED -> {
                        Surface(color = Color(0x2810F5A0), shape = RoundedCornerShape(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = WinPlayColors.EmeraldAccent, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Installed", color = WinPlayColors.EmeraldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    PluginInstallStatus.UPDATE_AVAILABLE -> {
                        Surface(color = Color(0x28F59E0B), shape = RoundedCornerShape(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.Update, contentDescription = null, tint = WinPlayColors.AmberWarn, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Update", color = WinPlayColors.AmberWarn, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    PluginInstallStatus.NOT_INSTALLED -> Unit
                }
            }

            Text(
                text = entry.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (entry.supportedEngineVersions.isNotEmpty()) {
                Text(
                    text = "Versions: ${entry.supportedEngineVersions.joinToString(", ")}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isDownloadingThis) {
                val prog = (downloadState as PluginDownloadState.Downloading).progress
                LinearProgressIndicator(progress = { prog }, modifier = Modifier.fillMaxWidth())
                Text("Downloading APK... ${(prog * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
            } else if (isVerifyingThis) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("Verifying SHA-256 checksum...", style = MaterialTheme.typography.labelSmall, color = WinPlayColors.EmeraldAccent)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                when (item.status) {
                    PluginInstallStatus.INSTALLED -> {
                        FilledTonalButton(onClick = onOpenRepo, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SDK / Source")
                        }
                    }
                    PluginInstallStatus.UPDATE_AVAILABLE -> {
                        Button(onClick = onDownload, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Update, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Update Plugin")
                        }
                    }
                    PluginInstallStatus.NOT_INSTALLED -> {
                        Button(onClick = onDownload, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Get Plugin")
                        }
                    }
                }
            }
        }
    }
}
