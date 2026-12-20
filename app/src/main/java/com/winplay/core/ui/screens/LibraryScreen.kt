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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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

/**
 * Pure Black AMOLED Fluid Console Home & Library (WinPlay v3.0).
 *
 * Features:
 * - Sculpted custom WinPlayIcons across every control, dock tile, and card.
 * - Always-accessible Unified Pill Search Capsule with inline Grid/List & Add controls.
 * - Custom Collection Shelves (`All`, `Favorites`, `Playing`, `Visual Novels`, `RPGs`, `Completed`).
 * - Full-width Featured Spotlight Hero Banner with auto-extracted cover art & readiness indicator.
 * - Ultra-compact top quick-action pill strip (`Folder`, `ZIP`, `Scan`, `AI Heal`) placed upward right below Search.
 * - Zero-overlap Poster & List Cards with dedicated badge zones and quick action footers.
 */
@Composable
fun LibraryScreen(
    games: List<GameEntity>,
    installedRuntimeCount: Int,
    totalModCount: Int,
    totalSnapshotCount: Int,
    selfHealCount: Int,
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
    onRunSelfHealAndAudit: () -> Unit,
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
    val favCount = remember(games) { games.count { it.isFavorite } }

    LazyVerticalGrid(
        columns = if (gridView) GridCells.Adaptive(minSize = 160.dp) else GridCells.Fixed(1),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // 1. Sleek Console Deck Header + Unified Pill Search Capsule
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "WinPlay",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(WinPlayColors.StatusGreen.copy(alpha = 0.14f))
                                    .border(1.dp, WinPlayColors.StatusGreen.copy(alpha = 0.4f), CircleShape)
                                    .clickable(onClick = onRunSelfHealAndAudit)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(WinPlayIcons.AiShield, contentDescription = null, tint = WinPlayColors.StatusGreen, modifier = Modifier.size(11.dp))
                                Text(
                                    text = if (selfHealCount > 0) "AI • $selfHealCount FIXED" else "AI READY",
                                    color = WinPlayColors.StatusGreen,
                                    fontSize = 8.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${games.size} titles • ${installedRuntimeCount + 4} engines • ${formatPlayTime(totalPlayMs)}",
                            color = WinPlayColors.TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LibraryIconChip(
                            icon = WinPlayIcons.PlayTriangle,
                            desc = "Launch Live UI Sandbox",
                            tint = WinPlayColors.StatusGreen
                        ) { onLaunchSandboxDemo() }
                        LibraryIconChip(
                            icon = if (gridView) WinPlayIcons.ListRows else WinPlayIcons.GridTiles,
                            desc = "Switch Layout"
                        ) { onToggleGridView(!gridView) }
                        Box {
                            WinPlayPlasmaButton(
                                text = "Import",
                                onClick = { addMenuExpanded = true },
                                icon = Icons.Rounded.Add,
                                style = PlasmaButtonStyle.PRIMARY,
                                compact = true
                            )
                            DropdownMenu(expanded = addMenuExpanded, onDismissRequest = { addMenuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text("Add Game Folder", fontSize = 13.sp) },
                                    leadingIcon = { Icon(WinPlayIcons.FolderPlus, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    onClick = { addMenuExpanded = false; onPickSingleGameFolder() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Auto-Scan Parent Folder", fontSize = 13.sp) },
                                    leadingIcon = { Icon(WinPlayIcons.RadarScan, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    onClick = { addMenuExpanded = false; onPickLibraryParentFolder() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Import .zip Archive", fontSize = 13.sp) },
                                    leadingIcon = { Icon(WinPlayIcons.ZipCube, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    onClick = { addMenuExpanded = false; onPickZipArchive() }
                                )
                            }
                        }
                    }
                }

                // Unified Fluid Pill Search Capsule
                WinPlaySearchCapsule(
                    query = searchQuery,
                    onQueryChange = onSearchChange,
                    placeholder = "Search games, engines, or collections..."
                )

                // Ultra-Compact Top Action Strip (Folder, ZIP, Scan, AI Heal — slim 31dp row upward!)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CompactLibraryActionPill(
                        icon = WinPlayIcons.FolderPlus,
                        label = "Folder",
                        accent = Color.White,
                        onClick = onPickSingleGameFolder,
                        modifier = Modifier.weight(1f)
                    )
                    CompactLibraryActionPill(
                        icon = WinPlayIcons.ZipCube,
                        label = "ZIP",
                        accent = WinPlayColors.AccentBlue,
                        onClick = onPickZipArchive,
                        modifier = Modifier.weight(1f)
                    )
                    CompactLibraryActionPill(
                        icon = WinPlayIcons.RadarScan,
                        label = "Scan",
                        accent = WinPlayColors.StatusGreen,
                        onClick = onPickLibraryParentFolder,
                        modifier = Modifier.weight(1f)
                    )
                    CompactLibraryActionPill(
                        icon = WinPlayIcons.AiShield,
                        label = "AI Heal",
                        accent = WinPlayColors.StatusGold,
                        onClick = onRunSelfHealAndAudit,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!hasAllFilesAccess) {
                    WinPlayGlassCard(accentColor = WinPlayColors.StatusGold, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = WinPlayColors.StatusGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Unlock Instant Direct Storage", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Text("Enables 1–2s Progressive Ren'Py .rpa streaming & fast cover scan.", color = WinPlayColors.TextSecondary, fontSize = 10.5.sp)
                            }
                            Spacer(Modifier.width(8.dp))
                            WinPlayPlasmaButton("Grant", onRequestAllFilesAccess, style = PlasmaButtonStyle.GOLD, compact = true)
                        }
                    }
                }
            }
        }

        // 2. Featured Spotlight Hero Showcase Banner
        if (spotlightGame != null && searchQuery.isBlank() && engineFilter == null && selectedCollection == "ALL") {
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

        // 3. Collection Shelves + Engine Filters + Sort Strip (Tight, zero awkward gaps!)
        if (games.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Text(
                                text = "COLLECTIONS",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.9.sp
                            )
                            Text(
                                text = "${filteredGames.size}/${games.size}",
                                color = WinPlayColors.TextMuted,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            if (totalModCount > 0 || totalSnapshotCount > 0) {
                                Text(
                                    text = "• ${totalModCount}m • ${totalSnapshotCount}s",
                                    color = WinPlayColors.TextMuted,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                                .clip(RoundedCornerShape(9.dp))
                                .background(WinPlayColors.SurfaceLow)
                                .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(9.dp))
                                .clickable { onSortModeChange(nextSort) }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(Icons.Rounded.Sort, contentDescription = null, tint = WinPlayColors.TextSecondary, modifier = Modifier.size(12.dp))
                            Text(sortMode.lowercase().replaceFirstChar { it.uppercase() }, color = WinPlayColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            WinPlayFilterPill("All (${games.size})", selectedCollection == "ALL" && engineFilter == null, {
                                selectedCollection = "ALL"
                                onEngineFilterChange(null)
                            })
                        }
                        item {
                            WinPlayFilterPill("Favorites ($favCount)", selectedCollection == "FAVORITES", {
                                selectedCollection = if (selectedCollection == "FAVORITES") "ALL" else "FAVORITES"
                            }, WinPlayColors.StatusGold)
                        }
                        items(listOf("Playing", "Visual Novels", "RPGs", "Completed")) { shelf ->
                            val cnt = games.count { it.collectionTag.equals(shelf, true) }
                            if (cnt > 0) {
                                WinPlayFilterPill("$shelf ($cnt)", selectedCollection.equals(shelf, true), {
                                    selectedCollection = if (selectedCollection.equals(shelf, true)) "ALL" else shelf
                                }, WinPlayColors.AccentBlue)
                            }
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
                            WinPlayFilterPill("Trainer", false, onOpenCheatsTab, WinPlayColors.StatusGold, icon = WinPlayIcons.TrainerBolt)
                        }
                    }
                }
            }
        }

        // 5. Empty State
        if (filteredGames.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                WinPlayGlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().padding(26.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(WinPlayColors.SurfaceMid)
                                .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(15.dp))
                        ) {
                            Icon(WinPlayIcons.ConsoleHome, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
                        }
                        Text(
                            text = if (games.isEmpty()) "Your Console Deck is Ready" else "No Matching Titles",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (games.isEmpty()) {
                                "Import any Ren'Py 8/7, RPG Maker MV/MZ/XP/VX, Godot, Flash (.swf), HTML5, Twine, or Windows game folder or .zip archive."
                            } else {
                                "Clear your search or switch collection tabs above."
                            },
                            color = WinPlayColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            WinPlayPlasmaButton("Add Folder", onPickSingleGameFolder, Modifier.weight(1f), WinPlayIcons.FolderPlus, PlasmaButtonStyle.PRIMARY, compact = true)
                            WinPlayPlasmaButton("Import .zip", onPickZipArchive, Modifier.weight(1f), WinPlayIcons.ZipCube, PlasmaButtonStyle.GHOST, compact = true)
                        }
                    }
                }
            }
        }

        // 6. Rich, Non-Overlapping Game Cards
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
            .height(186.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(WinPlayColors.SurfaceLow)
            .border(1.dp, engineAccent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenDetail)
    ) {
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
                        0f to Color(0x88000000),
                        0.45f to Color(0xAA000000),
                        1f to Color(0xFA000000)
                    )
                )
        )

        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize().padding(15.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeroBadgePill(if (game.lastPlayedMs > 0L) "CONTINUE" else "SPOTLIGHT", engineAccent, Color.White)
                    HeroBadgePill(engine.shortBadge, null, WinPlayColors.TextPrimary)
                    if (isReady) {
                        HeroBadgePill("READY", WinPlayColors.StatusGreen, WinPlayColors.StatusGreen)
                    } else {
                        Box(modifier = Modifier.clickable(onClick = onInstallEngine)) {
                            HeroBadgePill("GET ENGINE", WinPlayColors.StatusGold, WinPlayColors.StatusGold)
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

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = game.title,
                        color = Color.White,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            text = "${engine.displayName} • ${game.collectionTag}",
                            color = WinPlayColors.TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text("• ${formatPlayTime(game.playTimeMs)}", color = WinPlayColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        if (cheatArmed) {
                            Text("• CHEATS", color = WinPlayColors.StatusGold, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (isReady) {
                        WinPlayPlasmaButton(
                            text = if (game.lastPlayedMs > 0L) "Resume Game" else "Play Now",
                            onClick = onPlay,
                            icon = WinPlayIcons.PlayTriangle,
                            style = PlasmaButtonStyle.PRIMARY,
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                        HeroCompactActionButton(WinPlayIcons.TrainerBolt, "Cheats", WinPlayColors.StatusGold, onPlayWithCheats)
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
                    HeroCompactActionButton(WinPlayIcons.SystemDial, "Manage", Color.White, onOpenDetail)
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
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xCC000000))
            .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        if (dotColor != null) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(dotColor))
        }
        Text(text, color = textColor, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun HeroCompactActionButton(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(Color(0xD912121A))
            .border(1.dp, WinPlayColors.HairlineStrong, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(15.dp))
        Text(label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun CompactLibraryActionPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .height(31.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(WinPlayColors.SurfaceLow)
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LibraryIconChip(
    icon: ImageVector,
    desc: String,
    tint: Color = WinPlayColors.TextPrimary,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(35.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(WinPlayColors.SurfaceLow)
            .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(17.dp))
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

    WinPlayGlassCard(cornerRadius = 16.dp, onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(1.26f)) {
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

                Box(modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
                    HeroBadgePill(engine.shortBadge, engineAccent, Color.White)
                }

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

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(11.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(game.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${game.collectionTag} • ${if (game.playTimeMs > 0L) formatPlayTime(game.playTimeMs) else game.engineVersion}",
                        color = WinPlayColors.TextSecondary,
                        fontSize = 10.sp,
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
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color.White)
                            .clickable(onClick = onPlay)
                    ) {
                        Icon(WinPlayIcons.PlayTriangle, contentDescription = "Play", tint = Color.Black, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play", color = Color.Black, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(31.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(WinPlayColors.SurfaceMid)
                            .border(1.dp, if (cheatArmed) WinPlayColors.StatusGold.copy(alpha = 0.5f) else WinPlayColors.HairlineBorder, RoundedCornerShape(9.dp))
                            .clickable(onClick = onPlayWithCheats)
                    ) {
                        Icon(WinPlayIcons.TrainerBolt, contentDescription = "Cheats", tint = WinPlayColors.StatusGold, modifier = Modifier.size(15.dp))
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(31.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(WinPlayColors.SurfaceMid)
                            .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(9.dp))
                            .clickable(onClick = onOpen)
                    ) {
                        Icon(WinPlayIcons.SystemDial, contentDescription = "Details", tint = WinPlayColors.TextPrimary, modifier = Modifier.size(14.dp))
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

    WinPlayGlassCard(cornerRadius = 15.dp, onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(12.dp))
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
                    Text(game.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (game.isFavorite) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = WinPlayColors.StatusGold, modifier = Modifier.size(13.dp))
                    }
                }
                Text("${engine.displayName} • ${game.collectionTag}", color = WinPlayColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(if (isReady) WinPlayColors.StatusGreen else WinPlayColors.StatusGold))
                    Text(
                        text = if (isReady) "Ready • ${formatPlayTime(game.playTimeMs)}" else "Engine Pack Needed",
                        color = WinPlayColors.TextMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    if (cheatArmed) {
                        Text("• CHEATS", color = WinPlayColors.StatusGold, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onToggleFavorite)
            ) {
                Icon(
                    imageVector = if (game.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = "Favorite",
                    tint = if (game.isFavorite) WinPlayColors.StatusGold else WinPlayColors.TextMuted,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            WinPlayPlasmaButton("Play", onPlay, icon = WinPlayIcons.PlayTriangle, style = PlasmaButtonStyle.PRIMARY, compact = true)
        }
    }
}
