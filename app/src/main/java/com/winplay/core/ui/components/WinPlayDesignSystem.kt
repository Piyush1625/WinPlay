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

@Composable
fun WinPlayAtmosphericCanvas(
    animate: Boolean = false,
    darkTheme: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (!darkTheme) {
        Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    // WinPlay v5.0: True Pure AMOLED (#000000) pixel-off canvas for maximum OLED contrast & zero washout.
    Box(modifier = modifier.fillMaxSize().background(WinPlayColors.AmoledVoid))
}

@Composable
fun WinPlayGlassCard(
    modifier: Modifier = Modifier,
    accentColor: Color = WinPlayColors.HairlineBorder,
    cornerRadius: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "card_scale"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (accentColor == WinPlayColors.HairlineBorder) {
        WinPlayColors.SpecularBorderBrush
    } else {
        Brush.verticalGradient(listOf(accentColor.copy(alpha = 0.65f), accentColor.copy(alpha = 0.18f)))
    }

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(WinPlayColors.CardSurfaceGradient)
            .border(1.dp, borderBrush, shape)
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
                color = WinPlayColors.AccentCyan.copy(alpha = 0.85f),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
                modifier = Modifier.padding(start = 6.dp, bottom = 7.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(WinPlayColors.CardSurfaceGradient)
                .border(1.dp, WinPlayColors.SpecularBorderBrush, RoundedCornerShape(18.dp)),
            content = content
        )
    }
}

