package com.winplay.sdk;

/**
 * Bidirectional AIDL IPC bridge between WinPlay Core Launcher and external Engine Plugin APKs.
 * Enables live runtime telemetry, crash traceback retrieval, and save-flush coordination.
 */
interface IWinPlayPluginService {
    /** Returns the plugin API version supported by this engine runtime (current = 1). */
    int getApiVersion();

    /** Returns the canonical engine ID (e.g. "renpy_8", "mkxp_z", "easyrpg", "godot_4", "ruffle"). */
    String getEngineId();

    /** Returns a JSON array of supported engine version prefixes (e.g. ["8.3", "8.2"]). */
    String getSupportedVersionsJson();

    /** Returns live telemetry JSON (fps, memoryMb, uptimeSec, activeGamePath). */
    String getRuntimeTelemetryJson();

    /** Requests the active runtime to flush pending saves to SAVE_DIR_PATH immediately. */
    boolean requestSaveFlush();

    /** Returns the most recent captured stdout/stderr crash traceback, or empty string. */
    String getLastCrashTraceback();
}
