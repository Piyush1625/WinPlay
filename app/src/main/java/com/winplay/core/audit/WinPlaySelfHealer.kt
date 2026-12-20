package com.winplay.core.audit

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.winplay.core.data.db.GameEntity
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

/**
 * WinPlay Autonomous Self-Healing Intelligence Engine (v3.0).
 *
 * Detects and automatically repairs minor-to-medium runtime, storage, OOM, codec,
 * frame-pacing, cover-art, and asset-resolution issues without user intervention —
 * while keeping a transparent, exportable intelligence log.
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
        val updated = (_events.value + ev).takeLast(60)
        _events.value = updated
        return ev
    }

    fun clearEvents() {
        _events.value = emptyList()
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
            lastCrash != null -> "Script/Runtime error detected: ${lastCrash.message.take(160)}"
            failedAsset != null -> "Missing game asset (HTTP ${failedAsset.statusCode}): ${failedAsset.path}"
            progress < 0.50f -> "Storage read stalled at ${(progress * 100).toInt()}% ($status). Grant All Files Access or enable Progressive Mode."
            else -> "Engine initialization stalled at ${(progress * 100).toInt()}% ($status). Tap Auto-Recover (Low-RAM Safe Mode) to reboot cleanly."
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

        // Check RPG Maker title screens (including encrypted .rpgmvp / .png_!)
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

        // Check inside Ren'Py .rpa archive if mounted!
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
            appendLine("WinPlay Diagnostic Bundle v3.0.0")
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
