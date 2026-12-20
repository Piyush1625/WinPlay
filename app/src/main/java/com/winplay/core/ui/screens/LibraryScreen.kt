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
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import com.winplay.core.ui.components.DigitalCartridgePinBar
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.WinPlayFilterPill
import com.winplay.core.ui.components.WinPlayGlassCard
import com.winplay.core.ui.components.WinPlayIcons
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlayProceduralCover
import com.winplay.core.ui.components.WinPlaySearchCapsule
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatPlayTime
import java.io.File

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
    onRunSystemAudit: () -> Unit,
    onPickSingleGameFolder: () -> Unit,
    onPickLibraryParentFolder: () -> Unit,
    onPickZipArchive: () -> Unit,
    onOpenGameDetail: (GameEntity) -> Unit,
    onQuickPlay: (GameEntity) -> Unit,
    onPlayWithCheats: (GameEntity) -> Unit,
    onToggleFavorite: (GameEntity) -> Unit,
    onOpenEnginesTab: () -> Unit,
    onOpenCheatsTab: () -> Unit,
    onLaunchSandboxDemo: () -> Unit = {}
) {
    var addMenuExpanded by remember { mutableStateOf(false) }
    var selectedCollection by remember { mutableStateOf("ALL") }

    val filteredGames = remember(games, searchQuery, engineFilter, sortMode, selectedCollection) {
        val base = games.filter { g ->
            val matchQuery = searchQuery.isBlank() ||
                g.title.contains(searchQuery, ignoreCase = true) ||
                g.engineVersion.contains(searchQuery, ignoreCase = true) ||
                g.collectionTag.contains(searchQuery, ignoreCase = true) ||
                EngineType.byId(g.engineTypeId).displayName.contains(searchQuery, ignoreCase = true)
            val matchEngine = engineFilter == null || g.engineTypeId == engineFilter
            val matchShelf = when (selectedCollection) {
                "ALL" -> true
                "FAVORITES" -> g.isFavorite
                else -> g.collectionTag.equals(selectedCollection, ignoreCase = true)
            }
            matchQuery && matchEngine && matchShelf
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

    LazyVerticalGrid(
        columns = if (gridView) GridCells.Adaptive(minSize = 158.dp) else GridCells.Fixed(1),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(WinPlayColors.HeroPrimaryGradient)
                        ) {
                            Icon(WinPlayIcons.ConsoleHome, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "WinPlay",
                                    color = WinPlayColors.TextPrimary,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-0.5).sp
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(WinPlayColors.AccentIndigo.copy(alpha = 0.22f))
                                        .border(1.dp, WinPlayColors.AccentIndigo.copy(alpha = 0.55f), CircleShape)
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                ) {
                                    Text("v5.0", color = WinPlayColors.PrimarySky, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                }
                            }
                            Text(
                                text = "${games.size} titles • ${installedRuntimeCount + 4} engines • ${formatPlayTime(totalPlayMs)}",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        LibraryIconChip(
                            icon = Icons.Rounded.BugReport,
                            tint = WinPlayColors.AccentCyan,
                            desc = "System Audit",
                            onClick = onRunSystemAudit
                        )
                        Box {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(WinPlayColors.HeroPrimaryGradient)
                                    .clickable { addMenuExpanded = true }
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Import Game", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            DropdownMenu(
                                expanded = addMenuExpanded,
                                onDismissRequest = { addMenuExpanded = false },
                                modifier = Modifier.background(WinPlayColors.ObsidianElevated)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Add Game Folder", color = Color.White, fontSize = 13.sp) },
                                    leadingIcon = { Icon(WinPlayIcons.FolderPlus, null, tint = WinPlayColors.AccentCyan, modifier = Modifier.size(16.dp)) },
                                    onClick = { addMenuExpanded = false; onPickSingleGameFolder() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Scan Parent Library", color = Color.White, fontSize = 13.sp) },
                                    leadingIcon = { Icon(WinPlayIcons.RadarScan, null, tint = WinPlayColors.StatusGreen, modifier = Modifier.size(16.dp)) },
                                    onClick = { addMenuExpanded = false; onPickLibraryParentFolder() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Import Game ZIP", color = Color.White, fontSize = 13.sp) },
                                    leadingIcon = { Icon(WinPlayIcons.ZipCube, null, tint = WinPlayColors.StatusGold, modifier = Modifier.size(16.dp)) },
                                    onClick = { addMenuExpanded = false; onPickZipArchive() }
                                )
                            }
                        }
                    }
                }

                WinPlaySearchCapsule(
                    query = searchQuery,
                    onQueryChange = onSearchChange,
                    placeholder = "Search titles, Ren'Py, RPG Maker, Godot...",
                    trailingContent = {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(WinPlayColors.ObsidianElevated)
                                .clickable { onToggleGridView(!gridView) }
                        ) {
                            Icon(
                                imageVector = if (gridView) WinPlayIcons.ListRows else WinPlayIcons.GridTiles,
                                contentDescription = "Toggle View",
                                tint = WinPlayColors.AccentCyan,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { QuickActionChip("Add Folder", WinPlayIcons.FolderPlus, WinPlayColors.AccentIndigo, onPickSingleGameFolder) }
                    item { QuickActionChip("Scan Library", WinPlayIcons.RadarScan, WinPlayColors.StatusGreen, onPickLibraryParentFolder) }
                    item { QuickActionChip("Import ZIP", WinPlayIcons.ZipCube, WinPlayColors.StatusGold, onPickZipArchive) }
                    item { QuickActionChip("Live Sandbox", Icons.Rounded.Science, WinPlayColors.AccentCyan, onLaunchSandboxDemo) }
                }
            }
        }

        if (!hasAllFilesAccess) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                WinPlayGlassCard(accentColor = WinPlayColors.StatusGold, cornerRadius = 15.dp, onClick = onRequestAllFilesAccess) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp)
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = WinPlayColors.StatusGold, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable All Files Access", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text("Required on Android 11+ for fast POSIX loading of .rpa, .rpy, and RPG Maker assets.", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
                        }
                        Text("GRANT", color = WinPlayColors.StatusGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        if (spotlightGame != null && searchQuery.isBlank() && engineFilter == null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SpotlightHeroBanner(
                    game = spotlightGame,
                    canLaunchInApp = canLaunchInApp(spotlightGame),
                    onPlay = { onQuickPlay(spotlightGame) },
                    onPlayWithCheats = { onPlayWithCheats(spotlightGame) },
                    onOpenDetail = { onOpenGameDetail(spotlightGame) }
                )
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    val shelves = listOf("ALL" to "All (${games.size})", "FAVORITES" to "Favorites", "Playing" to "Playing", "Visual Novels" to "Visual Novels", "RPGs" to "RPGs", "Completed" to "Completed")
                    items(shelves) { (id, label) ->
                        WinPlayFilterPill(
                            label = label,
                            selected = selectedCollection == id,
                            onClick = { selectedCollection = id },
                            accentColor = WinPlayColors.AccentIndigo
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        item {
                            WinPlayFilterPill("All Engines", engineFilter == null, { onEngineFilterChange(null) }, WinPlayColors.AccentCyan)
                        }
                        val activeEngines = games.map { EngineType.byId(it.engineTypeId) }.distinct()
                        items(activeEngines) { eng ->
                            WinPlayFilterPill(
                                label = eng.shortBadge,
                                selected = engineFilter == eng.id,
                                onClick = { onEngineFilterChange(if (engineFilter == eng.id) null else eng.id) },
                                accentColor = Color(eng.accentHex)
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    val nextSort = when (sortMode) {
                        "RECENT" -> "NAME"
                        "NAME" -> "PLAYTIME"
                        else -> "RECENT"
                    }
                    Text(
                        text = "SORT: $sortMode",
                        color = WinPlayColors.AccentCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(WinPlayColors.ObsidianCard)
                            .border(1.dp, WinPlayColors.GlassBorderSubtle, RoundedCornerShape(8.dp))
                            .clickable { onSortModeChange(nextSort) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }

        if (filteredGames.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                WinPlayGlassCard(accentColor = WinPlayColors.AccentIndigo, cornerRadius = 22.dp) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(24.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(WinPlayColors.AccentIndigo.copy(alpha = 0.20f))
                                .border(1.dp, WinPlayColors.AccentIndigo.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = WinPlayColors.AccentCyan, modifier = Modifier.size(28.dp))
                        }
                        Text(
                            text = if (games.isEmpty()) "Your Console Library Is Empty" else "No Matching Titles",
                            color = WinPlayColors.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (games.isEmpty()) {
                                "Select any Ren'Py, RPG Maker MV/MZ/XP/VX/Ace/2003, HTML5, Flash, Godot, or Windows .exe folder—no .exe required."
                            } else {
                                "Try clearing your search or switching collection shelves."
                            },
                            color = WinPlayColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WinPlayPlasmaButton("Add Game Folder", onPickSingleGameFolder, icon = WinPlayIcons.FolderPlus, style = PlasmaButtonStyle.PRIMARY)
                            WinPlayPlasmaButton("Try Sandbox", onLaunchSandboxDemo, icon = Icons.Rounded.Science, style = PlasmaButtonStyle.GHOST)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WinPlayFilterPill("Open Engines Hub", false, onOpenEnginesTab, WinPlayColors.AccentCyan, icon = WinPlayIcons.EngineHub)
                            WinPlayFilterPill("Cheat Engine", false, onOpenCheatsTab, WinPlayColors.StatusGold, icon = WinPlayIcons.TrainerBolt)
                        }
                    }
                }
            }
        } else {
            items(filteredGames, key = { it.id }) { game ->
                if (gridView) {
                    ConsoleGamePosterCard(
                        game = game,
                        canLaunchInApp = canLaunchInApp(game),
                        onOpenDetail = { onOpenGameDetail(game) },
                        onPlay = { onQuickPlay(game) },
                        onToggleFavorite = { onToggleFavorite(game) }
                    )
                } else {
                    ConsoleGameListCard(
                        game = game,
                        canLaunchInApp = canLaunchInApp(game),
                        onOpenDetail = { onOpenGameDetail(game) },
                        onPlay = { onQuickPlay(game) },
                        onToggleFavorite = { onToggleFavorite(game) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotlightHeroBanner(
    game: GameEntity,
    canLaunchInApp: Boolean,
    onPlay: () -> Unit,
    onPlayWithCheats: () -> Unit,
    onOpenDetail: () -> Unit
) {
    val engine = EngineType.byId(game.engineTypeId)
    val accent = Color(engine.accentHex)
    val coverFile = remember(game.coverPath) { game.coverPath?.let { File(it) }?.takeIf { it.isFile } }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(216.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(WinPlayColors.ObsidianCard)
            .border(1.dp, Brush.verticalGradient(listOf(accent.copy(alpha = 0.65f), WinPlayColors.GlassBorderSubtle)), RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenDetail)
    ) {
        if (coverFile != null) {
            AsyncImage(
                model = coverFile,
                contentDescription = game.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            WinPlayProceduralCover(game.title, engine.shortBadge, accent, Modifier.fillMaxSize())
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x22000000), Color(0x99000000), Color(0xFA000000))
                    )
                )
        )

        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize().padding(16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeroPill("WP-${engine.serialCode}", accent)
                    HeroPill(engine.track.badge, WinPlayColors.TextSecondary)
                    HeroPill(if (canLaunchInApp) "READY" else "PLUGIN", if (canLaunchInApp) WinPlayColors.StatusGreen else WinPlayColors.StatusGold)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = WinPlayColors.AccentCyan, modifier = Modifier.size(11.dp))
                    Text(formatPlayTime(game.playTimeMs), color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (game.lastPlayedMs > 0L) "CONTINUE PLAYING" else "FEATURED IN LIBRARY",
                        color = WinPlayColors.AccentCyan,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = game.title,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    WinPlayPlasmaButton(
                        text = "Play Now",
                        onClick = onPlay,
                        icon = Icons.Rounded.PlayArrow,
                        style = PlasmaButtonStyle.PRIMARY,
                        compact = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    WinPlayPlasmaButton(
                        text = "Cheats",
                        onClick = onPlayWithCheats,
                        icon = WinPlayIcons.TrainerBolt,
                        style = PlasmaButtonStyle.GOLD,
                        compact = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    WinPlayPlasmaButton(
                        text = "Details",
                        onClick = onOpenDetail,
                        style = PlasmaButtonStyle.GHOST,
                        compact = true
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroPill(text: String, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.65f))
            .border(1.dp, accent.copy(alpha = 0.55f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(accent))
        Text(text, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun QuickActionChip(label: String, icon: ImageVector, accent: Color, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(WinPlayColors.ObsidianCard)
            .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
        Text(label, color = WinPlayColors.TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LibraryIconChip(icon: ImageVector, tint: Color, desc: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(WinPlayColors.ObsidianCard)
            .border(1.dp, WinPlayColors.GlassBorderStrong, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ConsoleGamePosterCard(
    game: GameEntity,
    canLaunchInApp: Boolean,
    onOpenDetail: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val engine = EngineType.byId(game.engineTypeId)
    val accent = Color(engine.accentHex)
    val coverFile = remember(game.coverPath) { game.coverPath?.let { File(it) }?.takeIf { it.isFile } }

    WinPlayGlassCard(
        accentColor = accent,
        cornerRadius = 18.dp,
        onClick = onOpenDetail
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DigitalCartridgePinBar(
                accent = accent,
                serialCode = engine.serialCode,
                trackLabel = engine.track.badge
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.78f)
                    .background(WinPlayColors.AmoledVoid)
            ) {
                if (coverFile != null) {
                    AsyncImage(
                        model = coverFile,
                        contentDescription = game.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    WinPlayProceduralCover(game.title, engine.shortBadge, accent, Modifier.fillMaxSize())
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))
                        )
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(7.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(engine.shortBadge, color = accent, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .clickable(onClick = onToggleFavorite)
                ) {
                    Icon(
                        imageVector = if (game.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "Favorite",
                        tint = if (game.isFavorite) WinPlayColors.StatusGold else Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.size(15.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(WinPlayColors.HeroPrimaryGradient)
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable(onClick = onPlay)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(19.dp))
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 10.dp)
            ) {
                Text(
                    text = game.title,
                    color = WinPlayColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = game.engineVersion.ifBlank { engine.displayName },
                        color = WinPlayColors.TextMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (canLaunchInApp) WinPlayColors.StatusGreen else WinPlayColors.StatusGold)
                        )
                        Text(formatPlayTime(game.playTimeMs), color = WinPlayColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleGameListCard(
    game: GameEntity,
    canLaunchInApp: Boolean,
    onOpenDetail: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val engine = EngineType.byId(game.engineTypeId)
    val accent = Color(engine.accentHex)
    val coverFile = remember(game.coverPath) { game.coverPath?.let { File(it) }?.takeIf { it.isFile } }

    WinPlayGlassCard(accentColor = accent, cornerRadius = 16.dp, onClick = onOpenDetail) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DigitalCartridgePinBar(
                accent = accent,
                serialCode = engine.serialCode,
                trackLabel = engine.track.badge
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 58.dp, height = 74.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(11.dp))
                ) {
                    if (coverFile != null) {
                        AsyncImage(model = coverFile, contentDescription = game.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        WinPlayProceduralCover(game.title, engine.shortBadge, accent, Modifier.fillMaxSize())
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(game.title, color = WinPlayColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(engine.shortBadge, color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Text("•", color = WinPlayColors.TextMuted, fontSize = 10.sp)
                        Text(formatPlayTime(game.playTimeMs), color = WinPlayColors.TextSecondary, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                        Text("•", color = WinPlayColors.TextMuted, fontSize = 10.sp)
                        Text(if (canLaunchInApp) "Ready" else "Plugin", color = if (canLaunchInApp) WinPlayColors.StatusGreen else WinPlayColors.StatusGold, fontSize = 10.sp)
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(WinPlayColors.ObsidianElevated)
                        .clickable(onClick = onToggleFavorite)
                ) {
                    Icon(
                        imageVector = if (game.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "Favorite",
                        tint = if (game.isFavorite) WinPlayColors.StatusGold else WinPlayColors.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(WinPlayColors.HeroPrimaryGradient)
                        .clickable(onClick = onPlay)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
