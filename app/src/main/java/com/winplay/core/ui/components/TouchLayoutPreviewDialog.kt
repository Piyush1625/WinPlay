package com.winplay.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.sdk.WinPlayTouchLayout

/**
 * Full-screen interactive Pure AMOLED Touch Button Customizer Dialog.
 * Allows adjusting button positions, sizes, opacity, visibility, presets, and adding custom keys
 * directly from Game Details or Settings without launching a game first.
 */
@Composable
fun TouchLayoutPreviewDialog(
    initialLayout: WinPlayTouchLayout,
    onDismiss: () -> Unit,
    onSave: (WinPlayTouchLayout) -> Unit
) {
    var draft by remember(initialLayout) { mutableStateOf(initialLayout) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WinPlayColors.AmoledBlack)
        ) {
            // Subtle simulated game frame center marker
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Text("Game Screen Preview Area", color = WinPlayColors.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(2.dp))
                Text("Drag controls freely • Tap any button to resize or hide", color = WinPlayColors.TextMuted, fontSize = 10.5.sp)
            }

            VirtualTouchOverlay(
                layout = draft,
                isEditing = true,
                hasPhysicalController = false,
                onVirtualKey = { _, _, _ -> },
                onLayoutChanged = { draft = it },
                onFinishEditing = { onSave(draft) }
            )
        }
    }
}
