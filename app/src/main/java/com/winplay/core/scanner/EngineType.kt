package com.winplay.core.scanner

import com.winplay.sdk.WinPlayContract

enum class ExecutionBackend {
    BUILTIN_WEBVIEW,
    EXTERNAL_PLUGIN,
    WINDOWS_HANDOFF
}

/**
 * WinPlay v5.0 Dual-Track Execution Classification:
 * - TRACK_A_WEB: Web-native titles served directly from storage via embedded loopback server.
 * - TRACK_B_NATIVE: Desktop script/native titles designed for ARM64 Native Plugin APKs.
 * - WINDOWS_CONTAINER: Compiled x86/x64 Windows PE binaries bridged to Winlator/GameHub/Mobox.
 */
enum class ExecutionTrack(val badge: String, val label: String) {
    TRACK_A_WEB("TRACK A • WEB", "Track A — Built-In Web Engine"),
    TRACK_B_NATIVE("TRACK B • NATIVE", "Track B — Native ARM64 Plugin"),
    WINDOWS_CONTAINER("HANDOFF • PC", "Windows Container Handoff")
}

enum class EngineType(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val serialCode: String,
    val backend: ExecutionBackend,
    val track: ExecutionTrack,
    val pluginEngineId: String,
    val accentHex: Long
) {
    RPG_MAKER_MZ(
        id = "rpgm_mz",
        displayName = "RPG Maker MZ",
        shortBadge = "RM MZ",
        serialCode = "RMMZ",
        backend = ExecutionBackend.BUILTIN_WEBVIEW,
        track = ExecutionTrack.TRACK_A_WEB,
        pluginEngineId = WinPlayContract.ENGINE_RPGM_MZ,
        accentHex = 0xFF22D3EE
    ),
    RPG_MAKER_MV(
        id = "rpgm_mv",
        displayName = "RPG Maker MV",
        shortBadge = "RM MV",
        serialCode = "RMMV",
        backend = ExecutionBackend.BUILTIN_WEBVIEW,
        track = ExecutionTrack.TRACK_A_WEB,
        pluginEngineId = WinPlayContract.ENGINE_RPGM_MV,
        accentHex = 0xFF22D3EE
    ),
    HTML5_WEB(
        id = "html5_web",
        displayName = "HTML5 / Twine / Tyrano / WebGL",
        shortBadge = "WEB",
        serialCode = "HTML",
        backend = ExecutionBackend.BUILTIN_WEBVIEW,
        track = ExecutionTrack.TRACK_A_WEB,
        pluginEngineId = WinPlayContract.ENGINE_HTML5,
        accentHex = 0xFF10B981
    ),
    FLASH_SWF(
        id = "ruffle_flash",
        displayName = "Adobe Flash (SWF)",
        shortBadge = "FLASH",
        serialCode = "SWF",
        backend = ExecutionBackend.BUILTIN_WEBVIEW,
        track = ExecutionTrack.TRACK_A_WEB,
        pluginEngineId = WinPlayContract.ENGINE_FLASH,
        accentHex = 0xFFFB7185
    ),
    RENPY_8(
        id = "renpy_8",
        displayName = "Ren'Py 8.x",
        shortBadge = "REN'PY 8",
        serialCode = "RPY8",
        backend = ExecutionBackend.EXTERNAL_PLUGIN,
        track = ExecutionTrack.TRACK_B_NATIVE,
        pluginEngineId = WinPlayContract.ENGINE_RENPY_8,
        accentHex = 0xFFA78BFA
    ),
    RENPY_7(
        id = "renpy_7",
        displayName = "Ren'Py 7.x",
        shortBadge = "REN'PY 7",
        serialCode = "RPY7",
        backend = ExecutionBackend.EXTERNAL_PLUGIN,
        track = ExecutionTrack.TRACK_B_NATIVE,
        pluginEngineId = WinPlayContract.ENGINE_RENPY_7,
        accentHex = 0xFFA78BFA
    ),
    RPG_MAKER_RGSS(
        id = "mkxp_z",
        displayName = "RPG Maker XP / VX / VX Ace",
        shortBadge = "RGSS",
        serialCode = "RGSS",
        backend = ExecutionBackend.EXTERNAL_PLUGIN,
        track = ExecutionTrack.TRACK_B_NATIVE,
        pluginEngineId = WinPlayContract.ENGINE_MKXP_Z,
        accentHex = 0xFFF59E0B
    ),
    RPG_MAKER_2K3(
        id = "easyrpg",
        displayName = "RPG Maker 2000 / 2003",
        shortBadge = "RM 2K3",
        serialCode = "RM2K",
        backend = ExecutionBackend.EXTERNAL_PLUGIN,
        track = ExecutionTrack.TRACK_B_NATIVE,
        pluginEngineId = WinPlayContract.ENGINE_EASYRPG,
        accentHex = 0xFFF59E0B
    ),
    GODOT_4(
        id = "godot_4",
        displayName = "Godot 4.x",
        shortBadge = "GODOT 4",
        serialCode = "GDT4",
        backend = ExecutionBackend.EXTERNAL_PLUGIN,
        track = ExecutionTrack.TRACK_B_NATIVE,
        pluginEngineId = WinPlayContract.ENGINE_GODOT_4,
        accentHex = 0xFF60A5FA
    ),
    GODOT_3(
        id = "godot_3",
        displayName = "Godot 3.x",
        shortBadge = "GODOT 3",
        serialCode = "GDT3",
        backend = ExecutionBackend.EXTERNAL_PLUGIN,
        track = ExecutionTrack.TRACK_B_NATIVE,
        pluginEngineId = WinPlayContract.ENGINE_GODOT_3,
        accentHex = 0xFF60A5FA
    ),
    WINDOWS_EXE(
        id = "windows_exe",
        displayName = "Windows Executable (PE)",
        shortBadge = "WIN .EXE",
        serialCode = "WIN",
        backend = ExecutionBackend.WINDOWS_HANDOFF,
        track = ExecutionTrack.WINDOWS_CONTAINER,
        pluginEngineId = WinPlayContract.ENGINE_WINDOWS_EXE,
        accentHex = 0xFFFB7185
    );

    companion object {
        fun byId(id: String): EngineType = entries.firstOrNull { it.id == id } ?: HTML5_WEB
    }
}
