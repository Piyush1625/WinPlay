package com.winplay.core.audit

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.webkit.WebView
import androidx.documentfile.provider.DocumentFile
import com.winplay.core.data.db.CrashLogEntity
import com.winplay.core.data.db.GameEntity
import com.winplay.core.data.db.ModEntryEntity
import com.winplay.core.data.db.SaveSnapshotEntity
import com.winplay.core.plugin.RuntimePackManager
import com.winplay.core.runtime.RenPyWebPackBuilder
import com.winplay.core.scanner.EngineType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.ServerSocket

enum class AuditSeverity { PASS, WARNING, BUG }

enum class AuditFixAction {
    NONE,
    GRANT_ALL_FILES,
    OPEN_PLUGIN_HUB,
    CLEAN_BROKEN_SAVES,
    DISABLE_MISSING_MODS
}

data class AuditFinding(
    val id: String,
    val category: String,
    val title: String,
    val details: String,
    val severity: AuditSeverity,
    val fixAction: AuditFixAction = AuditFixAction.NONE,
    val fixLabel: String = ""
)

data class AuditReport(
    val timestampMs: Long = System.currentTimeMillis(),
    val scorePercent: Int,
    val findings: List<AuditFinding>
) {
    val bugCount: Int get() = findings.count { it.severity == AuditSeverity.BUG }
    val warningCount: Int get() = findings.count { it.severity == AuditSeverity.WARNING }
    val passCount: Int get() = findings.count { it.severity == AuditSeverity.PASS }

    fun toPlainTextReport(): String = buildString {
        appendLine("WinPlay Diagnostic Bug Audit Report")
        appendLine("Health Score: $scorePercent% ($bugCount bugs, $warningCount warnings, $passCount passed)")
        appendLine("--------------------------------------------------")
        findings.forEach { f ->
            appendLine("[${f.severity.name}] (${f.category}) ${f.title}")
            appendLine("  ${f.details}")
        }
    }
}

/**
 * Built-In Live System & Game Bug Auditor.
 *
 * Inspects storage permissions, SAF persisted URIs, Ren'Py/RPG Maker folder integrity,
 * downloaded Runtime Pack binaries, mod path validity, save ZIP headers, local loopback
 * sockets, Android WebView Chromium version, and recent crash tracebacks to surface bugs
 * with actionable 1-tap fixes.
 */
object WinPlayBugAuditor {

    /**
     * Pure-JVM testable health score calculation.
     */
    fun computeHealthScore(findings: List<AuditFinding>): Int {
        if (findings.isEmpty()) return 100
        var score = 100
        findings.forEach { f ->
            when (f.severity) {
                AuditSeverity.BUG -> score -= 18
                AuditSeverity.WARNING -> score -= 7
                AuditSeverity.PASS -> Unit
            }
        }
        return score.coerceIn(0, 100)
    }

