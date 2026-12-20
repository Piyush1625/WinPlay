package com.winplay.core.scanner

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.zip.ZipInputStream

data class DetectedGameSignature(
    val title: String,
    val rootDir: File,
    val engineType: EngineType,
    val engineVersion: String,
    val entryRelativePath: String,
    val iconPath: String?,
    val coverPath: String?,
    val windowsExePath: String? = null,
    val subRuntimeHint: String = "",
    val confidenceReason: String = ""
)

/**
 * Folder-First Multi-Engine Auto-Detection Scanner for WinPlay.
 *
 * Inspects internal file signatures in strict priority order—zero `.exe` required—
 * supporting stripped Linux/macOS/Web builds, standard Windows folders, and `.zip` archives.
 */
object FolderFirstScanner {

    private val lenientJson = Json { ignoreUnknownKeys = true }

    /**
     * Scans [directory] (descending 1 level automatically if it is a single-folder wrapper
     * produced by extracting an archive) and returns the highest-confidence [DetectedGameSignature].
     */
    fun scanDirectory(directory: File, maxUnwrapDepth: Int = 3): DetectedGameSignature? {
        if (!directory.exists() || !directory.isDirectory) return null
        var current = directory
        var depth = 0
        while (depth <= maxUnwrapDepth) {
            detectAtRoot(current)?.let { return it }
            val subDirs = current.listFiles { f -> f.isDirectory && !f.name.startsWith(".") } ?: emptyArray()
            if (subDirs.size == 1) {
                current = subDirs[0]
                depth++
            } else {
                break
            }
        }
        return null
    }

