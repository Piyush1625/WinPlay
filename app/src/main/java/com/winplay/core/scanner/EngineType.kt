package com.winplay.core.scanner

import com.winplay.sdk.WinPlayContract

enum class ExecutionBackend {
    BUILTIN_WEBVIEW,
    EXTERNAL_PLUGIN,
    WINDOWS_HANDOFF
}

enum class EngineType(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val backend: ExecutionBackend,
    val pluginEngineId: String,
    val accentHex: Long
) {
    RPG_MAKER_MZ(
        id = "rpgm_mz",
        displayName = "RPG Maker MZ",
        shortBadge = "RM MZ",
        backend = ExecutionBackend.BUILTIN_WEBVIEW,
        pluginEngineId = WinPlayContract.ENGINE_RPGM_MZ,
        accentHex = 0xFF22D3EE
    ),
    RPG_MAKER_MV(
        id = "rpgm_mv",
        displayName = "RPG Maker MV",
        shortBadge = "RM MV",
        backend = ExecutionBackend.BUILTIN_WEBVIEW,
        pluginEngineId = WinPlayContract.ENGINE_RPGM_MV,
        accentHex = 0xFF38BDF8
    ),
    HTML5_WEB(
        id = "html5_web",
        displayName = "HTML5 / Twine / Tyrano / WebGL",
        shortBadge = "WEB",
        backend = ExecutionBackend.BUILTIN_WEBVIEW,
        pluginEngineId = WinPlayContract.ENGINE_HTML5,
        accentHex = 0xFF10F5A0
    ),
    FLASH_SWF(
        id = "ruffle_flash",
        displayName = "Adobe Flash (SWF)",
        shortBadge = "FLASH",
        backend = ExecutionBackend.BUILTIN_WEBVIEW,
        pluginEngineId = WinPlayContract.ENGINE_FLASH,
        accentHex = 0xFFFF5E8E
    ),
    RENPY_8(
        id = "renpy_8",
        displayName = "Ren'Py 8.x",
        shortBadge = "REN'PY 8",
        backend = ExecutionBackend.EXTERNAL_PLUGIN,
        pluginEngineId = WinPlayContract.ENGINE_RENPY_8,
        accentHex = 0xFFA78BFA
    ),
    RENPY_7(
        id = "renpy_7",
        displayName = "Ren'Py 7.x",
        shortBadge = "REN'PY 7",
        backend = ExecutionBackend.EXTERNAL_PLUGIN,
        pluginEngineId = WinPlayContract.ENGINE_RENPY_7,
        accentHex = 0xFFC084FC
    ),
    RPG_MAKER_RGSS(
        id = "mkxp_z",
        displayName = "RPG Maker XP / VX / VX Ace",
        shortBadge = "RGSS",
        backend = ExecutionBackend.EXTERNAL_PLUGIN,
        pluginEngineId = WinPlayContract.ENGINE_MKXP_Z,
        accentHex = 0xFFF59E0B
    ),
    RPG_MAKER_2K3(
        id = "easyrpg",
        displayName = "RPG Maker 2000 / 2003",
        shortBadge = "RM 2K3",
        backend = ExecutionBackend.EXTERNAL_PLUGIN,
        pluginEngineId = WinPlayContract.ENGINE_EASYRPG,
        accentHex = 0xFFFB923C
    ),
    GODOT_4(
        id = "godot_4",
        displayName = "Godot 4.x",
        shortBadge = "GODOT 4",
        backend = ExecutionBackend.EXTERNAL_PLUGIN,
        pluginEngineId = WinPlayContract.ENGINE_GODOT_4,
        accentHex = 0xFF60A5FA
    ),
    GODOT_3(
        id = "godot_3",
        displayName = "Godot 3.x",
        shortBadge = "GODOT 3",
        backend = ExecutionBackend.EXTERNAL_PLUGIN,
        pluginEngineId = WinPlayContract.ENGINE_GODOT_3,
        accentHex = 0xFF818CF8
    ),
    WINDOWS_EXE(
        id = "windows_exe",
        displayName = "Windows Executable (PE)",
        shortBadge = "WIN .EXE",
        backend = ExecutionBackend.WINDOWS_HANDOFF,
        pluginEngineId = WinPlayContract.ENGINE_WINDOWS_EXE,
        accentHex = 0xFFFF4D6D
    );

    companion object {
        fun byId(id: String): EngineType = entries.firstOrNull { it.id == id } ?: HTML5_WEB
    }
}
