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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winplay.core.ui.theme.WinPlayColors

/**
 * Pure Black `#000000` AMOLED Canvas — crisp pixel-off OLED surface.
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
 * Sculpted Pure Black AMOLED Surface Card with tactile spring press & subtle edge hairline.
 */
@Composable
fun WinPlayGlassCard(
    modifier: Modifier = Modifier,
    accentColor: Color = WinPlayColors.HairlineBorder,
    cornerRadius: Dp = 16.dp,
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
        accentColor.copy(alpha = 0.36f)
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
 * Structured Grouped Section Container with crisp header & internal 1dp hairline dividers.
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
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 6.dp, bottom = 7.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(WinPlayColors.SurfaceLow)
                .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(16.dp)),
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

/**
 * Unified Modern Pill Search Capsule — sleek, rounded, fluid AMOLED search bar
 * shared consistently across Library, Engines, and Save Vault.
 */
@Composable
fun WinPlaySearchCapsule(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    trailingContent: @Composable (() -> Unit)? = null
) {
    val active = query.isNotBlank()
    val borderColor by animateColorAsState(
        targetValue = if (active) WinPlayColors.HairlineStrong else WinPlayColors.HairlineBorder,
        animationSpec = tween(180),
        label = "search_border"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(WinPlayColors.SurfaceLow)
            .border(1.dp, borderColor, RoundedCornerShape(22.dp))
            .padding(start = 14.dp, end = 8.dp)
    ) {
        Icon(
            imageVector = WinPlayIcons.SearchGlass,
            contentDescription = "Search",
            tint = if (active) Color.White else WinPlayColors.TextSecondary,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = WinPlayColors.TextMuted,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (active) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(WinPlayColors.SurfaceMid)
                    .clickable { onQueryChange("") }
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = WinPlayColors.TextSecondary, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.width(4.dp))
        }
        if (trailingContent != null) {
            trailingContent()
        }
    }
}

enum class PlasmaButtonStyle { PRIMARY, GOLD, EMERALD, GHOST, DANGER }

/**
 * Tactile Sculpted AMOLED Hardware Button with pill-chamfer radius & spring feedback.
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

    val shape = RoundedCornerShape(if (compact) 11.dp else 13.dp)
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
 * Redesigned Precision AMOLED Toggle Switch with inner indicator dot & fluid spring slide.
 */
@Composable
fun WinPlayToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = WinPlayColors.AccentWhite
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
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
            .size(width = 46.dp, height = 26.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(thumbColor)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (checked) activeColor else WinPlayColors.SurfaceLow)
            )
        }
    }
}

/**
 * Fluid Pill Filter Chip with optional leading icon & animated contrast transition.
 */
@Composable
fun WinPlayFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accentColor: Color = WinPlayColors.AccentWhite,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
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

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
        }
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
 * Fluid Liquid Glass Segmented Switcher with spring-animated sliding pill indicator.
 */
@Composable
fun WinPlaySegmentedBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (options.isEmpty()) return
    val clamped = selectedIndex.coerceIn(0, options.lastIndex)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xE014141D), Color(0xF00B0B10))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.06f))
                ),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(3.dp)
    ) {
        val slotWidth = maxWidth / options.size
        val pillOffset by animateDpAsState(
            targetValue = slotWidth * clamped,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
            label = "seg_liquid_pill"
        )
        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(slotWidth)
                .fillMaxSize()
                .clip(RoundedCornerShape(17.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.09f))
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.10f))
                    ),
                    shape = RoundedCornerShape(17.dp)
                )
        )
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { idx, label ->
                val selected = idx == clamped
                val txt by animateColorAsState(
                    targetValue = if (selected) Color.White else WinPlayColors.TextSecondary,
                    animationSpec = tween(180),
                    label = "seg_txt_$idx"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(idx) }
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = label,
                        color = txt,
                        fontSize = 11.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
 * Apple Music-Inspired Liquid Glass Floating Navigation Bar (v3.2).
 *
 * Features:
 * - Translucent frosted multi-stop Liquid Glass pill container with specular top rim lighting.
 * - Physics-driven sliding glass lens pill (`animateDpAsState` + spring bounce) that glides
 *   fluidly behind the active destination across all 5 tabs.
 * - Tactile icon scale spring & crisp active tinting with zero overlapping labels.
 */
@Composable
fun WinPlayFloatingDock(
    destinations: List<DockDestination>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (destinations.isEmpty()) return
    val clampedIndex = selectedIndex.coerceIn(0, destinations.lastIndex)
    val activeAccent by animateColorAsState(
        targetValue = destinations[clampedIndex].accent,
        animationSpec = tween(220),
        label = "dock_active_accent"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.42f to Color(0xB8000000),
                    1f to Color(0xF5000000)
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(31.dp))
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xDC1B1B25),
                        0.45f to Color(0xE80F0F16),
                        1f to Color(0xF208080D)
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.30f),
                        0.5f to Color.White.copy(alpha = 0.09f),
                        1f to Color.White.copy(alpha = 0.16f)
                    ),
                    shape = RoundedCornerShape(31.dp)
                )
                .padding(5.dp)
        ) {
            val slotWidth = maxWidth / destinations.size
            val slidingOffset by animateDpAsState(
                targetValue = slotWidth * clampedIndex,
                animationSpec = spring(dampingRatio = 0.70f, stiffness = 340f),
                label = "liquid_glass_pill_slide"
            )

            // Sliding Liquid Glass Lens Pill (Apple Music-style translucent specular capsule)
            Box(
                modifier = Modifier
                    .offset(x = slidingOffset)
                    .width(slotWidth)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.22f),
                            0.48f to activeAccent.copy(alpha = 0.15f),
                            1f to Color.White.copy(alpha = 0.08f)
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.50f),
                            0.65f to activeAccent.copy(alpha = 0.28f),
                            1f to Color.White.copy(alpha = 0.14f)
                        ),
                        shape = RoundedCornerShape(26.dp)
                    )
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxSize()
            ) {
                destinations.forEachIndexed { idx, dest ->
                    val isSelected = clampedIndex == idx
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) Color.White else WinPlayColors.TextMuted,
                        animationSpec = tween(200),
                        label = "dock_tint_${dest.index}"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.10f else 0.94f,
                        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
                        label = "dock_scale_${dest.index}"
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelect(dest.index) }
                            .padding(horizontal = 2.dp)
                    ) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            tint = if (isSelected && dest.accent != WinPlayColors.AccentWhite) dest.accent else tint,
                            modifier = Modifier.size(19.dp).scale(iconScale)
                        )
                        Spacer(Modifier.height(2.5.dp))
                        Text(
                            text = dest.label,
                            color = if (isSelected) Color.White else WinPlayColors.TextMuted,
                            fontSize = 9.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xF5111118))
                .border(1.dp, WinPlayColors.HairlineStrong, RoundedCornerShape(14.dp))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 13.dp, vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(WinPlayColors.StatusGreen)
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
 * Sculpted AMOLED Cartridge Cover Artwork when a game has no cover file on disk.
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
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0A0A0F), Color(0xFF101018), Color(0xFF07070A))
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 18.dp.toPx()
            val grid = Color.White.copy(alpha = 0.032f)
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
            drawLine(accent.copy(alpha = 0.75f), Offset(0f, 0f), Offset(0f, size.height), strokeWidth = 4f)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.align(Alignment.Center)
        ) {
            Text(
                text = initials,
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = engineBadge,
                color = accent.copy(alpha = 0.9f),
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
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
 * Medium-Range Clean Screen Header (refined, crisp, zero oversized titles).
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
