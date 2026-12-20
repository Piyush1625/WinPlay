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
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.winplay.core.data.db.GameEntity
import com.winplay.core.scanner.EngineType
import com.winplay.core.scanner.ExecutionBackend
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatPlayTime
import java.io.File

@Composable
fun LibraryScreen(
    games: List<GameEntity>,
    searchQuery: String,
    engineFilter: String?,
    hasAllFilesAccess: Boolean,
    onSearchChange: (String) -> Unit,
    onEngineFilterChange: (String?) -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onPickSingleGameFolder: () -> Unit,
    onPickLibraryParentFolder: () -> Unit,
    onPickZipArchive: () -> Unit,
    onOpenGameDetail: (GameEntity) -> Unit,
    onQuickPlay: (GameEntity) -> Unit,
    onToggleFavorite: (GameEntity) -> Unit
) {
    var addMenuExpanded by remember { mutableStateOf(false) }

    val filteredGames = remember(games, searchQuery, engineFilter) {
        games.filter { g ->
            val matchQuery = searchQuery.isBlank() ||
                g.title.contains(searchQuery, ignoreCase = true) ||
                g.engineVersion.contains(searchQuery, ignoreCase = true) ||
                g.subRuntimeHint.contains(searchQuery, ignoreCase = true)
            val matchEngine = engineFilter == null || g.engineTypeId == engineFilter
            matchQuery && matchEngine
        }
    }

    val lastPlayedGame = remember(games) {
        games.filter { it.lastPlayedMs > 0L }.maxByOrNull { it.lastPlayedMs }
    }

    Scaffold(
        floatingActionButton = {
            Box {
                ExtendedFloatingActionButton(
                    onClick = { addMenuExpanded = true },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Add Game") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
                DropdownMenu(
                    expanded = addMenuExpanded,
                    onDismissRequest = { addMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Add Single Game Folder") },
                        leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                        onClick = {
                            addMenuExpanded = false
                            onPickSingleGameFolder()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Auto-Scan Parent Library Folder") },
                        leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                        onClick = {
                            addMenuExpanded = false
                            onPickLibraryParentFolder()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Import .zip Game Archive") },
                        leadingIcon = { Icon(Icons.Rounded.Archive, contentDescription = null) },
                        onClick = {
                            addMenuExpanded = false
                            onPickZipArchive()
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 164.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 12.dp,
                bottom = 96.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Header + Search
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                text = "WinPlay",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${games.size} title(s) • Modular Multi-Engine Console",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SportsEsports,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(10.dp).size(22.dp)
                            )
                        }
                    }

                    if (!hasAllFilesAccess) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0x28F59E0B)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0x66F59E0B), RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(Icons.Rounded.Security, contentDescription = null, tint = WinPlayColors.AmberWarn)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Enable Fast Native Storage", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(
                                        "Grants direct POSIX scanning & zero-lag asset streaming for large PC/RPG Maker/Ren'Py folders.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                FilledTonalButton(onClick = onRequestAllFilesAccess) {
                                    Text("Grant")
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search games, engines, or versions...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = engineFilter == null,
                                onClick = { onEngineFilterChange(null) },
                                label = { Text("All (${games.size})") }
                            )
                        }
                        items(EngineType.entries) { engine ->
                            val count = games.count { it.engineTypeId == engine.id }
                            if (count > 0) {
                                FilterChip(
                                    selected = engineFilter == engine.id,
                                    onClick = {
                                        onEngineFilterChange(if (engineFilter == engine.id) null else engine.id)
                                    },
                                    label = { Text("${engine.shortBadge} ($count)") }
                                )
                            }
                        }
                    }
                }
            }

            // Hero Continue-Playing Banner
            if (lastPlayedGame != null && searchQuery.isBlank() && engineFilter == null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HeroContinueCard(
                        game = lastPlayedGame,
                        onOpen = { onOpenGameDetail(lastPlayedGame) },
                        onPlay = { onQuickPlay(lastPlayedGame) }
                    )
                }
            }

            // Empty State
            if (filteredGames.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ElevatedCard(
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth().padding(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = if (games.isEmpty()) "Your WinPlay Console is Ready" else "No matching games",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Point WinPlay at any game folder or .zip archive — zero .exe required. Automatically detects RPG Maker MV/MZ/XP/VX/2003, Ren'Py 7/8, Godot 3/4, Flash .swf, HTML5/Twine/WebGL, and Windows .exe.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilledTonalButton(onClick = onPickSingleGameFolder) {
                                    Text("Add Game Folder")
                                }
                                FilledTonalButton(onClick = onPickZipArchive) {
                                    Text("Import .zip")
                                }
                            }
                        }
                    }
                }
            }

            // Game Cover Grid
            items(filteredGames, key = { it.id }) { game ->
                GameCoverCard(
                    game = game,
                    onClick = { onOpenGameDetail(game) },
                    onQuickPlay = { onQuickPlay(game) },
                    onToggleFavorite = { onToggleFavorite(game) }
                )
            }
        }
    }
}

@Composable
private fun HeroContinueCard(
    game: GameEntity,
    onOpen: () -> Unit,
    onPlay: () -> Unit
) {
    val engine = EngineType.byId(game.engineTypeId)
    val accent = Color(engine.accentHex)

    ElevatedCard(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF0E1729), accent.copy(alpha = 0.22f))
                    )
                )
        ) {
            game.coverPath?.let { path ->
                val f = File(path)
                if (f.isFile) {
                    AsyncImage(
                        model = f,
                        contentDescription = game.title,
                        contentScale = ContentScale.Crop,
                        alpha = 0.30f,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxSize().padding(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CONTINUE PLAYING",
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${engine.displayName} • ${formatPlayTime(game.playTimeMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Surface(
                    shape = CircleShape,
                    color = accent,
                    modifier = Modifier.size(52.dp).clickable(onClick = onPlay)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play",
                            tint = Color(0xFF061019),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GameCoverCard(
    game: GameEntity,
    onClick: () -> Unit,
    onQuickPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val engine = EngineType.byId(game.engineTypeId)
    val accent = Color(engine.accentHex)
    val artFile = remember(game.coverPath, game.iconPath) {
        listOfNotNull(game.coverPath, game.iconPath).map { File(it) }.firstOrNull { it.isFile }
    }

    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.35f)
                    .background(
                        Brush.verticalGradient(
                            listOf(accent.copy(alpha = 0.25f), Color(0xFF0C1220))
                        )
                    )
            ) {
                if (artFile != null) {
                    AsyncImage(
                        model = artFile,
                        contentDescription = game.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = game.title.take(2).uppercase(),
                        color = accent,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                // Engine badge pill
                Surface(
                    color = Color(0xCC07090F),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                ) {
                    Text(
                        text = engine.shortBadge,
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                // Favorite button
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Icon(
                        imageVector = if (game.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (game.isFavorite) WinPlayColors.AmberWarn else Color.White
                    )
                }

                // Built-in / Plugin indicator chip
                val modeTag = when (engine.backend) {
                    ExecutionBackend.BUILTIN_WEBVIEW -> "BUILT-IN"
                    ExecutionBackend.EXTERNAL_PLUGIN -> "PLUGIN"
                    ExecutionBackend.WINDOWS_HANDOFF -> "HANDOFF"
                }
                Surface(
                    color = Color(0xAA000000),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                ) {
                    Text(
                        text = modeTag,
                        color = Color(0xFFCBD5E1),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (game.playTimeMs > 0L) formatPlayTime(game.playTimeMs) else game.engineVersion,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    modifier = Modifier.size(34.dp).clickable(onClick = onQuickPlay)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
