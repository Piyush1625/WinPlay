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
    val opacity: Float = 0.55f,
    val hapticFeedback: Boolean = true,
    val autoHideOnGamepad: Boolean = true,
    val snapToGrid: Boolean = true,
    val twoFingerSwipeLeftAction: String = "F5",
    val twoFingerSwipeRightAction: String = "Escape",
    val controls: List<TouchControlSpec> = defaultControls()
) {
    companion object {
        fun defaultControls(): List<TouchControlSpec> = listOf(
            TouchControlSpec("dpad", "D-PAD", 0.13f, 0.72f, 1.0f, "DPAD", 0, isDpad = true),
            TouchControlSpec("btn_a", "A / OK", 0.88f, 0.76f, 0.96f, "z", 90),
            TouchControlSpec("btn_b", "B / ESC", 0.78f, 0.84f, 0.92f, "x", 88),
            TouchControlSpec("btn_x", "SHIFT", 0.78f, 0.64f, 0.85f, "Shift", 16),
            TouchControlSpec("btn_y", "MENU", 0.88f, 0.56f, 0.85f, "Escape", 27),
            TouchControlSpec("btn_qsave", "SAVE", 0.50f, 0.90f, 0.78f, "F6", 117, isMacro = true),
            TouchControlSpec("btn_skip", "CTRL", 0.62f, 0.90f, 0.78f, "Control", 17, isMacro = true)
        )

        fun visualNovelMinimal(): WinPlayTouchLayout = WinPlayTouchLayout(
            enabled = true,
            opacity = 0.45f,
            controls = listOf(
                TouchControlSpec("btn_a", "NEXT", 0.90f, 0.82f, 0.90f, "Enter", 13),
                TouchControlSpec("btn_y", "MENU", 0.90f, 0.64f, 0.82f, "Escape", 27),
                TouchControlSpec("btn_skip", "SKIP", 0.78f, 0.84f, 0.80f, "Control", 17, isMacro = true),
                TouchControlSpec("btn_qsave", "SAVE", 0.10f, 0.84f, 0.80f, "F6", 117, isMacro = true),
                TouchControlSpec("btn_hide", "HIDE", 0.22f, 0.84f, 0.78f, "h", 72, isMacro = true)
            )
        )

        fun compactThumb(): WinPlayTouchLayout = WinPlayTouchLayout(
            enabled = true,
            opacity = 0.50f,
            controls = listOf(
                TouchControlSpec("dpad", "D-PAD", 0.12f, 0.76f, 0.84f, "DPAD", 0, isDpad = true),
                TouchControlSpec("btn_a", "OK", 0.89f, 0.78f, 0.82f, "z", 90),
                TouchControlSpec("btn_b", "BACK", 0.79f, 0.84f, 0.78f, "x", 88),
                TouchControlSpec("btn_y", "MENU", 0.89f, 0.61f, 0.75f, "Escape", 27)
            )
        )

        fun hiddenTouchOnly(): WinPlayTouchLayout = WinPlayTouchLayout(
            enabled = false,
            opacity = 0.45f,
            controls = defaultControls()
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
 * Per-Game Performance, Streaming, Graphics & Self-Healing Overrides (WinPlay v3.0).
 */
@Serializable
data class WinPlayPerformanceProfile(
    val orientationMode: String = "LANDSCAPE", // LANDSCAPE, PORTRAIT, AUTO
    val rendererBackend: String = "WEBGL_AUTO", // WEBGL_AUTO, CANVAS_2D, SOFTWARE
    val targetFpsCap: Int = 60,                 // 0 = uncapped, 30 = battery saver, 60 = paced, 120
    val audioLatencyMode: String = "BALANCED",  // LOW, BALANCED, COMPAT
    val showFpsHud: Boolean = true,
    val showExtendedTelemetry: Boolean = false, // FPS + RAM MB + Temp °C pill
    val resolutionScale: Float = 1.0f,          // 0.5f..1.0f GPU render resolution multiplier
    val batterySaverMode: Boolean = false,      // 30 FPS cap + AMOLED night dim overlay
    val renpyProgressiveStreaming: Boolean = true, // Stream large media/RPA on-demand for ~2s instant boot
    val enableWasmDiskCache: Boolean = true,    // Cache immutable WASM runtime binaries
    val videoFallbackShim: Boolean = true,      // Graceful skip/fallback for unsupported PC video codecs
    val selfHealEnabled: Boolean = true,        // Autonomous error/OOM/404/120Hz self-healing
    val enableCoopCoep: Boolean = true,
    val enableCaseInsensitiveVfs: Boolean = true,
    val enableNwJsPolyfill: Boolean = true,
    val customUserAgent: String = ""
)

/**
 * Per-Game Universal Cheat Engine, Memory Scanner & Stealth Trainer Settings (WinPlay v3.0).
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
    val infiniteMpTp: Boolean = false,
    val xpMultiplier: Float = 1.0f,             // 1f, 2f, 5f, 10f
    val freeShopping: Boolean = false,          // Zero-cost shops / prevent currency decrease
    val alwaysCritMaxStats: Boolean = false,    // 100% Crit & boosted ATK/DEF/AGI
    val oneHitKill: Boolean = false,
    val noEncounters: Boolean = false,
    val walkThroughWalls: Boolean = false,
    val instantEscapeBattle: Boolean = false,   // 100% escape / instant battle exit
    val speedMultiplier: Float = 1.0f,
    val renpyDevConsole: Boolean = false,
    val renpyForceSkip: Boolean = false,
    val renpyUnlockGallery: Boolean = false,    // Unlock CG gallery & persistent flags
    val renpyForceRollback: Boolean = false,    // Force-enable dialogue rollback everywhere
    val autoBackupBeforeInject: Boolean = true, // Snapshot saves before destructive cheats
    /** Freeze-locked variables (variableName -> locked numeric/string value). */
    val pinnedFreezeVars: Map<String, String> = emptyMap(),
    /** Stealth in-game corner trigger opacity (0.05..0.85) — kept nearly invisible by default. */
    val stealthCornerOpacity: Float = 0.16f,
    /** Corner placement: TOP_RIGHT, BOTTOM_RIGHT, BOTTOM_LEFT (never overlaps Top-Left Menu!). */
    val stealthCornerPosition: String = "TOP_RIGHT",
    /** Optional 3-finger tap anywhere in-game to open Cheats with 0% visible HUD button! */
    val stealthThreeFingerGesture: Boolean = true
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
