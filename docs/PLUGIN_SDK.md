# WinPlay Open Plugin SDK (API v1)

WinPlay Core stays ultra-lightweight (~12–15 MB) by decoupling heavy native C++, Python, Ruby, and Rust engine runtimes into standalone, community-maintainable **Engine Plugin APKs**.

This repository includes both:
- **`:winplay-sdk`** — The official Android Library defining `WinPlayContract`, `WinPlayModels`, `WinPlayPluginHelper`, and `IWinPlayPluginService.aidl`.
- **`:sample-plugin-stub`** — A complete, buildable reference Engine Plugin APK demonstrating discovery, launch IPC, AIDL telemetry, and crash traceback reporting.

---

## 1. Plugin Auto-Discovery (`AndroidManifest.xml`)

WinPlay Core automatically discovers installed engine plugins using `PackageManager.queryIntentActivities` for `com.winplay.action.LAUNCH_ENGINE`.

Declare your Engine Activity with `<meta-data>` descriptors:

```xml
<activity
    android:name=".MyEngineActivity"
    android:exported="true">
    <intent-filter>
        <action android:name="com.winplay.action.LAUNCH_ENGINE" />
        <category android:name="android.intent.category.DEFAULT" />
    </intent-filter>

    <!-- Canonical engine ID: renpy_8, renpy_7, mkxp_z, easyrpg, godot_4, godot_3, ruffle_flash -->
    <meta-data android:name="com.winplay.plugin.ENGINE_ID" android:value="renpy_8" />
    <meta-data android:name="com.winplay.plugin.API_VERSION" android:value="1" />
    <!-- Comma-separated version prefixes supported by this binary -->
    <meta-data android:name="com.winplay.plugin.SUPPORTED_VERSIONS" android:value="8.3,8.2" />
    <meta-data android:name="com.winplay.plugin.DISPLAY_NAME" android:value="Ren'Py 8.3 Runtime" />
</activity>
```

---

## 2. Launch Intent Contract

Use `WinPlayPluginHelper.parseLaunchIntent(intent)` inside your plugin Activity:

| Extra Key | Type | Description |
|---|---|---|
| `extra.GAME_TITLE` | `String` | Display title for window/HUD |
| `extra.GAME_DIR_URI` | `String` | Persisted SAF `DocumentTree` URI |
| `extra.GAME_DIR_PATH` | `String` | Direct POSIX path (for C++/Python/Ruby `fopen`) |
| `extra.SAVE_DIR_URI` | `String` | Isolated save directory URI |
| `extra.SAVE_DIR_PATH` | `String` | Isolated save directory POSIX path |
| `extra.ENGINE_VERSION` | `String` | Exact detected engine tag (e.g. `renpy-8.3.2`, `godot-4.2.1`) |
| `extra.MOD_PATHS` | `String[]` | Priority-ordered active non-destructive mod directories |
| `extra.GAMEPAD_PROFILE` | `String` | JSON-serialized `WinPlayGamepadProfile` |
| `extra.TOUCH_LAYOUT` | `String` | JSON-serialized `WinPlayTouchLayout` |
| `extra.PERF_PROFILE` | `String` | JSON-serialized `WinPlayPerformanceProfile` |
| `extra.DEBUG_MODE` | `Boolean` | Verbose engine trace logging toggle |

---

## 3. Session Exit & Crash Traceback Contract

When the game exits cleanly:
```kotlin
WinPlayPluginHelper.finishClean(this, playDurationMs)
```

When an engine error or Python/Ruby/GDScript exception occurs:
```kotlin
WinPlayPluginHelper.finishWithCrash(
    activity = this,
    summary = "ScriptError at game/script.rpy:42",
    traceback = fullTracebackString,
    crashOutputDir = externalCacheDir ?: cacheDir
)
```
WinPlay Core automatically reads `extra.CRASH_LOG_PATH`, persists the traceback to Room, and displays it in **Game Details → Crash Logs** with 1-tap copy!

---

## 4. Publishing to the WinPlay Plugin Hub (`hub/plugins.json`)

Add an entry to `hub/plugins.json` with a direct GitHub Releases `.apk` URL and its exact 64-character lowercase **SHA-256 checksum**. WinPlay Core rejects and deletes any APK whose SHA-256 does not match the manifest before launching Android's package installer.
