package com.winplay.core.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.winplay.core.audit.AuditFixAction
import com.winplay.core.audit.AuditReport
import com.winplay.core.audit.AuditSeverity
import com.winplay.core.ui.theme.WinPlayColors

/**
 * Obsidian Glass Console Bug Audit Results Modal.
 * Displays health score, categorized Bug / Warning / Pass cards, 1-tap auto-fix buttons,
 * and 1-tap full diagnostic report copy.
 */
@Composable
fun BugAuditDialog(
    report: AuditReport,
    isRunning: Boolean,
    onReRun: () -> Unit,
    onDismiss: () -> Unit,
    onFixAction: (AuditFixAction) -> Unit,
    onCopiedReport: () -> Unit
) {
    val ctx = LocalContext.current
    val scoreColor = when {
        report.scorePercent >= 85 -> WinPlayColors.StatusGreen
        report.scorePercent >= 60 -> WinPlayColors.StatusGold
        else -> WinPlayColors.StatusRed
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(16.dp))
                .background(WinPlayColors.ObsidianBase)
                .border(1.dp, WinPlayColors.HairlineStrong, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.BugReport, contentDescription = null, tint = scoreColor, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("System & Game Bug Audit", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${report.bugCount} bug(s) • ${report.warningCount} warning(s) • ${report.passCount} passed",
                            color = WinPlayColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Row {
                    IconButton(onClick = onReRun, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Re-run", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = WinPlayColors.TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Health Score Bar
            WinPlayGlassCard(cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Health Score", color = WinPlayColors.TextSecondary, fontSize = 11.5.sp)
                        Text("${report.scorePercent}%", color = scoreColor, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    WinPlayAnimatedProgressBar(
                        progress = if (isRunning) 0.4f else report.scorePercent / 100f,
                        accent = scoreColor
                    )
                }
            }

            // Findings List
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)
            ) {
                items(report.findings, key = { it.id }) { item ->
                    val (tint, icon) = when (item.severity) {
                        AuditSeverity.BUG -> WinPlayColors.StatusRed to Icons.Rounded.ErrorOutline
                        AuditSeverity.WARNING -> WinPlayColors.StatusGold to Icons.Rounded.WarningAmber
                        AuditSeverity.PASS -> WinPlayColors.StatusGreen to Icons.Rounded.CheckCircle
                    }
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(WinPlayColors.SurfaceLow)
                            .border(1.dp, if (item.severity == AuditSeverity.BUG) tint.copy(alpha = 0.45f) else WinPlayColors.HairlineBorder, RoundedCornerShape(12.dp))
                            .padding(11.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(tint.copy(alpha = 0.14f))
                        ) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(item.category.uppercase(), color = tint, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                Text("•", color = WinPlayColors.TextMuted, fontSize = 10.sp)
                                Text(item.title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(item.details, color = WinPlayColors.TextSecondary, fontSize = 11.sp, lineHeight = 15.sp)
                            if (item.fixAction != AuditFixAction.NONE && item.fixLabel.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                WinPlayPlasmaButton(
                                    text = item.fixLabel,
                                    onClick = { onFixAction(item.fixAction) },
                                    style = if (item.severity == AuditSeverity.BUG) PlasmaButtonStyle.PRIMARY else PlasmaButtonStyle.GHOST,
                                    compact = true
                                )
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                WinPlayPlasmaButton(
                    text = "Copy Audit Report",
                    onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("WinPlay Bug Audit", report.toPlainTextReport()))
                        onCopiedReport()
                    },
                    icon = Icons.Rounded.ContentCopy,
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
