package com.winplay.core.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WinPlayColors {
    val ObsidianVoid = Color(0xFF05060A)
    val ObsidianBase = Color(0xFF0A0D14)
    val ObsidianCard = Color(0xFF101522)
    val ObsidianElevated = Color(0xFF171E30)
    val ObsidianInteractive = Color(0xFF202940)

    val GlassBorderSubtle = Color(0x1EFFFFFF)
    val GlassBorderStrong = Color(0x38FFFFFF)
    val SpecularTopRim = Color(0x42FFFFFF)

    val AccentWhite = Color(0xFFFFFFFF)
    val AccentIndigo = Color(0xFF6366F1)
    val AccentCyan = Color(0xFF22D3EE)
    val AccentViolet = Color(0xFFA855F7)
    val StatusGreen = Color(0xFF10B981)
    val StatusGold = Color(0xFFF59E0B)
    val StatusRed = Color(0xFFF43F5E)

    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val HeroPrimaryGradient = Brush.horizontalGradient(listOf(AccentIndigo, AccentCyan))
    val GoldTrainerGradient = Brush.horizontalGradient(listOf(Color(0xFFD97706), Color(0xFFF59E0B)))
    val EmeraldReadyGradient = Brush.horizontalGradient(listOf(Color(0xFF059669), Color(0xFF10B981)))
    val DangerGradient = Brush.horizontalGradient(listOf(Color(0xFFBE123C), Color(0xFFF43F5E)))
    val CardSurfaceGradient = Brush.verticalGradient(listOf(Color(0xFF161D2E), Color(0xFF0D111C)))
    val SpecularBorderBrush = Brush.verticalGradient(listOf(SpecularTopRim, Color(0x0DFFFFFF)))

    val AmoledBlack = ObsidianVoid
    val SurfaceLow = ObsidianCard
    val SurfaceMid = ObsidianElevated
    val SurfaceHigh = ObsidianInteractive
    val HairlineBorder = GlassBorderSubtle
    val HairlineStrong = GlassBorderStrong
    val AccentBlue = AccentIndigo
    val VoidCanvas = ObsidianVoid
    val DeepGlass = ObsidianCard
    val GlassCard = ObsidianCard
    val GlassElevated = ObsidianElevated
    val RimSubtle = GlassBorderSubtle
    val PlasmaCyan = AccentCyan
    val HyperViolet = AccentViolet
    val NeonMint = StatusGreen
    val CheatGold = StatusGold
    val CheatAmber = Color(0xFFD97706)
    val CrimsonRose = StatusRed
    val ElectricBlue = AccentIndigo
    val ObsidianBg = ObsidianVoid
    val ObsidianSurface = ObsidianCard
    val CyanAccent = AccentCyan
    val IndigoAccent = AccentIndigo
    val EmeraldAccent = StatusGreen
    val RoseError = StatusRed
    val AmberWarn = StatusGold
    val SlateText = TextSecondary
}

private val WinPlayObsidianScheme = darkColorScheme(
    primary = WinPlayColors.AccentIndigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E224A),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = WinPlayColors.AccentCyan,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF112C3A),
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = WinPlayColors.StatusGreen,
    onTertiary = Color.Black,
    background = WinPlayColors.ObsidianVoid,
    onBackground = WinPlayColors.TextPrimary,
    surface = WinPlayColors.ObsidianCard,
    onSurface = WinPlayColors.TextPrimary,
    surfaceVariant = WinPlayColors.ObsidianElevated,
    onSurfaceVariant = WinPlayColors.TextSecondary,
    outline = WinPlayColors.GlassBorderSubtle,
    error = WinPlayColors.StatusRed,
    onError = Color.White
)

private val WinPlayLightScheme = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    tertiary = Color(0xFF059669),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFE11D48)
)

private val WinPlayTypography = Typography(
    headlineLarge = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    bodyMedium = TextStyle(fontSize = 12.5.sp, lineHeight = 18.sp),
    bodySmall = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp),
    labelMedium = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
)

@Composable
fun WinPlayTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> WinPlayObsidianScheme
        else -> WinPlayLightScheme
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = WinPlayTypography,
        content = content
    )
}

fun formatPlayTime(ms: Long): String {
    val mins = ms / 60_000L
    val hrs = mins / 60L
    val remMins = mins % 60L
    return when {
        hrs > 0 -> "${hrs}h ${remMins}m"
        mins > 0 -> "${mins}m"
        else -> "New"
    }
}

fun formatByteSize(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

fun formatSpeed(bytesPerSec: Long): String =
    if (bytesPerSec <= 0L) "0 KB/s" else "${formatByteSize(bytesPerSec)}/s"

fun formatTimestamp(ms: Long): String =
    SimpleDateFormat("MMM d • HH:mm", Locale.US).format(Date(ms))
