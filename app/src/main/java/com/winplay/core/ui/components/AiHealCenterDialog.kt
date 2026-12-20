package com.winplay.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.winplay.core.audit.AiDiagnosis
import com.winplay.core.audit.AiHealthSnapshot
import com.winplay.core.audit.AiRepairAction
import com.winplay.core.audit.AiSeverity
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.formatByteSize

/**
 * Pure Black AMOLED Advanced AI Heal Center ("WinPlay AI Doctor" — v3.1).
 *
 * Displays:
 * - Animated circular Health Gauge (0–100%) + live status pill.
 * - Real-time crash & environment signature diagnoses with confidence % & 1-tap "Apply AI Fix".
 * - 1-tap "Deep AI Auto-Heal All" optimizer (covers, packs, progressive streaming, FPS pacer, mods, saves).
 * - Live AI Self-Heal Intervention Timeline + Full Bug Audit & Diagnostic ZIP export links.
 */
@Composable
fun AiHealCenterDialog(
    snapshot: AiHealthSnapshot,
    isHealing: Boolean,
    onDeepAutoHealAll: () -> Unit,
    onApplyDiagnosisFix: (AiDiagnosis) -> Unit,
    onRefreshScan: () -> Unit,
    onOpenFullAudit: () -> Unit,
    onExportDiagnosticZip: () -> Unit,
    onDismiss: () -> Unit
) {
    val scoreColor = when {
        snapshot.healthScore >= 90 -> WinPlayColors.StatusGreen
        snapshot.healthScore >= 70 -> WinPlayColors.StatusGold
        else -> WinPlayColors.StatusRed
    }
    val animatedArc by animateFloatAsState(
        targetValue = (snapshot.healthScore / 100f).coerceIn(0.05f, 1f),
        animationSpec = tween(550),
        label = "ai_health_arc"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(20.dp))
                .background(WinPlayColors.AmoledBlack)
                .border(1.dp, WinPlayColors.HairlineStrong, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(scoreColor.copy(alpha = 0.14f))
                            .border(1.dp, scoreColor.copy(alpha = 0.40f), RoundedCornerShape(10.dp))
                    ) {
                        Icon(WinPlayIcons.AiShield, contentDescription = null, tint = scoreColor, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text("WinPlay AI Heal Center", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Autonomous Crash Doctor • ${snapshot.gamesScanned} title(s) scanned",
                            color = WinPlayColors.TextSecondary,
                            fontSize = 10.5.sp
                        )
                    }
                }
                Row {
                    IconButton(onClick = onRefreshScan, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = Color.White, modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = WinPlayColors.TextSecondary, modifier = Modifier.size(17.dp))
                    }
                }
            }

            // Health Gauge + Live Counters Card
            WinPlayGlassCard(accentColor = scoreColor, cornerRadius = 15.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(13.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp)) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = WinPlayColors.HairlineBorder,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = scoreColor,
                                startAngle = -90f,
                                sweepAngle = 360f * animatedArc,
                                useCenter = false,
                                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = "${snapshot.healthScore}%",
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(scoreColor.copy(alpha = 0.16f))
                                    .border(1.dp, scoreColor.copy(alpha = 0.45f), CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(snapshot.statusLabel, color = scoreColor, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "Cache ${formatByteSize(snapshot.cacheBytes)}",
                                color = WinPlayColors.TextMuted,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AiStatMini("Issues", snapshot.diagnoses.size.toString(), if (snapshot.diagnoses.isEmpty()) WinPlayColors.StatusGreen else WinPlayColors.StatusGold)
                            AiStatMini("Auto-Fix", snapshot.autoFixableCount.toString(), WinPlayColors.AccentBlue)
                            AiStatMini("Healed", snapshot.recentEvents.size.toString(), WinPlayColors.StatusGreen)
                        }
                    }
                }
            }

            // Primary Deep AI Auto-Heal CTA
            WinPlayPlasmaButton(
                text = if (isHealing) "Running Deep AI Auto-Heal..." else "Deep AI Auto-Heal All",
                onClick = onDeepAutoHealAll,
                icon = WinPlayIcons.AiShield,
                style = PlasmaButtonStyle.EMERALD,
                enabled = !isHealing,
                compact = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Scrollable Diagnoses + Intervention Feed
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)
            ) {
                if (snapshot.diagnoses.isEmpty()) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(WinPlayColors.SurfaceLow)
                                .border(1.dp, WinPlayColors.StatusGreen.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = WinPlayColors.StatusGreen, modifier = Modifier.size(18.dp))
                            Column {
                                Text("All Systems & Engines Healthy", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("Zero crash signatures, missing packs, or memory risks detected.", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                } else {
                    item {
                        Text(
                            text = "AI DIAGNOSES (${snapshot.diagnoses.size})",
                            color = WinPlayColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        )
                    }
                    items(snapshot.diagnoses, key = { it.id }) { diag ->
                        AiDiagnosisCard(diag = diag, onApply = { onApplyDiagnosisFix(diag) })
                    }
                }

                if (snapshot.recentEvents.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "AUTONOMOUS REPAIR TIMELINE (${snapshot.recentEvents.size})",
                            color = WinPlayColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        )
                    }
                    items(snapshot.recentEvents.take(8), key = { it.id }) { ev ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(11.dp))
                                .background(WinPlayColors.SurfaceLow)
                                .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(11.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${ev.category} • ${ev.issueDetected}",
                                color = WinPlayColors.StatusGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "→ ${ev.fixApplied}",
                                color = WinPlayColors.StatusGreen,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                }
            }

            // Footer utility row
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                WinPlayPlasmaButton(
                    text = "Bug Audit",
                    onClick = onOpenFullAudit,
                    icon = Icons.Rounded.BugReport,
                    style = PlasmaButtonStyle.GHOST,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
                WinPlayPlasmaButton(
                    text = "Export ZIP",
                    onClick = onExportDiagnosticZip,
                    icon = WinPlayIcons.ExportBundle,
                    style = PlasmaButtonStyle.GHOST,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
                WinPlayPlasmaButton(
                    text = "Done",
                    onClick = onDismiss,
                    style = PlasmaButtonStyle.PRIMARY,
                    compact = true
                )
            }
        }
    }
}

