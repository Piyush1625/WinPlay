package com.winplay.core.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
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
 * Uncluttered, Spacious Pure Black AMOLED Game Library.
 * Collapsible search bar, clean poster grid, generous negative space, zero visual noise.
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
    var searchExpanded by remember { mutableStateOf(searchQuery.isNotBlank()) }

    val filteredGames = remember(games, searchQuery, engineFilter, sortMode) {
        val base = games.filter { g ->
            val matchQuery = searchQuery.isBlank() ||
                g.title.contains(searchQuery, ignoreCase = true) ||
                g.engineVersion.contains(searchQuery, ignoreCase = true)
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

    LazyVerticalGrid(
        columns = if (gridView) GridCells.Adaptive(minSize = 156.dp) else GridCells.Fixed(1),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 112.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Minimal Uncluttered Top Bar
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                WinPlaySectionHeader(
                    eyebrow = "${games.size} title(s) • ${installedRuntimeCount + 4} engines",
                    title = "WinPlay",
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LibraryActionIcon(
                                icon = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                desc = "Search"
                            ) {
                                if (searchExpanded) {
                                    onSearchChange("")
                                    searchExpanded = false
                                } else {
                                    searchExpanded = true
                                }
                            }
                            LibraryActionIcon(Icons.Rounded.BugReport, "Bug Audit", onRunBugAudit)
                            LibraryActionIcon(
                                if (gridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                "Toggle View"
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

                // Collapsible Search Bar (zero clutter when closed!)
                AnimatedVisibility(visible = searchExpanded) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search titles or engines...", color = WinPlayColors.TextMuted, fontSize = 12.5.sp) },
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
                }

                // Compact Storage Permission Strip (only shown when missing)
                if (!hasAllFilesAccess) {
                    WinPlayGlassCard(accentColor = WinPlayColors.StatusGold, cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = WinPlayColors.StatusGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Storage Access Recommended", color = Color.White, fontWeight = FontWeight.Medium, fontSize = 12.5.sp)
                                Text("Speeds up Ren'Py & RPG Maker scanning.", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
                            }
                            Spacer(Modifier.width(8.dp))
                            WinPlayPlasmaButton("Grant", onRequestAllFilesAccess, style = PlasmaButtonStyle.GOLD, compact = true)
                        }
                    }
                }

                // Engine Filter Strip (only shown when 2+ games exist so single-game library stays ultra-clean!)
                if (games.size >= 2) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
        }

        // Resume Banner (clean separation)
        if (lastPlayedGame != null && searchQuery.isBlank() && engineFilter == null && games.size >= 2) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                CleanResumeRow(
                    game = lastPlayedGame,
                    onOpen = { onOpenGameDetail(lastPlayedGame) },
                    onPlay = { onQuickPlay(lastPlayedGame) }
                )
            }
        }

        // Clean Empty State
        if (filteredGames.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                WinPlayGlassCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = WinPlayColors.TextSecondary, modifier = Modifier.size(32.dp))
                        Text(if (games.isEmpty()) "Your Library is Empty" else "No Matching Titles", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Import any RPG Maker, Ren'Py, Godot, Flash, HTML5, or Windows game folder or .zip archive.",
                            color = WinPlayColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            WinPlayPlasmaButton("Add Folder", onPickSingleGameFolder, Modifier.weight(1f), Icons.Rounded.FolderOpen, PlasmaButtonStyle.PRIMARY, compact = true)
                            WinPlayPlasmaButton("Import .zip", onPickZipArchive, Modifier.weight(1f), Icons.Rounded.Archive, PlasmaButtonStyle.GHOST, compact = true)
                        }
                    }
                }
            }
        }

        // Clean Uncluttered Poster Cards / Rows
        items(filteredGames, key = { it.id }) { game ->
            if (gridView) {
                CleanGamePosterCard(
                    game = game,
                    onOpen = { onOpenGameDetail(game) },
                    onPlay = { onQuickPlay(game) }
                )
            } else {
                CleanGameListCard(
                    game = game,
                    onOpen = { onOpenGameDetail(game) },
                    onPlay = { onQuickPlay(game) }
                )
            }
        }
    }
}

@Composable
private fun LibraryActionIcon(icon: ImageVector, desc: String, onClick: () -> Unit) {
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
private fun CleanResumeRow(game: GameEntity, onOpen: () -> Unit, onPlay: () -> Unit) {
    val engine = EngineType.byId(game.engineTypeId)
    WinPlayGlassCard(cornerRadius = 14.dp, onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Box(modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp))) {
                val cover = game.coverPath?.let { File(it) }?.takeIf { it.isFile }
                if (cover != null) {
                    AsyncImage(model = cover, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    WinPlayProceduralCover(game.title, engine.shortBadge, Color(engine.accentHex), Modifier.fillMaxSize())
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("CONTINUE", color = WinPlayColors.TextMuted, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                Text(game.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${engine.shortBadge} • ${formatPlayTime(game.playTimeMs)}", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
            }
            WinPlayPlasmaButton("Play", onPlay, icon = Icons.Rounded.PlayArrow, style = PlasmaButtonStyle.PRIMARY, compact = true)
        }
    }
}

@Composable
private fun CleanGamePosterCard(game: GameEntity, onOpen: () -> Unit, onPlay: () -> Unit) {
    val engine = EngineType.byId(game.engineTypeId)
    val artFile = remember(game.coverPath, game.iconPath) {
        listOfNotNull(game.coverPath, game.iconPath).map { File(it) }.firstOrNull { it.isFile }
    }

    WinPlayGlassCard(cornerRadius = 14.dp, onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(1.2f)) {
                if (artFile != null) {
                    AsyncImage(model = artFile, contentDescription = game.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    WinPlayProceduralCover(game.title, engine.shortBadge, Color(engine.accentHex), Modifier.fillMaxSize())
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(game.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (game.playTimeMs > 0L) "${engine.shortBadge} • ${formatPlayTime(game.playTimeMs)}" else "${engine.shortBadge} • ${game.engineVersion}",
                        color = WinPlayColors.TextSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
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
private fun CleanGameListCard(game: GameEntity, onOpen: () -> Unit, onPlay: () -> Unit) {
    val engine = EngineType.byId(game.engineTypeId)
    val artFile = remember(game.coverPath, game.iconPath) {
        listOfNotNull(game.coverPath, game.iconPath).map { File(it) }.firstOrNull { it.isFile }
    }
    WinPlayGlassCard(cornerRadius = 14.dp, onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))) {
                if (artFile != null) {
                    AsyncImage(model = artFile, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    WinPlayProceduralCover(game.title, engine.shortBadge, Color(engine.accentHex), Modifier.fillMaxSize())
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(game.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${engine.displayName} • ${formatPlayTime(game.playTimeMs)}", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
            }
            WinPlayPlasmaButton("Play", onPlay, icon = Icons.Rounded.PlayArrow, style = PlasmaButtonStyle.PRIMARY, compact = true)
        }
    }
}
