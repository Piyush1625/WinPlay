package com.winplay.core.runtime

import java.io.File
import java.net.URLDecoder

/**
 * Non-Destructive Mod Overlay + Case-Insensitive Virtual File System (VFS).
 *
 * Solves two critical Android game-runner problems simultaneously:
 * 1. **Windows Case-Insensitivity on Linux/Android:** Windows RPG Maker / Web games frequently
 *    request `img/Pictures/Hero.PNG` when the disk holds `img/pictures/hero.png`. This index
 *    resolves paths in O(1) regardless of case.
 * 2. **Zero-Mutation Mod Layering:** Active mod folders are indexed in priority order ahead of
 *    the base game directory. Mod files override base files in memory without ever overwriting
 *    or corrupting the original game directory.
 */
class ModOverlayVfs(
    val baseDir: File,
    val modDirs: List<File> = emptyList(),
    val caseInsensitive: Boolean = true
) {
    private val exactIndex = LinkedHashMap<String, File>()
    private val lowerIndex = LinkedHashMap<String, File>()
    private val mergedDirs = LinkedHashMap<String, MutableSet<String>>()
    private var indexedModFileCount: Int = 0

    init {
        rebuildIndex()
    }

    /**
     * Indexes the base game directory first, then overlays enabled mods from lowest priority
     * to highest priority so index 0 in [modDirs] always wins conflicts.
     */
    @Synchronized
    fun rebuildIndex() {
        exactIndex.clear()
        lowerIndex.clear()
        mergedDirs.clear()
        indexedModFileCount = 0

        if (baseDir.isDirectory) {
            indexTree(baseDir, isModLayer = false)
        }

        // modDirs is ordered highest priority first (priority 0, 1, 2...).
        // Applying in reverse ensures higher-priority mods overwrite lower ones.
        val baseEndsWithWww = baseDir.name.equals("www", ignoreCase = true)
        for (modRoot in modDirs.asReversed()) {
            if (!modRoot.isDirectory) continue
            val effectiveModRoot = if (baseEndsWithWww) {
                val nestedWww = File(modRoot, "www")
                if (nestedWww.isDirectory) nestedWww else modRoot
            } else {
                modRoot
            }
            indexTree(effectiveModRoot, isModLayer = true)
        }
    }

    private fun indexTree(root: File, isModLayer: Boolean) {
        val canonicalRoot = runCatching { root.canonicalFile }.getOrElse { root }
        val rootPath = canonicalRoot.path
        canonicalRoot.walkTopDown().forEach { file ->
            if (file == canonicalRoot) return@forEach
            val rel = file.path
                .removePrefix(rootPath)
                .replace('\\', '/')
                .trimStart('/')
            if (rel.isEmpty()) return@forEach

            val parentDir = rel.substringBeforeLast('/', "").lowercase()
            val entryName = rel.substringAfterLast('/')
            mergedDirs.getOrPut(parentDir) { linkedSetOf() }.add(entryName)

            if (file.isFile) {
                exactIndex[rel] = file
                lowerIndex[rel.lowercase()] = file
                if (isModLayer) indexedModFileCount++
            }
        }
    }

    /**
     * Resolves a URL or relative game path safely against Mods -> Base Game.
     * Blocks any path traversal (`..`) outside the VFS.
     */
    @Synchronized
    fun resolve(rawPath: String): File? {
        val normalized = normalizeRelativePath(rawPath) ?: return null
        if (normalized.isEmpty()) return null

        exactIndex[normalized]?.takeIf { it.isFile }?.let { return it }
        if (caseInsensitive) {
            lowerIndex[normalized.lowercase()]?.takeIf { it.isFile }?.let { return it }
        }

        // Direct fallback for newly created files not yet in the index
        for (modRoot in modDirs) {
            resolveDirectSafely(modRoot, normalized)?.let { return it }
        }
        return resolveDirectSafely(baseDir, normalized)
    }

    /**
     * Lists merged child names for a directory across base game + active mods.
     */
    @Synchronized
    fun listDirectoryMerged(rawDirPath: String): List<String> {
        val normalized = normalizeRelativePath(rawDirPath)?.trimEnd('/') ?: return emptyList()
        return mergedDirs[normalized.lowercase()]?.toList()?.sorted() ?: emptyList()
    }

    @Synchronized
    fun isDirectory(rawDirPath: String): Boolean {
        val normalized = normalizeRelativePath(rawDirPath)?.trimEnd('/') ?: return false
        if (normalized.isEmpty()) return baseDir.isDirectory
        return mergedDirs.containsKey(normalized.lowercase())
    }

    fun modOverrideFileCount(): Int = indexedModFileCount

    fun totalIndexedFileCount(): Int = exactIndex.size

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
                        if (stack.isEmpty()) return null // Reject path traversal outside root
                        stack.removeLast()
                    }
                    else -> stack.addLast(seg)
                }
            }
            return stack.joinToString("/")
        }
    }
}
