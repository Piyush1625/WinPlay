package com.winplay.core.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winplay.core.data.db.GameEntity
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.WinPlayFilterPill
import com.winplay.core.ui.components.WinPlayGlassCard
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlaySectionHeader
import com.winplay.core.ui.components.WinPlayToggle
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.sdk.WinPlayCheatProfile

/**
 * Dedicated Top-Level Aether Cheat Engine & Trainer Hub.
 *
 * Lets users configure global or per-game Money Cheat, Unlimited Life (God Mode),
 * Unlimited Gold, 1-Hit Kill, No Random Encounters, Walk Through Walls, Speedhack (1x–4x),
 * and Ren'Py Developer Console — then launch straight into any game with cheats live!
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
    val selectedGame = games.firstOrNull { it.id == selectedGameId }
    val activeProfile = selectedGame?.cheatProfile() ?: globalPreset
    var customMoneyInput by remember(activeProfile.moneyAmount) {
        mutableStateOf(activeProfile.moneyAmount.toString())
    }

    fun updateActive(next: WinPlayCheatProfile) {
        if (selectedGame != null) {
            onUpdateGameCheat(selectedGame.id, next)
        } else {
            onUpdateGlobalPreset(next)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            WinPlaySectionHeader(
                eyebrow = "Aether Memory Trainer",
                title = "Cheat Engine",
                accent = WinPlayColors.CheatGold,
                trailing = {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(WinPlayColors.CheatGold.copy(alpha = 0.16f))
                            .border(1.dp, WinPlayColors.CheatGold.copy(alpha = 0.55f), CircleShape)
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = WinPlayColors.CheatGold)
                    }
                }
            )
        }

        // Target Game Selector Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "TARGET PROFILE",
                    color = WinPlayColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        WinPlayFilterPill(
                            label = "Global Default",
                            selected = selectedGameId == null,
                            onClick = { selectedGameId = null },
                            accentColor = WinPlayColors.CheatGold
                        )
                    }
                    items(games, key = { it.id }) { game ->
                        WinPlayFilterPill(
                            label = game.title.take(22),
                            selected = selectedGameId == game.id,
                            onClick = { selectedGameId = game.id },
                            accentColor = WinPlayColors.PlasmaCyan
                        )
                    }
                }
            }
        }

        // Master Cheat Engine Hero Switch Card
        item {
            WinPlayGlassCard(accentColor = WinPlayColors.CheatGold, cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(WinPlayColors.CheatGold.copy(alpha = 0.14f), Color.Transparent)
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (activeProfile.masterEnabled) "ENGINE ARMED • LIVE HOOKS READY" else "CHEAT ENGINE STANDBY",
                                color = WinPlayColors.CheatGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = selectedGame?.title ?: "Global Default Trainer",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                            Text(
                                text = "Works live on RPG Maker MV/MZ, Ren'Py 8/7 WASM, Twine, TyranoBuilder & compatible Plugins.",
                                color = WinPlayColors.TextSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        WinPlayToggle(
                            checked = activeProfile.masterEnabled,
                            onCheckedChange = { updateActive(activeProfile.copy(masterEnabled = it)) },
                            activeColor = WinPlayColors.CheatGold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        if (selectedGame != null) {
                            WinPlayPlasmaButton(
                                text = "Launch & Open Cheats",
                                onClick = {
                                    if (!activeProfile.masterEnabled) {
                                        updateActive(activeProfile.copy(masterEnabled = true))
                                    }
                                    onLaunchWithCheats(selectedGame)
                                },
                                icon = Icons.Rounded.PlayArrow,
                                style = PlasmaButtonStyle.GOLD,
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        WinPlayPlasmaButton(
                            text = "Sync All",
                            onClick = { onApplyPresetToAllGames(activeProfile) },
                            icon = Icons.Rounded.Sync,
                            style = PlasmaButtonStyle.GHOST,
                            compact = true,
                            modifier = if (selectedGame == null) Modifier.fillMaxWidth() else Modifier
                        )
                    }
                }
            }
        }

        // Core Flagship Cheats: Money Cheat, Unlimited Life, Unlimited Gold
        item {
            Text(
                text = "CORE TRAINER CHEATS",
                color = WinPlayColors.CheatGold,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.4.sp
            )
        }

        item {
            WinPlayGlassCard(accentColor = WinPlayColors.CheatGold, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CheatRowItem(
                        icon = Icons.Rounded.MonetizationOn,
                        title = "Money Cheat",
                        subtitle = "Sets cash, dollars, credits & currency to your custom amount",
                        accent = WinPlayColors.CheatGold,
                        checked = activeProfile.moneyCheat,
                        onCheckedChange = { updateActive(activeProfile.copy(masterEnabled = true, moneyCheat = it)) }
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customMoneyInput,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(9)
                                customMoneyInput = digits
                                digits.toLongOrNull()?.let { amt ->
                                    updateActive(activeProfile.copy(masterEnabled = true, moneyCheat = true, moneyAmount = amt))
                                }
                            },
                            label = { Text("Target Money Amount") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                50_000L to "\$50K",
                                500_000L to "\$500K",
                                999_999L to "\$999K",
                                9_999_999L to "\$9.9M"
                            )
                        ) { (amt, label) ->
                            WinPlayFilterPill(
                                label = label,
                                selected = activeProfile.moneyAmount == amt,
                                onClick = {
                                    customMoneyInput = amt.toString()
                                    updateActive(activeProfile.copy(masterEnabled = true, moneyCheat = true, moneyAmount = amt))
                                },
                                accentColor = WinPlayColors.CheatGold
                            )
                        }
                    }
                }
            }
        }

        item {
            WinPlayGlassCard(accentColor = WinPlayColors.NeonMint, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CheatRowItem(
                        icon = Icons.Rounded.Favorite,
                        title = "Unlimited Life (God Mode)",
                        subtitle = "Blocks incoming damage and continuously refills HP, MP, TP & Energy to 100%",
                        accent = WinPlayColors.NeonMint,
                        checked = activeProfile.unlimitedLife,
                        onCheckedChange = { updateActive(activeProfile.copy(masterEnabled = true, unlimitedLife = it)) }
                    )
                    CheatRowItem(
                        icon = Icons.Rounded.AutoFixHigh,
                        title = "Unlimited Gold",
                        subtitle = "Permanently locks Gold / Coins at 9,999,999 so purchases never drain your vault",
                        accent = WinPlayColors.CheatGold,
                        checked = activeProfile.unlimitedGold,
                        onCheckedChange = { updateActive(activeProfile.copy(masterEnabled = true, unlimitedGold = it)) }
                    )
                }
            }
        }

        // Pro Combat, Exploration & Speedhack Modifiers
        item {
            Text(
                text = "PRO COMBAT & ENGINE MODIFIERS",
                color = WinPlayColors.PlasmaCyan,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.4.sp
            )
        }

        item {
            WinPlayGlassCard(accentColor = WinPlayColors.PlasmaCyan, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CheatRowItem(
                        icon = Icons.Rounded.FlashOn,
                        title = "1-Hit Kill",
                        subtitle = "Amplifies player strikes to 9,999,999 instant enemy KO",
                        accent = WinPlayColors.CrimsonRose,
                        checked = activeProfile.oneHitKill,
                        onCheckedChange = { updateActive(activeProfile.copy(masterEnabled = true, oneHitKill = it)) }
                    )
                    CheatRowItem(
                        icon = Icons.Rounded.VisibilityOff,
                        title = "No Random Encounters",
                        subtitle = "Disables random map battles while exploring RPG worlds",
                        accent = WinPlayColors.PlasmaCyan,
                        checked = activeProfile.noEncounters,
                        onCheckedChange = { updateActive(activeProfile.copy(masterEnabled = true, noEncounters = it)) }
                    )
                    CheatRowItem(
                        icon = Icons.Rounded.Shield,
                        title = "Walk Through Walls (Noclip)",
                        subtitle = "Pass freely through terrain, locked doors, and map barriers",
                        accent = WinPlayColors.HyperViolet,
                        checked = activeProfile.walkThroughWalls,
                        onCheckedChange = { updateActive(activeProfile.copy(masterEnabled = true, walkThroughWalls = it)) }
                    )
                    CheatRowItem(
                        icon = Icons.Rounded.Bolt,
                        title = "Ren'Py Developer Console & Force Skip",
                        subtitle = "Enables Shift+O console, variable editor, and skipping unread text",
                        accent = WinPlayColors.CheatGold,
                        checked = activeProfile.renpyDevConsole,
                        onCheckedChange = {
                            updateActive(activeProfile.copy(masterEnabled = true, renpyDevConsole = it, renpyForceSkip = it))
                        }
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, tint = WinPlayColors.PlasmaCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Turbo Game Speedhack", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "${activeProfile.speedMultiplier.toInt()}x",
                                color = WinPlayColors.PlasmaCyan,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1.0f, 2.0f, 3.0f, 4.0f).forEach { spd ->
                                WinPlayFilterPill(
                                    label = "${spd.toInt()}x",
                                    selected = activeProfile.speedMultiplier == spd,
                                    onClick = { updateActive(activeProfile.copy(masterEnabled = true, speedMultiplier = spd)) },
                                    accentColor = WinPlayColors.PlasmaCyan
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
private fun CheatRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f))
                .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(subtitle, color = WinPlayColors.TextSecondary, fontSize = 11.5.sp)
        }
        WinPlayToggle(checked = checked, onCheckedChange = onCheckedChange, activeColor = accent)
    }
}
