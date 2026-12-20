package com.winplay.core.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WinPlayColors {
    val ObsidianBg = Color(0xFF07090F)
    val ObsidianSurface = Color(0xFF0F1422)
    val ObsidianCard = Color(0xFF151C2F)
    val CyanAccent = Color(0xFF22D3EE)
    val IndigoAccent = Color(0xFF6366F1)
    val EmeraldAccent = Color(0xFF10F5A0)
    val RoseError = Color(0xFFFF4D6D)
    val AmberWarn = Color(0xFFF59E0B)
    val SlateText = Color(0xFF94A3B8)
}

private val WinPlayDarkScheme = darkColorScheme(
    primary = WinPlayColors.CyanAccent,
    onPrimary = Color(0xFF04141A),
    primaryContainer = Color(0xFF0E3A47),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = WinPlayColors.IndigoAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF242859),
    onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = WinPlayColors.EmeraldAccent,
    onTertiary = Color(0xFF042216),
    background = WinPlayColors.ObsidianBg,
    onBackground = Color(0xFFF1F5F9),
    surface = WinPlayColors.ObsidianSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = WinPlayColors.ObsidianCard,
    onSurfaceVariant = WinPlayColors.SlateText,
    outline = Color(0xFF28354D),
    error = WinPlayColors.RoseError,
    onError = Color.White
)

private val WinPlayLightScheme = lightColorScheme(
    primary = Color(0xFF0891B2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = Color(0xFF083344),
    secondary = Color(0xFF4F46E5),
    onSecondary = Color.White,
    tertiary = Color(0xFF059669),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEEF2F7),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626)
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
        content = content
    )
}

fun formatPlayTime(ms: Long): String {
    if (ms < 60_000L) return if (ms <= 0L) "Never played" else "< 1m"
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
        kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
        else -> "$bytes B"
    }
}

fun formatTimestamp(ms: Long): String {
    if (ms <= 0L) return ""
    return SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(ms))
}
