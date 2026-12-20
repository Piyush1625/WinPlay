package com.winplay.core.runtime

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Packages a local Ren'Py game folder (plus any active non-destructive Mod layers)
 * into a fast, zero-compression (`STORED`) `game.zip` consumed by the official Ren'Py
 * WebAssembly runtime (`renpy-pre.js` -> `fetch('game.zip')`).
 *
 * Dual-Path Resilient Strategy:
 * 1. Tries direct high-speed POSIX `File` traversal (requires All Files Access on Android 11+).
 * 2. If Android Scoped Storage hides `.rpy`/`.rpyc`/`.rpa` from POSIX `File` (0 files found),
 *    automatically falls back to Android SAF (`DocumentFile.fromTreeUri`) using the persisted
 *    folder URI so Ren'Py games ALWAYS package and boot even without All Files Access!
 */
object RenPyWebPackBuilder {

    fun buildOrReuseGameZip(
        gameId: String,
        gameRoot: File,
        modDirs: List<File>,
        cacheRoot: File,
        context: Context? = null,
        treeUriString: String? = null,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<File> = runCatching {
        val packsDir = File(cacheRoot, "renpy_packs").apply { mkdirs() }
        val outZip = File(packsDir, "${gameId}.zip")
        val stampFile = File(packsDir, "${gameId}.stamp")

        // 1. Try fast POSIX collection first
        val posixGameDir = findPosixGameDir(gameRoot)
        val mergedPosix = LinkedHashMap<String, File>()
        if (posixGameDir != null) {
            collectPosixDir(posixGameDir, "game", mergedPosix)
            for (modRoot in modDirs.asReversed()) {
                if (!modRoot.isDirectory) continue
                val modGameSub = File(modRoot, "game")
                if (modGameSub.isDirectory) {
                    collectPosixDir(modGameSub, "game", mergedPosix)
                } else {
                    collectPosixDir(modRoot, "game", mergedPosix)
                }
            }
        }

        if (mergedPosix.isNotEmpty()) {
            return@runCatching packPosixFiles(mergedPosix, outZip, stampFile, packsDir, gameId, onProgress)
        }

        // 2. Fallback to Android SAF DocumentFile when Scoped Storage hides non-media files from POSIX!
        if (context != null && !treeUriString.isNullOrBlank()) {
            onProgress(0.04f, "Reading game files via Android Storage Bridge (SAF)...")
            val uri = runCatching { Uri.parse(treeUriString) }.getOrNull()
            val treeRoot = uri?.let { DocumentFile.fromTreeUri(context, it) }
            val safGameDir = treeRoot?.let { findSafGameDir(it) }
            if (safGameDir != null) {
                val safEntries = mutableListOf<Pair<String, DocumentFile>>()
                collectSafDir(safGameDir, "game", safEntries)
                if (safEntries.isNotEmpty()) {
                    return@runCatching packSafFiles(context, safEntries, outZip, stampFile, packsDir, gameId, onProgress)
                }
            }
        }

        error(
            "No readable Ren'Py script or asset files found inside '${gameRoot.name}/game/'. " +
                "Please enable 'All Files Access' in Config → Storage or re-select the game folder."
        )
    }

    internal fun findPosixGameDir(gameRoot: File): File? {
        if (!gameRoot.isDirectory) return null
        // Check direct child `game/`
        gameRoot.listFiles()?.firstOrNull { it.isDirectory && it.name.equals("game", true) }?.let { return it }
        // If user selected `game/` directly
        if (gameRoot.name.equals("game", true)) return gameRoot
        // Check 1-level wrapper folder (e.g. ArchiveWrapper/ActualGame/game/)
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

    private fun packPosixFiles(
        merged: Map<String, File>,
        outZip: File,
        stampFile: File,
        packsDir: File,
        gameId: String,
        onProgress: (Float, String) -> Unit
    ): File {
        val fingerprint = "posix:${merged.size}:${merged.values.sumOf { it.length() }}:${merged.values.maxOfOrNull { it.lastModified() } ?: 0L}"
        if (outZip.isFile && stampFile.isFile && stampFile.readText() == fingerprint) {
            onProgress(1f, "Loaded cached Ren'Py pack")
            return outZip
        }

        onProgress(0.06f, "Mounting ${merged.size} Ren'Py files...")
        val tmpZip = File(packsDir, "${gameId}.tmp.zip")
        val entries = merged.entries.toList()
        val buf = ByteArray(64 * 1024)

        ZipOutputStream(BufferedOutputStream(FileOutputStream(tmpZip))).use { zos ->
            zos.setMethod(ZipOutputStream.STORED)
            entries.forEachIndexed { idx, (entryName, file) ->
                val crc = computeCrc32File(file, buf)
                val ze = ZipEntry(entryName).apply {
                    method = ZipEntry.STORED
                    size = file.length()
                    compressedSize = file.length()
                    this.crc = crc
                }
                zos.putNextEntry(ze)
                FileInputStream(file).use { fis ->
                    var n = fis.read(buf)
                    while (n > 0) {
                        zos.write(buf, 0, n)
                        n = fis.read(buf)
                    }
                }
                zos.closeEntry()
                if (idx % 20 == 0 || idx == entries.lastIndex) {
                    val p = 0.06f + 0.92f * ((idx + 1).toFloat() / entries.size)
                    onProgress(p, "Mounting Ren'Py assets (${idx + 1}/${entries.size})")
                }
            }
        }
        finalizeZip(tmpZip, outZip, stampFile, fingerprint)
        onProgress(1f, "Ren'Py runtime ready")
        return outZip
    }

    private fun packSafFiles(
        context: Context,
        entries: List<Pair<String, DocumentFile>>,
        outZip: File,
        stampFile: File,
        packsDir: File,
        gameId: String,
        onProgress: (Float, String) -> Unit
    ): File {
        val fingerprint = "saf:${entries.size}:${entries.sumOf { it.second.length() }}:${entries.maxOfOrNull { it.second.lastModified() } ?: 0L}"
        if (outZip.isFile && stampFile.isFile && stampFile.readText() == fingerprint) {
            onProgress(1f, "Loaded cached Ren'Py pack")
            return outZip
        }

        val tmpZip = File(packsDir, "${gameId}.tmp.zip")
        val buf = ByteArray(64 * 1024)
        ZipOutputStream(BufferedOutputStream(FileOutputStream(tmpZip))).use { zos ->
            // Use DEFLATED (level 1 fast) for SAF streams so we only read each DocumentFile once!
            zos.setLevel(1)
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
                    val p = 0.06f + 0.92f * ((idx + 1).toFloat() / entries.size)
                    onProgress(p, "Importing via SAF (${idx + 1}/${entries.size})")
                }
            }
        }
        finalizeZip(tmpZip, outZip, stampFile, fingerprint)
        onProgress(1f, "Ren'Py runtime ready")
        return outZip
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
            out["$prefix/$rel"] = f
        }
    }

    private fun collectSafDir(dir: DocumentFile, prefix: String, out: MutableList<Pair<String, DocumentFile>>) {
        for (child in dir.listFiles()) {
            val nm = child.name ?: continue
            if (child.isDirectory) {
                if (nm.equals("saves", true) || nm.startsWith(".")) continue
                collectSafDir(child, "$prefix/$nm", out)
            } else if (child.isFile) {
                if (nm.endsWith(".log", true)) continue
                out.add("$prefix/$nm" to child)
            }
        }
    }

    private fun computeCrc32File(file: File, buf: ByteArray): Long {
        val crc = CRC32()
        FileInputStream(file).use { fis ->
            var n = fis.read(buf)
            while (n > 0) {
                crc.update(buf, 0, n)
                n = fis.read(buf)
            }
        }
        return crc.value
    }
}
