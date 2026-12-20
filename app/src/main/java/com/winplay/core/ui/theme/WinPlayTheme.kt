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

/**
 * WinPlay v5.0 — True Pure AMOLED Theme System & Engine-Coded Hardware Palette.
 *
 * Complete pixel-off `#000000` OLED black canvas with razor-sharp `#1F1F28` hairline borders,
 * `#333342` active focus rims, and hardware-coded accent tokens per engine family.
 */
object WinPlayColors {
    // ---- Step 3.1: True Pure AMOLED Surface, Border & Typography Tokens ----
    val AmoledVoid = Color(0xFF000000)
    val AmoledSurfaceLow = Color(0xFF070709)
    val AmoledSurfaceMid = Color(0xFF0F0F13)
    val AmoledSurfaceHigh = Color(0xFF18181F)
    val AmoledHairline = Color(0xFF1F1F28)
    val AmoledHairlineActive = Color(0xFF333342)

    val SignalWhite = Color(0xFFFFFFFF)
    val TextPrimary = Color(0xFFF4F4F6)
    val TextSecondary = Color(0xFF8E8E9E)
    val TextMuted = Color(0xFF525260)

    // ---- Step 3.2: Engine-Coded Hardware Accent Palette ----
    val PrimarySky = Color(0xFF38BDF8)
    val AccentIndigo = Color(0xFF6366F1)
    val RenPyViolet = Color(0xFFA78BFA)
    val RpgmCyan = Color(0xFF22D3EE)
    val RgssAmber = Color(0xFFF59E0B)
    val GodotCobalt = Color(0xFF60A5FA)
    val WindowsCrimson = Color(0xFFFB7185)
    val VerifiedEmerald = Color(0xFF10B981)

    val AccentWhite = SignalWhite
    val AccentCyan = RpgmCyan
    val AccentViolet = RenPyViolet
    val StatusGreen = VerifiedEmerald
    val StatusGold = RgssAmber
    val StatusRed = WindowsCrimson

    val HeroPrimaryGradient = Brush.horizontalGradient(listOf(PrimarySky, AccentIndigo))
    val GoldTrainerGradient = Brush.horizontalGradient(listOf(Color(0xFFD97706), RgssAmber))
    val EmeraldReadyGradient = Brush.horizontalGradient(listOf(Color(0xFF059669), VerifiedEmerald))
    val DangerGradient = Brush.horizontalGradient(listOf(Color(0xFFE11D48), WindowsCrimson))
    val CardSurfaceGradient = Brush.verticalGradient(listOf(AmoledSurfaceLow, AmoledVoid))
    val SpecularBorderBrush = Brush.verticalGradient(listOf(AmoledHairlineActive, AmoledHairline))

    // ---- Compatibility Aliases (Mapped strictly to Pure AMOLED tokens) ----
    val AmoledBlack = AmoledVoid
    val ObsidianVoid = AmoledVoid
    val ObsidianBase = AmoledSurfaceLow
    val ObsidianCard = AmoledSurfaceLow
    val ObsidianElevated = AmoledSurfaceMid
    val ObsidianInteractive = AmoledSurfaceHigh
    val GlassBorderSubtle = AmoledHairline
    val GlassBorderStrong = AmoledHairlineActive
    val SpecularTopRim = AmoledHairlineActive
    val SurfaceLow = AmoledSurfaceLow
    val SurfaceMid = AmoledSurfaceMid
    val SurfaceHigh = AmoledSurfaceHigh
    val HairlineBorder = AmoledHairline
    val HairlineStrong = AmoledHairlineActive
    val AccentBlue = PrimarySky
    val VoidCanvas = AmoledVoid
    val DeepGlass = AmoledSurfaceLow
    val GlassCard = AmoledSurfaceLow
    val GlassElevated = AmoledSurfaceMid
    val RimSubtle = AmoledHairline
    val PlasmaCyan = RpgmCyan
    val HyperViolet = RenPyViolet
    val NeonMint = VerifiedEmerald
    val CheatGold = RgssAmber
    val CheatAmber = Color(0xFFD97706)
    val CrimsonRose = WindowsCrimson
    val ElectricBlue = PrimarySky
    val ObsidianBg = AmoledVoid
    val ObsidianSurface = AmoledSurfaceLow
    val CyanAccent = RpgmCyan
    val IndigoAccent = AccentIndigo
    val EmeraldAccent = VerifiedEmerald
    val RoseError = WindowsCrimson
    val AmberWarn = RgssAmber
    val SlateText = TextSecondary
}

private val WinPlayPureAmoledScheme = darkColorScheme(
    primary = WinPlayColors.PrimarySky,
    onPrimary = Color.Black,
    primaryContainer = WinPlayColors.AmoledSurfaceMid,
    onPrimaryContainer = WinPlayColors.SignalWhite,
    secondary = WinPlayColors.AccentIndigo,
    onSecondary = WinPlayColors.SignalWhite,
    secondaryContainer = WinPlayColors.AmoledSurfaceMid,
    onSecondaryContainer = WinPlayColors.TextPrimary,
    tertiary = WinPlayColors.VerifiedEmerald,
    onTertiary = Color.Black,
    background = WinPlayColors.AmoledVoid,
    onBackground = WinPlayColors.TextPrimary,
    surface = WinPlayColors.AmoledSurfaceLow,
    onSurface = WinPlayColors.TextPrimary,
    surfaceVariant = WinPlayColors.AmoledSurfaceMid,
    onSurfaceVariant = WinPlayColors.TextSecondary,
    outline = WinPlayColors.AmoledHairline,
    error = WinPlayColors.WindowsCrimson,
    onError = Color.Black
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
    headlineLarge = TextStyle(fontSize = 23.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 18.5.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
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
        darkTheme -> WinPlayPureAmoledScheme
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