@Composable
private fun AiStatMini(label: String, value: String, color: Color) {
    Column {
        Text(value, color = color, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(label, color = WinPlayColors.TextMuted, fontSize = 9.5.sp)
    }
}

@Composable
private fun AiDiagnosisCard(diag: AiDiagnosis, onApply: () -> Unit) {
    val accent = when (diag.severity) {
        AiSeverity.CRITICAL -> WinPlayColors.StatusRed
        AiSeverity.HIGH -> WinPlayColors.StatusGold
        AiSeverity.MEDIUM -> WinPlayColors.AccentBlue
        AiSeverity.INFO -> WinPlayColors.StatusGreen
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(WinPlayColors.SurfaceLow)
            .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(13.dp))
            .padding(11.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(accent))
                Text(
                    text = diag.title,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = "${diag.confidencePercent}% MATCH",
                color = accent,
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }

        if (!diag.sourceGameTitle.isNullOrBlank()) {
            Text(
                text = "Title: ${diag.sourceGameTitle}",
                color = WinPlayColors.TextMuted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        Text(diag.rootCause, color = WinPlayColors.TextSecondary, fontSize = 11.sp, lineHeight = 14.5.sp)
        Text("AI Fix: ${diag.recommendedFix}", color = WinPlayColors.StatusGreen, fontSize = 10.5.sp, lineHeight = 14.sp)

        if (diag.action != AiRepairAction.NONE && diag.actionLabel.isNotBlank()) {
            WinPlayPlasmaButton(
                text = diag.actionLabel,
                onClick = onApply,
                icon = WinPlayIcons.AiShield,
                style = if (diag.severity == AiSeverity.CRITICAL) PlasmaButtonStyle.GOLD else PlasmaButtonStyle.PRIMARY,
                compact = true
            )
        }
    }
}
