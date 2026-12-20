package com.winplay.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.winplay.core.ui.theme.WinPlayColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.winplay.core.runtime.GamepadEventProcessor
import com.winplay.sdk.WinPlayGamepadProfile
import kotlin.math.roundToInt

/**
 * Interactive Physical Bluetooth / USB Controller Remapper Dialog.
 * Supports press-to-bind for any Xbox, PlayStation, Switch Pro, or generic HID gamepad button,
 * plus analog stick deadzone & left-stick-to-arrow-keys configuration.
 */
@Composable
fun GamepadMapperDialog(
    initialProfile: WinPlayGamepadProfile,
    onDismiss: () -> Unit,
    onSave: (WinPlayGamepadProfile) -> Unit
) {
    var profile by remember(initialProfile) { mutableStateOf(initialProfile) }
    var listeningDomKey by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.onPreviewKeyEvent { keyEvent ->
            val targetDom = listeningDomKey ?: return@onPreviewKeyEvent false
            if (keyEvent.type == KeyEventType.KeyDown) {
                val nativeCode = keyEvent.nativeKeyEvent.keyCode
                if (nativeCode > 0) {
                    val label = GamepadEventProcessor.keyCodeDisplayName(nativeCode)
                    profile = profile.copy(
                        bindings = profile.bindings.map { b ->
                            if (b.domKey == targetDom) b.copy(androidKeyCode = nativeCode, label = label) else b
                        }
                    )
                    listeningDomKey = null
                    return@onPreviewKeyEvent true
                }
            }
            false
        },
        title = {
            Text(
                text = "Physical Gamepad Mapper",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (listeningDomKey != null) {
                        "Press any button on your connected controller to bind to '$listeningDomKey'..."
                    } else {
                        "Tap a binding chip to rebind with your Bluetooth/USB controller."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (listeningDomKey != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Left Analog → Arrow Keys", style = MaterialTheme.typography.bodyMedium)
                    WinPlayToggle(
                        checked = profile.mapLeftStickToArrows,
                        onCheckedChange = { profile = profile.copy(mapLeftStickToArrows = it) },
                        activeColor = WinPlayColors.PlasmaCyan
                    )
                }

                Text(
                    text = "Analog Deadzone: ${(profile.analogDeadzone * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = profile.analogDeadzone,
                    onValueChange = { profile = profile.copy(analogDeadzone = it) },
                    valueRange = 0.10f..0.60f
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(profile.bindings, key = { "${it.domKey}_${it.legacyKeyCode}" }) { binding ->
                        val isListening = listeningDomKey == binding.domKey
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Text(
                                    text = "Game Key: ${binding.domKey}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "keyCode ${binding.legacyKeyCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            WinPlayFilterPill(
                                label = if (isListening) "Listening..." else binding.label,
                                selected = isListening,
                                onClick = {
                                    listeningDomKey = if (isListening) null else binding.domKey
                                },
                                accentColor = if (isListening) WinPlayColors.CheatGold else WinPlayColors.PlasmaCyan
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    profile = WinPlayGamepadProfile.defaultRpgMaker()
                    listeningDomKey = null
                }) {
                    Text("Reset")
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(profile) }) {
                Text("Save Profile")
            }
        }
    )
}
