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
import androidx.compose.material.icons.rounded.Sync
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
import com.winplay.core.ui.components.WinPlayGroupDivider
import com.winplay.core.ui.components.WinPlayGroupedCard
import com.winplay.core.ui.components.WinPlayIcons
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlaySectionHeader
import com.winplay.core.ui.components.WinPlaySegmentedBar
import com.winplay.core.ui.components.WinPlayToggle
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.sdk.WinPlayCheatProfile
import kotlin.math.roundToInt

/**
 * Obsidian Glass Console Tactical Game Trainer (WinPlay v4.0).
 *
 * 16 Custom-Icon Cheat Modules across 3 structured workspaces:
 * - **Core Cheats (8 tiles):** Money Cheat, Unlimited Life, Unlimited Gold, Game Speed (1x–4x),
 *   Infinite Mana/MP/TP, XP Multiplier (1x–10x), Free Shopping, Always Crit & Max Stats.
 * - **Modifiers (8 tiles):** 1-Hit Kill, No Encounters, Walk Thru Walls, Instant Escape,
 *   Ren'Py Dev Console, Unlock CG Gallery, Force Rollback, Auto-Backup Guard.
 * - **Stealth HUD:** Interactive 16:9 corner placement (guaranteed zero overlap with Top-Left Menu!),
 *   opacity slider, 3-Finger Stealth Tap Gesture toggle, and Freeze-Lock summary.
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
            profile.infiniteMpTp,
            profile.xpMultiplier > 1.0f,
            profile.freeShopping,
            profile.alwaysCritMaxStats,
            profile.oneHitKill,
            profile.noEncounters,
            profile.walkThroughWalls,
            profile.instantEscapeBattle,
            profile.renpyDevConsole,
            profile.renpyUnlockGallery,
            profile.renpyForceRollback,
            profile.speedMultiplier > 1.0f
        ).count { it }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // 1. Header + Target Game Pill Selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WinPlaySectionHeader(
                    eyebrow = if (profile.masterEnabled) "$activeCount of 15 modules armed" else "15 universal engine cheats ready",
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
                cornerRadius = 18.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (profile.masterEnabled) WinPlayColors.StatusGold.copy(alpha = 0.16f) else WinPlayColors.SurfaceMid)
                                    .border(1.dp, if (profile.masterEnabled) WinPlayColors.StatusGold.copy(alpha = 0.5f) else WinPlayColors.HairlineBorder, RoundedCornerShape(12.dp))
                            ) {
                                Icon(
                                    imageVector = WinPlayIcons.TrainerBolt,
                                    contentDescription = null,
                                    tint = if (profile.masterEnabled) WinPlayColors.StatusGold else WinPlayColors.TextSecondary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(selectedGame?.title ?: "Global Trainer", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = if (profile.masterEnabled) "ARMED • $activeCount ACTIVE • ${profile.pinnedFreezeVars.size} FROZEN" else "STANDBY • TAP SWITCH TO ARM",
                                    color = if (profile.masterEnabled) WinPlayColors.StatusGold else WinPlayColors.TextMuted,
                                    fontSize = 9.5.sp,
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
                                icon = WinPlayIcons.PlayTriangle,
                                style = PlasmaButtonStyle.GOLD,
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        WinPlayPlasmaButton(
                            text = "Sync All",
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

        // 3. Separated 3-Workspace Segmented Switcher
        item {
            WinPlaySegmentedBar(
                options = listOf("Core (8)", "Modifiers (8)", "Stealth HUD"),
                selectedIndex = activeSection,
                onSelect = { activeSection = it }
            )
        }

        when (activeSection) {
            0 -> {
                // Curated 1-Tap Archetype Builds
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            WinPlayFilterPill("Tycoon", false, {
                                update(profile.copy(masterEnabled = true, moneyCheat = true, moneyAmount = 9_999_999L, unlimitedGold = true, freeShopping = true))
                            }, WinPlayColors.StatusGold)
                        }
                        item {
                            WinPlayFilterPill("Immortal God", false, {
                                update(profile.copy(masterEnabled = true, unlimitedLife = true, infiniteMpTp = true, alwaysCritMaxStats = true, oneHitKill = true))
                            }, WinPlayColors.StatusGreen)
                        }
                        item {
                            WinPlayFilterPill("Speedrun", false, {
                                update(profile.copy(masterEnabled = true, speedMultiplier = 3.0f, xpMultiplier = 5.0f, noEncounters = true, walkThroughWalls = true))
                            }, WinPlayColors.AccentBlue)
                        }
                        item {
                            WinPlayFilterPill("VN Explorer", false, {
                                update(profile.copy(masterEnabled = true, renpyDevConsole = true, renpyForceSkip = true, renpyUnlockGallery = true, renpyForceRollback = true))
                            }, WinPlayColors.AccentViolet)
                        }
                        item {
                            WinPlayFilterPill("Reset All", false, {
                                update(WinPlayCheatProfile(stealthCornerOpacity = profile.stealthCornerOpacity, stealthCornerPosition = profile.stealthCornerPosition))
                            }, WinPlayColors.StatusRed)
                        }
                    }
                }

                // 4x2 Fuller Hardware-Grade Core Cheat Tiles (8 Modules!)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(11.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalCheatTile(
                                icon = WinPlayIcons.MoneyVault,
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
                                icon = WinPlayIcons.HeartShield,
                                title = "Unlimited Life",
                                description = "Blocks damage & locks HP & energy permanently at 100%",
                                footerLabel = "SHIELD",
                                statusText = if (profile.unlimitedLife) "GOD MODE" else "STANDBY",
                                active = profile.unlimitedLife,
                                accent = WinPlayColors.StatusGreen,
                                onClick = { update(profile.copy(masterEnabled = true, unlimitedLife = !profile.unlimitedLife)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(11.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalCheatTile(
                                icon = WinPlayIcons.GoldCrown,
                                title = "Unlimited Gold",
                                description = "Permanently pins your Gold & coin vault at max",
                                footerLabel = "VAULT",
                                statusText = if (profile.unlimitedGold) "9.9M LOCK" else "STANDBY",
                                active = profile.unlimitedGold,
                                accent = WinPlayColors.StatusGold,
                                onClick = { update(profile.copy(masterEnabled = true, unlimitedGold = !profile.unlimitedGold)) },
                                modifier = Modifier.weight(1f)
                            )
                            val speedLevel = profile.speedMultiplier.toInt().coerceIn(1, 4)
                            val nextSpeed = when (speedLevel) { 1 -> 2.0f; 2 -> 3.0f; 3 -> 4.0f; else -> 1.0f }
                            TacticalCheatTile(
                                icon = WinPlayIcons.TurboGauge,
                                title = "Game Speed",
                                description = "Tap to cycle live engine tick speed (1x to 4x)",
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
                        Row(horizontalArrangement = Arrangement.spacedBy(11.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalCheatTile(
                                icon = WinPlayIcons.ManaCrystal,
                                title = "Infinite MP / TP",
                                description = "Refills Mana, Stamina, Energy & keeps TP at 100%",
                                footerLabel = "ENERGY",
                                statusText = if (profile.infiniteMpTp) "100% MAX" else "STANDBY",
                                active = profile.infiniteMpTp,
                                accent = WinPlayColors.AccentBlue,
                                onClick = { update(profile.copy(masterEnabled = true, infiniteMpTp = !profile.infiniteMpTp)) },
                                modifier = Modifier.weight(1f)
                            )
                            val xpStep = when (profile.xpMultiplier.toInt()) { 2 -> 2; 5 -> 3; 10 -> 4; else -> 1 }
                            val nextXp = when (xpStep) { 1 -> 2.0f; 2 -> 5.0f; 3 -> 10.0f; else -> 1.0f }
                            TacticalCheatTile(
                                icon = WinPlayIcons.XpSpark,
                                title = "XP Multiplier",
                                description = "Multiplies battle experience gain up to 10x",
                                footerLabel = "GAIN",
                                statusText = "${profile.xpMultiplier.toInt()}x XP",
                                active = profile.xpMultiplier > 1.0f,
                                accent = WinPlayColors.AccentViolet,
                                gaugeSegments = 4,
                                filledGaugeSegments = xpStep,
                                onClick = { update(profile.copy(masterEnabled = true, xpMultiplier = nextXp)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(11.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalCheatTile(
                                icon = WinPlayIcons.FreeTag,
                                title = "Free Shopping",
                                description = "Prevents gold/money deduction at all in-game shops",
                                footerLabel = "COST",
                                statusText = if (profile.freeShopping) "ZERO COST" else "NORMAL",
                                active = profile.freeShopping,
                                accent = WinPlayColors.StatusGold,
                                onClick = { update(profile.copy(masterEnabled = true, freeShopping = !profile.freeShopping)) },
                                modifier = Modifier.weight(1f)
                            )
                            TacticalCheatTile(
                                icon = WinPlayIcons.CritStar,
                                title = "Always Crit & Max",
                                description = "100% critical strikes & boosts character stats",
                                footerLabel = "STATS",
                                statusText = if (profile.alwaysCritMaxStats) "CRIT 100%" else "NORMAL",
                                active = profile.alwaysCritMaxStats,
                                accent = WinPlayColors.StatusRed,
                                onClick = { update(profile.copy(masterEnabled = true, alwaysCritMaxStats = !profile.alwaysCritMaxStats)) },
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
                                        focusedContainerColor = WinPlayColors.ObsidianBase,
                                        unfocusedContainerColor = WinPlayColors.ObsidianBase
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(listOf(50_000L to "\$50K", 500_000L to "\$500K", 999_999L to "\$999K", 9_999_999L to "\$9.9M")) { (amt, lbl) ->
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
                // 4x2 Tactical Modifiers Grid (8 Modules!)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(11.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalCheatTile(
                                icon = WinPlayIcons.OneHitBlade,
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
                                icon = WinPlayIcons.StealthGhost,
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
                        Row(horizontalArrangement = Arrangement.spacedBy(11.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalCheatTile(
                                icon = WinPlayIcons.WallPhase,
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
                                icon = WinPlayIcons.EscapeDoor,
                                title = "Instant Escape",
                                description = "Guarantees 100% flee success in RPG battles",
                                footerLabel = "ESCAPE",
                                statusText = if (profile.instantEscapeBattle) "100% FLEE" else "NORMAL",
                                active = profile.instantEscapeBattle,
                                accent = WinPlayColors.StatusGreen,
                                onClick = { update(profile.copy(masterEnabled = true, instantEscapeBattle = !profile.instantEscapeBattle)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(11.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalCheatTile(
                                icon = WinPlayIcons.TerminalCode,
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
                            TacticalCheatTile(
                                icon = WinPlayIcons.GalleryUnlock,
                                title = "Unlock Gallery",
                                description = "Unlocks Ren'Py persistent CG & scene flags",
                                footerLabel = "GALLERY",
                                statusText = if (profile.renpyUnlockGallery) "ALL OPEN" else "LOCKED",
                                active = profile.renpyUnlockGallery,
                                accent = WinPlayColors.AccentViolet,
                                onClick = { update(profile.copy(masterEnabled = true, renpyUnlockGallery = !profile.renpyUnlockGallery)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(11.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalCheatTile(
                                icon = WinPlayIcons.RollbackClock,
                                title = "Force Rollback",
                                description = "Enables deep 256-step dialogue rewind in Ren'Py",
                                footerLabel = "HISTORY",
                                statusText = if (profile.renpyForceRollback) "256 STEPS" else "DEFAULT",
                                active = profile.renpyForceRollback,
                                accent = WinPlayColors.AccentBlue,
                                onClick = { update(profile.copy(masterEnabled = true, renpyForceRollback = !profile.renpyForceRollback)) },
                                modifier = Modifier.weight(1f)
                            )
                            TacticalCheatTile(
                                icon = WinPlayIcons.AiShield,
                                title = "Safe Backup Guard",
                                description = "Auto-snapshots saves before heavy cheat injection",
                                footerLabel = "SAFETY",
                                statusText = if (profile.autoBackupBeforeInject) "PROTECTED" else "OFF",
                                active = profile.autoBackupBeforeInject,
                                accent = WinPlayColors.StatusGreen,
                                onClick = { update(profile.copy(autoBackupBeforeInject = !profile.autoBackupBeforeInject)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            2 -> {
                // Interactive Stealth Corner & 3-Finger Gesture Studio (Zero Overlap with Top-Left Menu!)
                item {
                    WinPlayGroupedCard(title = "Non-Overlapping Stealth Cheat Trigger") {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(
                                "Top-Left is reserved exclusively for Menu & Top-Center for FPS Telemetry. Tap any free corner below for your hidden Cheat button.",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 11.5.sp
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(WinPlayColors.ObsidianBase)
                                    .border(1.dp, WinPlayColors.HairlineStrong, RoundedCornerShape(14.dp))
                            ) {
                                // Show reserved Menu (Top-Left) & FPS (Top-Center) so user sees zero overlap!
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(10.dp)
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(WinPlayColors.SurfaceMid)
                                        .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(8.dp))
                                ) {
                                    Icon(WinPlayIcons.MenuDeck, contentDescription = null, tint = WinPlayColors.TextMuted, modifier = Modifier.size(13.dp))
                                }

                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 10.dp)
                                        .clip(CircleShape)
                                        .background(WinPlayColors.SurfaceMid)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text("60 fps", color = WinPlayColors.TextMuted, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace)
                                }

                                Text("GAME VIEWPORT", color = WinPlayColors.TextMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.align(Alignment.Center))

                                val corners = listOf(
                                    "TOP_RIGHT" to Alignment.TopEnd,
                                    "BOTTOM_LEFT" to Alignment.BottomStart,
                                    "BOTTOM_RIGHT" to Alignment.BottomEnd
                                )
                                corners.forEach { (id, align) ->
                                    val isSelected = profile.stealthCornerPosition.equals(id, true) ||
                                        (id == "TOP_RIGHT" && profile.stealthCornerPosition.equals("TOP_LEFT", true))
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .align(align)
                                            .padding(10.dp)
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) Color.Black else WinPlayColors.SurfaceLow)
                                            .border(1.dp, if (isSelected) WinPlayColors.StatusGold else WinPlayColors.HairlineBorder, CircleShape)
                                            .alpha(if (isSelected) profile.stealthCornerOpacity.coerceIn(0.08f, 1f) else 0.35f)
                                            .clickable { update(profile.copy(stealthCornerPosition = id)) }
                                    ) {
                                        if (isSelected) {
                                            Icon(WinPlayIcons.TrainerBolt, contentDescription = id, tint = WinPlayColors.StatusGold, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Corner Button Opacity", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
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
                        WinPlayGroupDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Icon(WinPlayIcons.StealthEye, contentDescription = null, tint = WinPlayColors.StatusGold, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("3-Finger Stealth Tap Gesture", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                    Text("Tap anywhere with 3 fingers to toggle Cheats with zero HUD", color = WinPlayColors.TextSecondary, fontSize = 10.5.sp)
                                }
                            }
                            WinPlayToggle(
                                checked = profile.stealthThreeFingerGesture,
                                onCheckedChange = { update(profile.copy(stealthThreeFingerGesture = it)) },
                                activeColor = WinPlayColors.StatusGold
                            )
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
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(13.dp)
    ) {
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
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) accent.copy(alpha = 0.16f) else WinPlayColors.SurfaceMid)
                    .border(1.dp, if (active) accent.copy(alpha = 0.45f) else WinPlayColors.HairlineBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(if (active) accent else WinPlayColors.TextMuted))
                Text(if (active) "ON" else "OFF", color = if (active) accent else WinPlayColors.TextMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(description, color = WinPlayColors.TextSecondary, fontSize = 10.5.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            HorizontalDivider(color = if (active) accent.copy(alpha = 0.25f) else WinPlayColors.HairlineBorder, thickness = 0.8.dp)
            if (gaugeSegments > 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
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
                    Text(statusText, color = if (active) accent else WinPlayColors.TextPrimary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(footerLabel, color = WinPlayColors.TextMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
                    Text(statusText, color = if (active) accent else WinPlayColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
