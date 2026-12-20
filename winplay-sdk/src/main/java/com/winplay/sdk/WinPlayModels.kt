package com.winplay.sdk

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val WinPlayJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = false
}

/**
 * Strongly typed launch request passed from WinPlay Core to an external Engine Plugin APK.
 */
@Serializable
data class WinPlayLaunchRequest(
    val gameTitle: String,
    val gameDirUri: String,
    val gameDirPath: String,
    val saveDirUri: String,
    val saveDirPath: String,
    val engineVersion: String,
    val modPaths: List<String> = emptyList(),
    val gamepadProfile: WinPlayGamepadProfile = WinPlayGamepadProfile.defaultRpgMaker(),
    val touchLayout: WinPlayTouchLayout = WinPlayTouchLayout.defaultLayout(),
    val perfProfile: WinPlayPerformanceProfile = WinPlayPerformanceProfile(),
    val cheatProfile: WinPlayCheatProfile = WinPlayCheatProfile(),
    val debugMode: Boolean = false
)

/**
 * Result returned by an external Engine Plugin APK when a game session finishes or crashes.
 */
@Serializable
data class WinPlayLaunchResult(
    val cleanExit: Boolean,
    val crashLogPath: String? = null,
    val crashSummary: String? = null,
    val playDurationMs: Long = 0L
)

/**
 * Single draggable virtual touch button or macro key in the overlay editor.
 */
@Serializable
data class TouchControlSpec(
    val id: String,
    val label: String,
    /** Normalized screen position 0.0..1.0 (resolution & orientation adaptive). */
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1.0f,
    /** DOM key name (e.g. "Enter", "Escape", "Shift", "z", "x", "F5"). */
    val domKey: String,
    /** Legacy DOM keyCode for RPG Maker MV/MZ Input._onKeyDown compatibility. */
    val legacyKeyCode: Int,
    val visible: Boolean = true,
    val isDpad: Boolean = false,
    val isMacro: Boolean = false
)

@Serializable
data class WinPlayTouchLayout(
    val enabled: Boolean = true,
    val opacity: Float = 0.62f,
    val hapticFeedback: Boolean = true,
    val autoHideOnGamepad: Boolean = true,
    val twoFingerSwipeLeftAction: String = "F5",   // Quick-skip / Reload
    val twoFingerSwipeRightAction: String = "Escape", // Menu / Cancel
    val controls: List<TouchControlSpec> = defaultControls()
) {
    companion object {
        fun defaultControls(): List<TouchControlSpec> = listOf(
            TouchControlSpec(
                id = "dpad",
                label = "D-PAD",
                xFraction = 0.13f,
                yFraction = 0.72f,
                scale = 1.05f,
                domKey = "DPAD",
                legacyKeyCode = 0,
                isDpad = true
            ),
            TouchControlSpec(
                id = "btn_a",
                label = "A / OK",
                xFraction = 0.88f,
                yFraction = 0.76f,
                scale = 1.0f,
                domKey = "z",
                legacyKeyCode = 90
            ),
            TouchControlSpec(
                id = "btn_b",
                label = "B / ESC",
                xFraction = 0.78f,
                yFraction = 0.84f,
                scale = 0.96f,
                domKey = "x",
                legacyKeyCode = 88
            ),
            TouchControlSpec(
                id = "btn_x",
                label = "SHIFT",
                xFraction = 0.78f,
                yFraction = 0.64f,
                scale = 0.88f,
                domKey = "Shift",
                legacyKeyCode = 16
            ),
            TouchControlSpec(
                id = "btn_y",
                label = "MENU",
                xFraction = 0.88f,
                yFraction = 0.56f,
                scale = 0.88f,
                domKey = "Escape",
                legacyKeyCode = 27
            ),
            TouchControlSpec(
                id = "btn_qsave",
                label = "SAVE",
                xFraction = 0.50f,
                yFraction = 0.90f,
                scale = 0.80f,
                domKey = "F6",
                legacyKeyCode = 117,
                isMacro = true
            ),
            TouchControlSpec(
                id = "btn_skip",
                label = "CTRL",
                xFraction = 0.62f,
                yFraction = 0.90f,
                scale = 0.80f,
                domKey = "Control",
                legacyKeyCode = 17,
                isMacro = true
            )
        )

        fun defaultLayout(): WinPlayTouchLayout = WinPlayTouchLayout()
    }
}

/**
 * Physical Bluetooth / USB Gamepad (Xbox, PlayStation, Switch Pro, generic HID) button remapping.
 * Maps Android KeyEvent.KEYCODE_* integer -> DOM key binding.
 */
