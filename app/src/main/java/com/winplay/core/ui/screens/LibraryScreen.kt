package com.winplay.core.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.winplay.core.data.db.GameEntity
import com.winplay.core.scanner.EngineType
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.WinPlayFilterPill
import com.winplay.core.ui.components.WinPlayGlassCard
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlayProceduralCover
import com.winplay.core.ui.components.WinPlaySectionHeader
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatPlayTime
import java.io.File

/**
 * Pure Black AMOLED Structured Game Library — compact medium typography, crisp borders,
 * built-in 1-tap Bug Audit shortcut, view switcher, sort controls, and zero overlaps.
 */
@Composable
fun LibraryScreen(
    games: List<GameEntity>,
    installedRuntimeCount: Int,
    searchQuery: String,
    engineFilter: String?,
    gridView: Boolean,
    sortMode: String,
    hasAllFilesAccess: Boolean,
    onSearchChange: (String) -> Unit,
    onEngineFilterChange: (String?) -> Unit,
    onToggleGridView: (Boolean) -> Unit,
    onSortModeChange: (String) -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onRunBugAudit: () -> Unit,
    onPickSingleGameFolder: () -> Unit,
    onPickLibraryParentFolder: () -> Unit,
    onPickZipArchive: () -> Unit,
    onOpenGameDetail: (GameEntity) -> Unit,
    onQuickPlay: (GameEntity) -> Unit,
    onToggleFavorite: (GameEntity) -> Unit,
    onOpenCheatsTab: () -> Unit
) {
    var addMenuExpanded by remember { mutableStateOf(false) }

    val filteredGames = remember(games, searchQuery, engineFilter, sortMode) {
        val base = games.filter { g ->
            val matchQuery = searchQuery.isBlank() ||
                g.title.contains(searchQuery, ignoreCase = true) ||
                g.engineVersion.contains(searchQuery, ignoreCase = true) ||
                g.subRuntimeHint.contains(searchQuery, ignoreCase = true)
            val matchEngine = engineFilter == null || g.engineTypeId == engineFilter
            matchQuery && matchEngine
        }
        when (sortMode) {
            "NAME" -> base.sortedBy { it.title.lowercase() }
            "PLAYTIME" -> base.sortedByDescending { it.playTimeMs }
            "FAVORITES" -> base.sortedWith(compareByDescending<GameEntity> { it.isFavorite }.thenBy { it.title.lowercase() })
            else -> base.sortedWith(compareByDescending<GameEntity> { it.isFavorite }.thenByDescending { it.lastPlayedMs }.thenByDescending { it.addedAtMs })
        }
    }

    val lastPlayedGame = remember(games) {
        games.filter { it.lastPlayedMs > 0L }.maxByOrNull { it.lastPlayedMs }
    }
    val totalPlayMs = remember(games) { games.sumOf { it.playTimeMs } }

    LazyVerticalGrid(
        columns = if (gridView) GridCells.Adaptive(minSize = 156.dp) else GridCells.Fixed(1),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WinPlaySectionHeader(
                    eyebrow = "${games.size} title(s) • ${installedRuntimeCount + 4} engines • ${formatPlayTime(totalPlayMs)}",
                    title = "WinPlay",
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HeaderIconCircle(Icons.Rounded.BugReport, "Bug Audit", onRunBugAudit)
                            HeaderIconCircle(
                                if (gridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                "Switch View"
                            ) { onToggleGridView(!gridView) }
                            Box {
                                WinPlayPlasmaButton("Add", { addMenuExpanded = true }, icon = Icons.Rounded.Add, style = PlasmaButtonStyle.PRIMARY, compact = true)
                                DropdownMenu(expanded = addMenuExpanded, onDismissRequest = { addMenuExpanded = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Add Game Folder", fontSize = 13.sp) },
                                        leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                                        onClick = { addMenuExpanded = false; onPickSingleGameFolder() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Auto-Scan Parent Folder", fontSize = 13.sp) },
                                        leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                                        onClick = { addMenuExpanded = false; onPickLibraryParentFolder() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Import .zip Archive", fontSize = 13.sp) },
                                        leadingIcon = { Icon(Icons.Rounded.Archive, contentDescription = null) },
                                        onClick = { addMenuExpanded = false; onPickZipArchive() }
                                    )
                                }
                            }
                        }
                    }
                )

                if (!hasAllFilesAccess) {
                    WinPlayGlassCard(accentColor = WinPlayColors.StatusGold, cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(11.dp)) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = WinPlayColors.StatusGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Enable All Files Access", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                Text("Required for direct Ren'Py & RPG Maker folder reading.", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
                            }
                            Spacer(Modifier.width(8.dp))
                            WinPlayPlasmaButton("Grant", onRequestAllFilesAccess, style = PlasmaButtonStyle.GOLD, compact = true)
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search library...", color = WinPlayColors.TextMuted, fontSize = 12.5.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = WinPlayColors.TextSecondary, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = WinPlayColors.HairlineStrong,
                        unfocusedBorderColor = WinPlayColors.HairlineBorder,
                        focusedContainerColor = WinPlayColors.SurfaceLow,
                        unfocusedContainerColor = WinPlayColors.SurfaceLow
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { WinPlayFilterPill("All (${games.size})", engineFilter == null, { onEngineFilterChange(null) }) }
                    items(EngineType.entries) { engine ->
                        val count = games.count { it.engineTypeId == engine.id }
                        if (count > 0) {
                            WinPlayFilterPill(
                                label = "${engine.shortBadge} ($count)",
                                selected = engineFilter == engine.id,
                                onClick = { onEngineFilterChange(if (engineFilter == engine.id) null else engine.id) }
                            )
                        }
                    }
                    item {
                        val nextSort = when (sortMode) {
                            "RECENT" -> "NAME"
                            "NAME" -> "PLAYTIME"
                            "PLAYTIME" -> "FAVORITES"
                            else -> "RECENT"
                        }
                        WinPlayFilterPill("Sort: $sortMode", false, { onSortModeChange(nextSort) })
                    }
                }
            }
        }

        if (lastPlayedGame != null && searchQuery.isBlank() && engineFilter == null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                AmoledResumeCard(
                    game = lastPlayedGame,
                    onOpen = { onOpenGameDetail(lastPlayedGame) },
                    onPlay = { onQuickPlay(lastPlayedGame) }
                )
            }
        }

        if (filteredGames.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                WinPlayGlassCard(cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = WinPlayColors.TextSecondary, modifier = Modifier.size(30.dp))
                        Text(if (games.isEmpty()) "No Games Imported Yet" else "No Matches Found", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Add any RPG Maker MV/MZ/XP/VX/2003, Ren'Py 7/8, Godot, Flash, HTML5, or Windows game folder or .zip.",
                            color = WinPlayColors.TextSecondary,
                            fontSize = 11.5.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            WinPlayPlasmaButton("Add Folder", onPickSingleGameFolder, Modifier.weight(1f), Icons.Rounded.FolderOpen, PlasmaButtonStyle.PRIMARY, compact = true)
                            WinPlayPlasmaButton("Import .zip", onPickZipArchive, Modifier.weight(1f), Icons.Rounded.Archive, PlasmaButtonStyle.GHOST, compact = true)
                        }
                    }
                }
            }
        }

        items(filteredGames, key = { it.id }) { game ->
            if (gridView) {
                AmoledGameGridCard(
                    game = game,
                    onOpen = { onOpenGameDetail(game) },
                    onPlay = { onQuickPlay(game) },
                    onToggleFavorite = { onToggleFavorite(game) },
                    onOpenCheats = onOpenCheatsTab
                )
            } else {
                AmoledGameListRow(
                    game = game,
                    onOpen = { onOpenGameDetail(game) },
                    onPlay = { onQuickPlay(game) }
                )
            }
        }
    }
}

