package com.winplay.sdk

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val WinPlayJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = false
}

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

@Serializable
data class WinPlayLaunchResult(
    val cleanExit: Boolean,
    val crashLogPath: String? = null,
    val crashSummary: String? = null,
    val playDurationMs: Long = 0L
)

@Serializable
data class TouchControlSpec(
    val id: String,
    val label: String,
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1.0f,
    val domKey: String,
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
        fun defaultBindings(): List<KeyBinding> = listOf(
            KeyBinding(96, "A / Cross", "z", 90),
            KeyBinding(97, "B / Circle", "x", 88),
            KeyBinding(99, "X / Square", "Shift", 16),
            KeyBinding(100, "Y / Triangle", "Escape", 27),
            KeyBinding(102, "L1 / LB", "PageUp", 33),
            KeyBinding(103, "R1 / RB", "PageDown", 34),
            KeyBinding(108, "Start / Options", "Enter", 13),
            KeyBinding(109, "Select / Share", "Control", 17),
            KeyBinding(19, "D-Pad Up", "ArrowUp", 38),
            KeyBinding(20, "D-Pad Down", "ArrowDown", 40),
            KeyBinding(21, "D-Pad Left", "ArrowLeft", 37),
            KeyBinding(22, "D-Pad Right", "ArrowRight", 39)
        )

        fun defaultRpgMaker(): WinPlayGamepadProfile = WinPlayGamepadProfile()
    }
}

@Serializable
data class WinPlayPerformanceProfile(
    val orientationMode: String = "LANDSCAPE",
    val rendererBackend: String = "WEBGL_AUTO",
    val targetFpsCap: Int = 60,
    val audioLatencyMode: String = "BALANCED",
    val showFpsHud: Boolean = true,
    val showExtendedTelemetry: Boolean = false,
    val resolutionScale: Float = 1.0f,
    val batterySaverMode: Boolean = false,
    val renpyProgressiveStreaming: Boolean = true,
    val bundleGameRenPyRuntime: Boolean = false,
    val enableWasmDiskCache: Boolean = true,
    val videoFallbackShim: Boolean = true,
    val enableAssetExtensionFallback: Boolean = false,
    val enableCoopCoep: Boolean = true,
    val enableCaseInsensitiveVfs: Boolean = true,
    val enableNwJsPolyfill: Boolean = true,
    val customUserAgent: String = ""
)

@Serializable
data class WinPlayCheatProfile(
    val masterEnabled: Boolean = false,
    val moneyCheat: Boolean = false,
    val moneyAmount: Long = 999_999L,
    val unlimitedLife: Boolean = false,
    val unlimitedGold: Boolean = false,
    val infiniteMpTp: Boolean = false,
    val xpMultiplier: Float = 1.0f,
    val freeShopping: Boolean = false,
    val alwaysCritMaxStats: Boolean = false,
    val oneHitKill: Boolean = false,
    val noEncounters: Boolean = false,
    val walkThroughWalls: Boolean = false,
    val instantEscapeBattle: Boolean = false,
    val speedMultiplier: Float = 1.0f,
    val renpyDevConsole: Boolean = false,
    val renpyForceSkip: Boolean = false,
    val renpyUnlockGallery: Boolean = false,
    val renpyForceRollback: Boolean = false,
    val autoBackupBeforeInject: Boolean = true,
    val pinnedFreezeVars: Map<String, String> = emptyMap(),
    val stealthCornerOpacity: Float = 0.16f,
    val stealthCornerPosition: String = "TOP_RIGHT",
    val stealthThreeFingerGesture: Boolean = true
)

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
    val packageType: String = "APK_PLUGIN"
)
