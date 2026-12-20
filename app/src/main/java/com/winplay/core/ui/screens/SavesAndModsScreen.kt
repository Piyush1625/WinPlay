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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winplay.core.data.db.GameEntity
import com.winplay.core.data.db.ModEntryEntity
import com.winplay.core.data.db.SaveSnapshotEntity
import com.winplay.core.ui.components.WinPlayGlassCard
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
    onRestoreSnapshot: (GameEntity, SaveSnapshotEntity) -> Unit,
    onExportSnapshot: (SaveSnapshotEntity) -> Unit,
    onDeleteSnapshot: (SaveSnapshotEntity) -> Unit,
    onToggleMod: (String, Boolean) -> Unit,
    onDeleteMod: (String) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    val gameMap = remember(games) { games.associateBy { it.id } }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            WinPlaySectionHeader(
                eyebrow = "${snapshots.size} backup(s) • ${mods.count { it.enabled }} active mod(s)",
                title = "Vault & Mods"
            )
            Spacer(Modifier.height(10.dp))
            WinPlaySegmentedBar(
                options = listOf("Save Vault (${snapshots.size})", "Mod Layers (${mods.size})"),
                selectedIndex = tab,
                onSelect = { tab = it }
            )
        }

        if (tab == 0) {
            if (snapshots.isEmpty()) {
                item {
                    WinPlayGlassCard(cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("No Save Backups Yet", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                            Spacer(Modifier.height(3.dp))
                            Text("Open any game → Saves → Backup ZIP to archive saves safely.", color = WinPlayColors.TextSecondary, fontSize = 11.5.sp)
                        }
                    }
                }
            }
            items(snapshots, key = { it.id }) { snap ->
                val game = gameMap[snap.gameId]
                WinPlayGlassCard(cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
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
            if (mods.isEmpty()) {
                item {
                    WinPlayGlassCard(cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("No Mod Layers Added", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                            Spacer(Modifier.height(3.dp))
                            Text("Add non-destructive mod folders inside any game's Mods tab.", color = WinPlayColors.TextSecondary, fontSize = 11.5.sp)
                        }
                    }
                }
            }
            items(mods, key = { it.id }) { mod ->
                val game = gameMap[mod.gameId]
                WinPlayGlassCard(cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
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
