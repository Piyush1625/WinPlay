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
import com.winplay.core.ui.components.WinPlayFilterPill
import com.winplay.core.ui.components.WinPlayGlassCard
import com.winplay.core.ui.components.WinPlaySectionHeader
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            WinPlaySectionHeader(
                eyebrow = "Cloud-Ready Backups & Overlays",
                title = "Vault & Mods",
                accent = WinPlayColors.NeonMint
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WinPlayFilterPill("Save Snapshots (${snapshots.size})", tab == 0, { tab = 0 }, WinPlayColors.NeonMint)
                WinPlayFilterPill("Mod Layers (${mods.size})", tab == 1, { tab = 1 }, WinPlayColors.HyperViolet)
            }
        }

        if (tab == 0) {
            if (snapshots.isEmpty()) {
                item {
                    WinPlayGlassCard(accentColor = WinPlayColors.NeonMint, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("Save Vault is Empty", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Open any game and tap Backup ZIP (or use the in-game drawer) to snapshot saves for instant rollback or cross-device transfer.",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
            items(snapshots, key = { it.id }) { snap ->
                val game = gameMap[snap.gameId]
                WinPlayGlassCard(accentColor = WinPlayColors.NeonMint, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(game?.title ?: "Removed Title", color = Color.White, fontWeight = FontWeight.Bold)
                            Text(snap.label, color = WinPlayColors.NeonMint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${snap.fileCount} file(s) • ${formatByteSize(snap.sizeBytes)} • ${formatTimestamp(snap.createdAtMs)}",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        if (game != null) {
                            IconButton(onClick = { onRestoreSnapshot(game, snap) }) {
                                Icon(Icons.Rounded.Restore, contentDescription = "Restore", tint = WinPlayColors.NeonMint)
                            }
                        }
                        IconButton(onClick = { onExportSnapshot(snap) }) {
                            Icon(Icons.Rounded.Download, contentDescription = "Export", tint = WinPlayColors.PlasmaCyan)
                        }
                        IconButton(onClick = { onDeleteSnapshot(snap) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = WinPlayColors.CrimsonRose)
                        }
                    }
                }
            }
        } else {
            if (mods.isEmpty()) {
                item {
                    WinPlayGlassCard(accentColor = WinPlayColors.HyperViolet, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("No Mod Layers Added", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Add non-destructive mod folders inside any game's Mods tab. Base game files remain 100% untouched.",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
            items(mods, key = { it.id }) { mod ->
                val game = gameMap[mod.gameId]
                WinPlayGlassCard(accentColor = WinPlayColors.HyperViolet, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mod.name, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Game: ${game?.title ?: "Removed"} • Priority #${mod.priority + 1}", color = WinPlayColors.HyperViolet, fontSize = 11.5.sp)
                            Text(mod.modDirPath, color = WinPlayColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, maxLines = 1)
                        }
                        WinPlayToggle(checked = mod.enabled, onCheckedChange = { onToggleMod(mod.id, it) }, activeColor = WinPlayColors.HyperViolet)
                        IconButton(onClick = { onDeleteMod(mod.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = WinPlayColors.CrimsonRose)
                        }
                    }
                }
            }
        }
    }
}