@Composable
private fun HeaderIconCircle(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(WinPlayColors.SurfaceLow)
            .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Icon(icon, contentDescription = desc, tint = WinPlayColors.TextPrimary, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun AmoledResumeCard(game: GameEntity, onOpen: () -> Unit, onPlay: () -> Unit) {
    val engine = EngineType.byId(game.engineTypeId)
    WinPlayGlassCard(cornerRadius = 14.dp, onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))) {
                val cover = game.coverPath?.let { File(it) }?.takeIf { it.isFile }
                if (cover != null) {
                    AsyncImage(model = cover, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    WinPlayProceduralCover(game.title, engine.shortBadge, Color(engine.accentHex), Modifier.fillMaxSize())
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("RESUME", color = WinPlayColors.TextMuted, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                Text(game.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${engine.shortBadge} • ${formatPlayTime(game.playTimeMs)}", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
            }
            WinPlayPlasmaButton("Play", onPlay, icon = Icons.Rounded.PlayArrow, style = PlasmaButtonStyle.PRIMARY, compact = true)
        }
    }
}

@Composable
private fun AmoledGameGridCard(
    game: GameEntity,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenCheats: () -> Unit
) {
    val engine = EngineType.byId(game.engineTypeId)
    val accent = Color(engine.accentHex)
    val cheatArmed = remember(game.cheatProfileJson) { game.cheatProfile().masterEnabled }
    val artFile = remember(game.coverPath, game.iconPath) {
        listOfNotNull(game.coverPath, game.iconPath).map { File(it) }.firstOrNull { it.isFile }
    }

    WinPlayGlassCard(cornerRadius = 14.dp, onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(1.3f)) {
                if (artFile != null) {
                    AsyncImage(model = artFile, contentDescription = game.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    WinPlayProceduralCover(game.title, engine.shortBadge, accent, Modifier.fillMaxSize())
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xD8000000))
                        .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(engine.shortBadge, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                }

                IconButton(onClick = onToggleFavorite, modifier = Modifier.align(Alignment.TopEnd).size(32.dp)) {
                    Icon(
                        imageVector = if (game.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (game.isFavorite) WinPlayColors.StatusGold else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (cheatArmed) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xD8000000))
                            .border(1.dp, WinPlayColors.StatusGold.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenCheats)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = WinPlayColors.StatusGold, modifier = Modifier.size(10.dp))
                        Text("CHEAT", color = WinPlayColors.StatusGold, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(game.title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = if (game.playTimeMs > 0L) formatPlayTime(game.playTimeMs) else game.engineVersion,
                        color = WinPlayColors.TextSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onPlay)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.Black, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
private fun AmoledGameListRow(game: GameEntity, onOpen: () -> Unit, onPlay: () -> Unit) {
    val engine = EngineType.byId(game.engineTypeId)
    val artFile = remember(game.coverPath, game.iconPath) {
        listOfNotNull(game.coverPath, game.iconPath).map { File(it) }.firstOrNull { it.isFile }
    }
    WinPlayGlassCard(cornerRadius = 12.dp, onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(9.dp)) {
            Box(modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp))) {
                if (artFile != null) {
                    AsyncImage(model = artFile, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    WinPlayProceduralCover(game.title, engine.shortBadge, Color(engine.accentHex), Modifier.fillMaxSize())
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(game.title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${engine.shortBadge} • ${game.engineVersion} • ${formatPlayTime(game.playTimeMs)}", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
            }
            WinPlayPlasmaButton("Play", onPlay, icon = Icons.Rounded.PlayArrow, style = PlasmaButtonStyle.PRIMARY, compact = true)
        }
    }
}
