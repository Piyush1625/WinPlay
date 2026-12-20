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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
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

    // NO nested Scaffold! Clean LazyVerticalGrid with generous bottom padding so NOTHING ever overlaps the floating dock!
    LazyVerticalGrid(
        columns = if (gridView) GridCells.Adaptive(minSize = 162.dp) else GridCells.Fixed(1),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 124.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Console Header + Top Add Button + Telemetry Ribbon
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                WinPlaySectionHeader(
                    eyebrow = "Aether Console OS v2.0",
                    title = "WinPlay",
                    accent = WinPlayColors.PlasmaCyan,
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(WinPlayColors.GlassCard)
                                    .border(1.dp, WinPlayColors.RimSubtle, CircleShape)
                                    .clickable { onToggleGridView(!gridView) }
                            ) {
                                Icon(
                                    imageVector = if (gridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                    contentDescription = "Switch View",
                                    tint = WinPlayColors.PlasmaCyan,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Box {
                                WinPlayPlasmaButton(
                                    text = "Add",
                                    onClick = { addMenuExpanded = true },
                                    icon = Icons.Rounded.Add,
                                    style = PlasmaButtonStyle.PRIMARY,
                                    compact = true
                                )
                                DropdownMenu(
                                    expanded = addMenuExpanded,
                                    onDismissRequest = { addMenuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Add Single Game Folder") },
                                        leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                                        onClick = { addMenuExpanded = false; onPickSingleGameFolder() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Auto-Scan Parent Library") },
                                        leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                                        onClick = { addMenuExpanded = false; onPickLibraryParentFolder() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Import .zip Game Archive") },
                                        leadingIcon = { Icon(Icons.Rounded.Archive, contentDescription = null) },
                                        onClick = { addMenuExpanded = false; onPickZipArchive() }
                                    )
                                }
                            }
                        }
                    }
                )

                // Live Console Telemetry Strip
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TelemetryMiniCard("TITLES", "${games.size}", WinPlayColors.PlasmaCyan, Modifier.weight(1f))
                    TelemetryMiniCard("RUNTIMES", "${installedRuntimeCount + 3}", WinPlayColors.NeonMint, Modifier.weight(1f))
                    TelemetryMiniCard("PLAYTIME", formatPlayTime(totalPlayMs), WinPlayColors.HyperViolet, Modifier.weight(1f))
                }

                // Storage Permission Card (if needed)
                if (!hasAllFilesAccess) {
                    WinPlayGlassCard(accentColor = WinPlayColors.CheatGold, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(WinPlayColors.CheatGold.copy(alpha = 0.16f))
                            ) {
                                Icon(Icons.Rounded.Security, contentDescription = null, tint = WinPlayColors.CheatGold)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Unlock High-Speed Storage", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(
                                    "Enables instant POSIX folder scanning & zero-lag asset loading.",
                                    color = WinPlayColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            WinPlayPlasmaButton("Grant", onRequestAllFilesAccess, style = PlasmaButtonStyle.GOLD, compact = true)
                        }
                    }
                }

                // Sleek Frosted Search Input
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search games, engines, or versions...", color = WinPlayColors.TextMuted, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = WinPlayColors.PlasmaCyan) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = WinPlayColors.PlasmaCyan,
                        unfocusedBorderColor = WinPlayColors.RimSubtle,
                        focusedContainerColor = Color(0xBB0A1122),
                        unfocusedContainerColor = Color(0xAA0A1122)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Engine & Sort Filter Pills
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        WinPlayFilterPill("All (${games.size})", engineFilter == null, { onEngineFilterChange(null) }, WinPlayColors.PlasmaCyan)
                    }
                    items(EngineType.entries) { engine ->
                        val count = games.count { it.engineTypeId == engine.id }
                        if (count > 0) {
                            WinPlayFilterPill(
                                label = "${engine.shortBadge} ($count)",
                                selected = engineFilter == engine.id,
                                onClick = { onEngineFilterChange(if (engineFilter == engine.id) null else engine.id) },
                                accentColor = Color(engine.accentHex)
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
                        WinPlayFilterPill("Sort: $sortMode", false, { onSortModeChange(nextSort) }, WinPlayColors.HyperViolet)
                    }
                }
            }
        }

        // Hero Continue-Playing Showcase Banner
        if (lastPlayedGame != null && searchQuery.isBlank() && engineFilter == null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                AetherHeroBanner(
                    game = lastPlayedGame,
                    onOpen = { onOpenGameDetail(lastPlayedGame) },
                    onPlay = { onQuickPlay(lastPlayedGame) }
                )
            }
        }

        // Empty State Showcase
        if (filteredGames.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                WinPlayGlassCard(accentColor = WinPlayColors.PlasmaCyan, cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().padding(26.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(WinPlayColors.PlasmaCyan.copy(alpha = 0.14f))
                                .border(1.dp, WinPlayColors.PlasmaCyan.copy(alpha = 0.5f), CircleShape)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = WinPlayColors.PlasmaCyan, modifier = Modifier.size(30.dp))
                        }
                        Text(
                            text = if (games.isEmpty()) "Ready for Launch" else "No Matching Titles",
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Point WinPlay at any RPG Maker, Ren'Py, Godot, Flash, HTML5, or Windows game folder or .zip archive — zero .exe required.",
                            color = WinPlayColors.TextSecondary,
                            fontSize = 12.5.sp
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

        // Game Cards (Grid or Compact Console List)
        items(filteredGames, key = { it.id }) { game ->
            if (gridView) {
                AetherGameGridCard(
                    game = game,
                    onOpen = { onOpenGameDetail(game) },
                    onPlay = { onQuickPlay(game) },
                    onToggleFavorite = { onToggleFavorite(game) },
                    onOpenCheats = onOpenCheatsTab
                )
            } else {
                AetherGameListRow(
                    game = game,
                    onOpen = { onOpenGameDetail(game) },
                    onPlay = { onQuickPlay(game) }
                )
            }
        }
    }
}

