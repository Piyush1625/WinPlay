package com.winplay.core.runtime

import java.io.File
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap

data class ModConflictInfo(
    val relativePath: String,
    val winningModName: String,
    val overriddenSources: List<String>
)

data class VfsResolvedAsset(
    val file: File,
    val source: String,
    val fallbackNote: String? = null
)

class ModOverlayVfs(
    val baseDir: File,
    val modDirs: List<File> = emptyList(),
    val caseInsensitive: Boolean = true,
    eagerIndex: Boolean = false
) {
    private val dirChildLowerCache = ConcurrentHashMap<String, Map<String, File>>()
    private val resolvedCache = ConcurrentHashMap<String, File>()
    private val modFileSet = ConcurrentHashMap.newKeySet<String>()
    private var indexedModFileCount: Int = 0
    private var indexedBaseFileCount: Int = 0

    init {
        if (eagerIndex || modDirs.isNotEmpty()) {
            indexModLayersQuickly()
        }
    }

    @Synchronized
    fun rebuildIndex() {
        dirChildLowerCache.clear()
        resolvedCache.clear()
        modFileSet.clear()
        indexedModFileCount = 0
        indexedBaseFileCount = 0
        indexModLayersQuickly()
    }

    private fun indexModLayersQuickly() {
        val baseEndsWithWww = baseDir.name.equals("www", ignoreCase = true)
        for (modRoot in modDirs) {
            if (!modRoot.isDirectory) continue
            val effectiveModRoot = resolveEffectiveModRoot(modRoot, baseEndsWithWww)
            val canonRoot = runCatching { effectiveModRoot.canonicalFile }.getOrElse { effectiveModRoot }
            val rootPath = canonRoot.path
            canonRoot.walkTopDown().forEach { f ->
                if (!f.isFile) return@forEach
                val rel = f.path.removePrefix(rootPath).replace('\\', '/').trimStart('/')
                if (rel.isNotEmpty()) {
                    val lower = rel.lowercase()
                    if (modFileSet.add(lower)) {
                        resolvedCache[lower] = f
                    }
                    indexedModFileCount++
                }
            }
        }
    }

    fun resolve(rawPath: String): File? = resolveDetailed(rawPath, allowExtensionFallback = false)?.file

    fun resolveDetailed(rawPath: String, allowExtensionFallback: Boolean = false): VfsResolvedAsset? {
        val normalized = normalizeRelativePath(rawPath) ?: return null
        if (normalized.isEmpty()) return null
        val lowerKey = normalized.lowercase()

        if (modFileSet.contains(lowerKey)) {
            resolvedCache[lowerKey]?.takeIf { it.isFile }?.let {
                return VfsResolvedAsset(it, "MOD")
            }
        }

        resolvedCache[lowerKey]?.takeIf { it.isFile }?.let {
            return VfsResolvedAsset(it, "DISK")
        }

        val baseEndsWithWww = baseDir.name.equals("www", ignoreCase = true)
        for (modRoot in modDirs) {
            val eff = resolveEffectiveModRoot(modRoot, baseEndsWithWww)
            resolveInRootLazy(eff, normalized)?.let {
                resolvedCache[lowerKey] = it
                modFileSet.add(lowerKey)
                return VfsResolvedAsset(it, "MOD")
            }
        }
        resolveInRootLazy(baseDir, normalized)?.let {
            resolvedCache[lowerKey] = it
            indexedBaseFileCount++
            return VfsResolvedAsset(it, "DISK")
        }

        if (allowExtensionFallback) {
            val fallback = tryAlternateExtensions(normalized)
            if (fallback != null) return fallback
        }
        return null
    }

    private fun tryAlternateExtensions(normalized: String): VfsResolvedAsset? {
        val dot = normalized.lastIndexOf('.')
        if (dot <= 0) return null
        val stem = normalized.substring(0, dot)
        val ext = normalized.substring(dot + 1).lowercase()
        val alternatives = when (ext) {
            "ogg" -> listOf("m4a", "opus", "mp3", "wav")
            "m4a" -> listOf("ogg", "mp3", "opus")
            "mp3" -> listOf("ogg", "m4a")
            "png" -> listOf("webp", "jpg", "jpeg")
            "jpg", "jpeg" -> listOf("webp", "png")
            "webm" -> listOf("mp4", "ogv")
            "ogv" -> listOf("webm", "mp4")
            else -> emptyList()
        }
        for (alt in alternatives) {
            val candidatePath = "$stem.$alt"
            val hit = resolveDetailed(candidatePath, allowExtensionFallback = false)
            if (hit != null) {
                return VfsResolvedAsset(
                    file = hit.file,
                    source = "FALLBACK_EXT",
                    fallbackNote = "Fallback .$ext -> .$alt (${hit.file.name})"
                )
            }
        }
        return null
    }

    private fun resolveInRootLazy(root: File, relative: String): File? {
        if (!root.isDirectory) return null
        val direct = resolveDirectSafely(root, relative)
        if (direct != null) return direct
        if (!caseInsensitive) return null

        var current = root
        val segments = relative.split('/')
        for (i in segments.indices) {
            val seg = segments[i]
            val dirMap = getLowerChildMap(current)
            val matched = dirMap[seg.lowercase()] ?: return null
            if (i == segments.lastIndex) {
                return matched.takeIf { it.isFile }
            }
            if (!matched.isDirectory) return null
            current = matched
        }
        return null
    }

    private fun getLowerChildMap(dir: File): Map<String, File> {
        val key = dir.absolutePath
        return dirChildLowerCache.computeIfAbsent(key) {
            val map = HashMap<String, File>()
            dir.listFiles()?.forEach { child ->
                map[child.name.lowercase()] = child
            }
            map
        }
    }

    fun listDirectoryMerged(rawDirPath: String): List<String> {
        val normalized = normalizeRelativePath(rawDirPath)?.trimEnd('/') ?: return emptyList()
        val entries = linkedSetOf<String>()
        val baseEndsWithWww = baseDir.name.equals("www", ignoreCase = true)

        fun collectDir(root: File) {
            val target = if (normalized.isEmpty()) root else resolveDirLazy(root, normalized)
            target?.listFiles()?.forEach { entries.add(it.name) }
        }
        collectDir(baseDir)
        for (modRoot in modDirs) {
            collectDir(resolveEffectiveModRoot(modRoot, baseEndsWithWww))
        }
        return entries.toList().sorted()
    }

    fun isDirectory(rawDirPath: String): Boolean {
        val normalized = normalizeRelativePath(rawDirPath)?.trimEnd('/') ?: return false
        if (normalized.isEmpty()) return baseDir.isDirectory
        if (resolveDirLazy(baseDir, normalized) != null) return true
        val baseEndsWithWww = baseDir.name.equals("www", ignoreCase = true)
        return modDirs.any { resolveDirLazy(resolveEffectiveModRoot(it, baseEndsWithWww), normalized) != null }
    }

    private fun resolveDirLazy(root: File, relative: String): File? {
        if (!root.isDirectory) return null
        val direct = File(root, relative)
        if (direct.isDirectory) return direct
        if (!caseInsensitive) return null
        var cur = root
        for (seg in relative.split('/')) {
            val next = getLowerChildMap(cur)[seg.lowercase()] ?: return null
            if (!next.isDirectory) return null
            cur = next
        }
        return cur
    }

    fun modOverrideFileCount(): Int = indexedModFileCount
    fun totalIndexedFileCount(): Int = resolvedCache.size

    private fun resolveEffectiveModRoot(modRoot: File, baseEndsWithWww: Boolean): File {
        if (!baseEndsWithWww) return modRoot
        val nestedWww = File(modRoot, "www")
        return if (nestedWww.isDirectory) nestedWww else modRoot
    }

    private fun resolveDirectSafely(root: File, relative: String): File? {
        if (!root.isDirectory) return null
        val canonicalRoot = runCatching { root.canonicalPath }.getOrNull() ?: return null
        val candidate = File(root, relative)
        val canonicalCandidate = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        if (!canonicalCandidate.startsWith(canonicalRoot)) return null
        return candidate.takeIf { it.isFile }
    }

    companion object {
        fun normalizeRelativePath(rawPath: String): String? {
            val withoutQuery = rawPath.substringBefore('?').substringBefore('#')
            val decoded = runCatching { URLDecoder.decode(withoutQuery, "UTF-8") }.getOrDefault(withoutQuery)
            val cleaned = decoded.replace('\\', '/').trimStart('/')
            if (cleaned.isEmpty()) return ""
            val parts = cleaned.split('/')
            val stack = ArrayDeque<String>()
            for (seg in parts) {
                when {
                    seg.isEmpty() || seg == "." -> Unit
                    seg == ".." -> {
                        if (stack.isEmpty()) return null
                        stack.removeLast()
                    }
                    else -> stack.addLast(seg)
                }
            }
            return stack.joinToString("/")
        }

        fun detectModConflicts(modDirs: List<Pair<String, File>>): List<ModConflictInfo> {
            if (modDirs.size < 2) return emptyList()
            val ownersByPath = LinkedHashMap<String, MutableList<String>>()
            for ((modName, dir) in modDirs) {
                if (!dir.isDirectory) continue
                val basePath = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                dir.walkTopDown().forEach { f ->
                    if (!f.isFile) return@forEach
                    val rel = f.path.removePrefix(basePath).replace('\\', '/').trimStart('/').lowercase()
                    if (rel.isNotEmpty()) {
                        ownersByPath.getOrPut(rel) { mutableListOf() }.add(modName)
                    }
                }
            }
            return ownersByPath.entries
                .filter { it.value.size > 1 }
                .map { (path, owners) ->
                    ModConflictInfo(
                        relativePath = path,
                        winningModName = owners.first(),
                        overriddenSources = owners.drop(1)
                    )
                }
                .take(100)
        }

        fun decryptRpgMakerPng(encryptedFile: File): ByteArray? {
            if (!encryptedFile.isFile || encryptedFile.length() < 32L) return null
            val raw = runCatching { encryptedFile.readBytes() }.getOrNull() ?: return null
            if (raw.size < 32) return null
            val body = raw.copyOfRange(16, raw.size)
            val pngHeader = byteArrayOf(
                0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
            )
            System.arraycopy(pngHeader, 0, body, 0, 16)
            return body
        }
    }
}
