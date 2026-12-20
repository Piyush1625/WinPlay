package com.winplay.core.saves

import com.winplay.core.scanner.EngineType
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class SaveBackupResult(
    val zipFile: File,
    val fileCount: Int,
    val sizeBytes: Long
)

/**
 * Smart Save Auto-Discovery & ZIP Snapshot Backup/Restore Engine (Phase 4).
 *
 * Automatically locates engine-specific save locations across all 9 supported families:
 * - WinPlay isolated managed saves (`saveDir`)
 * - RPG Maker MV/MZ (`www/save/`, `save/`)
 * - Ren'Py (`game/saves/`)
 * - RPG Maker XP/VX/Ace (`Save*.rxdata`, `Save*.rvdata`, `Save*.rvdata2`)
 * - RPG Maker 2000/2003 (`Save*.lsd`)
 * - Godot & Generic (`saves/`, `*.sav`)
 */
object SaveBackupManager {

    /**
     * Returns `(archiveEntryPath -> actualFile)` pairs for every save file found for a game.
     */
    fun discoverSaveFiles(
        gameRoot: File,
        managedSaveDir: File,
        engineType: EngineType
    ): List<Pair<String, File>> {
        val collected = linkedMapOf<String, File>()

        // 1. Always include WinPlay's isolated managed save directory
        if (managedSaveDir.isDirectory) {
            collectTree(managedSaveDir, prefix = "managed", out = collected)
        }

        // 2. Include engine-specific in-folder save locations
        if (gameRoot.isDirectory) {
            when (engineType) {
                EngineType.RPG_MAKER_MV, EngineType.RPG_MAKER_MZ -> {
                    collectTree(File(gameRoot, "www/save"), "game/www/save", collected)
                    collectTree(File(gameRoot, "save"), "game/save", collected)
                }
                EngineType.RENPY_8, EngineType.RENPY_7 -> {
                    collectTree(File(gameRoot, "game/saves"), "game/game/saves", collected)
                }
                EngineType.RPG_MAKER_RGSS -> {
                    gameRoot.listFiles()?.filter { f ->
                        f.isFile && (
                            f.extension.equals("rxdata", true) ||
                                f.extension.equals("rvdata", true) ||
                                f.extension.equals("rvdata2", true)
                            )
                    }?.forEach { collected["game/${it.name}"] = it }
                }
                EngineType.RPG_MAKER_2K3 -> {
                    gameRoot.listFiles()?.filter { it.isFile && it.extension.equals("lsd", true) }
                        ?.forEach { collected["game/${it.name}"] = it }
                }
                EngineType.GODOT_4, EngineType.GODOT_3, EngineType.HTML5_WEB,
                EngineType.FLASH_SWF, EngineType.WINDOWS_EXE -> {
                    collectTree(File(gameRoot, "saves"), "game/saves", collected)
                    collectTree(File(gameRoot, "save"), "game/save", collected)
                    gameRoot.listFiles()?.filter { it.isFile && it.extension.equals("sav", true) }
                        ?.forEach { collected["game/${it.name}"] = it }
                }
            }
        }

        return collected.entries.map { it.key to it.value }
    }

    fun createBackupZip(
        gameRoot: File,
        managedSaveDir: File,
        engineType: EngineType,
        outZip: File
    ): Result<SaveBackupResult> {
        val files = discoverSaveFiles(gameRoot, managedSaveDir, engineType)
        if (files.isEmpty()) {
            return Result.failure(IllegalStateException("No save files found yet for this game."))
        }
        return runCatching {
            outZip.parentFile?.mkdirs()
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outZip))).use { zos ->
                val buf = ByteArray(32 * 1024)
                for ((entryName, file) in files) {
                    zos.putNextEntry(ZipEntry(entryName))
                    FileInputStream(file).use { fis ->
                        var n = fis.read(buf)
                        while (n > 0) {
                            zos.write(buf, 0, n)
                            n = fis.read(buf)
                        }
                    }
                    zos.closeEntry()
                }
            }
            SaveBackupResult(zipFile = outZip, fileCount = files.size, sizeBytes = outZip.length())
        }
    }

    fun restoreBackupZip(
        zipFile: File,
        gameRoot: File,
        managedSaveDir: File
    ): Result<Int> {
        if (!zipFile.isFile) return Result.failure(IllegalArgumentException("Backup ZIP not found"))
        return runCatching {
            FileInputStream(zipFile).use { fis ->
                restoreFromStream(fis, gameRoot, managedSaveDir)
            }
        }
    }

    fun restoreFromStream(
        inputStream: InputStream,
        gameRoot: File,
        managedSaveDir: File
    ): Int {
        managedSaveDir.mkdirs()
        val canonicalManaged = managedSaveDir.canonicalPath
        val canonicalGame = gameRoot.canonicalPath
        var restoredCount = 0

        ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
            val buf = ByteArray(32 * 1024)
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val name = entry.name.replace('\\', '/').trimStart('/')
                    val (targetRoot, rel, canonicalRoot) = when {
                        name.startsWith("managed/") ->
                            Triple(managedSaveDir, name.removePrefix("managed/"), canonicalManaged)
                        name.startsWith("game/") ->
                            Triple(gameRoot, name.removePrefix("game/"), canonicalGame)
                        else ->
                            Triple(managedSaveDir, name, canonicalManaged)
                    }
                    val dest = File(targetRoot, rel)
                    if (!dest.canonicalPath.startsWith(canonicalRoot)) {
                        throw SecurityException("Blocked unsafe path in save ZIP: $name")
                    }
                    dest.parentFile?.mkdirs()
                    FileOutputStream(dest).use { fos ->
                        var n = zis.read(buf)
                        while (n > 0) {
                            fos.write(buf, 0, n)
                            n = zis.read(buf)
                        }
                    }
                    restoredCount++
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return restoredCount
    }

    fun exportZipToStream(zipFile: File, outputStream: OutputStream) {
        FileInputStream(zipFile).use { fis ->
            fis.copyTo(outputStream, bufferSize = 32 * 1024)
        }
    }

    private fun collectTree(dir: File, prefix: String, out: MutableMap<String, File>) {
        if (!dir.isDirectory) return
        val rootPath = dir.canonicalPath
        dir.walkTopDown().forEach { f ->
            if (f.isFile) {
                val rel = f.canonicalPath.removePrefix(rootPath).replace('\\', '/').trimStart('/')
                if (rel.isNotEmpty() && !rel.startsWith("_vfs_writes/")) {
                    out["$prefix/$rel"] = f
                }
            }
        }
    }
}
