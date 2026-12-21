package com.winplay.core.plugin

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.winplay.sdk.WinPlayContract
import com.winplay.sdk.WinPlayPluginCatalogEntry

data class InstalledPluginInfo(
    val packageName: String,
    val activityClassName: String,
    val engineId: String,
    val displayName: String,
    val apiVersion: Int,
    val supportedVersions: List<String>,
    val versionName: String,
    val versionCode: Long,
    val isInAppRuntimePack: Boolean = false,
    val isCompanionStandaloneApp: Boolean = false
)

/**
 * Pure-JVM testable engine version matcher shared between [PluginDiscoveryService]
 * (matching installed plugins / runtime packs) and [PluginHubRepository] (catalog entries).
 */
object PluginVersionMatcher {

    fun scoreMatch(
        requiredEngineId: String,
        detectedVersion: String,
        candidateEngineId: String,
        supportedVersions: List<String>
    ): Int {
        if (!requiredEngineId.equals(candidateEngineId, ignoreCase = true)) return 0
        val cleanDetected = extractNumericVersion(detectedVersion)
        if (supportedVersions.isEmpty()) return 10

        var best = 5
        for (raw in supportedVersions) {
            val token = raw.trim().lowercase()
            if (token == "*" || token == "any") {
                best = maxOf(best, 20)
                continue
            }
            val cleanToken = extractNumericVersion(token)
            if (cleanDetected.isEmpty() || cleanToken.isEmpty()) continue
            when {
                cleanDetected == cleanToken -> best = maxOf(best, 100)
                cleanDetected.startsWith("$cleanToken.") -> best = maxOf(best, 85)
                majorMinor(cleanDetected) == majorMinor(cleanToken) && majorMinor(cleanToken).isNotEmpty() ->
                    best = maxOf(best, 75)
                cleanDetected.substringBefore('.') == cleanToken.substringBefore('.') ->
                    best = maxOf(best, 40)
            }
        }
        return best
    }

    fun findBestInstalled(
        installed: List<InstalledPluginInfo>,
        requiredEngineId: String,
        detectedVersion: String
    ): InstalledPluginInfo? {
        return installed
            .map { plugin ->
                val baseScore = scoreMatch(requiredEngineId, detectedVersion, plugin.engineId, plugin.supportedVersions)
                // Native Modular Plugin Model:
                // 1. WinPlay SDK Native Plugin APK (+20)
                // 2. Standalone Native Companion Engine APK (+14)
                // 3. In-App WebAssembly Runtime Pack (+0 fallback)
                val bonus = when {
                    !plugin.isInAppRuntimePack && !plugin.isCompanionStandaloneApp -> 20
                    plugin.isCompanionStandaloneApp -> 14
                    else -> 0
                }
                plugin to (if (baseScore > 0) baseScore + bonus else 0)
            }
            .filter { it.second > 0 }
            .maxWithOrNull(compareBy<Pair<InstalledPluginInfo, Int>> { it.second }.thenBy { it.first.versionCode })
            ?.first
    }

    fun findBestCatalogEntry(
        catalog: List<WinPlayPluginCatalogEntry>,
        requiredEngineId: String,
        detectedVersion: String
    ): WinPlayPluginCatalogEntry? {
        return catalog
            .map { entry ->
                val base = scoreMatch(requiredEngineId, detectedVersion, entry.engineId, entry.supportedEngineVersions)
                // Recommend Native ARM64 Plugin APKs first; WebAssembly packs remain available as fallback
                val bonus = if (entry.packageType == "APK_PLUGIN") 15 else 0
                entry to (if (base > 0) base + bonus else 0)
            }
            .filter { it.second > 0 }
            .maxWithOrNull(compareBy<Pair<WinPlayPluginCatalogEntry, Int>> { it.second }.thenBy { it.first.versionCode })
            ?.first
    }

    private fun extractNumericVersion(raw: String): String {
        return Regex("""(\d+(?:\.\d+){0,2})""").find(raw)?.groupValues?.get(1) ?: ""
    }

    private fun majorMinor(ver: String): String {
        val parts = ver.split('.')
        return if (parts.size >= 2) "${parts[0]}.${parts[1]}" else ""
    }
}

/**
 * Discovers ALL available engines on the device:
 * 1. In-App Downloaded WebAssembly Runtime Packs (`RuntimePackManager`: Ren'Py 8, Ren'Py 7, Ruffle Offline).
 * 2. WinPlay Open-SDK Plugin APKs (`com.winplay.action.LAUNCH_ENGINE`).
 * 3. Installed Companion Native Engine APKs (`EasyRPG Player`, `mkxp-z`, `Godot 4/3`, `Ren'Py Native Port`).
 */
