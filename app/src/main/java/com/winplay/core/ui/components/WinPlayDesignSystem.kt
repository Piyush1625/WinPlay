package com.winplay.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winplay.core.ui.theme.WinPlayColors

/**
 * Pure Black `#000000` AMOLED Backdrop — pixel-off OLED black with zero distracting haze.
 */
@Composable
fun WinPlayAtmosphericCanvas(
    animate: Boolean = false,
    darkTheme: Boolean = true,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (darkTheme) WinPlayColors.AmoledBlack else MaterialTheme.colorScheme.background)
    )
}

/**
 * Structured Pure Black AMOLED Surface Card with razor-sharp 1dp hairline border.
 */
@Composable
fun WinPlayGlassCard(
    modifier: Modifier = Modifier,
    accentColor: Color = WinPlayColors.HairlineBorder,
    cornerRadius: Dp = 14.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "card_scale"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val borderColor = if (accentColor == WinPlayColors.HairlineBorder) {
        WinPlayColors.HairlineBorder
    } else {
        accentColor.copy(alpha = 0.32f)
    }

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(WinPlayColors.SurfaceLow)
            .border(1.dp, borderColor, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else Modifier
            ),
        content = content
    )
}

/**
 * Structured Grouped Section Container (unified surface with crisp 1dp dividers between rows).
 */
@Composable
fun WinPlayGroupedCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title.uppercase(),
                color = WinPlayColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(WinPlayColors.SurfaceLow)
                .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(14.dp)),
            content = content
        )
    }
}

@Composable
fun WinPlayGroupDivider() {
    HorizontalDivider(
        color = WinPlayColors.HairlineBorder,
        thickness = 1.dp,
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

enum class PlasmaButtonStyle { PRIMARY, GOLD, EMERALD, GHOST, DANGER }

/**
 * Structured High-Contrast AMOLED Hardware Button — crisp, compact, zero neon rainbow clutter.
 */
@Composable
fun WinPlayPlasmaButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: PlasmaButtonStyle = PlasmaButtonStyle.PRIMARY,
    enabled: Boolean = true,
    compact: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "btn_scale"
    )

    val shape = RoundedCornerShape(if (compact) 10.dp else 12.dp)
    val (bgColor, borderColor, contentColor) = when (style) {
        PlasmaButtonStyle.PRIMARY -> Triple(WinPlayColors.AccentWhite, WinPlayColors.AccentWhite, Color.Black)
        PlasmaButtonStyle.GOLD -> Triple(WinPlayColors.StatusGold, WinPlayColors.StatusGold, Color.Black)
        PlasmaButtonStyle.EMERALD -> Triple(WinPlayColors.StatusGreen, WinPlayColors.StatusGreen, Color.Black)
        PlasmaButtonStyle.DANGER -> Triple(WinPlayColors.StatusRed, WinPlayColors.StatusRed, Color.White)
        PlasmaButtonStyle.GHOST -> Triple(WinPlayColors.SurfaceMid, WinPlayColors.HairlineStrong, WinPlayColors.TextPrimary)
    }

    val effectiveAlpha = if (enabled) 1f else 0.38f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(bgColor.copy(alpha = bgColor.alpha * effectiveAlpha))
            .border(1.dp, borderColor.copy(alpha = borderColor.alpha * effectiveAlpha), shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(
                horizontal = if (compact) 12.dp else 14.dp,
                vertical = if (compact) 8.dp else 10.dp
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(if (compact) 15.dp else 16.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (compact) 11.5.sp else 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Precision AMOLED Pill Toggle Switch with crisp spring motion.
 */
@Composable
fun WinPlayToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = WinPlayColors.AccentWhite
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "toggle_thumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) activeColor else WinPlayColors.SurfaceHigh,
        animationSpec = tween(180),
        label = "toggle_track"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) activeColor else WinPlayColors.HairlineStrong,
        animationSpec = tween(180),
        label = "toggle_border"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) Color.Black else WinPlayColors.TextSecondary,
        animationSpec = tween(180),
        label = "toggle_dot"
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .size(width = 44.dp, height = 24.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(18.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

/**
 * Structured Compact Filter Pill with subtle crisp border & smooth selection transition.
 */
@Composable
fun WinPlayFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accentColor: Color = WinPlayColors.AccentWhite,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) accentColor else WinPlayColors.SurfaceLow,
        animationSpec = tween(180),
        label = "pill_bg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) accentColor else WinPlayColors.HairlineBorder,
        animationSpec = tween(180),
        label = "pill_border"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            if (accentColor == WinPlayColors.AccentWhite || accentColor == WinPlayColors.StatusGold || accentColor == WinPlayColors.StatusGreen) {
                Color.Black
            } else Color.White
        } else WinPlayColors.TextSecondary,
        animationSpec = tween(180),
        label = "pill_text"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 11.5.sp,
            maxLines = 1
        )
    }
}

