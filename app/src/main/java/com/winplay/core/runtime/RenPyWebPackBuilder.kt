package com.winplay.core.runtime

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
 * Uses fingerprint caching so repeat launches of the same game boot instantaneously.
 */
object RenPyWebPackBuilder {

    fun buildOrReuseGameZip(
        gameId: String,
        gameRoot: File,
        modDirs: List<File>,
        cacheRoot: File,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<File> = runCatching {
        val packsDir = File(cacheRoot, "renpy_packs").apply { mkdirs() }
        val outZip = File(packsDir, "${gameId}.zip")
        val stampFile = File(packsDir, "${gameId}.stamp")

        val gameDir = gameRoot.listFiles()?.firstOrNull { it.isDirectory && it.name.equals("game", true) }
            ?: error("Ren'Py 'game/' directory not found inside ${gameRoot.absolutePath}")

        // Merge base game/ + enabled mods non-destructively (mod priority 0 wins)
        val merged = LinkedHashMap<String, File>()
        collectDir(gameDir, "game", merged)
        for (modRoot in modDirs.asReversed()) {
            if (!modRoot.isDirectory) continue
            val modGameSub = File(modRoot, "game")
            if (modGameSub.isDirectory) {
                collectDir(modGameSub, "game", merged)
            } else {
                collectDir(modRoot, "game", merged)
            }
        }

        if (merged.isEmpty()) error("No Ren'Py script or asset files found in game/")

        val fingerprint = "${merged.size}:${merged.values.sumOf { it.length() }}:${merged.values.maxOfOrNull { it.lastModified() } ?: 0L}"
        if (outZip.isFile && stampFile.isFile && stampFile.readText() == fingerprint) {
            onProgress(1f, "Loaded cached Ren'Py game pack")
            return@runCatching outZip
        }

        onProgress(0.05f, "Packing ${merged.size} Ren'Py game files...")
        val tmpZip = File(packsDir, "${gameId}.tmp.zip")
        val entries = merged.entries.toList()
        val buf = ByteArray(64 * 1024)

        ZipOutputStream(BufferedOutputStream(FileOutputStream(tmpZip))).use { zos ->
            zos.setMethod(ZipOutputStream.STORED)
            entries.forEachIndexed { idx, (entryName, file) ->
                val crc = computeCrc32(file, buf)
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
                    val p = 0.05f + 0.93f * ((idx + 1).toFloat() / entries.size)
                    onProgress(p, "Mounting Ren'Py assets (${idx + 1}/${entries.size})")
                }
            }
        }

        if (outZip.exists()) outZip.delete()
        if (!tmpZip.renameTo(outZip)) {
            tmpZip.copyTo(outZip, overwrite = true)
            tmpZip.delete()
        }
        stampFile.writeText(fingerprint)
        onProgress(1f, "Ren'Py runtime pack ready")
        outZip
    }

    private fun collectDir(dir: File, prefix: String, out: MutableMap<String, File>) {
        val canon = runCatching { dir.canonicalPath }.getOrDefault(dir.path)
        dir.walkTopDown().forEach { f ->
            if (!f.isFile) return@forEach
            val rel = runCatching { f.canonicalPath }.getOrDefault(f.path)
                .removePrefix(canon)
                .replace('\\', '/')
                .trimStart('/')
            if (rel.isEmpty()) return@forEach
            // Skip desktop-only compiled cache/log bloat that slows WASM loading
            if (rel.startsWith("saves/", true) || rel.endsWith(".log", true)) return@forEach
            out["$prefix/$rel"] = f
        }
    }

    private fun computeCrc32(file: File, buf: ByteArray): Long {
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
