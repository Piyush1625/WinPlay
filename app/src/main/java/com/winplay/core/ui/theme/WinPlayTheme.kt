package com.winplay.core.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WinPlayColors {
    // Aether Console Signature Palette
    val VoidCanvas = Color(0xFF050811)
    val DeepGlass = Color(0xFF0B1121)
    val GlassCard = Color(0xFF10182C)
    val GlassElevated = Color(0xFF16213B)
    val RimSubtle = Color(0xFF233252)

    val PlasmaCyan = Color(0xFF00F0FF)
    val HyperViolet = Color(0xFF8B5CF6)
    val NeonMint = Color(0xFF00F5A0)
    val CheatGold = Color(0xFFFFBE0B)
    val CheatAmber = Color(0xFFFF8800)
    val CrimsonRose = Color(0xFFFF3366)
    val ElectricBlue = Color(0xFF38BDF8)

    val TextPrimary = Color(0xFFF4F7FF)
    val TextSecondary = Color(0xFF8EA1C2)
    val TextMuted = Color(0xFF566785)

    // Backwards-compatible aliases
    val ObsidianBg = VoidCanvas
    val ObsidianSurface = DeepGlass
    val ObsidianCard = GlassCard
    val CyanAccent = PlasmaCyan
    val IndigoAccent = HyperViolet
    val EmeraldAccent = NeonMint
    val RoseError = CrimsonRose
    val AmberWarn = CheatGold
    val SlateText = TextSecondary
}

private val WinPlayDarkScheme = darkColorScheme(
    primary = WinPlayColors.PlasmaCyan,
    onPrimary = Color(0xFF02131A),
    primaryContainer = Color(0xFF0A3244),
    onPrimaryContainer = Color(0xFFD6FBFF),
    secondary = WinPlayColors.HyperViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF271B4D),
    onSecondaryContainer = Color(0xFFEBE5FF),
    tertiary = WinPlayColors.NeonMint,
    onTertiary = Color(0xFF032116),
    background = WinPlayColors.VoidCanvas,
    onBackground = WinPlayColors.TextPrimary,
    surface = WinPlayColors.DeepGlass,
    onSurface = WinPlayColors.TextPrimary,
    surfaceVariant = WinPlayColors.GlassCard,
    onSurfaceVariant = WinPlayColors.TextSecondary,
    outline = WinPlayColors.RimSubtle,
    error = WinPlayColors.CrimsonRose,
    onError = Color.White
)

private val WinPlayLightScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF082F49),
    secondary = Color(0xFF6D28D9),
    onSecondary = Color.White,
    tertiary = Color(0xFF059669),
    background = Color(0xFFF3F6FC),
    onBackground = Color(0xFF0B1222),
    surface = Color.White,
    onSurface = Color(0xFF0B1222),
    surfaceVariant = Color(0xFFE8EEF8),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626)
)

private val AetherTypography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 13.5.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelMedium = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
)

@Composable
fun WinPlayTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> WinPlayDarkScheme
        else -> WinPlayLightScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AetherTypography,
        content = content
    )
}

fun formatPlayTime(ms: Long): String {
    if (ms < 60_000L) return if (ms <= 0L) "Unplayed" else "< 1m"
    val totalMin = ms / 60_000L
    val hours = totalMin / 60
    val mins = totalMin % 60
    return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
}

fun formatByteSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return ""
    return "${formatByteSize(bytesPerSec)}/s"
}

fun formatTimestamp(ms: Long): String {
    if (ms <= 0L) return ""
    return SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(ms))
}
