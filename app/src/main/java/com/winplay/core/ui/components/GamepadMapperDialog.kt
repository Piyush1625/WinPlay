package com.winplay.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.winplay.core.runtime.GamepadEventProcessor
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.sdk.KeyBinding
import com.winplay.sdk.WinPlayGamepadProfile
import kotlin.math.roundToInt

/**
 * Modern Pure Black AMOLED Physical Controller Studio (WinPlay v3.2).
 *
 * Features:
 * - Sculpted Liquid Glass modal with 1-tap Pro Presets (`RPG Maker`, `Visual Novel`, `Action`, `Swap A↔B`).
 * - Interactive Press-to-Bind capture for Xbox, PlayStation, Switch Pro, Backbone, and HID controllers.
 * - Live Analog Stick Deadzone Radar Visualizer (`Canvas`) + smooth deadzone tuning (`10%–60%`).
 * - Categorized tabs (`Buttons`, `Analog & Options`) + customizable output Game Key cycler per button!
 */
@Composable
fun GamepadMapperDialog(
    initialProfile: WinPlayGamepadProfile,
    onDismiss: () -> Unit,
    onSave: (WinPlayGamepadProfile) -> Unit
) {
    var profile by remember(initialProfile) { mutableStateOf(initialProfile) }
    var listeningIndex by remember { mutableStateOf<Int?>(null) }
    var activeTab by remember { mutableIntStateOf(0) }
    var lastCapturedBanner by remember { mutableStateOf<String?>(null) }

    val availableGameKeys = remember {
        listOf(
            "z" to 90,
            "x" to 88,
            "Enter" to 13,
            "Escape" to 27,
            "Shift" to 16,
            "Control" to 17,
            " " to 32,
            "F5" to 116,
            "F9" to 120,
            "h" to 72,
            "PageUp" to 33,
            "PageDown" to 34
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF101016), WinPlayColors.AmoledBlack)
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.26f), WinPlayColors.HairlineBorder)
                    ),
                    shape = RoundedCornerShape(22.dp)
                )
                .onPreviewKeyEvent { keyEvent ->
                    val targetIdx = listeningIndex ?: return@onPreviewKeyEvent false
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        val nativeCode = keyEvent.nativeKeyEvent.keyCode
                        if (nativeCode > 0 && targetIdx in profile.bindings.indices) {
                            val label = GamepadEventProcessor.keyCodeDisplayName(nativeCode)
                            profile = profile.copy(
                                bindings = profile.bindings.mapIndexed { idx, b ->
                                    if (idx == targetIdx) b.copy(androidKeyCode = nativeCode, label = label) else b
                                }
                            )
                            lastCapturedBanner = "Bound $label → ${profile.bindings[targetIdx].domKey}"
                            listeningIndex = null
                            return@onPreviewKeyEvent true
                        }
                    }
                    false
                }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(WinPlayColors.AccentBlue.copy(alpha = 0.16f))
                            .border(1.dp, WinPlayColors.AccentBlue.copy(alpha = 0.42f), RoundedCornerShape(11.dp))
                    ) {
                        Icon(WinPlayIcons.ConsoleHome, contentDescription = null, tint = WinPlayColors.AccentBlue, modifier = Modifier.size(19.dp))
                    }
                    Column {
                        Text("Controller Studio", color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = profile.profileName,
                            color = WinPlayColors.TextSecondary,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = {
                            profile = WinPlayGamepadProfile.defaultRpgMaker()
                            listeningIndex = null
                            lastCapturedBanner = "Reset to RPG Maker defaults"
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = WinPlayColors.TextSecondary, modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = WinPlayColors.TextSecondary, modifier = Modifier.size(17.dp))
                    }
                }
            }

            // Live Listen / Capture Status Banner
            val bannerColor = when {
                listeningIndex != null -> WinPlayColors.StatusGold
                lastCapturedBanner != null -> WinPlayColors.StatusGreen
                else -> WinPlayColors.AccentBlue
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(bannerColor.copy(alpha = 0.12f))
                    .border(1.dp, bannerColor.copy(alpha = 0.36f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 11.dp, vertical = 8.dp)
            ) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(bannerColor))
                Text(
                    text = when {
                        listeningIndex != null -> {
                            val b = profile.bindings.getOrNull(listeningIndex!!)
                            "Press any controller button to bind to '${b?.domKey ?: "key"}'..."
                        }
                        lastCapturedBanner != null -> lastCapturedBanner!!
                        else -> "Tap a hardware button pill to press-to-bind, or tap Key to change output."
                    },
                    color = Color.White,
                    fontSize = 11.sp,
                    maxLines = 2
                )
            }

            // 1-Tap Controller Presets
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    WinPlayFilterPill("RPG Maker", profile.profileName == "Default RPG / VN", {
                        profile = WinPlayGamepadProfile.defaultRpgMaker()
                        listeningIndex = null
                        lastCapturedBanner = "Loaded RPG Maker preset"
                    }, WinPlayColors.AccentBlue)
                }
                item {
                    WinPlayFilterPill("Visual Novel", profile.profileName == "Visual Novel Pro", {
                        profile = visualNovelGamepadPreset()
                        listeningIndex = null
                        lastCapturedBanner = "Loaded Visual Novel preset (Next / Skip / Hide / Save)"
                    }, WinPlayColors.StatusGreen)
                }
                item {
                    WinPlayFilterPill("Action / Flash", profile.profileName == "Action / Arcade", {
                        profile = actionArcadeGamepadPreset()
                        listeningIndex = null
                        lastCapturedBanner = "Loaded Action / Flash preset"
                    }, WinPlayColors.AccentViolet)
                }
                item {
                    WinPlayFilterPill("Swap A ↔ B", false, {
                        profile = swapConfirmCancel(profile)
                        lastCapturedBanner = "Swapped A/Cross ↔ B/Circle layout"
                    }, WinPlayColors.StatusGold, icon = Icons.Rounded.SwapHoriz)
                }
            }

            // Liquid Glass Sub-Tab Switcher
            WinPlaySegmentedBar(
                options = listOf("Button Bindings (${profile.bindings.size})", "Analog & Stick"),
                selectedIndex = activeTab,
                onSelect = { activeTab = it }
            )

            if (activeTab == 0) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 310.dp)
                ) {
                    items(profile.bindings.indices.toList(), key = { idx -> "${idx}_${profile.bindings[idx].androidKeyCode}" }) { idx ->
                        val binding = profile.bindings[idx]
                        val isListening = listeningIndex == idx
                        val cardBorder by animateColorAsState(
                            targetValue = if (isListening) WinPlayColors.StatusGold else WinPlayColors.HairlineBorder,
                            animationSpec = tween(180),
                            label = "bind_bdr_$idx"
                        )
                        val categoryAccent = when (binding.androidKeyCode) {
                            96, 97, 99, 100 -> WinPlayColors.AccentBlue
                            102, 103, 104, 105 -> WinPlayColors.AccentViolet
                            108, 109 -> WinPlayColors.StatusGold
                            else -> WinPlayColors.StatusGreen
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(WinPlayColors.SurfaceLow)
                                .border(1.dp, cardBorder, RoundedCornerShape(13.dp))
                                .padding(horizontal = 11.dp, vertical = 8.dp)
                        ) {
                            // Left: Output Game Key badge (tappable to cycle PC output key!)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        val curIdx = availableGameKeys.indexOfFirst { it.first == binding.domKey }
                                        val nextPair = availableGameKeys[(curIdx + 1) % availableGameKeys.size]
                                        profile = profile.copy(
                                            bindings = profile.bindings.mapIndexed { i, item ->
                                                if (i == idx) item.copy(domKey = nextPair.first, legacyKeyCode = nextPair.second) else item
                                            }
                                        )
                                        lastCapturedBanner = "${binding.label} now sends '${displayDomKey(nextPair.first)}'"
                                    }
                                    .padding(end = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(categoryAccent))
                                    Text(
                                        text = displayDomKey(binding.domKey),
                                        color = Color.White,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "Tap to cycle key • code ${binding.legacyKeyCode}",
                                    color = WinPlayColors.TextMuted,
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }

                            // Right: Hardware Controller Button Pill (tap to Press-to-Bind!)
                            WinPlayFilterPill(
                                label = if (isListening) "PRESS BTN..." else binding.label,
                                selected = isListening,
                                onClick = { listeningIndex = if (isListening) null else idx },
                                accentColor = if (isListening) WinPlayColors.StatusGold else categoryAccent
                            )
                        }
                    }
                }
            } else {
                // Analog Stick Visual Radar + Options Tab
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    WinPlayGlassCard(cornerRadius = 15.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth().padding(14.dp)
                        ) {
                            // Live Analog Deadzone Radar Canvas
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(86.dp)) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val r = size.minDimension / 2f - 3.dp.toPx()
                                    val c = Offset(size.width / 2f, size.height / 2f)
                                    drawCircle(color = WinPlayColors.SurfaceHigh, radius = r, center = c)
                                    drawCircle(
                                        color = WinPlayColors.HairlineStrong,
                                        radius = r,
                                        center = c,
                                        style = Stroke(width = 1.2.dp.toPx())
                                    )
                                    // Crosshairs
                                    drawLine(Color.White.copy(alpha = 0.14f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1f)
                                    drawLine(Color.White.copy(alpha = 0.14f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1f)
                                    // Deadzone inner ring
                                    val dzRadius = r * profile.analogDeadzone.coerceIn(0.10f, 0.65f)
                                    drawCircle(color = WinPlayColors.StatusGold.copy(alpha = 0.20f), radius = dzRadius, center = c)
                                    drawCircle(
                                        color = WinPlayColors.StatusGold,
                                        radius = dzRadius,
                                        center = c,
                                        style = Stroke(width = 1.6.dp.toPx())
                                    )
                                    drawCircle(color = Color.White, radius = 3.dp.toPx(), center = c)
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Analog Deadzone", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${(profile.analogDeadzone * 100).roundToInt()}%",
                                        color = WinPlayColors.StatusGold,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                                Text(
                                    "Prevents worn thumbsticks from drifting in RPG menus & VNs.",
                                    color = WinPlayColors.TextSecondary,
                                    fontSize = 10.5.sp
                                )
                                Slider(
                                    value = profile.analogDeadzone,
                                    onValueChange = { profile = profile.copy(analogDeadzone = it) },
                                    valueRange = 0.10f..0.60f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = WinPlayColors.StatusGold,
                                        activeTrackColor = WinPlayColors.StatusGold,
                                        inactiveTrackColor = WinPlayColors.SurfaceHigh
                                    ),
                                    modifier = Modifier.height(26.dp)
                                )
                            }
                        }
                    }

                    WinPlayGroupedCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text("Left Analog Stick → Arrow Keys", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                Text("Edge-triggered 8-way movement for RPGs & menus", color = WinPlayColors.TextMuted, fontSize = 10.sp)
                            }
                            WinPlayToggle(
                                checked = profile.mapLeftStickToArrows,
                                onCheckedChange = { profile = profile.copy(mapLeftStickToArrows = it) },
                                activeColor = WinPlayColors.AccentBlue
                            )
                        }
                    }
                }
            }

            // Footer CTAs
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                WinPlayPlasmaButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    style = PlasmaButtonStyle.GHOST,
                    compact = true
                )
                WinPlayPlasmaButton(
                    text = "Save Controller Profile",
                    onClick = { onSave(profile) },
                    icon = Icons.Rounded.Check,
                    style = PlasmaButtonStyle.PRIMARY,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun displayDomKey(domKey: String): String = when (domKey) {
    " " -> "Space (Confirm)"
    "z" -> "Z (Confirm / OK)"
    "x" -> "X (Cancel / Back)"
    "Enter" -> "Enter (Next / OK)"
    "Escape" -> "Esc (Menu / Back)"
    "Shift" -> "Shift (Dash / Run)"
    "Control" -> "Ctrl (Fast Skip)"
    "h" -> "H (Hide Textbox)"
    "F5" -> "F5 (Quick Save)"
    "F9" -> "F9 (Quick Load)"
    "PageUp" -> "PageUp (Prev / L1)"
    "PageDown" -> "PageDown (Next / R1)"
    else -> domKey
}

private fun visualNovelGamepadPreset(): WinPlayGamepadProfile = WinPlayGamepadProfile(
    profileName = "Visual Novel Pro",
    analogDeadzone = 0.28f,
    mapLeftStickToArrows = true,
    bindings = listOf(
        KeyBinding(96, "A / Cross", "Enter", 13),
        KeyBinding(97, "B / Circle", "Escape", 27),
        KeyBinding(99, "X / Square", "Control", 17),
        KeyBinding(100, "Y / Triangle", "h", 72),
        KeyBinding(102, "L1 / LB", "PageUp", 33),
        KeyBinding(103, "R1 / RB", "F5", 116),
        KeyBinding(108, "Start / Options", "Escape", 27),
        KeyBinding(109, "Select / Share", "F9", 120),
        KeyBinding(19, "D-Pad Up", "ArrowUp", 38),
        KeyBinding(20, "D-Pad Down", "ArrowDown", 40),
        KeyBinding(21, "D-Pad Left", "ArrowLeft", 37),
        KeyBinding(22, "D-Pad Right", "ArrowRight", 39)
    )
)

private fun actionArcadeGamepadPreset(): WinPlayGamepadProfile = WinPlayGamepadProfile(
    profileName = "Action / Arcade",
    analogDeadzone = 0.18f,
    mapLeftStickToArrows = true,
    bindings = listOf(
        KeyBinding(96, "A / Cross", " ", 32),
        KeyBinding(97, "B / Circle", "x", 88),
        KeyBinding(99, "X / Square", "z", 90),
        KeyBinding(100, "Y / Triangle", "Shift", 16),
        KeyBinding(102, "L1 / LB", "Control", 17),
        KeyBinding(103, "R1 / RB", "Enter", 13),
        KeyBinding(108, "Start / Options", "Escape", 27),
        KeyBinding(109, "Select / Share", "F5", 116),
        KeyBinding(19, "D-Pad Up", "ArrowUp", 38),
        KeyBinding(20, "D-Pad Down", "ArrowDown", 40),
        KeyBinding(21, "D-Pad Left", "ArrowLeft", 37),
        KeyBinding(22, "D-Pad Right", "ArrowRight", 39)
    )
)

private fun swapConfirmCancel(profile: WinPlayGamepadProfile): WinPlayGamepadProfile {
    val a = profile.bindings.firstOrNull { it.androidKeyCode == 96 } ?: return profile
    val b = profile.bindings.firstOrNull { it.androidKeyCode == 97 } ?: return profile
    return profile.copy(
        bindings = profile.bindings.map { item ->
            when (item.androidKeyCode) {
                96 -> item.copy(domKey = b.domKey, legacyKeyCode = b.legacyKeyCode)
                97 -> item.copy(domKey = a.domKey, legacyKeyCode = a.legacyKeyCode)
                else -> item
            }
        }
    )
}
