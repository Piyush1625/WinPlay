package com.winplay.core.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.winplay.sdk.TouchControlSpec
import com.winplay.sdk.WinPlayTouchLayout
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pro-Grade Multi-Touch Virtual Gamepad & Drag-and-Drop Visual Layout Editor.
 *
 * Play Mode:
 * - True multi-touch: hold D-Pad with left thumb while tapping Action/Shift buttons with right thumb.
 * - Consumes touch events strictly on control hitboxes so empty screen space passes through
 *   untouched to WebView (essential for point-and-click Visual Novels & RPG Maker touch movement).
 *
 * Edit Mode:
 * - Drag any button anywhere on screen (persisted as normalized `0..1` coordinates across rotations).
 * - Tap any button to select it and tune its individual Scale, Visibility, and Global Opacity.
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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        val visibleControls = if (isEditing) layout.controls else layout.controls.filter { it.visible }

        visibleControls.forEach { spec ->
            val baseSizeDp = if (spec.isDpad) 144.dp else if (spec.isMacro) 56.dp else 64.dp
            val scaledSizeDp = baseSizeDp * spec.scale.coerceIn(0.6f, 1.6f)
            val sizePx = with(density) { scaledSizeDp.toPx() }
            val offsetX = (spec.xFraction * widthPx - sizePx / 2f).roundToInt()
            val offsetY = (spec.yFraction * heightPx - sizePx / 2f).roundToInt()
            val isSelected = isEditing && selectedControlId == spec.id
            val controlAlpha = when {
                isEditing && !spec.visible -> 0.25f
                isEditing -> 0.92f
                else -> layout.opacity.coerceIn(0.15f, 1f)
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
                                    xFraction = ((c.xFraction * widthPx + dx) / widthPx).coerceIn(0.06f, 0.94f),
                                    yFraction = ((c.yFraction * heightPx + dy) / heightPx).coerceIn(0.08f, 0.94f)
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
                                    xFraction = ((c.xFraction * widthPx + dx) / widthPx).coerceIn(0.05f, 0.95f),
                                    yFraction = ((c.yFraction * heightPx + dy) / heightPx).coerceIn(0.06f, 0.95f)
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

        // Floating Visual Layout Editor Inspector Bar
        if (isEditing) {
            val selected = layout.controls.firstOrNull { it.id == selectedControlId }
            Surface(
                color = Color(0xEE0D121F),
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                    .border(1.dp, Color(0x6622D3EE), RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .fillMaxWidth(0.92f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (selected != null) "Editing: ${selected.label}" else "Visual Layout Editor — Drag any control",
                            color = Color(0xFF22D3EE),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selected != null) {
                                IconButton(onClick = {
                                    val updated = layout.controls.map { c ->
                                        if (c.id == selected.id) c.copy(visible = !c.visible) else c
                                    }
                                    onLayoutChanged(layout.copy(controls = updated))
                                }) {
                                    Icon(
                                        imageVector = if (selected.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        contentDescription = "Toggle visibility",
                                        tint = Color.White
                                    )
                                }
                            }
                            IconButton(onClick = {
                                onLayoutChanged(WinPlayTouchLayout.defaultLayout())
                                selectedControlId = null
                            }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reset layout", tint = Color(0xFF94A3B8))
                            }
                            Spacer(Modifier.width(4.dp))
                            FilledTonalButton(onClick = onFinishEditing) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save")
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Opacity", color = Color(0xFFCBD5E1), fontSize = 11.sp, modifier = Modifier.width(56.dp))
                        Slider(
                            value = layout.opacity,
                            onValueChange = { onLayoutChanged(layout.copy(opacity = it)) },
                            valueRange = 0.2f..1.0f,
                            modifier = Modifier.weight(1f).height(28.dp)
                        )
                        if (selected != null) {
                            Spacer(Modifier.width(12.dp))
                            Text("Scale", color = Color(0xFFCBD5E1), fontSize = 11.sp, modifier = Modifier.width(40.dp))
                            Slider(
                                value = selected.scale,
                                onValueChange = { newScale ->
                                    val updated = layout.controls.map { c ->
                                        if (c.id == selected.id) c.copy(scale = newScale) else c
                                    }
                                    onLayoutChanged(layout.copy(controls = updated))
                                },
                                valueRange = 0.65f..1.5f,
                                modifier = Modifier.weight(1f).height(28.dp)
                            )
                        }
                    }
                }
            }
        }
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

    val ringBorder = if (isSelected) Color(0xFF22D3EE) else Color(0x8894A3B8)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(sizeDp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(Color(0x660B1120))
            .border(if (isSelected) 2.5.dp else 1.5.dp, ringBorder, CircleShape)
            .then(gestureMod)
    ) {
        // Cross arms indicator
        Box(
            modifier = Modifier
                .size(width = sizeDp * 0.28f, height = sizeDp * 0.78f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x5522D3EE))
        )
        Box(
            modifier = Modifier
                .size(width = sizeDp * 0.78f, height = sizeDp * 0.28f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x5522D3EE))
        )
        Text(
            text = "▲",
            color = if ("ArrowUp" in activeDirs) Color(0xFF22D3EE) else Color.White,
            fontSize = 13.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
        )
        Text(
            text = "▼",
            color = if ("ArrowDown" in activeDirs) Color(0xFF22D3EE) else Color.White,
            fontSize = 13.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
        )
        Text(
            text = "◀",
            color = if ("ArrowLeft" in activeDirs) Color(0xFF22D3EE) else Color.White,
            fontSize = 13.sp,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 10.dp)
        )
        Text(
            text = "▶",
            color = if ("ArrowRight" in activeDirs) Color(0xFF22D3EE) else Color.White,
            fontSize = 13.sp,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp)
        )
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

    val shape = if (spec.isMacro) RoundedCornerShape(14.dp) else CircleShape
    val bgColor = when {
        pressed -> Color(0xCC22D3EE)
        spec.isMacro -> Color(0x771E293B)
        else -> Color(0x8810182C)
    }
    val borderColor = when {
        isSelected -> Color(0xFF22D3EE)
        pressed -> Color.White
        else -> Color(0x996366F1)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(sizeDp)
            .alpha(alpha)
            .clip(shape)
            .background(bgColor)
            .border(if (isSelected) 2.5.dp else 1.5.dp, borderColor, shape)
            .then(gestureMod)
    ) {
        Text(
            text = spec.label,
            color = if (pressed) Color(0xFF07090F) else Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            fontSize = if (spec.label.length > 5) 10.sp else 12.sp,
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
