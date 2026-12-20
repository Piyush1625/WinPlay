package com.winplay.core.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winplay.core.data.db.GameEntity
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.WinPlayFilterPill
import com.winplay.core.ui.components.WinPlayGlassCard
import com.winplay.core.ui.components.WinPlayGroupedCard
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlaySectionHeader
import com.winplay.core.ui.components.WinPlaySegmentedBar
import com.winplay.core.ui.components.WinPlayToggle
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.sdk.WinPlayCheatProfile
import kotlin.math.roundToInt

/**
 * Pure Black AMOLED Tactical Game Trainer Dashboard.
 *
 * Structured into 3 clean, separated workspace tabs:
 * - **Trainer**: 2x2 interactive tactical cheat tiles (Money, Unlimited Life, Unlimited Gold, Speedhack)
 *   + 1-tap presets + custom money editor.
 * - **Modifiers**: 2x2 interactive combat, exploration & Ren'Py dev console tiles.
 * - **Stealth HUD**: Interactive live 16:9 mini-screen preview to tap any corner & tune opacity live.
 */
@Composable
fun CheatEngineScreen(
    games: List<GameEntity>,
    globalPreset: WinPlayCheatProfile,
    onUpdateGlobalPreset: (WinPlayCheatProfile) -> Unit,
    onUpdateGameCheat: (String, WinPlayCheatProfile) -> Unit,
    onApplyPresetToAllGames: (WinPlayCheatProfile) -> Unit,
    onLaunchWithCheats: (GameEntity) -> Unit
) {
    var selectedGameId by remember(games) { mutableStateOf<String?>(games.firstOrNull()?.id) }
    var activeSection by remember { mutableIntStateOf(0) }
    val selectedGame = games.firstOrNull { it.id == selectedGameId }
    val profile = selectedGame?.cheatProfile() ?: globalPreset
    var customMoneyDraft by remember(profile.moneyAmount) { mutableStateOf(profile.moneyAmount.toString()) }

    fun update(next: WinPlayCheatProfile) {
        if (selectedGame != null) onUpdateGameCheat(selectedGame.id, next)
        else onUpdateGlobalPreset(next)
    }

    val activeCount = remember(profile) {
        listOf(
            profile.moneyCheat,
            profile.unlimitedLife,
            profile.unlimitedGold,
            profile.oneHitKill,
            profile.noEncounters,
            profile.walkThroughWalls,
            profile.renpyDevConsole,
            profile.speedMultiplier > 1.0f
        ).count { it }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // 1. Clean Header + Target Game Selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                WinPlaySectionHeader(
                    eyebrow = if (profile.masterEnabled) "$activeCount modifier(s) armed" else "Trainer on standby",
                    title = "Cheat Engine"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        WinPlayFilterPill("Global Default", selectedGameId == null, { selectedGameId = null }, WinPlayColors.StatusGold)
                    }
                    items(games, key = { it.id }) { game ->
                        WinPlayFilterPill(game.title.take(20), selectedGameId == game.id, { selectedGameId = game.id })
                    }
                }
            }
        }

        // 2. Power Core Master Control Card
        item {
            WinPlayGlassCard(
                accentColor = if (profile.masterEnabled) WinPlayColors.StatusGold else WinPlayColors.HairlineBorder,
                cornerRadius = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (profile.masterEnabled) WinPlayColors.StatusGold.copy(alpha = 0.16f) else WinPlayColors.SurfaceMid)
                                    .border(1.dp, if (profile.masterEnabled) WinPlayColors.StatusGold.copy(alpha = 0.5f) else WinPlayColors.HairlineBorder, RoundedCornerShape(10.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = if (profile.masterEnabled) WinPlayColors.StatusGold else WinPlayColors.TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = selectedGame?.title ?: "Global Trainer",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (profile.masterEnabled) "ARMED • $activeCount ACTIVE" else "STANDBY • TAP TO ARM",
                                    color = if (profile.masterEnabled) WinPlayColors.StatusGold else WinPlayColors.TextMuted,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        WinPlayToggle(
                            checked = profile.masterEnabled,
                            onCheckedChange = { update(profile.copy(masterEnabled = it)) },
                            activeColor = WinPlayColors.StatusGold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        if (selectedGame != null) {
                            WinPlayPlasmaButton(
                                text = "Launch & Inject",
                                onClick = {
                                    if (!profile.masterEnabled) update(profile.copy(masterEnabled = true))
                                    onLaunchWithCheats(selectedGame)
                                },
                                icon = Icons.Rounded.PlayArrow,
                                style = PlasmaButtonStyle.GOLD,
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        WinPlayPlasmaButton(
                            text = "Sync All Games",
                            onClick = { onApplyPresetToAllGames(profile) },
                            icon = Icons.Rounded.Sync,
                            style = PlasmaButtonStyle.GHOST,
                            compact = true,
                            modifier = if (selectedGame == null) Modifier.fillMaxWidth() else Modifier
                        )
                    }
                }
            }
        }

        // 3. Separated Workspace Tabs
        item {
            WinPlaySegmentedBar(
                options = listOf("Core Cheats", "Modifiers", "Stealth Corner"),
                selectedIndex = activeSection,
                onSelect = { activeSection = it }
            )
        }

        when (activeSection) {
            0 -> {
                // Quick Archetype Presets
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            WinPlayFilterPill("Rich", false, {
                                update(profile.copy(masterEnabled = true, moneyCheat = true, moneyAmount = 9_999_999L, unlimitedGold = true))
                            }, WinPlayColors.StatusGold)
                        }
                        item {
                            WinPlayFilterPill("Immortal", false, {
                                update(profile.copy(masterEnabled = true, unlimitedLife = true, oneHitKill = true))
                            }, WinPlayColors.StatusGreen)
                        }
                        item {
                            WinPlayFilterPill("Speedrun", false, {
                                update(profile.copy(masterEnabled = true, speedMultiplier = 2.0f, noEncounters = true, walkThroughWalls = true))
                            })
                        }
                        item {
                            WinPlayFilterPill("Reset All", false, {
                                update(WinPlayCheatProfile(stealthCornerOpacity = profile.stealthCornerOpacity, stealthCornerPosition = profile.stealthCornerPosition))
                            }, WinPlayColors.StatusRed)
                        }
                    }
                }

                // 2x2 Fuller Hardware-Grade Tactical Cheat Tiles
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalCheatTile(
                                icon = Icons.Rounded.MonetizationOn,
                                title = "Money Cheat",
                                description = "Locks cash, credits & store currency to your target",
                                footerLabel = "TARGET",
                                statusText = if (profile.moneyCheat) "\$${formatCompactAmount(profile.moneyAmount)}" else "STANDBY",
                                active = profile.moneyCheat,
                                accent = WinPlayColors.StatusGold,
                                onClick = { update(profile.copy(masterEnabled = true, moneyCheat = !profile.moneyCheat)) },
                                modifier = Modifier.weight(1f)
                            )
                            TacticalCheatTile(
                                icon = Icons.Rounded.Favorite,
                                title = "Unlimited Life",
                                description = "Blocks damage & locks HP, MP & energy at 100%",
                                footerLabel = "SHIELD",
                                statusText = if (profile.unlimitedLife) "GOD MODE" else "STANDBY",
                                active = profile.unlimitedLife,
                                accent = WinPlayColors.StatusGreen,
                                onClick = { update(profile.copy(masterEnabled = true, unlimitedLife = !profile.unlimitedLife)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalCheatTile(
                                icon = Icons.Rounded.AutoFixHigh,
                                title = "Unlimited Gold",
                                description = "Permanently pins your Gold & coin vault to max",
                                footerLabel = "VAULT",
                                statusText = if (profile.unlimitedGold) "9.9M LOCK" else "STANDBY",
                                active = profile.unlimitedGold,
                                accent = WinPlayColors.StatusGold,
                                onClick = { update(profile.copy(masterEnabled = true, unlimitedGold = !profile.unlimitedGold)) },
                                modifier = Modifier.weight(1f)
                            )
                            val speedLevel = profile.speedMultiplier.toInt().coerceIn(1, 4)
                            val nextSpeed = when (speedLevel) {
                                1 -> 2.0f
                                2 -> 3.0f
                                3 -> 4.0f
                                else -> 1.0f
                            }
                            TacticalCheatTile(
                                icon = Icons.Rounded.Speed,
                                title = "Game Speed",
                                description = "Tap to cycle live engine loop speed (1x to 4x)",
                                footerLabel = "CLOCK",
                                statusText = "${speedLevel}x",
                                active = speedLevel > 1,
                                accent = WinPlayColors.AccentBlue,
                                gaugeSegments = 4,
                                filledGaugeSegments = speedLevel,
                                onClick = { update(profile.copy(masterEnabled = true, speedMultiplier = nextSpeed)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Expandable Money Amount Customizer
                item {
                    AnimatedVisibility(visible = profile.moneyCheat) {
                        WinPlayGroupedCard(title = "Money Cheat Target Value") {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = customMoneyDraft,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(9)
                                        customMoneyDraft = digits
                                        digits.toLongOrNull()?.let { amt ->
                                            update(profile.copy(masterEnabled = true, moneyCheat = true, moneyAmount = amt))
                                        }
                                    },
                                    label = { Text("Exact Amount", fontSize = 11.sp) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = WinPlayColors.StatusGold,
                                        unfocusedBorderColor = WinPlayColors.HairlineBorder,
                                        focusedContainerColor = WinPlayColors.AmoledBlack,
                                        unfocusedContainerColor = WinPlayColors.AmoledBlack
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(
                                        listOf(50_000L to "\$50K", 500_000L to "\$500K", 999_999L to "\$999K", 9_999_999L to "\$9.9M")
                                    ) { (amt, lbl) ->
                                        WinPlayFilterPill(lbl, profile.moneyAmount == amt, {
                                            customMoneyDraft = amt.toString()
                                            update(profile.copy(masterEnabled = true, moneyCheat = true, moneyAmount = amt))
                                        }, WinPlayColors.StatusGold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // 2x2 Fuller Tactical Modifiers Grid
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalCheatTile(
                                icon = Icons.Rounded.FlashOn,
                                title = "1-Hit Kill",
                                description = "Amplifies player hits to 9,999,999 instant damage",
                                footerLabel = "DAMAGE",
                                statusText = if (profile.oneHitKill) "9.9M HIT" else "NORMAL",
                                active = profile.oneHitKill,
                                accent = WinPlayColors.StatusRed,
                                onClick = { update(profile.copy(masterEnabled = true, oneHitKill = !profile.oneHitKill)) },
                                modifier = Modifier.weight(1f)
                            )
                            TacticalCheatTile(
                                icon = Icons.Rounded.VisibilityOff,
                                title = "No Encounters",
                                description = "Suppresses random world & dungeon enemy spawns",
                                footerLabel = "SPAWNS",
                                statusText = if (profile.noEncounters) "PEACEFUL" else "DEFAULT",
                                active = profile.noEncounters,
                                accent = WinPlayColors.AccentBlue,
                                onClick = { update(profile.copy(masterEnabled = true, noEncounters = !profile.noEncounters)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalCheatTile(
                                icon = Icons.Rounded.Shield,
                                title = "Walk Thru Walls",
                                description = "Disables map tile collision to explore freely",
                                footerLabel = "COLLISION",
                                statusText = if (profile.walkThroughWalls) "NOCLIP" else "SOLID",
                                active = profile.walkThroughWalls,
                                accent = WinPlayColors.AccentViolet,
                                onClick = { update(profile.copy(masterEnabled = true, walkThroughWalls = !profile.walkThroughWalls)) },
                                modifier = Modifier.weight(1f)
                            )
                            TacticalCheatTile(
                                icon = Icons.Rounded.Code,
                                title = "Ren'Py Console",
                                description = "Unlocks Shift+O dev console & unseen text skip",
                                footerLabel = "DEV MODE",
                                statusText = if (profile.renpyDevConsole) "UNLOCKED" else "LOCKED",
                                active = profile.renpyDevConsole,
                                accent = WinPlayColors.StatusGold,
                                onClick = {
                                    val next = !profile.renpyDevConsole
                                    update(profile.copy(masterEnabled = true, renpyDevConsole = next, renpyForceSkip = next))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            2 -> {
                // Interactive Live Mini-Screen Corner & Transparency Preview!
                item {
                    WinPlayGroupedCard(title = "Interactive Stealth Corner Preview") {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(
                                "Tap any corner inside the preview screen below to place your hidden in-game cheat button.",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 11.5.sp
                            )

                            // Live 16:9 Mini Game Screen Preview
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(WinPlayColors.AmoledBlack)
                                    .border(1.dp, WinPlayColors.HairlineStrong, RoundedCornerShape(12.dp))
                            ) {
                                Text(
                                    text = "GAME VIEWPORT",
                                    color = WinPlayColors.TextMuted,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.align(Alignment.Center)
                                )

                                val corners = listOf(
                                    "TOP_LEFT" to Alignment.TopStart,
                                    "TOP_RIGHT" to Alignment.TopEnd,
                                    "BOTTOM_LEFT" to Alignment.BottomStart,
                                    "BOTTOM_RIGHT" to Alignment.BottomEnd
                                )
                                corners.forEach { (id, align) ->
                                    val isSelected = profile.stealthCornerPosition.equals(id, true)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .align(align)
                                            .padding(10.dp)
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) Color.Black else WinPlayColors.SurfaceLow)
                                            .border(
                                                width = 1.dp,
                                                color = if (isSelected) WinPlayColors.StatusGold else WinPlayColors.HairlineBorder,
                                                shape = CircleShape
                                            )
                                            .alpha(if (isSelected) profile.stealthCornerOpacity.coerceIn(0.08f, 1f) else 0.35f)
                                            .clickable { update(profile.copy(stealthCornerPosition = id)) }
                                    ) {
                                        if (isSelected) {
                                            Icon(Icons.Rounded.Bolt, contentDescription = id, tint = WinPlayColors.StatusGold, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Transparency", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                    Text("${(profile.stealthCornerOpacity * 100).roundToInt()}%", color = WinPlayColors.StatusGold, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                                }
                                Slider(
                                    value = profile.stealthCornerOpacity,
                                    onValueChange = { update(profile.copy(stealthCornerOpacity = it)) },
                                    valueRange = 0.06f..0.85f,
                                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = WinPlayColors.StatusGold)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TacticalCheatTile(
    icon: ImageVector,
    title: String,
    description: String,
    footerLabel: String,
    statusText: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    gaugeSegments: Int = 0,
    filledGaugeSegments: Int = 0
) {
    val border by animateColorAsState(
        targetValue = if (active) accent.copy(alpha = 0.72f) else WinPlayColors.HairlineBorder,
        animationSpec = tween(180),
        label = "tile_border"
    )
    val bg by animateColorAsState(
        targetValue = if (active) accent.copy(alpha = 0.08f) else WinPlayColors.SurfaceLow,
        animationSpec = tween(180),
        label = "tile_bg"
    )

    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .height(152.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(15.dp))
            .clickable(onClick = onClick)
            .padding(13.dp)
    ) {
        // Top Row: Sculpted Icon Container + Live ON/OFF Pill Badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) accent.copy(alpha = 0.16f) else WinPlayColors.SurfaceMid)
                    .border(1.dp, if (active) accent.copy(alpha = 0.45f) else WinPlayColors.HairlineBorder, RoundedCornerShape(10.dp))
            ) {
                Icon(icon, contentDescription = null, tint = if (active) accent else WinPlayColors.TextPrimary, modifier = Modifier.size(18.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (active) accent.copy(alpha = 0.16f) else WinPlayColors.SurfaceMid)
                    .border(1.dp, if (active) accent.copy(alpha = 0.45f) else WinPlayColors.HairlineBorder, RoundedCornerShape(7.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (active) accent else WinPlayColors.TextMuted)
                )
                Text(
                    text = if (active) "ON" else "OFF",
                    color = if (active) accent else WinPlayColors.TextMuted,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Middle Block: Title + Purposeful 2-Line Description
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = description,
                color = WinPlayColors.TextSecondary,
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Bottom Telemetry Footer: Hairline Divider + Live Value / Segmented Gauge
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            HorizontalDivider(
                color = if (active) accent.copy(alpha = 0.25f) else WinPlayColors.HairlineBorder,
                thickness = 0.8.dp
            )
            if (gaugeSegments > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        for (i in 1..gaugeSegments) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (i <= filledGaugeSegments) (if (active) accent else Color.White) else WinPlayColors.SurfaceHigh)
                            )
                        }
                    }
                    Text(
                        text = statusText,
                        color = if (active) accent else WinPlayColors.TextPrimary,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = footerLabel,
                        color = WinPlayColors.TextMuted,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = statusText,
                        color = if (active) accent else WinPlayColors.TextSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun formatCompactAmount(v: Long): String = when {
    v >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", v / 1_000_000.0)
    v >= 1_000L -> "${v / 1_000L}K"
    else -> v.toString()
}
