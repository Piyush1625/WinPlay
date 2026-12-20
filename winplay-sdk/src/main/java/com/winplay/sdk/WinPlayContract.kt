package com.winplay.sdk

/**
 * Standardized Open Plugin IPC Contract for WinPlay Core Launcher and External Engine APKs.
 *
 * Every external engine plugin APK registers an Activity with [ACTION_LAUNCH_ENGINE] and
 * manifest `<meta-data>` entries for [META_ENGINE_ID], [META_API_VERSION], and optional
 * [META_SUPPORTED_VERSIONS].
 */
object WinPlayContract {
    const val CURRENT_API_VERSION = 1

    // Standardized Intent Action Filters
    const val ACTION_LAUNCH_ENGINE = "com.winplay.action.LAUNCH_ENGINE"
    const val ACTION_BIND_PLUGIN_SERVICE = "com.winplay.action.BIND_PLUGIN_SERVICE"

    // Manifest <meta-data> Keys for PackageManager Plugin Auto-Discovery
    const val META_ENGINE_ID = "com.winplay.plugin.ENGINE_ID"
    const val META_API_VERSION = "com.winplay.plugin.API_VERSION"
    const val META_SUPPORTED_VERSIONS = "com.winplay.plugin.SUPPORTED_VERSIONS"
    const val META_DISPLAY_NAME = "com.winplay.plugin.DISPLAY_NAME"

    // Standard Launch Intent Payload Keys
    const val EXTRA_GAME_DIR_URI = "extra.GAME_DIR_URI"
    const val EXTRA_GAME_DIR_PATH = "extra.GAME_DIR_PATH"
    const val EXTRA_SAVE_DIR_URI = "extra.SAVE_DIR_URI"
    const val EXTRA_SAVE_DIR_PATH = "extra.SAVE_DIR_PATH"
    const val EXTRA_ENGINE_VERSION = "extra.ENGINE_VERSION"
    const val EXTRA_MOD_PATHS = "extra.MOD_PATHS"
    const val EXTRA_GAMEPAD_PROFILE = "extra.GAMEPAD_PROFILE"
    const val EXTRA_TOUCH_LAYOUT = "extra.TOUCH_LAYOUT"
    const val EXTRA_PERF_PROFILE = "extra.PERF_PROFILE"
    const val EXTRA_CHEAT_PROFILE = "extra.CHEAT_PROFILE"
    const val EXTRA_DEBUG_MODE = "extra.DEBUG_MODE"
    const val EXTRA_GAME_TITLE = "extra.GAME_TITLE"

    // Return Result Contract Keys (RESULT_OK = clean exit, RESULT_CANCELED = crash / error)
    const val EXTRA_CRASH_LOG_PATH = "extra.CRASH_LOG_PATH"
    const val EXTRA_CRASH_SUMMARY = "extra.CRASH_SUMMARY"
    const val EXTRA_PLAY_DURATION_MS = "extra.PLAY_DURATION_MS"

    // Canonical Engine IDs
    const val ENGINE_RPGM_MV = "rpgm_mv"
    const val ENGINE_RPGM_MZ = "rpgm_mz"
    const val ENGINE_HTML5 = "html5_web"
    const val ENGINE_FLASH = "ruffle_flash"
    const val ENGINE_RENPY_8 = "renpy_8"
    const val ENGINE_RENPY_7 = "renpy_7"
    const val ENGINE_MKXP_Z = "mkxp_z"
    const val ENGINE_EASYRPG = "easyrpg"
    const val ENGINE_GODOT_4 = "godot_4"
    const val ENGINE_GODOT_3 = "godot_3"
    const val ENGINE_WINDOWS_EXE = "windows_exe"
}