/**
 * Connected Segmented Bar for crisp two- or three-tab switching.
 */
@Composable
fun WinPlaySegmentedBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(WinPlayColors.SurfaceLow)
            .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(12.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val bg by animateColorAsState(
                targetValue = if (selected) WinPlayColors.SurfaceHigh else Color.Transparent,
                animationSpec = tween(180),
                label = "seg_bg_$idx"
            )
            val txt by animateColorAsState(
                targetValue = if (selected) Color.White else WinPlayColors.TextSecondary,
                animationSpec = tween(180),
                label = "seg_txt_$idx"
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(bg)
                    .then(
                        if (selected) Modifier.border(1.dp, WinPlayColors.HairlineStrong, RoundedCornerShape(9.dp))
                        else Modifier
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelect(idx) }
                    .padding(vertical = 8.dp)
            ) {
                Text(label, color = txt, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

data class DockDestination(
    val index: Int,
    val label: String,
    val icon: ImageVector,
    val accent: Color
)

/**
 * Pure Black AMOLED Bottom Navigation Bar — crisp, anchored cleanly with hairline top separator.
 */
@Composable
fun WinPlayFloatingDock(
    destinations: List<DockDestination>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(WinPlayColors.AmoledBlack)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = WinPlayColors.HairlineBorder, thickness = 1.dp)
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            destinations.forEach { dest ->
                val isSelected = selectedIndex == dest.index
                val pillBg by animateColorAsState(
                    targetValue = if (isSelected) WinPlayColors.SurfaceMid else Color.Transparent,
                    animationSpec = tween(180),
                    label = "dock_bg_${dest.index}"
                )
                val tint by animateColorAsState(
                    targetValue = if (isSelected) Color.White else WinPlayColors.TextMuted,
                    animationSpec = tween(180),
                    label = "dock_tint_${dest.index}"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(pillBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(dest.index) }
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.label,
                        tint = tint,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = dest.label,
                        color = tint,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Top Non-Overlapping Pure Black Toast Notification Pill.
 */
@Composable
fun WinPlayTopToast(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(tween(180)),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(tween(150)),
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(WinPlayColors.SurfaceMid)
                .border(1.dp, WinPlayColors.HairlineStrong, RoundedCornerShape(12.dp))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(WinPlayColors.AccentBlue)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message.orEmpty(),
                color = WinPlayColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss",
                tint = WinPlayColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

/**
 * Clean Minimal Monochrome AMOLED Cartridge Cover when a game has no cover file.
 */
@Composable
fun WinPlayProceduralCover(
    title: String,
    engineBadge: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val initials = remember(title) {
        val parts = title.split(Regex("[\\s._-]+")).filter { it.isNotBlank() }
        if (parts.size >= 2) "${parts[0].first()}${parts[1].first()}".uppercase()
        else title.take(2).uppercase().ifBlank { "WP" }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF09090C))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 18.dp.toPx()
            val grid = Color.White.copy(alpha = 0.035f)
            var x = step
            while (x < size.width) {
                drawLine(grid, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = step
            while (y < size.height) {
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
            // Subtle precision left accent line
            drawLine(accent.copy(alpha = 0.7f), Offset(0f, 0f), Offset(0f, size.height), strokeWidth = 4f)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.align(Alignment.Center)
        ) {
            Text(
                text = initials,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.5.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = engineBadge,
                color = WinPlayColors.TextSecondary,
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

/**
 * Clean AMOLED Linear Progress Bar.
 */
@Composable
fun WinPlayAnimatedProgressBar(
    progress: Float,
    accent: Color = WinPlayColors.AccentBlue,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0.02f, 1f),
        animationSpec = tween(160),
        label = "dl_prog"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape)
            .background(WinPlayColors.SurfaceHigh)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .height(5.dp)
                .clip(CircleShape)
                .background(accent)
        )
    }
}

/**
 * Medium-Range Clean Screen Header (compact, crisp, zero oversized titles).
 */
@Composable
fun WinPlaySectionHeader(
    eyebrow: String,
    title: String,
    accent: Color = WinPlayColors.AccentBlue,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = WinPlayColors.TextPrimary
            )
            if (eyebrow.isNotBlank()) {
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.bodySmall,
                    color = WinPlayColors.TextSecondary
                )
            }
        }
        if (trailing != null) trailing()
    }
}
