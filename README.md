# WinPlay v4.0 — Obsidian Glass Multi-Engine Android Game Runner

WinPlay is an open-source, modular Android game launcher and runtime host built with Kotlin, Jetpack Compose, Room, and Ktor 3.0 CIO.

## What's New in v4.0
- **Zero `.tmp.zip` Crashes:** Concurrency-safe `RenPyWebPackBuilder` using per-game `ReentrantLock`, unique temp files, durable `noBackupFilesDir/winplay_packs` storage, and serialized boot job cancellation.
- **Fixed Ren'Py & WebView Runtime:** Safe `Promise.resolve(...)` ServiceWorker stub, unhidden `#statusDiv` diagnostics, hardware-locked WebGL acceleration, `bundleGameRenPyRuntime = false` default to prevent Cython/Python ABI shadowing, and full HTTP `206 Partial Content` Range streaming straight out of `.rpa` archives.
- **AI Heal Removed Completely:** Replaced with deterministic, transparent **Pre-Flight Readiness Checks** and an honest **Crash & Traceback Inspector**.
- **Obsidian Glass Console UI Redesign:** Layered obsidian surfaces (`#05060A` -> `#171E30`), specular top-rim hairlines, luminous Indigo/Cyan/Emerald/Amber accents, cinematic Spotlight Hero Banner, and frosted floating console dock.
- **Offline RPG Maker Save Editor:** Pure-Kotlin `.rpgsave` (LZString-Base64) and `.rmmzsave` (zlib) inspector and safe gold patcher with automatic `.bak` backups.
- **HTML5/Twine/WebGL `localStorage` Save Mirroring** + **Winlator `.desktop` Shortcut Generator** for Windows `.exe` games.

## Build via GitHub Actions
Push to `main` to automatically run unit tests, Android lint, and assemble `WinPlay-Core-v4.0.0-release.apk`.
