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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Restore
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
import com.winplay.core.data.db.GameEntity
import com.winplay.core.data.db.ModEntryEntity
import com.winplay.core.data.db.SaveSnapshotEntity
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.WinPlayGlassCard
import com.winplay.core.ui.components.WinPlayIcons
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlaySearchCapsule
import com.winplay.core.ui.components.WinPlaySectionHeader
import com.winplay.core.ui.components.WinPlaySegmentedBar
import com.winplay.core.ui.components.WinPlayToggle
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatByteSize
import com.winplay.core.ui.theme.formatTimestamp

@Composable
fun SavesAndModsScreen(
    games: List<GameEntity>,
    snapshots: List<SaveSnapshotEntity>,
    mods: List<ModEntryEntity>,
    cloudSyncConnected: Boolean,
    onPickCloudSyncFolder: () -> Unit,
    onSyncCloudNow: () -> Unit,
    onRestoreSnapshot: (GameEntity, SaveSnapshotEntity) -> Unit,
    onExportSnapshot: (SaveSnapshotEntity) -> Unit,
    onDeleteSnapshot: (SaveSnapshotEntity) -> Unit,
    onToggleMod: (String, Boolean) -> Unit,
    onDeleteMod: (String) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    val gameMap = remember(games) { games.associateBy { it.id } }

    val filteredSnapshots = remember(snapshots, search, gameMap) {
        if (search.isBlank()) snapshots
        else snapshots.filter { s ->
            s.label.contains(search, true) || (gameMap[s.gameId]?.title?.contains(search, true) == true)
        }
    }
    val filteredMods = remember(mods, search, gameMap) {
        if (search.isBlank()) mods
        else mods.filter { m ->
            m.name.contains(search, true) || (gameMap[m.gameId]?.title?.contains(search, true) == true)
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
                    eyebrow = "${snapshots.size} backup(s) • ${mods.count { it.enabled }} active mod(s)",
                    title = "Vault & Mods"
                )
                WinPlaySearchCapsule(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Search save backups or mod layers..."
                )
                WinPlaySegmentedBar(
                    options = listOf("Save Vault (${snapshots.size})", "Mod Layers (${mods.size})"),
                    selectedIndex = tab,
                    onSelect = { tab = it }
                )
            }
        }

        if (tab == 0) {
            // Cloud / Syncthing Folder Sync Card (Feature #56)
            item {
                WinPlayGlassCard(accentColor = if (cloudSyncConnected) WinPlayColors.StatusGreen else WinPlayColors.AccentBlue, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(WinPlayColors.SurfaceMid)
                                .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(11.dp))
                        ) {
                            Icon(WinPlayIcons.CloudSync, contentDescription = null, tint = if (cloudSyncConnected) WinPlayColors.StatusGreen else WinPlayColors.AccentBlue, modifier = Modifier.size(19.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Cloud / Syncthing Vault Sync", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                if (cloudSyncConnected) "Folder linked • Syncs ZIPs to Drive/Syncthing/SD" else "Connect any Drive, Syncthing, or SD folder",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 10.5.sp
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        WinPlayPlasmaButton(
                            text = if (cloudSyncConnected) "Sync" else "Link",
                            onClick = if (cloudSyncConnected) onSyncCloudNow else onPickCloudSyncFolder,
                            style = if (cloudSyncConnected) PlasmaButtonStyle.EMERALD else PlasmaButtonStyle.PRIMARY,
                            compact = true
                        )
                    }
                }
            }

            if (filteredSnapshots.isEmpty()) {
                item {
                    WinPlayGlassCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("No Save Backups Yet", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                            Spacer(Modifier.height(3.dp))
                            Text("Open any game → Saves → Backup ZIP (or tap Mirror & Backup inside the in-game menu).", color = WinPlayColors.TextSecondary, fontSize = 11.5.sp)
                        }
                    }
                }
            }
            items(filteredSnapshots, key = { it.id }) { snap ->
                val game = gameMap[snap.gameId]
                WinPlayGlassCard(cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(game?.title ?: "Removed Title", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(snap.label, color = WinPlayColors.StatusGreen, fontSize = 11.5.sp)
                            Text("${snap.fileCount} file(s) • ${formatByteSize(snap.sizeBytes)} • ${formatTimestamp(snap.createdAtMs)}", color = WinPlayColors.TextSecondary, fontSize = 10.5.sp)
                        }
                        if (game != null) {
                            IconButton(onClick = { onRestoreSnapshot(game, snap) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Restore, contentDescription = "Restore", tint = WinPlayColors.StatusGreen, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = { onExportSnapshot(snap) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Download, contentDescription = "Export", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeleteSnapshot(snap) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = WinPlayColors.StatusRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        } else {
            if (filteredMods.isEmpty()) {
                item {
                    WinPlayGlassCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("No Mod Layers Added", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                            Spacer(Modifier.height(3.dp))
                            Text("Add non-destructive mod folders inside any game's Mods tab to detect conflicts & overlay files safely.", color = WinPlayColors.TextSecondary, fontSize = 11.5.sp)
                        }
                    }
                }
            }
            items(filteredMods, key = { it.id }) { mod ->
                val game = gameMap[mod.gameId]
                WinPlayGlassCard(cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(WinPlayColors.SurfaceMid)
                                .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(10.dp))
                        ) {
                            Icon(WinPlayIcons.ModLayers, contentDescription = null, tint = if (mod.enabled) WinPlayColors.AccentBlue else WinPlayColors.TextMuted, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mod.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("${game?.title ?: "Removed"} • Priority #${mod.priority + 1}", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
                            Text(mod.modDirPath, color = WinPlayColors.TextMuted, fontFamily = FontFamily.Monospace, fontSize = 10.sp, maxLines = 1)
                        }
                        WinPlayToggle(checked = mod.enabled, onCheckedChange = { onToggleMod(mod.id, it) })
                        IconButton(onClick = { onDeleteMod(mod.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = WinPlayColors.StatusRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
