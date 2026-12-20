package com.winplay.core.audit

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.winplay.core.data.db.CrashLogEntity
import com.winplay.core.data.db.GameEntity
import com.winplay.core.data.db.ModEntryEntity
import com.winplay.core.data.db.SaveSnapshotEntity
import com.winplay.core.plugin.RuntimePackManager
import com.winplay.core.runtime.ModOverlayVfs
import com.winplay.core.runtime.RpaVirtualReader
import com.winplay.core.runtime.RuntimeConsoleEntry
import com.winplay.core.scanner.EngineType
import com.winplay.sdk.WinPlayPerformanceProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class SelfHealEvent(
    val id: String = UUID.randomUUID().toString(),
    val category: String,
    val issueDetected: String,
    val fixApplied: String,
    val automatic: Boolean = true,
    val timestampMs: Long = System.currentTimeMillis()
)

data class PreFlightMemoryAssessment(
    val availableRamMb: Long,
    val totalRamMb: Long,
    val forceProgressiveStreaming: Boolean,
    val recommendedResolutionScale: Float,
    val warningBanner: String? = null
)

data class AssetTrafficEntry(
    val path: String,
    val statusCode: Int,
    val source: String, // MOD, DISK, RPA, RUNTIME, HEALED_EXT, MISS
    val bytes: Long,
    val latencyMs: Long,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class AiSeverity { CRITICAL, HIGH, MEDIUM, INFO }

enum class AiRepairAction {
    REBUILD_RENPY_PACK_WITH_MAINPY,
    RETRY_FRESH_LOOPBACK_PORT,
    SWITCH_LOW_RAM_SAFE_MODE,
    SWITCH_RENDERER_CANVAS2D,
    ENABLE_CASE_INSENSITIVE_VFS,
    ENABLE_60FPS_PACER,
    ENABLE_VIDEO_FALLBACK,
    PRUNE_STALE_CACHES,
    REQUEST_STORAGE_ACCESS,
    INSTALL_RENPY_PACK,
    DEEP_LIBRARY_HEAL,
    NONE
}

data class AiDiagnosis(
    val id: String = UUID.randomUUID().toString(),
    val signatureId: String,
    val title: String,
    val severity: AiSeverity,
    val confidencePercent: Int,
    val rootCause: String,
    val recommendedFix: String,
    val actionLabel: String,
    val action: AiRepairAction,
    val autoApplicable: Boolean,
    val sourceGameId: String? = null,
    val sourceGameTitle: String? = null,
    val rawSnippet: String = ""
)

data class AiHealthSnapshot(
    val healthScore: Int,
    val statusLabel: String,
    val diagnoses: List<AiDiagnosis>,
    val recentEvents: List<SelfHealEvent>,
    val gamesScanned: Int,
    val autoFixableCount: Int,
    val cacheBytes: Long,
    val generatedAtMs: Long = System.currentTimeMillis()
)

/**
 * WinPlay Advanced Autonomous AI Self-Healing Engine (v3.1).
 *
 * Combines:
 * 1. Pattern-Recognition Crash & Traceback Classifier (14 concrete runtime/storage/WASM signatures).
 * 2. Automatic In-Game Live Self-Healing (rebuilds missing `main.py` packs, retries dropped loopback
 *    fetches on a clean ephemeral socket, drops into Low-RAM Safe Mode on OOM, switches to Canvas2D
 *    on WebGL failures, enables case-insensitive VFS on 404s, and skips unsupported PC video codecs).
 * 3. Library-Wide Deep AI Doctor (`buildHealthSnapshot` + automatic profile/cache/mod/save/cover tuning).
 * 4. Transparent self-heal history & Diagnostic ZIP bundle exporter.
 */
object WinPlaySelfHealer {

    private val _events = MutableStateFlow<List<SelfHealEvent>>(emptyList())
    val events: StateFlow<List<SelfHealEvent>> = _events.asStateFlow()

    fun recordHeal(category: String, issue: String, fix: String, automatic: Boolean = true): SelfHealEvent {
        val ev = SelfHealEvent(
            category = category,
            issueDetected = issue,
            fixApplied = fix,
            automatic = automatic
        )
        val updated = (_events.value + ev).takeLast(80)
        _events.value = updated
        return ev
    }

    fun clearEvents() {
        _events.value = emptyList()
    }

    /**
     * Pattern-recognition AI Error Classifier: inspects raw crash/console/traceback strings and
     * identifies exact root cause, confidence score, and automated repair recipe.
     */
    fun analyzeErrorLog(
        rawText: String,
        gameId: String? = null,
        gameTitle: String? = null
    ): AiDiagnosis {
        val normalized = rawText.trim()
        val lower = normalized.lowercase()
        val snippet = normalized.lineSequence().firstOrNull { it.isNotBlank() }?.take(160).orEmpty()

        return when {
            // 1. Ren'Py missing //main.py or renpy/ Python package inside game.zip
            lower.contains("//main.py") ||
                lower.contains("main.py") && (lower.contains("errno 44") || lower.contains("no such file") || lower.contains("can't open file")) ||
                lower.contains("no module named 'renpy'") ||
                lower.contains("no module named renpy") -> AiDiagnosis(
                signatureId = "RENPY_MISSING_MAIN_PY",
                title = "Ren'Py Boot Entry (`main.py` / `renpy/`) Missing",
                severity = AiSeverity.CRITICAL,
                confidencePercent = 99,
                rootCause = "The cached Ren'Py `game.zip` pack was created without the root `main.py` bootstrapper or pure-Python `renpy/` engine folder.",
                recommendedFix = "Force-rebuild `game.zip` using WinPlay v3.1 pack format (`main.py` + `renpy/` + progressive streaming index) and reboot.",
                actionLabel = "Rebuild Pack & Boot",
                action = AiRepairAction.REBUILD_RENPY_PACK_WITH_MAINPY,
                autoApplicable = true,
                sourceGameId = gameId,
                sourceGameTitle = gameTitle,
                rawSnippet = snippet
            )

            // 2. Localhost fetch drop / socket reset during game.zip or asset load
            lower.contains("failed to fetch") ||
                lower.contains("typeerror: network error") ||
                lower.contains("could not download game.zip") ||
                lower.contains("err_connection_refused") ||
                lower.contains("err_empty_response") ||
                lower.contains("net::err_") -> AiDiagnosis(
                signatureId = "LOCAL_FETCH_NETWORK_ERROR",
                title = "Local Loopback Stream Interrupted",
                severity = AiSeverity.HIGH,
                confidencePercent = 96,
                rootCause = "The embedded loopback HTTP stream dropped or raced during `game.zip` download on the previous port.",
                recommendedFix = "Cleanly tear down the WebView & socket, bind a fresh loopback port with TCP readiness verification, and retry.",
                actionLabel = "Rebind Server & Retry",
                action = AiRepairAction.RETRY_FRESH_LOOPBACK_PORT,
                autoApplicable = true,
                sourceGameId = gameId,
                sourceGameTitle = gameTitle,
                rawSnippet = snippet
            )

            // 3. WebView OOM / WASM memory exhaustion / RenderProcessGone
            lower.contains("out of memory") ||
                lower.contains("webassembly.memory") ||
                lower.contains("cannot enlarge memory") ||
                lower.contains("memory access out of bounds") ||
                lower.contains("renderprocessgone") ||
                lower.contains("oom") ||
                lower.contains("renderer crashed") -> AiDiagnosis(
                signatureId = "WASM_OOM_RENDERER_KILL",
                title = "WebAssembly / Renderer Memory Pressure (OOM)",
                severity = AiSeverity.CRITICAL,
                confidencePercent = 95,
                rootCause = "Android terminated or starved the WebView renderer because the game exceeded available heap memory.",
                recommendedFix = "Engage Low-RAM Safe Mode: Instant Progressive Streaming + 70% GPU scale + 30 FPS cap + Battery Saver.",
                actionLabel = "Launch Low-RAM Safe Mode",
                action = AiRepairAction.SWITCH_LOW_RAM_SAFE_MODE,
                autoApplicable = true,
                sourceGameId = gameId,
                sourceGameTitle = gameTitle,
                rawSnippet = snippet
            )

            // 4. Stale / corrupted game.zip or legacy __dirname / renpy.data polyfill clash
            lower.contains("could not unpack") ||
                lower.contains("badzipfile") ||
                lower.contains("not a zip file") ||
                lower.contains("unexpected end of archive") ||
                lower.contains("__dirname is not defined") ||
                (lower.contains("enoent") && lower.contains("renpy.data")) -> AiDiagnosis(
                signatureId = "RENPY_CORRUPT_GAME_ZIP",
                title = "Corrupted or Outdated Runtime Pack Cache",
                severity = AiSeverity.HIGH,
                confidencePercent = 95,
                rootCause = "Cached archive integrity failed or conflicted with a stale runtime bundle.",
                recommendedFix = "Purge the cached `game.zip` pack, regenerate cleanly with v3.1 manifest, and relaunch.",
                actionLabel = "Clean & Rebuild Pack",
                action = AiRepairAction.REBUILD_RENPY_PACK_WITH_MAINPY,
                autoApplicable = true,
                sourceGameId = gameId,
                sourceGameTitle = gameTitle,
                rawSnippet = snippet
            )

            // 5. Python / Cython ABI or Module mismatch in PC Ren'Py vs WebAssembly
            lower.contains("bad magic number") ||
                lower.contains("invalid marshal") ||
                lower.contains("binary incompatibility") ||
                lower.contains("undefined symbol") ||
                lower.contains("modulenotfounderror") ||
                (lower.contains("importerror") && (lower.contains(".pyc") || lower.contains("renpy") || lower.contains("cython"))) ||
                (lower.contains("attributeerror") && lower.contains("renpy")) ||
                (lower.contains("exited unexpectedly") && !lower.contains("main.py") && !lower.contains("failed to fetch")) -> AiDiagnosis(
                signatureId = "RENPY_CYTHON_ABI_MISMATCH",
                title = "PC Ren'Py Version / Native Engine Needed",
                severity = AiSeverity.HIGH,
                confidencePercent = 96,
                rootCause = "This PC Ren'Py build's Python/Cython scripts or bytecode do not match the compact WebAssembly 8.3.7 ABI, causing Python to exit during startup.",
                recommendedFix = "Install the Native ARM64 Ren'Py Engine APK from Engines Hub (mounts folders directly in ~2s with zero packing, just like native runners).",
                actionLabel = "Open Engines Hub",
                action = AiRepairAction.INSTALL_RENPY_PACK,
                autoApplicable = false,
                sourceGameId = gameId,
                sourceGameTitle = gameTitle,
                rawSnippet = snippet
            )

            // 6. WebGL / GPU shader / PixiJS context lost
            lower.contains("webgl") ||
                lower.contains("gl_invalid") ||
                lower.contains("context lost") ||
                (lower.contains("shader") && lower.contains("error")) ||
                (lower.contains("pixi") && lower.contains("context")) -> AiDiagnosis(
                signatureId = "WEBGL_CONTEXT_FAILURE",
                title = "WebGL / GPU Graphics Context Error",
                severity = AiSeverity.HIGH,
                confidencePercent = 92,
                rootCause = "The mobile GPU driver rejected a desktop WebGL shader or lost the GL context.",
                recommendedFix = "Switch this title's graphics backend to hardened Canvas 2D software-safe fallback.",
                actionLabel = "Switch to Canvas 2D",
                action = AiRepairAction.SWITCH_RENDERER_CANVAS2D,
                autoApplicable = true,
                sourceGameId = gameId,
                sourceGameTitle = gameTitle,
                rawSnippet = snippet
            )

            // 7. Missing Engine Pack
            lower.contains("engine pack not installed") ||
                (lower.contains("runtime") && lower.contains("not installed")) -> AiDiagnosis(
                signatureId = "ENGINE_PACK_MISSING",
                title = "Required Engine Runtime Pack Not Installed",
                severity = AiSeverity.HIGH,
                confidencePercent = 99,
                rootCause = "The in-app WebAssembly engine pack for this game engine has not been downloaded yet.",
                recommendedFix = "Open WinPlay Engines Hub and install the matching 1-tap in-app Engine Pack.",
                actionLabel = "Open Engines Hub",
                action = AiRepairAction.INSTALL_RENPY_PACK,
                autoApplicable = false,
                sourceGameId = gameId,
                sourceGameTitle = gameTitle,
                rawSnippet = snippet
            )

            // 8. Android Storage / All Files Access permission issue
            lower.contains("no readable ren'py") ||
                lower.contains("no ren'py script") ||
                lower.contains("permission denied") ||
                lower.contains("eacces") ||
                lower.contains("all files access") -> AiDiagnosis(
                signatureId = "STORAGE_PERMISSION_DENIED",
                title = "Android Storage Access Blocked",
                severity = AiSeverity.HIGH,
                confidencePercent = 95,
                rootCause = "Android Scoped Storage blocked direct high-speed reads of the game directory or `.rpa` archives.",
                recommendedFix = "Grant 'All Files Access' so WinPlay can mount folders and `.rpa` archives instantaneously.",
                actionLabel = "Grant Storage Access",
                action = AiRepairAction.REQUEST_STORAGE_ACCESS,
                autoApplicable = false,
                sourceGameId = gameId,
                sourceGameTitle = gameTitle,
                rawSnippet = snippet
            )

            // 9. Case-sensitivity / missing audio or image extension (404 / ENOENT)
            (lower.contains("404") || lower.contains("failed to load") || lower.contains("enoent") || lower.contains("cannot find")) &&
                (lower.contains(".png") || lower.contains(".ogg") || lower.contains(".m4a") || lower.contains(".mp3") || lower.contains(".rpgmvp") || lower.contains(".json") || lower.contains("audio/") || lower.contains("img/")) -> AiDiagnosis(
                signatureId = "MISSING_ASSET_404_CASE",
                title = "Case-Sensitive Path or Audio Extension Mismatch",
                severity = AiSeverity.MEDIUM,
                confidencePercent = 91,
                rootCause = "A Windows-authored script requested a differently cased filename or alternate `.ogg`/`.m4a`/`.png`/`.webp` asset.",
                recommendedFix = "Enable Case-Insensitive VFS & Self-Healing extension auto-substitution.",
                actionLabel = "Enable Smart VFS",
                action = AiRepairAction.ENABLE_CASE_INSENSITIVE_VFS,
                autoApplicable = true,
                sourceGameId = gameId,
                sourceGameTitle = gameTitle,
                rawSnippet = snippet
            )

            // 10. Unsupported desktop video codec (.ogv / .avi / .wmv)
            lower.contains("notsupportederror") ||
                lower.contains("media_err_src_not_supported") ||
                lower.contains(".ogv") ||
                lower.contains(".wmv") ||
                (lower.contains("video") && lower.contains("codec")) -> AiDiagnosis(
                signatureId = "VIDEO_CODEC_UNSUPPORTED",
                title = "Unsupported Desktop Video Codec",
                severity = AiSeverity.MEDIUM,
                confidencePercent = 89,
                rootCause = "The game attempted to play a desktop-only video format (`.ogv`/`.wmv`/`.avi`) unsupported by Android WebView.",
                recommendedFix = "Enable WinPlay's Video Fallback Shim to gracefully skip broken cutscenes instead of black-screening.",
                actionLabel = "Enable Video Shim",
                action = AiRepairAction.ENABLE_VIDEO_FALLBACK,
                autoApplicable = true,
                sourceGameId = gameId,
                sourceGameTitle = gameTitle,
                rawSnippet = snippet
            )

            // 11. COOP / COEP SharedArrayBuffer header mismatch
            lower.contains("sharedarraybuffer") ||
                lower.contains("cross-origin") ||
                lower.contains("coep") -> AiDiagnosis(
                signatureId = "SHARED_ARRAY_BUFFER_COOP",
                title = "Cross-Origin Isolation (COOP/COEP) Interrupted",
                severity = AiSeverity.HIGH,
                confidencePercent = 94,
                rootCause = "WebAssembly threads require strict Cross-Origin-Opener-Policy & Cross-Origin-Embedder-Policy headers.",
                recommendedFix = "Reboot the local server with enforced COOP/COEP headers on a clean loopback origin.",
                actionLabel = "Enforce COOP & Reboot",
                action = AiRepairAction.RETRY_FRESH_LOOPBACK_PORT,
                autoApplicable = true,
                sourceGameId = gameId,
                sourceGameTitle = gameTitle,
                rawSnippet = snippet
            )

            // 12. Service Worker interception clash
            lower.contains("serviceworker") || lower.contains("service-worker") -> AiDiagnosis(
                signatureId = "SERVICE_WORKER_CONFLICT",
                title = "Stale Service Worker Cache Conflict",
                severity = AiSeverity.MEDIUM,
                confidencePercent = 90,
                rootCause = "A cached browser Service Worker intercepted local requests on the previous origin.",
                recommendedFix = "Switch to a fresh ephemeral loopback port to bypass any stale Service Worker registration.",
                actionLabel = "Bypass SW & Reboot",
                action = AiRepairAction.RETRY_FRESH_LOOPBACK_PORT,
                autoApplicable = true,
                sourceGameId = gameId,
                sourceGameTitle = gameTitle,
                rawSnippet = snippet
            )

            // 13. Audio autoplay policy rejection
            lower.contains("audiocontext") || lower.contains("notallowederror") || lower.contains("autoplay") -> AiDiagnosis(
                signatureId = "AUDIO_AUTOPLAY_BLOCKED",
                title = "WebAudio Autoplay Suspended",
                severity = AiSeverity.INFO,
                confidencePercent = 87,
                rootCause = "WebView suspended audio playback prior to first touch gesture.",
                recommendedFix = "Tap anywhere on the game screen; WinPlay's Auto-Unlock shim will immediately resume AudioContext.",
                actionLabel = "Resume Session",
                action = AiRepairAction.NONE,
                autoApplicable = false,
                sourceGameId = gameId,
                sourceGameTitle = gameTitle,
                rawSnippet = snippet
            )

            // 14. Generic runtime anomaly fallback
            else -> AiDiagnosis(
                signatureId = "GENERIC_RUNTIME_ANOMALY",
                title = "Unclassified Runtime Exception",
                severity = AiSeverity.MEDIUM,
                confidencePercent = 76,
                rootCause = snippet.ifBlank { "The embedded engine reported an unexpected runtime interruption." },
                recommendedFix = "Reboot in WinPlay Low-RAM Safe Mode (Progressive Streaming + 70% scale + 30 FPS + Video Shim).",
                actionLabel = "Launch Safe Mode",
                action = AiRepairAction.SWITCH_LOW_RAM_SAFE_MODE,
                autoApplicable = false,
                sourceGameId = gameId,
                sourceGameTitle = gameTitle,
                rawSnippet = snippet
            )
        }
    }

    /**
     * Mutates a game's [WinPlayPerformanceProfile] according to an AI repair prescription.
     */
    fun applyRepairToProfile(
        current: WinPlayPerformanceProfile,
        action: AiRepairAction
    ): WinPlayPerformanceProfile = when (action) {
        AiRepairAction.REBUILD_RENPY_PACK_WITH_MAINPY -> current.copy(
            renpyProgressiveStreaming = true,
            selfHealEnabled = true
        )
        AiRepairAction.RETRY_FRESH_LOOPBACK_PORT -> current.copy(
            enableCoopCoep = true,
            selfHealEnabled = true
        )
        AiRepairAction.SWITCH_LOW_RAM_SAFE_MODE -> buildCrashRecoveryProfile(current, didCrash = false)
        AiRepairAction.SWITCH_RENDERER_CANVAS2D -> current.copy(
            rendererBackend = "CANVAS_2D",
            selfHealEnabled = true
        )
        AiRepairAction.ENABLE_CASE_INSENSITIVE_VFS -> current.copy(
            enableCaseInsensitiveVfs = true,
            selfHealEnabled = true
        )
        AiRepairAction.ENABLE_60FPS_PACER -> current.copy(
            targetFpsCap = 60,
            selfHealEnabled = true
        )
        AiRepairAction.ENABLE_VIDEO_FALLBACK -> current.copy(
            videoFallbackShim = true,
            selfHealEnabled = true
        )
        else -> current
    }

    /**
     * Computes a comprehensive AI Health Snapshot across the entire WinPlay environment:
     * classifies real persisted crashes, checks runtime packs, storage permissions, game profiles,
     * missing covers, stale caches, broken mods, and invalid save snapshots.
     */
    fun buildHealthSnapshot(
        hasAllFilesAccess: Boolean,
        hasRenPyRuntimePack: Boolean,
        games: List<GameEntity>,
        mods: List<ModEntryEntity>,
        snapshots: List<SaveSnapshotEntity>,
        crashes: List<CrashLogEntity>,
        cacheBytes: Long
    ): AiHealthSnapshot {
        val diagnoses = mutableListOf<AiDiagnosis>()
        var penalty = 0

        // 1. Storage access check
        if (!hasAllFilesAccess) {
            penalty += 14
            diagnoses.add(
                AiDiagnosis(
                    signatureId = "ENV_ALL_FILES_MISSING",
                    title = "Direct Storage Access Disabled",
                    severity = AiSeverity.HIGH,
                    confidencePercent = 100,
                    rootCause = "Android Scoped Storage forces slow SAF file copying instead of instant zero-copy `.rpa` streaming.",
                    recommendedFix = "Grant All Files Access for 1–2s Ren'Py boot times & automatic cover scraping.",
                    actionLabel = "Grant Storage",
                    action = AiRepairAction.REQUEST_STORAGE_ACCESS,
                    autoApplicable = false
                )
            )
        }

        // 2. Analyze recent crashes (deduplicated per game + signature)
        val seenCrashKey = HashSet<String>()
        val gameMap = games.associateBy { it.id }
        for (crash in crashes.take(12)) {
            val g = gameMap[crash.gameId]
            val diag = analyzeErrorLog("${crash.summary}\n${crash.traceback}", crash.gameId, g?.title)
            val key = "${crash.gameId}:${diag.signatureId}"
            if (seenCrashKey.add(key)) {
                diagnoses.add(diag)
                penalty += when (diag.severity) {
                    AiSeverity.CRITICAL -> 18
                    AiSeverity.HIGH -> 12
                    AiSeverity.MEDIUM -> 7
                    AiSeverity.INFO -> 2
                }
            }
        }

        // 3. Check Ren'Py runtime pack readiness
        val renpyGames = games.filter { it.engineTypeId == EngineType.RENPY_8.id || it.engineTypeId == EngineType.RENPY_7.id }
        if (renpyGames.isNotEmpty() && !hasRenPyRuntimePack) {
            penalty += 16
            diagnoses.add(
                AiDiagnosis(
                    signatureId = "ENV_RENPY_PACK_MISSING",
                    title = "Ren'Py Engine Pack Required (${renpyGames.size} game(s))",
                    severity = AiSeverity.HIGH,
                    confidencePercent = 100,
                    rootCause = "${renpyGames.size} imported Ren'Py title(s) need the in-app Ren'Py WebAssembly Engine Pack.",
                    recommendedFix = "Install 'Ren'Py 8.3 Instant Engine Pack' directly from the Engines tab.",
                    actionLabel = "Install Pack",
                    action = AiRepairAction.INSTALL_RENPY_PACK,
                    autoApplicable = false
                )
            )
        }

        // 4. Detect Ren'Py games without Progressive Streaming
        val nonProgressiveRenPy = renpyGames.filter { !it.perfProfile().renpyProgressiveStreaming }
        if (nonProgressiveRenPy.isNotEmpty()) {
            penalty += 8
            diagnoses.add(
                AiDiagnosis(
                    signatureId = "OPT_RENPY_PROGRESSIVE",
                    title = "${nonProgressiveRenPy.size} Ren'Py Title(s) Using Slow Full Pack",
                    severity = AiSeverity.MEDIUM,
                    confidencePercent = 97,
                    rootCause = "Disabling Progressive Streaming packs gigabytes of `.rpa` media into RAM and triggers 50% OOM exits.",
                    recommendedFix = "Enable Instant Progressive Streaming across all Ren'Py games for 1–2s launch.",
                    actionLabel = "Optimize All",
                    action = AiRepairAction.DEEP_LIBRARY_HEAL,
                    autoApplicable = true
                )
            )
        }

        // 5. Detect RPG Maker MV/MZ games without 60 FPS cap
        val uncappedRpg = games.filter {
            (it.engineTypeId == EngineType.RPG_MAKER_MV.id || it.engineTypeId == EngineType.RPG_MAKER_MZ.id) &&
                it.perfProfile().targetFpsCap == 0
        }
        if (uncappedRpg.isNotEmpty()) {
            penalty += 6
            diagnoses.add(
                AiDiagnosis(
                    signatureId = "OPT_RPGM_FPS_CAP",
                    title = "${uncappedRpg.size} RPG Maker Title(s) Uncapped (120Hz Speed Risk)",
                    severity = AiSeverity.MEDIUM,
                    confidencePercent = 94,
                    rootCause = "High-refresh Android screens (90Hz/120Hz) cause uncapped RPG Maker loops to run at 2x speed.",
                    recommendedFix = "Auto-engage 60 FPS precision frame pacing on RPG Maker MV/MZ titles.",
                    actionLabel = "Apply 60 FPS Cap",
                    action = AiRepairAction.ENABLE_60FPS_PACER,
                    autoApplicable = true
                )
            )
        }

        // 6. Detect missing cover art, broken mods, corrupt save ZIPs, or bloated pack cache
        val missingCovers = games.count { it.coverPath.isNullOrBlank() || !File(it.coverPath).isFile }
        val brokenMods = mods.count { it.enabled && !File(it.modDirPath).isDirectory }
        val brokenSaves = snapshots.count { !RuntimePackManager.isValidZipOrApkFile(File(it.zipPath)) }

        if (missingCovers > 0 || brokenMods > 0 || brokenSaves > 0) {
            penalty += minOf(12, missingCovers * 2 + brokenMods * 4 + brokenSaves * 4)
            val parts = buildList {
                if (missingCovers > 0) add("$missingCovers missing poster(s)")
                if (brokenMods > 0) add("$brokenMods dead mod path(s)")
                if (brokenSaves > 0) add("$brokenSaves corrupt save ZIP(s)")
            }.joinToString(", ")
            diagnoses.add(
                AiDiagnosis(
                    signatureId = "OPT_LIBRARY_HYGIENE",
                    title = "Library Maintenance Available",
                    severity = AiSeverity.MEDIUM,
                    confidencePercent = 96,
                    rootCause = "Detected $parts across your library.",
                    recommendedFix = "Run Deep AI Heal to auto-scrape `.rpa`/`.rpgmvp` covers, disable dead mods, and prune invalid ZIPs.",
                    actionLabel = "Auto-Repair All",
                    action = AiRepairAction.DEEP_LIBRARY_HEAL,
                    autoApplicable = true
                )
            )
        }

        if (cacheBytes > 150L * 1024L * 1024L) {
            penalty += 6
            val mb = cacheBytes / (1024L * 1024L)
            diagnoses.add(
                AiDiagnosis(
                    signatureId = "OPT_STALE_PACK_CACHE",
                    title = "Ren'Py Pack Cache Using ${mb} MB",
                    severity = AiSeverity.MEDIUM,
                    confidencePercent = 92,
                    rootCause = "Older cached `game.zip` packs can bloat storage or hold outdated v3 structures without `main.py`.",
                    recommendedFix = "Prune cached packs cleanly — WinPlay v3.1 regenerates compact streaming packs in ~1–2s.",
                    actionLabel = "Prune Cache",
                    action = AiRepairAction.PRUNE_STALE_CACHES,
                    autoApplicable = true
                )
            )
        }

        val score = (100 - penalty).coerceIn(18, 100)
        val status = when {
            score >= 90 -> "OPTIMAL"
            score >= 75 -> "GOOD"
            score >= 55 -> "ATTENTION"
            else -> "CRITICAL"
        }

        return AiHealthSnapshot(
            healthScore = score,
            statusLabel = status,
            diagnoses = diagnoses,
            recentEvents = _events.value.asReversed().take(15),
            gamesScanned = games.size,
            autoFixableCount = diagnoses.count { it.autoApplicable },
            cacheBytes = cacheBytes
        )
    }

    /**
     * Pre-flight RAM & game-size intelligence:
     * Prevents the 50% WebView OOM crash by automatically enforcing Progressive Streaming
     * and safe GPU scale whenever device free RAM is tight or game size > 40 MB.
     */
    fun assessPreFlightMemory(
        context: Context,
        gameRoot: File,
        requestedProfile: WinPlayPerformanceProfile
    ): PreFlightMemoryAssessment {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        val availMb = (mi.availMem / (1024L * 1024L)).coerceAtLeast(128L)
        val totalMb = (mi.totalMem / (1024L * 1024L)).coerceAtLeast(512L)

        var forceProgressive = requestedProfile.renpyProgressiveStreaming
        var recScale = requestedProfile.resolutionScale.coerceIn(0.5f, 1.0f)
        var warning: String? = null

        val quickSizeMb = estimateQuickFolderSizeMb(gameRoot)
        if (quickSizeMb > 40L && !forceProgressive) {
            forceProgressive = true
            recordHeal(
                category = "OOM Guard",
                issue = "Game folder is ~${quickSizeMb} MB (exceeds safe WASM RAM cap)",
                fix = "Auto-enabled Instant Progressive RPA Streaming (< 20 MB pack)"
            )
        }
        if (availMb < 700L && recScale > 0.75f) {
            recScale = 0.75f
            warning = "Low device RAM (${availMb} MB free) — WinPlay AI auto-scaled canvas to 75%."
            recordHeal(
                category = "RAM Optimizer",
                issue = "Only ${availMb} MB RAM free before launch",
                fix = "Auto-adjusted render scale to 0.75x to prevent renderer crash"
            )
        }
        return PreFlightMemoryAssessment(
            availableRamMb = availMb,
            totalRamMb = totalMb,
            forceProgressiveStreaming = forceProgressive,
            recommendedResolutionScale = recScale,
            warningBanner = warning
        )
    }

    /**
     * Auto-recovers from an Android WebView Renderer crash (`onRenderProcessGone`)
     * by producing a hardened Low-RAM Safe Mode profile instead of dropping to Library!
     */
    fun buildCrashRecoveryProfile(current: WinPlayPerformanceProfile, didCrash: Boolean): WinPlayPerformanceProfile {
        val healed = current.copy(
            renpyProgressiveStreaming = true,
            resolutionScale = minOf(current.resolutionScale, 0.70f),
            targetFpsCap = 30,
            batterySaverMode = true,
            videoFallbackShim = true,
            rendererBackend = if (didCrash && current.rendererBackend == "WEBGL_AUTO") "CANVAS_2D" else current.rendererBackend
        )
        recordHeal(
            category = "Renderer Recovery",
            issue = if (didCrash) "WebView renderer crashed unexpectedly" else "Android killed WebView renderer (OOM)",
            fix = "Switched to Safe Low-RAM Mode (Progressive Stream + 70% scale + 30 FPS cap)"
        )
        return healed
    }

    /**
     * Auto-heals 90Hz / 120Hz double-speed frame pacing bugs on RPG Maker MV/MZ.
     */
    fun healRefreshRateForEngine(
        engineType: EngineType,
        displayRefreshHz: Float,
        perf: WinPlayPerformanceProfile
    ): WinPlayPerformanceProfile {
        val isRpgWeb = engineType == EngineType.RPG_MAKER_MV || engineType == EngineType.RPG_MAKER_MZ
        if (perf.selfHealEnabled && isRpgWeb && displayRefreshHz > 68f && perf.targetFpsCap == 0) {
            recordHeal(
                category = "Frame Pacing",
                issue = "Detected ${displayRefreshHz.toInt()}Hz display with uncapped RPG Maker loop",
                fix = "Auto-engaged 60 FPS frame pacer to prevent 2x double-speed bug"
            )
            return perf.copy(targetFpsCap = 60)
        }
        return perf
    }

    /**
     * Diagnoses a stalled boot (> 30s without progress) into an actionable diagnosis.
     */
    fun diagnoseBootStall(
        status: String,
        progress: Float,
        consoleLogs: List<RuntimeConsoleEntry>,
        networkLogs: List<AssetTrafficEntry>
    ): String {
        val lastCrash = consoleLogs.lastOrNull { it.level == "CRASH" || it.level == "ERROR" }
        val failedAsset = networkLogs.lastOrNull { it.statusCode >= 400 }
        return when {
            lastCrash != null -> {
                val ai = analyzeErrorLog(lastCrash.message)
                "AI (${ai.confidencePercent}%): ${ai.title} — ${ai.recommendedFix}"
            }
            failedAsset != null -> "Missing game asset (HTTP ${failedAsset.statusCode}): ${failedAsset.path}"
            progress < 0.50f -> "Storage read stalled at ${(progress * 100).toInt()}% ($status). Grant All Files Access or enable Progressive Mode."
            else -> "Engine initialization stalled at ${(progress * 100).toInt()}% ($status). Tap AI Auto-Fix to reboot cleanly."
        }
    }

    /**
     * Automatically extracts real game artwork from disk, encrypted `.rpgmvp`, OR `.rpa` archives!
     */
    fun autoExtractRealCoverArt(
        gameRoot: File,
        engineType: EngineType,
        coversDir: File,
        gameId: String,
        rpaReader: RpaVirtualReader? = null
    ): String? {
        coversDir.mkdirs()
        val candidates = listOf(
            "game/gui/main_menu.png",
            "game/gui/main_menu.jpg",
            "game/gui/window_icon.png",
            "game/web-presplash.jpg",
            "game/presplash.png",
            "web-presplash.jpg",
            "www/img/titles1/Castle.png",
            "www/icon/icon.png",
            "img/titles1/Castle.png",
            "icon/icon.png",
            "icon.png"
        )
        for (rel in candidates) {
            val f = File(gameRoot, rel)
            if (f.isFile && f.length() > 1024L) return f.absolutePath
        }

        val titleDirs = listOf(
            File(gameRoot, "www/img/titles1"),
            File(gameRoot, "img/titles1"),
            File(gameRoot, "game/gui")
        )
        for (dir in titleDirs) {
            if (!dir.isDirectory) continue
            val plain = dir.listFiles()?.firstOrNull {
                it.isFile && it.extension.lowercase() in setOf("png", "jpg", "jpeg", "webp") && it.length() > 4096L
            }
            if (plain != null) return plain.absolutePath

            val enc = dir.listFiles()?.firstOrNull {
                it.isFile && (it.name.endsWith(".rpgmvp", true) || it.name.endsWith(".png_", true)) && it.length() > 4096L
            }
            if (enc != null) {
                val decrypted = ModOverlayVfs.decryptRpgMakerPng(enc)
                if (decrypted != null) {
                    val out = File(coversDir, "${gameId}_auto_cover.png")
                    out.writeBytes(decrypted)
                    recordHeal(
                        category = "Cover Scraper",
                        issue = "Encrypted RPG Maker title artwork (${enc.name})",
                        fix = "Auto-decrypted title screen into library poster"
                    )
                    return out.absolutePath
                }
            }
        }

        val reader = rpaReader ?: run {
            val gDir = com.winplay.core.runtime.RenPyWebPackBuilder.findPosixGameDir(gameRoot)
            if (gDir != null) RpaVirtualReader.mountFromGameDir(gDir) else null
        }
        if (reader != null) {
            val rpaCover = reader.entries.firstOrNull { e ->
                val l = e.relativePath.lowercase()
                (l.contains("main_menu") || l.contains("title") || l.contains("window_icon") || l.contains("presplash")) &&
                    l.substringAfterLast('.', "") in setOf("png", "jpg", "jpeg", "webp") &&
                    e.totalLength in 2048L..(8L * 1024L * 1024L)
            }
            if (rpaCover != null) {
                val bytes = runCatching { reader.readBytes(rpaCover) }.getOrNull()
                if (bytes != null && bytes.size > 1024) {
                    val ext = rpaCover.relativePath.substringAfterLast('.', "png")
                    val out = File(coversDir, "${gameId}_rpa_cover.$ext")
                    out.writeBytes(bytes)
                    recordHeal(
                        category = "Cover Scraper",
                        issue = "No loose cover art found on disk for Ren'Py game",
                        fix = "Auto-extracted '${rpaCover.relativePath}' straight from .rpa archive"
                    )
                    return out.absolutePath
                }
            }
        }
        return null
    }

    /**
     * Exports a complete Diagnostic & Crash Bundle `.zip` (Feature #54).
     */
    fun exportDiagnosticBundleZip(
        context: Context,
        game: GameEntity?,
        consoleLogs: List<RuntimeConsoleEntry>,
        networkLogs: List<AssetTrafficEntry>,
        auditReportText: String,
        outZip: File
    ): Result<File> = runCatching {
        outZip.parentFile?.mkdirs()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

        val deviceInfo = buildString {
            appendLine("WinPlay Diagnostic Bundle v3.1.0")
            appendLine("Generated: $ts")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("RAM: ${mi.availMem / (1024 * 1024)} MB free / ${mi.totalMem / (1024 * 1024)} MB total")
            if (game != null) {
                appendLine("Game: ${game.title} (${game.engineTypeId} / ${game.engineVersion})")
                appendLine("Root: ${game.rootPath}")
            }
        }
        val consoleTxt = consoleLogs.joinToString("\n") { "[${it.level}] ${it.message}" }.ifBlank { "No console errors." }
        val networkTxt = networkLogs.joinToString("\n") {
            "HTTP ${it.statusCode} [${it.source}] ${it.latencyMs}ms ${it.bytes}B  ${it.path}"
        }.ifBlank { "No asset traffic captured." }
        val healTxt = _events.value.joinToString("\n") {
            "[${it.category}] ${it.issueDetected} -> ${it.fixApplied}"
        }.ifBlank { "No self-heal interventions recorded." }

        ZipOutputStream(BufferedOutputStream(FileOutputStream(outZip))).use { zos ->
            fun put(name: String, body: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(body.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put("device_info.txt", deviceInfo)
            put("console_log.txt", consoleTxt)
            put("network_waterfall.txt", networkTxt)
            put("self_heal_log.txt", healTxt)
            put("audit_report.txt", auditReportText.ifBlank { "Run Bug Audit for full environment diagnostics." })
        }
        outZip
    }

    private fun estimateQuickFolderSizeMb(root: File): Long {
        if (!root.isDirectory) return 0L
        var bytes = 0L
        var filesChecked = 0
        val dirs = ArrayDeque<File>()
        dirs.add(root)
        while (dirs.isNotEmpty() && filesChecked < 600) {
            val d = dirs.removeFirst()
            d.listFiles()?.forEach { child ->
                if (child.isFile) {
                    bytes += child.length()
                    filesChecked++
                } else if (child.isDirectory && !child.name.startsWith(".")) {
                    dirs.add(child)
                }
            }
        }
        return bytes / (1024L * 1024L)
    }
}