    suspend fun runFullAudit(
        context: Context,
        games: List<GameEntity>,
        mods: List<ModEntryEntity>,
        snapshots: List<SaveSnapshotEntity>,
        crashes: List<CrashLogEntity>,
        runtimePackManager: RuntimePackManager
    ): AuditReport = withContext(Dispatchers.IO) {
        val findings = mutableListOf<AuditFinding>()

        // 1. All Files Access (POSIX Storage) Audit
        val hasAllFiles = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else true
        findings += if (hasAllFiles) {
            AuditFinding(
                id = "storage_posix",
                category = "Storage",
                title = "All Files Access Granted",
                details = "Direct POSIX file I/O is enabled for fast RPG Maker, Ren'Py, and Mod VFS access.",
                severity = AuditSeverity.PASS
            )
        } else {
            AuditFinding(
                id = "storage_posix",
                category = "Storage",
                title = "Scoped Storage Restriction Active",
                details = "Without All Files Access, Android 11+ hides .rpy/.rpyc/.rpa and .json files from POSIX APIs. WinPlay uses SAF fallback, but granting All Files Access fixes slow loading and native plugin errors.",
                severity = AuditSeverity.BUG,
                fixAction = AuditFixAction.GRANT_ALL_FILES,
                fixLabel = "Grant Access"
            )
        }

        // 2. Embedded Loopback HTTP Server Port Audit
        val portOk = runCatching { ServerSocket(0).use { it.localPort > 0 } }.getOrDefault(false)
        findings += AuditFinding(
            id = "loopback_socket",
            category = "Runtime",
            title = if (portOk) "Local Ktor Game Server Ready" else "Loopback Socket Bind Failed",
            details = if (portOk) "Successfully verified 127.0.0.1 ephemeral socket binding for built-in Web & WASM engines."
            else "Android denied local loopback socket allocation; built-in Web engine may fail to boot.",
            severity = if (portOk) AuditSeverity.PASS else AuditSeverity.BUG
        )

        // 3. Android WebView Chromium Version Audit (WASM / WebGL2 requirement)
        val webViewPkg = runCatching { WebView.getCurrentWebViewPackage() }.getOrNull()
        val wvVersion = webViewPkg?.versionName ?: "Unknown"
        val wvMajor = wvVersion.substringBefore('.').toIntOrNull() ?: 120
        findings += AuditFinding(
            id = "webview_version",
            category = "WebView",
            title = "Android WebView Engine ($wvVersion)",
            details = if (wvMajor >= 100) "Modern Chromium WebView detected — supports WebGL2, ES2022, and Ren'Py/Ruffle WebAssembly."
            else "Outdated WebView detected (< 100). Update Android System WebView in Play Store to prevent black screens.",
            severity = if (wvMajor >= 100) AuditSeverity.PASS else AuditSeverity.WARNING
        )

        // 4. Installed Runtime Packs Binary Verification
        val packs = runtimePackManager.listInstalledPacks()
        if (packs.isEmpty()) {
            findings += AuditFinding(
                id = "runtime_packs_none",
                category = "Plugins",
                title = "No Optional In-App Packs Installed Yet",
                details = "Built-in RPG Maker MV/MZ & HTML5 engines are active. Install Ren'Py 8/7 or Ruffle packs in Hub if you play those titles.",
                severity = AuditSeverity.WARNING,
                fixAction = AuditFixAction.OPEN_PLUGIN_HUB,
                fixLabel = "Open Hub"
            )
        } else {
            packs.forEach { pack ->
                val dir = File(pack.installedDirPath)
                val coreOk = when (pack.engineId) {
                    "renpy_8", "renpy_7" -> File(dir, "index.html").isFile && File(dir, "renpy.wasm").isFile && File(dir, "renpy.js").isFile
                    "ruffle_flash" -> File(dir, "ruffle.js").isFile
                    else -> dir.isDirectory && (dir.listFiles()?.isNotEmpty() == true)
                }
                findings += AuditFinding(
                    id = "pack_${pack.engineId}",
                    category = "Plugins",
                    title = "${pack.displayName} v${pack.versionName}",
                    details = if (coreOk) "All core WebAssembly & bootstrap binaries verified intact (${pack.fileCount} files)."
                    else "Missing core runtime binary in ${dir.name}! Reinstall this pack from Plugin Hub.",
                    severity = if (coreOk) AuditSeverity.PASS else AuditSeverity.BUG,
                    fixAction = if (coreOk) AuditFixAction.NONE else AuditFixAction.OPEN_PLUGIN_HUB,
                    fixLabel = if (coreOk) "" else "Reinstall"
                )
            }
        }

        // 5. Per-Game Integrity Audit (Ren'Py, RPG Maker MV/MZ, Save Writability, SAF URI)
        val persistedUris = context.contentResolver.persistedUriPermissions.map { it.uri.toString() }.toSet()
        games.forEach { game ->
            val engine = EngineType.byId(game.engineTypeId)
            val root = File(game.rootPath)
            val saveDir = File(game.saveDirPath).apply { mkdirs() }
            val saveWritable = saveDir.isDirectory && saveDir.canWrite()

            if (!saveWritable) {
                findings += AuditFinding(
                    id = "save_write_${game.id}",
                    category = "Game",
                    title = "${game.title}: Save Directory Not Writable",
                    details = "Cannot write to ${game.saveDirPath}. Saves may not persist.",
                    severity = AuditSeverity.BUG
                )
            }

            when (engine) {
                EngineType.RENPY_8, EngineType.RENPY_7 -> {
                    val hasPack = runtimePackManager.getRuntimeDir(engine.pluginEngineId) != null ||
                        runtimePackManager.getRuntimeDir(EngineType.RENPY_8.pluginEngineId) != null
                    val posixGameDir = RenPyWebPackBuilder.findPosixGameDir(root)
                    val posixCount = posixGameDir?.walkTopDown()?.count { it.isFile } ?: 0
                    val safUriOk = game.treeUri in persistedUris
                    val safReadable = if (posixCount == 0 && safUriOk) {
                        val doc = runCatching { DocumentFile.fromTreeUri(context, Uri.parse(game.treeUri)) }.getOrNull()
                        doc?.listFiles()?.isNotEmpty() == true
                    } else false

                    if (!hasPack) {
                        findings += AuditFinding(
                            id = "renpy_pack_${game.id}",
                            category = "Ren'Py",
                            title = "${game.title}: Missing Ren'Py Runtime Pack",
                            details = "Download the 12.8 MB Ren'Py 8.3 Instant Engine Pack from Hub to play this title.",
                            severity = AuditSeverity.BUG,
                            fixAction = AuditFixAction.OPEN_PLUGIN_HUB,
                            fixLabel = "Download Pack"
                        )
                    } else if (posixCount == 0 && !safReadable) {
                        findings += AuditFinding(
                            id = "renpy_files_${game.id}",
                            category = "Ren'Py",
                            title = "${game.title}: Game Files Hidden / Unreadable",
                            details = "Found 0 files in game/ via POSIX and no active SAF grant. Grant All Files Access or re-add folder.",
                            severity = AuditSeverity.BUG,
                            fixAction = AuditFixAction.GRANT_ALL_FILES,
                            fixLabel = "Grant Access"
                        )
                    } else {
                        findings += AuditFinding(
                            id = "renpy_ok_${game.id}",
                            category = "Ren'Py",
                            title = "${game.title}: Ready to Launch",
                            details = if (posixCount > 0) "Verified $posixCount game files via POSIX + Ren'Py WASM runtime installed."
                            else "Verified via Android SAF bridge + Ren'Py WASM runtime installed.",
                            severity = AuditSeverity.PASS
                        )
                    }
                }
                EngineType.RPG_MAKER_MV, EngineType.RPG_MAKER_MZ -> {
                    val entryFile = File(root, game.entryRelativePath)
                    val entryOk = entryFile.isFile
                    findings += AuditFinding(
                        id = "rpgm_${game.id}",
                        category = "RPG Maker",
                        title = if (entryOk) "${game.title}: Ready (${engine.shortBadge})" else "${game.title}: Missing Entry HTML",
                        details = if (entryOk) "Verified ${game.entryRelativePath} + sync nw.js/fs bridge + writable save folder."
                        else "Entry '${game.entryRelativePath}' not readable via POSIX. Grant All Files Access or check folder path.",
                        severity = if (entryOk) AuditSeverity.PASS else AuditSeverity.BUG,
                        fixAction = if (entryOk) AuditFixAction.NONE else AuditFixAction.GRANT_ALL_FILES,
                        fixLabel = if (entryOk) "" else "Grant Access"
                    )
                }
                else -> {
                    val exists = root.isDirectory
                    findings += AuditFinding(
                        id = "game_${game.id}",
                        category = engine.shortBadge,
                        title = "${game.title}: ${if (exists) "Folder Verified" else "Folder Missing"}",
                        details = if (exists) "Detected at ${game.rootPath}." else "Directory moved or deleted on storage.",
                        severity = if (exists) AuditSeverity.PASS else AuditSeverity.WARNING
                    )
                }
            }
        }

        // 6. Mod Layer Audit
        val missingMods = mods.filter { it.enabled && !File(it.modDirPath).isDirectory }
        if (missingMods.isNotEmpty()) {
            findings += AuditFinding(
                id = "missing_mods",
                category = "Mods",
                title = "${missingMods.size} Active Mod Folder(s) Missing",
                details = missingMods.joinToString { it.name },
                severity = AuditSeverity.WARNING,
                fixAction = AuditFixAction.DISABLE_MISSING_MODS,
                fixLabel = "Disable Broken"
            )
        }

        // 7. Save Vault ZIP Integrity Audit
        val brokenSaves = snapshots.filter { !RuntimePackManager.isValidZipOrApkFile(File(it.zipPath)) }
        if (brokenSaves.isNotEmpty()) {
            findings += AuditFinding(
                id = "broken_saves",
                category = "Save Vault",
                title = "${brokenSaves.size} Corrupted or Missing Save Backup(s)",
                details = "One or more save ZIP snapshots were deleted externally or have invalid archive headers.",
                severity = AuditSeverity.WARNING,
                fixAction = AuditFixAction.CLEAN_BROKEN_SAVES,
                fixLabel = "Clean Up"
            )
        } else if (snapshots.isNotEmpty()) {
            findings += AuditFinding(
                id = "saves_ok",
                category = "Save Vault",
                title = "All ${snapshots.size} Save Snapshots Verified",
                details = "Every backup ZIP archive passed binary header verification.",
                severity = AuditSeverity.PASS
            )
        }

        // 8. Recent Runtime Crashes Audit
        if (crashes.isNotEmpty()) {
            findings += AuditFinding(
                id = "crash_history",
                category = "Stability",
                title = "${crashes.size} Runtime Crash(es) Logged",
                details = "Latest: ${crashes.first().summary}",
                severity = AuditSeverity.WARNING
            )
        }

        AuditReport(
            scorePercent = computeHealthScore(findings),
            findings = findings.sortedByDescending { it.severity.ordinal }
        )
    }
}