@Composable
fun WinPlayGroupDivider() {
    HorizontalDivider(
        color = WinPlayColors.GlassBorderSubtle,
        thickness = 0.8.dp,
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

@Composable
fun WinPlaySearchCapsule(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    trailingContent: @Composable (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(WinPlayColors.ObsidianCard)
            .border(1.dp, WinPlayColors.SpecularBorderBrush, RoundedCornerShape(15.dp))
            .padding(horizontal = 13.dp)
    ) {
        Icon(
            imageVector = WinPlayIcons.SearchGlass,
            contentDescription = "Search",
            tint = WinPlayColors.AccentCyan,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = WinPlayColors.TextMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = WinPlayColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(WinPlayColors.AccentCyan),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(WinPlayColors.ObsidianElevated)
                    .clickable { onQueryChange("") }
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
        if (trailingContent != null) {
            Spacer(Modifier.width(6.dp))
            trailingContent()
        }
    }
}

enum class PlasmaButtonStyle { PRIMARY, GOLD, EMERALD, GHOST, DANGER }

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
        targetValue = if (isPressed && enabled) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "btn_scale"
    )

    val bgBrush = when (style) {
        PlasmaButtonStyle.PRIMARY -> WinPlayColors.HeroPrimaryGradient
        PlasmaButtonStyle.GOLD -> WinPlayColors.GoldTrainerGradient
        PlasmaButtonStyle.EMERALD -> WinPlayColors.EmeraldReadyGradient
        PlasmaButtonStyle.DANGER -> WinPlayColors.DangerGradient
        PlasmaButtonStyle.GHOST -> Brush.horizontalGradient(listOf(WinPlayColors.ObsidianElevated, WinPlayColors.ObsidianCard))
    }
    val borderColor = when (style) {
        PlasmaButtonStyle.PRIMARY -> WinPlayColors.AccentCyan.copy(alpha = 0.55f)
        PlasmaButtonStyle.GOLD -> WinPlayColors.StatusGold.copy(alpha = 0.55f)
        PlasmaButtonStyle.EMERALD -> WinPlayColors.StatusGreen.copy(alpha = 0.55f)
        PlasmaButtonStyle.DANGER -> WinPlayColors.StatusRed.copy(alpha = 0.55f)
        PlasmaButtonStyle.GHOST -> WinPlayColors.GlassBorderStrong
    }
    val contentColor = when (style) {
        PlasmaButtonStyle.GOLD -> Color(0xFF0A0A0D)
        else -> Color.White
    }

    val shape = RoundedCornerShape(if (compact) 11.dp else 14.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .scale(scale)
            .height(if (compact) 36.dp else 44.dp)
            .clip(shape)
            .background(if (enabled) bgBrush else Brush.horizontalGradient(listOf(WinPlayColors.ObsidianCard, WinPlayColors.ObsidianCard)))
            .border(1.dp, if (enabled) borderColor else WinPlayColors.GlassBorderSubtle, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = if (compact) 12.dp else 16.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) contentColor else WinPlayColors.TextMuted,
                modifier = Modifier.size(if (compact) 14.5.dp else 16.5.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = if (enabled) contentColor else WinPlayColors.TextMuted,
            fontSize = if (compact) 11.5.sp else 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun WinPlayToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = WinPlayColors.AccentCyan
) {
    val effectiveActive = if (activeColor == WinPlayColors.AccentWhite) WinPlayColors.AccentCyan else activeColor
    val trackColor by animateColorAsState(
        targetValue = if (checked) effectiveActive.copy(alpha = 0.30f) else WinPlayColors.ObsidianElevated,
        animationSpec = tween(180),
        label = "toggle_track"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) effectiveActive else WinPlayColors.TextSecondary,
        animationSpec = tween(180),
        label = "toggle_thumb"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "toggle_offset"
    )

    Box(
        modifier = modifier
            .size(width = 44.dp, height = 25.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, if (checked) effectiveActive.copy(alpha = 0.75f) else WinPlayColors.GlassBorderStrong, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(19.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

@Composable
fun WinPlayFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accentColor: Color = WinPlayColors.AccentCyan,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val activeAccent = if (accentColor == WinPlayColors.AccentWhite) WinPlayColors.AccentIndigo else accentColor
    val bg = if (selected) activeAccent.copy(alpha = 0.22f) else WinPlayColors.ObsidianCard
    val border = if (selected) activeAccent.copy(alpha = 0.75f) else WinPlayColors.GlassBorderSubtle
    val textColor = if (selected) Color.White else WinPlayColors.TextSecondary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (selected) activeAccent else WinPlayColors.TextMuted, modifier = Modifier.size(13.dp))
        } else if (selected) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(activeAccent))
        }
        Text(
            text = label,
            color = textColor,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun WinPlaySegmentedBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (options.isEmpty()) return
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(WinPlayColors.ObsidianBase)
            .border(1.dp, WinPlayColors.GlassBorderSubtle, RoundedCornerShape(14.dp))
            .padding(3.dp)
    ) {
        val segWidth = maxWidth / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex.coerceIn(0, options.lastIndex),
            animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
            label = "seg_offset"
        )
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segWidth)
                .fillMaxSize()
                .clip(RoundedCornerShape(11.dp))
                .background(Brush.horizontalGradient(listOf(WinPlayColors.AccentIndigo.copy(alpha = 0.85f), WinPlayColors.AccentCyan.copy(alpha = 0.65f))))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(11.dp))
        )
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { idx, label ->
                val active = idx == selectedIndex
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(idx) }
                        )
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.White else WinPlayColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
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

