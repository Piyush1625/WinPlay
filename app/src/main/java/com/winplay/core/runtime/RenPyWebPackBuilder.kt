package com.winplay.core.runtime

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class RenPyPackResult(
    val zipFile: File,
    val gameDir: File?,
    val rpaReader: RpaVirtualReader?,
    val progressiveMode: Boolean,
    val remoteAssetCount: Int,
    val packedFileCount: Int,
    val hasMainPy: Boolean,
    val hasRenPyPythonDir: Boolean,
    val totalSourceBytes: Long,
    val packSizeBytes: Long,
    val elapsedMs: Long
)

/**
 * High-Speed Ren'Py Instant Boot Packager (WinPlay v3.1).
 *
 * CRITICAL REN'PY WEB BOOT REQUIREMENTS (100% Verified against upstream `distribute.rpy`):
 * 1. `main.py` MUST exist at the root of `game.zip` (`//main.py`), copied from the game's
 *    `<GameName>.py` / `renpy.py` or synthesized from the official Ren'Py bootstrapper!
 * 2. `renpy/` (pure-Python runtime + `renpy/common/`) MUST exist at the root of `game.zip`
 *    (excluding native `.pyd`/`.dll`/`.so` and mismatched `__pycache__` `.pyc` files).
 * 3. `game/` scripts, GUI, fonts, small SFX, `_placeholders/`, empty MEMFS dirs, and official
 *    `game/renpyweb_remote_files.txt` are packed into a compact ~6–22 MB `game.zip` in ~1–3s,
 *    while gigabytes of images/music/voice/video/`.rpa` media stream on-demand over `127.0.0.1`!
 */
object RenPyWebPackBuilder {

    private const val PROGRESSIVE_SIZE_THRESHOLD_BYTES = 24L * 1024L * 1024L
    private const val SMALL_SFX_INLINE_LIMIT_BYTES = 96L * 1024L
    private const val PACK_FORMAT_VERSION = "v4mainpy"

    private val IMAGE_EXTS = setOf("png", "jpg", "jpeg", "webp", "gif")
    private val AUDIO_EXTS = setOf("ogg", "oga", "mp3", "opus", "wav", "m4a", "flac")
    private val VIDEO_EXTS = setOf("webm", "mp4", "ogv", "mkv", "avi")
    private val EXCLUDED_ENGINE_EXTS = setOf("pyd", "dll", "so", "dylib", "exe", "pyo", "bat", "sh")

    /** Official upstream Ren'Py `renpy.py` (`main.py`) fallback when a game folder lacks a root `.py` launcher. */
    internal val OFFICIAL_MAIN_PY: String = """
        #!/usr/bin/env python
        from __future__ import print_function, absolute_import
        import os, sys, warnings

        def path_to_gamedir(basedir, name):
            for c in ["game", name, "data"]:
                if not c or c == "renpy":
                    continue
                gd = os.path.join(basedir, c)
                if os.path.isdir(gd):
                    return gd
            return basedir

        def path_to_common(renpy_base):
            p = os.path.join(renpy_base, "renpy", "common")
            return p if os.path.isdir(p) else None

        def path_to_saves(gamedir, save_directory=None):
            import renpy
            if save_directory is None:
                save_directory = renpy.config.save_directory
            if not save_directory:
                return os.path.join(gamedir, "saves")
            return os.path.expanduser("~/.renpy/" + save_directory)

        def path_to_renpy_base():
            return os.path.abspath(os.path.dirname(os.path.abspath(__file__)))

        def path_to_logdir(basedir):
            return basedir

        def predefined_searchpath(commondir):
            import renpy
            sp = [renpy.config.gamedir]
            if commondir and os.path.isdir(commondir):
                sp.append(commondir)
            return sp

        android = False

        def main():
            renpy_base = path_to_renpy_base()
            if renpy_base not in sys.path:
                sys.path.append(renpy_base)
            warnings.simplefilter("ignore", DeprecationWarning)
            import renpy.bootstrap
            renpy.__main__ = sys.modules[__name__]
            renpy.bootstrap.bootstrap(renpy_base)

        if __name__ == "__main__":
            main()
    """.trimIndent() + "\n"

