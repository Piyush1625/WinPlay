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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winplay.core.data.db.GameEntity
import com.winplay.core.data.db.ModEntryEntity
import com.winplay.core.data.db.SaveSnapshotEntity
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

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)) {
            Text(
                text = "Vault & Mods",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "${snapshots.size} ZIP save snapshot(s) • ${mods.count { it.enabled }} active mod layer(s)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Save Vault (${snapshots.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Mod Layers (${mods.size})") })
        }

        when (tab) {
            0 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (snapshots.isEmpty()) {
                        item {
                            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text("No Save Backups Yet", fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Open any game and tap Backup ZIP (or use the in-game drawer) to archive engine saves safely for cloud sync or device transfer.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    items(snapshots, key = { it.id }) { snap ->
                        val game = gameMap[snap.gameId]
                        ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(game?.title ?: "Unknown Title", fontWeight = FontWeight.Bold)
                                    Text(snap.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        "${snap.fileCount} file(s) • ${formatByteSize(snap.sizeBytes)} • ${formatTimestamp(snap.createdAtMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (game != null) {
                                    IconButton(onClick = { onRestoreSnapshot(game, snap) }) {
                                        Icon(Icons.Rounded.Restore, contentDescription = "Restore", tint = WinPlayColors.EmeraldAccent)
                                    }
                                }
                                IconButton(onClick = { onExportSnapshot(snap) }) {
                                    Icon(Icons.Rounded.Download, contentDescription = "Export ZIP", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDeleteSnapshot(snap) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = WinPlayColors.RoseError)
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (mods.isEmpty()) {
                        item {
                            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text("No Mod Layers Configured", fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Add non-destructive mod folders inside any game's Mods tab. WinPlay overlays mod assets at runtime without modifying your base game files.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    items(mods, key = { it.id }) { mod ->
                        val game = gameMap[mod.gameId]
                        ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mod.name, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Game: ${game?.title ?: "Removed"} • Priority #${mod.priority + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        mod.modDirPath,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Switch(checked = mod.enabled, onCheckedChange = { onToggleMod(mod.id, it) })
                                IconButton(onClick = { onDeleteMod(mod.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = WinPlayColors.RoseError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