    /**
     * Scans a parent library directory containing multiple game subfolders.
     */
    fun scanLibraryParent(parentDir: File): List<DetectedGameSignature> {
        if (!parentDir.exists() || !parentDir.isDirectory) return emptyList()
        detectAtRoot(parentDir)?.let { return listOf(it) }
        val results = mutableListOf<DetectedGameSignature>()
        parentDir.listFiles { f -> f.isDirectory && !f.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            ?.forEach { sub ->
                scanDirectory(sub)?.let { results.add(it) }
            }
        return results
    }

    /**
     * Extracts a `.zip` game archive safely (blocking Zip-Slip traversal) into [targetGamesRoot]
     * and immediately runs [scanDirectory] on the extracted output.
     */
    fun extractZipAndScan(zipFile: File, targetGamesRoot: File): DetectedGameSignature? {
        val folderName = zipFile.nameWithoutExtension.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").ifBlank {
            "Game_${System.currentTimeMillis()}"
        }
        val destDir = File(targetGamesRoot, folderName).apply { mkdirs() }
        val canonicalDest = destDir.canonicalPath

        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            val buf = ByteArray(32 * 1024)
            var entry = zis.nextEntry
            while (entry != null) {
                val out = File(destDir, entry.name)
                if (!out.canonicalPath.startsWith(canonicalDest)) {
                    throw SecurityException("Blocked Zip-Slip entry: ${entry.name}")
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
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return scanDirectory(destDir)
    }

    private fun detectAtRoot(root: File): DetectedGameSignature? {
        detectRpgMakerMzOrMv(root)?.let { return it }
        detectRenPy(root)?.let { return it }
        detectRpgMakerRgss(root)?.let { return it }
        detectRpgMaker2k3(root)?.let { return it }
        detectGodot(root)?.let { return it }
        detectFlash(root)?.let { return it }
        detectHtml5Family(root)?.let { return it }
        detectWindowsExecutable(root)?.let { return it }
        return null
    }

    // ---- 1. RPG Maker MZ & MV ----

    private fun detectRpgMakerMzOrMv(root: File): DetectedGameSignature? {
        val wwwDir = File(root, "www")
        val contentRoot = if (wwwDir.isDirectory && File(wwwDir, "index.html").isFile) wwwDir else root
        val systemJson = findFileIgnoreCase(File(contentRoot, "data"), "System.json")
        val jsDir = findDirIgnoreCase(contentRoot, "js")
        val hasMzCore = jsDir != null && findFileIgnoreCase(jsDir, "rmmz_core.js") != null
        val hasMvCore = jsDir != null && findFileIgnoreCase(jsDir, "rpg_core.js") != null

        if (systemJson == null && !hasMzCore && !hasMvCore) return null

        val isMz = hasMzCore || (!hasMvCore && !wwwDir.isDirectory && jsDir != null && findFileIgnoreCase(jsDir, "rmmz_managers.js") != null)
        val engine = if (isMz) EngineType.RPG_MAKER_MZ else EngineType.RPG_MAKER_MV
        val title = extractRpgMakerJsonTitle(systemJson) ?: root.name
        val relPrefix = if (contentRoot == wwwDir) "www/" else ""
        val icon = findFirstExisting(
            File(contentRoot, "icon/icon.png"),
            File(root, "icon/icon.png")
        )?.absolutePath
        val cover = findFirstImageIn(File(contentRoot, "img/titles1"))?.absolutePath ?: icon

        return DetectedGameSignature(
            title = title,
            rootDir = root,
            engineType = engine,
            engineVersion = if (isMz) "rmmz-1.x" else "rmmv-1.6",
            entryRelativePath = "${relPrefix}index.html",
            iconPath = icon,
            coverPath = cover,
            subRuntimeHint = if (contentRoot == wwwDir) "www-layout" else "root-layout",
            confidenceReason = if (isMz) "Detected data/System.json + rmmz_core.js" else "Detected System.json + rpg_core.js"
        )
    }

    private fun extractRpgMakerJsonTitle(systemJson: File?): String? {
        if (systemJson == null || !systemJson.isFile) return null
        return runCatching {
            val obj = lenientJson.parseToJsonElement(systemJson.readText()).jsonObject
            obj["gameTitle"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    // ---- 2. Ren'Py (7.x & 8.x) ----

    private fun detectRenPy(root: File): DetectedGameSignature? {
        val gameDir = findDirIgnoreCase(root, "game") ?: return null
        val gameFiles = gameDir.listFiles() ?: emptyArray()
        val hasRenPyScripts = gameFiles.any { f ->
            val ext = f.extension.lowercase()
            ext == "rpy" || ext == "rpyc" || ext == "rpa"
        }
        val renpyDir = findDirIgnoreCase(root, "renpy")
        if (!hasRenPyScripts && renpyDir == null) return null

        val parsedVersion = parseRenPyVersion(renpyDir)
        val major = parsedVersion?.substringBefore('.')?.toIntOrNull() ?: 8
        val engine = if (major <= 7) EngineType.RENPY_7 else EngineType.RENPY_8
        val versionTag = if (parsedVersion != null) "renpy-$parsedVersion" else if (major <= 7) "renpy-7.7" else "renpy-8.3"

        val title = parseRenPyOptionsTitle(gameDir) ?: root.name
        val icon = findFirstExisting(
            File(gameDir, "gui/window_icon.png"),
            File(gameDir, "gui/icon.png")
        )?.absolutePath
        val cover = findFirstExisting(
            File(gameDir, "gui/main_menu.png"),
            File(gameDir, "gui/main_menu.jpg"),
            File(gameDir, "gui/main_menu.webp"),
            File(gameDir, "gui/game_menu.png"),
            File(gameDir, "gui/game_menu.jpg")
        )?.absolutePath
            ?: findFirstImageIn(File(gameDir, "gui"))?.absolutePath
            ?: findFirstImageIn(File(gameDir, "images"))?.absolutePath
            ?: icon

        return DetectedGameSignature(
            title = title,
            rootDir = root,
            engineType = engine,
            engineVersion = versionTag,
            entryRelativePath = "game",
            iconPath = icon,
            coverPath = cover,
            subRuntimeHint = "python-${if (major <= 7) "2.7" else "3.x"}",
            confidenceReason = "Detected game/*.rpy|rpyc|rpa (${versionTag})"
        )
    }

    internal fun parseRenPyVersion(renpyDir: File?): String? {
        if (renpyDir == null || !renpyDir.isDirectory) return null
        val candidates = listOf(File(renpyDir, "__init__.py"), File(renpyDir, "vc_version.py"))
        val tupleRegex = Regex("""version_tuple\s*=\s*(?:VersionTuple)?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)""")
        val strRegex = Regex("""version\s*=\s*["'](\d+\.\d+(?:\.\d+)?)""")

        for (file in candidates) {
            if (!file.isFile) continue
            val text = runCatching { file.readText().take(32_768) }.getOrNull() ?: continue
            tupleRegex.find(text)?.let { m ->
                return "${m.groupValues[1]}.${m.groupValues[2]}.${m.groupValues[3]}"
            }
            strRegex.find(text)?.let { m ->
                return m.groupValues[1]
            }
        }
        return null
    }

    private fun parseRenPyOptionsTitle(gameDir: File): String? {
        val options = findFileIgnoreCase(gameDir, "options.rpy") ?: return null
        val text = runCatching { options.readText().take(24_576) }.getOrNull() ?: return null
        val rx = Regex("""config\.name\s*=\s*(?:_\()?\s*["']([^"'\n]+)["']""")
        return rx.find(text)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    // ---- 3. RPG Maker XP / VX / VX Ace (RGSS / mkxp-z) ----

    private fun detectRpgMakerRgss(root: File): DetectedGameSignature? {
        val gameIni = findFileIgnoreCase(root, "Game.ini")
        val dataDir = findDirIgnoreCase(root, "Data")
        val rootFiles = root.listFiles() ?: emptyArray()
        val hasRgssArchive = rootFiles.any { f ->
            val ext = f.extension.lowercase()
            ext == "rgssad" || ext == "rgss2a" || ext == "rgss3a"
        }
        val hasScripts = dataDir != null && (
            findFileIgnoreCase(dataDir, "Scripts.rxdata") != null ||
                findFileIgnoreCase(dataDir, "Scripts.rvdata") != null ||
                findFileIgnoreCase(dataDir, "Scripts.rvdata2") != null
            )

        if (!hasRgssArchive && !(gameIni != null && hasScripts)) return null

        val iniProps = parseSimpleIni(gameIni)
        val lib = (iniProps["library"] ?: "").lowercase()
        val variant = when {
            lib.contains("rgss3") || rootFiles.any { it.extension.equals("rgss3a", true) } ||
                (dataDir != null && findFileIgnoreCase(dataDir, "Scripts.rvdata2") != null) -> "rmvxace"
            lib.contains("rgss2") || rootFiles.any { it.extension.equals("rgss2a", true) } ||
                (dataDir != null && findFileIgnoreCase(dataDir, "Scripts.rvdata") != null) -> "rmvx"
            else -> "rmxp"
        }
        val title = iniProps["title"]?.takeIf { it.isNotEmpty() } ?: root.name
        val cover = findFirstImageIn(File(root, "Graphics/Titles1"))?.absolutePath
            ?: findFirstImageIn(File(root, "Graphics/Titles"))?.absolutePath

        return DetectedGameSignature(
            title = title,
            rootDir = root,
            engineType = EngineType.RPG_MAKER_RGSS,
            engineVersion = variant,
            entryRelativePath = gameIni?.name ?: "Game.ini",
            iconPath = cover,
            coverPath = cover,
            subRuntimeHint = variant.uppercase(),
            confidenceReason = "Detected Game.ini + RGSS scripts/archive ($variant)"
        )
    }

    // ---- 4. RPG Maker 2000 / 2003 (EasyRPG) ----

    private fun detectRpgMaker2k3(root: File): DetectedGameSignature? {
        val ldb = findFileIgnoreCase(root, "RPG_RT.ldb")
        val lmt = findFileIgnoreCase(root, "RPG_RT.lmt")
        if (ldb == null || lmt == null) return null

        val ini = parseSimpleIni(findFileIgnoreCase(root, "RPG_RT.ini"))
        val title = ini["gametitle"]?.takeIf { it.isNotEmpty() } ?: root.name
        val cover = findFirstImageIn(findDirIgnoreCase(root, "Title"))?.absolutePath

        return DetectedGameSignature(
            title = title,
            rootDir = root,
            engineType = EngineType.RPG_MAKER_2K3,
            engineVersion = "rm2k3",
            entryRelativePath = ldb.name,
            iconPath = cover,
            coverPath = cover,
            confidenceReason = "Detected RPG_RT.ldb + RPG_RT.lmt"
        )
    }

    // ---- 5. Godot (3.x & 4.x) ----

    private fun detectGodot(root: File): DetectedGameSignature? {
        val projectGodot = findFileIgnoreCase(root, "project.godot")
        val pckFile = root.listFiles()?.firstOrNull { it.isFile && it.extension.equals("pck", true) }
        if (projectGodot == null && pckFile == null) return null

        var major = 4
        var versionStr = "4.2"
        var title = root.name

        if (pckFile != null) {
            parseGodotPckVersion(pckFile)?.let { (maj, min, patch) ->
                major = maj
                versionStr = "$maj.$min.$patch"
            }
        }
        if (projectGodot != null) {
            val txt = runCatching { projectGodot.readText().take(16_384) }.getOrNull() ?: ""
            Regex("""config/name\s*=\s*"([^"]+)"""").find(txt)?.let { title = it.groupValues[1] }
            Regex("""config_version\s*=\s*(\d+)""").find(txt)?.let { m ->
                val cfgVer = m.groupValues[1].toIntOrNull() ?: 5
                major = if (cfgVer >= 5) 4 else 3
                if (pckFile == null) versionStr = if (major == 4) "4.2" else "3.5"
            }
        }

        val engine = if (major >= 4) EngineType.GODOT_4 else EngineType.GODOT_3
        val icon = findFirstExisting(File(root, "icon.png"), File(root, "icon.svg"))?.absolutePath

        return DetectedGameSignature(
            title = title,
            rootDir = root,
            engineType = engine,
            engineVersion = "godot-$versionStr",
            entryRelativePath = pckFile?.name ?: projectGodot!!.name,
            iconPath = icon,
            coverPath = icon,
            confidenceReason = "Detected Godot ${pckFile?.name ?: "project.godot"} (v$versionStr)"
        )
    }

    /**
     * Parses Godot `.pck` binary header:
     * Bytes 0..3 = "GDPC", Bytes 4..7 = pack format version, Bytes 8..11 = engine major,
     * Bytes 12..15 = engine minor, Bytes 16..19 = engine patch (all uint32 little-endian).
     */
    internal fun parseGodotPckVersion(pckFile: File): Triple<Int, Int, Int>? {
        if (!pckFile.isFile || pckFile.length() < 20L) return null
        return runCatching {
            RandomAccessFile(pckFile, "r").use { raf ->
                val hdr = ByteArray(20)
                raf.readFully(hdr)
                val magic = String(hdr, 0, 4, Charsets.US_ASCII)
                if (magic != "GDPC") return null
                val maj = readU32LE(hdr, 8)
                val min = readU32LE(hdr, 12)
                val patch = readU32LE(hdr, 16)
                if (maj in 2..6) Triple(maj, min, patch) else null
            }
        }.getOrNull()
    }

    // ---- 6. Adobe Flash (.swf) ----

    private fun detectFlash(root: File): DetectedGameSignature? {
        val swf = root.listFiles()?.firstOrNull { it.isFile && it.extension.equals("swf", true) }
            ?: return null
        val swfVer = parseSwfVersion(swf) ?: 11
        return DetectedGameSignature(
            title = swf.nameWithoutExtension,
            rootDir = root,
            engineType = EngineType.FLASH_SWF,
            engineVersion = "swf-$swfVer",
            entryRelativePath = swf.name,
            iconPath = null,
            coverPath = null,
            subRuntimeHint = "SWF v$swfVer",
            confidenceReason = "Detected Adobe Flash ${swf.name} (SWF v$swfVer)"
        )
    }

    internal fun parseSwfVersion(swfFile: File): Int? {
        if (!swfFile.isFile || swfFile.length() < 8L) return null
        return runCatching {
            FileInputStream(swfFile).use { fis ->
                val hdr = ByteArray(4)
                if (fis.read(hdr) != 4) return null
                val sig = String(hdr, 0, 3, Charsets.US_ASCII)
                if (sig == "FWS" || sig == "CWS" || sig == "ZWS") hdr[3].toInt() and 0xFF else null
            }
        }.getOrNull()
    }

    // ---- 7. HTML5 / Twine / TyranoBuilder / Unity WebGL ----

    private fun detectHtml5Family(root: File): DetectedGameSignature? {
        val indexHtml = findFileIgnoreCase(root, "index.html")
            ?: root.listFiles()?.firstOrNull { it.isFile && it.extension.equals("html", true) }
        val pkgJson = findFileIgnoreCase(root, "package.json")
        val buildDir = findDirIgnoreCase(root, "Build")
        val hasWasm = buildDir?.listFiles()?.any {
            it.name.endsWith(".wasm", true) || it.name.endsWith(".wasm.br", true) || it.name.endsWith(".wasm.gz", true)
        } == true

        if (indexHtml == null && pkgJson == null && !hasWasm) return null

        val htmlText = indexHtml?.let { runCatching { it.readText().take(24_576) }.getOrNull() } ?: ""
        val subHint = when {
            hasWasm -> "Unity WebGL"
            findDirIgnoreCase(root, "tyrano") != null -> "TyranoBuilder"
            htmlText.contains("tw-storydata", ignoreCase = true) -> "Twine"
            else -> "HTML5"
        }

        val title = extractHtmlTitle(htmlText)
            ?: extractPackageJsonName(pkgJson)
            ?: root.name
        val icon = findFirstExisting(
            File(root, "favicon.png"),
            File(root, "icon.png"),
            File(root, "cover.png"),
            File(root, "cover.jpg")
        )?.absolutePath

        return DetectedGameSignature(
            title = title,
            rootDir = root,
            engineType = EngineType.HTML5_WEB,
            engineVersion = subHint.lowercase().replace(' ', '-'),
            entryRelativePath = indexHtml?.name ?: "index.html",
            iconPath = icon,
            coverPath = icon,
            subRuntimeHint = subHint,
            confidenceReason = "Detected $subHint (${indexHtml?.name ?: "Build/*.wasm"})"
        )
    }

    // ---- 8. Compiled Windows PE .exe (Winlator / GameHub Handoff) ----

    private fun detectWindowsExecutable(root: File): DetectedGameSignature? {
        val exes = root.listFiles()?.filter {
            it.isFile && it.extension.equals("exe", true) &&
                !it.name.contains("unins", true) &&
                !it.name.contains("crash", true) &&
                !it.name.contains("UnityCrashHandler", true)
        }?.sortedByDescending { it.length() } ?: emptyList()

        val primaryExe = exes.firstOrNull { isValidPeExecutable(it) } ?: return null
        val subHint = when {
            findFileIgnoreCase(root, "UnityPlayer.dll") != null ||
                findFileIgnoreCase(root, "GameAssembly.dll") != null -> "Unity (Windows)"
            findDirIgnoreCase(root, "Engine") != null -> "Unreal Engine (Windows)"
            findFileIgnoreCase(root, "data.win") != null -> "GameMaker (Windows)"
            else -> "Windows PE x86/x64"
        }

        return DetectedGameSignature(
            title = primaryExe.nameWithoutExtension,
            rootDir = root,
            engineType = EngineType.WINDOWS_EXE,
            engineVersion = subHint,
            entryRelativePath = primaryExe.name,
            iconPath = findFirstExisting(File(root, "icon.png"), File(root, "cover.jpg"))?.absolutePath,
            coverPath = findFirstExisting(File(root, "cover.jpg"), File(root, "cover.png"))?.absolutePath,
            windowsExePath = primaryExe.absolutePath,
            subRuntimeHint = subHint,
            confidenceReason = "Detected compiled Windows PE binary (${primaryExe.name}, $subHint)"
        )
    }

    internal fun isValidPeExecutable(file: File): Boolean {
        if (!file.isFile || file.length() < 64L) return false
        return runCatching {
            FileInputStream(file).use { fis ->
                val b0 = fis.read()
                val b1 = fis.read()
                b0 == 'M'.code && b1 == 'Z'.code
            }
        }.getOrDefault(false)
    }

    // ---- Helpers ----

    private fun findFileIgnoreCase(dir: File?, name: String): File? {
        if (dir == null || !dir.isDirectory) return null
        val exact = File(dir, name)
        if (exact.isFile) return exact
        return dir.listFiles()?.firstOrNull { it.isFile && it.name.equals(name, ignoreCase = true) }
    }

    private fun findDirIgnoreCase(dir: File?, name: String): File? {
        if (dir == null || !dir.isDirectory) return null
        val exact = File(dir, name)
        if (exact.isDirectory) return exact
        return dir.listFiles()?.firstOrNull { it.isDirectory && it.name.equals(name, ignoreCase = true) }
    }

    private fun findFirstExisting(vararg files: File): File? = files.firstOrNull { it.isFile }

    private fun findFirstImageIn(dir: File?): File? {
        if (dir == null || !dir.isDirectory) return null
        return dir.listFiles()?.firstOrNull { f ->
            f.isFile && f.extension.lowercase() in setOf("png", "jpg", "jpeg", "webp")
        }
    }

    private fun parseSimpleIni(file: File?): Map<String, String> {
        if (file == null || !file.isFile) return emptyMap()
        val map = mutableMapOf<String, String>()
        runCatching {
            file.readLines().forEach { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#") || line.startsWith(";") || line.startsWith("[")) return@forEach
                val eq = line.indexOf('=')
                if (eq > 0) {
                    map[line.substring(0, eq).trim().lowercase()] = line.substring(eq + 1).trim()
                }
            }
        }
        return map
    }

    private fun extractHtmlTitle(html: String): String? {
        return Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() && !it.equals("Document", true) }
    }

    private fun extractPackageJsonName(pkgJson: File?): String? {
        if (pkgJson == null || !pkgJson.isFile) return null
        return runCatching {
            lenientJson.parseToJsonElement(pkgJson.readText()).jsonObject["name"]?.jsonPrimitive?.content?.trim()
                ?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun readU32LE(b: ByteArray, offset: Int): Int {
        return (b[offset].toInt() and 0xFF) or
            ((b[offset + 1].toInt() and 0xFF) shl 8) or
            ((b[offset + 2].toInt() and 0xFF) shl 16) or
            ((b[offset + 3].toInt() and 0xFF) shl 24)
    }
}