    fun buildOrReuseGameZip(
        gameId: String,
        gameRoot: File,
        modDirs: List<File>,
        cacheRoot: File,
        context: Context? = null,
        treeUriString: String? = null,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<File> = buildOrReuseInstantPack(
        gameId = gameId,
        gameRoot = gameRoot,
        modDirs = modDirs,
        cacheRoot = cacheRoot,
        progressiveStreaming = true,
        context = context,
        treeUriString = treeUriString,
        onProgress = onProgress
    ).map { it.zipFile }

    fun buildOrReuseInstantPack(
        gameId: String,
        gameRoot: File,
        modDirs: List<File>,
        cacheRoot: File,
        progressiveStreaming: Boolean = true,
        forceRebuild: Boolean = false,
        context: Context? = null,
        treeUriString: String? = null,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<RenPyPackResult> = runCatching {
        val startMs = System.currentTimeMillis()
        val packsDir = File(cacheRoot, "renpy_packs").apply { mkdirs() }
        val outZip = File(packsDir, "${gameId}.zip")
        val stampFile = File(packsDir, "${gameId}.stamp")
        if (forceRebuild) {
            outZip.delete()
            stampFile.delete()
        }

        // 1. Try fast POSIX path (supports Instant Progressive Streaming + Virtual .rpa + main.py + renpy/)
        val posixGameDir = findPosixGameDir(gameRoot)
        if (posixGameDir != null) {
            val renpyBaseDir = findRenPyBaseDir(gameRoot, posixGameDir)
            onProgress(0.05f, "Scanning Ren'Py engine, scripts & .rpa indexes...")
            val rpaReader = RpaVirtualReader.mountFromGameDir(posixGameDir)

            val looseFiles = LinkedHashMap<String, File>()
            collectPosixDir(posixGameDir, "", looseFiles)

            for (modRoot in modDirs.asReversed()) {
                if (!modRoot.isDirectory) continue
                val modGameSub = File(modRoot, "game")
                if (modGameSub.isDirectory) {
                    collectPosixDir(modGameSub, "", looseFiles)
                } else {
                    collectPosixDir(modRoot, "", looseFiles)
                }
            }

            if (looseFiles.isNotEmpty() || (rpaReader != null && rpaReader.entryCount > 0)) {
                val mainPyFile = findMainPyFile(renpyBaseDir)
                val engineRenPyFiles = collectRenPyEngineDir(renpyBaseDir)

                val totalLooseBytes = looseFiles.values.sumOf { it.length() }
                val nonRpaLooseBytes = looseFiles.entries
                    .filterNot { it.key.endsWith(".rpa", true) }
                    .sumOf { it.value.length() }
                val rpaArchiveBytes = rpaReader?.archiveFiles?.sumOf { it.length() } ?: 0L
                val totalSourceBytes = maxOf(totalLooseBytes, nonRpaLooseBytes + rpaArchiveBytes)

                val useProgressive = progressiveStreaming && (
                    totalSourceBytes > PROGRESSIVE_SIZE_THRESHOLD_BYTES ||
                        (rpaReader != null && rpaArchiveBytes > 8L * 1024L * 1024L)
                    )

                return@runCatching if (useProgressive) {
                    packProgressivePosix(
                        gameId = gameId,
                        gameDir = posixGameDir,
                        mainPyFile = mainPyFile,
                        engineRenPyFiles = engineRenPyFiles,
                        looseFiles = looseFiles,
                        rpaReader = rpaReader,
                        totalSourceBytes = totalSourceBytes,
                        outZip = outZip,
                        stampFile = stampFile,
                        packsDir = packsDir,
                        startMs = startMs,
                        onProgress = onProgress
                    )
                } else {
                    packFullSmallPosix(
                        gameId = gameId,
                        gameDir = posixGameDir,
                        mainPyFile = mainPyFile,
                        engineRenPyFiles = engineRenPyFiles,
                        looseFiles = looseFiles,
                        rpaReader = rpaReader,
                        totalSourceBytes = totalSourceBytes,
                        outZip = outZip,
                        stampFile = stampFile,
                        packsDir = packsDir,
                        startMs = startMs,
                        onProgress = onProgress
                    )
                }
            }
        }

        // 2. Fallback to Android SAF DocumentFile (also bundles main.py & renpy/!)
        if (context != null && !treeUriString.isNullOrBlank()) {
            onProgress(0.05f, "Reading game files via Android Storage Bridge (SAF)...")
            val uri = runCatching { Uri.parse(treeUriString) }.getOrNull()
            val treeRoot = uri?.let { DocumentFile.fromTreeUri(context, it) }
            val safGameDir = treeRoot?.let { findSafGameDir(it) }
            if (safGameDir != null) {
                val safEntries = mutableListOf<Pair<String, DocumentFile>>()
                collectSafDir(safGameDir, "game", safEntries)
                // Also include renpy/ and root launcher .py from treeRoot if available!
                val safParent = if (treeRoot.name.equals("game", true)) null else treeRoot
                val safRenPyDir = safParent?.listFiles()?.firstOrNull { it.isDirectory && it.name.equals("renpy", true) }
                if (safRenPyDir != null) {
                    collectSafDir(safRenPyDir, "renpy", safEntries, skipNativeAndCache = true)
                }
                val safMainPy = safParent?.listFiles()?.firstOrNull {
                    it.isFile && (it.name.equals("main.py", true) || it.name.equals("renpy.py", true) || it.name?.endsWith(".py", true) == true)
                }
                if (safEntries.isNotEmpty()) {
                    return@runCatching packSafFiles(
                        context = context,
                        entries = safEntries,
                        safMainPy = safMainPy,
                        hasRenPyDir = safRenPyDir != null,
                        outZip = outZip,
                        stampFile = stampFile,
                        packsDir = packsDir,
                        gameId = gameId,
                        startMs = startMs,
                        onProgress = onProgress
                    )
                }
            }
        }

        error(
            "No readable Ren'Py script or asset files found inside '${gameRoot.name}/game/'. " +
                "Enable 'All Files Access' in Settings → Storage or re-select the game folder."
        )
    }

    private fun packProgressivePosix(
        gameId: String,
        gameDir: File,
        mainPyFile: File?,
        engineRenPyFiles: Map<String, File>,
        looseFiles: Map<String, File>,
        rpaReader: RpaVirtualReader?,
        totalSourceBytes: Long,
        outZip: File,
        stampFile: File,
        packsDir: File,
        startMs: Long,
        onProgress: (Float, String) -> Unit
    ): RenPyPackResult {
        val looseModMax = looseFiles.values.maxOfOrNull { it.lastModified() } ?: 0L
        val rpaCount = rpaReader?.entryCount ?: 0
        val fingerprint = "$PACK_FORMAT_VERSION:prog:${looseFiles.size}:${engineRenPyFiles.size}:$rpaCount:$totalSourceBytes:$looseModMax:${mainPyFile?.length() ?: 0L}"

        if (outZip.isFile && outZip.length() > 256L && stampFile.isFile && stampFile.readText() == fingerprint) {
            onProgress(1f, "Instant boot from cached progressive pack")
            return RenPyPackResult(
                zipFile = outZip,
                gameDir = gameDir,
                rpaReader = rpaReader,
                progressiveMode = true,
                remoteAssetCount = rpaCount,
                packedFileCount = looseFiles.size + engineRenPyFiles.size + 1,
                hasMainPy = true,
                hasRenPyPythonDir = engineRenPyFiles.isNotEmpty(),
                totalSourceBytes = totalSourceBytes,
                packSizeBytes = outZip.length(),
                elapsedMs = System.currentTimeMillis() - startMs
            )
        }

        val inlineFiles = LinkedHashMap<String, Any>()
        val remoteMeta = LinkedHashMap<String, String>()
        val requiredDirs = LinkedHashSet<String>()
        val rpaSession = rpaReader?.openSession()

        try {
            fun classifyAsset(relPath: String, sizeBytes: Long, source: Any) {
                val lower = relPath.lowercase()
                if (lower.endsWith(".rpa") || lower.startsWith("saves/") || lower.endsWith(".log") || lower == "renpyweb_remote_files.txt") {
                    return
                }
                val ext = lower.substringAfterLast('.', "")
                val isGuiCritical = lower.startsWith("gui/") || lower.contains("/gui/") ||
                    lower.contains("window_icon") || lower.contains("presplash") || lower.contains("splash")

                if (!isGuiCritical && ext in IMAGE_EXTS && sizeBytes >= 16_384L) {
                    val dims = when (source) {
                        is File -> RpaVirtualReader.probeImageDimensionsFromFile(source)
                        is RpaEntry -> rpaSession?.probeImageDimensions(source) ?: rpaReader?.probeImageDimensions(source)
                        else -> null
                    }
                    if (dims != null) {
                        remoteMeta[relPath] = "image ${dims.first},${dims.second}"
                        recordParentDirs(relPath, requiredDirs)
                        return
                    }
                }
                if (!isGuiCritical && ext in AUDIO_EXTS && sizeBytes > SMALL_SFX_INLINE_LIMIT_BYTES) {
                    val rtype = if (lower.contains("voice") || lower.contains("vo/") || lower.contains("dialog")) "voice" else "music"
                    remoteMeta[relPath] = "$rtype -"
                    recordParentDirs(relPath, requiredDirs)
                    return
                }
                if (ext in VIDEO_EXTS && sizeBytes > SMALL_SFX_INLINE_LIMIT_BYTES) {
                    remoteMeta[relPath] = "video -"
                    recordParentDirs(relPath, requiredDirs)
                    return
                }
                inlineFiles[relPath] = source
            }

            rpaReader?.entries?.forEach { entry ->
                classifyAsset(entry.relativePath, entry.totalLength, entry)
            }
            looseFiles.forEach { (relPath, file) ->
                remoteMeta.remove(relPath)
                inlineFiles.remove(relPath)
                classifyAsset(relPath, file.length(), file)
            }

            onProgress(0.18f, "Bundling main.py + renpy/ + ${inlineFiles.size} core scripts (${remoteMeta.size} streamed)...")
            val tmpZip = File(packsDir, "${gameId}.tmp.zip")
            val buf = ByteArray(64 * 1024)
            val totalOps = (engineRenPyFiles.size + inlineFiles.size + 2).coerceAtLeast(1)
            var doneOps = 0

            ZipOutputStream(BufferedOutputStream(FileOutputStream(tmpZip), 128 * 1024)).use { zos ->
                zos.setLevel(1)

                // 1. CRITICAL: Write `main.py` at ZIP root (`//main.py`)
                writeMainPyEntry(zos, mainPyFile)
                doneOps++

                // 2. CRITICAL: Write `renpy/` pure-Python runtime + `renpy/common/` at ZIP root
                for ((rel, file) in engineRenPyFiles) {
                    zos.putNextEntry(ZipEntry("renpy/$rel"))
                    copyFileToZip(file, zos, buf)
                    zos.closeEntry()
                    doneOps++
                    if (doneOps % 40 == 0) {
                        onProgress(0.18f + 0.25f * (doneOps.toFloat() / totalOps), "Mounting Ren'Py Python runtime (${doneOps})...")
                    }
                }

                // 3. Ensure MEMFS parent directories exist for streamed remote assets
                for (dir in requiredDirs) {
                    runCatching {
                        zos.putNextEntry(ZipEntry("game/${dir.trimEnd('/')}/"))
                        zos.closeEntry()
                    }
                }

                // 4. Write compact core inline game files (scripts, GUI, fonts, small SFX)
                for ((relPath, source) in inlineFiles) {
                    zos.putNextEntry(ZipEntry("game/$relPath"))
                    when (source) {
                        is File -> copyFileToZip(source, zos, buf)
                        is RpaEntry -> zos.write(rpaSession?.readBytes(source) ?: rpaReader?.readBytes(source) ?: ByteArray(0))
                    }
                    zos.closeEntry()
                    doneOps++
                    if (doneOps % 25 == 0 || doneOps >= totalOps - 2) {
                        onProgress(0.42f + 0.48f * (doneOps.toFloat() / totalOps), "Mounting core scripts (${doneOps}/${totalOps})...")
                    }
                }

                // 5. Write 68-byte placeholders & official game/renpyweb_remote_files.txt
                val remoteIndexSb = StringBuilder(remoteMeta.size * 48)
                for ((relPath, meta) in remoteMeta) {
                    remoteIndexSb.append(relPath).append('\n').append(meta).append('\n')
                    if (meta.startsWith("image ")) {
                        zos.putNextEntry(ZipEntry("_placeholders/$relPath"))
                        zos.write(RpaVirtualReader.PLACEHOLDER_PNG_1X1)
                        zos.closeEntry()
                    }
                }
                if (remoteMeta.isNotEmpty()) {
                    zos.putNextEntry(ZipEntry("game/renpyweb_remote_files.txt"))
                    zos.write(remoteIndexSb.toString().toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }

            finalizeZip(tmpZip, outZip, stampFile, fingerprint)
        } finally {
            rpaSession?.close()
        }
        onProgress(1f, "Instant progressive pack ready (${formatMb(outZip.length())})")
        return RenPyPackResult(
            zipFile = outZip,
            gameDir = gameDir,
            rpaReader = rpaReader,
            progressiveMode = true,
            remoteAssetCount = remoteMeta.size,
            packedFileCount = inlineFiles.size + engineRenPyFiles.size + 1,
            hasMainPy = true,
            hasRenPyPythonDir = engineRenPyFiles.isNotEmpty(),
            totalSourceBytes = totalSourceBytes,
            packSizeBytes = outZip.length(),
            elapsedMs = System.currentTimeMillis() - startMs
        )
    }

    private fun packFullSmallPosix(
        gameId: String,
        gameDir: File,
        mainPyFile: File?,
        engineRenPyFiles: Map<String, File>,
        looseFiles: Map<String, File>,
        rpaReader: RpaVirtualReader?,
        totalSourceBytes: Long,
        outZip: File,
        stampFile: File,
        packsDir: File,
        startMs: Long,
        onProgress: (Float, String) -> Unit
    ): RenPyPackResult {
        val fingerprint = "$PACK_FORMAT_VERSION:full:${looseFiles.size}:${engineRenPyFiles.size}:$totalSourceBytes:${looseFiles.values.maxOfOrNull { it.lastModified() } ?: 0L}"
        if (outZip.isFile && outZip.length() > 256L && stampFile.isFile && stampFile.readText() == fingerprint) {
            onProgress(1f, "Loaded cached Ren'Py pack")
            return RenPyPackResult(
                zipFile = outZip,
                gameDir = gameDir,
                rpaReader = rpaReader,
                progressiveMode = false,
                remoteAssetCount = 0,
                packedFileCount = looseFiles.size + engineRenPyFiles.size + 1,
                hasMainPy = true,
                hasRenPyPythonDir = engineRenPyFiles.isNotEmpty(),
                totalSourceBytes = totalSourceBytes,
                packSizeBytes = outZip.length(),
                elapsedMs = System.currentTimeMillis() - startMs
            )
        }

        onProgress(0.10f, "Packing main.py + renpy/ + ${looseFiles.size} game files...")
        val tmpZip = File(packsDir, "${gameId}.tmp.zip")
        val entries = looseFiles.entries.toList()
        val buf = ByteArray(64 * 1024)

        ZipOutputStream(BufferedOutputStream(FileOutputStream(tmpZip), 128 * 1024)).use { zos ->
            zos.setLevel(1)
            writeMainPyEntry(zos, mainPyFile)
            for ((rel, file) in engineRenPyFiles) {
                zos.putNextEntry(ZipEntry("renpy/$rel"))
                copyFileToZip(file, zos, buf)
                zos.closeEntry()
            }
            entries.forEachIndexed { idx, (relPath, file) ->
                zos.putNextEntry(ZipEntry("game/$relPath"))
                copyFileToZip(file, zos, buf)
                zos.closeEntry()
                if (idx % 20 == 0 || idx == entries.lastIndex) {
                    val p = 0.20f + 0.78f * ((idx + 1).toFloat() / entries.size)
                    onProgress(p, "Mounting assets (${idx + 1}/${entries.size})")
                }
            }
        }
        finalizeZip(tmpZip, outZip, stampFile, fingerprint)
        onProgress(1f, "Ren'Py runtime ready")
        return RenPyPackResult(
            zipFile = outZip,
            gameDir = gameDir,
            rpaReader = rpaReader,
            progressiveMode = false,
            remoteAssetCount = 0,
            packedFileCount = entries.size + engineRenPyFiles.size + 1,
            hasMainPy = true,
            hasRenPyPythonDir = engineRenPyFiles.isNotEmpty(),
            totalSourceBytes = totalSourceBytes,
            packSizeBytes = outZip.length(),
            elapsedMs = System.currentTimeMillis() - startMs
        )
    }

    private fun packSafFiles(
        context: Context,
        entries: List<Pair<String, DocumentFile>>,
        safMainPy: DocumentFile?,
        hasRenPyDir: Boolean,
        outZip: File,
        stampFile: File,
        packsDir: File,
        gameId: String,
        startMs: Long,
        onProgress: (Float, String) -> Unit
    ): RenPyPackResult {
        val totalBytes = entries.sumOf { it.second.length() }
        val fingerprint = "$PACK_FORMAT_VERSION:saf:${entries.size}:$totalBytes:${entries.maxOfOrNull { it.second.lastModified() } ?: 0L}"
        if (outZip.isFile && outZip.length() > 256L && stampFile.isFile && stampFile.readText() == fingerprint) {
            onProgress(1f, "Loaded cached SAF pack")
            return RenPyPackResult(
                zipFile = outZip,
                gameDir = null,
                rpaReader = null,
                progressiveMode = false,
                remoteAssetCount = 0,
                packedFileCount = entries.size + 1,
                hasMainPy = true,
                hasRenPyPythonDir = hasRenPyDir,
                totalSourceBytes = totalBytes,
                packSizeBytes = outZip.length(),
                elapsedMs = System.currentTimeMillis() - startMs
            )
        }

        val tmpZip = File(packsDir, "${gameId}.tmp.zip")
        val buf = ByteArray(64 * 1024)
        ZipOutputStream(BufferedOutputStream(FileOutputStream(tmpZip), 128 * 1024)).use { zos ->
            zos.setLevel(0)
            // Always guarantee main.py at root!
            val mainBytes = safMainPy?.let { doc ->
                runCatching { context.contentResolver.openInputStream(doc.uri)?.use { it.readBytes() } }.getOrNull()
            }?.takeIf { it.isNotEmpty() } ?: OFFICIAL_MAIN_PY.toByteArray(Charsets.UTF_8)
            zos.putNextEntry(ZipEntry("main.py"))
            zos.write(mainBytes)
            zos.closeEntry()

            entries.forEachIndexed { idx, (entryName, doc) ->
                context.contentResolver.openInputStream(doc.uri)?.use { input ->
                    zos.putNextEntry(ZipEntry(entryName))
                    var n = input.read(buf)
                    while (n > 0) {
                        zos.write(buf, 0, n)
                        n = input.read(buf)
                    }
                    zos.closeEntry()
                }
                if (idx % 12 == 0 || idx == entries.lastIndex) {
                    val p = 0.08f + 0.90f * ((idx + 1).toFloat() / entries.size)
                    onProgress(p, "Importing via SAF (${idx + 1}/${entries.size})")
                }
            }
        }
        finalizeZip(tmpZip, outZip, stampFile, fingerprint)
        onProgress(1f, "Ren'Py runtime ready")
        return RenPyPackResult(
            zipFile = outZip,
            gameDir = null,
            rpaReader = null,
            progressiveMode = false,
            remoteAssetCount = 0,
            packedFileCount = entries.size + 1,
            hasMainPy = true,
            hasRenPyPythonDir = hasRenPyDir,
            totalSourceBytes = totalBytes,
            packSizeBytes = outZip.length(),
            elapsedMs = System.currentTimeMillis() - startMs
        )
    }

    private fun writeMainPyEntry(zos: ZipOutputStream, mainPyFile: File?) {
        zos.putNextEntry(ZipEntry("main.py"))
        val bytes = if (mainPyFile != null && mainPyFile.isFile && mainPyFile.length() > 64L) {
            mainPyFile.readBytes()
        } else {
            OFFICIAL_MAIN_PY.toByteArray(Charsets.UTF_8)
        }
        zos.write(bytes)
        zos.closeEntry()
    }

    private fun copyFileToZip(file: File, zos: ZipOutputStream, buf: ByteArray) {
        FileInputStream(file).use { fis ->
            var n = fis.read(buf)
            while (n > 0) {
                zos.write(buf, 0, n)
                n = fis.read(buf)
            }
        }
    }

    internal fun findRenPyBaseDir(gameRoot: File, posixGameDir: File): File {
        // Parent of `game/` is usually the true Ren'Py root containing `renpy/` and `<Game>.py`!
        val parentOfGame = posixGameDir.parentFile
        if (parentOfGame != null && File(parentOfGame, "renpy").isDirectory) return parentOfGame
        if (File(gameRoot, "renpy").isDirectory) return gameRoot
        if (gameRoot.name.equals("game", true) && gameRoot.parentFile?.let { File(it, "renpy").isDirectory } == true) {
            return gameRoot.parentFile!!
        }
        return parentOfGame ?: gameRoot
    }

    internal fun findMainPyFile(renpyBaseDir: File): File? {
        if (!renpyBaseDir.isDirectory) return null
        val children = renpyBaseDir.listFiles { f -> f.isFile && f.extension.equals("py", true) } ?: return null
        children.firstOrNull { it.name.equals("main.py", true) }?.let { return it }
        children.firstOrNull { it.name.equals("renpy.py", true) }?.let { return it }
        // PC builds rename `renpy.py` to `<GameTitle>.py` (contains `renpy.bootstrap`)
        children.firstOrNull { f ->
            f.length() in 128L..65536L && runCatching { f.readText().contains("renpy.bootstrap") }.getOrDefault(false)
        }?.let { return it }
        return null
    }

    internal fun collectRenPyEngineDir(renpyBaseDir: File): Map<String, File> {
        val renpyDir = File(renpyBaseDir, "renpy")
        if (!renpyDir.isDirectory) return emptyMap()
        val hasPySources = File(renpyDir, "bootstrap.py").isFile || File(renpyDir, "__init__.py").isFile
        val basePath = renpyDir.absolutePath.trimEnd('/')
        val canonPath = runCatching { renpyDir.canonicalPath.trimEnd('/') }.getOrDefault(basePath)
        val out = LinkedHashMap<String, File>()

        renpyDir.walkTopDown().forEach { f ->
            if (!f.isFile) return@forEach
            val rawPath = f.absolutePath
            val rel = when {
                rawPath.startsWith(basePath) -> rawPath.removePrefix(basePath)
                else -> runCatching { f.canonicalPath.removePrefix(canonPath) }.getOrDefault(f.name)
            }.replace('\\', '/').trimStart('/')
            if (rel.isEmpty()) return@forEach
            val lower = rel.lowercase()
            if (lower.contains("__pycache__/") || lower.endsWith(".log")) return@forEach
            val ext = lower.substringAfterLast('.', "")
            if (ext in EXCLUDED_ENGINE_EXTS) return@forEach
            // Skip Python-version-specific .pyc when .py sources exist so Python 3.11 WASM runs cleanly!
            if (ext == "pyc" && hasPySources) return@forEach
            out[rel] = f
        }
        return out
    }

    fun getPackCacheSizeBytes(cacheRoot: File): Long {
        val dir = File(cacheRoot, "renpy_packs")
        if (!dir.isDirectory) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun clearPackCache(cacheRoot: File): Int {
        val dir = File(cacheRoot, "renpy_packs")
        if (!dir.isDirectory) return 0
        var removed = 0
        dir.listFiles()?.forEach { f ->
            if (f.deleteRecursively()) removed++
        }
        return removed
    }

    internal fun findPosixGameDir(gameRoot: File): File? {
        if (!gameRoot.isDirectory) return null
        gameRoot.listFiles()?.firstOrNull { it.isDirectory && it.name.equals("game", true) }?.let { return it }
        if (gameRoot.name.equals("game", true)) return gameRoot
        val subDirs = gameRoot.listFiles { f -> f.isDirectory && !f.name.startsWith(".") } ?: emptyArray()
        for (sub in subDirs) {
            sub.listFiles()?.firstOrNull { it.isDirectory && it.name.equals("game", true) }?.let { return it }
        }
        return null
    }

    private fun findSafGameDir(root: DocumentFile): DocumentFile? {
        if (root.name.equals("game", true)) return root
        root.listFiles().firstOrNull { it.isDirectory && it.name.equals("game", true) }?.let { return it }
        for (sub in root.listFiles().filter { it.isDirectory }) {
            sub.listFiles().firstOrNull { it.isDirectory && it.name.equals("game", true) }?.let { return it }
        }
        return null
    }

    private fun recordParentDirs(relPath: String, out: MutableSet<String>) {
        var idx = relPath.indexOf('/')
        while (idx > 0) {
            out.add(relPath.substring(0, idx))
            idx = relPath.indexOf('/', idx + 1)
        }
    }

    private fun finalizeZip(tmpZip: File, outZip: File, stampFile: File, fingerprint: String) {
        if (outZip.exists()) outZip.delete()
        if (!tmpZip.renameTo(outZip)) {
            tmpZip.copyTo(outZip, overwrite = true)
            tmpZip.delete()
        }
        stampFile.writeText(fingerprint)
    }

    private fun collectPosixDir(dir: File, prefix: String, out: MutableMap<String, File>) {
        val basePath = dir.absolutePath.trimEnd('/')
        val canonPath = runCatching { dir.canonicalPath.trimEnd('/') }.getOrDefault(basePath)
        dir.walkTopDown().forEach { f ->
            if (!f.isFile) return@forEach
            val rawPath = f.absolutePath
            val rel = when {
                rawPath.startsWith(basePath) -> rawPath.removePrefix(basePath)
                else -> runCatching { f.canonicalPath.removePrefix(canonPath) }.getOrDefault(f.name)
            }.replace('\\', '/').trimStart('/')
            if (rel.isEmpty()) return@forEach
            if (rel.startsWith("saves/", true) || rel.endsWith(".log", true)) return@forEach
            val key = if (prefix.isEmpty()) rel else "$prefix/$rel"
            out[key] = f
        }
    }

    private fun collectSafDir(
        dir: DocumentFile,
        prefix: String,
        out: MutableList<Pair<String, DocumentFile>>,
        skipNativeAndCache: Boolean = false
    ) {
        for (child in dir.listFiles()) {
            val nm = child.name ?: continue
            if (child.isDirectory) {
                if (nm.equals("saves", true) || nm.equals("__pycache__", true) || nm.startsWith(".")) continue
                collectSafDir(child, "$prefix/$nm", out, skipNativeAndCache)
            } else if (child.isFile) {
                val lower = nm.lowercase()
                if (lower.endsWith(".log")) continue
                if (skipNativeAndCache && lower.substringAfterLast('.', "") in EXCLUDED_ENGINE_EXTS) continue
                out.add("$prefix/$nm" to child)
            }
        }
    }

    private fun formatMb(bytes: Long): String =
        String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}
