package com.winplay.core.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winplay.core.data.db.GameEntity
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.WinPlayFilterPill
import com.winplay.core.ui.components.WinPlayGroupDivider
import com.winplay.core.ui.components.WinPlayGroupedCard
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlaySectionHeader
import com.winplay.core.ui.components.WinPlayToggle
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.sdk.WinPlayCheatProfile
import kotlin.math.roundToInt

/**
 * Pure Black AMOLED Universal Cheat Engine & Stealth Corner Overlay Configurator.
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            WinPlaySectionHeader(
                eyebrow = "RPG Maker MV/MZ • Ren'Py • Twine • Tyrano",
                title = "Cheat Engine"
            )
        }

        // Target selector
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    WinPlayFilterPill("Global Default", selectedGameId == null, { selectedGameId = null }, WinPlayColors.StatusGold)
                }
                items(games, key = { it.id }) { game ->
                    WinPlayFilterPill(game.title.take(22), selectedGameId == game.id, { selectedGameId = game.id })
                }
            }
        }

        // Master Switch & Quick Launch Group
        item {
            WinPlayGroupedCard(title = selectedGame?.title ?: "Global Trainer Profile") {
                CheatSwitchRow(
                    title = "Enable Cheat Engine",
                    subtitle = if (activeProfile.masterEnabled) "Live memory hooks active" else "Disabled",
                    checked = activeProfile.masterEnabled,
                    onCheckedChange = { updateActive(activeProfile.copy(masterEnabled = it)) }
                )
                WinPlayGroupDivider()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(12.dp)
                ) {
                    if (selectedGame != null) {
                        WinPlayPlasmaButton(
                            text = "Launch with Cheats",
                            onClick = {
                                if (!activeProfile.masterEnabled) updateActive(activeProfile.copy(masterEnabled = true))
                                onLaunchWithCheats(selectedGame)
                            },
                            icon = Icons.Rounded.PlayArrow,
                            style = PlasmaButtonStyle.GOLD,
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    WinPlayPlasmaButton(
                        text = "Apply to All",
                        onClick = { onApplyPresetToAllGames(activeProfile) },
                        icon = Icons.Rounded.Sync,
                        style = PlasmaButtonStyle.GHOST,
                        compact = true,
                        modifier = if (selectedGame == null) Modifier.fillMaxWidth() else Modifier
                    )
                }
            }
        }

        // Core Cheats (Money, Unlimited Life, Unlimited Gold)
        item {
            WinPlayGroupedCard(title = "Core Cheats") {
                CheatSwitchRow(
                    title = "Money Cheat",
                    subtitle = "Lock cash & currency to \$${activeProfile.moneyAmount}",
                    checked = activeProfile.moneyCheat,
                    onCheckedChange = { updateActive(activeProfile.copy(masterEnabled = true, moneyCheat = it)) }
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(start = 13.dp, end = 13.dp, bottom = 12.dp)
                ) {
                    OutlinedTextField(
                        value = customMoneyInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(9)
                            customMoneyInput = digits
                            digits.toLongOrNull()?.let { amt ->
                                updateActive(activeProfile.copy(masterEnabled = true, moneyCheat = true, moneyAmount = amt))
                            }
                        },
                        label = { Text("Custom Money Amount", fontSize = 11.sp) },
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
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(
                            listOf(50_000L to "\$50K", 500_000L to "\$500K", 999_999L to "\$999K", 9_999_999L to "\$9.9M")
                        ) { (amt, label) ->
                            WinPlayFilterPill(
                                label = label,
                                selected = activeProfile.moneyAmount == amt,
                                onClick = {
                                    customMoneyInput = amt.toString()
                                    updateActive(activeProfile.copy(masterEnabled = true, moneyCheat = true, moneyAmount = amt))
                                },
                                accentColor = WinPlayColors.StatusGold
                            )
                        }
                    }
                }
                WinPlayGroupDivider()
                CheatSwitchRow(
                    title = "Unlimited Life (God Mode)",
                    subtitle = "Blocks damage & refills HP, MP, TP & Energy continuously",
                    checked = activeProfile.unlimitedLife,
                    onCheckedChange = { updateActive(activeProfile.copy(masterEnabled = true, unlimitedLife = it)) }
                )
                WinPlayGroupDivider()
                CheatSwitchRow(
                    title = "Unlimited Gold",
                    subtitle = "Locks gold & coins at 9,999,999 permanently",
                    checked = activeProfile.unlimitedGold,
                    onCheckedChange = { updateActive(activeProfile.copy(masterEnabled = true, unlimitedGold = it)) }
                )
            }
        }

        // Pro Combat & Engine Modifiers
        item {
            WinPlayGroupedCard(title = "Combat, Exploration & Speed") {
                CheatSwitchRow("1-Hit Kill", "Player attacks deal 9,999,999 damage", activeProfile.oneHitKill) {
                    updateActive(activeProfile.copy(masterEnabled = true, oneHitKill = it))
                }
                WinPlayGroupDivider()
                CheatSwitchRow("No Random Encounters", "Disable random RPG map battles", activeProfile.noEncounters) {
                    updateActive(activeProfile.copy(masterEnabled = true, noEncounters = it))
                }
                WinPlayGroupDivider()
                CheatSwitchRow("Walk Through Walls (Noclip)", "Move freely through barriers & terrain", activeProfile.walkThroughWalls) {
                    updateActive(activeProfile.copy(masterEnabled = true, walkThroughWalls = it))
                }
                WinPlayGroupDivider()
                CheatSwitchRow("Ren'Py Dev Console & Force Skip", "Enable developer tools & skip unseen dialogue", activeProfile.renpyDevConsole) {
                    updateActive(activeProfile.copy(masterEnabled = true, renpyDevConsole = it, renpyForceSkip = it))
                }
                WinPlayGroupDivider()
                Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Game Speedhack", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text("${activeProfile.speedMultiplier.toInt()}x", color = WinPlayColors.StatusGold, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1.0f, 2.0f, 3.0f, 4.0f).forEach { spd ->
                            WinPlayFilterPill("${spd.toInt()}x", activeProfile.speedMultiplier == spd, {
                                updateActive(activeProfile.copy(masterEnabled = true, speedMultiplier = spd))
                            }, WinPlayColors.StatusGold)
                        }
                    }
                }
            }
        }

        // In-Game Stealth Transparent Corner Button Config
        item {
            WinPlayGroupedCard(title = "In-Game Stealth Cheat Button") {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Corner Button Opacity", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        Text("${(activeProfile.stealthCornerOpacity * 100).roundToInt()}%", color = WinPlayColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp)
                    }
                    Text(
                        "Keep low (10%–20%) so the cheat trigger stays almost invisible in the corner during gameplay.",
                        color = WinPlayColors.TextSecondary,
                        fontSize = 11.sp
                    )
                    Slider(
                        value = activeProfile.stealthCornerOpacity,
                        onValueChange = { updateActive(activeProfile.copy(stealthCornerOpacity = it)) },
                        valueRange = 0.06f..0.85f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = WinPlayColors.StatusGold)
                    )
                    Text("Corner Placement", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(
                            listOf(
                                "TOP_RIGHT" to "Top-Right",
                                "TOP_LEFT" to "Top-Left",
                                "BOTTOM_RIGHT" to "Bottom-Right",
                                "BOTTOM_LEFT" to "Bottom-Left"
                            )
                        ) { (id, label) ->
                            WinPlayFilterPill(
                                label = label,
                                selected = activeProfile.stealthCornerPosition == id,
                                onClick = { updateActive(activeProfile.copy(stealthCornerPosition = id)) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CheatSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            Text(subtitle, color = WinPlayColors.TextSecondary, fontSize = 11.sp)
        }
        WinPlayToggle(checked = checked, onCheckedChange = onCheckedChange, activeColor = WinPlayColors.StatusGold)
    }
}
