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
    // True Pure Black AMOLED Precision Palette
    val AmoledBlack = Color(0xFF000000)
    val SurfaceLow = Color(0xFF0A0A0D)
    val SurfaceMid = Color(0xFF121217)
    val SurfaceHigh = Color(0xFF1B1B22)
    val HairlineBorder = Color(0xFF22222B)
    val HairlineStrong = Color(0xFF32323F)

    // Restrained Hardware Accents (Zero Neon Bloat)
    val AccentWhite = Color(0xFFFFFFFF)
    val AccentBlue = Color(0xFF3B82F6)
    val StatusGreen = Color(0xFF22C55E)
    val StatusGold = Color(0xFFEAB308)
    val StatusRed = Color(0xFFEF4444)
    val AccentViolet = Color(0xFF8B5CF6)

    val TextPrimary = Color(0xFFF4F4F6)
    val TextSecondary = Color(0xFF9494A3)
    val TextMuted = Color(0xFF5D5D6B)

    // Structured semantic aliases (keeps every module cleanly synchronized)
    val VoidCanvas = AmoledBlack
    val DeepGlass = SurfaceLow
    val GlassCard = SurfaceLow
    val GlassElevated = SurfaceMid
    val RimSubtle = HairlineBorder

    val PlasmaCyan = AccentBlue
    val HyperViolet = AccentViolet
    val NeonMint = StatusGreen
    val CheatGold = StatusGold
    val CheatAmber = Color(0xFFCA8A04)
    val CrimsonRose = StatusRed
    val ElectricBlue = AccentBlue

    val ObsidianBg = AmoledBlack
    val ObsidianSurface = SurfaceLow
    val ObsidianCard = SurfaceMid
    val CyanAccent = AccentBlue
    val IndigoAccent = AccentViolet
    val EmeraldAccent = StatusGreen
    val RoseError = StatusRed
    val AmberWarn = StatusGold
    val SlateText = TextSecondary
}

private val WinPlayAmoledScheme = darkColorScheme(
    primary = WinPlayColors.AccentBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF13223D),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = WinPlayColors.AccentViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1E1730),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = WinPlayColors.StatusGreen,
    onTertiary = Color.Black,
    background = WinPlayColors.AmoledBlack,
    onBackground = WinPlayColors.TextPrimary,
    surface = WinPlayColors.SurfaceLow,
    onSurface = WinPlayColors.TextPrimary,
    surfaceVariant = WinPlayColors.SurfaceMid,
    onSurfaceVariant = WinPlayColors.TextSecondary,
    outline = WinPlayColors.HairlineBorder,
    error = WinPlayColors.StatusRed,
    onError = Color.White
)

private val WinPlayLightScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF6D28D9),
    onSecondary = Color.White,
    tertiary = Color(0xFF16A34A),
    background = Color(0xFFF6F6F8),
    onBackground = Color(0xFF09090B),
    surface = Color.White,
    onSurface = Color(0xFF09090B),
    surfaceVariant = Color(0xFFECECF0),
    onSurfaceVariant = Color(0xFF52525B),
    outline = Color(0xFFD4D4D8),
    error = Color(0xFFDC2626)
)

/**
 * Medium-range, refined console typography — compact, balanced, never oversized.
 */
private val WinPlayTypography = Typography(
    headlineLarge = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    bodyMedium = TextStyle(fontSize = 12.5.sp, lineHeight = 17.5.sp),
    bodySmall = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp),
    labelMedium = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp)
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
            if (darkTheme) dynamicDarkColorScheme(ctx).copy(background = WinPlayColors.AmoledBlack)
            else dynamicLightColorScheme(ctx)
        }
        darkTheme -> WinPlayAmoledScheme
        else -> WinPlayLightScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = WinPlayTypography,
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

fun formatSpeed(bytesPerSec: Long): String =
    if (bytesPerSec <= 0L) "" else "${formatByteSize(bytesPerSec)}/s"

fun formatTimestamp(ms: Long): String =
    if (ms <= 0L) "" else SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(ms))
