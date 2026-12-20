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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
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
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatPlayTime
import java.io.File

/**
 * Pure Black AMOLED Console Home & Game Library.
 *
 * Designed as a crisp handheld console dashboard:
 * - Telemetry Header with collapsible Search, Grid/List toggle, and Add dropdown.
 * - Full-width Featured Spotlight Hero Banner (Play Now + Cheats + Details + Engine Status).
 * - 4-Tile Quick Console Action Dock (Add Folder, Import .ZIP, Auto-Scan, Bug Audit).
 * - Collection & Engine Filters + Sort selector (All, Favorites, Engine types).
 * - Rich, full poster & list cards with engine readiness, playtime, favorites, and action footers.
 */
@Composable
fun LibraryScreen(
    games: List<GameEntity>,
    installedRuntimeCount: Int,
    totalModCount: Int,
    totalSnapshotCount: Int,
    searchQuery: String,
    engineFilter: String?,
    gridView: Boolean,
    sortMode: String,
    hasAllFilesAccess: Boolean,
    canLaunchInApp: (GameEntity) -> Boolean,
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
    onPlayWithCheats: (GameEntity) -> Unit,
    onToggleFavorite: (GameEntity) -> Unit,
    onOpenEnginesTab: () -> Unit,
    onOpenCheatsTab: () -> Unit
) {
    var addMenuExpanded by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(searchQuery.isNotBlank()) }
    var favoritesOnly by remember { mutableStateOf(false) }

    val filteredGames = remember(games, searchQuery, engineFilter, sortMode, favoritesOnly) {
        val base = games.filter { g ->
            val matchQuery = searchQuery.isBlank() ||
                g.title.contains(searchQuery, ignoreCase = true) ||
                g.engineVersion.contains(searchQuery, ignoreCase = true) ||
                EngineType.byId(g.engineTypeId).displayName.contains(searchQuery, ignoreCase = true)
            val matchEngine = engineFilter == null || g.engineTypeId == engineFilter
            val matchFav = !favoritesOnly || g.isFavorite
            matchQuery && matchEngine && matchFav
        }
        when (sortMode) {
            "NAME" -> base.sortedBy { it.title.lowercase() }
            "PLAYTIME" -> base.sortedByDescending { it.playTimeMs }
            "FAVORITES" -> base.sortedWith(compareByDescending<GameEntity> { it.isFavorite }.thenBy { it.title.lowercase() })
            else -> base.sortedWith(compareByDescending<GameEntity> { it.lastPlayedMs }.thenByDescending { it.isFavorite }.thenByDescending { it.addedAtMs })
        }
    }

    val spotlightGame = remember(games) {
        games.filter { it.lastPlayedMs > 0L }.maxByOrNull { it.lastPlayedMs }
            ?: games.firstOrNull { it.isFavorite }
            ?: games.firstOrNull()
    }

    val totalPlayMs = remember(games) { games.sumOf { it.playTimeMs } }
    val favCount = remember(games) { games.count { it.isFavorite } }

    LazyVerticalGrid(
        columns = if (gridView) GridCells.Adaptive(minSize = 160.dp) else GridCells.Fixed(1),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 114.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // 1. Console Header + Collapsible Search
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(
                                text = "WinPlay",
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(WinPlayColors.SurfaceMid)
                                    .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(5.dp))
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "CONSOLE",
                                    color = WinPlayColors.TextSecondary,
                                    fontSize = 8.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(WinPlayColors.StatusGreen)
                            )
                            Text(
                                text = "${games.size} titles • ${installedRuntimeCount + 4} engines • ${formatPlayTime(totalPlayMs)}",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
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
                        LibraryActionIcon(
                            icon = if (gridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                            desc = "Toggle View"
                        ) { onToggleGridView(!gridView) }
                        Box {
                            WinPlayPlasmaButton(
                                text = "Add",
                                onClick = { addMenuExpanded = true },
                                icon = Icons.Rounded.Add,
                                style = PlasmaButtonStyle.PRIMARY,
                                compact = true
                            )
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

                AnimatedVisibility(visible = searchExpanded) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search titles, engines, or versions...", color = WinPlayColors.TextMuted, fontSize = 12.5.sp) },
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

                if (!hasAllFilesAccess) {
                    WinPlayGlassCard(accentColor = WinPlayColors.StatusGold, cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = WinPlayColors.StatusGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("All Files Access Recommended", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Text("Unlocks instant scanning & faster Ren'Py/RPGM loading.", color = WinPlayColors.TextSecondary, fontSize = 10.5.sp)
                            }
                            Spacer(Modifier.width(8.dp))
                            WinPlayPlasmaButton("Grant", onRequestAllFilesAccess, style = PlasmaButtonStyle.GOLD, compact = true)
                        }
                    }
                }
            }
        }

        // 2. Featured Spotlight Hero Showcase Banner
        if (spotlightGame != null && searchQuery.isBlank() && engineFilter == null && !favoritesOnly) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SpotlightHeroBanner(
                    game = spotlightGame,
                    isReady = canLaunchInApp(spotlightGame),
                    onPlay = { onQuickPlay(spotlightGame) },
                    onPlayWithCheats = { onPlayWithCheats(spotlightGame) },
                    onOpenDetail = { onOpenGameDetail(spotlightGame) },
                    onToggleFavorite = { onToggleFavorite(spotlightGame) },
                    onInstallEngine = onOpenEnginesTab
                )
            }
        }

        // 3. 4-Column Quick Console Action Dock
        if (searchQuery.isBlank()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickConsoleTile(
                        icon = Icons.Rounded.FolderOpen,
                        label = "Folder",
                        caption = "Add game",
                        accent = Color.White,
                        onClick = onPickSingleGameFolder,
                        modifier = Modifier.weight(1f)
                    )
                    QuickConsoleTile(
                        icon = Icons.Rounded.Archive,
                        label = "Import ZIP",
                        caption = "Extract",
                        accent = WinPlayColors.AccentBlue,
                        onClick = onPickZipArchive,
                        modifier = Modifier.weight(1f)
                    )
                    QuickConsoleTile(
                        icon = Icons.Rounded.CreateNewFolder,
                        label = "Auto-Scan",
                        caption = "Batch dir",
                        accent = WinPlayColors.StatusGreen,
                        onClick = onPickLibraryParentFolder,
                        modifier = Modifier.weight(1f)
                    )
                    QuickConsoleTile(
                        icon = Icons.Rounded.BugReport,
                        label = "Bug Audit",
                        caption = "Diagnose",
                        accent = WinPlayColors.StatusGold,
                        onClick = onRunBugAudit,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Library Section Header + Filter & Sort Bar
        if (games.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "GAME LIBRARY",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "${filteredGames.size} of ${games.size}",
                                color = WinPlayColors.TextMuted,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            if (totalModCount > 0 || totalSnapshotCount > 0) {
                                Text(
                                    text = "• $totalModCount mods • $totalSnapshotCount saves",
                                    color = WinPlayColors.TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        val nextSort = when (sortMode) {
                            "RECENT" -> "NAME"
                            "NAME" -> "PLAYTIME"
                            "PLAYTIME" -> "FAVORITES"
                            else -> "RECENT"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(WinPlayColors.SurfaceLow)
                                .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(8.dp))
                                .clickable { onSortModeChange(nextSort) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Sort, contentDescription = null, tint = WinPlayColors.TextSecondary, modifier = Modifier.size(13.dp))
                            Text(
                                text = sortMode.lowercase().replaceFirstChar { it.uppercase() },
                                color = WinPlayColors.TextPrimary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            WinPlayFilterPill(
                                label = "All (${games.size})",
                                selected = engineFilter == null && !favoritesOnly,
                                onClick = {
                                    favoritesOnly = false
                                    onEngineFilterChange(null)
                                }
                            )
                        }
                        item {
                            WinPlayFilterPill(
                                label = "Favorites ($favCount)",
                                selected = favoritesOnly,
                                onClick = { favoritesOnly = !favoritesOnly },
                                accentColor = WinPlayColors.StatusGold
                            )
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
                            WinPlayFilterPill(
                                label = "Cheats",
                                selected = false,
                                onClick = onOpenCheatsTab,
                                accentColor = WinPlayColors.StatusGold
                            )
                        }
                    }
                }
            }
        }

        // 5. Empty State
        if (filteredGames.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                WinPlayGlassCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().padding(26.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(WinPlayColors.SurfaceMid)
                                .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(14.dp))
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                        Text(
                            text = if (games.isEmpty()) "Ready for Your First Game" else "No Matching Titles",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (games.isEmpty()) {
                                "Import any Ren'Py 8/7, RPG Maker MV/MZ/XP/VX, Godot, Flash (.swf), HTML5, Twine, or Windows game folder or .zip archive."
                            } else {
                                "Try clearing your search or switching collection filters."
                            },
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

        // 6. Rich, Fuller Game Poster Cards / List Cards
        items(filteredGames, key = { it.id }) { game ->
            val ready = canLaunchInApp(game)
            if (gridView) {
                ConsoleGamePosterCard(
                    game = game,
                    isReady = ready,
                    onOpen = { onOpenGameDetail(game) },
                    onPlay = { onQuickPlay(game) },
                    onPlayWithCheats = { onPlayWithCheats(game) },
                    onToggleFavorite = { onToggleFavorite(game) }
                )
            } else {
                ConsoleGameListCard(
                    game = game,
                    isReady = ready,
                    onOpen = { onOpenGameDetail(game) },
                    onPlay = { onQuickPlay(game) },
                    onToggleFavorite = { onToggleFavorite(game) }
                )
            }
        }
    }
}

@Composable
private fun SpotlightHeroBanner(
    game: GameEntity,
    isReady: Boolean,
    onPlay: () -> Unit,
    onPlayWithCheats: () -> Unit,
    onOpenDetail: () -> Unit,
    onToggleFavorite: () -> Unit,
    onInstallEngine: () -> Unit
) {
    val engine = remember(game.engineTypeId) { EngineType.byId(game.engineTypeId) }
    val engineAccent = Color(engine.accentHex)
    val cheatArmed = remember(game.cheatProfileJson) { game.cheatProfile().masterEnabled }
    val artFile = remember(game.coverPath, game.iconPath) {
        listOfNotNull(game.coverPath, game.iconPath).map { File(it) }.firstOrNull { it.isFile }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(206.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(WinPlayColors.SurfaceLow)
            .border(1.dp, WinPlayColors.HairlineStrong, RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenDetail)
    ) {
        // Full-bleed cover art backdrop
        if (artFile != null) {
            AsyncImage(
                model = artFile,
                contentDescription = game.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            WinPlayProceduralCover(
                title = game.title,
                engineBadge = engine.shortBadge,
                accent = engineAccent,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Smooth AMOLED vignette for sharp readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x88000000),
                        0.45f to Color(0xAA000000),
                        1f to Color(0xFA000000)
                    )
                )
        )

        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            // Top Status Strip: Engine Badge + Readiness + Favorite
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeroBadgePill(
                        text = if (game.lastPlayedMs > 0L) "CONTINUE" else "SPOTLIGHT",
                        dotColor = engineAccent,
                        textColor = Color.White
                    )
                    HeroBadgePill(
                        text = engine.shortBadge,
                        dotColor = null,
                        textColor = WinPlayColors.TextPrimary
                    )
                    if (isReady) {
                        HeroBadgePill(
                            text = "READY",
                            dotColor = WinPlayColors.StatusGreen,
                            textColor = WinPlayColors.StatusGreen
                        )
                    } else {
                        Box(modifier = Modifier.clickable(onClick = onInstallEngine)) {
                            HeroBadgePill(
                                text = "GET ENGINE",
                                dotColor = WinPlayColors.StatusGold,
                                textColor = WinPlayColors.StatusGold
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xB8000000))
                        .border(1.dp, WinPlayColors.HairlineBorder, CircleShape)
                        .clickable(onClick = onToggleFavorite)
                ) {
                    Icon(
                        imageVector = if (game.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "Favorite",
                        tint = if (game.isFavorite) WinPlayColors.StatusGold else WinPlayColors.TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            // Bottom Title, Metadata & Full Action Bar
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = game.title,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${engine.displayName} • ${game.engineVersion}",
                            color = WinPlayColors.TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = "• ${formatPlayTime(game.playTimeMs)}",
                            color = WinPlayColors.TextMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        if (cheatArmed) {
                            Text(
                                text = "• CHEATS ON",
                                color = WinPlayColors.StatusGold,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (isReady) {
                        WinPlayPlasmaButton(
                            text = if (game.lastPlayedMs > 0L) "Continue Playing" else "Play Now",
                            onClick = onPlay,
                            icon = Icons.Rounded.PlayArrow,
                            style = PlasmaButtonStyle.PRIMARY,
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                        HeroCompactActionButton(
                            icon = Icons.Rounded.Bolt,
                            label = "Cheats",
                            tint = WinPlayColors.StatusGold,
                            onClick = onPlayWithCheats
                        )
                    } else {
                        WinPlayPlasmaButton(
                            text = "Install Engine Pack",
                            onClick = onInstallEngine,
                            icon = Icons.Rounded.Download,
                            style = PlasmaButtonStyle.GOLD,
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HeroCompactActionButton(
                        icon = Icons.Rounded.Tune,
                        label = "Manage",
                        tint = Color.White,
                        onClick = onOpenDetail
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroBadgePill(text: String, dotColor: Color?, textColor: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0xC8000000))
            .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(7.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        if (dotColor != null) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(dotColor))
        }
        Text(
            text = text,
            color = textColor,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun HeroCompactActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xCC121218))
            .border(1.dp, WinPlayColors.HairlineStrong, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(15.dp))
        Text(label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun QuickConsoleTile(
    icon: ImageVector,
    label: String,
    caption: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(WinPlayColors.SurfaceLow)
            .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.12f))
                .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(8.dp))
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(15.dp))
        }
        Column {
            Text(
                text = label,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = caption,
                color = WinPlayColors.TextMuted,
                fontSize = 9.5.sp,
                maxLines = 1
            )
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
private fun ConsoleGamePosterCard(
    game: GameEntity,
    isReady: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onPlayWithCheats: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val engine = remember(game.engineTypeId) { EngineType.byId(game.engineTypeId) }
    val engineAccent = Color(engine.accentHex)
    val cheatArmed = remember(game.cheatProfileJson) { game.cheatProfile().masterEnabled }
    val artFile = remember(game.coverPath, game.iconPath) {
        listOfNotNull(game.coverPath, game.iconPath).map { File(it) }.firstOrNull { it.isFile }
    }

    WinPlayGlassCard(cornerRadius = 15.dp, onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column {
            // Cover Frame with Badges & Favorite Star
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(1.28f)) {
                if (artFile != null) {
                    AsyncImage(model = artFile, contentDescription = game.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    WinPlayProceduralCover(game.title, engine.shortBadge, engineAccent, Modifier.fillMaxSize())
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0x66000000),
                                0.55f to Color.Transparent,
                                1f to Color(0xDD000000)
                            )
                        )
                )

                // Top-left engine badge
                Box(modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
                    HeroBadgePill(engine.shortBadge, engineAccent, Color.White)
                }

                // Top-right favorite star
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0xAA000000))
                        .clickable(onClick = onToggleFavorite)
                ) {
                    Icon(
                        imageVector = if (game.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "Favorite",
                        tint = if (game.isFavorite) WinPlayColors.StatusGold else WinPlayColors.TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }

                // Bottom-left status chips (Ready / Trainer)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                ) {
                    HeroBadgePill(
                        text = if (isReady) "READY" else "PACK",
                        dotColor = if (isReady) WinPlayColors.StatusGreen else WinPlayColors.StatusGold,
                        textColor = if (isReady) WinPlayColors.StatusGreen else WinPlayColors.StatusGold
                    )
                    if (cheatArmed) {
                        HeroBadgePill("CHEATS", WinPlayColors.StatusGold, WinPlayColors.StatusGold)
                    }
                }
            }

            // Fuller Structured Metadata & Action Footer
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(11.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = game.title,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${game.engineVersion} • ${if (game.playTimeMs > 0L) formatPlayTime(game.playTimeMs) else "Unplayed"}",
                        color = WinPlayColors.TextSecondary,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                HorizontalDivider(color = WinPlayColors.HairlineBorder, thickness = 0.8.dp)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(31.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .clickable(onClick = onPlay)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.Black, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Play", color = Color.Black, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(31.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(WinPlayColors.SurfaceMid)
                            .border(1.dp, if (cheatArmed) WinPlayColors.StatusGold.copy(alpha = 0.5f) else WinPlayColors.HairlineBorder, RoundedCornerShape(8.dp))
                            .clickable(onClick = onPlayWithCheats)
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = "Cheats", tint = WinPlayColors.StatusGold, modifier = Modifier.size(15.dp))
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(31.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(WinPlayColors.SurfaceMid)
                            .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpen)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Details", tint = WinPlayColors.TextPrimary, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleGameListCard(
    game: GameEntity,
    isReady: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val engine = remember(game.engineTypeId) { EngineType.byId(game.engineTypeId) }
    val engineAccent = Color(engine.accentHex)
    val cheatArmed = remember(game.cheatProfileJson) { game.cheatProfile().masterEnabled }
    val artFile = remember(game.coverPath, game.iconPath) {
        listOfNotNull(game.coverPath, game.iconPath).map { File(it) }.firstOrNull { it.isFile }
    }

    WinPlayGlassCard(cornerRadius = 14.dp, onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(11.dp))
            ) {
                if (artFile != null) {
                    AsyncImage(model = artFile, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    WinPlayProceduralCover(game.title, engine.shortBadge, engineAccent, Modifier.fillMaxSize())
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = game.title,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (game.isFavorite) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = WinPlayColors.StatusGold, modifier = Modifier.size(13.dp))
                    }
                }
                Text(
                    text = "${engine.displayName} • ${game.engineVersion}",
                    color = WinPlayColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isReady) WinPlayColors.StatusGreen else WinPlayColors.StatusGold)
                    )
                    Text(
                        text = if (isReady) "Ready • ${formatPlayTime(game.playTimeMs)}" else "Engine Pack Needed",
                        color = WinPlayColors.TextMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    if (cheatArmed) {
                        Text("• CHEATS", color = WinPlayColors.StatusGold, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleFavorite)
            ) {
                Icon(
                    imageVector = if (game.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = "Favorite",
                    tint = if (game.isFavorite) WinPlayColors.StatusGold else WinPlayColors.TextMuted,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            WinPlayPlasmaButton("Play", onPlay, icon = Icons.Rounded.PlayArrow, style = PlasmaButtonStyle.PRIMARY, compact = true)
        }
    }
}