@Composable
private fun TelemetryMiniCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    WinPlayGlassCard(accentColor = accent, cornerRadius = 16.dp, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, color = accent, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            Spacer(Modifier.height(2.dp))
            Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, maxLines = 1)
        }
    }
}

@Composable
private fun AetherHeroBanner(game: GameEntity, onOpen: () -> Unit, onPlay: () -> Unit) {
    val engine = EngineType.byId(game.engineTypeId)
    val accent = Color(engine.accentHex)

    WinPlayGlassCard(accentColor = accent, cornerRadius = 24.dp, onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(152.dp)) {
            val cover = game.coverPath?.let { File(it) }?.takeIf { it.isFile }
            if (cover != null) {
                AsyncImage(model = cover, contentDescription = game.title, contentScale = ContentScale.Crop, alpha = 0.35f, modifier = Modifier.fillMaxSize())
            } else {
                WinPlayProceduralCover(game.title, engine.shortBadge, accent, Modifier.fillMaxSize())
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.horizontalGradient(listOf(Color(0xEE060B17), Color(0x88060B17), Color(0x33060B17))))
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxSize().padding(18.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("RESUME SESSION", color = accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                    Text(game.title, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${engine.displayName} • ${formatPlayTime(game.playTimeMs)}", color = WinPlayColors.TextSecondary, fontSize = 12.sp)
                }
                Spacer(Modifier.width(12.dp))
                WinPlayPlasmaButton("Play", onPlay, icon = Icons.Rounded.PlayArrow, style = PlasmaButtonStyle.PRIMARY, compact = true)
            }
        }
    }
}

@Composable
private fun AetherGameGridCard(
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

    WinPlayGlassCard(accentColor = accent, cornerRadius = 20.dp, onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(1.22f)) {
                if (artFile != null) {
                    AsyncImage(model = artFile, contentDescription = game.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    WinPlayProceduralCover(game.title, engine.shortBadge, accent, Modifier.fillMaxSize())
                }

                // Bottom vignette
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color(0xDD070C18))))
                )

                // Top-left engine badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(9.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xCC050914))
                        .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(engine.shortBadge, color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
                }

                // Top-right favorite star
                IconButton(onClick = onToggleFavorite, modifier = Modifier.align(Alignment.TopEnd).size(36.dp)) {
                    Icon(
                        imageVector = if (game.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (game.isFavorite) WinPlayColors.CheatGold else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(19.dp)
                    )
                }

                // Bottom-left Cheat status pill if armed
                if (cheatArmed) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xDD2B1B00))
                            .border(1.dp, WinPlayColors.CheatGold, CircleShape)
                            .clickable(onClick = onOpenCheats)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = WinPlayColors.CheatGold, modifier = Modifier.size(11.dp))
                        Text("CHEATS", color = WinPlayColors.CheatGold, fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(game.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = if (game.playTimeMs > 0L) formatPlayTime(game.playTimeMs) else game.engineVersion,
                        color = WinPlayColors.TextSecondary,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(accent, WinPlayColors.HyperViolet)))
                        .clickable(onClick = onPlay)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color(0xFF030B14), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun AetherGameListRow(game: GameEntity, onOpen: () -> Unit, onPlay: () -> Unit) {
    val engine = EngineType.byId(game.engineTypeId)
    val accent = Color(engine.accentHex)
    val artFile = remember(game.coverPath, game.iconPath) {
        listOfNotNull(game.coverPath, game.iconPath).map { File(it) }.firstOrNull { it.isFile }
    }

    WinPlayGlassCard(accentColor = accent, cornerRadius = 18.dp, onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(10.dp)) {
            Box(modifier = Modifier.size(58.dp).clip(RoundedCornerShape(14.dp))) {
                if (artFile != null) {
                    AsyncImage(model = artFile, contentDescription = game.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    WinPlayProceduralCover(game.title, engine.shortBadge, accent, Modifier.fillMaxSize())
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(game.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${engine.displayName} • ${game.engineVersion}", color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(formatPlayTime(game.playTimeMs), color = WinPlayColors.TextSecondary, fontSize = 10.5.sp)
            }
            WinPlayPlasmaButton("Play", onPlay, icon = Icons.Rounded.PlayArrow, style = PlasmaButtonStyle.PRIMARY, compact = true)
        }
    }
}