class PluginDiscoveryService(
    private val context: Context,
    private val runtimePackManager: RuntimePackManager
) {

    private data class CompanionSpec(
        val packageName: String,
        val engineId: String,
        val displayName: String,
        val supportedVersions: List<String>
    )

    private val knownCompanions = listOf(
        CompanionSpec("org.easyrpg.player", WinPlayContract.ENGINE_EASYRPG, "EasyRPG Player (Native)", listOf("rm2k", "rm2k3", "*")),
        CompanionSpec("org.mkxpz.android", WinPlayContract.ENGINE_MKXP_Z, "mkxp-z Native Runtime", listOf("rmxp", "rmvx", "rmvxace", "*")),
        CompanionSpec("com.mkxpz.android", WinPlayContract.ENGINE_MKXP_Z, "mkxp-z Native Runtime", listOf("rmxp", "rmvx", "rmvxace", "*")),
        CompanionSpec("com.bookerrues9.mkxpz", WinPlayContract.ENGINE_MKXP_Z, "mkxp-z Native Runtime", listOf("rmxp", "rmvx", "rmvxace", "*")),
        CompanionSpec("org.godotengine.editor.v4", WinPlayContract.ENGINE_GODOT_4, "Godot 4.x Android", listOf("4.8", "4.4", "4.3", "4.2", "*")),
        CompanionSpec("org.godotengine.editor.v3", WinPlayContract.ENGINE_GODOT_3, "Godot 3.x Android", listOf("3.6", "3.5", "*")),
        CompanionSpec("org.renpy.engine", WinPlayContract.ENGINE_RENPY_8, "Ren'Py 8.6 Native ARM64 Engine", listOf("8.6", "8.3", "8.2", "8.1", "8.0", "*")),
        CompanionSpec("org.renpy.android", WinPlayContract.ENGINE_RENPY_8, "Ren'Py Native Android Port", listOf("8.6", "8.3", "8.2", "*"))
    )

    @Suppress("DEPRECATION")
    fun discoverInstalledPlugins(): List<InstalledPluginInfo> {
        val results = mutableListOf<InstalledPluginInfo>()
        val seenKeys = mutableSetOf<String>()

        // 1. In-App Installed WebAssembly Runtime Packs
        runtimePackManager.listInstalledPacks().forEach { pack ->
            val key = "pack:${pack.engineId}"
            if (seenKeys.add(key)) {
                results.add(
                    InstalledPluginInfo(
                        packageName = "winplay.runtime.${pack.engineId}",
                        activityClassName = "",
                        engineId = pack.engineId,
                        displayName = pack.displayName,
                        apiVersion = WinPlayContract.CURRENT_API_VERSION,
                        supportedVersions = listOf(pack.versionName, "*"),
                        versionName = pack.versionName,
                        versionCode = pack.versionCode.toLong(),
                        isInAppRuntimePack = true
                    )
                )
            }
        }

        // 2. Standardized WinPlay SDK Plugin APKs
        val pm = context.packageManager
        val intent = Intent(WinPlayContract.ACTION_LAUNCH_ENGINE)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong())
            )
        } else {
            pm.queryIntentActivities(intent, PackageManager.GET_META_DATA)
        }

        resolveInfos.forEach { ri ->
            val actInfo = ri.activityInfo ?: return@forEach
            val meta = actInfo.metaData ?: return@forEach
            val engineId = meta.getString(WinPlayContract.META_ENGINE_ID)?.trim()
                ?.takeIf { it.isNotEmpty() } ?: return@forEach
            val apiVersion = meta.getInt(WinPlayContract.META_API_VERSION, 1)
            val supportedRaw = meta.getString(WinPlayContract.META_SUPPORTED_VERSIONS) ?: "*"
            val supported = supportedRaw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            val displayName = meta.getString(WinPlayContract.META_DISPLAY_NAME)
                ?: ri.loadLabel(pm)?.toString()
                ?: engineId

            val pkgInfo = getPackageInfoSafe(actInfo.packageName)
            val verCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo?.longVersionCode ?: 1L
            } else {
                pkgInfo?.versionCode?.toLong() ?: 1L
            }
            if (seenKeys.add("pkg:${actInfo.packageName}")) {
                results.add(
                    InstalledPluginInfo(
                        packageName = actInfo.packageName,
                        activityClassName = actInfo.name,
                        engineId = engineId,
                        displayName = displayName,
                        apiVersion = apiVersion,
                        supportedVersions = supported,
                        versionName = pkgInfo?.versionName ?: "1.0.0",
                        versionCode = verCode,
                        isInAppRuntimePack = false
                    )
                )
            }
        }

        // 3. Installed Native Companion Engine APKs (EasyRPG, mkxp-z, Godot, Ren'Py Native)
        knownCompanions.forEach { spec ->
            if ("pkg:${spec.packageName}" in seenKeys) return@forEach
            val pkgInfo = getPackageInfoSafe(spec.packageName) ?: return@forEach
            val verCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                pkgInfo.versionCode.toLong()
            }
            seenKeys.add("pkg:${spec.packageName}")
            results.add(
                InstalledPluginInfo(
                    packageName = spec.packageName,
                    activityClassName = "",
                    engineId = spec.engineId,
                    displayName = spec.displayName,
                    apiVersion = 1,
                    supportedVersions = spec.supportedVersions,
                    versionName = pkgInfo.versionName ?: "1.0",
                    versionCode = verCode,
                    isInAppRuntimePack = false,
                    isCompanionStandaloneApp = true
                )
            )
        }

        return results.sortedBy { it.displayName.lowercase() }
    }

    fun findBestInstalledFor(engineId: String, detectedVersion: String): InstalledPluginInfo? {
        return PluginVersionMatcher.findBestInstalled(
            installed = discoverInstalledPlugins(),
            requiredEngineId = engineId,
            detectedVersion = detectedVersion
        )
    }

    @Suppress("DEPRECATION")
    private fun getPackageInfoSafe(packageName: String) = runCatching {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            pm.getPackageInfo(packageName, 0)
        }
    }.getOrNull()
}