@Composable
fun WinPlayFloatingDock(
    destinations: List<DockDestination>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (destinations.isEmpty()) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xEB0F0F13), Color(0xF5000000))
                    )
                )
                .border(1.dp, WinPlayColors.SpecularBorderBrush, RoundedCornerShape(24.dp))
                .padding(horizontal = 5.dp, vertical = 5.dp)
        ) {
            val itemWidth = maxWidth / destinations.size
            val clampedIdx = selectedIndex.coerceIn(0, destinations.lastIndex)
            val activeAccent = destinations[clampedIdx].accent
            val lensOffset by animateDpAsState(
                targetValue = itemWidth * clampedIdx,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                label = "dock_lens"
            )

            Box(
                modifier = Modifier
                    .offset(x = lensOffset)
                    .width(itemWidth)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(19.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(activeAccent.copy(alpha = 0.28f), activeAccent.copy(alpha = 0.10f))
                        )
                    )
                    .border(1.dp, activeAccent.copy(alpha = 0.50f), RoundedCornerShape(19.dp))
            )

            Row(modifier = Modifier.fillMaxSize()) {
                destinations.forEachIndexed { idx, dest ->
                    val selected = idx == clampedIdx
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 0.96f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                        label = "dock_scale_$idx"
                    )
                    val tint by animateColorAsState(
                        targetValue = if (selected) Color.White else WinPlayColors.TextMuted,
                        animationSpec = tween(160),
                        label = "dock_tint_$idx"
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(dest.index) }
                            )
                    ) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            tint = if (selected) dest.accent else tint,
                            modifier = Modifier.size(20.dp).scale(iconScale)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = dest.label,
                            color = tint,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WinPlayTopToast(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(WinPlayColors.ObsidianElevated)
                .border(1.dp, WinPlayColors.AccentCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(WinPlayColors.AccentCyan))
            Text(
                text = message.orEmpty(),
                color = WinPlayColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }
}

@Composable
fun WinPlayProceduralCover(
    title: String,
    engineBadge: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val initials = remember(title) {
        title.split(' ', '_', '-').filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifBlank { "WP" }
    }
    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(accent.copy(alpha = 0.34f), WinPlayColors.ObsidianCard, WinPlayColors.ObsidianVoid)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.35f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.18f),
                    radius = size.minDimension * 0.9f
                ),
                center = Offset(size.width * 0.85f, size.height * 0.18f),
                radius = size.minDimension * 0.9f
            )
            val step = 28.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(Color.White.copy(alpha = 0.04f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(Color.White.copy(alpha = 0.04f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
        }
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize().padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = engineBadge,
                    color = accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
            Text(
                text = initials,
                color = Color.White.copy(alpha = 0.22f),
                fontSize = 38.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp
            )
        }
    }
}

@Composable
fun WinPlayAnimatedProgressBar(
    progress: Float,
    accent: Color = WinPlayColors.AccentCyan,
    modifier: Modifier = Modifier
) {
    val clamped by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(220),
        label = "progress_bar"
    )
    Box(
        modifier = modifier
            .height(6.dp)
            .clip(CircleShape)
            .background(WinPlayColors.ObsidianVoid)
            .border(0.5.dp, WinPlayColors.GlassBorderSubtle, CircleShape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped)
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(WinPlayColors.AccentIndigo, accent)))
        )
    }
}

/**
 * Tactile Cyber-Deck Digital Cartridge Top Hardware Pin Bar (WinPlay v5.0).
 * Displays an engine-coded luminous connector strip + subtle hardware serial code (RPY8, RMMZ, RGSS, GDT4, WIN).
 */
@Composable
fun DigitalCartridgePinBar(
    accent: Color,
    serialCode: String,
    trackLabel: String = "",
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.fillMaxWidth().height(3.dp)
        ) {
            Box(modifier = Modifier.weight(0.42f).fillMaxSize().background(accent))
            Box(modifier = Modifier.weight(0.14f).fillMaxSize().background(accent.copy(alpha = 0.45f)))
            Box(modifier = Modifier.weight(0.14f).fillMaxSize().background(accent.copy(alpha = 0.25f)))
            Box(modifier = Modifier.weight(0.30f).fillMaxSize().background(WinPlayColors.AmoledHairline))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .background(WinPlayColors.AmoledSurfaceLow)
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(accent))
                Text(
                    text = "WP-$serialCode",
                    color = accent,
                    fontSize = 8.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }
            if (trackLabel.isNotBlank()) {
                Text(
                    text = trackLabel,
                    color = WinPlayColors.TextMuted,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun WinPlaySectionHeader(
    eyebrow: String,
    title: String,
    accent: Color = WinPlayColors.AccentCyan,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = eyebrow.uppercase(),
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                color = WinPlayColors.TextPrimary,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )
        }
        if (trailing != null) trailing()
    }
}
