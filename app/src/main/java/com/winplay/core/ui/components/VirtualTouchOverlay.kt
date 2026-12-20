package com.winplay.core.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.sdk.TouchControlSpec
import com.winplay.sdk.WinPlayJson
import com.winplay.sdk.WinPlayTouchLayout
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure AMOLED Multi-Touch Virtual Gamepad & Full Interactive Button Customizer.
 *
 * Play Mode:
 * - True multi-touch with minimal monochrome glass buttons; empty space passes directly to the game.
 *
 * Customize Mode (`isEditing = true`):
 * - Drag any button to reposition (optional grid snapping).
 * - Tap any button to adjust individual scale, toggle visibility, or remove custom buttons.
 * - Adjust global opacity (`10%–100%`), add new macro keys (`Space`, `Enter`, `F5`, `F9`, `Tab`, `H`),
 *   or switch between 1-tap presets (`RPG Full`, `VN Minimal`, `Compact`, `Touch Only`).
 */
@Composable
fun VirtualTouchOverlay(
    layout: WinPlayTouchLayout,
    isEditing: Boolean,
    hasPhysicalController: Boolean,
    onVirtualKey: (domKey: String, legacyKeyCode: Int, isDown: Boolean) -> Unit,
    onLayoutChanged: (WinPlayTouchLayout) -> Unit,
    onFinishEditing: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isEditing && (!layout.enabled || (layout.autoHideOnGamepad && hasPhysicalController))) {
        return
    }

    val view = LocalView.current
    val density = LocalDensity.current
    var selectedControlId by remember(isEditing) { mutableStateOf<String?>(null) }
    var showAddKeyDialog by remember { mutableStateOf(false) }

    fun snapValue(v: Float): Float =
        if (layout.snapToGrid) (v * 50f).roundToInt() / 50f else v

    BoxWithConstraints(modifier = modifier.fillMaxSize().displayCutoutPadding()) {
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        val visibleControls = if (isEditing) layout.controls else layout.controls.filter { it.visible }

        visibleControls.forEach { spec ->
            val baseSizeDp = if (spec.isDpad) 136.dp else if (spec.isMacro) 52.dp else 58.dp
            val scaledSizeDp = baseSizeDp * spec.scale.coerceIn(0.6f, 1.6f)
            val sizePx = with(density) { scaledSizeDp.toPx() }
            val offsetX = (spec.xFraction * widthPx - sizePx / 2f).roundToInt()
            val offsetY = (spec.yFraction * heightPx - sizePx / 2f).roundToInt()
            val isSelected = isEditing && selectedControlId == spec.id
            val controlAlpha = when {
                isEditing && !spec.visible -> 0.22f
                isEditing -> 0.92f
                else -> layout.opacity.coerceIn(0.10f, 1f)
            }

            if (spec.isDpad) {
                VirtualDpadControl(
                    spec = spec,
                    sizeDp = scaledSizeDp,
                    alpha = controlAlpha,
                    isEditing = isEditing,
                    isSelected = isSelected,
                    hapticEnabled = layout.hapticFeedback,
                    onDirectionChange = onVirtualKey,
                    onDragBy = { dx, dy ->
                        selectedControlId = spec.id
                        val updated = layout.controls.map { c ->
                            if (c.id == spec.id) {
                                c.copy(
                                    xFraction = snapValue(((c.xFraction * widthPx + dx) / widthPx).coerceIn(0.06f, 0.94f)),
                                    yFraction = snapValue(((c.yFraction * heightPx + dy) / heightPx).coerceIn(0.10f, 0.94f))
                                )
                            } else c
                        }
                        onLayoutChanged(layout.copy(controls = updated))
                    },
                    onSelect = { selectedControlId = spec.id },
                    modifier = Modifier.offset { IntOffset(offsetX, offsetY) }
                )
            } else {
                VirtualActionButton(
                    spec = spec,
                    sizeDp = scaledSizeDp,
                    alpha = controlAlpha,
                    isEditing = isEditing,
                    isSelected = isSelected,
                    onPressState = { down ->
                        if (down && layout.hapticFeedback) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        }
                        onVirtualKey(spec.domKey, spec.legacyKeyCode, down)
                    },
                    onDragBy = { dx, dy ->
                        selectedControlId = spec.id
                        val updated = layout.controls.map { c ->
                            if (c.id == spec.id) {
                                c.copy(
                                    xFraction = snapValue(((c.xFraction * widthPx + dx) / widthPx).coerceIn(0.05f, 0.95f)),
                                    yFraction = snapValue(((c.yFraction * heightPx + dy) / heightPx).coerceIn(0.08f, 0.95f))
                                )
                            } else c
                        }
                        onLayoutChanged(layout.copy(controls = updated))
                    },
                    onSelect = { selectedControlId = spec.id },
                    modifier = Modifier.offset { IntOffset(offsetX, offsetY) }
                )
            }
        }

        // Pure AMOLED Floating Button Customizer Toolbar
        if (isEditing) {
            val selected = layout.controls.firstOrNull { it.id == selectedControlId }
            Surface(
                color = Color(0xF508080A),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp, start = 12.dp, end = 12.dp)
                    .border(1.dp, WinPlayColors.HairlineStrong, RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .fillMaxWidth(0.95f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (selected != null) "Selected: ${selected.label}" else "Drag buttons to adjust",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(onClick = { showAddKeyDialog = true }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add Button", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            if (selected != null) {
                                IconButton(
                                    onClick = {
                                        val updated = layout.controls.map { c ->
                                            if (c.id == selected.id) c.copy(visible = !c.visible) else c
                                        }
                                        onLayoutChanged(layout.copy(controls = updated))
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (selected.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        contentDescription = "Toggle visibility",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                if (!selected.isDpad) {
                                    IconButton(
                                        onClick = {
                                            onLayoutChanged(layout.copy(controls = layout.controls.filterNot { it.id == selected.id }))
                                            selectedControlId = null
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = WinPlayColors.StatusRed, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                            IconButton(
                                onClick = {
                                    onLayoutChanged(WinPlayTouchLayout.defaultLayout())
                                    selectedControlId = null
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = WinPlayColors.TextSecondary, modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            WinPlayPlasmaButton(
                                text = "Save",
                                onClick = onFinishEditing,
                                icon = Icons.Rounded.Check,
                                style = PlasmaButtonStyle.PRIMARY,
                                compact = true
                            )
                        }
                    }

                    // 1-Tap Layout Presets + JSON Export/Import Strip
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { WinPlayFilterPill("RPG Full", false, { onLayoutChanged(WinPlayTouchLayout.defaultLayout()); selectedControlId = null }) }
                        item { WinPlayFilterPill("VN Minimal", false, { onLayoutChanged(WinPlayTouchLayout.visualNovelMinimal()); selectedControlId = null }) }
                        item { WinPlayFilterPill("Compact", false, { onLayoutChanged(WinPlayTouchLayout.compactThumb()); selectedControlId = null }) }
                        item { WinPlayFilterPill("Hide All", !layout.enabled, { onLayoutChanged(layout.copy(enabled = !layout.enabled)) }) }
                        item {
                            WinPlayFilterPill("Copy JSON", false, {
                                val raw = WinPlayJson.encodeToString(WinPlayTouchLayout.serializer(), layout)
                                val cm = view.context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("WinPlay Layout JSON", raw))
                                Toast.makeText(view.context, "Copied button layout JSON", Toast.LENGTH_SHORT).show()
                            }, WinPlayColors.AccentBlue)
                        }
                        item {
                            WinPlayFilterPill("Paste JSON", false, {
                                val cm = view.context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val txt = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                                val parsed = runCatching { WinPlayJson.decodeFromString(WinPlayTouchLayout.serializer(), txt) }.getOrNull()
                                if (parsed != null) {
                                    onLayoutChanged(parsed)
                                    Toast.makeText(view.context, "Imported layout JSON", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(view.context, "Clipboard has no valid WinPlay layout JSON", Toast.LENGTH_SHORT).show()
                                }
                            }, WinPlayColors.StatusGreen)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Opacity ${(layout.opacity * 100).roundToInt()}%", color = WinPlayColors.TextSecondary, fontSize = 10.5.sp, modifier = Modifier.width(68.dp))
                        Slider(
                            value = layout.opacity,
                            onValueChange = { onLayoutChanged(layout.copy(opacity = it)) },
                            valueRange = 0.10f..1.0f,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White),
                            modifier = Modifier.weight(1f).height(24.dp)
                        )
                        if (selected != null) {
                            Spacer(Modifier.width(10.dp))
                            Text("Size ${(selected.scale * 100).roundToInt()}%", color = WinPlayColors.TextSecondary, fontSize = 10.5.sp, modifier = Modifier.width(56.dp))
                            Slider(
                                value = selected.scale,
                                onValueChange = { newScale ->
                                    val updated = layout.controls.map { c ->
                                        if (c.id == selected.id) c.copy(scale = newScale) else c
                                    }
                                    onLayoutChanged(layout.copy(controls = updated))
                                },
                                valueRange = 0.60f..1.55f,
                                colors = SliderDefaults.colors(thumbColor = WinPlayColors.AccentBlue, activeTrackColor = WinPlayColors.AccentBlue),
                                modifier = Modifier.weight(1f).height(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddKeyDialog) {
        val addableKeys = listOf(
            Triple("SPACE", " ", 32),
            Triple("ENTER", "Enter", 13),
            Triple("TAB", "Tab", 9),
            Triple("F5", "F5", 116),
            Triple("F9", "F9", 120),
            Triple("HIDE", "h", 72),
            Triple("SKIP", "Control", 17),
            Triple("SHIFT", "Shift", 16),
            Triple("PAGEUP", "PageUp", 33),
            Triple("PAGEDN", "PageDown", 34)
        )
        AlertDialog(
            onDismissRequest = { showAddKeyDialog = false },
            containerColor = WinPlayColors.SurfaceLow,
            title = { Text("Add Custom Button", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(addableKeys) { (label, domKey, keyCode) ->
                        WinPlayFilterPill(
                            label = label,
                            selected = false,
                            onClick = {
                                val newId = "custom_${label.lowercase()}_${System.currentTimeMillis() % 1000}"
                                val newSpec = TouchControlSpec(
                                    id = newId,
                                    label = label,
                                    xFraction = 0.50f,
                                    yFraction = 0.50f,
                                    scale = 0.82f,
                                    domKey = domKey,
                                    legacyKeyCode = keyCode,
                                    isMacro = true
                                )
                                onLayoutChanged(layout.copy(enabled = true, controls = layout.controls + newSpec))
                                selectedControlId = newId
                                showAddKeyDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddKeyDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun VirtualDpadControl(
    spec: TouchControlSpec,
    sizeDp: androidx.compose.ui.unit.Dp,
    alpha: Float,
    isEditing: Boolean,
    isSelected: Boolean,
    hapticEnabled: Boolean,
    onDirectionChange: (String, Int, Boolean) -> Unit,
    onDragBy: (Float, Float) -> Unit,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    var activeDirs by remember { mutableStateOf(setOf<String>()) }

    fun updateDirections(next: Set<String>) {
        if (next == activeDirs) return
        val released = activeDirs - next
        val pressed = next - activeDirs
        released.forEach { d -> onDirectionChange(d, dirKeyCode(d), false) }
        pressed.forEach { d ->
            if (hapticEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onDirectionChange(d, dirKeyCode(d), true)
        }
        activeDirs = next
    }

    val gestureMod = if (isEditing) {
        Modifier.pointerInput(spec.id, isEditing) {
            detectDragGestures(
                onDragStart = { onSelect() },
                onDrag = { change, dragAmount ->
                    change.consume()
                    onDragBy(dragAmount.x, dragAmount.y)
                }
            )
        }
    } else {
        Modifier.pointerInput(spec.id, isEditing) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val pressedChange = event.changes.firstOrNull { it.pressed }
                    event.changes.forEach { it.consume() }
                    if (pressedChange == null || event.type == PointerEventType.Release) {
                        updateDirections(emptySet())
                    } else {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = pressedChange.position.x - cx
                        val dy = pressedChange.position.y - cy
                        val dead = size.width * 0.14f
                        val next = buildSet {
                            if (abs(dx) > dead || abs(dy) > dead) {
                                if (dx < -dead) add("ArrowLeft")
                                if (dx > dead) add("ArrowRight")
                                if (dy < -dead) add("ArrowUp")
                                if (dy > dead) add("ArrowDown")
                            }
                        }
                        updateDirections(next)
                    }
                }
            }
        }
    }

    val ringBorder = if (isSelected) Color.White else Color.White.copy(alpha = 0.28f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(sizeDp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(Color(0x88000000))
            .border(if (isSelected) 2.dp else 1.dp, ringBorder, CircleShape)
            .then(gestureMod)
    ) {
        Box(
            modifier = Modifier
                .size(width = sizeDp * 0.26f, height = sizeDp * 0.74f)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.14f))
        )
        Box(
            modifier = Modifier
                .size(width = sizeDp * 0.74f, height = sizeDp * 0.26f)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.14f))
        )
        Text("▲", color = if ("ArrowUp" in activeDirs) Color.White else Color.White.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp))
        Text("▼", color = if ("ArrowDown" in activeDirs) Color.White else Color.White.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
        Text("◀", color = if ("ArrowLeft" in activeDirs) Color.White else Color.White.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 10.dp))
        Text("▶", color = if ("ArrowRight" in activeDirs) Color.White else Color.White.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp))
    }
}

@Composable
private fun VirtualActionButton(
    spec: TouchControlSpec,
    sizeDp: androidx.compose.ui.unit.Dp,
    alpha: Float,
    isEditing: Boolean,
    isSelected: Boolean,
    onPressState: (Boolean) -> Unit,
    onDragBy: (Float, Float) -> Unit,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }

    val gestureMod = if (isEditing) {
        Modifier.pointerInput(spec.id, isEditing) {
            detectDragGestures(
                onDragStart = { onSelect() },
                onDrag = { change, dragAmount ->
                    change.consume()
                    onDragBy(dragAmount.x, dragAmount.y)
                }
            )
        }
    } else {
        Modifier.pointerInput(spec.id, isEditing) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val anyPressed = event.changes.any { it.pressed }
                    event.changes.forEach { it.consume() }
                    if (anyPressed != pressed) {
                        pressed = anyPressed
                        onPressState(anyPressed)
                    }
                }
            }
        }
    }

    val shape = if (spec.isMacro) RoundedCornerShape(10.dp) else CircleShape
    val bgColor = when {
        pressed -> Color.White
        else -> Color(0x9908080A)
    }
    val borderColor = when {
        isSelected -> Color.White
        pressed -> Color.White
        else -> Color.White.copy(alpha = 0.32f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(sizeDp)
            .alpha(alpha)
            .clip(shape)
            .background(bgColor)
            .border(if (isSelected) 2.dp else 1.dp, borderColor, shape)
            .then(gestureMod)
    ) {
        Text(
            text = spec.label,
            color = if (pressed) Color.Black else Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (spec.label.length > 5) 9.5.sp else 11.sp,
            maxLines = 1
        )
    }
}

private fun dirKeyCode(domKey: String): Int = when (domKey) {
    "ArrowLeft" -> 37
    "ArrowUp" -> 38
    "ArrowRight" -> 39
    "ArrowDown" -> 40
    else -> 0
}
