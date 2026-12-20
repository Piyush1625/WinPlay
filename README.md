# WinPlay — Next-Gen Modular Multi-Engine Android Game Runner

[![Android CI](https://github.com/Piyush1625/WinPlay/actions/workflows/build.yml/badge.svg)](https://github.com/Piyush1625/WinPlay/actions/workflows/build.yml)

**WinPlay** is an open-source, modular, console-grade Android game launcher and multi-engine runtime designed to play PC & indie games cleanly from raw folders or `.zip` archives — **with zero `.exe` required**.

Built in native **Kotlin + Jetpack Compose + Material 3 + Room + Ktor 3.0 CIO + Open Plugin SDK (AIDL + Intent IPC)**.

---

## Architecture Overview

```
┌──────────────────────────────────────────────────────────────────────────┐
│                         WinPlay Core (:app)                              │
│  • Material 3 Console UI (Library, Plugin Hub, Vault & Mods, Settings)   │
│  • Folder-First Auto-Scanner (9 Engine Families + Safe .zip Extractor)   │
│  • Embedded Ktor 3.0 CIO Server + Case-Insensitive Mod Overlay VFS       │
│  • Synchronous @JavascriptInterface nw.js / Node.js fs Polyfill          │
│  • Multi-Touch Visual Layout Editor + Bluetooth/USB Gamepad Mapper       │
│  • Live JS Console / Traceback Viewer + RPG Maker MV/MZ Live Inspector   │
│  • Smart Save Auto-Discovery & ZIP Backup/Restore + Windows Handoff      │
└───────────────────┬──────────────────────────────────┬───────────────────┘
                    │ :winplay-sdk (Intent + AIDL)     │ External Handoff
                    ▼                                  ▼
┌────────────────────────────────────────┐   ┌─────────────────────────────┐
│   Modular Engine Plugin APKs           │   │  Windows PE (.exe) Runners  │
│  • Ren'Py 8.x & 7.x                    │   │  • Winlator / CMod / Glibc  │
│  • mkxp-z (RPG Maker XP / VX / Ace)    │   │  • GameHub                  │
│  • EasyRPG (RPG Maker 2000 / 2003)     │   │  • Mobox / Termux:X11       │
│  • Godot 4.x & 3.x (.pck)              │   └─────────────────────────────┘
│  • Ruffle Native Flash                 │
│  • :sample-plugin-stub (Included!)     │
└────────────────────────────────────────┘
```

---

## Supported Engine Matrix (9 Families)

| Engine Family | Auto-Detected Signature (Zero `.exe`) | Execution Backend |
|---|---|---|
| **RPG Maker MZ** | `data/System.json` + `js/rmmz_core.js` | Built-in Web Engine + Sync `nw.js`/`fs` Polyfill |
| **RPG Maker MV** | `www/data/System.json` + `js/rpg_core.js` | Built-in Web Engine + Sync `nw.js`/`fs` Polyfill |
| **HTML5 / Twine / Tyrano / Unity WebGL** | `index.html`, `tw-storydata`, `tyrano/`, `Build/*.wasm(.br\|.gz)` | Built-in Web Engine + COOP/COEP + Brotli/Gzip |
| **Adobe Flash** | `*.swf` (`FWS`/`CWS`/`ZWS` header) | Built-in Ruffle Web Hybrid or Optional Native Plugin |
| **Ren'Py 8.x & 7.x** | `game/*.rpy\|rpyc\|rpa` + exact version parsed from `renpy/__init__.py` | Modular Engine Plugin APK |
| **RPG Maker XP / VX / VX Ace** | `Game.ini` + `Data/Scripts.r*data*` or `*.rgss*` | Modular `mkxp-z` Plugin APK |
| **RPG Maker 2000 / 2003** | `RPG_RT.ldb` + `RPG_RT.lmt` | Modular `EasyRPG` Plugin APK |
| **Godot 4.x & 3.x** | Binary `GDPC` `.pck` header version / `project.godot` | Modular Godot Plugin APK |
| **Compiled Windows `.exe`** | Valid PE `MZ` header (`UnityPlayer.dll`, Unreal, GameMaker) | 1-Tap Winlator / GameHub / Mobox Handoff |

---

## Hard Engineering Complications Solved

1. **Synchronous `fs.*Sync` in RPG Maker MV/MZ:** Async `fetch()` cannot emulate Node's synchronous `fs.readFileSync`/`writeFileSync`. WinPlay bridges `window.require('fs' | 'path' | 'os' | 'process' | 'nw.gui')` directly to a sandboxed Kotlin `@JavascriptInterface` (`WinPlayNativeFs`) whose writes are isolated to the game's managed save folder.
2. **Windows Case-Insensitivity + Non-Destructive Mods:** `ModOverlayVfs` indexes active mods (priority order) ahead of base game files into an O(1) lowercase lookup table — eliminating `Hero.PNG` vs `hero.png` 404 crashes AND enabling zero-mutation mod layering simultaneously.
3. **SAF vs. Native POSIX Storage Performance:** `SafPathResolver` translates SAF `DocumentTree` URIs into direct POSIX paths alongside persisted URIs so both Ktor asset streaming and native C++/Python/Ruby plugins run at full native disk speed.
4. **COOP/COEP + Pre-Compressed WASM:** `LocalGameServer` (Ktor 3.0 CIO) emits `Cross-Origin-Opener-Policy`/`Cross-Origin-Embedder-Policy`, HTTP `Range` streaming (`206 Partial Content`), and automatic `Content-Encoding: br|gzip` headers for Unity WebGL & Godot Web builds.
5. **R8 Release ProGuard Protection:** `proguard-rules.pro` explicitly preserves `@JavascriptInterface` methods, Kotlinx Serialization serializers, and Ktor CIO internals in minified release APKs.
6. **Physical Analog Drift & Multi-Touch Passthrough:** `GamepadEventProcessor` uses configurable analog deadzones + edge-triggered state diffing (handling both `KeyEvent` and `AXIS_HAT_X/Y`), while `VirtualTouchOverlay` consumes only button hitboxes so empty canvas space passes directly to the game.
7. **SHA-256 Verified Plugin Downloads:** `PluginHubRepository` validates a 64-character SHA-256 checksum on every downloaded plugin APK before invoking Android's `FileProvider` package installer.

---

## Multi-Module Structure

- **`:winplay-sdk`** — Public Android library (`WinPlayContract`, `WinPlayModels`, `WinPlayPluginHelper`, `IWinPlayPluginService.aidl`)
- **`:app`** — WinPlay Core Launcher + Built-In Universal Web Engine (`com.winplay.core`)
- **`:sample-plugin-stub`** — Working reference Engine Plugin APK (`com.winplay.plugin.sample`)
- **`hub/plugins.json`** — Official GitHub-hosted Plugin Hub manifest
- **`docs/PLUGIN_SDK.md`** — Developer guide for authoring third-party engine plugins

## Building from Source

```bash
gradle :winplay-sdk:test :app:testDebugUnitTest
gradle :app:assembleRelease :sample-plugin-stub:assembleDebug
```
