package com.winplay.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winplay.core.ui.theme.WinPlayColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated Aether Console obsidian background with drifting radial plasma auroras
 * and subtle architectural dot-grid texture.
 */
@Composable
fun WinPlayAtmosphericCanvas(
    animate: Boolean = true,
    darkTheme: Boolean = true,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "aether_bg")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura_phase"
    )
    val effectivePhase = if (animate) phase else 0.7f

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(if (darkTheme) WinPlayColors.VoidCanvas else MaterialTheme.colorScheme.background)
    ) {
        val w = size.width
        val h = size.height
        if (darkTheme) {
            // Drifting Cyan Aurora (top-left)
            val c1 = Offset(
                x = w * (0.20f + 0.10f * cos(effectivePhase)),
                y = h * (0.12f + 0.06f * sin(effectivePhase))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(WinPlayColors.PlasmaCyan.copy(alpha = 0.14f), Color.Transparent),
                    center = c1,
                    radius = w * 0.75f
                ),
                radius = w * 0.75f,
                center = c1
            )

            // Drifting Violet Aurora (mid-right)
            val c2 = Offset(
                x = w * (0.85f + 0.08f * sin(effectivePhase * 0.8f)),
                y = h * (0.48f + 0.08f * cos(effectivePhase * 0.8f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(WinPlayColors.HyperViolet.copy(alpha = 0.15f), Color.Transparent),
                    center = c2,
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = c2
            )

            // Subtle Mint Floor Glow (bottom-left)
            val c3 = Offset(
                x = w * (0.18f + 0.06f * sin(effectivePhase * 1.2f)),
                y = h * 0.88f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(WinPlayColors.NeonMint.copy(alpha = 0.08f), Color.Transparent),
                    center = c3,
                    radius = w * 0.58f
                ),
                radius = w * 0.58f,
                center = c3
            )

            // Architectural micro-dot grid
            val step = 34.dp.toPx()
            val dotColor = Color.White.copy(alpha = 0.032f)
            var y = step
            while (y < h) {
                var x = step
                while (x < w) {
                    drawCircle(dotColor, radius = 1.1f, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }
    }
}

/**
 * Custom Frosted Glass Console Card with directional neon rim lighting & spring press physics.
 */
@Composable
fun WinPlayGlassCard(
    modifier: Modifier = Modifier,
    accentColor: Color = WinPlayColors.PlasmaCyan,
    cornerRadius: Dp = 22.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "card_scale"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.42f),
            Color.White.copy(alpha = 0.08f),
            accentColor.copy(alpha = 0.14f)
        )
    )
    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            WinPlayColors.GlassElevated.copy(alpha = 0.88f),
            WinPlayColors.DeepGlass.copy(alpha = 0.92f)
        )
    )

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(fillBrush)
            .border(1.dp, rimBrush, shape)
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

enum class PlasmaButtonStyle { PRIMARY, GOLD, EMERALD, GHOST, DANGER }

/**
 * Signature WinPlay Gradient Plasma Button with spring bounce & crisp console iconography.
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
        targetValue = if (isPressed && enabled) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "btn_scale"
    )

    val shape = RoundedCornerShape(if (compact) 14.dp else 16.dp)
    val (bgBrush, borderColor, contentColor) = when (style) {
        PlasmaButtonStyle.PRIMARY -> Triple(
            Brush.horizontalGradient(listOf(WinPlayColors.PlasmaCyan, Color(0xFF3B82F6), WinPlayColors.HyperViolet)),
            WinPlayColors.PlasmaCyan.copy(alpha = 0.7f),
            Color(0xFF031018)
        )
        PlasmaButtonStyle.GOLD -> Triple(
            Brush.horizontalGradient(listOf(WinPlayColors.CheatGold, WinPlayColors.CheatAmber)),
            WinPlayColors.CheatGold.copy(alpha = 0.8f),
            Color(0xFF1A0F00)
        )
        PlasmaButtonStyle.EMERALD -> Triple(
            Brush.horizontalGradient(listOf(WinPlayColors.NeonMint, Color(0xFF06B6D4))),
            WinPlayColors.NeonMint.copy(alpha = 0.7f),
            Color(0xFF021A12)
        )
        PlasmaButtonStyle.DANGER -> Triple(
            Brush.horizontalGradient(listOf(WinPlayColors.CrimsonRose, Color(0xFFE11D48))),
            WinPlayColors.CrimsonRose.copy(alpha = 0.7f),
            Color.White
        )
        PlasmaButtonStyle.GHOST -> Triple(
            Brush.horizontalGradient(listOf(Color(0xCC121B31), Color(0xCC0D1528))),
            WinPlayColors.PlasmaCyan.copy(alpha = 0.35f),
            WinPlayColors.TextPrimary
        )
    }

    val effectiveAlpha = if (enabled) 1f else 0.42f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(bgBrush, alpha = effectiveAlpha)
            .border(1.dp, borderColor.copy(alpha = borderColor.alpha * effectiveAlpha), shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(
                horizontal = if (compact) 14.dp else 18.dp,
                vertical = if (compact) 10.dp else 13.dp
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
                    modifier = Modifier.size(if (compact) 16.dp else 19.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = contentColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 12.sp else 13.5.sp,
                letterSpacing = 0.3.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 100% Custom Redesigned Animated Neon Toggle Switch (replaces stock Material Switch everywhere).
 */
