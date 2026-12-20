package com.winplay.core.plugin

import com.winplay.sdk.WinPlayJson
import kotlinx.serialization.Serializable
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

@Serializable
data class InstalledRuntimePack(
    val pluginId: String,
    val engineId: String,
    val displayName: String,
    val versionName: String,
    val versionCode: Int,
    val sha256: String,
    val fileCount: Int,
    val installedDirPath: String,
    val installedAtMs: Long = System.currentTimeMillis()
)

/**
 * Manages self-contained WebAssembly Engine Packs downloaded directly inside WinPlay
 * (Ren'Py 8.3/8.6 WebAssembly, Ren'Py 7.8 Legacy WebAssembly, Ruffle Offline Flash WASM).
 *
 * Unlike external APKs, Runtime Packs install 100% in-app with zero sideload prompts,
 * zero browser redirects, and instant execution inside WinPlay's embedded Ktor CIO server.
 */
class RuntimePackManager(private val runtimesRootDir: File) {

    init {
        runtimesRootDir.mkdirs()
    }

    fun getRuntimeDir(engineId: String): File? {
        val dir = File(runtimesRootDir, sanitizeId(engineId))
        val meta = File(dir, META_FILE)
        return if (dir.isDirectory && meta.isFile) dir else null
    }

    fun getInstalledPack(engineId: String): InstalledRuntimePack? {
        val dir = File(runtimesRootDir, sanitizeId(engineId))
        val meta = File(dir, META_FILE)
        if (!meta.isFile) return null
        return runCatching {
            WinPlayJson.decodeFromString(InstalledRuntimePack.serializer(), meta.readText())
        }.getOrNull()
    }

    fun listInstalledPacks(): List<InstalledRuntimePack> {
        if (!runtimesRootDir.isDirectory) return emptyList()
        return runtimesRootDir.listFiles { f -> f.isDirectory }
            ?.mapNotNull { dir ->
                val meta = File(dir, META_FILE)
                if (!meta.isFile) return@mapNotNull null
                runCatching {
                    WinPlayJson.decodeFromString(InstalledRuntimePack.serializer(), meta.readText())
                }.getOrNull()
            }
            ?.sortedBy { it.displayName.lowercase() }
            ?: emptyList()
    }

    /**
     * Atomically extracts a downloaded runtime ZIP into `runtimesRootDir/<engineId>/`,
     * unwrapping a top-level `web/` folder automatically (e.g. official `renpy-8.3.7-web.zip`).
     */
    fun installFromZip(
        zipFile: File,
        pluginId: String,
        engineId: String,
        displayName: String,
        versionName: String,
        versionCode: Int,
        sha256: String
    ): Result<InstalledRuntimePack> = runCatching {
        val targetDir = File(runtimesRootDir, sanitizeId(engineId))
        val stagingDir = File(runtimesRootDir, "${sanitizeId(engineId)}_staging_${System.currentTimeMillis()}")
        stagingDir.mkdirs()

        try {
            val extractedCount = extractZipSafely(zipFile, stagingDir)
            if (extractedCount == 0) {
                error("Downloaded runtime archive was empty")
            }

            // If archive wrapped everything inside a single folder (like `web/`), promote its contents cleanly
            val topChildren = stagingDir.listFiles { f -> !f.name.startsWith(".") } ?: emptyArray()
            val contentSource = if (topChildren.size == 1 && topChildren[0].isDirectory) {
                topChildren[0]
            } else {
                stagingDir
            }

            if (targetDir.exists()) targetDir.deleteRecursively()
            targetDir.mkdirs()

            contentSource.listFiles()?.forEach { child ->
                val dest = File(targetDir, child.name)
                if (!child.renameTo(dest)) {
                    child.copyRecursively(dest, overwrite = true)
                }
            }

            val pack = InstalledRuntimePack(
                pluginId = pluginId,
                engineId = engineId,
                displayName = displayName,
                versionName = versionName,
                versionCode = versionCode,
                sha256 = sha256,
                fileCount = extractedCount,
                installedDirPath = targetDir.absolutePath
            )
            File(targetDir, META_FILE).writeText(
                WinPlayJson.encodeToString(InstalledRuntimePack.serializer(), pack)
            )
            pack
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    fun uninstallPack(engineId: String): Boolean {
        val dir = File(runtimesRootDir, sanitizeId(engineId))
        return if (dir.exists()) dir.deleteRecursively() else false
    }

    companion object {
        private const val META_FILE = ".winplay_runtime.json"

        fun isValidZipOrApkFile(file: File): Boolean {
            if (!file.isFile || file.length() < 4L) return false
            return runCatching {
                FileInputStream(file).use { fis ->
                    val sig = ByteArray(4)
                    if (fis.read(sig) != 4) return false
                    sig[0] == 0x50.toByte() && sig[1] == 0x4B.toByte() &&
                        (sig[2] == 0x03.toByte() || sig[2] == 0x05.toByte())
                }
            }.getOrDefault(false)
        }

        fun extractZipSafely(zipFile: File, destDir: File): Int {
            destDir.mkdirs()
            val canonicalDest = destDir.canonicalPath
            var count = 0
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                val buf = ByteArray(64 * 1024)
                var entry = zis.nextEntry
                while (entry != null) {
                    val out = File(destDir, entry.name)
                    if (!out.canonicalPath.startsWith(canonicalDest)) {
                        throw SecurityException("Blocked Zip-Slip entry in runtime pack: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        FileOutputStream(out).use { fos ->
                            var n = zis.read(buf)
                            while (n > 0) {
                                fos.write(buf, 0, n)
                                n = zis.read(buf)
                            }
                        }
                        count++
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            return count
        }

        private fun sanitizeId(raw: String): String = raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }
}
