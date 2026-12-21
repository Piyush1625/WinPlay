package com.winplay.core.audit

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.winplay.core.data.db.GameEntity
import com.winplay.core.plugin.RuntimePackManager
import com.winplay.core.runtime.ModOverlayVfs
import com.winplay.core.runtime.NativeRenPyActivity
import com.winplay.core.runtime.RenPyWebPackBuilder
import com.winplay.core.runtime.RpaVirtualReader
import com.winplay.core.runtime.RuntimeConsoleEntry
import com.winplay.core.scanner.EngineType
import com.winplay.core.scanner.ExecutionBackend
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class AssetTrafficEntry(
    val path: String,
    val statusCode: Int,
    val source: String,
    val bytes: Long,
    val latencyMs: Long,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class PreFlightStatus { READY, WARNING, BLOCKED }

data class PreFlightCheckItem(
    val title: String,
    val detail: String,
    val status: PreFlightStatus
)

data class PreFlightReport(
    val overallStatus: PreFlightStatus,
    val items: List<PreFlightCheckItem>
) {
    val isLaunchable: Boolean get() = overallStatus != PreFlightStatus.BLOCKED
    val blockingReason: String? get() = items.firstOrNull { it.status == PreFlightStatus.BLOCKED }?.detail
}

object PreFlightChecker {

    fun inspectGame(
        context: Context,
        game: GameEntity,
        runtimePacks: RuntimePackManager,
        hasExternalPluginOrContainer: Boolean
    ): PreFlightReport {
        val items = mutableListOf<PreFlightCheckItem>()
        val engine = EngineType.byId(game.engineTypeId)
        val root = File(game.rootPath)

        items += PreFlightCheckItem(
            "Execution Track (${engine.track.badge})",
            "WP-${engine.serialCode} • ${engine.track.label}",
            PreFlightStatus.READY
        )

        val hasAllFiles = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else true
        items += if (hasAllFiles) {
            PreFlightCheckItem("Storage Access", "All Files Access active (direct POSIX I/O).", PreFlightStatus.READY)
        } else {
            PreFlightCheckItem(
                "Scoped Storage Active",
                "Grant 'All Files Access' in Settings for fast reading of scripts & .rpa archives.",
                PreFlightStatus.WARNING
            )
        }

        if (!root.isDirectory) {
            items += PreFlightCheckItem(
                "Game Folder Missing",
                "Directory '${game.rootPath}' is missing or unreadable.",
                PreFlightStatus.BLOCKED
            )
        } else {
            when (engine) {
                EngineType.RENPY_8, EngineType.RENPY_7 -> {
                    val gDir = RenPyWebPackBuilder.findPosixGameDir(root)
                    if (gDir != null) {
                        val approxBytes = runCatching {
                            gDir.walkTopDown().maxDepth(3).filter { it.isFile }.sumOf { it.length() }
                        }.getOrDefault(0L)
                        val approxMb = approxBytes / (1024L * 1024L)
                        items += PreFlightCheckItem("Ren'Py Game Directory", "Verified '${gDir.name}/' (${approxMb} MB) on storage.", PreFlightStatus.READY)
                        if (approxMb > 150L && !hasExternalPluginOrContainer && !NativeRenPyActivity.isBundled()) {
                            items += PreFlightCheckItem(
                                "Large VN (${approxMb} MB) — Track B Recommended",
                                "Titles over 150 MB may trigger Android WebView OOM in Track A. Install the Track B Native ARM64 Ren'Py Plugin for instant ~2s boot.",
                                PreFlightStatus.WARNING
                            )
                        }
                    } else if (game.treeUri.isNotBlank()) {
                        items += PreFlightCheckItem("Ren'Py SAF Bridge", "Using Android SAF fallback (slower than POSIX).", PreFlightStatus.WARNING)
                    } else {
                        items += PreFlightCheckItem(
                            "Missing game/ Folder",
                            "No readable Ren'Py game/ directory found inside '${root.name}'.",
                            PreFlightStatus.BLOCKED
                        )
                    }
                    val hasPack = runtimePacks.getRuntimeDir(engine.pluginEngineId) != null ||
                        runtimePacks.getRuntimeDir(EngineType.RENPY_8.pluginEngineId) != null
                    items += if (NativeRenPyActivity.isBundled()) {
                        PreFlightCheckItem("Built-In Native ARM64 Ren'Py 8.6.1", "Embedded inside WinPlay — zero separate app, zero WebView OOM.", PreFlightStatus.READY)
                    } else if (hasPack || hasExternalPluginOrContainer) {
                        PreFlightCheckItem("Ren'Py Runtime", "Installed and ready to launch.", PreFlightStatus.READY)
                    } else {
                        PreFlightCheckItem(
                            "Ren'Py Engine Pack Required",
                            "Install 'Ren'Py 8.3 Instant Engine Pack' from the Engines tab.",
                            PreFlightStatus.BLOCKED
                        )
                    }
                }
                EngineType.RPG_MAKER_MV, EngineType.RPG_MAKER_MZ, EngineType.HTML5_WEB -> {
                    val entry = File(root, game.entryRelativePath)
                    items += if (entry.isFile) {
                        PreFlightCheckItem("Entry File", "Verified ${game.entryRelativePath}", PreFlightStatus.READY)
                    } else {
                        PreFlightCheckItem(
                            "Entry HTML Missing",
                            "Cannot read '${game.entryRelativePath}'. Grant All Files Access or re-import.",
                            PreFlightStatus.BLOCKED
                        )
                    }
                }
                EngineType.FLASH_SWF -> {
                    val swf = File(root, game.entryRelativePath)
                    items += if (swf.isFile) {
                        PreFlightCheckItem("SWF Binary", "Verified ${swf.name}", PreFlightStatus.READY)
                    } else {
                        PreFlightCheckItem("SWF Missing", "File '${game.entryRelativePath}' not found.", PreFlightStatus.BLOCKED)
                    }
                    val hasRuffle = runtimePacks.getRuntimeDir(EngineType.FLASH_SWF.pluginEngineId) != null
                    items += if (hasRuffle) {
                        PreFlightCheckItem("Offline Ruffle WASM", "Installed for 100% offline playback.", PreFlightStatus.READY)
                    } else {
                        PreFlightCheckItem("Ruffle Pack Optional", "Install Ruffle Offline Pack in Engines for offline play.", PreFlightStatus.WARNING)
                    }
                }
                else -> {
                    items += if (hasExternalPluginOrContainer) {
                        val label = if (engine.backend == ExecutionBackend.WINDOWS_HANDOFF) "Windows Container" else "Engine Plugin"
                        PreFlightCheckItem(label, "External runner detected and ready.", PreFlightStatus.READY)
                    } else {
                        PreFlightCheckItem(
                            "External Runner Needed",
                            "Install a compatible runtime in Engines or a Windows container (Winlator/GameHub).",
                            PreFlightStatus.WARNING
                        )
                    }
                }
            }
        }

        val freeMb = runCatching {
            StatFs(context.noBackupFilesDir.path).availableBytes / (1024L * 1024L)
        }.getOrDefault(512L)
        if (freeMb < 120L) {
            items += PreFlightCheckItem(
                "Low Internal Storage",
                "Only ${freeMb} MB free. Free up space for game packs and save backups.",
                PreFlightStatus.WARNING
            )
        }

        val overall = when {
            items.any { it.status == PreFlightStatus.BLOCKED } -> PreFlightStatus.BLOCKED
            items.any { it.status == PreFlightStatus.WARNING } -> PreFlightStatus.WARNING
            else -> PreFlightStatus.READY
        }
        return PreFlightReport(overall, items)
    }
}

object CoverArtExtractor {

    fun extractRealCoverArt(
        gameRoot: File,
        engineType: EngineType,
        coversDir: File,
        gameId: String,
        rpaReader: RpaVirtualReader? = null
    ): String? {
        coversDir.mkdirs()

        val looseCandidates = listOf(
            "cover.png", "cover.jpg", "cover.webp",
            "game/gui/main_menu.png", "game/gui/main_menu.jpg", "game/gui/main_menu.webp",
            "game/gui/game_menu.png", "game/gui/window_icon.png",
            "www/icon/icon.png", "icon/icon.png", "icon.png"
        )
        for (rel in looseCandidates) {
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
                    val out = File(coversDir, "${gameId}_title_cover.png")
                    out.writeBytes(decrypted)
                    return out.absolutePath
                }
            }
        }

        if (engineType == EngineType.RENPY_8 || engineType == EngineType.RENPY_7 || rpaReader != null) {
            val reader = rpaReader ?: run {
                val gDir = RenPyWebPackBuilder.findPosixGameDir(gameRoot)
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
                        return out.absolutePath
                    }
                }
            }
        }
        return null
    }
}