@Composable
fun WinPlayToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = WinPlayColors.PlasmaCyan
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "toggle_thumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) activeColor.copy(alpha = 0.28f) else Color(0xFF151E34),
        animationSpec = tween(220),
        label = "toggle_track"
    )
    val rimColor by animateColorAsState(
        targetValue = if (checked) activeColor else Color(0xFF334366),
        animationSpec = tween(220),
        label = "toggle_rim"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) activeColor else Color(0xFF8EA1C2),
        animationSpec = tween(220),
        label = "toggle_dot"
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .size(width = 50.dp, height = 28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.4.dp, rimColor, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(21.dp)
                .clip(CircleShape)
                .background(thumbColor)
        ) {
            Box(
                modifier = Modifier
                    .size(if (checked) 7.dp else 5.dp)
                    .clip(CircleShape)
                    .background(if (checked) Color(0xFF041019) else Color(0xFF1D2944))
            )
        }
    }
}

/**
 * Custom Animated Filter Pill with glowing status orb.
 */
@Composable
fun WinPlayFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accentColor: Color = WinPlayColors.PlasmaCyan,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.22f) else Color(0xAA0E1528),
        animationSpec = tween(200),
        label = "pill_bg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) accentColor else Color(0xFF263554),
        animationSpec = tween(200),
        label = "pill_border"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) accentColor else WinPlayColors.TextSecondary,
        animationSpec = tween(200),
        label = "pill_text"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (selected) accentColor else Color(0xFF475569))
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            color = textColor,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            maxLines = 1
        )
    }
}

data class DockDestination(
    val index: Int,
    val label: String,
    val icon: ImageVector,
    val accent: Color
)

/**
 * Detached Frosted-Obsidian Floating Console Navigation Dock.
 * Hovers cleanly with `navigationBarsPadding()`, never colliding with content or toast banners.
 */