@Serializable
data class KeyBinding(
    val androidKeyCode: Int,
    val label: String,
    val domKey: String,
    val legacyKeyCode: Int
)

@Serializable
data class WinPlayGamepadProfile(
    val profileName: String = "Default RPG / VN",
    val analogDeadzone: Float = 0.25f,
    val mapLeftStickToArrows: Boolean = true,
    val bindings: List<KeyBinding> = defaultBindings()
) {
    companion object {
        // Uses literal Android KeyEvent constants so pure JVM unit tests need zero Android stubs.
        fun defaultBindings(): List<KeyBinding> = listOf(
            KeyBinding(96, "A / Cross", "z", 90),           // KEYCODE_BUTTON_A
            KeyBinding(97, "B / Circle", "x", 88),          // KEYCODE_BUTTON_B
            KeyBinding(99, "X / Square", "Shift", 16),      // KEYCODE_BUTTON_X
            KeyBinding(100, "Y / Triangle", "Escape", 27),  // KEYCODE_BUTTON_Y
            KeyBinding(102, "L1 / LB", "PageUp", 33),       // KEYCODE_BUTTON_L1
            KeyBinding(103, "R1 / RB", "PageDown", 34),     // KEYCODE_BUTTON_R1
            KeyBinding(108, "Start / Options", "Enter", 13),// KEYCODE_BUTTON_START
            KeyBinding(109, "Select / Share", "Control", 17),// KEYCODE_BUTTON_SELECT
            KeyBinding(19, "D-Pad Up", "ArrowUp", 38),      // KEYCODE_DPAD_UP
            KeyBinding(20, "D-Pad Down", "ArrowDown", 40),  // KEYCODE_DPAD_DOWN
            KeyBinding(21, "D-Pad Left", "ArrowLeft", 37),  // KEYCODE_DPAD_LEFT
            KeyBinding(22, "D-Pad Right", "ArrowRight", 39) // KEYCODE_DPAD_RIGHT
        )

        fun defaultRpgMaker(): WinPlayGamepadProfile = WinPlayGamepadProfile()
    }
}

/**
 * Per-Game Performance & Compatibility Overrides (Phase 5).
 */
@Serializable
data class WinPlayPerformanceProfile(
    val orientationMode: String = "LANDSCAPE", // LANDSCAPE, PORTRAIT, AUTO
    val rendererBackend: String = "WEBGL_AUTO", // WEBGL_AUTO, CANVAS_2D, SOFTWARE
    val targetFpsCap: Int = 60,                 // 0 = uncapped, 30, 60, 120
    val audioLatencyMode: String = "BALANCED",  // LOW, BALANCED, COMPAT
    val showFpsHud: Boolean = true,
    val enableCoopCoep: Boolean = true,
    val enableCaseInsensitiveVfs: Boolean = true,
    val enableNwJsPolyfill: Boolean = true,
    val customUserAgent: String = ""
)

/**
 * Per-Game Universal Cheat Engine & Trainer Settings.
 * Enforced live inside WinPlay's built-in Web / RPG Maker / Ren'Py runtimes
 * and forwarded to compatible external Engine Plugin APKs.
 */
@Serializable
data class WinPlayCheatProfile(
    val masterEnabled: Boolean = false,
    val moneyCheat: Boolean = false,
    val moneyAmount: Long = 999_999L,
    val unlimitedLife: Boolean = false,
    val unlimitedGold: Boolean = false,
    val oneHitKill: Boolean = false,
    val noEncounters: Boolean = false,
    val walkThroughWalls: Boolean = false,
    val speedMultiplier: Float = 1.0f,
    val renpyDevConsole: Boolean = false,
    val renpyForceSkip: Boolean = false
)

/**
 * GitHub-hosted Plugin Hub Manifest schema (`hub/plugins.json`).
 */
@Serializable
data class WinPlayPluginHubManifest(
    val schemaVersion: Int = 1,
    val updatedAt: String = "",
    val plugins: List<WinPlayPluginCatalogEntry> = emptyList()
)

@Serializable
data class WinPlayPluginCatalogEntry(
    val id: String,
    val engineId: String,
    val displayName: String,
    val description: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Int,
    val apiVersion: Int = 1,
    val supportedEngineVersions: List<String> = emptyList(),
    val apkUrl: String,
    val sha256: String,
    val sizeBytes: Long = 0L,
    val runtimeTag: String = "",
    val repositoryUrl: String = "",
    /** "RUNTIME_PACK" (direct in-app ZIP engine extraction) or "APK_PLUGIN" (direct in-app APK download + install). */
    val packageType: String = "APK_PLUGIN"
)