object DiagnosticExporter {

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
            appendLine("WinPlay Diagnostic Bundle v4.0.0")
            appendLine("Generated: $ts")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("RAM: ${mi.availMem / (1024 * 1024)} MB free / ${mi.totalMem / (1024 * 1024)} MB total")
            if (game != null) {
                appendLine("Game: ${game.title} (${game.engineTypeId} / ${game.engineVersion})")
                appendLine("Root: ${game.rootPath}")
                appendLine("Entry: ${game.entryRelativePath}")
            }
        }
        val consoleTxt = consoleLogs.joinToString("\n") { "[${it.level}] ${it.message}" }.ifBlank { "No console logs captured." }
        val networkTxt = networkLogs.joinToString("\n") {
            "HTTP ${it.statusCode} [${it.source}] ${it.latencyMs}ms ${it.bytes}B  ${it.path}"
        }.ifBlank { "No local HTTP traffic captured." }

        ZipOutputStream(BufferedOutputStream(FileOutputStream(outZip))).use { zos ->
            fun put(name: String, body: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(body.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put("device_info.txt", deviceInfo)
            put("console_log.txt", consoleTxt)
            put("network_waterfall.txt", networkTxt)
            put("system_audit.txt", auditReportText.ifBlank { "Run System Audit for full environment diagnostics." })
        }
        outZip
    }
}