@Composable
fun WinPlayFloatingDock(
    destinations: List<DockDestination>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xEE10192E), Color(0xF5080D1A))
                    )
                )
                .border(
                    1.dp,
                    Brush.horizontalGradient(
                        listOf(
                            WinPlayColors.PlasmaCyan.copy(alpha = 0.35f),
                            WinPlayColors.HyperViolet.copy(alpha = 0.35f),
                            WinPlayColors.CheatGold.copy(alpha = 0.28f)
                        )
                    ),
                    RoundedCornerShape(28.dp)
                )
                .padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            destinations.forEach { dest ->
                val isSelected = selectedIndex == dest.index
                val scale by animateFloatAsState(
                    targetValue = if (isSelected) 1.05f else 0.94f,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
                    label = "dock_scale_${dest.index}"
                )
                val pillBg by animateColorAsState(
                    targetValue = if (isSelected) dest.accent.copy(alpha = 0.18f) else Color.Transparent,
                    animationSpec = tween(220),
                    label = "dock_bg_${dest.index}"
                )
                val tint by animateColorAsState(
                    targetValue = if (isSelected) dest.accent else WinPlayColors.TextSecondary,
                    animationSpec = tween(220),
                    label = "dock_tint_${dest.index}"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .scale(scale)
                        .clip(RoundedCornerShape(20.dp))
                        .background(pillBg)
                        .then(
                            if (isSelected) Modifier.border(
                                1.dp,
                                dest.accent.copy(alpha = 0.55f),
                                RoundedCornerShape(20.dp)
                            ) else Modifier
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(dest.index) }
                        .padding(vertical = 7.dp, horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.label,
                        tint = tint,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = dest.label,
                        color = tint,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Top Animated Neo-Glass Toast Banner — floats cleanly below the status bar so it NEVER overlaps
 * any bottom dock, FAB, or game card.
 */
@Composable
fun WinPlayTopToast(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(tween(220)),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(tween(180)),
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xF20D162B))
                .border(
                    1.2.dp,
                    Brush.horizontalGradient(listOf(WinPlayColors.PlasmaCyan, WinPlayColors.HyperViolet)),
                    RoundedCornerShape(18.dp)
                )
                .clickable(onClick = onDismiss)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(WinPlayColors.PlasmaCyan.copy(alpha = 0.18f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = WinPlayColors.PlasmaCyan,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = message.orEmpty(),
                color = WinPlayColors.TextPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss",
                tint = WinPlayColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Glowing Procedural Holographic Box Art rendered when a game folder doesn't include a cover image.
 */
@Composable
fun WinPlayProceduralCover(
    title: String,
    engineBadge: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "cover_shimmer")
    val sweep by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(3800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )

    val initials = remember(title) {
        val parts = title.split(Regex("[\\s._-]+")).filter { it.isNotBlank() }
        if (parts.size >= 2) {
            "${parts[0].first()}${parts[1].first()}".uppercase()
        } else {
            title.take(2).uppercase().ifBlank { "WP" }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF0A1022), accent.copy(alpha = 0.28f), Color(0xFF0B0E1D)),
                    start = Offset.Zero,
                    end = Offset(w, h)
                )
            )
            // Angled synthwave horizon lines
            for (i in 1..4) {
                val y = h * (0.2f * i)
                drawLine(
                    color = accent.copy(alpha = 0.14f),
                    start = Offset(0f, y),
                    end = Offset(w, y - h * 0.18f),
                    strokeWidth = 1.2f
                )
            }
            // Geometric hex emblem behind monogram
            val cx = w * 0.5f
            val cy = h * 0.48f
            val r = minOf(w, h) * 0.28f
            val hex = Path().apply {
                for (i in 0..5) {
                    val ang = Math.toRadians((60 * i - 30).toDouble())
                    val px = cx + (r * cos(ang)).toFloat()
                    val py = cy + (r * sin(ang)).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(hex, color = accent.copy(alpha = 0.12f))
            drawPath(hex, color = accent.copy(alpha = 0.52f), style = Stroke(width = 2.2f))

            // Specular shimmer band
            val bandX = w * sweep
            drawLine(
                brush = Brush.linearGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.12f), Color.Transparent),
                    start = Offset(bandX - 40f, 0f),
                    end = Offset(bandX + 40f, h)
                ),
                start = Offset(bandX, 0f),
                end = Offset(bandX - 30f, h),
                strokeWidth = 36f
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.align(Alignment.Center)
        ) {
            Text(
                text = initials,
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp
            )
            Text(
                text = engineBadge,
                color = accent,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
        }
    }
}

/**
 * Glowing Gradient Progress Bar with live telemetry readout.
 */
@Composable
fun WinPlayAnimatedProgressBar(
    progress: Float,
    accent: Color = WinPlayColors.PlasmaCyan,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0.02f, 1f),
        animationSpec = tween(180),
        label = "dl_prog"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(CircleShape)
            .background(Color(0xFF0A1020))
            .border(1.dp, accent.copy(alpha = 0.25f), CircleShape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .height(9.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(listOf(accent, WinPlayColors.HyperViolet))
                )
        )
    }
}

@Composable
fun WinPlaySectionHeader(
    eyebrow: String,
    title: String,
    accent: Color = WinPlayColors.PlasmaCyan,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 16.dp, height = 3.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = eyebrow.uppercase(),
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.4.sp
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = WinPlayColors.TextPrimary
            )
        }
        if (trailing != null) trailing()
    }
}
